package com.example.data.remote

import java.util.Locale

// A fixed allowlist: never put Firebase messages, payloads, or tokens on screen.
internal fun verificationDiagnostic(error: Throwable): String {
    val details = generateSequence(error) { it.cause }
        .take(6)
        .map { "${it.javaClass.simpleName} ${it.message.orEmpty()}".lowercase(Locale.ROOT) }
        .joinToString(" ")
    return when {
        "api_key_service_blocked" in details -> "API_KEY_SERVICE_BLOCKED"
        "api_key_android_app_blocked" in details -> "API_KEY_ANDROID_APP_BLOCKED"
        "api_key_invalid" in details -> "API_KEY_INVALID"
        "too many attempts" in details || Regex("\\b429\\b").containsMatchIn(details) -> "RATE_LIMITED"
        "timeout" in details || "timed out" in details -> "TIMEOUT"
        "unknownhost" in details || "networkexception" in details ||
            "unable to resolve host" in details || "network error" in details -> "NETWORK"
        "no appcheckprovider" in details || "no app check provider" in details -> "NO_PROVIDER"
        "attestation failed" in details -> "ATTESTATION_FAILED"
        "failed to get a recaptcha token" in details || "recaptchaexception" in details -> "RECAPTCHA_FAILED"
        Regex("\\b403\\b").containsMatchIn(details) -> "HTTP_403"
        Regex("\\b401\\b").containsMatchIn(details) -> "HTTP_401"
        Regex("\\b400\\b").containsMatchIn(details) -> "HTTP_400"
        "app check token is invalid" in details -> "INVALID_TOKEN"
        else -> "UNCLASSIFIED"
    }
}
