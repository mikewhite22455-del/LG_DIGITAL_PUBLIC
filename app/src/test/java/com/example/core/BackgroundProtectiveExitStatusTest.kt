package com.example.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackgroundProtectiveExitStatusTest {
    @Test fun reportsFillAndPausedEntriesInSameCycle() {
        assertEquals(
            "1 protective sell filled. Exit-only · CAD exchange rate unavailable; new buys paused.",
            backgroundProtectiveExitStatus(true, 1, null)
        )
    }

    @Test fun warningComesFirstWithoutHidingEarlierFills() {
        assertEquals(
            "ETH · Verify stop. 2 protective sells filled. Exit-only · CAD exchange rate unavailable; new buys paused.",
            backgroundProtectiveExitStatus(true, 2, "ETH · Verify stop.")
        )
    }

    @Test fun doesNotReportUnconfirmedSellAsFilled() {
        assertEquals(
            "Exit-only · CAD exchange rate unavailable; new buys paused.",
            backgroundProtectiveExitStatus(true, 0, null)
        )
    }

    @Test fun normalModeLeavesOtherStatusRulesUnchanged() {
        assertNull(backgroundProtectiveExitStatus(false, 1, null))
        assertEquals("Check Kraken.", backgroundProtectiveExitStatus(false, 1, "Check Kraken."))
    }
}
