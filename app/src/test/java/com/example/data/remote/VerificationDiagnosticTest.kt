package com.example.data.remote

import org.junit.Assert.assertEquals
import org.junit.Test

class VerificationDiagnosticTest {
    @Test fun classifiesNestedKeyDenialBeforeGenericHttpStatus() {
        val error = IllegalStateException("provider failed", Exception("403 API_KEY_SERVICE_BLOCKED"))
        assertEquals("API_KEY_SERVICE_BLOCKED", verificationDiagnostic(error))
    }

    @Test fun neverEchoesUnknownErrorText() {
        assertEquals("UNCLASSIFIED", verificationDiagnostic(Exception("secret-looking query and token contents")))
    }

    @Test fun classifiesFirebaseAiInvalidToken() {
        assertEquals("INVALID_TOKEN", verificationDiagnostic(Exception("Firebase App Check token is invalid.")))
    }
}
