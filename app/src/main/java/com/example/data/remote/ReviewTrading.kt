package com.example.data.remote

import com.example.BuildConfig

/** Controls live spot order submission across supported exchanges (Kraken Pro, Coinbase Advanced, NDAX Canada). */
internal object ReviewTrading {
    val enabled = BuildConfig.PARALLEL_DEVICE_SESSION &&
        !BuildConfig.DEBUG &&
        BuildConfig.APPLICATION_ID.endsWith(".autopilot")
    // Play candidate uses only the opt-in, preflighted spot session. Do not unlock legacy
    // direct routes, persisted Live settings, or the Paper reviewer authentication path.
    val playSpotCandidate = LiveBuildPolicy.playCandidate(
        BuildConfig.PLAY_LIVE_SPOT_CANDIDATE, BuildConfig.PARALLEL_DEVICE_SESSION,
        BuildConfig.DEBUG, BuildConfig.APPLICATION_ID
    )
    val spotSessionEnabled = enabled || playSpotCandidate
    fun requireSpotSessionEnabled() = check(spotSessionEnabled) { "Live trading is disabled in this build." }
    fun requireEnabled() = check(enabled) { "Live trading is disabled in this build." }
}
