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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.ExchangeCoinCatalogStore
import com.example.core.Formatters
import com.example.domain.engine.PortfolioRebalancerEngine
import com.example.domain.engine.RebalanceActionType
import com.example.domain.engine.RebalanceTargetAllocation
import com.example.domain.models.MarketTicker
import com.example.ui.theme.LgColors
import com.example.ui.theme.TabLabelTextStyle
import com.example.viewmodel.LabsUiState
import com.example.viewmodel.TradeUiState
import com.example.viewmodel.VaultUiState
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

@Composable
fun ResearchRebalancerContent(
    labsState: LabsUiState,
    vaultState: VaultUiState,
    tickers: List<MarketTicker>,
    onUpdateTargets: (List<RebalanceTargetAllocation>) -> Unit,
    onUpdateDriftThreshold: (Double) -> Unit,
    onExecutePaperRebalance: () -> Unit,
    onOpenCoinInTrade: (String) -> Unit,
    tradeState: TradeUiState = TradeUiState(),
    onExecuteLiveRebalance: () -> Unit = {},
    onRefreshLiveBalance: () -> Unit = {}
) {
    val allKrakenSymbols = remember {
        ExchangeCoinCatalogStore.snapshot.allKrakenEnabledSymbols()
    }
    var coinToAdd by remember { mutableStateOf("XRP") }
    var useLiveKrakenMode by remember(tradeState.isLiveMode) { mutableStateOf(tradeState.isLiveMode) }
    var showConfirmLiveRebalanceDialog by remember { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(useLiveKrakenMode) {
        if (useLiveKrakenMode && (tradeState.liveAccountSnapshot == null || !tradeState.liveAccountSnapshot.isSynced)) {
            onRefreshLiveBalance()
        }
    }

    val mergedTickers = remember(tickers, labsState.screenerTickers) {
        val map = LinkedHashMap<String, MarketTicker>()
        labsState.screenerTickers.forEach { map[it.symbol.uppercase(Locale.US)] = it }
        tickers.forEach { map[it.symbol.uppercase(Locale.US)] = it }
        map.values.toList()
    }

    val summary = remember(
        useLiveKrakenMode,
        tradeState.liveAccountSnapshot,
        vaultState.account.usdBalance,
        vaultState.holdings,
        vaultState.totalPortfolioEquityUsd,
        mergedTickers,
        labsState.rebalanceTargets,
        labsState.rebalanceDriftThresholdPct
    ) {
        if (useLiveKrakenMode) {
            PortfolioRebalancerEngine.computeLiveRebalancePlan(
                liveSnapshot = tradeState.liveAccountSnapshot,
                tickers = mergedTickers,
                targets = labsState.rebalanceTargets,
                driftThresholdPct = labsState.rebalanceDriftThresholdPct
            )
        } else {
            PortfolioRebalancerEngine.computeRebalancePlan(
                vaultState = vaultState,
                tickers = mergedTickers,
                targets = labsState.rebalanceTargets,
                driftThresholdPct = labsState.rebalanceDriftThresholdPct
            )
        }
    }

    val targetSum = labsState.rebalanceTargets.sumOf { it.targetPct }
    val driftColor = if (summary.needsRebalance) LgColors.GoldBright else LgColors.Turquoise
    val activeProfileName = tradeState.portfolioProfiles.firstOrNull { it.id == tradeState.activeProfileId }?.name ?: "Balanced Core"

    if (showConfirmLiveRebalanceDialog) {
        val actionable = summary.orders.filter { it.action != RebalanceActionType.HOLD }
        AlertDialog(
            onDismissRequest = { showConfirmLiveRebalanceDialog = false },
            containerColor = LgColors.PanelSlate,
            titleContentColor = LgColors.GoldBright,
            textContentColor = LgColors.InkPrimary,
            icon = {
                Icon(Icons.Filled.Warning, contentDescription = null, tint = LgColors.GoldBright)
            },
            title = { Text("Execute LIVE Kraken Rebalance?", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "This will submit ${actionable.size} REAL spot market order(s) on Kraken Pro (SELLs first, BUYs second) bounded by your active Risk Profile order cap.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LgColors.InkSecondary
                    )
                    actionable.take(8).forEach { ord ->
                        val sideTag = if (ord.action == RebalanceActionType.SELL) "SELL" else "BUY"
                        Text(
                            text = "• $sideTag ${ord.symbol}: ${Formatters.formatUsd(abs(ord.deltaUsd))} (${"%.1f".format(Locale.US, ord.currentWeightPct)}% -> ${"%.1f".format(Locale.US, ord.targetWeightPct)}%)",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (ord.action == RebalanceActionType.SELL) LgColors.Crimson else LgColors.Turquoise
                        )
                    }
                    Text(
                        text = "Live Equity: ${Formatters.formatUsd(summary.totalPortfolioUsd)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = LgColors.Gold
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmLiveRebalanceDialog = false
                        onExecuteLiveRebalance()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LgColors.Turquoise,
                        contentColor = LgColors.ObsidianBg
                    ),
                    modifier = Modifier.testTag("confirm_live_rebalance_button")
                ) {
                    Text("SUBMIT LIVE ORDERS", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmLiveRebalanceDialog = false }) {
                    Text("Cancel", color = LgColors.Gold)
                }
            }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 1. Portfolio Drift & Health Overview
        CyberFrameCard(title = "PORTFOLIO REBALANCER & DRIFT PLANNER") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Balance,
                        contentDescription = "Portfolio Rebalancer",
                        tint = LgColors.GoldBright,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = if (summary.needsRebalance) "Drift Threshold Exceeded" else "Portfolio Balanced",
                            style = MaterialTheme.typography.titleMedium,
                            color = driftColor
                        )
                        Text(
                            text = "Auto-computes SELL-first, BUY-second Kraken spot orders",
                            style = MaterialTheme.typography.labelSmall,
                            color = LgColors.InkMuted
                        )
                    }
                }
                StatusPill(
                    text = if (summary.needsRebalance) "REBALANCE" else "ON TARGET",
                    color = driftColor
                )
            }

            // Execution Account Mode Toggle: PAPER LEDGER vs LIVE KRAKEN PRO
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = !useLiveKrakenMode,
                    onClick = { useLiveKrakenMode = false },
                    label = { Text("PAPER LEDGER", style = TabLabelTextStyle) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = LgColors.Turquoise.copy(alpha = 0.24f),
                        selectedLabelColor = LgColors.GoldBright,
                        containerColor = LgColors.ObsidianBg,
                        labelColor = LgColors.InkSecondary
                    ),
                    modifier = Modifier.weight(1f).testTag("rebalance_mode_paper")
                )
                FilterChip(
                    selected = useLiveKrakenMode,
                    onClick = {
                        useLiveKrakenMode = true
                        if (tradeState.liveAccountSnapshot == null || !tradeState.liveAccountSnapshot.isSynced) {
                            onRefreshLiveBalance()
                        }
                    },
                    label = { Text("LIVE KRAKEN PRO", style = TabLabelTextStyle) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = LgColors.Gold.copy(alpha = 0.26f),
                        selectedLabelColor = LgColors.GoldBright,
                        containerColor = LgColors.ObsidianBg,
                        labelColor = LgColors.InkSecondary
                    ),
                    modifier = Modifier.weight(1f).testTag("rebalance_mode_live_kraken")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(text = "Profile: $activeProfileName", color = LgColors.CyanGlow)
                if (useLiveKrakenMode) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onRefreshLiveBalance() }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("rebalance_sync_kraken_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Sync Kraken balance", tint = LgColors.Turquoise, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (tradeState.isSyncingLiveBalance) "Syncing..." else "Sync Kraken",
                            style = MaterialTheme.typography.labelSmall,
                            color = LgColors.Turquoise
                        )
                    }
                }
            }

            if (useLiveKrakenMode && (tradeState.liveAccountSnapshot == null || !tradeState.liveAccountSnapshot.isConfigured)) {
                GlassPanelCard(highlightBorder = LgColors.AmberWarn.copy(alpha = 0.55f)) {
                    Text(
                        text = tradeState.liveAccountSnapshot?.statusMessage
                            ?: "Tap Sync Kraken or add Kraken Pro API keys in Exchange Configuration to compute live spot rebalance orders.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LgColors.AmberWarn,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    label = "Total Equity",
                    value = Formatters.formatUsd(summary.totalPortfolioUsd),
                    valueColor = LgColors.CyanGlow,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Max Drift",
                    value = "${"%.1f".format(Locale.US, summary.maxAbsoluteDriftPct)}%",
                    valueColor = driftColor,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Target Sum",
                    value = "${"%.0f".format(Locale.US, targetSum)}%",
                    valueColor = if (abs(targetSum - 100.0) <= 0.5) LgColors.Turquoise else LgColors.AmberWarn,
                    modifier = Modifier.weight(1f)
                )
            }

            // Drift Threshold Selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "DRIFT TRIGGER THRESHOLD",
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.Gold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(2.0, 3.0, 5.0, 10.0).forEach { threshold ->
                        val selected = abs(labsState.rebalanceDriftThresholdPct - threshold) < 0.1
                        FilterChip(
                            selected = selected,
                            onClick = { onUpdateDriftThreshold(threshold) },
                            label = {
                                Text(
                                    text = "${threshold.toInt()}%",
                                    style = TabLabelTextStyle
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LgColors.Turquoise.copy(alpha = 0.24f),
                                selectedLabelColor = LgColors.GoldBright,
                                containerColor = LgColors.ObsidianBg,
                                labelColor = LgColors.InkSecondary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("rebalance_drift_${threshold.toInt()}")
                        )
                    }
                }
            }

            // Quick Allocation Presets
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ALLOCATION PRESETS",
                        style = MaterialTheme.typography.labelSmall,
                        color = LgColors.Gold
                    )
                    if (abs(targetSum - 100.0) > 0.2) {
                        Text(
                            text = "Normalize 100%",
                            style = MaterialTheme.typography.labelMedium,
                            color = LgColors.Turquoise,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    onUpdateTargets(PortfolioRebalancerEngine.normalizeTargets(labsState.rebalanceTargets))
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("rebalance_normalize_button")
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onUpdateTargets(
                                listOf(
                                    RebalanceTargetAllocation("BTC", 45.0),
                                    RebalanceTargetAllocation("ETH", 30.0),
                                    RebalanceTargetAllocation("SOL", 15.0),
                                    RebalanceTargetAllocation("USD", 10.0)
                                )
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("rebalance_preset_bluechip")
                    ) {
                        Text("Blue-Chip", style = TabLabelTextStyle, color = LgColors.GoldBright)
                    }
                    OutlinedButton(
                        onClick = {
                            onUpdateTargets(
                                listOf(
                                    RebalanceTargetAllocation("BTC", 25.0),
                                    RebalanceTargetAllocation("ETH", 25.0),
                                    RebalanceTargetAllocation("SOL", 25.0),
                                    RebalanceTargetAllocation("XRP", 25.0)
                                )
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("rebalance_preset_equal4")
                    ) {
                        Text("Equal Top 4", style = TabLabelTextStyle, color = LgColors.Turquoise)
                    }
                    OutlinedButton(
                        onClick = {
                            onUpdateTargets(
                                listOf(
                                    RebalanceTargetAllocation("BTC", 30.0),
                                    RebalanceTargetAllocation("ETH", 20.0),
                                    RebalanceTargetAllocation("USD", 50.0)
                                )
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("rebalance_preset_defensive")
                    ) {
                        Text("50% Cash", style = TabLabelTextStyle, color = LgColors.CyanGlow)
                    }
                }
            }

            labsState.rebalanceStatusMessage?.let { statusMsg ->
                GlassPanelCard(highlightBorder = LgColors.Turquoise.copy(alpha = 0.55f)) {
                    Text(
                        text = statusMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = LgColors.GoldBright,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }

        // 2. Target Weight Editor + Add Any Kraken Coin
        CyberFrameCard(title = "TARGET ALLOCATION WEIGHTS") {
            labsState.rebalanceTargets.forEach { target ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(LgColors.ObsidianBg.copy(alpha = 0.85f))
                        .border(1.dp, LgColors.Turquoise.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (target.symbol == "USD") {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(LgColors.Turquoise.copy(alpha = 0.22f))
                                        .border(1.dp, LgColors.Turquoise, RoundedCornerShape(14.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("$", style = MaterialTheme.typography.labelLarge, color = LgColors.GoldBright, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                CoinAvatar(target.symbol, size = 28.dp)
                            }
                            Column {
                                Text(
                                    text = if (target.symbol == "USD") "USD Cash Reserve" else "${target.symbol} / USD",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = LgColors.InkPrimary
                                )
                                val plan = summary.orders.firstOrNull { it.symbol.equals(target.symbol, ignoreCase = true) }
                                if (plan != null) {
                                    Text(
                                        text = "Current ${"%.1f".format(Locale.US, plan.currentWeightPct)}% (${Formatters.formatUsd(plan.currentValueUsd)})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LgColors.InkMuted
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    val next = labsState.rebalanceTargets.map {
                                        if (it.symbol == target.symbol) it.copy(targetPct = (it.targetPct - 5.0).coerceAtLeast(0.0)) else it
                                    }
                                    onUpdateTargets(next)
                                },
                                modifier = Modifier.testTag("rebalance_minus_${target.symbol}")
                            ) {
                                Icon(Icons.Filled.Remove, contentDescription = "Decrease ${target.symbol} weight", tint = LgColors.CyanGlow)
                            }
                            Text(
                                text = "${"%.0f".format(Locale.US, target.targetPct)}%",
                                style = MaterialTheme.typography.titleSmall,
                                color = LgColors.GoldBright,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(
                                onClick = {
                                    val next = labsState.rebalanceTargets.map {
                                        if (it.symbol == target.symbol) it.copy(targetPct = (it.targetPct + 5.0).coerceAtMost(100.0)) else it
                                    }
                                    onUpdateTargets(next)
                                },
                                modifier = Modifier.testTag("rebalance_plus_${target.symbol}")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Increase ${target.symbol} weight", tint = LgColors.CyanGlow)
                            }
                            if (labsState.rebalanceTargets.size > 1) {
                                IconButton(
                                    onClick = {
                                        onUpdateTargets(labsState.rebalanceTargets.filterNot { it.symbol == target.symbol })
                                    },
                                    modifier = Modifier.testTag("rebalance_remove_${target.symbol}")
                                ) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove ${target.symbol}", tint = LgColors.Crimson)
                                }
                            }
                        }
                    }

                    Slider(
                        value = target.targetPct.toFloat(),
                        onValueChange = { raw ->
                            val snapped = round(raw.toDouble())
                            val next = labsState.rebalanceTargets.map {
                                if (it.symbol == target.symbol) it.copy(targetPct = snapped) else it
                            }
                            onUpdateTargets(next)
                        },
                        valueRange = 0f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = LgColors.GoldBright,
                            activeTrackColor = LgColors.Turquoise,
                            inactiveTrackColor = LgColors.ElevatedSlate
                        )
                    )
                }
            }

            HorizontalDivider(color = LgColors.Gold.copy(alpha = 0.25f))

            // Add Any Kraken Coin Row
            Text(
                text = "ADD ANY KRAKEN COIN OR USD RESERVE",
                style = MaterialTheme.typography.labelSmall,
                color = LgColors.Gold
            )
            CoinDropdownSelector(
                selectedSymbol = coinToAdd,
                symbols = allKrakenSymbols,
                onSelectSymbol = { coinToAdd = it },
                label = "Select Kraken Coin (${allKrakenSymbols.size} enabled)",
                testTag = "rebalance_add_coin_dropdown",
                showCatalogScope = true
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val sym = coinToAdd.trim().uppercase(Locale.US)
                        if (sym.isNotBlank() && labsState.rebalanceTargets.none { it.symbol.equals(sym, ignoreCase = true) }) {
                            val appended = labsState.rebalanceTargets + RebalanceTargetAllocation(sym, 10.0)
                            onUpdateTargets(PortfolioRebalancerEngine.normalizeTargets(appended))
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LgColors.Turquoise,
                        contentColor = LgColors.ObsidianBg
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("rebalance_add_coin_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                    Text("Add $coinToAdd (10%)", fontWeight = FontWeight.Bold)
                }
                if (labsState.rebalanceTargets.none { it.symbol == "USD" }) {
                    OutlinedButton(
                        onClick = {
                            val appended = labsState.rebalanceTargets + RebalanceTargetAllocation("USD", 10.0)
                            onUpdateTargets(PortfolioRebalancerEngine.normalizeTargets(appended))
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("rebalance_add_usd_button")
                    ) {
                        Text("+ USD Cash", color = LgColors.GoldBright)
                    }
                }
            }
        }

        // 3. Rebalance Action Plan & 1-Tap Execution
        CyberFrameCard(title = "COMPUTED REBALANCE ORDER PLAN") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    label = "Total SELLs",
                    value = Formatters.formatUsd(summary.totalSellUsd),
                    valueColor = LgColors.Crimson,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Total BUYs",
                    value = Formatters.formatUsd(summary.totalBuyUsd),
                    valueColor = LgColors.Turquoise,
                    modifier = Modifier.weight(1f)
                )
            }

            summary.orders.forEach { order ->
                val actionColor = when (order.action) {
                    RebalanceActionType.BUY -> LgColors.Turquoise
                    RebalanceActionType.SELL -> LgColors.Crimson
                    RebalanceActionType.HOLD -> LgColors.InkMuted
                }
                val driftPrefix = if (order.driftPct >= 0) "+" else ""
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(LgColors.ObsidianBg.copy(alpha = 0.85f))
                        .border(
                            width = if (order.action != RebalanceActionType.HOLD) 1.2.dp else 1.dp,
                            color = actionColor.copy(alpha = if (order.action != RebalanceActionType.HOLD) 0.6f else 0.25f),
                            shape = RoundedCornerShape(10.dp)
                        )
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (order.symbol != "USD") {
                                CoinAvatar(order.symbol, size = 26.dp)
                            }
                            Column {
                                Text(
                                    text = if (order.symbol == "USD") "USD Cash Reserve" else "${order.symbol} · ${Formatters.formatUsd(order.livePriceUsd)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = LgColors.InkPrimary
                                )
                                Text(
                                    text = "Now ${"%.1f".format(Locale.US, order.currentWeightPct)}% -> Target ${"%.1f".format(Locale.US, order.targetWeightPct)}% (Drift $driftPrefix${"%.1f".format(Locale.US, order.driftPct)}%)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LgColors.InkSecondary
                                )
                            }
                        }
                        StatusPill(
                            text = when (order.action) {
                                RebalanceActionType.BUY -> "BUY ${Formatters.formatUsd(abs(order.deltaUsd))}"
                                RebalanceActionType.SELL -> "SELL ${Formatters.formatUsd(abs(order.deltaUsd))}"
                                RebalanceActionType.HOLD -> "HOLD"
                            },
                            color = actionColor
                        )
                    }

                    LinearProgressIndicator(
                        progress = { (order.currentWeightPct / 100.0).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = actionColor,
                        trackColor = LgColors.ElevatedSlate
                    )

                    if (order.symbol != "USD" && order.action != RebalanceActionType.HOLD) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Est. Qty: ${"%.5f".format(Locale.US, order.estimatedQty)} ${order.symbol}",
                                style = MaterialTheme.typography.labelSmall,
                                color = LgColors.Gold
                            )
                            Text(
                                text = "Trade Desk ->",
                                style = MaterialTheme.typography.labelMedium,
                                color = LgColors.CyanGlow,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onOpenCoinInTrade(order.symbol) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .testTag("rebalance_trade_handoff_${order.symbol}")
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            if (labsState.rebalanceInProgress) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(color = LgColors.GoldBright, strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
                    Text(
                        text = "Executing SELL-first, BUY-second rebalance...",
                        style = MaterialTheme.typography.bodySmall,
                        color = LgColors.GoldBright,
                        modifier = Modifier.padding(start = 10.dp)
                    )
                }
            } else {
                val actionableCount = summary.orders.count { it.action != RebalanceActionType.HOLD }
                GoldMetallicButton(
                    text = when {
                        useLiveKrakenMode && summary.needsRebalance -> "PREVIEW & EXECUTE LIVE KRAKEN ($actionableCount ORDERS)"
                        useLiveKrakenMode -> "LIVE KRAKEN WITHIN ${labsState.rebalanceDriftThresholdPct.toInt()}% DRIFT"
                        summary.needsRebalance -> "EXECUTE FULL PAPER REBALANCE ($actionableCount ORDERS)"
                        else -> "PORTFOLIO WITHIN ${labsState.rebalanceDriftThresholdPct.toInt()}% DRIFT"
                    },
                    onClick = {
                        if (useLiveKrakenMode) showConfirmLiveRebalanceDialog = true
                        else onExecutePaperRebalance()
                    },
                    enabled = summary.needsRebalance && !labsState.rebalanceInProgress,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(if (useLiveKrakenMode) "execute_live_rebalance_button" else "execute_paper_rebalance_button")
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.Tune, contentDescription = null, tint = LgColors.InkMuted, modifier = Modifier.size(16.dp))
                Text(
                    text = if (useLiveKrakenMode) {
                        "Live Kraken mode previews every SELL-first & BUY-second leg before submitting real orders bounded by your Risk Profile cap."
                    } else {
                        "Executes overweight SELLs first to unlock USD cash, then fills underweight BUYs at live Kraken spot prices."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.InkMuted
                )
            }
        }
    }
}
