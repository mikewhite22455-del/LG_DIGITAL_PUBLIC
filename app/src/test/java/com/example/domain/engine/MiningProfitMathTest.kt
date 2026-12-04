package com.example.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MiningProfitMathTest {
    @Test fun dailyNetSubtractsEnergyPoolFeeAndOtherCosts() {
        val result = MiningProfitMath.estimateDaily(
            grossRevenue = 10.0, powerWatts = 1000.0, electricityRate = 0.10,
            poolFeePercent = 2.0, otherDailyCosts = 1.0
        )!!
        assertEquals(10.0, result.gross, 0.00001)
        assertEquals(2.4, result.electricity, 0.00001)
        assertEquals(0.2, result.poolFee, 0.00001)
        assertEquals(6.4, result.net, 0.00001)
        assertEquals(192.0, result.monthlyNet, 0.00001)
    }

    @Test fun rejectsInvalidAssumptionsAndAllowsLosses() {
        assertNull(MiningProfitMath.estimateDaily(1.0, 1.0, 0.1, 101.0, 0.0))
        assertNull(MiningProfitMath.estimateDaily(Double.NaN, 1.0, 0.1, 0.0, 0.0))
        val loss = MiningProfitMath.estimateDaily(1.0, 5000.0, 0.2, 2.0, 0.0)!!
        assertEquals(-23.02, loss.net, 0.00001)
    }
}
