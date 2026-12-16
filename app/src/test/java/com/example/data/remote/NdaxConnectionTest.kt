package com.example.data.remote

import com.example.BuildConfig
import com.example.data.local.EncryptedExchangeCredentials
import com.example.domain.models.ConnectedExchange
import com.example.domain.models.LiveExecutionRoute
import com.example.viewmodel.ExchangeHealthState
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NdaxConnectionTest {
    private val stored = EncryptedExchangeCredentials(
        ndaxUserId = "96", ndaxApiKey = "FixtureKey", ndaxApiSecret = "TestSecret"
    )

    @Test
    fun exchangeConfigurationVerificationAndBalanceUseAuthenticatedSocket() = runBlocking {
        val socket = fakeNdax()
        val client = LiveTradingClient(ndaxSocketFactory = socket)
        val status = client.verifyExchangeConnectivity("ndax", stored)
        assertEquals(ExchangeHealthState.CONNECTED, status.state)
        assertTrue(status.detail.contains("NDAX Verified", ignoreCase = true))

        val connector = client.getConnectorStatuses(stored).single { it.route == LiveExecutionRoute.NDAX_DIRECT }
        assertFalse(LiveExecutionRoute.NDAX_DIRECT.isReadOnly)
        assertFalse(connector.isReadOnly)
        assertTrue(connector.supportsLiveAutopilot)

        val snapshot = client.fetchLiveAccountBalance(
            route = LiveExecutionRoute.NDAX_DIRECT,
            stored = stored,
            spotPricesUsd = emptyMap(),
            usdToCadRate = 1.5
        ).getOrThrow()
        assertTrue(snapshot.isSynced)
        assertEquals(20.0, snapshot.totalEquityUsd, 0.00001)
        assertEquals(16.0, snapshot.availableCashUsd, 0.00001)
        assertEquals(2, socket.connects)
        assertTrue(socket.calls.all { it == "AuthenticateUser" || it == "GetAccountPositions" })
    }

    @Test
    fun liveNdaxOrderExecutesViaAuthenticatedSocket() = runBlocking {
        val socket = fakeNdax()
        val result = LiveTradingClient(ndaxSocketFactory = socket).executeLiveOrder(
            route = LiveExecutionRoute.NDAX_DIRECT,
            connectedExchange = ConnectedExchange.NDAX,
            symbol = "BTC",
            isBuy = true,
            notionalUsd = 90.0,
            priceUsd = 90_000.0,
            strategyId = "autopilot_test",
            stored = stored
        )
        if (!ReviewTrading.enabled) {
            assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("Live trading disabled"))
            assertEquals(0, socket.connects)
            assertTrue(socket.calls.isEmpty())
            return@runBlocking
        }
        val receipt = result.getOrThrow()
        assertEquals(LiveExecutionRoute.NDAX_DIRECT, receipt.route)
        assertEquals("77421", receipt.exchangeOrderId)
        assertEquals("BUY", receipt.side)
        assertEquals(0.001, receipt.filledQuantity ?: 0.0, 1e-8)
        assertTrue(socket.calls.contains("SendOrder"))
        assertTrue(socket.calls.contains("GetOrderStatus"))
    }

    private fun fakeNdax() = NdaxReadOnlyGatewayTest.FixtureSocket("LGDigital-Android/${BuildConfig.VERSION_NAME}") { method, _ ->
        when (method) {
            "AuthenticateUser" -> JSONObject("""{"authenticated":true,"user":{"userId":96,"accountId":111,"omsId":1}}""")
            "GetAccountPositions" -> JSONArray("""[{"accountId":111,"productSymbol":"CAD","amount":30,"hold":6}]""")
            "GetInstruments" -> JSONArray("""[{"InstrumentId":1,"Product1Symbol":"BTC","Product2Symbol":"CAD","SessionStatus":"Running","PriceIncrement":1.0,"QuantityIncrement":0.0001,"MinimumQuantity":0.0001}]""")
            "GetLevel1" -> JSONObject("""{"InstrumentId":1,"BestBid":125000.0,"BestOffer":125100.0}""")
            "SendOrder" -> JSONObject("""{"status":"Accepted","OrderId":77421}""")
            "GetOrderStatus" -> JSONObject("""{"OrderId":77421,"OrderState":"FullyExecuted","QuantityExecuted":0.001}""")
            else -> error("Unexpected Ndax operation: $method")
        }
    }
}
