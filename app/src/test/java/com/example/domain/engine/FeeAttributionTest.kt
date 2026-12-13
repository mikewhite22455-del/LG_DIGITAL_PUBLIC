package com.example.domain.engine

import com.example.data.local.PaperHoldingEntity
import com.example.data.local.TradeLogEntity
import org.junit.Assert.*
import org.junit.Test

class FeeAttributionTest {
    private val buy = TradeLogEntity(id=1, timestampMs=1, symbol="ABC", side="BUY", quantity=1.0,
        priceUsd=99.9, notionalUsd=100.0, pnlUsd=-0.10, strategyId="adaptive_a", reason="paper")
    private val sale = buy.copy(id=2, side="SELL", pnlUsd=0.05, strategyId="adaptive_exit")
    private fun report(vararg trades: TradeLogEntity) =
        AutopilotAnalyticsEngine.computeReport(trades.toList(), emptyList(), emptyList(), 999.95)

    @Test fun apparentProfitBecomesLossAfterEntryFee() {
        val r = report(sale,buy)
        assertEquals(0,r.winningSells)
        assertEquals(1,r.losingSells)
        assertEquals(-0.05,r.avgLossUsd,1e-12)
        assertEquals(-0.05,r.totalRealizedPnlUsd,1e-12)
        assertEquals(0.0,r.strategyLeaderboard.first { it.strategyKey=="adaptive_exit" }.winRatePct,0.0)
        assertEquals(1000.0,r.equityCurve.first(),1e-9)
    }

    @Test fun partialSalesAllocateEntryFeeExactlyOnce() {
        val r = report(buy, sale.copy(quantity=0.25,pnlUsd=0.03), sale.copy(id=3,quantity=0.75,pnlUsd=0.02))
        assertEquals(1,r.winningSells)
        assertEquals(1,r.losingSells)
        assertEquals(0.005,r.avgWinUsd,1e-12)
        assertEquals(-0.055,r.avgLossUsd,1e-12)
        assertEquals(r.totalRealizedPnlUsd,r.avgWinUsd + r.avgLossUsd,1e-12)
    }

    @Test fun unmatchedHistoryDoesNotInventAWin() {
        val r = report(sale, buy.copy(strategyId="live_adaptive_a"))
        assertEquals(1,r.unmatchedSales)
        assertEquals(0,r.winningSells)
        val open = AutopilotAnalyticsEngine.computeReport(listOf(buy,sale.copy(quantity=0.4)),
            listOf(PaperHoldingEntity("ABC",0.6,99.9)), emptyList(), 940.0)
        assertEquals(0.01,open.avgWinUsd,1e-12)
    }

    @Test fun legacyDustWriteOffPreservesWinRateForSymbol() {
        val dustBuy = buy.copy(id=1, quantity=1.004, priceUsd=100.0, notionalUsd=100.5, pnlUsd=-0.10)
        val dustSale = sale.copy(id=2, quantity=1.000, priceUsd=100.0, notionalUsd=100.0, pnlUsd=0.50)
        val nextBuy = buy.copy(id=3, timestampMs=2, quantity=2.0, priceUsd=100.0, notionalUsd=200.0, pnlUsd=-0.20)
        val nextSale = sale.copy(id=4, timestampMs=3, quantity=2.0, priceUsd=110.0, notionalUsd=220.0, pnlUsd=20.0)
        val r = report(dustBuy, dustSale, nextBuy, nextSale)
        assertEquals(0, r.unmatchedSales)
        assertEquals(2, r.closedSellTrades)
        assertEquals(2, r.winningSells)
        assertEquals(100.0, r.winRatePct, 1e-9)

        val unexplained = report(buy.copy(id=1, quantity=10.0, priceUsd=100.0), sale.copy(id=2, quantity=5.0, priceUsd=100.0))
        assertEquals(1, unexplained.unmatchedSales)
        assertEquals(0, unexplained.closedSellTrades)
    }

    @Test fun conflictingKrakenRecordsAndIncompleteHistorySuppressProfit() {
        val a = AuditOrder("A","BTCUSD","buy","closed",1,1.toBigDecimal(),100.toBigDecimal(),1.toBigDecimal())
        val b = a.copy(id="B",side="sell",time=2,cost=120.toBigDecimal())
        val ids = setOf("A","B")
        val conflict = KrakenAudit.summarize(ids,listOf(a,b,b.copy(cost=80.toBigDecimal())),0)
        assertTrue(conflict.contains("P&L unavailable"))
        assertFalse(KrakenAudit.summarize(ids,listOf(a,b),1).contains("matched realized"))
        assertTrue(KrakenAudit.summarize(ids,listOf(a,b.copy(side="invalid")),0).contains("P&L unavailable"))
        assertTrue(KrakenAudit.summarize(ids,listOf(a,b,b),0).contains("USD 18.00"))
    }
}
