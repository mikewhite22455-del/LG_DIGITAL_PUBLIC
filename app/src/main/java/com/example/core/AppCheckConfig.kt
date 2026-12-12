package com.example.core

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.AppCheckProvider
import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.AppCheckToken
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"

/**
 * Soft refresh uses the SDK / memory cache. During a rate-limit cooldown we never call into
 * Firebase App Check again — that was causing ordinary AI retries to deepen "Too many attempts".
 */
private const val DEFAULT_TOKEN_TIMEOUT_MS = 12_000L
private const val DIAGNOSE_COOLDOWN_MS = 60_000L
private const val RATE_LIMIT_COOLDOWN_MS = 120_000L
private const val TOKEN_SKEW_MS = 60_000L

@Volatile
var activeAppCheckProviderLabel: String = "uninitialized"
    private set

@Volatile
private var activeAppCheckMeta: String = ""

@Volatile
private var firstAppCheckFailure: String? = null

@Volatile
private var lastAppCheckFailure: String? = null

@Volatile
private var installedProviderKey: String? = null

private val tokenMutex = Mutex()
private val inFlightToken = AtomicReference<CompletableDeferred<AppCheckTokenResult>?>(null)
private val lastDiagnoseAtMs = AtomicLong(0L)
private val rateLimitedUntilMs = AtomicLong(0L)
private val warmStarted = AtomicBoolean(false)
private val memoryToken = AtomicReference<AppCheckTokenResult?>(null)

/**
 * Thin pass-through wrapper that records the first real attestation failure before Firebase's
 * RetryManager masks later probes as "Too many attempts.".
 *
 * On rate-limit failures it arms a cooldown so callers stop issuing new token RPCs.
 */
private class ObservingAppCheckProviderFactory(
    private val delegateFactory: AppCheckProviderFactory
) : AppCheckProviderFactory {
    override fun create(firebaseApp: FirebaseApp): AppCheckProvider {
        val delegate = delegateFactory.create(firebaseApp)
        return object : AppCheckProvider {
            override fun getToken(): Task<AppCheckToken> =
                observeTask(delegate.getToken())

            override fun getLimitedUseToken(): Task<AppCheckToken> =
                observeTask(delegate.getLimitedUseToken())

            private fun observeTask(task: Task<AppCheckToken>): Task<AppCheckToken> {
                task.addOnSuccessListener { token ->
                    firstAppCheckFailure = null
                    lastAppCheckFailure = null
                    rateLimitedUntilMs.set(0L)
                    memoryToken.set(
                        AppCheckTokenResult(
                            token = token.token,
                            expireTimeMillis = token.expireTimeMillis,
                            fromCache = true
                        )
                    )
                }.addOnFailureListener { err ->
                    val msg = buildErrorSummary(err)
                    lastAppCheckFailure = msg
                    if (isRateLimitMessage(msg)) {
                        rateLimitedUntilMs.set(System.currentTimeMillis() + RATE_LIMIT_COOLDOWN_MS)
                    }
                    if (firstAppCheckFailure == null && !isRateLimitMessage(msg)) {
                        firstAppCheckFailure = msg
                    }
                    Log.e(TAG, "App Check token exchange failed ($activeAppCheckProviderLabel): $msg", err)
                }
                return task
            }
        }
    }
}

private fun buildErrorSummary(err: Throwable): String {
    val primary = err.localizedMessage?.trim().orEmpty().ifBlank { err.javaClass.simpleName }
    val cause = err.cause?.localizedMessage?.trim().orEmpty()
    return if (cause.isNotBlank() && !primary.contains(cause, ignoreCase = true)) {
        "$primary (cause: $cause)"
    } else {
        primary
    }
}

private fun readProviderPreference(context: Context): String {
    return try {
        context.getString(R.string.app_check_android_provider).trim().lowercase()
    } catch (_: Exception) {
        "play_integrity"
    }
}

private fun readRecaptchaSiteKey(context: Context): String {
    return try {
        context.getString(R.string.recaptcha_site_key).trim()
    } catch (_: Exception) {
        ""
    }
}

