package com.example.data.remote

import com.example.BuildConfig
import org.junit.Assert.*
import org.junit.Test

class ReviewLockTest {
    @Test fun onlyIsolatedNonDebugDeviceBuildCanArmParallelSpot() {
        assertEquals(
            !BuildConfig.DEBUG && BuildConfig.APPLICATION_ID.endsWith(".autopilot"),
            BuildConfig.PARALLEL_DEVICE_SESSION
        )
    }

    @Test fun noTradingInReviewBuild() {
        assertFalse(ReviewTrading.enabled)
        assertThrows(IllegalStateException::class.java) { ReviewTrading.requireEnabled() }
    }

    @Test fun noSignedOrderCanLeaveAnyAdapter() {
        val connections = SpotConnections { _, _ -> true }
        val kraken = connections.kraken("fixture","fixture") { "1" }
        val coinbase = connections.coinbase("fixture","PRIVATE KEY","p")
        val ndax = connections.ndax("1","key","secret",1,2,mapOf("BTCCAD" to 5),emptyMap())
        for ((port,product) in listOf(kraken to "XBTCAD", coinbase to "BTC-CAD", ndax to "5")) {
            val one = java.math.BigDecimal.ONE
            val signal = SpotSignal(port.venue,"BTC",Fiat.CAD,Action.BUY,1L,one,one,one,one,product,one)
            val error = assertThrows(IllegalStateException::class.java) {
                kotlinx.coroutines.runBlocking {
                    port.send(Ticket(signal,one,java.util.UUID.randomUUID().toString()))
                }
            }
            assertTrue(error.message.orEmpty().contains("Live trading disabled"))
        }
    }
}
