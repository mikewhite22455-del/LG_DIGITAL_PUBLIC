package com.example.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ViaBtcPartnerTest {
    @Test fun referralGoesToViaBtcSignup() {
        val partner = ExchangeAffiliateCatalog.miningPoolPartners.single { it.id == "viabtc" }
        assertTrue(partner.isAffiliateActive)
        assertEquals("https://www.viabtc.com/signup?refer=2383321", partner.targetUrl)
    }
}
