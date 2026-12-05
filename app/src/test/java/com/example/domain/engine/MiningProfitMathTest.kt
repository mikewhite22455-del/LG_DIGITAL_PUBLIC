package com.example.domain.engine

import org.junit.Assert.*
import org.junit.Test

class MiningProfitMathTest {
    @Test fun dailyNetSubtractsEnergyPoolFeeAndOtherCosts() {
        val r = MiningProfitMath.estimateDaily(10.0, 1000.0, 0.10, 2.0, 1.0)!!
        assertEquals(2.4, r.electricity, 0.00001)
        assertEquals(0.2, r.poolFee, 0.00001)
        assertEquals(6.4, r.net, 0.00001)
        assertEquals(192.0, r.monthlyNet, 0.00001)
    }
    @Test fun rejectsInvalidAssumptionsAndPreservesLosses() {
        assertNull(MiningProfitMath.estimateDaily(1.0, 1.0, 0.1, 101.0, 0.0))
        assertNull(MiningProfitMath.estimateDaily(Double.NaN, 1.0, 0.1, 0.0, 0.0))
        assertNull(MiningProfitMath.estimateDaily(Double.MAX_VALUE, 1.0, 0.0, 0.0, 0.0))
        assertNull(MiningProfitMath.estimateDaily(1.0, 100.0, 0.1, 2.0, 0.0, 25.0))
        assertEquals(-23.02, MiningProfitMath.estimateDaily(1.0, 5000.0, 0.2, 2.0, 0.0)!!.net, 0.00001)
    }
    @Test fun quoteExpiryRejectsFutureAndExpiredObservations() {
        assertTrue(MiningProfitMath.isFreshQuote(1000, 121000))
        assertFalse(MiningProfitMath.isFreshQuote(1000, 121001))
        assertFalse(MiningProfitMath.isFreshQuote(1000, 999))
        assertFalse(MiningProfitMath.isFreshQuote(0, 1000))
    }
    @Test fun delayedNetworkResultsCannotCrossAccountBoundaries() {
        assertTrue(MiningProfitMath.mayApplyAccountResult("owner-a", "owner-a"))
        assertFalse(MiningProfitMath.mayApplyAccountResult("owner-a", "owner-b"))
        assertFalse(MiningProfitMath.mayApplyAccountResult("owner-a", null))
        assertFalse(MiningProfitMath.mayApplyAccountResult(null, "owner-b"))
        assertFalse(MiningProfitMath.mayApplyAccountResult("owner-a", "owner-a", 1, 3))
    }
    @Test fun niceHashRatesNormalizeHashAndSolutionUnits() {
        assertEquals(0.0000588, MiningProfitMath.niceHashDailyBtc(0.07, 840.0, "kSol/s")!!, 0.000000001)
        assertEquals(0.0000588, MiningProfitMath.niceHashDailyBtc(0.07, 0.84, "MSol/s")!!, 0.000000001)
        assertEquals(0.07, MiningProfitMath.niceHashDailyBtc(0.07, 1.0, "GH/s")!!, 0.000000001)
        assertNull(MiningProfitMath.niceHashDailyBtc(0.07, 840.0, "unknown"))
        assertNull(MiningProfitMath.niceHashDailyBtc(0.07, 0.0, "H/s"))
    }
    @Test fun partialUptimeScalesPowerWithoutChangingFeePercentage() {
        val r = MiningProfitMath.estimateDaily(5.0, 1000.0, 0.10, 2.0, 1.0, 12.0)!!
        assertEquals(12.0, r.energyKwh, 0.00001)
        assertEquals(2.7, r.net, 0.00001)
    }
    @Test fun conversionChangesAmountsWithoutChangingCanonicalUsd() {
        assertEquals(14.2, MiningProfitMath.displayAmount(10.0, "CAD", 1.42)!!, 0.00001)
        assertEquals(10.0, MiningProfitMath.displayAmount(10.0, "USD", 1.42)!!, 0.00001)
        assertNull(MiningProfitMath.displayAmount(10.0, "CAD", 0.0))
        assertNull(MiningProfitMath.displayAmount(Double.MAX_VALUE, "CAD", 2.0))
    }
    @Test fun payoutUsesCoinBalanceAndAfterFeeRevenueNotElectricity() {
        assertEquals(4.0, MiningProfitMath.payoutDays(0.1, 0.02, 0.02)!!, 0.00001)
        assertEquals(0.0, MiningProfitMath.payoutDays(0.1, 0.2, 0.0)!!, 0.00001)
        assertNull(MiningProfitMath.payoutDays(0.1, 0.0, 0.0))
        assertNull(MiningProfitMath.payoutDays(Double.NaN, 0.0, 1.0))
    }
    @Test fun improvementRequiresPositiveBaselineAndValidThreshold() {
        assertTrue(MiningProfitMath.reachesImprovement(10.0, 10.5, 5.0))
        assertFalse(MiningProfitMath.reachesImprovement(10.0, 10.4, 5.0))
        assertFalse(MiningProfitMath.reachesImprovement(10.0, 10.0, 0.0))
        assertTrue(MiningProfitMath.reachesImprovement(10.0, 10.01, 0.0))
        assertFalse(MiningProfitMath.reachesImprovement(-1.0, 1.0, 5.0))
        assertFalse(MiningProfitMath.reachesImprovement(0.0, 1.0, 5.0))
        assertFalse(MiningProfitMath.reachesImprovement(10.0, 11.0, Double.NaN))
    }
}
