package com.example.domain.engine

import com.example.domain.models.LiveAccountSnapshot
import com.example.domain.models.LiveAssetHolding
import com.example.domain.models.LiveExecutionRoute
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class StopSafetyTest {
    private val asset = LiveAssetHolding("TEST",100.0,1.0,100.0)
    private val book = LiveAccountSnapshot(LiveExecutionRoute.KRAKEN_DIRECT, holdings=listOf(asset),
        isSynced=true, syncedAtMs=1000L)
    private val stop = OpenOrderItem("old","TEST","TESTUSD",false,OrderTicketType.STOP_LIMIT,
        94.62,99.6,0.0,0.95,isLive=true)

    @Test fun multipleStopsNeverClearEntryGate() {
        val stops = listOf(stop,stop.copy(id="new",quantity=0.4))
        assertEquals(listOf("TEST"), EntryBudget.uncovered(book.holdings,stops))
        assertTrue(EntryBudget.coverageReport(book.holdings,stops).contains("Review 2"))
        assertTrue(EntryBudget.uncovered(book.holdings,listOf(stop,stop.copy(status="CANCELED"))).isEmpty())
    }

    @Test fun partialSaleCannotStripRemainingStop() {
        fun blocked(usd: Double, partial: Boolean, id: String? = "old", now: Long = 1001L) =
            KrakenStopChecks.exitBlock("TEST",usd,1.0,book,now,id,partial)
        assertNotNull(blocked(50.0,true))
        assertNotNull(blocked(50.0,false))
        assertNotNull(blocked(110.0,false))
        assertNotNull(blocked(100.0,false,now=46001L))
        assertNull(blocked(100.0,false))
        assertNull(blocked(50.0,true,id=null))
        val dust = book.copy(holdings=listOf(asset.copy(quantity=9.0)))
        assertNotNull(KrakenStopChecks.exitBlock("TEST",9.0,1.0,dust,1001L,"old",false))
    }

    @Test fun partiallyFilledOrderCountsOnlyOutstandingQuantity() {
        fun qty(raw: String) = KrakenStopChecks.remainingVolume(JSONObject(raw))
        assertEquals(0.1,qty("""{"vol":"0.3","vol_exec":"0.2"}"""),0.0)
        for (raw in listOf("""{"vol":"10"}""","""{"vol":4,"vol_exec":5}""",
            """{"vol":1,"vol_exec":-1}""","""{"vol":1,"vol_exec":"NaN"}""")) {
            assertTrue(runCatching { qty(raw) }.isFailure)
        }
    }

    @Test fun malformedOrPendingCancellationsNeverAuthorizeSell() {
        fun ok(result: String) = KrakenStopChecks.cancellationConfirmed(JSONObject("""{"error":[],"result":$result}"""))
        assertTrue(ok("""{"count":1}"""))
        assertTrue(ok("""{"count":1,"pending":false}"""))
        assertFalse(ok("""{"count":1,"pending":true}"""))
        assertFalse(ok("""{"count":1,"pending":"unknown"}"""))
        assertFalse(ok("""{"count":1.2}"""))
        assertFalse(KrakenStopChecks.cancellationConfirmed(JSONObject("""{"result":{"count":1}}""")))
    }
}
