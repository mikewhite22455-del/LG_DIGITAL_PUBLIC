package com.example.data.remote

internal object LiveBuildPolicy {
    private const val PLAY_PACKAGE = "com.aistudio.lgdigital.kxrmqp"

    fun playCandidate(explicit: Boolean, device: Boolean, debug: Boolean, packageName: String) =
        explicit && !device && !debug && packageName == PLAY_PACKAGE
}