/**
 * Configures Firebase App Check before Compose UI / Firebase AI execute.
 *
 * Release builds prefer Play Integrity. Official Firebase docs support sideloaded / off-Play
 * distribution when App Check advanced settings are:
 *   PLAY_RECOGNIZED = Not required, LICENSED = Not required, device integrity = Device integrity,
 * and the release signing SHA-256 is registered. Google Play installation is NOT mandatory.
 *
 * Set `app_check_android_provider` to `recaptcha` to force reCAPTCHA Enterprise instead.
 * Debug emulator/CI can inject FIREBASE_APPCHECK_DEBUG_TOKEN.
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        val app = if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        } else {
            FirebaseApp.getInstance()
        }
        if (app == null) {
            activeAppCheckProviderLabel = "FirebaseApp missing"
            Log.w(TAG, "FirebaseApp not initialized (google-services.json missing).")
            return
        }

        val appIdTail = app.options.applicationId.takeLast(6)
        val debugToken = if (BuildConfig.DEBUG) intent?.getStringExtra(DEBUG_TOKEN_EXTRA) else null
        if (BuildConfig.DEBUG && !debugToken.isNullOrEmpty()) {
            val persistenceKey = app.persistenceKey
            val prefs = context.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE
            )
            prefs.edit().putString(DEBUG_SECRET_KEY, debugToken).commit()
            installFactory("debug:$debugToken", ObservingAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance()))
            activeAppCheckProviderLabel = "Debug Token (emulator)"
            activeAppCheckMeta = "v${BuildConfig.VERSION_NAME} · app=…$appIdTail"
            warmAppCheckTokenAsync()
            return
        }

        val preference = readProviderPreference(context)
        val siteKey = readRecaptchaSiteKey(context)
        // Default / blank / play_integrity → Play Integrity (sideload-capable with console settings).
        val useRecaptcha = preference == "recaptcha"

        if (!useRecaptcha) {
            installFactory(
                "play_integrity",
                ObservingAppCheckProviderFactory(PlayIntegrityAppCheckProviderFactory.getInstance())
            )
            activeAppCheckProviderLabel = if (BuildConfig.DEBUG) {
                "Play Integrity (debug-device)"
            } else {
                "Play Integrity (release / sideload-capable)"
            }
            activeAppCheckMeta =
                "v${BuildConfig.VERSION_NAME} · off-Play settings required · app=…$appIdTail"
            Log.d(TAG, "PlayIntegrityAppCheckProviderFactory installed ($activeAppCheckMeta).")
            warmAppCheckTokenAsync()
            return
        }

        if (siteKey.isNotBlank()) {
            installFactory(
                "recaptcha:$siteKey",
                ObservingAppCheckProviderFactory(RecaptchaAppCheckProviderFactory.getInstance(siteKey))
            )
            activeAppCheckProviderLabel = if (BuildConfig.DEBUG) {
                "reCAPTCHA Enterprise (debug-device)"
            } else {
                "reCAPTCHA Enterprise (release)"
            }
            activeAppCheckMeta =
                "v${BuildConfig.VERSION_NAME} · key=${siteKey.take(8)}… · app=…$appIdTail"
            Log.d(TAG, "RecaptchaAppCheckProviderFactory installed ($activeAppCheckMeta).")
            warmAppCheckTokenAsync()
        } else if (BuildConfig.DEBUG) {
            installFactory(
                "debug:auto",
                ObservingAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
            )
            activeAppCheckProviderLabel = "Debug Auto (unregistered)"
            activeAppCheckMeta = "v${BuildConfig.VERSION_NAME} · app=…$appIdTail"
            warmAppCheckTokenAsync()
        } else {
            activeAppCheckProviderLabel = "missing App Check provider config"
            activeAppCheckMeta = "v${BuildConfig.VERSION_NAME} · app=…$appIdTail"
            Log.e(TAG, "No Play Integrity / reCAPTCHA provider could be installed.")
        }
    } catch (e: Exception) {
        activeAppCheckProviderLabel = "init error: ${e.localizedMessage ?: e.javaClass.simpleName}"
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

private fun installFactory(key: String, factory: AppCheckProviderFactory) {
    if (installedProviderKey == key) return
    firstAppCheckFailure = null
    lastAppCheckFailure = null
    memoryToken.set(null)
    warmStarted.set(false)
    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(factory)
    installedProviderKey = key
}

private fun warmAppCheckTokenAsync() {
    if (!warmStarted.compareAndSet(false, true)) return
    if (rateLimitedUntilMs.get() > System.currentTimeMillis()) {
        Log.w(TAG, "Skipping App Check warm token — rate-limit cooldown active.")
        return
    }
    try {
        FirebaseAppCheck.getInstance()
            .getAppCheckToken(false)
            .addOnSuccessListener { token ->
                memoryToken.set(
                    AppCheckTokenResult(
                        token = token.token,
                        expireTimeMillis = token.expireTimeMillis,
                        fromCache = true
                    )
                )
                Log.d(
                    TAG,
                    "App Check warm token ready (provider=$activeAppCheckProviderLabel, expires=${token.expireTimeMillis})."
                )
            }
            .addOnFailureListener { err ->
                val detail = buildErrorSummary(err)
                Log.w(TAG, "App Check warm token failed ($activeAppCheckProviderLabel): $detail")
                if (isRateLimitMessage(detail)) {
                    rateLimitedUntilMs.set(System.currentTimeMillis() + RATE_LIMIT_COOLDOWN_MS)
                }
            }
    } catch (e: Exception) {
        Log.w(TAG, "App Check warm token threw", e)
    }
}

private fun memoryTokenIfFresh(now: Long = System.currentTimeMillis()): AppCheckTokenResult? {
    val cached = memoryToken.get() ?: return null
    if (!cached.isSuccess) return null
    val fresh = cached.expireTimeMillis == 0L ||
        cached.expireTimeMillis > now + TOKEN_SKEW_MS
    return if (fresh) cached.copy(fromCache = true) else null
}

/**
 * Returns a usable App Check token.
 *
 * While rate-limited, ordinary requests never call Firebase again — they reuse the in-memory
 * token if still valid, otherwise surface a cooldown error. That stops AI retries from
 * amplifying "Too many attempts".
 */
