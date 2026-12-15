package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.core.Formatters
import com.example.data.remote.ReviewTrading
import com.example.data.remote.SpotVenue
import com.example.domain.models.ExecutionMode
import com.example.domain.models.LiveExecutionRoute
import com.example.domain.models.RiskProfile
import com.example.ui.theme.LgColors
import com.example.ui.theme.TabLabelTextStyle
import com.example.viewmodel.TradeUiState

private val MobileDirectRoutes = listOf(
    LiveExecutionRoute.KRAKEN_DIRECT,
    LiveExecutionRoute.COINBASE_DIRECT,
    LiveExecutionRoute.NDAX_DIRECT,
)

@Composable
fun LiveServerAndExecutionCard(
    state: TradeUiState,
    selectedRisk: RiskProfile,
    onRequestArmLive: () -> Unit,
    onSwitchToPaper: () -> Unit,
    onSelectLiveRoute: (LiveExecutionRoute) -> Unit,
    onRefreshLiveBalance: () -> Unit = {},
    onOpenExchangeConfig: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val activeStatus = state.liveConnectors.firstOrNull { it.route == state.liveExecutionRoute }
    val deviceLive = ReviewTrading.deviceSpotLive(BuildConfig.PARALLEL_DEVICE_SESSION, BuildConfig.DEBUG)
    val deviceVenue = when (state.liveExecutionRoute) {
        LiveExecutionRoute.KRAKEN_DIRECT -> SpotVenue.KRAKEN
        LiveExecutionRoute.COINBASE_DIRECT -> SpotVenue.COINBASE
        LiveExecutionRoute.NDAX_DIRECT -> SpotVenue.NDAX
        else -> null
    }
    val deviceSpot = deviceLive && deviceVenue != null && activeStatus?.isConfigured == true
    var openSpot by remember { mutableIntStateOf(0) }
    val routeReadOnly = !deviceSpot && (activeStatus?.isReadOnly ?: state.liveExecutionRoute.isReadOnly)
    val liveAvailable = (ReviewTrading.enabled && activeStatus?.supportsLiveAutopilot == true) || deviceSpot
    val isLive = state.executionMode == ExecutionMode.LIVE && liveAvailable
    val paperAccountRead = !isLive && state.liveExecutionRoute in setOf(
        LiveExecutionRoute.NDAX_DIRECT, LiveExecutionRoute.COINBASE_DIRECT
    )
    val liveSnap = state.liveAccountSnapshot?.takeIf { it.route == state.liveExecutionRoute }
    val fiat = state.baseCurrency
    val fx = state.usdToCadRate

    CyberFrameCard(
        title = when {
            routeReadOnly -> "${state.liveExecutionRoute.shortBadge} · READ ONLY"
            isLive -> "LIVE EXECUTION ENGINE · ARMED"
            else -> "PAPER MODE · LIVE ORDERS OFF"
        },
        modifier = modifier
    ) {
        ParallelReviewPanel(openRequest = openSpot, preselect = deviceVenue)
        // 1. PAPER vs LIVE mode switch
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (!isLive) LgColors.Gold.copy(alpha = 0.22f) else LgColors.ObsidianBg.copy(alpha = 0.72f))
                    .border(
                        width = if (!isLive) 1.5.dp else 1.dp,
                        color = if (!isLive) LgColors.GoldBright else LgColors.BorderHairline,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .clickable { onSwitchToPaper() }
                    .testTag("mode_switch_paper"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "PAPER MODE",
                    style = TabLabelTextStyle,
                    color = if (!isLive) LgColors.GoldBright else LgColors.InkMuted
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isLive) LgColors.Turquoise.copy(alpha = 0.24f) else LgColors.ObsidianBg.copy(alpha = 0.72f))
                    .border(
                        width = if (isLive) 1.5.dp else 1.dp,
                        color = if (isLive) LgColors.Turquoise else LgColors.BorderHairline,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .clickable(enabled = liveAvailable) {
                        when {
                            deviceSpot -> openSpot += 1
                            !isLive -> onRequestArmLive()
                        }
                    }
                    .testTag("mode_switch_live"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = null,
                        tint = if (isLive) LgColors.Turquoise else LgColors.Gold,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = when {
                            routeReadOnly -> "READ ONLY"
                            deviceSpot && !isLive -> "START LIVE"
                            activeStatus?.isConfigured != true -> "ADD KEYS"
                            !liveAvailable -> "PAPER ONLY"
                            isLive -> "LIVE ARMED"
                            else -> "SWITCH TO LIVE"
                        },
                        style = TabLabelTextStyle,
                        color = if (isLive) LgColors.Turquoise else LgColors.GoldBright
                    )
                }
            }
        }

        // These account reads can be verified without arming Live.
        if (isLive || paperAccountRead) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(LgColors.ObsidianBg.copy(alpha = 0.90f))
                    .border(1.2.dp, LgColors.Turquoise.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (paperAccountRead) "${state.liveExecutionRoute.shortBadge} ACCOUNT BALANCE (READ ONLY)" else "LIVE ${state.liveExecutionRoute.shortBadge} BALANCE",
                            style = MaterialTheme.typography.labelSmall,
                            color = LgColors.Turquoise,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = when {
                                state.isSyncingLiveBalance -> "Syncing exchange account balances..."
                                liveSnap?.isConfigured == false -> liveSnap.statusMessage
                                state.liveBalanceError != null -> state.liveBalanceError
                                liveSnap?.isSynced == true -> liveSnap.statusMessage
                                else -> "Tap refresh to sync the exchange balance"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.liveBalanceError != null || liveSnap?.isConfigured == false) LgColors.GoldBright else LgColors.InkSecondary
                        )
                    }
                    IconButton(
                        onClick = onRefreshLiveBalance,
                        enabled = !state.isSyncingLiveBalance,
                        modifier = Modifier.testTag("live_balance_sync_button")
                    ) {
                        if (state.isSyncingLiveBalance) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = LgColors.Turquoise
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Sync exchange account balance",
                                tint = LgColors.Turquoise
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricTile(
                        label = if (paperAccountRead) "Account Value" else "Live Portfolio",
                        value = if (paperAccountRead && liveSnap?.isSynced != true) "—" else Formatters.formatFiat(liveSnap?.totalEquityUsd ?: 0.0, fiat, fx),
                        valueColor = LgColors.CyanGlow,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = if (paperAccountRead) "Available Balance" else "Live Trading Budget",
                        value = if (paperAccountRead && liveSnap?.isSynced != true) "—" else Formatters.formatFiat(liveSnap?.availableCashUsd ?: 0.0, fiat, fx),
                        valueColor = LgColors.GoldBright,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 2. Native Android Direct Exchange Execution Routes
        Text(
            text = if (!liveAvailable) {
                "${state.liveExecutionRoute.shortBadge} · PAPER MODE"
            } else if (RiskProfile.isUnlimited(selectedRisk.maxOrderUsd)) {
                "LIVE EXCHANGE · ${state.liveExecutionRoute.shortBadge} (NO ORDER CAP)"
            } else {
                "LIVE EXCHANGE · ${state.liveExecutionRoute.shortBadge} (CAP $${selectedRisk.maxOrderUsd.toInt()}/ORDER)"
            },
            style = MaterialTheme.typography.labelSmall,
            color = LgColors.Gold
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(MobileDirectRoutes, key = { it.id }) { route ->
                val selected = route == state.liveExecutionRoute
                val status = state.liveConnectors.firstOrNull { it.route == route }
                val ready = status?.isConfigured == true
                val readOnly = (status?.isReadOnly ?: route.isReadOnly) &&
                    !(deviceLive && route in MobileDirectRoutes && status?.isConfigured == true)
                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) LgColors.Turquoise.copy(alpha = 0.22f) else LgColors.ObsidianBg.copy(alpha = 0.72f))
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) LgColors.GoldBright else LgColors.BorderHairline,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable { onSelectLiveRoute(route) }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("live_route_${route.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = route.shortBadge,
                        style = TabLabelTextStyle,
                        color = if (selected) LgColors.GoldBright else LgColors.InkPrimary
                    )
                    StatusPill(
                        text = when {
                            readOnly && ready -> "READ ONLY"
                            ready -> "KEYS SAVED"
                            route == LiveExecutionRoute.DYDX_DIRECT -> "ADD WALLET"
                            else -> "ADD KEYS"
                        },
                        color = if (ready) LgColors.Turquoise else LgColors.Gold
                    )
                }
            }
        }

        if (activeStatus != null) {
            val routeName = state.liveExecutionRoute.shortBadge.lowercase()
                .split(" ").joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
            Text(
                text = if (activeStatus.isConfigured) {
                    activeStatus.detail
                } else {
                    "Configure $routeName keys in Exchange Configuration"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (activeStatus.isConfigured) LgColors.Turquoise else LgColors.InkSecondary
            )
        }

        GoldMetallicButton(
            text = "EXCHANGE CONFIGURATION (ENCRYPTED KEYS)",
            onClick = onOpenExchangeConfig,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("trade_open_exchange_config_button")
        )
    }
}
