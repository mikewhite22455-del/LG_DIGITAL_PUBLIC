package com.example.data.remote

import com.example.BuildConfig
import com.example.core.PlayReviewerPolicy

/**
 * Controls live spot order submission across supported exchanges (Kraken Pro, Coinbase Advanced, NDAX Canada).
 *
 * Phase B (2.5.25 / 52):
 * - Release builds set PARALLEL_DEVICE_SESSION = true (non-debug).
 * - Debug builds remain locked OFF by default.
 * - Verified Google Play reviewer sessions are ALWAYS hard-locked into Non-Trading Reviewer Mode,
 *   preventing any signed order from leaving any exchange adapter regardless of build configuration.
 */
internal object ReviewTrading {
    val buildEnabled: Boolean = BuildConfig.PARALLEL_DEVICE_SESSION && !BuildConfig.DEBUG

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
