package com.example.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SupportDiagnosticsTest {

    @Test
    fun buildReportTextIncludesCoreDiagnosticsAndExcludesSecrets() {
        val snapshot = SupportDiagnosticsSnapshot(
            appVersionName = "2.5.19",
            appVersionCode = 46,
            applicationId = "com.aistudio.lgdigital.kxrmqp",
            androidRelease = "15",
            androidSdkInt = 35,
            deviceManufacturer = "samsung",
            deviceModel = "SM-S928W",
            installChannel = "Google Play",
            appCheckProvider = "Play Integrity (release)",
            configuredExchangeCount = 2,
            cloudSyncSignedIn = true,
            biometricLockEnabled = true,
            autoVerifyExchangesEnabled = true,
            lastStatusNote = "Kraken verified"
        )

        val report = SupportDiagnostics.buildReportText(snapshot)
        assertTrue(report.contains("v2.5.19 (code 46)"))
        assertTrue(report.contains("com.aistudio.lgdigital.kxrmqp"))
        assertTrue(report.contains("Android 15 (API 35)"))
        assertTrue(report.contains("samsung SM-S928W"))
        assertTrue(report.contains("Google Play"))
        assertTrue(report.contains("Play Integrity (release)"))
        assertTrue(report.contains("Linked Exchanges (count only): 2"))
        assertTrue(report.contains("No API keys, secrets, balances, or wallet addresses are included."))
    }

    @Test
    fun sanitizeStatusNoteRedactsLongSecretLikeTokens() {
        val raw = "Auth failed for key abcdefghijklmnopqrstuvwxyz0123456789ABCDEF\nretry later"
        val sanitized = SupportDiagnostics.sanitizeStatusNote(raw).orEmpty()
        assertTrue(sanitized.contains("[REDACTED]"))
        assertFalse(sanitized.contains("abcdefghijklmnopqrstuvwxyz0123456789ABCDEF"))
        assertFalse(sanitized.contains("\n"))
    }
}
