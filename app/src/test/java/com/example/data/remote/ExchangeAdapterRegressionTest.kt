package com.example.data.remote

import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal as D
import java.util.UUID

class ExchangeAdapterRegressionTest {
    private fun coinbaseProduct(asset: String = "BTC", quote: String = "CAD") =
        JSONObject().put("product_id", "$asset-$quote").put("product_type","SPOT")
            .put("base_currency_id",asset).put("quote_currency_id",quote)
            .put("status","online").put("price_increment","0.01").put("base_increment","0.000001")
            .put("base_min_size","0.00001").put("quote_min_size","1")

    @Test fun onlyNativeCoinbaseCashPairsAreEligible() {
        assertNotNull(coinbaseSpotRules(coinbaseProduct(),"BTC",Fiat.CAD))
        assertNotNull(coinbaseSpotRules(coinbaseProduct(quote="USD"),"BTC",Fiat.USD))
        assertNull(coinbaseSpotRules(coinbaseProduct(quote="USD"),"BTC",Fiat.CAD))
        assertNull(coinbaseSpotRules(coinbaseProduct(quote="USD").put("quote_currency_id","USDC"),"BTC",Fiat.USD))
        assertNull(coinbaseSpotRules(coinbaseProduct().put("view_only",true),"BTC",Fiat.CAD))
        assertNull(coinbaseSpotRules(coinbaseProduct().put("cancel_only",true),"BTC",Fiat.CAD))
        assertNull(coinbaseSpotRules(coinbaseProduct().put("product_type","FUTURE"),"BTC",Fiat.CAD))
        assertThrows(IllegalArgumentException::class.java) {
            coinbaseSpotRules(coinbaseProduct().put("price_increment","0"),"BTC",Fiat.CAD)
        }
    }

    @Test fun missingCoinbaseMarketDoesNotHideAuthOrRateLimitFailure() {
        for (status in listOf(401,403,404,429,503)) {
            val port=CoinbaseSpot("test","portfolio") { method,path,_ ->
                assertEquals("GET",method)
                assertEquals("products/BTC-CAD",path)
                throw CoinbaseHttpStatus(status)
            }
            if (status == 404) assertNull(port.product("BTC-CAD"))
            else assertEquals(status,assertThrows(CoinbaseHttpStatus::class.java) {
                port.product("BTC-CAD")
            }.code)
        }
    }

    private val ticket = Ticket(
        SpotSignal(SpotVenue.NDAX,"BTC",Fiat.CAD,Action.BUY,1L,D("100"),D("0.01"),D("0.01"),
            D.ONE,"5",null),
        D("0.10"),"28c98995-f1ee-4629-bb32-5a30315d4e1c"
    )
    private val client = UUID.fromString(ticket.clientId).leastSignificantBits and 0x1fffffffffffffL
    private fun order(state: String, quantity: String) = JSONObject()
        .put("Account",2).put("Instrument",5).put("OrderId",123).put("ClientOrderId",client)
        .put("Side","Buy").put("OrderState",state).put("QuantityExecuted",quantity)
    private fun fill(id: Int, qty: String, value: String, product: Int, fee: String) = JSONObject()
        .put("orderId",123).put("accountId",2).put("omsId",1).put("instrumentId",5)
        .put("clientOrderId",client).put("tradeId",id).put("side",0)
        .put("quantity",qty).put("value",value).put("feeProductId",product).put("fee",fee)
    private fun ndax(state: String, qty: String, page: (Int)->JSONArray) =
        NdaxSpot("test",1,2,{error("No balance call expected")},{ method, args ->
            assertEquals("GetOrderStatus",method)
            assertEquals(123L,args.getLong("OrderId"))
            order(state,qty)
        },mapOf("BTCCAD" to 5),mapOf(6 to "BTC",7 to "CAD")) {
            assertEquals(2,it.getInt("AccountId"))
            assertEquals(100,it.getInt("Count"))
            page(it.getInt("StartIndex"))
        }

    @Test fun ndaxUsesExactAvailableBalanceAndNeverSpendsHolds()=runBlocking {
        val port = NdaxSpot("test",1,2,{
            listOf(NdaxReadOnlyGateway.Position("CAD",D("9007199254740992.11"),D("9007199254740992.10")),
                NdaxReadOnlyGateway.Position("USD",D("2"),D("3")))
        },{ _,_ -> error("No order call expected") },emptyMap(),emptyMap(),{ error("No history call expected") })
        assertEquals(mapOf("CAD" to D("0.01"),"USD" to D.ZERO),port.funds().available)
    }

    @Test fun ndaxPagesPartialCancelAndDeduplicatesOverlap()=runBlocking {
        val offsets=mutableListOf<Int>()
        val first=fill(1,"0.02","2",6,"0.0001")
        val port=ndax("Canceled","0.03") { offset ->
            offsets += offset
            if (offset == 0) JSONArray().put(first).also { a ->
                repeat(99) { a.put(JSONObject().put("orderId",200+it)) }
            } else JSONArray().put(first).put(fill(2,"0.01","1",7,"0.01"))
        }
        val settled=checkNotNull(port.terminal(ticket,"123"))
        assertEquals(listOf(0,100),offsets)
        assertEquals(D("0.03"),settled.executed)
        assertEquals(D("3"),settled.cost)
        assertEquals(D("0.0001"),settled.baseFee)
        assertEquals(D("0.01"),settled.quoteFee)
    }

    @Test fun ndaxDoesNotGuessAtMissingOrUnsettledFills()=runBlocking {
        val port=ndax("Canceled","0.03") { JSONArray().put(fill(1,"0.02","2",6,"0.0001")) }
        assertNull(port.terminal(ticket,"123"))
        assertNull(ndax("Working","0.02"){ error("Order still working") }.terminal(ticket,"123"))
        assertEquals(D.ZERO,ndax("Canceled","0"){ error("Nothing filled") }.terminal(ticket,"123")?.executed)
    }

    @Test fun ndaxRejectsConflictingDuplicateAndUnrelatedSide() {
        val conflict = ndax("Canceled","0.03") {
            JSONArray().put(fill(1,"0.02","2",6,"0")).put(fill(1,"0.01","1",6,"0"))
        }
        val oppositeSide = ndax("Canceled","0.02") {
            JSONArray().put(fill(1,"0.02","2",6,"0").put("side",1))
        }
        for (port in listOf(conflict,oppositeSide)) assertThrows(IllegalArgumentException::class.java) {
            runBlocking { port.terminal(ticket,"123") }
        }
    }

    @Test fun ndaxLimitsHistoryScansAndRejectsIncorrectFullFill()=runBlocking {
        var pages=0
        val port=ndax("Canceled","0.03") {
            pages++
            JSONArray().also { a -> repeat(100) { a.put(JSONObject().put("orderId",200+it)) } }
        }
        assertNull(port.terminal(ticket,"123"))
        assertEquals(5,pages)
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { ndax("FullyExecuted","0.02"){ error("Reported quantity is inconsistent") }.terminal(ticket,"123") }
        }
        Unit
    }
}
