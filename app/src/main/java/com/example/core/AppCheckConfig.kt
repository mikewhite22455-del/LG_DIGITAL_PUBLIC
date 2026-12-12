package com.example.core

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.AppCheckToken
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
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

/** Soft refresh uses the SDK cache; never force-refresh unless the backend rejected a token. */
private const val DEFAULT_TOKEN_TIMEOUT_MS = 12_000L
private const val DIAGNOSE_COOLDOWN_MS = 60_000L
private const val RATE_LIMIT_COOLDOWN_MS = 120_000L
private const val TOKEN_SKEW_MS = 60_000L

@Volatile
var activeAppCheckProviderLabel: String = "uninitialized"
    private set

@Volatile
private var installedProviderKey: String? = null

private val tokenMutex = Mutex()
private val inFlightToken = AtomicReference<CompletableDeferred<AppCheckTokenResult>?>(null)
private val lastDiagnoseAtMs = AtomicLong(0L)
private val rateLimitedUntilMs = AtomicLong(0L)
private val warmStarted = AtomicBoolean(false)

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
        if (FirebaseApp.getApps(context).isEmpty()) {
            val initialized = FirebaseApp.initializeApp(context)
            if (initialized == null) {
                activeAppCheckProviderLabel = "FirebaseApp missing"
                Log.w(TAG, "FirebaseApp not initialized (google-services.json missing).")
                return
            }
        }

        val debugToken = if (BuildConfig.DEBUG) intent?.getStringExtra(DEBUG_TOKEN_EXTRA) else null
        if (BuildConfig.DEBUG && !debugToken.isNullOrEmpty()) {
            val persistenceKey = FirebaseApp.getInstance().persistenceKey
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
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                installedProviderKey = key
            }
            activeAppCheckProviderLabel = "Debug Token (emulator)"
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
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                )
                installedProviderKey = key
            }
            activeAppCheckProviderLabel = if (BuildConfig.DEBUG) {
                "reCAPTCHA Enterprise (debug-device)"
            } else {
                "reCAPTCHA Enterprise (release)"
            }
            Log.d(TAG, "RecaptchaAppCheckProviderFactory installed ($activeAppCheckProviderLabel).")
            warmAppCheckTokenAsync()
        } else if (BuildConfig.DEBUG) {
            Log.w(TAG, "No debug token extra and no recaptcha_site_key found; falling back to DebugAppCheckProviderFactory.")
            if (installedProviderKey != "debug:auto") {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                installedProviderKey = "debug:auto"
            }
            activeAppCheckProviderLabel = "Debug Auto (unregistered)"
            warmAppCheckTokenAsync()
        } else {
            activeAppCheckProviderLabel = "missing recaptcha_site_key"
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
                val detail = err.localizedMessage ?: err.javaClass.simpleName
                Log.w(TAG, "App Check warm token failed ($activeAppCheckProviderLabel): $detail")
                if (isRateLimitMessage(detail)) {
                    rateLimitedUntilMs.set(System.currentTimeMillis() + RATE_LIMIT_COOLDOWN_MS)
                }
            }
    } catch (e: Exception) {
        Log.w(TAG, "App Check warm token threw", e)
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
    if (limitedUntil > now && forceRefresh) {
        val waitSec = ((limitedUntil - now + 999) / 1000).coerceAtLeast(1)
        return AppCheckTokenResult(
            token = null,
            expireTimeMillis = 0L,
            fromCache = false,
            errorMessage = "App Check temporarily rate-limited. Retry in ${waitSec}s."
        )
    }

    // Fast path: reuse an in-flight request.
    inFlightToken.get()?.let { existing ->
        return withTimeoutOrNull(timeoutMs) { existing.await() }
            ?: AppCheckTokenResult(null, 0L, false, "App Check token wait timed out")
    }

    return tokenMutex.withLock {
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
    // Prefer cached token first even when a soft refresh was requested.
    if (!forceRefresh) {
        val cached = requestTokenOnce(forceRefresh = false, timeoutMs = timeoutMs)
        if (cached.isSuccess) {
            val stillFresh = cached.expireTimeMillis == 0L ||
                cached.expireTimeMillis > System.currentTimeMillis() + TOKEN_SKEW_MS
            if (stillFresh) return cached.copy(fromCache = true)
        } else if (isRateLimitMessage(cached.errorMessage)) {
            rateLimitedUntilMs.set(System.currentTimeMillis() + RATE_LIMIT_COOLDOWN_MS)
            return cached
        }
    }

    val fresh = requestTokenOnce(forceRefresh = forceRefresh, timeoutMs = timeoutMs)
    if (!fresh.isSuccess && isRateLimitMessage(fresh.errorMessage)) {
        rateLimitedUntilMs.set(System.currentTimeMillis() + RATE_LIMIT_COOLDOWN_MS)
    } else if (fresh.isSuccess) {
        rateLimitedUntilMs.set(0L)
    }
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
 * Safe diagnostic probe used when AI/backend returns an App Check rejection.
 * Never force-refreshes (that caused "Too many attempts" storms) and is cooldown-gated.
 */
suspend fun diagnoseAppCheckTokenFailure(): String {
    val provider = activeAppCheckProviderLabel
    val now = System.currentTimeMillis()
    val last = lastDiagnoseAtMs.get()
    if (now - last < DIAGNOSE_COOLDOWN_MS) {
        val limited = rateLimitedUntilMs.get()
        return if (limited > now) {
            "Provider=$provider · rate-limited (cooldown active)"
        } else {
            "Provider=$provider · diagnosis cooldown active"
        }
    }
    lastDiagnoseAtMs.set(now)

    val result = ensureAppCheckToken(forceRefresh = false, timeoutMs = 8_000L)
    return when {
        result.isSuccess ->
            "Provider=$provider (token cached locally; backend rejected prior attestation)"
        isRateLimitMessage(result.errorMessage) ->
            "Provider=$provider · Too many attempts (cooldown ${RATE_LIMIT_COOLDOWN_MS / 1000}s)"
        else ->
            "Provider=$provider · ${result.errorMessage ?: "unknown App Check failure"}"
    }
}
