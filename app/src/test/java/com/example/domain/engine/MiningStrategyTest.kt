package com.example.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MiningStrategyTest {
    private val scenario = MiningStrategyInputs(
        hours = 48.0, grossPerDay = 20.0, watts = 2000.0, peakHours = 8.0,
        peakRate = 0.2, offPeakRate = 0.1, rentalPerDay = 10.0, setupFee = 1.0,
        poolFeePercent = 2.0, payoutThreshold = 100.0, spendingCap = 21.0
    )

    @Test fun comparesSameHashpowerAndDuration() {
        val estimate = requireNotNull(compareMiningStrategy(scenario))
        assertEquals(40.0, estimate.gross, 1e-9)
        assertEquals(12.8, estimate.power, 1e-9)
        assertEquals(26.4, estimate.physicalNet, 1e-9)
        assertEquals(17.6, estimate.rentalNet, 1e-9)
        assertEquals(100.0 / 19.6, requireNotNull(estimate.payoutDays), 1e-9)
        assertFalse(estimate.withinCap)
        assertTrue(requireNotNull(compareMiningStrategy(scenario.copy(spendingCap = estimate.rental))).withinCap)
    }

    @Test fun handlesInvalidInputsAndZeroPayout() {
        assertNull(compareMiningStrategy(scenario.copy(peakHours = 25.0)))
        assertNull(compareMiningStrategy(scenario.copy(watts = Double.NaN)))
        assertNull(compareMiningStrategy(scenario.copy(hours = 241.0)))
        assertNull(compareMiningStrategy(scenario.copy(grossPerDay = Double.MAX_VALUE)))
        assertNull(requireNotNull(compareMiningStrategy(scenario.copy(grossPerDay = 0.0))).payoutDays)
    }
}
