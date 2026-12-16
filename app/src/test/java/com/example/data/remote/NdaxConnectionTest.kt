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
    fun lockedBuildRejectsNdaxOrderBeforeOpeningTheSocket() = runBlocking {
        val socket = fakeNdax()
        val attempt = LiveTradingClient(ndaxSocketFactory = socket).executeLiveOrder(
            route = LiveExecutionRoute.NDAX_DIRECT,
            connectedExchange = ConnectedExchange.NDAX,
            symbol = "BTC",
            isBuy = true,
            notionalUsd = 90.0,
            priceUsd = 90_000.0,
            strategyId = "autopilot_test",
            stored = stored
        )
        val failure = attempt.exceptionOrNull()
        assertTrue(failure is IllegalStateException)
        assertEquals("Live trading is disabled in this build.", failure?.message)
        assertEquals(0, socket.connects)
        assertTrue("No authentication or order command may be emitted", socket.calls.isEmpty())
    }

    private fun fakeNdax() = NdaxReadOnlyGatewayTest.FixtureSocket("LGDigital-Android/${BuildConfig.VERSION_NAME}") { method, _ ->
        when (method) {
            "AuthenticateUser" -> JSONObject("""{"authenticated":true,"user":{"userId":96,"accountId":111,"omsId":1}}""")
            "GetAccountPositions" -> JSONArray("""[{"accountId":111,"productSymbol":"CAD","amount":30,"hold":6}]""")
            else -> error("Unexpected Ndax operation: $method")
        }
    }
}
