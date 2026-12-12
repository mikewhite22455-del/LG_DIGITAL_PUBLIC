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
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"

/** Soft refresh uses the SDK cache; never force-refresh unless the backend rejected a token. */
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
private val appCheckTokenScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
private val inFlightToken = AtomicReference<Deferred<AppCheckTokenResult>?>(null)
private val lastDiagnoseAtMs = AtomicLong(0L)
private val rateLimitedUntilMs = AtomicLong(0L)
private val warmStarted = AtomicBoolean(false)

/**
 * Thin pass-through wrapper around Firebase's real AppCheckProviderFactory that records the
 * exact first token failure BEFORE Firebase's internal RetryManager enters exponential
 * backoff and masks subsequent probes as "Too many attempts.".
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
                task.addOnSuccessListener {
                    firstAppCheckFailure = null
                    lastAppCheckFailure = null
                    rateLimitedUntilMs.set(0L)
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

/**
 * Configures Firebase App Check before Compose UI, ViewModels, or Firebase AI calls execute.
 *
 * Release / physical-device builds use reCAPTCHA Enterprise (not Play Integrity) so signed,
 * sideloaded APKs can attest before Google Play approval. Play Integrity only reliably attests
 * Play-installed builds and was intentionally removed for the pre-Play sideload path.
 *
 * Debug emulator/CI builds can inject FIREBASE_APPCHECK_DEBUG_TOKEN for the debug provider.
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
            // CRITICAL: MUST use commit() instead of apply() so the secret is written
            // synchronously before DebugAppCheckProviderFactory reads it.
            prefs.edit()
                .putString(DEBUG_SECRET_KEY, debugToken)
                .commit()
            Log.d(TAG, "App Check debug secret configured successfully.")

            val key = "debug:$debugToken"
            if (installedProviderKey != key) {
                firstAppCheckFailure = null
                lastAppCheckFailure = null
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    ObservingAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
                )
                installedProviderKey = key
            }
            activeAppCheckProviderLabel = "Debug Token (emulator)"
            activeAppCheckMeta = "v${BuildConfig.VERSION_NAME} · app=…$appIdTail"
            Log.d(TAG, "DebugAppCheckProviderFactory installed.")
            warmAppCheckTokenAsync()
            return
        }

        // Compile-time R.string keeps the key linked through R8/shrinker (see keep.xml).
        val siteKey = try {
            context.getString(R.string.recaptcha_site_key).trim()
        } catch (_: Exception) {
            ""
        }
        if (siteKey.isNotBlank()) {
            val key = "recaptcha:$siteKey"
            if (installedProviderKey != key) {
                firstAppCheckFailure = null
                lastAppCheckFailure = null
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    ObservingAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                )
                installedProviderKey = key
            }
            activeAppCheckProviderLabel = if (BuildConfig.DEBUG) {
                "reCAPTCHA Enterprise (debug-device)"
            } else {
                "reCAPTCHA Enterprise (release)"
            }
            activeAppCheckMeta =
                "v${BuildConfig.VERSION_NAME} · key=${siteKey.take(8)}… · app=…$appIdTail"
            Log.d(
                TAG,
                "RecaptchaAppCheckProviderFactory installed ($activeAppCheckProviderLabel · $activeAppCheckMeta)."
            )
            warmAppCheckTokenAsync()
        } else if (BuildConfig.DEBUG) {
            Log.w(
                TAG,
                "No debug token extra and no recaptcha_site_key found; falling back to DebugAppCheckProviderFactory."
            )
            if (installedProviderKey != "debug:auto") {
                firstAppCheckFailure = null
                lastAppCheckFailure = null
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    ObservingAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
                )
                installedProviderKey = "debug:auto"
            }
            activeAppCheckProviderLabel = "Debug Auto (unregistered)"
            activeAppCheckMeta = "v${BuildConfig.VERSION_NAME} · app=…$appIdTail"
            warmAppCheckTokenAsync()
        } else {
            activeAppCheckProviderLabel = "missing recaptcha_site_key"
            activeAppCheckMeta = "v${BuildConfig.VERSION_NAME} · app=…$appIdTail"
            Log.e(TAG, "recaptcha_site_key string resource not found or blank in package.")
        }
    } catch (e: Exception) {
        activeAppCheckProviderLabel = "init error: ${e.localizedMessage ?: e.javaClass.simpleName}"
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

/**
 * Prefetch a cached App Check token once after provider install so the first AI request
 * does not stampede reCAPTCHA assessments.
 */
