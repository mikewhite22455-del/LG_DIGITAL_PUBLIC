package com.example.data.remote
import com.example.domain.models.LiveExecutionRoute
import com.example.domain.models.ExecutionMode
import com.example.domain.engine.ExecutionChecks
import com.example.data.local.EncryptedExchangeCredentials
import org.junit.Assert.*
import org.junit.Test

class PolicyTest {
    @Test fun onlyConfiguredKrakenHasLiveAutopilot() {
        val statuses = LiveTradingClient().getConnectorStatuses(EncryptedExchangeCredentials(krakenApiKey="key", krakenApiSecret="secret", coinbaseApiKey="legacy", coinbaseApiSecret="secret"))
        assertEquals(LiveExecutionRoute.KRAKEN_DIRECT, statuses.single { it.supportsLiveAutopilot }.route)
        assertTrue(statuses.filterNot { it.supportsLiveAutopilot }.all { it.requiresPause(ExecutionMode.LIVE, false) })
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
        for (c in listOf(status("organizations/x", "secret"), status("a","eyJ.test"),
            status("a", "-----BEGIN PRIVATE KEY-----"))) {
            assertTrue(c.isConfigured && c.isReadOnly && c.detail.contains("read-only"))
            assertTrue(c.requiresPause(ExecutionMode.LIVE, false))
            assertFalse(c.requiresPause(ExecutionMode.PAPER, false))
        }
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
}
