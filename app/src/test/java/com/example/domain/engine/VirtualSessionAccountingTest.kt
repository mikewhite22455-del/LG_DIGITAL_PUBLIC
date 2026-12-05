package com.example.domain.engine

import com.example.core.NiceHashVirtualMiningStore
import com.example.core.TrackedVirtualMiningSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class VirtualSessionAccountingTest {
    private val session = TrackedVirtualMiningSession(
        name = "Test", coinSymbol = "BTC", algorithm = "SHA256",
        sessionType = "HASHPOWER_ORDER", buyUrl = "", costUsd = 100.0, costBtc = 0.001,
        durationMinutes = 60, startedAtMs = 0
    )

    @Test fun zeroPayoutIsRecordedAndMissingEstimatesDoNotInventRevenue() {
        assertEquals(0.0, session.liveAccruedPayoutUsd(1_800_000), 0.0)
        val estimated = session.copy(estimatedReturnUsd = 80.0)
        assertEquals(40.0, estimated.liveAccruedPayoutUsd(1_800_000), 0.0)
        assertEquals(0.0, estimated.copy(payoutRecorded = true).liveAccruedPayoutUsd(1_800_000), 0.0)
    }

    @Test fun accountKeysAreDistinctAndStableAcrossNewInstances() {
        val firstKey = NiceHashVirtualMiningStore.sessionKey("test-user-a")
        assertEquals(firstKey, NiceHashVirtualMiningStore.sessionKey("test-user-a"))
        assertNotEquals(firstKey, NiceHashVirtualMiningStore.sessionKey("test-user-b"))
    }
}
