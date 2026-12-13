package com.example.domain.engine

import com.example.data.local.TradeLogEntity
import com.example.data.local.isLiveAutopilotRecord
import com.example.domain.models.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.sin

class AutopilotStrategyRegressionTest {
    @Test fun legacyAndNewRecordsStaySeparate() {
        val paper = TradeLogEntity(symbol = "BTC", side = "SELL", quantity = 1.0, priceUsd = 100.0,
            notionalUsd = 100.0, strategyId = "adaptive_bg_test", reason = "BG Autopilot")
        assertFalse(paper.isLiveAutopilotRecord())
        assertTrue(paper.copy(reason = "BG Autopilot · ID abc").isLiveAutopilotRecord())
        assertTrue(paper.copy(strategyId = "live_adaptive_bg_test").isLiveAutopilotRecord())
    }

    @Test fun strategySignalsAndBacktestsStayFiniteAfterCosts() {
        for (regime in 0..4) {
            val bars = List(180) { i ->
                val price = when (regime) {
                    0 -> 100.0
                    1 -> 100.0 + i * 0.2
                    2 -> 100.0 - i * 0.2
                    3 -> 100.0 + 10 * sin(i * 0.3)
                    else -> if (i in 100..110) 45.0 else 100.0 + sin(i * 0.8)
                }
                Candle(1700000000L + i * 3600L, price, price + 1, price - 1, price,
                    if (regime == 0) 0.0 else 100.0 + i)
            }
            for (strategy in StrategyType.entries) {
                val label = "$regime $strategy"
                val signal = TechnicalEngine.evaluateStrategy(bars, strategy)
                assertTrue(label, signal.confidence in 0.0..1.0)
                val free = TechnicalEngine.runBacktest("BTC", bars, strategy, ChartTimeframe.H1, 0.0, 0.0)
                val cost = TechnicalEngine.runBacktest("BTC", bars, strategy, ChartTimeframe.H1, 25.0, 10.0)
                assertTrue(label, cost.totalReturnPct <= free.totalReturnPct + 1e-8)
                assertTrue(label, cost.equityCurve.all { it.isFinite() && it >= 0 })
                assertTrue(label, cost.winRatePct in 0.0..100.0 && cost.maxDrawdownPct in 0.0..100.0)
            }
            val result = requireNotNull(AdaptiveAutopilotEngine.evaluateCoinEnsemble("BTC", "Kraken",
                "BTC/USD", bars.last().close, 0.0, 10000.0, bars, ChartTimeframe.H1, 25.0, 10.0))
            assertEquals(StrategyType.entries.size, result.buyVotes + result.sellVotes + result.holdVotes)
            assertTrue(result.opportunity.profitScore in 0.0..100.0)
            if (result.consensusAction == SignalAction.BUY) assertTrue(result.buyVotes >= 3 && result.buyVotes > result.sellVotes)
        }
    }
}
