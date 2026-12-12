package com.example.core

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.AppCheckProvider
import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.AppCheckToken
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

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

/**
 * Thin pass-through wrapper around Firebase's real AppCheckProviderFactory that records the
 * exact first token failure BEFORE Firebase's internal RetryManager enters 24-hour exponential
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
                }.addOnFailureListener { err ->
                    val msg = buildErrorSummary(err)
                    lastAppCheckFailure = msg
                    if (firstAppCheckFailure == null &&
                        !msg.contains("too many attempts", ignoreCase = true)
                    ) {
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
 * - In debug builds launched by an emulator/CI harness with FIREBASE_APPCHECK_DEBUG_TOKEN,
 *   persists the debug token synchronously via commit() and installs DebugAppCheckProviderFactory.
 * - In release builds AND debug APKs installed directly on physical devices (where no debug
 *   token extra is supplied), installs RecaptchaAppCheckProviderFactory with the provisioned
 *   recaptcha_site_key so real phones pass App Check attestation cleanly.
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
            return
        }

        val resId = context.resources.getIdentifier(
            RECAPTCHA_SITE_KEY_RES,
            "string",
            context.packageName
        )
        val siteKey = if (resId != 0) context.getString(resId).trim() else ""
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
            activeAppCheckMeta = "v${BuildConfig.VERSION_NAME} · key=${siteKey.take(8)}… · app=…$appIdTail"
            Log.d(TAG, "RecaptchaAppCheckProviderFactory installed ($activeAppCheckProviderLabel · $activeAppCheckMeta).")
        } else if (BuildConfig.DEBUG) {
            Log.w(TAG, "No debug token extra and no recaptcha_site_key found; falling back to DebugAppCheckProviderFactory.")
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
 * Surfaces the true underlying App Check attestation failure when a Firebase AI call returns
 * HTTP 401/403, preferring the captured first-call error before RetryManager masks subsequent
 * probes behind "Too many attempts.".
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
    if (!recordedLast.isNullOrBlank() &&
        !recordedLast.contains("too many attempts", ignoreCase = true)
    ) {
        return "$header · $recordedLast"
    }

    return withTimeoutOrNull(8_000L) {
        suspendCancellableCoroutine { cont ->
            try {
                FirebaseAppCheck.getInstance()
                    .getAppCheckToken(true)
                    .addOnSuccessListener { token ->
                        val summary = if (token.token.isNotBlank()) {
                            "$header (token minted locally; rejected by backend)"
                        } else {
                            "$header (empty token)"
                        }
                        if (cont.isActive) cont.resume(summary)
                    }
                    .addOnFailureListener { err ->
                        val detail = firstAppCheckFailure ?: buildErrorSummary(err)
                        Log.e(TAG, "App Check force-refresh probe failed ($header): $detail", err)
                        if (cont.isActive) cont.resume("$header · $detail")
                    }
            } catch (e: Exception) {
                val detail = firstAppCheckFailure ?: buildErrorSummary(e)
                if (cont.isActive) cont.resume("$header · $detail")
            }
        }
    } ?: "$header · App Check probe timed out"
}