suspend fun ensureAppCheckToken(
    forceRefresh: Boolean = false,
    timeoutMs: Long = DEFAULT_TOKEN_TIMEOUT_MS
): AppCheckTokenResult {
    val now = System.currentTimeMillis()
    val limitedUntil = rateLimitedUntilMs.get()
    if (limitedUntil > now) {
        memoryTokenIfFresh(now)?.let { return it }
        val waitSec = ((limitedUntil - now + 999) / 1000).coerceAtLeast(1)
        return AppCheckTokenResult(
            token = null,
            expireTimeMillis = 0L,
            fromCache = false,
            errorMessage = "App Check temporarily rate-limited. Retry in ${waitSec}s."
        )
    }

    if (!forceRefresh) {
        memoryTokenIfFresh(now)?.let { return it }
    }

    inFlightToken.get()?.let { existing ->
        return withTimeoutOrNull(timeoutMs) { existing.await() }
            ?: AppCheckTokenResult(null, 0L, false, "App Check token wait timed out")
    }

    return tokenMutex.withLock {
        // Re-check cooldown + memory under the lock.
        val lockedNow = System.currentTimeMillis()
        val lockedUntil = rateLimitedUntilMs.get()
        if (lockedUntil > lockedNow) {
            memoryTokenIfFresh(lockedNow)?.let { return@withLock it }
            val waitSec = ((lockedUntil - lockedNow + 999) / 1000).coerceAtLeast(1)
            return@withLock AppCheckTokenResult(
                token = null,
                expireTimeMillis = 0L,
                fromCache = false,
                errorMessage = "App Check temporarily rate-limited. Retry in ${waitSec}s."
            )
        }
        if (!forceRefresh) {
            memoryTokenIfFresh(lockedNow)?.let { return@withLock it }
        }

        inFlightToken.get()?.let { existing ->
            return@withLock withTimeoutOrNull(timeoutMs) { existing.await() }
                ?: AppCheckTokenResult(null, 0L, false, "App Check token wait timed out")
        }

        val deferred = CompletableDeferred<AppCheckTokenResult>()
        inFlightToken.set(deferred)
        try {
            val result = fetchAppCheckToken(forceRefresh = forceRefresh, timeoutMs = timeoutMs)
            if (result.isSuccess) {
                memoryToken.set(result.copy(fromCache = true))
            }
            deferred.complete(result)
            result
        } catch (e: Exception) {
            val failure = AppCheckTokenResult(
                token = null,
                expireTimeMillis = 0L,
                fromCache = false,
                errorMessage = e.localizedMessage ?: e.javaClass.simpleName
            )
            deferred.complete(failure)
            failure
        } finally {
            inFlightToken.compareAndSet(deferred, null)
        }
    }
}

