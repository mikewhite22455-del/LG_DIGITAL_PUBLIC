package com.example.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppCheckConfigTest {
    @Test
    fun `only Play installs select Play Integrity`() {
        assertTrue(usesPlayIntegrity("com.android.vending"))
        assertFalse(usesPlayIntegrity(null))
        assertFalse(usesPlayIntegrity("com.sec.android.app.myfiles"))
        assertFalse(usesPlayIntegrity("com.android.packageinstaller"))
    }


    @Test
    fun `detects app check failure phrases`() {
        assertTrue(isAppCheckFailureMessage("Firebase App Check token is invalid."))
        assertTrue(isAppCheckFailureMessage("APPCHECK attestation failed"))
        assertTrue(isAppCheckFailureMessage("App attestation rejected by backend"))
        assertFalse(isAppCheckFailureMessage("Quota exceeded for model"))
        assertFalse(isAppCheckFailureMessage(null))
    }

    @Test
    fun `detects rate limit phrases including too many attempts`() {
        assertTrue(isRateLimitMessage("Too many attempts."))
        assertTrue(isRateLimitMessage("HTTP 429"))
        assertTrue(isRateLimitMessage("RESOURCE_EXHAUSTED"))
        assertTrue(isRateLimitMessage("Requests throttled"))
        assertTrue(isRateLimitMessage("Provider=reCAPTCHA Enterprise (release) · Too many attempts."))
        assertTrue(isRateLimitMessage("RESOURCE_EXHAUSTED: rate limit"))
        assertTrue(isRateLimitMessage("too many requests"))
        assertFalse(isRateLimitMessage("Firebase App Check token is invalid."))
        assertFalse(isRateLimitMessage(null))
    }

    @Test
    fun `token result success requires non-blank token and no error`() {
        assertTrue(
            AppCheckTokenResult(
                token = "abc",
                expireTimeMillis = 1L,
                fromCache = true
            ).isSuccess
        )
        assertFalse(
            AppCheckTokenResult(
                token = " ",
                expireTimeMillis = 1L,
                fromCache = false
            ).isSuccess
        )
        assertFalse(
            AppCheckTokenResult(
                token = "abc",
                expireTimeMillis = 1L,
                fromCache = false,
                errorMessage = "Too many attempts"
            ).isSuccess
        )
    }
}
