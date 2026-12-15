package com.example.data.remote

/** Controls live spot order submission across supported exchanges (Kraken Pro, Coinbase Advanced, NDAX Canada). */
internal object ReviewTrading {
    val enabled = true
    fun requireEnabled() = check(enabled) { "Live trading is disabled in this build." }
}
