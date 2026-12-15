package com.example.core

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.example.BuildConfig
import com.example.data.NiceHashPortalCatalog

/**
 * Privacy-safe diagnostic snapshot sent only when the user explicitly taps
 * "Send Support Diagnostics" or "Copy Diagnostics" in Secure Settings.
 * Never includes exchange API keys, secrets, account balances, or wallet addresses.
 */
data class SupportDiagnosticsSnapshot(
    val appVersionName: String,
    val appVersionCode: Int,
    val applicationId: String,
    val androidRelease: String,
    val androidSdkInt: Int,
    val deviceManufacturer: String,
    val deviceModel: String,
    val installChannel: String,
    val appCheckProvider: String,
    val configuredExchangeCount: Int,
    val cloudSyncSignedIn: Boolean,
    val biometricLockEnabled: Boolean,
    val autoVerifyExchangesEnabled: Boolean,
    val lastStatusNote: String? = null
)

object SupportDiagnostics {

    fun collect(
        context: Context,
        configuredExchangeCount: Int,
        cloudSyncSignedIn: Boolean,
        biometricLockEnabled: Boolean,
        autoVerifyExchangesEnabled: Boolean,
        lastStatusNote: String? = null
    ): SupportDiagnosticsSnapshot {
        val installerPkg = readInstallerPackage(context)
        val channel = when (installerPkg) {
            "com.android.vending" -> "Google Play"
            null -> "Direct APK / Sideload"
            else -> "External Installer ($installerPkg)"
        }
        return SupportDiagnosticsSnapshot(
            appVersionName = BuildConfig.VERSION_NAME,
            appVersionCode = BuildConfig.VERSION_CODE,
            applicationId = BuildConfig.APPLICATION_ID,
            androidRelease = Build.VERSION.RELEASE ?: "unknown",
            androidSdkInt = Build.VERSION.SDK_INT,
            deviceManufacturer = Build.MANUFACTURER ?: "unknown",
            deviceModel = Build.MODEL ?: "unknown",
            installChannel = channel,
            appCheckProvider = activeAppCheckProviderLabel,
            configuredExchangeCount = configuredExchangeCount.coerceAtLeast(0),
            cloudSyncSignedIn = cloudSyncSignedIn,
            biometricLockEnabled = biometricLockEnabled,
            autoVerifyExchangesEnabled = autoVerifyExchangesEnabled,
            lastStatusNote = sanitizeStatusNote(lastStatusNote)
        )
    }

    fun buildReportText(snapshot: SupportDiagnosticsSnapshot): String {
        val cleanModel = listOf(snapshot.deviceManufacturer.trim(), snapshot.deviceModel.trim())
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { "Android device" }

        return buildString {
            appendLine("Describe what happened (optional):")
            appendLine("[Write a quick note here]")
            appendLine()
            appendLine("--- LG DIGITAL SUPPORT DIAGNOSTICS (NO SECRETS INCLUDED) ---")
            appendLine("App Version: v${snapshot.appVersionName} (code ${snapshot.appVersionCode})")
            appendLine("Package: ${snapshot.applicationId}")
            appendLine("Android OS: Android ${snapshot.androidRelease} (API ${snapshot.androidSdkInt})")
            appendLine("Device: $cleanModel")
            appendLine("Install Channel: ${snapshot.installChannel}")
            appendLine("App Check Provider: ${snapshot.appCheckProvider}")
            appendLine("Linked Exchanges (count only): ${snapshot.configuredExchangeCount}")
            appendLine("Cloud Sync: ${if (snapshot.cloudSyncSignedIn) "Google Sign-In Active" else "Local Paper Profile"}")
            appendLine("Biometric Lock: ${if (snapshot.biometricLockEnabled) "Enabled" else "Off"}")
            appendLine("Auto-Verify Exchanges: ${if (snapshot.autoVerifyExchangesEnabled) "Enabled" else "Off"}")
            snapshot.lastStatusNote?.takeIf { it.isNotBlank() }?.let { note ->
                appendLine("Recent Status Note: $note")
            }
            appendLine("Privacy Guarantee: No API keys, secrets, balances, or wallet addresses are included.")
        }
    }

    fun buildEmailSubject(snapshot: SupportDiagnosticsSnapshot): String =
        "LG Digital Support Diagnostics — v${snapshot.appVersionName} (${snapshot.appVersionCode})"

    /**
     * Strips anything resembling a long token/key or multi-line payload from status notes
     * so diagnostics remain strictly non-sensitive.
     */
    internal fun sanitizeStatusNote(raw: String?): String? {
        val trimmed = raw?.replace(Regex("[\\r\\n]+"), " ")?.trim().orEmpty()
        if (trimmed.isBlank()) return null
        val redacted = trimmed.replace(Regex("[A-Za-z0-9+/=_-]{32,}"), "[REDACTED]")
        return redacted.take(180)
    }

    fun copyReportToClipboard(context: Context, reportText: String): Boolean {
        return runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: return false
            clipboard.setPrimaryClip(ClipData.newPlainText("LG Digital Diagnostics", reportText))
            true
        }.getOrDefault(false)
    }

    /**
     * Launches the user's email app addressed to support@lg-digital.ca with diagnostics pre-filled.
     * Returns true if an email client opened, or false if copied to clipboard as a fallback.
     */
    fun openDiagnosticsEmail(
        context: Context,
        snapshot: SupportDiagnosticsSnapshot
    ): Boolean {
        val subject = buildEmailSubject(snapshot)
        val body = buildReportText(snapshot)
        val mailtoUri = Uri.Builder()
            .scheme("mailto")
            .opaquePart(NiceHashPortalCatalog.SUPPORT_EMAIL)
            .build()
        val intent = Intent(Intent.ACTION_SENDTO, mailtoUri).apply {
            putExtra(Intent.EXTRA_EMAIL, arrayOf(NiceHashPortalCatalog.SUPPORT_EMAIL))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        return try {
            context.startActivity(Intent.createChooser(intent, "Send diagnostics to ${NiceHashPortalCatalog.SUPPORT_EMAIL}"))
            true
        } catch (_: ActivityNotFoundException) {
            copyReportToClipboard(context, body)
            false
        } catch (_: SecurityException) {
            copyReportToClipboard(context, body)
            false
        }
    }

    private fun readInstallerPackage(context: Context): String? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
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
    }
}
