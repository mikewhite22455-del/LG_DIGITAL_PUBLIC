package com.example.data.remote

import com.example.BuildConfig
import com.example.core.PlayReviewerPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveBuildEligibilityTest {
    @Test fun playBuildIsPaperOnlyForAllSessions() {
        assertFalse(BuildConfig.PARALLEL_DEVICE_SESSION)
        assertFalse(ReviewTrading.buildEnabled)
        assertFalse(ReviewTrading.enabled)

        // Policy invariants: live orders require a live release build AND a non-reviewer session.
        assertTrue(PlayReviewerPolicy.canSubmitLiveOrders(true, false))
        assertFalse(PlayReviewerPolicy.canSubmitLiveOrders(true, true))
        assertFalse(PlayReviewerPolicy.canSubmitLiveOrders(false, false))
        assertFalse(PlayReviewerPolicy.canSubmitLiveOrders(false, true))
    }
}
