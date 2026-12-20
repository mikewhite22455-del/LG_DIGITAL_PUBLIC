package com.example.data.remote

import com.example.BuildConfig
import com.example.core.PlayReviewerPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveBuildEligibilityTest {
    @Test fun phaseBLiveEligibilityAndReviewerPolicy() {
        // Debug test runs must stay locked OFF while Phase B release builds enable PARALLEL_DEVICE_SESSION.
        val expectLive = !BuildConfig.DEBUG
        assertEquals(expectLive, BuildConfig.PARALLEL_DEVICE_SESSION)
        assertEquals(expectLive, ReviewTrading.buildEnabled)

        // Policy invariants: live orders require a live release build AND a non-reviewer session.
        assertTrue(PlayReviewerPolicy.canSubmitLiveOrders(true, false))
        assertFalse(PlayReviewerPolicy.canSubmitLiveOrders(true, true))
        assertFalse(PlayReviewerPolicy.canSubmitLiveOrders(false, false))
        assertFalse(PlayReviewerPolicy.canSubmitLiveOrders(false, true))
    }
}
