package com.example.data.remote

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MiningTelemetryClientTest {
    @Test fun pairingTokenRequiresExactReadOnlyFormat() {
        assertTrue(MiningTelemetryClient.isValidPairingToken("lg_mr_" + "a".repeat(43)))
        assertFalse(MiningTelemetryClient.isValidPairingToken("lg_mi_" + "a".repeat(43)))
        assertFalse(MiningTelemetryClient.isValidPairingToken("lg_mr_" + "a".repeat(42)))
        assertFalse(MiningTelemetryClient.isValidPairingToken("lg_mr_" + "a".repeat(43) + "\n"))
    }
}
