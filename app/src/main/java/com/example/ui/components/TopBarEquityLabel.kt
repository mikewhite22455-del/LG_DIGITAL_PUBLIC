package com.example.ui.components

import com.example.core.Formatters
import com.example.viewmodel.TradeUiState

internal fun TradeUiState.topBarEquityLabel(paperEquityUsd: Double): String {
    if (!isLiveMode) return "Paper equity ${Formatters.formatUsd(paperEquityUsd)}"

    // Keep the venue and amount together while a route change is in progress.
    val snapshot = liveAccountSnapshot
    return when {
        isSyncingLiveBalance -> "Live Equity · Syncing..."
        snapshot == null || snapshot.route != liveExecutionRoute -> "Live · Awaiting sync"
        !snapshot.isConfigured -> "Live · Connect Keys"
        liveBalanceError != null || !snapshot.isSynced || snapshot.exitOnly ||
            !snapshot.totalEquityUsd.isFinite() -> "Live · Equity unavailable"
        else -> "${snapshot.route.shortBadge} equity ${Formatters.formatUsd(snapshot.totalEquityUsd)} USD"
    }
}
