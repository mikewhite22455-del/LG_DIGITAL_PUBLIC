package com.example.data.remote

/** Review builds cannot submit or cancel exchange orders. */
internal object ReviewTrading {
    val enabled = false
    fun requireEnabled() = check(enabled) { "Live trading disabled in this review build. Exchange access is read-only. Connections support balance reads only." }
}
