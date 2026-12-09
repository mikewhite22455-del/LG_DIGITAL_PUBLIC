package com.example.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class NiceHashBuyerLabEngineTest {
    @Test
    fun buyingGuideCopyIsComplete() {
        assertEquals(6, NiceHashProfitLabEngine.BUYING_STEPS.size)
        assertEquals(6, NiceHashProfitLabEngine.CLOUD_VS_NICEHASH.size)
        assertEquals(3, NiceHashProfitLabEngine.MARKETPLACE_RULES.size)
    }

    @Test
    fun rivalBookRanksFixedThenHigherPriceAndIncludesYou() {
        val coin = NiceHashProfitLabEngine.LAB_COINS.first { it.id == "btc" }
        val yourPrice = coin.marketPriceBtc
        val ranked = NiceHashProfitLabEngine.sortOrderBook(
            NiceHashProfitLabEngine.buildRivalBook(coin, yourPrice)
        )
        assertEquals("fixed", ranked.first().kind)
        assertTrue(ranked.any { it.id == "you" })
        for (i in 1 until ranked.size) {
            val prev = ranked[i - 1]
            val cur = ranked[i]
            if (prev.kind == cur.kind) {
                assertTrue(prev.priceBtc + 1e-12 >= cur.priceBtc)
            }
        }
    }

    @Test
    fun varianceSamplesWidenForShortOrders() {
        val short = NiceHashProfitLabEngine.sampleVarianceOutcomes(0.001, 2.0)
        val long = NiceHashProfitLabEngine.sampleVarianceOutcomes(0.001, 48.0)
        val shortSpan = short.maxOrNull()!! - short.minOrNull()!!
        val longSpan = long.maxOrNull()!! - long.minOrNull()!!
        assertTrue(shortSpan > longSpan)
        assertEquals(40, short.size)
    }

    @Test
    fun dayTimelineHasTwentyFourHours() {
        val coin = NiceHashProfitLabEngine.LAB_COINS.first { it.id == "kas" }
        val points = NiceHashProfitLabEngine.buildDayTimeline(coin, 10.0)
        assertEquals(24, points.size)
        assertEquals("00:00", points.first().hourLabel)
        assertEquals("23:00", points.last().hourLabel)
        assertTrue(points.all { it.costBtc > 0.0 })
        assertTrue(abs(points.sumOf { it.costBtc } - coin.marketPriceBtc * 10.0) < 1e-9)
    }
}
