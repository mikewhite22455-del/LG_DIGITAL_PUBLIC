package com.example.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VirtualPackageScannerMathTest {

    @Test
    fun rentalRanksPositiveEdgeFirst() {
        val offers = listOf(
            VirtualPackageScannerMath.RentalOffer("SHA256", "SHA256", "PH", 0.0004, 0.000445, 10.0, 0.005),
            VirtualPackageScannerMath.RentalOffer("SCRYPT", "Scrypt", "GH", 0.003, 0.002, 5.0, 0.005)
        )
        val ranked = VirtualPackageScannerMath.rankRentals(offers, 5)
        assertEquals(2, ranked.size)
        assertEquals("SHA256", ranked.first().algorithm)
        assertTrue(ranked.first().worthIt)
    }

    @Test
    fun easyMiningEvUsesOneInNProbability() {
        val offers = listOf(
            VirtualPackageScannerMath.EasyMiningOffer(
                id = "1",
                name = "Team Gold",
                kind = "team",
                algorithm = "SHA256ASICBOOST",
                currency = "BTC",
                priceBtc = 0.05,
                probabilityDenominator = 10.0,
                blockRewardCoin = 3.125,
                durationSec = 14400,
                available = true
            )
        )
        val ranked = VirtualPackageScannerMath.rankEasyMining(offers, 5)
        assertEquals(1, ranked.size)
        // EV = 3.125/10 = 0.3125 vs cost 0.05 → strong positive edge
        assertTrue(ranked.first().expectedRevenueBtc!! > ranked.first().costBtc)
        assertTrue(ranked.first().worthIt)
    }

    @Test
    fun rentalProjectionIncludesFees() {
        val (hours, spend, total) = VirtualPackageScannerMath.projectRentalPackage(0.001, 10.0, 0.01)
        assertTrue(hours > 0)
        assertTrue(total > spend)
    }
}
