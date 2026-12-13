package com.example.domain.engine

import com.example.domain.models.*
import kotlin.math.sin
import org.junit.Assert.*
import org.junit.Test

class OptimizerBoundaryTest {
    private fun bars(n: Int) = List(n) { i ->
        val p = 100 + 10 * sin(i * 0.3)
        Candle(1700000000L + i * 3600L, p, p + 1, p - 1, p, 100.0 + i)
    }

    @Test fun firstValidationMoveNeverChangesTraining() {
        val data = bars(40)
        fun run(c: List<Candle>) = TechnicalEngine.runBacktest("BTC", c, StrategyType.RSI_REVERSAL,
            ChartTimeframe.H1, 25.0, 10.0)
        val r = run(data)
        val changed = data.toMutableList()
        changed[38] = data[38].copy(close = 130.0, high = 131.0)
        assertEquals(-0.35, r.trainReturnPct, 1e-8)
        assertEquals(r.trainReturnPct, run(changed).trainReturnPct, 1e-8)
        assertEquals(1 + r.totalReturnPct / 100, (1 + r.trainReturnPct / 100) *
            (1 + r.validationReturnPct / 100), 1e-10)
    }

    @Test fun oneBarExitPaysBothSidesAndCountsExactlyOnce() {
        val data = bars(43)
        val r = TechnicalEngine.runBacktest("BTC", data, StrategyType.ATR_BREAKOUT,
            ChartTimeframe.H1, 25.0, 10.0)
        val expected = (data.last().close / data[41].close * 0.9965 * 0.9965 - 1) * 100
        assertEquals(1, r.totalTrades)
        assertEquals(expected, r.recentTrades.single().returnPct, 1e-9)
        assertEquals(expected, r.totalReturnPct, 1e-9)
        assertEquals(100.0, r.winRatePct, 0.0)
    }

    @Test fun staleAndInsufficientHistoriesAreExcludedFromBothScans() {
        val c = bars(60)
        val now = c.last().timestampSec
        fun scan(t: Long, data: List<Candle> = c, fee: Double = 25.0, slip: Double = 10.0) =
            AdaptiveAutopilotEngine.evaluateCoinEnsemble("BTC", "Kraken", "BTC/USD",
                100.0, 1.0, 500.0, data, ChartTimeframe.H1, fee, slip, asOfSec = t)
        assertNull(scan(now - 1))
        assertNull(scan(now + 7200))
        assertNull(scan(now, c.takeLast(39)))
        assertNull(scan(now, fee = 9990.0))
        assertNotNull(scan(now + 7199))
        val base = requireNotNull(scan(now, fee = 0.0, slip = 0.0))
        val costly = requireNotNull(scan(now, fee = 45.0, slip = 20.0))
        assertTrue(costly.opportunity.profitScore <= base.opportunity.profitScore)
    }

