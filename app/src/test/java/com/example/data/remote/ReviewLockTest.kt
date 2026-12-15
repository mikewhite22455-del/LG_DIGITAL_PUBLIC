package com.example.data.remote

import org.junit.Assert.*
import org.junit.Test

class ReviewLockTest {
    @Test fun noTradingInReviewBuild() {
        assertFalse(ReviewTrading.enabled)
        assertThrows(IllegalStateException::class.java) { ReviewTrading.requireEnabled() }
        assertFalse(ReviewTrading.deviceSpotLive(deviceSession = false, debug = false))
        assertFalse(ReviewTrading.deviceSpotLive(deviceSession = true, debug = true))
        assertTrue(ReviewTrading.deviceSpotLive(deviceSession = true, debug = false))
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
