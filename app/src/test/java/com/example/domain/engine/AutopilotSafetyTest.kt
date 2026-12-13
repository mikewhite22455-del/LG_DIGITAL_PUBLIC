package com.example.domain.engine

import com.example.domain.models.*
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

class AutopilotSafetyTest {
    private val engine = AdaptiveAutopilotEngine
    private val config = AutopilotAdvancedConfig()

    @Test fun competingCycles() {
        val gate = CycleGate()
        val starts = CountDownLatch(1)
        val wins = AtomicInteger()
        val workers = List(32) { i -> thread {
            starts.await()
            if (gate.acquire(if (i % 2 == 0) "bg" else "ui")) wins.incrementAndGet()
        } }
        starts.countDown()
        workers.forEach { it.join() }
        assertEquals(1, wins.get())
        gate.release("other")
        assertTrue(gate.locked())
        gate.release("bg")
        gate.release("ui")
        assertTrue(gate.acquire("bg"))
        assertFalse(gate.acquire("bg"))
    }

    @Test fun sizesRespectCashReserveAndDailyBudget() {
        for (profile in RiskProfile.entries) for (cash in listOf(0.0, 10.0, 10.5, 11.0, 200.0, 1000.0))
            for (daily in listOf(0.0, 9.99, 10.0, 23.0, 1000.0)) for (atr in listOf(0.5, 3.0, 22.0))
                for (sizing in listOf(true, false)) {
                    val n = engine.computeVolatilityAdjustedOrderUsd(profile, cash, daily, atr, 85.0,
                        config.copy(volatilitySizing = sizing))
                    assertTrue(n == 0.0 || n >= 10.0)
                    assertTrue(n <= cash * 0.95 && n <= daily)
                    if (cash >= 11 && daily >= 10) assertTrue(n >= 10)
                }
        assertEquals(0.0, engine.computeVolatilityAdjustedOrderUsd(RiskProfile.LOW, 500.0,
            300.0, Double.NaN, 90.0, config), 0.0)
    }

    @Test fun protectionAndOneTimeTrim() {
        fun checkPosition(price: Double, peak: Double, trimmed: Boolean = false) =
            engine.evaluatePositionProtection("BTC", 1.0, 100.0, price, peak, trimmed, config)
        assertEquals("STOP_LOSS", checkPosition(94.0, 120.0).protectionAction)
        assertEquals("TRAILING_STOP", checkPosition(110.0, 120.0).protectionAction)
        assertEquals("TAKE_PROFIT_PARTIAL", checkPosition(116.0, 116.0).protectionAction)
        assertNull(checkPosition(116.0, 116.0, true).protectionAction)
        val tight = engine.evaluatePositionProtection("BTC", 1.0, 100.0, 115.0, 115.0, false,
            config.copy(trailingStopPct = 1.5))
        assertTrue(tight.trailingStopPrice >= 115.0 * 0.985)
    }

    @Test fun rejectInvalidHistory() {
        val candles = List(40) { Candle(it.toLong(), 10.0, 11.0, 9.0, 10.0, 20.0) }
        fun scan(c: List<Candle>) = engine.evaluateCoinEnsemble("BTC","Kraken","BTC/USD",
            10.0, 1.0, 500.0, c, ChartTimeframe.H1, 10.0, 5.0)
        assertNull(scan(candles.take(29)))
        assertNull(scan(candles.reversed()))
        assertNull(scan(candles + candles.last()))
        assertNull(scan(candles + candles.last().copy(timestampSec = 41, close = Double.NaN)))
    }
}
