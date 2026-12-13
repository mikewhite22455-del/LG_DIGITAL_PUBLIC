package com.example.core

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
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
import java.security.MessageDigest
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
private val inFlightToken = AtomicReference<CompletableDeferred<AppCheckTokenResult>?>(null)
private val lastDiagnoseAtMs = AtomicLong(0L)
private val rateLimitedUntilMs = AtomicLong(0L)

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

@Suppress("DEPRECATION")
private fun readSigningCertSha1Prefix(context: Context): String {
    return runCatching {
        val pm = context.packageManager
        val sigBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            val signingInfo = info.signingInfo
            val sigs = if (signingInfo?.hasMultipleSigners() == true) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo?.signingCertificateHistory
            }
            sigs?.firstOrNull()?.toByteArray()
        } else {
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
            info.signatures?.firstOrNull()?.toByteArray()
        } ?: return@runCatching "unknown"
        val digest = MessageDigest.getInstance("SHA-1").digest(sigBytes)
        digest.take(4).joinToString("") { "%02X".format(it) }
    }.getOrDefault("unknown")
}

/**
 * Configures Firebase App Check before Compose UI, ViewModels, or Firebase AI calls execute.
 *
 * Select the attestation provider once by installation source, never by token failure.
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
        val certPrefix = readSigningCertSha1Prefix(context)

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
                rateLimitedUntilMs.set(0L)
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    ObservingAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
                )
                installedProviderKey = key
            }
            activeAppCheckProviderLabel = "Debug Token (emulator)"
            activeAppCheckMeta = "v${BuildConfig.VERSION_NAME} · app=…$appIdTail · cert=$certPrefix"
            Log.d(TAG, "DebugAppCheckProviderFactory installed.")
            return
        }

        val installer = try {
            if (Build.VERSION.SDK_INT >= 30) {
                context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getInstallerPackageName(context.packageName)
            }
        } catch (_: PackageManager.NameNotFoundException) {
            null
        } catch (_: SecurityException) {
            null
        }

        if (usesPlayIntegrity(installer)) {
            val key = "play_integrity"
            if (installedProviderKey != key) {
                firstAppCheckFailure = null
                lastAppCheckFailure = null
                rateLimitedUntilMs.set(0L)
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    ObservingAppCheckProviderFactory(
                        PlayIntegrityAppCheckProviderFactory.getInstance()
                    )
                )
                installedProviderKey = key
            }
            activeAppCheckProviderLabel = if (BuildConfig.DEBUG) {
                "Play Integrity (debug-device)"
            } else {
                "Play Integrity (release)"
            }
            activeAppCheckMeta = "v${BuildConfig.VERSION_NAME} · app=…$appIdTail · cert=$certPrefix"
            Log.d(
                TAG,
                "PlayIntegrityAppCheckProviderFactory installed ($activeAppCheckProviderLabel · $activeAppCheckMeta)."
            )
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
                rateLimitedUntilMs.set(0L)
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
                "v${BuildConfig.VERSION_NAME} · key=${siteKey.take(8)}… · app=…$appIdTail · cert=$certPrefix"
            Log.d(
                TAG,
                "RecaptchaAppCheckProviderFactory installed ($activeAppCheckProviderLabel · $activeAppCheckMeta)."
            )
        } else if (BuildConfig.DEBUG) {
            Log.w(
                TAG,
                "No debug token extra and no recaptcha_site_key found; falling back to DebugAppCheckProviderFactory."
            )
            if (installedProviderKey != "debug:auto") {
                firstAppCheckFailure = null
                lastAppCheckFailure = null
                rateLimitedUntilMs.set(0L)
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    ObservingAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
                )
                installedProviderKey = "debug:auto"
            }
            activeAppCheckProviderLabel = "Debug Auto (unregistered)"
            activeAppCheckMeta = "v${BuildConfig.VERSION_NAME} · app=…$appIdTail · cert=$certPrefix"
        } else {
            activeAppCheckProviderLabel = "missing recaptcha_site_key"
            activeAppCheckMeta = "v${BuildConfig.VERSION_NAME} · app=…$appIdTail · cert=$certPrefix"
            Log.e(TAG, "recaptcha_site_key string resource not found or blank in package.")
        }
    } catch (e: Exception) {
        activeAppCheckProviderLabel = "init error: ${e.localizedMessage ?: e.javaClass.simpleName}"
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

/**
 * Returns a usable App Check token using the SDK cache whenever possible.
 * Concurrent callers share a single in-flight request (single-flight) to avoid
 * reCAPTCHA "Too many attempts" storms.
 *
 * @param forceRefresh only set true after Firebase backend rejected a previously minted token
 */
suspend fun ensureAppCheckToken(
    forceRefresh: Boolean = false,
    timeoutMs: Long = DEFAULT_TOKEN_TIMEOUT_MS
): AppCheckTokenResult {
    val now = System.currentTimeMillis()
    val limitedUntil = rateLimitedUntilMs.get()
    if (limitedUntil > now) {
        val waitSec = ((limitedUntil - now + 999) / 1000).coerceAtLeast(1)
        val rootCause = firstAppCheckFailure
        val msg = if (!rootCause.isNullOrBlank()) {
            "$rootCause (cooldown ${waitSec}s)"
        } else {
            "App Check temporarily rate-limited. Retry in ${waitSec}s."
        }
        return AppCheckTokenResult(
            token = null,
            expireTimeMillis = 0L,
            fromCache = false,
            errorMessage = msg
        )
    }

    inFlightToken.get()?.let { existing ->
        return withTimeoutOrNull(timeoutMs) { existing.await() }
            ?: AppCheckTokenResult(null, 0L, false, "App Check token wait timed out")
    }

    return tokenMutex.withLock {
        if (rateLimitedUntilMs.get() > System.currentTimeMillis()) {
            return@withLock AppCheckTokenResult(null, 0L, false, "App Check temporarily rate-limited. Please retry later.")
        }
        inFlightToken.get()?.let { existing ->
            return@withLock withTimeoutOrNull(timeoutMs) { existing.await() }
                ?: AppCheckTokenResult(null, 0L, false, "App Check token wait timed out")
        }

        val deferred = CompletableDeferred<AppCheckTokenResult>()
        inFlightToken.set(deferred)
        try {
            val result = fetchAppCheckToken(forceRefresh = forceRefresh, timeoutMs = timeoutMs)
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
            // Cached token is within the skew window; do not force-refresh in a storm.
            return cached.copy(fromCache = true)
        }
        if (isRateLimitMessage(cached.errorMessage)) {
            rateLimitedUntilMs.set(System.currentTimeMillis() + RATE_LIMIT_COOLDOWN_MS)
        }
        val bestError = firstAppCheckFailure ?: cached.errorMessage
        return cached.copy(errorMessage = bestError)
    }

    val fresh = requestTokenOnce(forceRefresh = true, timeoutMs = timeoutMs)
    if (!fresh.isSuccess && isRateLimitMessage(fresh.errorMessage)) {
        rateLimitedUntilMs.set(System.currentTimeMillis() + RATE_LIMIT_COOLDOWN_MS)
    } else if (fresh.isSuccess) {
        rateLimitedUntilMs.set(0L)
    }
    return if (!fresh.isSuccess && firstAppCheckFailure != null) {
        fresh.copy(errorMessage = firstAppCheckFailure)
    } else {
        fresh
    }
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
