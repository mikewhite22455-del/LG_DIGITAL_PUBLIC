package com.example.data.remote

import com.example.BuildConfig

/** Controls live spot order submission across supported exchanges (Kraken Pro, Coinbase Advanced, NDAX Canada). */
internal object ReviewTrading {
    val enabled = BuildConfig.PARALLEL_DEVICE_SESSION &&
        !BuildConfig.DEBUG &&
        BuildConfig.APPLICATION_ID.endsWith(".autopilot")
    fun requireEnabled() = check(enabled) { "Live trading is disabled in this build." }
}
