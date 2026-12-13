package com.example.core

import org.junit.Assert.*
import org.junit.Test

class KrakenBuyGuardTest {
    @Test fun funds() {
        assertEquals("USD", KrakenBuyGuard.quote("XXBTZUSD"))
        assertEquals("USDT", KrakenBuyGuard.quote("ETHUSDT"))
        assertNull(KrakenBuyGuard.quote("ETHBTC"))
        assertFalse(KrakenBuyGuard.funded(100.0, 20.0, 8.0, 10.0))
        assertTrue(KrakenBuyGuard.funded(100.0, 20.0, 7.0, 10.0))
        assertFalse(KrakenBuyGuard.funded(Double.NaN, 0.0, 1.0, 10.0))
    }
    @Test fun restrictedPerAccount() {
        KrakenBuyGuard.record("one","TNSR","EAccount:Invalid permissions:TNSR trading restricted for CA:ON.",100L)
        assertTrue(KrakenBuyGuard.restricted("one","tnsr",101L))
        assertFalse(KrakenBuyGuard.restricted("two","TNSR",101L))
        assertFalse(KrakenBuyGuard.restricted("one","TNSR",86400100L))
    }
}
