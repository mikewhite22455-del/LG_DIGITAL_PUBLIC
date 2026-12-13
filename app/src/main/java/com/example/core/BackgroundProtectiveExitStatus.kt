package com.example.core

internal fun backgroundProtectiveExitStatus(
    exitOnly: Boolean,
    actionsTaken: Int,
    exitNotice: String?
): String? {
    if (!exitOnly) return exitNotice

    val buysPaused = "Exit-only · CAD exchange rate unavailable; new buys paused."
    val receipt = when {
        actionsTaken == 1 -> "1 protective sell filled."
        actionsTaken > 1 -> "$actionsTaken protective sells filled."
        else -> null
    }
    // In exit-only mode the entry stage cannot run, so actions count only successful sells.
    // Lead with warnings so operators still see them first if a later sell needs attention.
    return listOfNotNull(exitNotice, receipt, buysPaused).joinToString(" ")
}
