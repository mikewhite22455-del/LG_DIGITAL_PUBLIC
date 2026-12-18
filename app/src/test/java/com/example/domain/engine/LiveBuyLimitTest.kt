package com.example.domain.engine

import java.math.BigDecimal as D
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveBuyLimitTest {
    @Test fun feeAdjustedNotionalCannotExceedHalfOfAvailableCash() {
        for (cash in listOf(D("0"), D("1.01"), D("212.31"), D("1000"), D("9999999.9999"))) {
            for (fee in listOf(D.ZERO, D("0.002"), D("0.0125"), D("0.999"))) {
                val maximum = LiveBuyLimit.maximumNotional(cash, fee)
                assertTrue(maximum >= D.ZERO)
                assertTrue(maximum * (D.ONE + fee) <= cash.divide(D("2")))
            }
        }
    }

    @Test fun invalidBalanceOrFeeFailClosed() {
        assertTrue(LiveBuyLimit.maximumNotional(D("-1"), D.ZERO).signum() == 0)
        assertTrue(LiveBuyLimit.maximumNotional(D("100"), D("-0.04")).signum() == 0)
        assertTrue(LiveBuyLimit.maximumNotional(D("100"), D.ONE).signum() == 0)
    }
}
