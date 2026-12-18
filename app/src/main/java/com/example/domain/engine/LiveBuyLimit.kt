package com.example.domain.engine

import java.math.BigDecimal
import java.math.RoundingMode

/** Upper bound on new entries only. Never rounds a buy up to a market minimum. */
internal object LiveBuyLimit {
    private val HALF = BigDecimal("0.5")

    fun allIn(available: BigDecimal): BigDecimal =
        if (available.signum() > 0) available * HALF else BigDecimal.ZERO

    fun maximumNotional(available: BigDecimal, estimatedFeeRate: BigDecimal): BigDecimal {
        if (estimatedFeeRate.signum() < 0 || estimatedFeeRate >= BigDecimal.ONE) return BigDecimal.ZERO
        return allIn(available).divide(BigDecimal.ONE + estimatedFeeRate, 16, RoundingMode.DOWN)
    }
}
