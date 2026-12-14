package com.example.data.remote

import com.example.domain.engine.KrakenStopChecks
import com.example.domain.models.LiveExecutionRoute
import org.junit.Assert.*
import org.junit.Test

class BalanceFxTest {
    // All assets are pre-priced below, so no credentials or HTTP calls are needed.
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
    private fun positionBook(fx: Double, allowExitOnly: Boolean) =
        LiveTradingClient().buildLiveSnapshotFromBalances(
            route = LiveExecutionRoute.KRAKEN_DIRECT,
            availableByAsset = mapOf("USD" to 20.0, "CAD" to 70.0, "BTC" to 0.002),
            totalByAsset = mapOf("USD" to 20.0, "CAD" to 140.0, "BTC" to 0.002),
            spotPricesUsd = mapOf("BTC" to 50_000.0),
            usdToCadRate = fx,
            authoritativeEquityUsd = 220.0,
            allowExitOnlyOnMissingCadFx = allowExitOnly
        )

    @Test fun missingCadFxKeepsFreshHoldingsButDoesNotAuthorizeRisk() {
        val book = positionBook(Double.NaN, allowExitOnly = true)
        assertTrue(book.isSynced)
        assertTrue(book.exitOnly)
        assertEquals(0.0, book.availableCashUsd, 0.0)
        assertEquals(0.0, book.totalEquityUsd, 0.0)
        assertEquals(listOf("BTC"), book.holdings.map { it.symbol })
        assertEquals(0.002, book.holdings.single().quantity, 1e-9)

        // Run the same sell/stop guard used by both Autopilot paths.
        fun block(usd: Double, now: Long, trackedId: String? = null, partial: Boolean = false) =
            KrakenStopChecks.exitBlock("BTC", usd, 50_000.0, book, now, trackedId, partial)

        assertNull(block(100.0, book.syncedAtMs))
        assertNotNull(block(101.0, book.syncedAtMs))
        assertNotNull(block(100.0, book.syncedAtMs + 45_001))
        assertNotNull(block(50.0, book.syncedAtMs, "existing-stop", partial = true))
    }

    @Test fun validFxRestoresCompleteCashAndEquity() {
        val book = positionBook(1.4, allowExitOnly = true)
        assertFalse(book.exitOnly)
        assertEquals(70.0, book.availableCashUsd, 1e-9)
        assertEquals(220.0, book.totalEquityUsd, 1e-9)
        assertFalse(balance(0.0, Double.NaN).exitOnly)
        assertTrue(runCatching { positionBook(Double.NaN, allowExitOnly = false) }.isFailure)
    }
}
