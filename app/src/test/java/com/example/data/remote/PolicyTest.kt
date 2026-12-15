package com.example.data.remote
import com.example.domain.models.ConnectedExchange
import com.example.domain.models.ExchangeMarketTicker
import com.example.domain.models.LiveExecutionRoute
import com.example.domain.models.ExecutionMode
import com.example.domain.engine.ExecutionChecks
import com.example.data.local.EncryptedExchangeCredentials
import org.junit.Assert.*
import org.junit.Test

class PolicyTest {
    @Test fun allConfiguredSupportedExchangesSupportLiveAutopilot() {
        val statuses = LiveTradingClient().getConnectorStatuses(
            EncryptedExchangeCredentials(
                krakenApiKey = "key",
                krakenApiSecret = "secret",
                coinbaseApiKey = "organizations/org/apiKeys/key",
                coinbaseApiSecret = "-----BEGIN EC PRIVATE KEY-----\nfixture\n-----END EC PRIVATE KEY-----",
                ndaxUserId = "96",
                ndaxApiKey = "ndax-key",
                ndaxApiSecret = "ndax-secret"
            )
        )
        assertEquals(
            setOf(
                LiveExecutionRoute.KRAKEN_DIRECT,
                LiveExecutionRoute.COINBASE_DIRECT,
                LiveExecutionRoute.NDAX_DIRECT
            ),
            statuses.filter { it.supportsLiveAutopilot }.map { it.route }.toSet()
        )
        assertTrue(LiveTradingClient().getConnectorStatuses().none { it.supportsLiveAutopilot })
    }
    @Test fun onlyClosedFullOrdersCount() {
        assertTrue(ExecutionChecks.isFullFill("closed","1","1.0","100"))
        assertFalse(ExecutionChecks.isFullFill("closed","1","0.5","50"))
        assertFalse(ExecutionChecks.isFullFill("open","1","1","100"))
    }
    private fun status(key: String, secret: String) = LiveTradingClient().getConnectorStatuses(
        EncryptedExchangeCredentials(coinbaseApiKey = key, coinbaseApiSecret = secret)
    ).single { it.route == LiveExecutionRoute.COINBASE_DIRECT }

    @Test fun onlySupportedConnectors() {
        val routes = LiveTradingClient().getConnectorStatuses().map { it.route }
        assertEquals(setOf(LiveExecutionRoute.KRAKEN_DIRECT, LiveExecutionRoute.NDAX_DIRECT,
            LiveExecutionRoute.COINBASE_DIRECT), routes.toSet())
        assertTrue(LiveExecutionRoute.values().filterNot { it in routes }.all { !it.supported && it.isReadOnly })
    }
    @Test fun readOnlyCredentialsCannotStayLive() {
        val staticBearer = status("a", "eyJ.test")
        assertTrue(staticBearer.isConfigured && staticBearer.isReadOnly && staticBearer.detail.contains("read-only"))
        assertTrue(staticBearer.requiresPause(ExecutionMode.LIVE, false))
        assertFalse(staticBearer.requiresPause(ExecutionMode.PAPER, false))

        val cdpKey = status("organizations/x/apiKeys/y", "-----BEGIN PRIVATE KEY-----")
        assertTrue(cdpKey.isConfigured && !cdpKey.isReadOnly && cdpKey.supportsLiveAutopilot)
        assertFalse(cdpKey.requiresPause(ExecutionMode.LIVE, false))
    }
    @Test fun rotationAndDeletionPause() {
        val legacy = status("legacy", "secret")
        assertFalse(legacy.isReadOnly)
        assertTrue(legacy.requiresPause(ExecutionMode.LIVE, true))
        assertTrue(legacy.requiresPause(ExecutionMode.PAPER, true))
        assertTrue(status("", "").requiresPause(ExecutionMode.LIVE, false))
        assertFalse(legacy.requiresPause(ExecutionMode.PAPER, false))
    }
    @Test fun cadNeedsFxAndUsdDoesNot() {
        assertEquals(100.0, 140.0 / ExecutionChecks.quoteDivisor("CAD",1.4)!!, 0.00001)
        assertNull(ExecutionChecks.quoteDivisor("CAD", Double.NaN))
        assertEquals(1.0, ExecutionChecks.quoteDivisor("USD", Double.NaN)!!, 0.0)
    }
    @Test fun configuredNdaxSupportsLiveAutopilotAndIsNotReadOnly() {
        val statuses = LiveTradingClient().getConnectorStatuses(
            EncryptedExchangeCredentials(
                krakenApiKey = "key",
                krakenApiSecret = "secret",
                ndaxUserId = "96",
                ndaxApiKey = "ndax-key",
                ndaxApiSecret = "ndax-secret"
            )
        )
        val ndax = statuses.single { it.route == LiveExecutionRoute.NDAX_DIRECT }
        assertTrue(ndax.isConfigured)
        assertFalse(ndax.isReadOnly)
        assertTrue(ndax.supportsLiveAutopilot)
        assertEquals(
            setOf(LiveExecutionRoute.KRAKEN_DIRECT, LiveExecutionRoute.NDAX_DIRECT),
            statuses.filter { it.supportsLiveAutopilot }.map { it.route }.toSet()
        )
    }
    @Test fun ndaxAndCadMarketsPassRealisticVolumeCutoff() {
        val ndaxTicker = ExchangeMarketTicker(
            symbol = "XRP", quoteCurrency = "CAD", exchangeName = "NDAX", pairLabel = "XRP/CAD",
            priceUsd = 2.0, change24hPct = 1.5, volume24hUsd = 6_000.0, high24h = 2.1, low24h = 1.9, spreadBps = 12.0
        )
        val krakenCadTicker = ndaxTicker.copy(exchangeName = "Kraken", volume24hUsd = 12_000.0)
        val krakenUsdLowVolTicker = krakenCadTicker.copy(quoteCurrency = "USD", pairLabel = "XRP/USD")
        assertTrue(ExecutionChecks.eligibleTicker(ConnectedExchange.NDAX, ndaxTicker))
        assertTrue(ExecutionChecks.eligibleTicker(ConnectedExchange.KRAKEN, krakenCadTicker))
        assertFalse(ExecutionChecks.eligibleTicker(ConnectedExchange.KRAKEN, krakenUsdLowVolTicker))
    }
}
