package com.example.data.remote

/** Review builds cannot submit or cancel exchange orders. The separate device APK can. */
internal object ReviewTrading {
    val enabled = false
    fun requireEnabled() = check(enabled) { "Live trading disabled in this review build. Exchange access is read-only. Connections support balance reads only." }

    /** Release device installs may arm the spot session. Debug and review installs stay read-only. */
    fun deviceSpotLive(deviceSession: Boolean, debug: Boolean): Boolean = deviceSession && !debug
}
