package com.example.data.remote

import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.json.*
import java.math.BigDecimal as D
import java.util.UUID
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.TimeUnit

class ParallelSpotTest {
    @Test fun selectedCurrencyPairsSurviveDiscoveryCutoff() {
        val rows=(1..30).map { Triple("A$it","A$it-USD","USD") } +
            listOf(Triple("BTC","BTC-CAD","CAD"),Triple("BTC","BTC-USD","USD"))
        assertEquals(24,selectSpotProducts(rows,null).size)
        assertEquals(rows.takeLast(2),selectSpotProducts(rows,setOf("BTC-CAD","BTC-USD")))
        assertTrue(selectSpotProducts(rows,emptySet()).isEmpty())
    }
    @Test fun fullCatalogPricesALiquidPairAndFollowsTheCoinbasePageToken() {
        val listed = listOf("DOGE", "BTC", "SHIB", "ETH")
        assertEquals(listOf("BTC", "ETH"), ndaxFeeProbeAssets(listed, true))
        assertEquals(listOf("DOGE"), ndaxFeeProbeAssets(listOf("DOGE", "SHIB"), true))
        assertEquals(listed, ndaxFeeProbeAssets(listed, false))
        assertEquals(D("0.002"), ndaxFeeRate(1, 1, 2, D("0.002"), D("100")))
        assertEquals(D("0.0100000000000000"), ndaxFeeRate(2, 1, 2, D.ONE, D("100")))
        val more = JSONObject("""{"pagination":{"has_next":true,"next_cursor":"abc"}}""")
        assertEquals("abc", coinbaseProductCursor(more))
        val done = JSONObject("""{"has_next":true,"cursor":"ignored","pagination":{"has_next":false,"next_cursor":"abc"}}""")
        assertNull(coinbaseProductCursor(done))
    }
    @Test fun ndaxBalanceCheckSeparatesAmbiguityFromAccountCredentials() {
        val cad = NdaxReadOnlyGateway.Position("CAD", 100.0, 25.0)
        val btc = NdaxReadOnlyGateway.Position("BTC", 0.5, 0.0)
        val funds = checkedNdaxFunds(listOf(cad, btc), 123L)
        assertEquals(0, D("75").compareTo(funds.available.getValue("CAD")))
        assertEquals(123L, funds.timestamp)
        val failure = assertThrows(NdaxCheckFailure::class.java) {
            checkedNdaxFunds(listOf(cad, btc, cad), 123L)
        }
        assertEquals(NdaxCheckStage.BALANCES, failure.stage)
    }

    @Test fun ndaxCadDiscoveryRejectsUnsafeOrUnselectedMarkets() {
        val valid = JSONObject("""{"InstrumentId":4,"Product1":1,"Product2":2,"Product1Symbol":" btc ",
            "Product2Symbol":" cad ","SessionStatus":"RUNNING","PriceIncrement":0.01,
            "QuantityIncrement":0.00000001,"MinimumQuantity":0.00001}""")
        val row = requireNotNull(readNdaxCadMarket(valid, setOf("BTC")))
        assertEquals(Fiat.CAD, row.market.quote)
        assertEquals("BTC", row.market.asset)
        assertEquals(4, row.id)
        assertNull(readNdaxCadMarket(valid, setOf("ETH")))
        assertNull(readNdaxCadMarket(JSONObject(valid.toString()).put("Product2Symbol", "USD"), null))
        assertNull(readNdaxCadMarket(JSONObject(valid.toString()).put("SessionStatus", 2), null))
        assertNull(readNdaxCadMarket(JSONObject(valid.toString()).put("PriceIncrement", 0), null))
        val missingLimit = JSONObject(valid.toString()).apply { remove("MinimumQuantity") }
        assertNull(readNdaxCadMarket(missingLimit, null))
    }

