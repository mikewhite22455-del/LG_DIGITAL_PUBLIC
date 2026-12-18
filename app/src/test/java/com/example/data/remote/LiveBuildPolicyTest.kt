package com.example.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class LiveBuildPolicyTest {
    @Test fun onlyExplicitPlayReleaseEnablesCandidateSpot() {
        val play = "com.aistudio.lgdigital.kxrmqp"
        for (explicit in listOf(false, true))
            for (device in listOf(false, true))
                for (debug in listOf(false, true))
                    for (pkg in listOf(play, "$play.autopilot", "$play.review", "other.app"))
                        assertEquals(explicit && !device && !debug && pkg == play,
                            LiveBuildPolicy.playCandidate(explicit, device, debug, pkg))
    }

    @Test fun buildWithCandidateFlagDoesNotUnlockLegacyDirectTrading() {
        if (!ReviewTrading.playSpotCandidate) return
        assertTrue(ReviewTrading.spotSessionEnabled)
        assertFalse(ReviewTrading.enabled)
    }
}
