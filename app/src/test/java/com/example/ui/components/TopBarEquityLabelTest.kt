package com.example.ui.components

import com.example.domain.models.ExecutionMode
import com.example.domain.models.LiveAccountSnapshot
import com.example.domain.models.LiveExecutionRoute
import com.example.viewmodel.TradeUiState
import org.junit.Assert.assertEquals
import org.junit.Test

class TopBarEquityLabelTest {
    private val ndax = LiveAccountSnapshot(
        route = LiveExecutionRoute.NDAX_DIRECT,
        totalEquityUsd = 123.4,
        isConfigured = true,
        isSynced = true
    )
    private val live = TradeUiState(
        executionMode = ExecutionMode.LIVE,
        liveExecutionRoute = ndax.route,
        liveAccountSnapshot = ndax
    )

    @Test fun usesTheSyncedExchangeForEverySupportedRoute() {
        for ((route, badge) in mapOf(
            LiveExecutionRoute.NDAX_DIRECT to "NDAX",
            LiveExecutionRoute.COINBASE_DIRECT to "COINBASE",
            LiveExecutionRoute.KRAKEN_DIRECT to "KRAKEN PRO"
        )) {
            val state = live.copy(liveExecutionRoute = route, liveAccountSnapshot = ndax.copy(route = route))
            assertEquals("$badge equity \$123.40 USD", state.topBarEquityLabel(42.0))
        }
    }

    @Test fun neverRelabelsThePreviousBalanceDuringAnExchangeSwitch() {
        val switching = live.copy(liveExecutionRoute = LiveExecutionRoute.COINBASE_DIRECT)
        assertEquals("Live · Awaiting sync", switching.topBarEquityLabel(42.0))
        assertEquals("Live · Awaiting sync", live.copy(liveAccountSnapshot = null).topBarEquityLabel(42.0))
        val updated = switching.copy(liveAccountSnapshot = ndax.copy(
            route = LiveExecutionRoute.COINBASE_DIRECT, totalEquityUsd = 0.0
        ))
        assertEquals("COINBASE equity \$0.00 USD", updated.topBarEquityLabel(42.0))
    }

    @Test fun distinguishesRefreshAndMissingKeys() {
        assertEquals("Live Equity · Syncing...", live.copy(isSyncingLiveBalance = true).topBarEquityLabel(42.0))
        val disconnected = live.copy(liveAccountSnapshot = LiveAccountSnapshot(ndax.route))
        assertEquals("Live · Connect Keys", disconnected.topBarEquityLabel(42.0))
    }

    @Test fun suppressesUnavailableBalances() {
        for (state in listOf(
            live.copy(liveBalanceError = "Offline"),
            live.copy(liveAccountSnapshot = ndax.copy(isSynced = false)),
            live.copy(liveAccountSnapshot = ndax.copy(exitOnly = true)),
            live.copy(liveAccountSnapshot = ndax.copy(totalEquityUsd = Double.NaN))
        )) {
            assertEquals("Live · Equity unavailable", state.topBarEquityLabel(42.0))
        }
    }

    @Test fun paperModeIgnoresRetainedLiveBalance() {
        val paper = live.copy(executionMode = ExecutionMode.PAPER)
        assertEquals("Paper equity \$42.00", paper.topBarEquityLabel(42.0))
    }
}