    @Test fun everyListedBaseStaysEligibleUntilAListIsChosen() {
        assertTrue(tradableBase("ada", null))
        assertFalse(tradableBase("USDC", null))
        assertFalse(tradableBase("CAD", null))
        assertFalse(tradableBase("USD", null))
        assertTrue(tradableBase("ETH", setOf("ETH", "BTC")))
        assertFalse(tradableBase("SOL", setOf("ETH", "BTC")))
    }
    @Test fun noFallbackToOtherCashOrStablecoins() {
        val balances=mapOf("CAD" to D.TEN,"USDC" to D.ONE)
        assertEquals("CAD 10.00 · free cash",cashStatus(Fiat.CAD,true,balances))
        assertTrue(cashStatus(Fiat.USD,true,balances).endsWith("balance unavailable"))
        assertTrue(cashStatus(Fiat.CAD,false,balances).endsWith("no verified pair"))
        assertTrue(cashStatus(Fiat.CAD,true,mapOf("CAD" to D.ZERO)).endsWith("no free cash"))
    }
    @get:Rule val folder = TemporaryFolder()
    private val time = 1800000000000L
    private val caps = SpotVenue.values().flatMap { v -> Fiat.values().map { q ->
        (v to q) to QuoteLimits(D("25"),D("100"),D("0.01"))
    } }.toMap()
    private fun signal(v:SpotVenue,q:Fiat=Fiat.CAD) = SpotSignal(v,"BTC",q,Action.BUY,time,
        D("100"),D("0.001"),D("0.001"),D.ONE,when(v) {
            SpotVenue.KRAKEN -> "XBT$q"
            SpotVenue.COINBASE -> "BTC-$q"
            SpotVenue.NDAX -> "5"
        },D("25"))
    private inner class Fake(override val venue:SpotVenue,override val binding:String=venue.name) : SpotPort {
        var asOf = time
        var cash = mapOf("CAD" to D("100"))
        var failed = false
        var lost = false
        var pending = false
        var partial = false
        var barrier:CyclicBarrier? = null
        var sends = mutableListOf<Ticket>()
        override suspend fun funds():Funds {
            barrier?.await(5,TimeUnit.SECONDS)
            check(!failed)
            return Funds(cash,asOf)
        }
        override suspend fun send(ticket:Ticket):String {
            sends.add(ticket)
            check(!lost)
            return "abc"
        }
        override suspend fun terminal(ticket:Ticket,orderId:String):Settlement? {
            if (pending) return null
            val qty = if (partial) ticket.size.divide(D("2")) else ticket.size
            return Settlement(qty,qty*ticket.signal.limit,D.ZERO,D.ZERO)
        }
    }
    private fun run(vararg ports:SpotPort, plans:(SpotVenue)->List<SpotSignal> = { listOf(signal(it)) }) =
        runBlocking { ParallelSpot(folder.root){time}.cycle(ports.toList(),caps,{ true }){plans(it)} }
    @Test fun threeWorkersReallyOverlapAndOnlySpendLocalQuote() {
        val gate = CyclicBarrier(3)
        val ps = SpotVenue.values().map { Fake(it).apply { barrier=gate } }
        ps[0].cash = mapOf("USD" to D("10"))
        ps[1].cash = mapOf("CAD" to D("20"))
        ps[2].cash = mapOf("USDC" to D("500"))
        val result = run(*ps.toTypedArray()){listOf(signal(it), signal(it,Fiat.USD))}
        assertEquals(2,result.values.count{it==SpotResult.FILLED})
        assertEquals(Fiat.USD,ps[0].sends.single().signal.fiat)
        assertEquals(D("0.094"),ps[0].sends.single().size)
        assertEquals(D("0.188"),ps[1].sends.single().size)
        assertTrue(ps[2].sends.isEmpty())
    }
    @Test fun failedExchangeDoesNotCancelSiblings() {
        val ps = SpotVenue.values().map { Fake(it) }
        ps[1].failed=true
        val result=run(*ps.toTypedArray())
        assertEquals(SpotResult.ERROR,result[SpotVenue.NDAX])
        assertEquals(2,result.values.count{it==SpotResult.FILLED})
    }
    @Test fun lostAckSurvivesRestartAndNeverReplays() {
        val f=Fake(SpotVenue.KRAKEN).apply { lost=true }
        assertEquals(SpotResult.ERROR,run(f)[f.venue])
        assertEquals(SpotResult.CHECK_ORDER,run(f)[f.venue])
        assertEquals(1,f.sends.size)
    }
    @Test fun delayedPartialReconcilesOnlyOnceAndCannotSellExternalCoins() {
        val f=Fake(SpotVenue.COINBASE).apply { pending=true }
        assertEquals(SpotResult.CHECK_ORDER,run(f)[f.venue])
        f.pending=false
        f.partial=true
        assertEquals(SpotResult.PARTIAL,run(f)[f.venue])
        f.partial=false
        f.cash=mapOf("BTC" to D("50"))
        fun sell(q:Fiat)=run(f){listOf(signal(it,q).copy(timestamp=time-1,action=Action.SELL))}
        assertEquals(SpotResult.SKIPPED,sell(Fiat.USD)[f.venue])
        assertEquals(SpotResult.SKIPPED,sell(Fiat.CAD)[f.venue])
        val r=runBlocking { ParallelSpot(folder.root){time+1000}.cycle(listOf(f),caps,{true}){
            listOf(signal(it).copy(action=Action.SELL,timestamp=time+1000))
        } }
        assertEquals(SpotResult.FILLED,r[f.venue])
        assertEquals(D("0.123"),f.sends.last().size)
    }
    @Test fun changedKeysCannotClaimOldBook() {
        val first=Fake(SpotVenue.NDAX)
        run(first)
        val replacement=Fake(first.venue,"replacement")
        assertEquals(SpotResult.OFF,run(replacement)[first.venue])
        assertTrue(replacement.sends.isEmpty())
    }
    @Test fun wrongVenueStaleAndFutureIgnored() {
        val f=Fake(SpotVenue.NDAX)
        run(f){listOf(signal(SpotVenue.COINBASE),signal(it).copy(timestamp=time-30001),signal(it).copy(timestamp=time+1))}
        assertTrue(f.sends.isEmpty())
    }
    @Test fun revokedBeforeSubmission() {
        val f=Fake(SpotVenue.KRAKEN)
        var checks=0
        runBlocking { ParallelSpot(folder.root){time}.cycle(listOf(f),caps,{ ++checks==1 }){listOf(signal(it))} }
        assertTrue(f.sends.isEmpty())
    }
    @Test fun krakenHoldsAndConfirmedFill() = runBlocking {
        val t=Ticket(signal(SpotVenue.KRAKEN),D("0.1"),UUID.randomUUID().toString())
        val k=KrakenSpot("a"){ method,args -> when(method){
            "BalanceEx" -> JSONObject("""{"ZCAD":{"balance":50,"hold_trade":20}}""")
            "AddOrder" -> {
                assertEquals("IOC",args["timeinforce"])
                assertEquals("XBTCAD",args["pair"])
                JSONObject("""{"txid":["ORDER"]}""")
            }
            else -> JSONObject("""{"ORDER":{"cl_ord_id":"${t.clientId}","vol":"0.1","descr":{"type":"buy","pair":"XBTCAD"},"status":"closed","vol_exec":"0.1","cost":"10","fee":"0.01"}}""")
        } }
        assertEquals(D("30"),k.funds().available["CAD"])
        assertEquals(D("0.01"),k.terminal(t,k.send(t))!!.quoteFee)
    }
    @Test fun coinbaseNoTransfersAndNoCrossPortfolio() = runBlocking {
        val t=Ticket(signal(SpotVenue.COINBASE,Fiat.USD),D("0.1"),UUID.randomUUID().toString())
        val cb=CoinbaseSpot("b","p"){ _,path,body -> when {
            path=="key_permissions" -> JSONObject("""{"can_view":true,"can_trade":true,"can_transfer":false,"portfolio_uuid":"p"}""")
            path.startsWith("accounts") -> JSONObject("""{"has_next":false,"accounts":[{"retail_portfolio_id":"other"},{"retail_portfolio_id":"p","active":true,"ready":true,"currency":"USD","available_balance":{"currency":"USD","value":"12"}}]}""")
            path=="orders" -> {
                assertTrue(body!!.getJSONObject("order_configuration").has("sor_limit_ioc"))
                JSONObject("""{"success":true,"success_response":{"order_id":"abc","client_order_id":"${t.clientId}","product_id":"BTC-USD"}}""")
            }
            else -> JSONObject("""{"order":{"order_id":"abc","client_order_id":"${t.clientId}","side":"BUY","product_id":"BTC-USD","retail_portfolio_id":"p","status":"FILLED","settled":true,"filled_size":"0.1","filled_value":"10","total_fees":"0.02"}}""")
        } }
        assertEquals(D("12"),cb.funds().available["USD"])
        assertEquals(D("0.02"),cb.terminal(t,cb.send(t))!!.quoteFee)
    }
    @Test fun ndaxMatchesTradeFeesAndAccount() = runBlocking {
        val t=Ticket(signal(SpotVenue.NDAX),D("0.1"),UUID.randomUUID().toString())
        var client=0L
        val n=NdaxSpot("c",1,2,{listOf(NdaxReadOnlyGateway.Position("CAD",30.0,5.0))},
            {method,p ->
                assertEquals(2,p.getInt("AccountId"))
                if(method=="SendOrder"){
                    assertEquals(3,p.getInt("TimeInForce"))
                    client=p.getLong("ClientOrderId")
                    JSONObject("""{"status":"Accepted","OrderId":123}""")
                }else JSONObject("""{"Account":2,"Instrument":5,"OrderId":123,"ClientOrderId":$client,"Side":"Buy","OrderState":"FullyExecuted","QuantityExecuted":"0.1"}""")
            },mapOf("BTCCAD" to 5),mapOf(6 to "BTC")){
                JSONArray("""[{"orderId":123,"clientOrderId":$client,"accountId":2,"omsId":1,"instrumentId":5,"tradeId":4,"quantity":"0.1","value":"10","feeProductId":6,"fee":"0.0002"}]""")
            }
        assertEquals(D("25.0"),n.funds().available["CAD"])
        assertEquals(D("0.0002"),n.terminal(t,n.send(t))!!.baseFee)
    }

