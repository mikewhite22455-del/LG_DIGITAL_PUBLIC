package com.example.domain.engine

import org.junit.Assert.*
import org.junit.Test

class ExecutionChecksTest {
    @Test fun receiptNeedsRealId() {
        listOf(null,"null","", "0","NDAX-OK","a b").forEach {
            assertTrue(runCatching { ExecutionChecks.confirmedId(it) }.isFailure)
        }
        assertEquals("ABC-12", ExecutionChecks.confirmedId(" ABC-12 "))
    }
    @Test fun requireCompleteFill() {
        assertTrue(ExecutionChecks.isFullFill("closed","2","2.00","100"))
        assertFalse(ExecutionChecks.isFullFill("closed","2","1.99999999","100"))
        assertFalse(ExecutionChecks.isFullFill("open","2","2","100"))
        assertFalse(ExecutionChecks.isFullFill("closed","2","2","NaN"))
    }
    @Test fun reserveAndWeights() {
        assertTrue(ExecutionChecks.validTargets(listOf("BTC" to 100.0)))
        assertFalse(ExecutionChecks.validTargets(listOf("BTC" to 50.0,"btc " to 50.0)))
        assertFalse(ExecutionChecks.validTargets(listOf("BTC" to 90.0)))
        assertEquals(0.0, ExecutionChecks.rebalanceSpend(90.0,5.0,100.0),0.0)
        assertEquals(95.0/1.01,ExecutionChecks.rebalanceSpend(100.0,100.0,100.0),0.00001)
    }
    private val sell = OpenOrderItem("id","BTC","BTCUSD",false,OrderTicketType.STOP_LIMIT,100.0,1.0,94.0,95.0)
    @Test fun sellGap() {
        val o = OpenOrdersEngine.updateTrigger(sell,90.0)
        assertEquals("TRIGGERED",o.status)
        assertFalse(OpenOrdersEngine.shouldPaperOrderTrigger(o,90.0))
        assertTrue(OpenOrdersEngine.shouldPaperOrderTrigger(o,96.0))
        assertFalse(OpenOrdersEngine.shouldPaperOrderTrigger(sell,96.0))
    }
    @Test fun buyGap() {
        val o = OpenOrdersEngine.updateTrigger(sell.copy(isBuy=true,limitPriceUsd=96.0),100.0)
        assertFalse(OpenOrdersEngine.shouldPaperOrderTrigger(o,100.0))
        assertTrue(OpenOrdersEngine.shouldPaperOrderTrigger(o,94.0))
    }
    @Test fun inactiveOrders() {
        val o = sell.copy(orderType=OrderTicketType.TAKE_PROFIT)
        assertTrue(OpenOrdersEngine.shouldPaperOrderTrigger(o,100.0))
        assertFalse(OpenOrdersEngine.shouldPaperOrderTrigger(o.copy(isLive=true),100.0))
        assertFalse(OpenOrdersEngine.shouldPaperOrderTrigger(o.copy(status="CANCELED"),100.0))
        assertFalse(OpenOrdersEngine.shouldPaperOrderTrigger(o,Double.NaN))
    }
}