    @Test fun quoteUnitsAndPricesMustBeUsable() {
        assertTrue(MarketSnapshot.validBuyer(0.003, "MSol/s", 0.01, 5.0))
        for (unit in listOf("unknown", "", "unit", "null")) {
            assertFalse(MarketSnapshot.validBuyer(0.003, unit, 0.01, 5.0))
        }
        for (rate in listOf(0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            assertFalse(MarketSnapshot.validBuyer(rate, "GH", 0.01, 5.0))
            assertFalse(MarketSnapshot.validSeller(rate, 1.0))
        }
        assertFalse(MarketSnapshot.validBuyer(0.003, "GH", 0.001, 5.0))
    }

    @Test fun sampleRankingIncludesCreationAndPoolFees() {
        val rank = VirtualMiningMath.sampleRanking(1.0, 0.01)
        assertTrue(rank.zipWithNext().all { (a,b) -> a.netBtc >= b.netBtc })
        for (row in rank) {
            val pnl = VirtualMiningMath.realizedPnl(row.scenario.marketPriceBtc,
                row.scenario.poolRevenueBtc, 0.01, 0.0)
            assertEquals(pnl.profitBtc, row.netBtc, 1e-12)
        }
        assertTrue(rank.first { it.scenario.id == "rvn" }.netBtc < 0)
        assertTrue(VirtualMiningMath.sampleRanking(1.0,0.50).all { it.netBtc < 0 })
    }

    @Test fun rejectExpiredConsumedAndFutureScans() {
        assertTrue(ExecutionChecks.currentScan(1000,76000))
        assertFalse(ExecutionChecks.currentScan(1000,76001))
        assertFalse(ExecutionChecks.currentScan(1000,999))
        assertFalse(ExecutionChecks.currentScan(0,1000))
    }

    @Test fun conversionAndSpreadUseQuoteUnits() {
        assertEquals(100.0, 140.0 / requireNotNull(ExecutionChecks.quoteDivisor("CAD",1.4)), 1e-9)
        assertNull(ExecutionChecks.quoteDivisor("CAD",Double.NaN))
        assertEquals(1.0, requireNotNull(ExecutionChecks.quoteDivisor("USD",Double.NaN)),0.0)
        assertNull(ExecutionChecks.spread(Double.NaN, 1.0))
        assertNull(ExecutionChecks.spread(1.0, 0.9))
        val width = requireNotNull(ExecutionChecks.spread(140.0,141.4))
        assertEquals(100.0, width, 1e-9)
        fun evaluate(spread: Double, slip: Double) = AdaptiveAutopilotEngine.evaluateCoinEnsemble(
            "BTC","Kraken","BTC/CAD",100.0,1.0,100000.0,bars(120),ChartTimeframe.H1,
            25.0,slip,spreadBps=spread)?.opportunity
        assertNull(evaluate(Double.NaN, 5.0))
        val wide = requireNotNull(evaluate(width,5.0))
        assertEquals(requireNotNull(evaluate(0.0,55.0)).profitScore, wide.profitScore,1e-8)
        assertTrue(wide.profitScore <= requireNotNull(evaluate(0.0,5.0)).profitScore)
    }

    @Test fun sampleHintsAndSpeedCannotPromoteMarketQuotes() {
        val client = com.example.data.remote.NiceHashMarketplaceClient()
        val sellers = """{"miningAlgorithms":[{"algorithm":"SHA256","paying":1,"speed":999999},
            {"algorithm":"EQUIHASH","paying":0.1,"speed":1},{"algorithm":"BAD","paying":0}]}"""
        val buyers = """{"miningAlgorithms":[{"name":"SHA256","min_price":0.0000001,"speed_text":"PH"},
            {"name":"EQUIHASH","min_price":0.01,"speed_text":"MSol/s"},{"name":"BAD","min_price":1}]}"""
        val result = client.parseMarketSnapshot(sellers,buyers,null,null,1000L,10)
        assertEquals(listOf("EQUIHASH","SHA256"),result.sellerTop10.map { it.algorithm })
        assertEquals(listOf("EQUIHASH","SHA256"),result.buyerTop10.map { it.algorithm })
        assertEquals("MSol/s",result.buyerTop10.first().unit)
        assertFalse(MiningProfitMath.isFreshQuote(result.scannedAtMs,121001L))
    }

    @Test fun currentBookAndSpreadAreRequiredForOneTap() {
        val route = LiveExecutionRoute.KRAKEN_DIRECT
        val book = LiveAccountSnapshot(route = route, syncedAtMs = 1000L, isSynced = true)
        assertTrue(ExecutionChecks.currentBook(book, route, 46000L))
        assertFalse(ExecutionChecks.currentBook(book, route, 46001L))
        assertFalse(ExecutionChecks.currentBook(book, LiveExecutionRoute.NDAX_DIRECT, 1000L))
        assertFalse(ExecutionChecks.currentBook(book.copy(isSynced = false), route, 1000L))
        assertFalse(ExecutionChecks.currentBook(book, route, 999L))
        assertFalse(ExecutionChecks.allowsSpread(120, null))
        assertFalse(ExecutionChecks.allowsSpread(120, Double.NaN))
        assertFalse(ExecutionChecks.allowsSpread(120, 120.01))
        assertTrue(ExecutionChecks.allowsSpread(120, 120.0))
        assertTrue(ExecutionChecks.allowsSpread(0, null))
    }

    @Test fun closedTradesReconcileToEquityAcrossSplitLengthsAndStrategies() {
        for (n in 40..57) {
            val data = List(n) { i ->
                val price = 105 + 7 * sin(i * 0.47) + i * 0.05
                Candle(1700000000L + i * 3600L, price, price + 1, price - 1, price, 200.0)
            }
            for (strategy in StrategyType.entries) {
                val r = TechnicalEngine.runBacktest("TEST", data, strategy, ChartTimeframe.H1, 25.0, 20.0)
                // At most 12 exits for these short series, so no fills should be truncated.
                assertEquals("$strategy at $n", r.totalTrades, r.recentTrades.size)
                val growth = r.recentTrades.fold(1.0) { acc, trade -> acc * (1 + trade.returnPct / 100) }
                assertEquals(growth, 1 + r.totalReturnPct / 100, 1e-9)
                assertEquals(growth, (1 + r.trainReturnPct / 100) * (1 + r.validationReturnPct / 100), 1e-9)
                assertEquals(growth, r.equityCurve.last() / r.equityCurve.first(), 1e-9)
            }
        }
    }
}
