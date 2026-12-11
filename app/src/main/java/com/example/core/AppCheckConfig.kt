package com.example.core

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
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
private var installedProviderKey: String? = null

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
        } else if (BuildConfig.DEBUG) {
            Log.w(TAG, "No debug token extra and no recaptcha_site_key found; falling back to DebugAppCheckProviderFactory.")
            if (installedProviderKey != "debug:auto") {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                installedProviderKey = "debug:auto"
            }
            activeAppCheckProviderLabel = "Debug Auto (unregistered)"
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
 * Probes FirebaseAppCheck directly when an App Check HTTP 403 surfaces so the real underlying
 * attestation failure (e.g. reCAPTCHA error, site key mismatch, or network block) is visible.
 */
suspend fun diagnoseAppCheckTokenFailure(): String {
    val provider = activeAppCheckProviderLabel
    return withTimeoutOrNull(8_000L) {
        suspendCancellableCoroutine { cont ->
            try {
                FirebaseAppCheck.getInstance()
                    .getAppCheckToken(true)
                    .addOnSuccessListener { token ->
                        val summary = if (token.token.isNotBlank()) {
                            "Provider=$provider (token minted locally; rejected by backend)"
                        } else {
                            "Provider=$provider (empty token)"
                        }
                        if (cont.isActive) cont.resume(summary)
                    }
                    .addOnFailureListener { err ->
                        val detail = err.localizedMessage ?: err.javaClass.simpleName
                        Log.e(TAG, "App Check force-refresh probe failed ($provider): $detail", err)
                        if (cont.isActive) cont.resume("Provider=$provider · $detail")
                    }
            } catch (e: Exception) {
                val detail = e.localizedMessage ?: e.javaClass.simpleName
                if (cont.isActive) cont.resume("Provider=$provider · $detail")
            }
        }
    } ?: "Provider=$provider · App Check probe timed out"
}