    @Test fun eachCurrencyKeepsItsOwnDailyCapAndHoldings() {
        val f=Fake(SpotVenue.KRAKEN)
        f.cash=mapOf("CAD" to D("100"), "USD" to D("100"))
        val limits=caps.mapValues { QuoteLimits(D("25"),D("25"),D("0.01")) }
        fun tick(q:Fiat,asset:String,offset:Long) = runBlocking {
            ParallelSpot(folder.root){time+offset}.cycle(listOf(f),limits,{true}){
                listOf(signal(it,q).copy(asset=asset,timestamp=time+offset,maxPositions=4))
            }.getValue(f.venue)
        }
        assertEquals(SpotResult.FILLED,tick(Fiat.CAD,"BTC",0))
        assertEquals(SpotResult.SKIPPED,tick(Fiat.CAD,"ETH",1000))
        assertEquals(SpotResult.FILLED,tick(Fiat.USD,"BTC",2000))
    }
    @Test fun monitorExitsCadEvenWhenStrategyScannerUnavailable() = runBlocking {
        val ports=SpotVenue.values().map { Fake(it) }
        run(*ports.toTypedArray())
        ports.forEach { it.asOf=time+60000; it.cash=mapOf("BTC" to D("20")) }
        val reports=kotlinx.coroutines.channels.Channel<SpotResult>(3)
        val monitor=launch {
            ParallelSpot(folder.root){time+60000}.monitor(ports,caps,{true},
                {error("scanner unavailable")},{_,r->reports.trySend(r)},
                {listOf(signal(it).copy(limit=D("90"),timestamp=time+60000,observeOnly=true,hardStopPct=D("5")))})
        }
        withTimeout(5000) { repeat(3){ assertEquals(SpotResult.FILLED,reports.receive()) } }
        monitor.cancelAndJoin()
        ports.forEach {
            assertEquals(2,it.sends.size)
            assertEquals(Action.SELL,it.sends.last().signal.action)
            assertEquals(Fiat.CAD,it.sends.last().signal.fiat)
            assertEquals(it.sends.first().size,it.sends.last().size)
        }
    }
    @Test fun hardStopOnlySellsLocallyConfirmedSize() {
        val f=Fake(SpotVenue.NDAX)
        run(f)
        f.cash=mapOf("BTC" to D("20"))
        f.asOf=time+60000
        runBlocking {
            ParallelSpot(folder.root){time+60000}.cycle(listOf(f),caps,{true}){
                listOf(signal(it).copy(limit=D("90"),timestamp=time+60000,observeOnly=true,hardStopPct=D("5")))
            }
        }
        assertEquals(Action.SELL,f.sends.last().signal.action)
        assertEquals(f.sends.first().size,f.sends.last().size)
    }
    @Test fun parallelInstancesNeverSubmitTwice() = runBlocking {
        val f=Fake(SpotVenue.COINBASE)
        val gate=CompletableDeferred<Unit>()
        val release=CompletableDeferred<Unit>()
        val owner=async {
            ParallelSpot(folder.root){time}.cycle(listOf(f),caps,{true}){
                gate.complete(Unit)
                release.await()
                listOf(signal(it))
            }
        }
        withTimeout(5000){gate.await()}
        val other=ParallelSpot(folder.root){time}.cycle(listOf(f),caps,{true}){listOf(signal(it))}
        release.complete(Unit)
        owner.await()
        assertEquals(SpotResult.BUSY,other[f.venue])
        assertEquals(1,f.sends.size)
    }
    @Test fun savedBearerAndTransferPermissionBlocked() {
        assertThrows(IllegalArgumentException::class.java){
            SpotConnections { _,_-> false }.coinbase("key","eyJ.token","p")
        }
        val cb=CoinbaseSpot("test","p"){_,_,_->JSONObject("""{"can_view":true,"can_trade":true,"can_transfer":true,"portfolio_uuid":"p"}""")}
        assertThrows(IllegalArgumentException::class.java){runBlocking{cb.funds()}}
    }
    @Test fun jwtCannotSignWithdrawals() {
        assertThrows(IllegalArgumentException::class.java){
            CoinbaseCdpJwt.requestToken("key","unused","POST api.coinbase.com/api/v3/brokerage/withdrawals")
        }
    }

