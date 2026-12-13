package com.example.domain.engine

import com.example.domain.models.MiningProfitAlertRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PoolProfitCompareEngineTest {

    @Test
    fun hashrateNativeConvertsKSolAndTh() {
        assertEquals(840_000.0, PoolProfitCompareEngine.hashrateToNativeUnits(840.0, "kSol/s"), 1e-6)
        assertEquals(234e12, PoolProfitCompareEngine.hashrateToNativeUnits(234.0, "TH/s"), 1.0)
    }

    @Test
    fun s21ProNiceHashMatchesViaBtcBallpark() {
        val profile = MinerHardwareCatalog.byId("antminer-s21-pro")
        val nh = PoolProfitCompareEngine.NiceHashPayingQuote("SHA256", paying = 4.75e-11)
        val via = PoolProfitCompareEngine.ViaBtcCoinQuote(
            coin = "BTC",
            miningAlgorithm = "SHA256d",
            hashUnit = "TH/s",
            unitOutputCoin = 0.00000045,
            unitOutputUsd = 0.0201,
            coinPriceUsd = 44_700.0
        )
        val result = PoolProfitCompareEngine.compare(
            profile = profile,
            niceHash = nh,
            viaBtc = via,
            btcUsd = 44_700.0,
            kwhRateUsd = 0.10,
            usdToCad = 1.38,
            niceHashFeeRate = 0.02,
            viaBtcFeeRate = 0.04
        )
        assertTrue(result.niceHash.grossBtcPerDay > 0.0)
        assertTrue(result.viaBtc != null)
        assertTrue(result.niceHash.powerCostUsdPerDay > 0.0)
        assertEquals(result.niceHash.powerCostUsdPerDay, result.viaBtc!!.powerCostUsdPerDay, 1e-9)
        // Gross NH ≈ paying * H / 1e8 ≈ 0.000111
        assertEquals(0.00011115, result.niceHash.grossBtcPerDay, 1e-7)
        assertTrue(result.niceHash.netCadPerDay.isFinite())
        assertTrue(result.viaBtc!!.netUsdPerDay.isFinite())
    }

    @Test
    fun z15ProCatalogPresent() {
        val z15 = MinerHardwareCatalog.byId("antminer-z15-pro")
        assertEquals("EQUIHASH", z15.niceHashAlgorithm)
        assertEquals("ZEC", z15.viaBtcCoin)
        assertEquals(840.0, z15.hashrateValue, 0.01)
    }

    @Test
    fun alertFiresBelowFloor() {
        val profile = MinerHardwareCatalog.byId("antminer-s21-pro")
        val compare = PoolProfitCompareEngine.compare(
            profile = profile,
            niceHash = PoolProfitCompareEngine.NiceHashPayingQuote("SHA256", 4.75e-11),
            viaBtc = null,
            btcUsd = 1.0,
            kwhRateUsd = 0.50, nowMs = 1000L
        )
        val rule = MiningProfitAlertRule(
            id = "t1",
            profileId = profile.id,
            venue = "NiceHash",
            minNetUsdPerDay = 100.0
        )
        val (fired, summary) = PoolProfitCompareEngine.evaluateAlert(rule, compare, nowMs = 1_000L)
        assertTrue(fired)
        assertTrue(summary.contains("below floor"))
    }

    @Test
    fun alertRespectsCooldown() {
        val profile = MinerHardwareCatalog.byId("antminer-s21-pro")
        val compare = PoolProfitCompareEngine.compare(
            profile = profile,
            niceHash = PoolProfitCompareEngine.NiceHashPayingQuote("SHA256", 1e-20),
            viaBtc = null,
            btcUsd = 1.0,
            kwhRateUsd = 1.0, nowMs = 1000L
        )
        val rule = MiningProfitAlertRule(
            id = "t2",
            profileId = profile.id,
            venue = "NiceHash",
            minNetUsdPerDay = 0.0,
            lastTriggeredAtMs = 1_000L
        )
        val (fired, _) = PoolProfitCompareEngine.evaluateAlert(
            rule,
            compare,
            nowMs = 1_000L + 60_000L,
            cooldownMs = 30L * 60L * 1000L
        )
        assertFalse(fired)
    }

    @Test fun noFalseWinnerOrMissingQuoteAlert() {
        val profile = MinerHardwareCatalog.byId("antminer-z15-pro")
        val rule = MiningProfitAlertRule(id="z", profileId=profile.id, venue="NiceHash", minNetUsdPerDay=100.0)
        for (q in listOf(null, PoolProfitCompareEngine.NiceHashPayingQuote("SHA256", 1.0))) {
            val r = PoolProfitCompareEngine.compare(profile,q,null,45000.0)
            assertFalse(r.niceHash.available)
            assertEquals(null,r.betterVenue)
            assertFalse(PoolProfitCompareEngine.evaluateAlert(rule,r).first)
        }
        val q = PoolProfitCompareEngine.NiceHashPayingQuote("EQUIHASH", 0.01)
        val single = PoolProfitCompareEngine.compare(profile,q,null,45000.0)
        assertTrue(single.niceHash.available)
        assertEquals(null,single.betterVenue)
        assertFalse(PoolProfitCompareEngine.compare(profile,q,null,Double.NaN).niceHash.available)
    }

    @Test fun equihashUnits() {
        assertEquals(0.84,PoolProfitCompareEngine.hashrateInPoolUnit(840.0,"kSol/s","MSol/s"),1e-9)
        for (unit in listOf("TH/s","unknown")) {
            assertEquals(0.0,PoolProfitCompareEngine.hashrateInPoolUnit(840.0,"kSol/s",unit),0.0)
        }
    }
}
