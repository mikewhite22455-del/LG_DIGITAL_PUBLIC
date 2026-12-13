package com.example.core

/**
 * Pure App Check message helpers (no Android / Firebase runtime dependency)
 * so unit tests and shared diagnostics stay deterministic.
 */
data class AppCheckTokenResult(
    val token: String?,
    val expireTimeMillis: Long,
    val fromCache: Boolean,
    val errorMessage: String? = null
) {
    val isSuccess: Boolean get() = !token.isNullOrBlank() && errorMessage == null
}

fun isAppCheckFailureMessage(message: String?): Boolean {
    val text = message.orEmpty().lowercase()
    return "app check" in text || "appcheck" in text || "attestation" in text
}

fun isRateLimitMessage(message: String?): Boolean {
    val text = message.orEmpty().lowercase()
    return "too many attempts" in text ||
        "too many requests" in text ||
        "rate limit" in text ||
        "resource exhausted" in text ||
        "resource_exhausted" in text ||
        "throttl" in text ||
        Regex("""\b429\b""").containsMatchIn(text)
}

internal fun usesPlayIntegrity(installer: String?): Boolean = installer == "com.android.vending"
