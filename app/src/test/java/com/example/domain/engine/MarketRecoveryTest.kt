package com.example.domain.engine

import com.example.domain.models.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors

class MarketRecoveryTest {
    @get:Rule val folder = TemporaryFolder()
    private fun journal() = KrakenMarketJournal(folder.root)

    @Test fun restartBeforeIdBlocksAnotherSaleAndBuysButAllowsOtherExits() {
        val token = journal().reserve("BTC", false)
        val restarted = journal()
        assertEquals(listOf(token), restarted.pending())
        assertTrue(restarted.describe(token).contains("unknown"))
        assertTrue(runCatching { restarted.reserve("BTC", false) }.isFailure)
        assertTrue(runCatching { restarted.reserve("ETH", true) }.isFailure)
        restarted.resolve(restarted.reserve("ETH", false))
        restarted.recordId(token, "fixture-42")
        assertTrue(journal().describe(token).contains("fixture-42"))
        restarted.resolve(token)
        val next = restarted.reserve("BTC", true)
        assertTrue(runCatching { restarted.resolve(token) }.isFailure)
        assertEquals(listOf(next), restarted.pending())
    }

    @Test fun simultaneousRunnersReserveOnlyOnce() {
        val pool = Executors.newFixedThreadPool(4)
        val start = CountDownLatch(1)
        try {
            val attempts = List(8) {
                pool.submit<Boolean> { start.await(); runCatching { journal().reserve("BTC", false) }.isSuccess }
            }
            start.countDown()
            assertEquals(1, attempts.count { it.get() })
        } finally {
            pool.shutdownNow()
        }
    }

    @Test fun ambiguousRepliesNeverReleaseReservationOrCountAsFills() {
        val ack = JSONObject("""{"error":[],"result":{"txid":["fixture-42"]}}""")
        val reject = JSONObject("""{"error":["EOrder:Insufficient funds"]}""")
        assertEquals("fixture-42", KrakenMarketReply.id(true, ack))
        assertNotNull(KrakenMarketReply.rejection(true, reject))
        assertNull(KrakenMarketReply.rejection(false, reject))
        assertNull(KrakenMarketReply.rejection(true, JSONObject("""{"error":["EService:Timeout"]}""")))
        assertTrue(runCatching { KrakenMarketReply.id(false, ack) }.isFailure)
        for (reply in listOf(null, JSONObject(), JSONObject("""{"error":["W:warning"]}"""),
            JSONObject("""{"error":["EOrder:bad"],"result":{"txid":["x"]}}"""),
            JSONObject("""{"error":[],"result":{"txid":["one","two"]}}"""),
            JSONObject("""{"error":[],"result":{"txid":[false]}}"""))) {
            assertNull(KrakenMarketReply.rejection(true, reply))
            assertTrue(runCatching { KrakenMarketReply.id(true, reply) }.exceptionOrNull() is UnconfirmedOrder)
        }
        assertFalse(ExecutionChecks.isFullFill("closed","1","0.8","12"))
    }

    @Test fun tickersAndChartHistoryMatchUsdBeforeRanking() {
        val raw = MarketTicker("BTC","BTC",140.0,2.0,1400.0,0.0,154.0,126.0,"Kraken",listOf(133.0,140.0))
        val t = requireNotNull(ExecutionChecks.krakenTickerUsd(raw,"XXBTZCAD",1.4))
        assertEquals(100.0,t.priceUsd,1e-9)
        assertEquals(1000.0,t.volume24hUsd,1e-9)
        assertEquals(110.0,t.high24h,1e-9)
        assertEquals(90.0,t.low24h,1e-9)
        assertEquals(95.0,t.hourlyPrices.first(),1e-9)
        assertEquals(raw,ExecutionChecks.krakenTickerUsd(raw,"XBTUSD",Double.NaN))
        assertNull(ExecutionChecks.krakenTickerUsd(raw,"XBTEUR",1.4))
        assertNull(ExecutionChecks.krakenTickerUsd(raw,"XBTCAD",Double.NaN))
        assertNull(ExecutionChecks.krakenTickerUsd(raw.copy(priceUsd=Double.NaN),"XBTUSD",1.4))
    }

    @Test fun invalidScenariosCannotProduceFakeRankingsOrPayouts() {
        val m = VirtualMiningMath
        assertTrue(m.sampleRanking(Double.NaN,0.01).isEmpty())
        assertTrue(m.sampleRanking(1.0,Double.NaN).isEmpty())
        assertTrue(runCatching { m.projectOrder("",1.0,1.0,0.01) }.isFailure)
        assertTrue(runCatching { m.projectOrder("btc",1.0,Double.POSITIVE_INFINITY,0.01) }.isFailure)
        assertTrue(runCatching { m.realizedPnl(0.01,0.012,Double.NaN,0.0) }.isFailure)
        val sample = m.realizedPnl(0.01,0.012,0.02,0.0001)
        assertEquals(0.012 * 0.98 - 0.0001 - 0.0103 - 0.00001,sample.profitBtc,1e-12)
    }

    @Test fun algorithmAndSpeedDimensionsMustAgree() {
        val client = com.example.data.remote.NiceHashMarketplaceClient()
        val quotes = """{"miningAlgorithms":[{"name":"EQUIHASH","min_price":1,"speed_text":"TH/s"},
            {"name":"SHA256","min_price":1,"speed_text":"MSol/s"},
            {"name":"EQUIHASH","min_price":1,"speed_text":"kSol/s"}]}"""
        assertEquals("kSol/s",client.parseMarketSnapshot("{}",quotes,null,null,100L,10).buyerTop10.single().unit)
    }

    @Test fun profitScannerOffersAndRanksOnlySupportedExchanges() {
        assertEquals(listOf("all", "kraken", "coinbase", "ndax"),
            ConnectedExchange.scannerChoices.map { it.id })
        val t = ExchangeMarketTicker("BTC", "USD", "Kraken", "BTC/USD", 100.0, 1.0, 250000.0, 103.0, 94.0, 10.0)
        val all = ConnectedExchange.ALL_CONNECTED
        listOf("Kraken", "Kraken Pro", "Coinbase", "Coinbase Advanced", "NDAX", "NDAX Canada").forEach { venue ->
            assertTrue(ExecutionChecks.eligibleTicker(all, t.copy(exchangeName = venue)))
        }
        listOf("KuCoin", "Bitstamp", "Binance", "Gemini", "dYdX", "Crypto.com").forEach { venue ->
            assertFalse(ExecutionChecks.eligibleTicker(all, t.copy(exchangeName = venue)))
        }
    }

    @Test fun scansRejectOtherVenuesMissingSpreadsAndBadVolume() {
        for (route in LiveExecutionRoute.entries) {
            val venue = ExecutionChecks.venue(route)
            assertEquals(route.id, venue.id + "_direct")
        }
        val t = ExchangeMarketTicker("BTC","USD","Kraken","BTC/USD",100.0,1.0,250000.0,103.0,94.0,10.0)
        fun eligible(row: ExchangeMarketTicker) = ExecutionChecks.eligibleTicker(ConnectedExchange.KRAKEN, row)
        assertTrue(eligible(t))
        assertFalse(eligible(t.copy(exchangeName="KuCoin")))
        assertFalse(eligible(t.copy(spreadBps=Double.NaN)))
        assertFalse(eligible(t.copy(volume24hUsd=Double.POSITIVE_INFINITY)))
        assertFalse(eligible(t.copy(low24h=110.0)))
        assertNull(ExecutionChecks.spread(101.0,100.0))
    }
}