private fun warmAppCheckTokenAsync() {
    if (!warmStarted.compareAndSet(false, true)) return
    try {
        FirebaseAppCheck.getInstance()
            .getAppCheckToken(false)
            .addOnSuccessListener { token ->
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

private fun rateLimitedResult(now: Long = System.currentTimeMillis()): AppCheckTokenResult? {
    val limitedUntil = rateLimitedUntilMs.get()
    if (limitedUntil <= now) return null
    val waitSec = ((limitedUntil - now + 999) / 1000).coerceAtLeast(1)
    return AppCheckTokenResult(
        token = null,
        expireTimeMillis = 0L,
        fromCache = false,
        errorMessage = "App Check temporarily rate-limited. Retry in ${waitSec}s."
    )
}

private fun isFreshToken(expireTimeMillis: Long, now: Long = System.currentTimeMillis()): Boolean {
    return expireTimeMillis == 0L || expireTimeMillis > now + TOKEN_SKEW_MS
}

/**
 * Returns a usable App Check token using the SDK cache whenever possible.
 * Concurrent callers share a single in-flight request (single-flight) to avoid
 * reCAPTCHA "Too many attempts" storms.
 *
 * The rate-limit cooldown applies to every caller, including cache-first chat
 * and diagnosis. No new provider request starts until that cooldown ends.
 *
 * @param forceRefresh only set true after Firebase backend rejected a previously minted token
 */
suspend fun ensureAppCheckToken(
    forceRefresh: Boolean = false,
    timeoutMs: Long = DEFAULT_TOKEN_TIMEOUT_MS
): AppCheckTokenResult {
    inFlightToken.get()?.let { return awaitShared(it, timeoutMs) }

    // Chat and diagnosis always pass forceRefresh=false. Honor the cooldown
    // before any new getAppCheckToken. A cache miss still reaches the provider.
    rateLimitedResult()?.let { return it }

    val shared = tokenMutex.withLock {
        val existing = inFlightToken.get()
        if (existing != null) return@withLock existing
        if (rateLimitedResult() != null) return@withLock null
        startSharedTokenFetch(forceRefresh = forceRefresh, timeoutMs = timeoutMs)
    }
    if (shared == null) {
        return rateLimitedResult() ?: AppCheckTokenResult(
            token = null,
            expireTimeMillis = 0L,
            fromCache = false,
            errorMessage = "App Check temporarily rate-limited."
        )
    }
    return awaitShared(shared, timeoutMs)
}

/**
 * Token exchange outlives the caller. Leaving AI Chat cancels the waiter and
 * must not publish that cancellation as an App Check failure for other waiters.
 */
private fun startSharedTokenFetch(
    forceRefresh: Boolean,
    timeoutMs: Long
): Deferred<AppCheckTokenResult> {
    val created = appCheckTokenScope.async {
        try {
            fetchAppCheckToken(forceRefresh = forceRefresh, timeoutMs = timeoutMs)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppCheckTokenResult(
                token = null,
                expireTimeMillis = 0L,
                fromCache = false,
                errorMessage = e.localizedMessage ?: e.javaClass.simpleName
            )
        }
    }
    inFlightToken.set(created)
    created.invokeOnCompletion {
        inFlightToken.compareAndSet(created, null)
    }
    return created
}

private suspend fun awaitShared(
    existing: Deferred<AppCheckTokenResult>,
    timeoutMs: Long
): AppCheckTokenResult {
    // The shared fetch already times out at timeoutMs, but it starts on another
    // dispatcher. Wait slightly longer so this caller observes that result
    // instead of racing a second timeout. Timing out does not cancel the fetch.
    try {
        return withTimeoutOrNull(timeoutMs + 1_000L) { existing.await() }
            ?: AppCheckTokenResult(null, 0L, false, "App Check token wait timed out")
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        return AppCheckTokenResult(
            token = null,
            expireTimeMillis = 0L,
            fromCache = false,
            errorMessage = e.localizedMessage ?: e.javaClass.simpleName
        )
    }
}

private suspend fun fetchAppCheckToken(
    forceRefresh: Boolean,
    timeoutMs: Long
): AppCheckTokenResult {
    rateLimitedResult()?.let { return it }

    if (!forceRefresh) {
        val cached = requestTokenOnce(forceRefresh = false, timeoutMs = timeoutMs)
        if (cached.isSuccess) {
            if (isFreshToken(cached.expireTimeMillis)) return cached.copy(fromCache = true)
            // SDK returned a token inside the skew window. A second call with the
            // same forceRefresh=false flag would hand that token back unchanged.
        } else {
            if (isRateLimitMessage(cached.errorMessage)) {
                rateLimitedUntilMs.set(System.currentTimeMillis() + RATE_LIMIT_COOLDOWN_MS)
            }
            // Timeouts and other errors must not start another getAppCheckToken.
            // withTimeoutOrNull does not cancel the Firebase Task still in flight.
            return cached
        }
    }

    rateLimitedResult()?.let { return it }

    val fresh = requestTokenOnce(forceRefresh = true, timeoutMs = timeoutMs)
    if (!fresh.isSuccess) {
        if (isRateLimitMessage(fresh.errorMessage)) {
            rateLimitedUntilMs.set(System.currentTimeMillis() + RATE_LIMIT_COOLDOWN_MS)
        }
        return fresh
    }
    if (!isFreshToken(fresh.expireTimeMillis)) {
        return fresh.copy(
            token = null,
            fromCache = false,
            errorMessage = "App Check token expires within ${TOKEN_SKEW_MS / 1000}s"
        )
    }
    rateLimitedUntilMs.set(0L)
    return fresh
}

private suspend fun requestTokenOnce(
    forceRefresh: Boolean,
    timeoutMs: Long
): AppCheckTokenResult {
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
        } catch (e: CancellationException) {
            throw e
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
 * Surfaces the true underlying App Check attestation failure when a Firebase AI call returns
 * HTTP 401/403, preferring the captured first-call error before RetryManager masks subsequent
 * probes behind "Too many attempts.". Never force-refreshes.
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
    val last = lastDiagnoseAtMs.get()
    if (now - last < DIAGNOSE_COOLDOWN_MS) {
        val limited = rateLimitedUntilMs.get()
        return if (limited > now) {
            "$header · rate-limited (cooldown active)"
        } else {
            "$header · diagnosis cooldown active"
        }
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
