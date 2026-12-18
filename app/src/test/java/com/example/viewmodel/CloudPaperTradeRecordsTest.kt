package com.example.viewmodel

import com.example.data.local.TradeLogEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class CloudPaperTradeRecordsTest {
    private val paper = TradeLogEntity(
        symbol = "BTC", side = "BUY", quantity = 1.0, priceUsd = 100.0,
        notionalUsd = 100.0, strategyId = "adaptive_test", reason = "paper"
    )

    @Test fun syncExcludesCurrentAndLegacyLiveFills() {
        val currentLive = paper.copy(strategyId = "live_adaptive_current")
        val legacyLive = paper.copy(reason = "BG Autopilot · ID old-live-fill")
        assertEquals(listOf(paper), cloudPaperTradeRecords(listOf(currentLive, paper, legacyLive)))
    }

    @Test fun syncLimitAppliesAfterFilteringLiveFills() {
        val live = paper.copy(strategyId = "live_adaptive_current")
        val local = (1L..70L).map { paper.copy(id = it) }
        assertEquals(local.take(60), cloudPaperTradeRecords(List(80) { live } + local))
    }
}
