package com.example.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VirtualMiningMathTest {
    @Test
    fun comparePrefersHigherNetOnSample() {
        val result = VirtualMiningMath.compare("btc", "kas", 10.0)
        assertTrue(result.left.netBtc.isFinite())
        assertTrue(result.right.netBtc.isFinite())
        assertTrue(result.netDeltaBtc >= 0.0)
    }

    @Test
    fun orderProjectionIncludesBuyerFee() {
        val order = VirtualMiningMath.projectOrder("btc", 1.0, 12.0, 0.0025)
        assertTrue(order.totalCostBtc > order.projectedSpendBtc)
        assertEquals(order.projectedSpendBtc * VirtualMiningMath.BUYER_FEE_RATE, order.buyerFeeBtc, 1e-12)
    }

    @Test
    fun realizedPnlAccountsForFees() {
        val pnl = VirtualMiningMath.realizedPnl(0.01, 0.012, 0.01, 0.0)
        assertTrue(pnl.totalCostBtc > 0.01)
        assertTrue(pnl.netReceivedBtc < 0.012)
    }
}
