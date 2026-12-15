package com.example.core

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.play.core.review.ReviewManagerFactory

/**
 * Policy-compliant Google Play In-App Review manager.
 *
 * Follows Google Play review guidelines:
 * - Never prompts on cold start, onboarding, or error states.
 * - Triggers only after positive user engagement milestones (3+ completed trades).
 * - Enforces a 30-day local cooldown between prompt requests (Google Play also enforces
 *   its own server-side quota so users are never spammed).
 * - Fails silently on sideloaded / non-Play devices without interrupting the user.
 */
object PlayInAppReviewManager {

    private const val TAG = "PlayInAppReview"
    private const val PREFS_NAME = "lg_play_review_prefs"
    private const val KEY_COMPLETED_MILESTONES = "completed_milestones"
    private const val KEY_LAST_PROMPT_AT_MS = "last_prompt_at_ms"

    internal const val MIN_MILESTONES_BEFORE_PROMPT = 3
    internal const val COOLDOWN_MS = 30L * 24L * 60L * 60L * 1000L

    internal fun shouldPromptForReview(
        completedMilestones: Int,
        lastPromptAtMs: Long,
        nowMs: Long
    ): Boolean {
        if (completedMilestones < MIN_MILESTONES_BEFORE_PROMPT) return false
        if (lastPromptAtMs <= 0L) return true
        return (nowMs - lastPromptAtMs) >= COOLDOWN_MS
    }

    fun recordPositiveMilestoneAndMaybePrompt(
        activity: Activity?,
        nowMs: Long = System.currentTimeMillis()
    ) {
        if (activity == null || activity.isFinishing || activity.isDestroyed) return
        val prefs = activity.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val updatedCount = prefs.getInt(KEY_COMPLETED_MILESTONES, 0) + 1
        val lastPromptAt = prefs.getLong(KEY_LAST_PROMPT_AT_MS, 0L)
        prefs.edit().putInt(KEY_COMPLETED_MILESTONES, updatedCount).apply()

        if (!shouldPromptForReview(updatedCount, lastPromptAt, nowMs)) return

        // Record timestamp up front so concurrent milestones cannot trigger duplicate requests.
        prefs.edit().putLong(KEY_LAST_PROMPT_AT_MS, nowMs).apply()

        runCatching {
            val manager = ReviewManagerFactory.create(activity)
            manager.requestReviewFlow().addOnCompleteListener { requestTask ->
                if (!requestTask.isSuccessful) {
                    Log.d(TAG, "Play In-App Review flow unavailable: ${requestTask.exception?.message}")
                    return@addOnCompleteListener
                }
                if (activity.isFinishing || activity.isDestroyed) return@addOnCompleteListener
                val reviewInfo = requestTask.result
                manager.launchReviewFlow(activity, reviewInfo)
                    .addOnCompleteListener {
                        Log.d(TAG, "Play In-App Review flow completed.")
                    }
            }
        }.onFailure { err ->
            Log.d(TAG, "Skipping Play In-App Review on non-Play environment: ${err.message}")
        }
    }
}
