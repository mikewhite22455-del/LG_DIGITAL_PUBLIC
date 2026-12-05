package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.Formatters
import com.example.core.TrackedVirtualMiningSession
import com.example.data.remote.NiceHashMarketplaceClient
import com.example.domain.engine.NiceHashProfitLabEngine
import com.example.domain.models.BaseFiatCurrency
import com.example.domain.models.MarketTicker
import com.example.ui.theme.LgColors
import com.example.ui.theme.NiceHashColors
import com.example.ui.theme.NiceHashFontFamily
import com.example.viewmodel.NiceHashArbitrageUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NiceHashArbitrageSection(
    state: NiceHashArbitrageUiState,
    tickers: List<MarketTicker>,
    onSelectAlgorithm: (String) -> Unit,
    onRefresh: (Boolean) -> Unit,
    onToggleAutoPoll: (Boolean) -> Unit,
    selectedFiat: BaseFiatCurrency = BaseFiatCurrency.CAD,
    usdToCadRate: Double = 1.38,
    onTrackVirtualSession: ((TrackedVirtualMiningSession) -> Unit)? = null
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val helperClient = remember { NiceHashMarketplaceClient() }

    val btcPriceUsd = remember(tickers) {
        tickers.firstOrNull { it.symbol.equals("BTC", ignoreCase = true) }?.priceUsd
            ?.takeIf { it > 1000.0 } ?: 95_000.0
    }

    var budgetInput by remember { mutableStateOf("100") }
    var strategyMode by remember { mutableStateOf("FLOOR") } // FLOOR, AGGRESSIVE, FIXED
    var targetPoolRevInput by remember { mutableStateOf("") }
    var marketFilter by remember { mutableStateOf("ALL") } // ALL, EU, USA
    var orderTypeFilter by remember { mutableStateOf("ALL") } // ALL, STANDARD, FIXED
    var packageFilter by remember { mutableStateOf("ALL") } // ALL, SOLO, TEAM, BEST_EV

    // Initial live fetch when opening NiceHash tab
    LaunchedEffect(Unit) {
        if (state.orderBookAnalysis == null && !state.isLoading) {
            onRefresh(true)
        }
    }

    // Keep target pool revenue placeholder synced to live global paying rate when algorithm changes
    LaunchedEffect(state.orderBookAnalysis?.algorithm, state.orderBookAnalysis?.globalPayingBtcPerUnitDay) {
        val analysis = state.orderBookAnalysis
        if (analysis != null && analysis.globalPayingBtcPerUnitDay > 0.0) {
            val globalUsd = analysis.globalPayingBtcPerUnitDay * btcPriceUsd
            targetPoolRevInput = "%.4f".format(Locale.US, globalUsd * 1.04)
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Hero & Controls Card
        NiceHashBrandedCard(highlightBorder = true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                NiceHashWordmark(
                    markSize = 26.dp,
                    fontSize = 16.sp,
                    subtitle = "EU vs. USA ORDERBOOK & PACKAGES"
                )
                if (state.lastUpdatedMs > 0L) {
                    val timeStr = remember(state.lastUpdatedMs) {
                        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(state.lastUpdatedMs))
                    }
                    Text(
                        text = "Live $timeStr",
                        style = MaterialTheme.typography.labelSmall,
                        color = NiceHashColors.InkMuted
                    )
                }
            }

            Text(
                text = "Compare real-time EU vs. USA hashpower orderbook bids and EasyMining virtual packages directly from NiceHash API v2 to find lower-cost entry floors and optimize package ROI.",
                fontFamily = NiceHashFontFamily,
                fontSize = 12.sp,
                color = NiceHashColors.InkSecondary
            )

            // Algorithm selector strip with real Coin Logos
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NiceHashMarketplaceClient.SUPPORTED_ALGORITHMS.forEach { algo ->
                    val selected = state.selectedAlgorithm.equals(algo.code, ignoreCase = true)
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectAlgorithm(algo.code) },
                        leadingIcon = { NiceHashCoinLogoBadge(symbol = algo.primaryCoin, size = 18.dp) },
                        label = {
                            Text(
                                text = "${algo.title} (${algo.primaryCoin})",
                                maxLines = 1,
                                fontFamily = NiceHashFontFamily,
                                fontSize = 11.5.sp,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NiceHashColors.Yellow,
                            selectedLabelColor = NiceHashColors.Charcoal,
                            containerColor = NiceHashColors.CardElevated,
                            labelColor = NiceHashColors.InkWhite
                        ),
                        modifier = Modifier.testTag("nicehash_algo_${algo.code.lowercase(Locale.US)}")
                    )
                }
            }

            // Live Poll Switch + Scan / Refresh buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(LgColors.ElevatedSlate.copy(alpha = 0.72f))
                    .border(1.dp, LgColors.Turquoise.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Live 15s Bid Stream",
                        style = MaterialTheme.typography.labelLarge,
                        color = LgColors.InkPrimary
                    )
                    Text(
                        text = if (state.autoPollEnabled) "Auto-polling NiceHash EU & USA orderbooks" else "Manual refresh mode",
                        style = MaterialTheme.typography.labelSmall,
                        color = LgColors.InkMuted
                    )
                }
                Switch(
                    checked = state.autoPollEnabled,
                    onCheckedChange = onToggleAutoPoll,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = LgColors.ObsidianBg,
                        checkedTrackColor = LgColors.Turquoise
                    ),
                    modifier = Modifier.testTag("nicehash_auto_poll_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onRefresh(false) },
                    enabled = !state.isLoading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LgColors.Turquoise,
                        contentColor = LgColors.ObsidianBg
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("nicehash_refresh_bids_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh live bids", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(if (state.isLoading) "Syncing..." else "Refresh Bids", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = { onRefresh(true) },
                    enabled = !state.isScanningAllAlgos,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("nicehash_scan_all_algos_button")
                ) {
                    Icon(Icons.Filled.Bolt, contentDescription = "Scan all algorithms", tint = LgColors.Gold, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(
                        text = if (state.isScanningAllAlgos) "Scanning..." else "Scan 5 Algos",
                        color = LgColors.Gold,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (state.isLoading && state.orderBookAnalysis == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = LgColors.Turquoise)
                }
            }

            state.errorMessage?.let { err ->
                Text(
                    text = "NiceHash feed note: $err",
                    style = MaterialTheme.typography.labelMedium,
                    color = LgColors.AmberWarn
                )
            }
        }

        // 1B. Coin Spike vs. Hashpower Bid-Lag Profit Optimization Scanner
        if (state.coinSpikeOpportunities.isNotEmpty()) {
            CyberFrameCard(title = "COIN SPIKE vs. HASHPOWER ARBITRAGE SCANNER") {
                Text(
                    text = "Compares live 24h PoW coin price spikes against lagging NiceHash EU/USA hashpower floors (net of 3% buyer fee). Tap any coin to load its live book & optimizer.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LgColors.InkSecondary
                )

                state.coinSpikeOpportunities.forEach { opp ->
                    val isSelected = opp.algorithm.equals(state.selectedAlgorithm, ignoreCase = true)
                    val isHot = opp.signalBadge == "HOT SPIKE ARB"
                    val isPositiveEdge = opp.estimatedSpikeEdgePct > 0.0
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                when {
                                    isHot -> LgColors.Turquoise.copy(alpha = 0.14f)
                                    isSelected -> LgColors.ElevatedSlate.copy(alpha = 0.92f)
                                    else -> LgColors.ObsidianBg.copy(alpha = 0.55f)
                                }
                            )
                            .border(
                                width = 1.dp,
                                color = when {
                                    isHot -> LgColors.Turquoise.copy(alpha = 0.65f)
                                    isSelected -> LgColors.Gold.copy(alpha = 0.6f)
                                    else -> LgColors.Gold.copy(alpha = 0.22f)
                                },
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { onSelectAlgorithm(opp.algorithm) }
                            .padding(12.dp)
                            .testTag("nicehash_spike_row_${opp.coinSymbol.lowercase(Locale.US)}"),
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
                                CoinAvatar(opp.coinSymbol, size = 26.dp)
                                Column {
                                    Text(
                                        text = "${opp.coinSymbol} · ${opp.algoTitle}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) LgColors.Gold else LgColors.InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Best ${opp.cheapestMarket} · Pool: ${opp.recommendedPool}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LgColors.InkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            StatusPill(
                                text = opp.signalBadge,
                                color = when {
                                    isHot -> LgColors.Turquoise
                                    isPositiveEdge -> LgColors.GoldBright
                                    else -> LgColors.InkMuted
                                }
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetricTile(
                                label = "24h Coin Spike",
                                value = "${if (opp.coinChange24hPct >= 0) "+" else ""}${"%.2f".format(Locale.US, opp.coinChange24hPct)}%",
                                valueColor = if (opp.coinChange24hPct >= 2.0) LgColors.Turquoise else if (opp.coinChange24hPct < 0) LgColors.Crimson else LgColors.Gold,
                                modifier = Modifier.weight(1f)
                            )
                            MetricTile(
                                label = "${opp.cheapestMarket} Floor",
                                value = helperClient.formatBtcRate(opp.cheapestFloorBtc),
                                valueColor = LgColors.GoldBright,
                                modifier = Modifier.weight(1f)
                            )
                            MetricTile(
                                label = "Est. Net Edge",
                                value = "${if (isPositiveEdge) "+" else ""}${"%.1f".format(Locale.US, opp.estimatedSpikeEdgePct)}%",
                                valueColor = if (isPositiveEdge) LgColors.Turquoise else LgColors.Crimson,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Text(
                            text = opp.summaryNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = LgColors.InkSecondary
                        )
                    }
                }
            }
        }

        // 2. Arbitrage Signal Banner & EU vs USA Summary
        val analysis = state.orderBookAnalysis
        if (analysis != null) {
            GlassPanelCard(
                highlightBorder = if (analysis.crossMarketSpreadPct >= 2.0 || analysis.discountVsGlobalPct >= 2.0) {
                    LgColors.Turquoise.copy(alpha = 0.7f)
                } else {
                    LgColors.Gold.copy(alpha = 0.5f)
                }
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ARBITRAGE SIGNAL · ${analysis.title}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = LgColors.Gold
                        )
                        StatusPill("${analysis.cheapestMarket} · ${analysis.preferredOrderType}", LgColors.Turquoise)
                    }

                    Text(
                        text = analysis.arbitrageSignalTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = LgColors.InkPrimary
                    )
                    Text(
                        text = analysis.arbitrageSignalDetail,
                        style = MaterialTheme.typography.bodySmall,
                        color = LgColors.InkSecondary
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricTile(
                            label = "EU / USA Spread",
                            value = "${"%.2f".format(Locale.US, analysis.crossMarketSpreadPct)}%",
                            valueColor = if (analysis.crossMarketSpreadPct >= 2.0) LgColors.Turquoise else LgColors.Gold,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "Sweet-Spot Bid",
                            value = helperClient.formatBtcRate(analysis.optimalEntryBidBtc),
                            valueColor = LgColors.GoldBright,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "Save vs Wall",
                            value = "${"%.1f".format(Locale.US, analysis.floorVsWallSavingsPct)}%",
                            valueColor = LgColors.CyanGlow,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Regional EU vs USA comparison rows
                    if (analysis.markets.isNotEmpty()) {
                        HorizontalDivider(color = LgColors.Gold.copy(alpha = 0.22f))
                        analysis.markets.forEach { m ->
                            val isCheapest = m.market == analysis.cheapestMarket
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (isCheapest) LgColors.Turquoise.copy(alpha = 0.12f)
                                        else LgColors.ObsidianBg.copy(alpha = 0.55f)
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (isCheapest) LgColors.Turquoise.copy(alpha = 0.45f)
                                        else LgColors.Gold.copy(alpha = 0.18f),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "${m.market} MARKET",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isCheapest) LgColors.Turquoise else LgColors.InkPrimary
                                        )
                                        if (isCheapest) {
                                            StatusPill("CHEAPEST", LgColors.Turquoise)
                                        }
                                    }
                                    Text(
                                        text = "${m.activeOrdersCount} active bids · ${"%.2f".format(Locale.US, m.totalAcceptedSpeed)} ${analysis.unitLabel}/s",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LgColors.InkMuted
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "Floor ${helperClient.formatBtcRate(m.clearingFloorBtc)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = LgColors.GoldBright
                                    )
                                    Text(
                                        text = "${Formatters.formatUsd(m.clearingFloorBtc * btcPriceUsd)}/${analysis.unitLabel}/d",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LgColors.InkMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Custom Virtual Package / Arbitrage Bid Request Optimizer
            val budgetUsd = budgetInput.toDoubleOrNull()?.coerceAtLeast(10.0) ?: 100.0
            val targetPoolRevUsd = targetPoolRevInput.toDoubleOrNull()
                ?.takeIf { it > 0.0 }
                ?: (analysis.globalPayingBtcPerUnitDay * btcPriceUsd)

            val plan = remember(budgetUsd, btcPriceUsd, analysis, strategyMode, targetPoolRevUsd) {
                helperClient.computeCustomPackagePlan(
                    budgetUsd = budgetUsd,
                    btcPriceUsd = btcPriceUsd,
                    analysis = analysis,
                    strategyMode = strategyMode,
                    targetPoolRevenueUsdPerUnitDay = targetPoolRevUsd
                )
            }

            CyberFrameCard(title = "VIRTUAL PACKAGE & ARBITRAGE BID OPTIMIZER") {
                Text(
                    text = "Request and compare custom hashpower package sizes priced directly off live NiceHash orderbook bids (includes 3% buyer fee + 0.00001 BTC order fee).",
                    style = MaterialTheme.typography.bodySmall,
                    color = LgColors.InkSecondary
                )

                // Quick budget presets
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("25", "50", "100", "250", "500").forEach { amt ->
                        val active = budgetInput == amt
                        FilterChip(
                            selected = active,
                            onClick = { budgetInput = amt },
                            label = { Text("$$amt", fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LgColors.Gold.copy(alpha = 0.24f),
                                selectedLabelColor = LgColors.GoldBright,
                                containerColor = LgColors.ElevatedSlate,
                                labelColor = LgColors.InkPrimary
                            )
                        )
                    }
                }

                // Strategy mode chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "FLOOR" to "Floor Arb",
                        "AGGRESSIVE" to "Fast Fill",
                        "FIXED" to "Fixed Pkg"
                    ).forEach { (code, label) ->
                        val active = strategyMode == code
                        FilterChip(
                            selected = active,
                            onClick = { strategyMode = code },
                            label = { Text(label, maxLines = 1, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LgColors.Turquoise.copy(alpha = 0.22f),
                                selectedLabelColor = LgColors.Turquoise,
                                containerColor = LgColors.ElevatedSlate,
                                labelColor = LgColors.InkPrimary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = budgetInput,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() || it == '.' }
                            if (clean.count { it == '.' } <= 1) budgetInput = clean
                        },
                        label = { Text("Package Budget (USD)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LgColors.Gold,
                            unfocusedBorderColor = LgColors.Turquoise.copy(alpha = 0.45f),
                            focusedTextColor = LgColors.InkPrimary,
                            unfocusedTextColor = LgColors.InkPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("nicehash_budget_input")
                    )

                    OutlinedTextField(
                        value = targetPoolRevInput,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() || it == '.' }
                            if (clean.count { it == '.' } <= 1) targetPoolRevInput = clean
                        },
                        label = { Text("Pool Yield ($/${analysis.unitLabel}/d)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LgColors.Turquoise,
                            unfocusedBorderColor = LgColors.Turquoise.copy(alpha = 0.45f),
                            focusedTextColor = LgColors.InkPrimary,
                            unfocusedTextColor = LgColors.InkPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("nicehash_target_yield_input")
                    )
                }

                // Calculated package results
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile(
                        label = "Optimal Bid (${plan.targetMarket})",
                        value = helperClient.formatBtcRate(plan.bidPriceBtcPerUnitDay),
                        valueColor = LgColors.GoldBright,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Break-Even Max Bid",
                        value = helperClient.formatBtcRate(plan.breakEvenBidBtcPerUnitDay),
                        valueColor = LgColors.Turquoise,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile(
                        label = "Est. Speed (${"%.0f".format(Locale.US, plan.estimatedDurationHours)}h)",
                        value = "${"%.2f".format(Locale.US, plan.suggestedSpeedLimit)} ${plan.unitLabel}/s",
                        valueColor = LgColors.CyanGlow,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "NiceHash Fees (3%)",
                        value = Formatters.formatUsd(plan.niceHashFeeUsd),
                        valueColor = LgColors.InkSecondary,
                        modifier = Modifier.weight(1f)
                    )
                }

                val isPositiveEdge = plan.projectedNetProfitUsd >= 0.0
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile(
                        label = "Est. Pool Revenue",
                        value = Formatters.formatUsd(plan.projectedGrossRevenueUsd),
                        valueColor = LgColors.InkPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Net Arb Edge",
                        value = "${if (isPositiveEdge) "+" else ""}${Formatters.formatUsd(plan.projectedNetProfitUsd)} (${"%.1f".format(Locale.US, plan.projectedRoiPct)}%)",
                        valueColor = if (isPositiveEdge) LgColors.Turquoise else LgColors.Crimson,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val summary = buildString {
                                append("LG Digital NiceHash Bid Plan · ${analysis.title}\n")
                                append("Market: ${plan.targetMarket} | Strategy: ${plan.strategyLabel}\n")
                                append("Budget: ${Formatters.formatUsd(plan.budgetUsd)} (${"%.6f".format(Locale.US, plan.budgetBtc)} BTC)\n")
                                append("Target Bid: ${helperClient.formatBtcRate(plan.bidPriceBtcPerUnitDay)}/${plan.unitLabel}/day\n")
                                append("Break-Even Cap: ${helperClient.formatBtcRate(plan.breakEvenBidBtcPerUnitDay)}/${plan.unitLabel}/day\n")
                                append("Suggested Limit: ${"%.2f".format(Locale.US, plan.suggestedSpeedLimit)} ${plan.unitLabel}/s (~${"%.0f".format(Locale.US, plan.estimatedDurationHours)}h)\n")
                                append("Projected Net Edge: ${Formatters.formatUsd(plan.projectedNetProfitUsd)} (${"%.1f".format(Locale.US, plan.projectedRoiPct)}%)")
                            }
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            clipboard?.setPrimaryClip(ClipData.newPlainText("NiceHash Bid Plan", summary))
                            Toast.makeText(context, "Bid plan copied to clipboard", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("nicehash_copy_plan_button")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy bid plan", tint = LgColors.Turquoise, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Copy Plan", color = LgColors.Turquoise, fontWeight = FontWeight.SemiBold)
                    }

                    NiceHashBrandedLinkButton(
                        text = "Open NiceHash",
                        url = niceHashMarketplaceUrlForAlgo(state.selectedAlgorithm),
                        filled = true,
                        modifier = Modifier.weight(1f),
                        testTagName = "nicehash_open_marketplace_button"
                    )
                }
            }
        }

        // 4. Multi-Algorithm Arbitrage Scanner (Top 5 PoW Algorithms)
        if (state.multiAlgoSpreads.isNotEmpty()) {
            CyberFrameCard(title = "MULTI-ALGO CROSS-MARKET SPREAD SCANNER") {
                Text(
                    text = "Ranked live across top PoW algorithms by EU vs. USA spread and discount vs. global paying rate. Tap any row to load its full live orderbook.",
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.InkMuted
                )

                state.multiAlgoSpreads.forEach { row ->
                    val isSelected = row.algorithm.equals(state.selectedAlgorithm, ignoreCase = true)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isSelected) LgColors.Turquoise.copy(alpha = 0.14f)
                                else LgColors.ElevatedSlate.copy(alpha = 0.65f)
                            )
                            .border(
                                width = 1.dp,
                                color = if (isSelected) LgColors.Gold.copy(alpha = 0.65f)
                                else LgColors.Turquoise.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelectAlgorithm(row.algorithm) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            NiceHashCoinLogoBadge(symbol = row.primaryCoin, size = 28.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${row.title} · ${row.primaryCoin}",
                                    fontFamily = NiceHashFontFamily,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) NiceHashColors.Yellow else NiceHashColors.InkWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Best ${row.cheapestMarket} · ${row.activeRigs} rigs · Floor ${helperClient.formatBtcRate(row.cheapestFloorBtc)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LgColors.InkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${"%.1f".format(Locale.US, row.crossMarketSpreadPct)}% EU/US",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (row.crossMarketSpreadPct >= 2.0) LgColors.Turquoise else LgColors.Gold
                            )
                            Text(
                                text = "${if (row.discountVsGlobalPct >= 0) "-" else "+"}${"%.1f".format(Locale.US, kotlin.math.abs(row.discountVsGlobalPct))}% vs avg",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (row.discountVsGlobalPct >= 1.0) LgColors.Turquoise else LgColors.InkMuted
                            )
                        }
                    }
                }
            }
        }

        // 5. EasyMining Virtual Mining Packages (Live Catalog)
        CyberFrameCard(title = "VIRTUAL MINING PACKAGES (EASYMINING)") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Live Catch-the-Block solo & team packages evaluated against live spot block rewards.",
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.InkMuted,
                    modifier = Modifier.weight(1f)
                )
                NiceHashBrandedLinkButton(
                    text = "EasyMining",
                    url = NiceHashMarketplaceClient.NICEHASH_EASYMINING_URL,
                    filled = false,
                    compact = true,
                    testTagName = "nicehash_open_easymining_button"
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("ALL" to "All", "SOLO" to "Solo", "TEAM" to "Team", "BEST_EV" to "Best EV").forEach { (code, label) ->
                    val active = packageFilter == code
                    FilterChip(
                        selected = active,
                        onClick = { packageFilter = code },
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = LgColors.Gold.copy(alpha = 0.22f),
                            selectedLabelColor = LgColors.GoldBright,
                            containerColor = LgColors.ElevatedSlate,
                            labelColor = LgColors.InkPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            val filteredPackages = remember(state.virtualPackages, packageFilter) {
                val base = when (packageFilter) {
                    "SOLO" -> state.virtualPackages.filter { !it.isTeamPackage }
                    "TEAM" -> state.virtualPackages.filter { it.isTeamPackage }
                    "BEST_EV" -> state.virtualPackages.filter { it.evRatioPct > 0.0 }.sortedByDescending { it.evRatioPct }
                    else -> state.virtualPackages
                }
                base.take(12)
            }

            if (filteredPackages.isEmpty()) {
                Text(
                    text = state.packagesError?.let { "EasyMining catalog note: $it — tap Refresh Bids or use the Custom Virtual Package Optimizer above priced directly from live orderbook bids." }
                        ?: "No EasyMining packages returned for this filter yet. Tap Refresh Bids or use the Custom Package Optimizer above.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LgColors.InkMuted
                )
            } else {
                val fxMult = if (selectedFiat == BaseFiatCurrency.CAD) usdToCadRate.takeIf { it in 0.8..2.5 } ?: 1.38 else 1.0
                filteredPackages.forEach { pkg ->
                    val directBuyUrl = niceHashVirtualPackageBuyUrl(pkg.id, pkg.coinSymbol, pkg.isTeamPackage, pkg.buyUrl)
                    val pkgCostFiat = pkg.priceUsd * fxMult
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(NiceHashColors.CardElevated)
                            .border(
                                width = 1.dp,
                                color = if (pkg.evRatioPct >= 85.0) NiceHashColors.ProfitTeal.copy(alpha = 0.55f)
                                else NiceHashColors.Yellow.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                NiceHashCoinLogoBadge(symbol = pkg.coinSymbol, size = 28.dp)
                                Text(
                                    text = "${pkg.name} · ${pkg.coinSymbol}",
                                    fontFamily = NiceHashFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = NiceHashColors.InkWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            StatusPill(
                                text = if (pkg.isTeamPackage) "TEAM · ${pkg.ratingTag}" else pkg.ratingTag,
                                color = if (pkg.evRatioPct >= 85.0) LgColors.Turquoise else LgColors.Gold
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetricTile(
                                label = "Cost (${selectedFiat.code})",
                                value = if (pkgCostFiat > 0.0) NiceHashProfitLabEngine.formatFiatAmount(pkgCostFiat, selectedFiat) else "--",
                                valueColor = NiceHashColors.YellowBright,
                                modifier = Modifier.weight(1f)
                            )
                            MetricTile(
                                label = "Odds / Dur",
                                value = "${pkg.oddsLabel} · ${pkg.durationMinutes}m",
                                valueColor = LgColors.CyanGlow,
                                modifier = Modifier.weight(1f)
                            )
                            MetricTile(
                                label = "Est. EV Ratio",
                                value = if (pkg.evRatioPct > 0.0) "${"%.1f".format(Locale.US, pkg.evRatioPct)}%" else "--",
                                valueColor = if (pkg.evRatioPct >= 85.0) LgColors.Turquoise else LgColors.InkSecondary,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            NiceHashBrandedLinkButton(
                                text = "Buy ${pkg.name} on NiceHash",
                                url = directBuyUrl,
                                filled = true,
                                modifier = Modifier.weight(1f),
                                testTagName = "nicehash_buy_pkg_${pkg.id}"
                            )
                            if (onTrackVirtualSession != null) {
                                OutlinedButton(
                                    onClick = {
                                        onTrackVirtualSession(
                                            TrackedVirtualMiningSession(
                                                name = pkg.name,
                                                coinSymbol = pkg.coinSymbol,
                                                algorithm = pkg.algorithm,
                                                sessionType = if (pkg.isTeamPackage) "EASYMINING_TEAM" else "EASYMINING_SOLO",
                                                buyUrl = directBuyUrl,
                                                costUsd = pkg.priceUsd.coerceAtLeast(1.0),
                                                costBtc = pkg.priceBtc,
                                                durationMinutes = pkg.durationMinutes,
                                                estimatedReturnUsd = if (pkg.expectedValueUsd > 0.0) pkg.expectedValueUsd else pkg.priceUsd * 0.9
                                            )
                                        )
                                        runCatching { uriHandler.openUri(directBuyUrl) }
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("nicehash_track_pkg_${pkg.id}")
                                ) {
                                    Text(
                                        text = "Buy & Track",
                                        fontFamily = NiceHashFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp,
                                        color = NiceHashColors.ProfitTeal
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. Real-Time Marketplace Orderbook Bids
        if (analysis != null) {
            CyberFrameCard(title = "LIVE MARKETPLACE BIDS (${analysis.title})") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("ALL", "EU", "USA").forEach { mk ->
                        FilterChip(
                            selected = marketFilter == mk,
                            onClick = { marketFilter = mk },
                            label = { Text(mk, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LgColors.Turquoise.copy(alpha = 0.22f),
                                selectedLabelColor = LgColors.Turquoise,
                                containerColor = LgColors.ElevatedSlate,
                                labelColor = LgColors.InkPrimary
                            )
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    listOf("ALL" to "All", "STANDARD" to "Std", "FIXED" to "Fix").forEach { (tp, label) ->
                        FilterChip(
                            selected = orderTypeFilter == tp,
                            onClick = { orderTypeFilter = tp },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LgColors.Gold.copy(alpha = 0.22f),
                                selectedLabelColor = LgColors.GoldBright,
                                containerColor = LgColors.ElevatedSlate,
                                labelColor = LgColors.InkPrimary
                            )
                        )
                    }
                }

                val filteredBids = remember(analysis.bids, marketFilter, orderTypeFilter) {
                    analysis.bids
                        .filter { bid ->
                            (marketFilter == "ALL" || bid.market.startsWith(marketFilter)) &&
                                (orderTypeFilter == "ALL" || bid.orderType == orderTypeFilter)
                        }
                        .take(18)
                }

                val activeFloorPrice = remember(filteredBids) {
                    filteredBids.filter { it.acceptedSpeed > 0.0 || it.rigsCount > 0 }
                        .minOfOrNull { it.priceBtcPerUnitDay } ?: 0.0
                }

                if (filteredBids.isEmpty()) {
                    Text(
                        text = "No live bids match this filter right now.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LgColors.InkMuted
                    )
                } else {
                    filteredBids.forEachIndexed { idx, bid ->
                        val isFloor = activeFloorPrice > 0.0 && bid.priceBtcPerUnitDay == activeFloorPrice
                        val fillRatio = when {
                            bid.speedLimit > 0.0 -> (bid.acceptedSpeed / bid.speedLimit).toFloat().coerceIn(0f, 1f)
                            bid.acceptedSpeed > 0.0 -> 1f
                            else -> 0f
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isFloor) LgColors.Turquoise.copy(alpha = 0.14f)
                                    else LgColors.ObsidianBg.copy(alpha = 0.55f)
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isFloor) LgColors.Turquoise.copy(alpha = 0.55f)
                                    else LgColors.Gold.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "${bid.market} · ${if (bid.orderType == "FIXED") "FIX" else "STD"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (bid.orderType == "FIXED") LgColors.Gold else LgColors.Turquoise
                                    )
                                    if (isFloor) {
                                        StatusPill("CLEARING FLOOR", LgColors.Turquoise)
                                    } else if (idx == 0) {
                                        StatusPill("TOP BID", LgColors.Gold)
                                    }
                                }
                                Text(
                                    text = "${helperClient.formatBtcRate(bid.priceBtcPerUnitDay)}/${analysis.unitLabel}/d",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = LgColors.GoldBright
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Speed ${"%.2f".format(Locale.US, bid.acceptedSpeed)} / ${if (bid.speedLimit > 0.0) "%.2f".format(Locale.US, bid.speedLimit) else "∞"} ${analysis.unitLabel}/s · ${bid.rigsCount} rigs",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 11.sp,
                                    color = LgColors.InkMuted
                                )
                                Text(
                                    text = Formatters.formatUsd(bid.priceBtcPerUnitDay * btcPriceUsd),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 11.sp,
                                    color = LgColors.InkSecondary
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(LgColors.ElevatedSlate)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(fraction = fillRatio.coerceAtLeast(if (bid.acceptedSpeed > 0.0) 0.06f else 0f))
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (isFloor) LgColors.Turquoise else LgColors.Gold.copy(alpha = 0.78f))
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "Informational remote marketplace analytics only — LG Digital performs zero on-device mining and holds zero custody of NiceHash funds. Hashpower profitability varies with pool luck, difficulty, and spot prices.",
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.InkMuted
                )
            }
        }
    }
}
