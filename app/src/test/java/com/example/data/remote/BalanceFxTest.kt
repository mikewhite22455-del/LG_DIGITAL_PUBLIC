package com.example.data.remote

import com.example.domain.models.LiveExecutionRoute
import org.junit.Assert.*
import org.junit.Test

class BalanceFxTest {
    // Cash fixtures only. No credentials, HTTP calls or price lookups.
    private fun balance(cad: Double, fx: Double) = LiveTradingClient().buildLiveSnapshotFromBalances(
        route = LiveExecutionRoute.KRAKEN_DIRECT,
        availableByAsset = mapOf("USD" to 20.0, "CAD" to cad / 2),
        totalByAsset = mapOf("USD" to 20.0, "CAD" to cad),
        spotPricesUsd = emptyMap(),
        usdToCadRate = fx
    )

    @Test fun convertAvailableAndTotalSeparately() {
        val snapshot = balance(140.0, 1.4)
        assertEquals(70.0, snapshot.availableCashUsd, 1e-9)
        assertEquals(120.0, snapshot.totalEquityUsd, 1e-9)
        assertEquals(132.0, balance(140.0, 1.25).totalEquityUsd, 1e-9)
    }

    @Test fun missingOrInvalidFxOnlyBlocksBalancesThatNeedIt() {
        for (fx in listOf(0.0, Double.NaN, Double.POSITIVE_INFINITY, 0.01, 9.0)) {
            assertTrue(runCatching { balance(140.0, fx) }.exceptionOrNull() is IllegalStateException)
            assertEquals(20.0, balance(0.0, fx).totalEquityUsd, 0.0)
        }
    }
}