    @Test fun staleBalanceCannotSendAnOrder() {
        val f=Fake(SpotVenue.NDAX)
        f.asOf=time-15001
        assertEquals(SpotResult.SKIPPED,run(f)[f.venue])
        assertTrue(f.sends.isEmpty())
    }
    @Test fun timeoutDoesNotCancelOtherMarkets() {
        val f=Fake(SpotVenue.COINBASE)
        val k=Fake(SpotVenue.KRAKEN)
        val results=runBlocking {
            ParallelSpot(folder.root){time}.cycle(listOf(f,k),caps,{true}) {
                if (it==SpotVenue.COINBASE) withTimeout(5){delay(200)}
                listOf(signal(it))
            }
        }
        assertEquals(SpotResult.ERROR,results[f.venue])
        assertEquals(SpotResult.FILLED,results[k.venue])
    }

    @Test fun fullCashWithoutReserveOrDailyCeilingAcrossSixBooks() {
        val ports=SpotVenue.values().map { Fake(it) }
        ports.forEach { it.cash=mapOf("CAD" to D("12500"), "USD" to D("3456")) }
        val full=caps.mapValues { QuoteLimits.full(D.ZERO) }
        for ((index,q) in Fiat.values().withIndex()) {
            val now=time+1000L*index
            ports.forEach { it.asOf=now }
            val result=runBlocking {
                ParallelSpot(folder.root){now}.cycle(ports,full,{true}) {
                    listOf(signal(it,q).copy(requested=null,timestamp=now,maxPositions=3))
                }
            }
            assertEquals(3,result.values.count { it==SpotResult.FILLED })
            for (p in ports) {
                val ticket=p.sends.last()
                assertEquals(q,ticket.signal.fiat)
                assertEquals(0,(ticket.size*ticket.signal.limit).compareTo(p.cash.getValue(q.name)))
            }
        }
    }

