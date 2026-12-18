package com.example.domain.engine

import org.junit.Assert.*
import org.junit.Test

class EntryBudgetTest {
    @Test fun limitsOnePositionAndDoesNotRoundUp() {
        assertEquals(95.0, EntryBudget.limit(300.0, 400.0, 600.0, 6, 2), 0.0)
        assertEquals(0.0, EntryBudget.limit(200.0, 39.9, 600.0, 6, 3), 0.0)
        assertEquals(0.0, EntryBudget.limit(100.0, 200.0, 600.0, 6, 6), 0.0)
    }
    @Test fun reservesSurviveSuccessiveEntries() {
        for (slots in 1..8) for (equity in listOf(12.0, 100.0, 500.0, 10000.0)) {
            var cash = equity
            for (held in 0 until slots) {
                val order = EntryBudget.limit(cash, cash, equity, slots, held)
                assertTrue(order == 0.0 || order >= 10.0)
                assertTrue(order <= equity * 0.95 / slots + 1e-8)
                assertTrue(order * 1.01 <= cash * 0.50 + 1e-8)
                cash -= order * 1.01
                assertTrue(cash >= equity * 0.05 - 1e-8)
            }
        }
    }
    @Test fun aSingleSlotCannotConsumeMostOfAvailableCash() {
        assertEquals(495.04, EntryBudget.limit(1000.0, 1000.0, 1000.0, 1, 0), 0.0)
        assertEquals(0.0, EntryBudget.limit(99.0, 20.0, 20.0, 1, 0), 0.0)
    }

    @Test fun rejectsBadData() {
        for (bad in listOf(Double.NaN, Double.POSITIVE_INFINITY, -1.0, 0.0)) {
            assertEquals(0.0, EntryBudget.limit(500.0, 200.0, bad, 5, 1), 0.0)
            assertEquals(0.0, EntryBudget.limit(500.0, bad, 1000.0, 5, 1), 0.0)
        }
    }

    @Test fun openStopsMustMatchSideSizeSymbolAndStatus() {
        val holding = com.example.domain.models.LiveAssetHolding("TEST", 100.0, 1.0, 100.0)
        val stop = OpenOrderItem("id", "TEST", "TESTUSD", false, OrderTicketType.STOP_LIMIT,
            95.0, 99.6, 0.0, 0.95, isLive = true)
        val book = listOf(holding)
        assertTrue(EntryBudget.uncovered(book, listOf(stop)).isEmpty())
        for (wrong in listOf(stop.copy(symbol="OTHER"),stop.copy(isBuy=true),stop.copy(isLive=false),
            stop.copy(status="CANCELED"),stop.copy(quantity=89.0),stop.copy(stopPriceUsd=0.0),
            stop.copy(orderType=OrderTicketType.LIMIT))) {
            assertEquals(listOf("TEST"), EntryBudget.uncovered(book, listOf(wrong)))
        }
        assertEquals(listOf("TEST"), EntryBudget.uncovered(book, emptyList()))
        assertTrue(EntryBudget.uncovered(listOf(holding.copy(quantity=9.0)), emptyList()).isEmpty())
    }
}