private suspend fun fetchAppCheckToken(
    forceRefresh: Boolean,
    timeoutMs: Long
): AppCheckTokenResult {
    if (!forceRefresh) {
        val cached = requestTokenOnce(forceRefresh = false, timeoutMs = timeoutMs)
        if (cached.isSuccess) {
            val stillFresh = cached.expireTimeMillis == 0L ||
                cached.expireTimeMillis > System.currentTimeMillis() + TOKEN_SKEW_MS
            if (stillFresh) return cached.copy(fromCache = true)
        } else if (isRateLimitMessage(cached.errorMessage)) {
            rateLimitedUntilMs.set(System.currentTimeMillis() + RATE_LIMIT_COOLDOWN_MS)
            memoryTokenIfFresh()?.let { return it }
            return cached
        }
    }

    val fresh = requestTokenOnce(forceRefresh = forceRefresh, timeoutMs = timeoutMs)
    if (!fresh.isSuccess && isRateLimitMessage(fresh.errorMessage)) {
        rateLimitedUntilMs.set(System.currentTimeMillis() + RATE_LIMIT_COOLDOWN_MS)
        memoryTokenIfFresh()?.let { return it }
    } else if (fresh.isSuccess) {
        rateLimitedUntilMs.set(0L)
    }
    return fresh
}

private suspend fun requestTokenOnce(
    forceRefresh: Boolean,
    timeoutMs: Long
): AppCheckTokenResult {
    // Final guard: never issue an SDK call while cooldown is active.
    val limitedUntil = rateLimitedUntilMs.get()
    val now = System.currentTimeMillis()
    if (limitedUntil > now) {
        memoryTokenIfFresh(now)?.let { return it }
        val waitSec = ((limitedUntil - now + 999) / 1000).coerceAtLeast(1)
        return AppCheckTokenResult(
            token = null,
            expireTimeMillis = 0L,
            fromCache = false,
            errorMessage = "App Check temporarily rate-limited. Retry in ${waitSec}s."
        )
    }

    return withTimeoutOrNull(timeoutMs) {
        val deferred = CompletableDeferred<AppCheckTokenResult>()
        try {
            FirebaseAppCheck.getInstance()
                .getAppCheckToken(forceRefresh)
                .addOnSuccessListener { token: AppCheckToken ->
                    deferred.complete(
                        AppCheckTokenResult(
                            token = token.token,
                            expireTimeMillis = token.expireTimeMillis,
                            fromCache = !forceRefresh
                        )
                    )
                }
                .addOnFailureListener { err ->
                    deferred.complete(
                        AppCheckTokenResult(
                            token = null,
                            expireTimeMillis = 0L,
                            fromCache = false,
                            errorMessage = err.localizedMessage ?: err.javaClass.simpleName
                        )
                    )
                }
        } catch (e: Exception) {
            deferred.complete(
                AppCheckTokenResult(
                    token = null,
                    expireTimeMillis = 0L,
                    fromCache = false,
                    errorMessage = e.localizedMessage ?: e.javaClass.simpleName
                )
            )
        }
        deferred.await()
    } ?: AppCheckTokenResult(
        token = null,
        expireTimeMillis = 0L,
        fromCache = false,
        errorMessage = "App Check token request timed out"
    )
}

/**
 * Surfaces the true underlying attestation failure. Never force-refreshes and never issues a
 * new token RPC while rate-limited.
 */
suspend fun diagnoseAppCheckTokenFailure(): String {
    val header = buildString {
        append("Provider=").append(activeAppCheckProviderLabel)
        if (activeAppCheckMeta.isNotBlank()) {
            append(" · ").append(activeAppCheckMeta)
        }
    }

    val recordedFirst = firstAppCheckFailure
    if (!recordedFirst.isNullOrBlank()) {
        return "$header · $recordedFirst"
    }

    val recordedLast = lastAppCheckFailure
    if (!recordedLast.isNullOrBlank() && !isRateLimitMessage(recordedLast)) {
        return "$header · $recordedLast"
    }

    val now = System.currentTimeMillis()
    if (rateLimitedUntilMs.get() > now) {
        return "$header · rate-limited (cooldown active; no new attestation requested)"
    }

    val last = lastDiagnoseAtMs.get()
    if (now - last < DIAGNOSE_COOLDOWN_MS) {
        return "$header · diagnosis cooldown active"
    }
    lastDiagnoseAtMs.set(now)

    val result = ensureAppCheckToken(forceRefresh = false, timeoutMs = 8_000L)
    return when {
        result.isSuccess ->
            "$header (token cached locally; backend rejected prior attestation)"
        isRateLimitMessage(result.errorMessage) ->
            "$header · Too many attempts (cooldown ${RATE_LIMIT_COOLDOWN_MS / 1000}s)"
        else ->
            "$header · ${result.errorMessage ?: recordedLast ?: "unknown App Check failure"}"
    }
}