    @Test fun feeAndLotSizeDoNotPermitAnOverdraft() {
        val p=Fake(SpotVenue.COINBASE)
        p.cash=mapOf("CAD" to D("10200.03"))
        val full=caps.mapValues { QuoteLimits.full(D("0.02")) }
        runBlocking { ParallelSpot(folder.root){time}.cycle(listOf(p),full,{true}){
            listOf(signal(it).copy(requested=null))
        } }
        val t=p.sends.single()
        assertEquals(0,t.size.compareTo(D("100")))
        assertTrue(t.size*t.signal.limit*D("1.02")<=p.cash.getValue("CAD"))
    }

    @Test fun parallelCandidatesShareAvailableCashWithoutFixedDollarLimit() {
        val p=Fake(SpotVenue.KRAKEN)
        p.cash=mapOf("CAD" to D("2000"))
        runBlocking { ParallelSpot(folder.root){time}.cycle(listOf(p),caps.mapValues { QuoteLimits.full(D.ZERO) },{true}){
            listOf("BTC","ETH").map { asset -> signal(it).copy(requested=null,asset=asset,maxPositions=2) }
        } }
        assertEquals(0,p.sends.single().size.compareTo(D("10")))
    }

    @Test fun krakenBlocksWithdrawalCapabilityBeforeSubmitting() {
        val p=KrakenSpot("test"){method,_ ->
            assertEquals("GetApiKeyInfo",method)
            JSONObject("""{"permissions":["query-funds","modify-trades","query-open-trades","query-closed-trades","withdraw-funds"]}""")
        }
        assertThrows(IllegalArgumentException::class.java){p.tradingFee(listOf("XBTCAD"))}
    }
}
