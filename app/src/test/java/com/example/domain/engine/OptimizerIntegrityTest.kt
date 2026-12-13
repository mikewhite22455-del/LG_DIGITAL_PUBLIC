package com.example.domain.engine

import com.example.core.KrakenBuyGuard
import com.example.domain.models.*
import org.junit.Assert.*
import org.junit.Test

class OptimizerIntegrityTest {
    private val miner = MinerHardwareCatalog.byId("antminer-z15-pro")
    private val via = PoolProfitCompareEngine.ViaBtcCoinQuote("ZEC","Equihash","MSol/s",0.10,30.0,300.0)
    private fun compare(quote: PoolProfitCompareEngine.ViaBtcCoinQuote = via, btc: Double = 50000.0,
                        fee: Double = 0.04) = PoolProfitCompareEngine.compare(
        miner,PoolProfitCompareEngine.NiceHashPayingQuote("EQUIHASH",0.05),quote,btc,
        kwhRateUsd=0.10,usdToCad=1.4,viaBtcFeeRate=fee,nowMs=1000L)

    @Test fun netRankingChangesAfterFeesAndIncludesPowerAndFx() {
        val result = compare()
        assertEquals("ViaBTC",result.betterVenue)
        val pool = requireNotNull(result.viaBtc)
        assertEquals(6.672,pool.powerCostUsdPerDay,1e-9)
        assertEquals(0.84 * 30 * 0.96 - 6.672,pool.netUsdPerDay,1e-9)
        assertEquals(pool.netUsdPerDay * 1.4,pool.netCadPerDay,1e-9)
        assertEquals("NiceHash",compare(fee=0.25).betterVenue)
        assertEquals(21.0 * 0.98 - 6.672,result.niceHash.netUsdPerDay,1e-9)
        assertNull(compare(btc=Double.NaN).betterVenue)
        assertNull(compare(btc=0.0).viaBtc)
    }

    @Test fun differentAlgorithmsAndMalformedUnitsNeverWin() {
        for (bad in listOf(via.copy(miningAlgorithm="SHA256"), via.copy(miningAlgorithm=""),
            via.copy(hashUnit="MSol/s/s"),via.copy(hashUnit="MH/s"),via.copy(coin="BTC"))) {
            assertNull(compare(bad).viaBtc)
            assertNull(compare(bad).betterVenue)
        }
        assertEquals(0.0, PoolProfitCompareEngine.hashrateInPoolUnit(1.0,"TH/s","TH/s/s"),0.0)
        assertEquals("ViaBTC",compare(via.copy(hashUnit="kSol/s",unitOutputUsd=0.03)).betterVenue)
    }

    @Test fun staleOrFutureEstimatesCannotTriggerAndAreNotActualPayouts() {
        val result = compare()
        val rule = MiningProfitAlertRule("t","antminer_z15_pro","BEST",500.0)
        fun fires(now: Long) = PoolProfitCompareEngine.evaluateAlert(rule,result,now).first
        assertTrue(fires(121000L))
        assertFalse(fires(121001L))
        assertFalse(fires(999L))
        assertEquals(MiningDataQuality.STALE,ProvenancedValue.classify(1000L,999L,isRecordedPayoutOrLiveWorker=true).quality)
        assertEquals(MiningDataQuality.ESTIMATE,ProvenancedValue.classify(1000L,2000L).quality)
        assertEquals(MiningDataQuality.ACTUAL,ProvenancedValue.classify(1000L,2000L,isRecordedPayoutOrLiveWorker=true).quality)
        assertTrue(PoolProfitCompareEngine.matchesInputs(result,"antminer_z15_pro",0.10))
        assertFalse(PoolProfitCompareEngine.matchesInputs(result,"antminer-s21-pro",0.10))
        assertFalse(PoolProfitCompareEngine.matchesInputs(result,miner.id,0.25))
    }

    @Test fun convertedMarkIsNotReplacedByUnconvertedCandle() {
        val bars = List(60) { Candle(1000L + it * 3600L,140.0,141.0,139.0,140.0,100.0) }
        val mark = 140.0 / requireNotNull(ExecutionChecks.quoteDivisor("CAD",1.40))
        val r = requireNotNull(AdaptiveAutopilotEngine.evaluateCoinEnsemble("TEST","Kraken","TEST/CAD",
            mark,1.0,200000.0,bars,ChartTimeframe.H1,25.0,10.0,spreadBps=30.0))
        assertEquals(100.0,r.opportunity.priceUsd,1e-9)
        KrakenBuyGuard.requireUsdPricePair("XXBTZUSD")
        for (pair in listOf("ETHCAD","XXBTZCAD","ETHEUR","ETHUSDT","ETHUSDC","ETHBTC"))
            assertTrue(runCatching { KrakenBuyGuard.requireUsdPricePair(pair) }.isFailure)
    }

    @Test fun confirmationWindowExcludesMalformedStaleAndFutureHistory() {
        val bars = List(40) { Candle(1000L + it * 14400L,140.0,141.0,139.0,140.0,100.0) }
        val time = bars.last().timestampSec
        fun valid(now: Long, data: List<Candle> = bars) =
            AdaptiveAutopilotEngine.validHistory(data,ChartTimeframe.H4,now,30)
        assertTrue(valid(time))
        assertFalse(valid(time + 28800L))
        assertFalse(valid(time - 1L))
        assertFalse(valid(time, bars + bars.last()))
        assertFalse(valid(time, bars.dropLast(1) + bars.last().copy(close=Double.NaN)))
    }
}
