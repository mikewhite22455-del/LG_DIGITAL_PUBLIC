package com.example.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayInAppReviewManagerTest {

    @Test
    fun doesNotPromptBeforeThreeMilestones() {
        val now = 1_700_000_000_000L
        assertFalse(PlayInAppReviewManager.shouldPromptForReview(0, 0L, now))
        assertFalse(PlayInAppReviewManager.shouldPromptForReview(1, 0L, now))
        assertFalse(PlayInAppReviewManager.shouldPromptForReview(2, 0L, now))
        assertTrue(PlayInAppReviewManager.shouldPromptForReview(3, 0L, now))
    }

    @Test
    fun respectsThirtyDayCooldownBetweenPrompts() {
        val firstPrompt = 1_700_000_000_000L
        val fifteenDaysLater = firstPrompt + (15L * 24L * 60L * 60L * 1000L)
        val thirtyOneDaysLater = firstPrompt + (31L * 24L * 60L * 60L * 1000L)

        assertFalse(PlayInAppReviewManager.shouldPromptForReview(10, firstPrompt, fifteenDaysLater))
        assertTrue(PlayInAppReviewManager.shouldPromptForReview(10, firstPrompt, thirtyOneDaysLater))
    }
}
