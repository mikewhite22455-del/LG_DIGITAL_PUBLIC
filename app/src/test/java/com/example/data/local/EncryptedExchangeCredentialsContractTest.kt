package com.example.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the MiningPairingCard ↔ vault contract.
 * Commit 044c709 briefly deleted [EncryptedExchangeCredentials.miningTelemetryPairingToken]
 * and [EncryptedExchangeCredentialStore.saveMiningTelemetryPairingToken], which broke
 * release compiles with unresolved references in MiningPairingCard.
 */
class EncryptedExchangeCredentialsContractTest {
    @Test
    fun credentialsExposeMiningTelemetryPairingToken() {
        val empty = EncryptedExchangeCredentials()
        assertEquals("", empty.miningTelemetryPairingToken)
        assertFalse(empty.hasMiningTelemetryPairingToken)

        val token = "lg_mr_" + "a".repeat(43)
        val paired = EncryptedExchangeCredentials(miningTelemetryPairingToken = token)
        assertEquals(token, paired.miningTelemetryPairingToken)
        assertTrue(paired.hasMiningTelemetryPairingToken)
    }

    @Test
    fun storeExposesSaveMiningTelemetryPairingTokenApi() {
        // Suspend functions compile to (String, Continuation) on the JVM.
        val method = EncryptedExchangeCredentialStore::class.java.methods
            .firstOrNull { it.name == "saveMiningTelemetryPairingToken" }
        assertNotNull(
            "EncryptedExchangeCredentialStore.saveMiningTelemetryPairingToken must exist — MiningPairingCard depends on it",
            method
        )
        assertTrue(
            "saveMiningTelemetryPairingToken must accept a String token",
            method!!.parameterTypes.isNotEmpty() && method.parameterTypes[0] == String::class.java
        )
    }
}
