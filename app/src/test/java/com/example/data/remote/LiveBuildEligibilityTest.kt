package com.example.data.remote

import com.example.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveBuildEligibilityTest {
    @Test fun onlyTheExplicitDeviceReleaseMayPassTheBuildGate() {
        // This assertion intentionally does not call any exchange, open a session, or place an order.
        val expectIsolated = System.getenv("LG_EXPECT_ISOLATED_DEVICE") == "1"
        if (expectIsolated) {
            assertFalse("The device test must use a non-debug variant", BuildConfig.DEBUG)
            assertTrue("The fixture must be isolated from the Play app", BuildConfig.APPLICATION_ID.endsWith(".autopilot"))
            assertTrue("Only the explicit device variant is marked eligible", BuildConfig.PARALLEL_DEVICE_SESSION)
        } else {
            assertFalse("The ordinary Play/debug variants must not use the device package", BuildConfig.APPLICATION_ID.endsWith(".autopilot"))
            assertFalse("The ordinary Play/debug variants must not arm live orders", BuildConfig.PARALLEL_DEVICE_SESSION)
        }
        assertEquals(expectIsolated, ReviewTrading.enabled)
        assertEquals(System.getenv("LG_EXPECT_PLAY_LIVE_CANDIDATE") == "1", ReviewTrading.playSpotCandidate)
        assertEquals(expectIsolated || ReviewTrading.playSpotCandidate, ReviewTrading.spotSessionEnabled)
    }
}
