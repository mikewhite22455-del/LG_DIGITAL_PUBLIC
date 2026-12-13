package com.example.domain.engine

import org.junit.Assert.*
import org.junit.Test

class KrakenAuditTest {
    private val buy = AuditOrder("A","XBTUSD","buy","closed",1,
        "2".toBigDecimal(),"100".toBigDecimal(),"1".toBigDecimal())
    private val sell = buy.copy(id="B",side="sell",time=2,volume="1".toBigDecimal(),cost="60".toBigDecimal())
    private fun report(vararg rows: AuditOrder) = KrakenAudit.summarize(setOf("A","B"),rows.toList(),0)
    @Test fun feesPartialAndDuplicate() {
        val r = report(sell.copy(status="canceled"),buy,buy)
        assertTrue(r,r.contains("USD 8.50"))
        assertTrue(r,r.contains("fees 2.00"))
    }
    @Test fun incompleteHistory() {
        assertTrue(report(sell).contains("P&L unavailable"))
        assertTrue(report(buy,sell.copy(status="open")).contains("P&L unavailable"))
        assertTrue(report(buy,sell.copy(time=0)).contains("missing entry cost"))
        assertTrue(report(buy,sell.copy(pair="XBTCAD")).contains("P&L unavailable"))
        assertTrue(KrakenAudit.summarize(setOf("A","B"),listOf(buy,sell),1).contains("P&L unavailable"))
    }
    @Test fun splitQuotes() {
        val all = listOf(buy,sell,buy.copy(id="C",pair="ETHCAD"),sell.copy(id="D",pair="ETHCAD"))
        val r = KrakenAudit.summarize(all.map { it.id }.toSet(),all,0)
        assertTrue(r.contains("USD 8.50") && r.contains("CAD 8.50"))
    }
    @Test fun onlyKrakenIds() {
        assertEquals("OQCLML-BW3P3-BUCMWZ", KrakenAudit.orderId("buy · ID OQCLML-BW3P3-BUCMWZ"))
        assertNull(KrakenAudit.orderId("paper · ID KRAKEN-OK"))
    }
}
