package com.example.data.remote

import com.example.BuildConfig
import org.junit.Assert.*
import org.junit.Test

class ReviewLockTest {
    @Test fun debugBuildCannotArmParallelSpot() {
        assertEquals(!BuildConfig.DEBUG, BuildConfig.PARALLEL_DEVICE_SESSION)
        assertEquals(!BuildConfig.DEBUG, ReviewTrading.buildEnabled)
    }

    @Test fun noTradingInDebugBuild() {
        ReviewTrading.setReviewerNonTradingSession(false)
        assertFalse(ReviewTrading.enabled)
        val err = assertThrows(IllegalStateException::class.java) { ReviewTrading.requireEnabled() }
        assertEquals("Live trading is disabled in this build.", err.message)
    }

    @Test fun reviewerNonTradingSessionAlwaysBlocksOrders() {
        try {
            ReviewTrading.setReviewerNonTradingSession(true)
            assertFalse(ReviewTrading.enabled)
            val err = assertThrows(IllegalStateException::class.java) { ReviewTrading.requireEnabled() }
            assertEquals("Live trading is disabled in Google Play reviewer non-trading mode.", err.message)
            assertAdaptersBlocked(
                SpotConnections { _, _ -> error("Reviewer lock must fire before transport authorization") }
                    .permitOrders { _, _ -> error("Reviewer lock must fire before evaluating the session permit") },
                expectedMessage = "Live trading is disabled in Google Play reviewer non-trading mode."
            )
        } finally {
            ReviewTrading.setReviewerNonTradingSession(false)
        }
    }

    @Test fun noSignedOrderCanLeaveAnyAdapterInDebug() {
        ReviewTrading.setReviewerNonTradingSession(false)
        assertAdaptersBlocked(
            SpotConnections { _, _ -> error("Trading lock must fire before transport authorization") },
            expectedMessage = "Live trading is disabled in this build."
        )
    }

    @Test fun aSessionPermitCannotOverrideTheBuildLockInDebug() {
        ReviewTrading.setReviewerNonTradingSession(false)
        val connections = SpotConnections { _, _ -> error("Trading lock must fire before transport authorization") }
            .permitOrders { _, _ -> error("Trading lock must fire before evaluating the session permit") }
        assertAdaptersBlocked(connections, expectedMessage = "Live trading is disabled in this build.")
    }

    private fun assertAdaptersBlocked(connections: SpotConnections, expectedMessage: String) {
        val kraken = connections.kraken("fixture","fixture") { "1" }
        val coinbase = connections.coinbase("fixture","PRIVATE KEY","p")
        val ndax = connections.ndax("1","key","secret",1,2,mapOf("BTCCAD" to 5),emptyMap())
        for ((port,product) in listOf(kraken to "XBTCAD", coinbase to "BTC-CAD", ndax to "5")) {
            val one = java.math.BigDecimal.ONE
            val signal = SpotSignal(port.venue,"BTC",Fiat.CAD,Action.BUY,1L,one,one,one,one,product,one)
            val error = assertThrows(IllegalStateException::class.java) {
                kotlinx.coroutines.runBlocking {
                    port.send(Ticket(signal,one,"00000000-0000-4000-8000-000000000001"))
                }
            }
            assertEquals(expectedMessage, error.message)
        }
    }
}
