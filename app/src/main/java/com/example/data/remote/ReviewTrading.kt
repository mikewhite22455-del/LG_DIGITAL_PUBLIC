package com.example.data.remote

import com.example.BuildConfig
import com.example.core.PlayReviewerPolicy

/** Play build 53 is paper-only. Session permissions cannot override the build lock. */
internal object ReviewTrading {
    val buildEnabled: Boolean = BuildConfig.PARALLEL_DEVICE_SESSION && !BuildConfig.DEBUG && BuildConfig.APPLICATION_ID.endsWith(".autopilot")

    @Volatile
    private var reviewerNonTrading: Boolean = false

    val isReviewerNonTradingSession: Boolean
        get() = reviewerNonTrading

    val enabled: Boolean
        get() = PlayReviewerPolicy.canSubmitLiveOrders(buildEnabled, reviewerNonTrading)

    fun setReviewerNonTradingSession(active: Boolean) {
        reviewerNonTrading = active
    }

    fun requireEnabled() {
        check(!reviewerNonTrading) {
            "Live trading is disabled in Google Play reviewer non-trading mode."
        }
        check(buildEnabled) { "Live trading is disabled in this build." }
    }
}
