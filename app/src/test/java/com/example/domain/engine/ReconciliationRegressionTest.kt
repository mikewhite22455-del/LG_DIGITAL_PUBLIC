package com.example.domain.engine

import com.example.data.local.PaperHoldingEntity
import com.example.data.local.TradeLogEntity
import com.example.domain.models.LiveAssetHolding
import org.junit.Assert.*
import org.junit.Test

class ReconciliationRegressionTest {
    private val buy = AuditOrder("A","BTCUSD","buy","closed",1,
        "2".toBigDecimal(),"100".toBigDecimal(),"1".toBigDecimal())
    private val stop = buy.copy(id="B",side="sell",time=2,volume="1".toBigDecimal(),
        cost="60".toBigDecimal(),restingStop=true)
    private fun audit(s: AuditOrder) = KrakenAudit.summarize(setOf("A","B"),listOf(buy,s),0)

    @Test fun stopFeesAndUnsoldCostStaySeparate() {
        val r = audit(stop)
        assertTrue(r,r.contains("Matched fees · USD 2.00"))
        assertTrue(r,r.contains("USD 8.50"))
    }
    @Test fun untriggeredStopsAreNotSales() {
        val zero = "0".toBigDecimal()
        val r = audit(stop.copy(status="open",volume=zero,cost=zero,fee=zero))
        assertTrue(r,r.contains("1 resting stops"))
        assertTrue(r,r.contains("No matched sales"))
        assertTrue(audit(stop.copy(status="open")).contains("P&L unavailable"))
    }
    @Test fun unknownExecutionSequenceIsNotGuessed() {
        assertTrue(audit(stop.copy(time=1)).contains("P&L unavailable"))
    }
    @Test fun deduplicatesRecordedStops() {
        val id = "OQCLML-BW3P3-BUCMWZ"
        assertEquals(setOf(id), KrakenAudit.stopIds(listOf("Armed Kraken resting stop-loss $id @ 2.50", "bad"), listOf(id)))
    }
    @Test fun smallPositionsAndShortStopsRemainVisible() {
        val positions = listOf(LiveAssetHolding("ONE",100.0,1.0,100.0),LiveAssetHolding("TWO",1.0,4.0,4.0))
        val order = OpenOrderItem("a","ONE","ONEUSD",false,OrderTicketType.STOP_LIMIT,
            80.0,89.0,0.0,0.95,isLive=true)
        val r = EntryBudget.coverageReport(positions,listOf(order))
        assertTrue(r,r.contains("89.00%") && r.contains("review size") && r.contains("TWO · No open stop"))
        assertTrue(EntryBudget.coverageReport(positions,listOf(order,order.copy(id="b"))).contains("Review 2"))
    }
    @Test fun paperCashAndBuyFeesAreIncludedWithoutLiveOrders() {
        val paper = TradeLogEntity(symbol="ABC",side="BUY",priceUsd=100.0,quantity=0.999,
            notionalUsd=100.0,pnlUsd=-0.10,strategyId="adaptive_test",reason="paper")
        val sale = paper.copy(side="SELL",pnlUsd=4.90,timestampMs=paper.timestampMs+1)
        val r = AutopilotAnalyticsEngine.computeReport(listOf(paper,sale,
            sale.copy(strategyId="live_adaptive_test",pnlUsd=300.0),
            sale.copy(reason="sale · ID legacy",pnlUsd=-200.0)),emptyList(),emptyList(),504.8)
        assertEquals(2,r.totalTrades)
        assertEquals(500.0,r.equityCurve.first(),0.0001)
        assertEquals(504.8,r.equityCurve.last(),0.0001)
        assertEquals(4.8,r.totalRealizedPnlUsd,0.0001)
        assertEquals(4.8,r.strategyLeaderboard.single().realizedPnlUsd,0.0001)
    }
    @Test fun noFabricatedMarkForUnpricedHolding() {
        val r = AutopilotAnalyticsEngine.computeReport(emptyList(),listOf(PaperHoldingEntity("ABC",2.0,50.0)),emptyList(),100.0)
        assertTrue(r.equityCurve.isEmpty())
        assertEquals(setOf("ABC"),r.unpriced)
    }
}
