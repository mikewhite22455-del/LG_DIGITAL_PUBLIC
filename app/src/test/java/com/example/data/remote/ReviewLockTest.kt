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
        org.junit.Assume.assumeFalse("Adapter lock exercise is for locked fixtures", ReviewTrading.spotSessionEnabled)
        assertAdaptersBlocked(SpotConnections { _, _ -> error("Trading lock must fire before transport authorization") })
    }

    @Test fun aSessionPermitCannotOverrideTheBuildLock() {
        org.junit.Assume.assumeFalse("Adapter lock exercise is for locked fixtures", ReviewTrading.spotSessionEnabled)
        val connections = SpotConnections { _, _ -> error("Trading lock must fire before transport authorization") }
            .permitOrders { _, _ -> error("Trading lock must fire before evaluating the session permit") }
        assertAdaptersBlocked(connections)
    }

    @Test fun candidateReadOnlyConnectionsCannotSendWithoutAnOrderPermit() {
        org.junit.Assume.assumeTrue("Exercises the enabled candidate gate", ReviewTrading.playSpotCandidate)
        val connections = SpotConnections { _, _ -> error("Missing order permit must block before transport access") }
        assertAdaptersBlocked(connections, "Live trading disabled on unpermitted read-only connection.")
    }

    @Test fun candidateRejectsAnExplicitlyDeniedOrderPermitForEveryVenue() {
        org.junit.Assume.assumeTrue("Exercises the enabled candidate gate", ReviewTrading.playSpotCandidate)
        val checkedVenues = mutableSetOf<SpotVenue>()
        val connections = SpotConnections { _, _ -> error("Denied order permit must block before transport access") }
            .permitOrders { venue, _ ->
                checkedVenues.add(venue)
                false
            }
        assertAdaptersBlocked(connections, "Live trading disabled on unpermitted read-only connection.")
        assertEquals(SpotVenue.values().toSet(), checkedVenues)
    }

    @Test fun candidateRechecksRevocationAfterAdaptersHaveBeenCreated() {
        org.junit.Assume.assumeTrue("Exercises the enabled candidate gate", ReviewTrading.playSpotCandidate)
        var allowed = true
        val checkedVenues = mutableListOf<SpotVenue>()
        val connections = SpotConnections { _, _ -> error("Revoked order permit must block before transport access") }
            .permitOrders { venue, _ ->
                checkedVenues.add(venue)
                allowed
            }
        val ports = fixturePorts(connections)
        assertTrue("Adapter creation must not cache an order authorization", checkedVenues.isEmpty())
        allowed = false
        assertAdaptersBlocked(ports, "Live trading disabled on unpermitted read-only connection.")
        assertEquals(SpotVenue.values().toSet(), checkedVenues.toSet())
        assertEquals("Each adapter must recheck the current permit", ports.size, checkedVenues.size)
    }

    private fun fixturePorts(connections: SpotConnections): List<Pair<SpotPort, String>> {
        // An unexpected signing/transport path fails locally; these fixtures cannot reach an exchange.
        val kraken = connections.kraken("fixture","fixture") { error("Order guard must run before nonce/signing") }
        val coinbase = connections.coinbase("fixture","PRIVATE KEY","p")
        val ndax = connections.ndax("1","key","secret",1,2,mapOf("BTCCAD" to 5),emptyMap())
        return listOf(kraken to "XBTCAD", coinbase to "BTC-CAD", ndax to "5")
    }

    private fun assertAdaptersBlocked(
        connections: SpotConnections,
        expectedMessage: String = "Live trading is disabled in this build."
    ) = assertAdaptersBlocked(fixturePorts(connections), expectedMessage)

    private fun assertAdaptersBlocked(ports: List<Pair<SpotPort, String>>, expectedMessage: String) {
        for ((port,product) in ports) {
            val one = java.math.BigDecimal.ONE
            val signal = SpotSignal(port.venue,"BTC",Fiat.CAD,Action.BUY,1L,one,one,one,one,product,one)
            val error = assertThrows(IllegalStateException::class.java) {
                kotlinx.coroutines.runBlocking {
                    port.send(Ticket(signal,one,"00000000-0000-4000-8000-000000000001"))
                }
            }
            assertEquals("${port.venue} must reject the order at the expected guard", expectedMessage, error.message)
        }
    }
}
