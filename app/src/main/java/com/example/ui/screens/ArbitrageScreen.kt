package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.CoinAssets
import com.example.core.Formatters
import com.example.domain.models.ArbitrageMode
import com.example.domain.models.ArbitrageOpportunity
import com.example.ui.components.CoinAvatar
import com.example.ui.components.CoinDropdownSelector
import com.example.ui.components.CyberFrameCard
import com.example.ui.components.ExchangeLogo
import com.example.ui.components.GlassPanelCard
import com.example.ui.components.GoldMetallicButton
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.LgColors
import com.example.viewmodel.ArbitrageUiState
import com.example.viewmodel.VaultUiState

private val ArbitrageQuickCoins = listOf("BTC", "ETH", "SOL", "XRP", "LINK", "AVAX", "ADA", "LTC", "DOGE")
private val ArbitrageNotionalChips = listOf(100.0, 250.0, 500.0, 1000.0)

@Composable
fun ArbitrageScreen(
    state: ArbitrageUiState,
    vaultState: VaultUiState,
    onUpdateParams: (String?, ArbitrageMode?, Double?, Double?, Boolean?) -> Unit,
    onScanNow: () -> Unit,
    onExecuteOpportunity: (ArbitrageOpportunity) -> Unit,
    onResetInventory: () -> Unit
) {
    var inspectedOpp by remember { mutableStateOf<ArbitrageOpportunity?>(null) }

    val visibleOpportunities = remember(state.opportunities, state.onlyQualified) {
        if (state.onlyQualified) state.opportunities.filter { it.qualified } else state.opportunities
    }

    inspectedOpp?.let { opp ->
        AlertDialog(
            onDismissRequest = { inspectedOpp = null },
            confirmButton = {
                Button(
                    onClick = {
                        onExecuteOpportunity(opp)
                        inspectedOpp = null
                    },
                    enabled = opp.qualified
                ) { Text("Execute Paper Arb") }
            },
            dismissButton = {
                TextButton(onClick = { inspectedOpp = null }) { Text("Close") }
            },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CoinAvatar(opp.symbol, size = 24.dp)
                    ExchangeLogo(opp.buyVenue, size = 20.dp)
                    Text(opp.buyVenue, color = LgColors.Gold, style = MaterialTheme.typography.titleMedium)
                    Text("->", color = LgColors.Turquoise, style = MaterialTheme.typography.titleMedium)
                    ExchangeLogo(opp.sellVenue, size = 20.dp)
                    Text(opp.sellVenue, color = LgColors.Gold, style = MaterialTheme.typography.titleMedium)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (opp.isSynthetic) "Synthetic Demo Order Book" else "Live Public Exchange Order Book",
                        color = if (opp.isSynthetic) LgColors.AmberWarn else LgColors.Turquoise,
                        style = MaterialTheme.typography.labelMedium
                    )
                    Text("Notional Size: $" + opp.notionalUsd + " (" + opp.baseQuantity + " " + opp.symbol + ")")
                    Text("Buy VWAP (" + opp.buyVenue + "): $" + opp.buyVwap)
                    Text("Sell VWAP (" + opp.sellVenue + "): $" + opp.sellVwap)
                    Text("Gross Spread: " + Formatters.formatBps(opp.grossSpreadBps))
                    Text("Taker Fees (16 bps x 2): -$" + opp.takerFeesUsd, color = LgColors.Crimson)
                    Text("Slippage Buffer (8 bps x 2): -$" + opp.slippageBufferUsd, color = LgColors.Crimson)
                    Text("Rebalance Reserve (5 bps): -$" + opp.rebalanceReserveUsd, color = LgColors.Crimson)
                    Text(
                        text = "Worst-Case Net: $" + opp.worstCaseNetUsd + " (" + Formatters.formatBps(opp.worstCaseNetBps) + ")",
                        color = if (opp.worstCaseNetUsd.toDouble() > 0.0) LgColors.Turquoise else LgColors.Crimson,
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (opp.rejectionReasons.isNotEmpty()) {
                        Text("Blocked Reasons:", color = LgColors.Crimson, style = MaterialTheme.typography.labelMedium)
                        opp.rejectionReasons.forEach { reason ->
                            Text("• $reason", color = LgColors.InkSecondary, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            containerColor = LgColors.PanelSlate
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            val qualifiedCount = state.opportunities.count { it.qualified }
            val journalNet = vaultState.arbitrageTrades.sumOf { it.worstCaseNetUsd }
            CyberFrameCard(title = "CROSS-EXCHANGE ARBITRAGE") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "BigDecimal depth walk & worst-case net",
                        color = LgColors.InkSecondary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    StatusPill(
                        text = if (state.mode == ArbitrageMode.DEMO) "DEMO" else "LIVE BOOKS",
                        color = if (state.mode == ArbitrageMode.DEMO) LgColors.AmberWarn else LgColors.Turquoise
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile(
                        label = "Qualified",
                        value = "$qualifiedCount / ${state.opportunities.size}",
                        valueColor = if (qualifiedCount > 0) LgColors.Turquoise else LgColors.InkSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Venues",
                        value = state.activeVenuesCount.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Arb Net",
                        value = Formatters.formatUsd(journalNet),
                        valueColor = if (journalNet >= 0.0) LgColors.Turquoise else LgColors.Crimson,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            CyberFrameCard(title = "SCANNER PARAMETERS") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ArbitrageMode.entries.forEach { mode ->
                        FilterChip(
                            selected = mode == state.mode,
                            onClick = { onUpdateParams(null, mode, null, null, null) },
                            label = { Text(mode.label) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("arb_mode_${mode.name.lowercase()}")
                        )
                    }
                }
                CoinDropdownSelector(
                    selectedSymbol = state.symbol,
                    symbols = (ArbitrageQuickCoins + com.example.core.ExchangeCoinCatalogStore.snapshot.allKrakenEnabledSymbols()).distinct(),
                    onSelectSymbol = { sym -> onUpdateParams(sym, null, null, null, null) },
                    label = "Arbitrage Coin",
                    testTag = "arb_coin_dropdown",
                    showCatalogScope = true
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ArbitrageNotionalChips.forEach { amount ->
                        FilterChip(
                            selected = state.tradeNotionalUsd == amount,
                            onClick = { onUpdateParams(null, null, amount, null, null) },
                            label = { Text("$" + amount.toInt()) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("arb_notional_${amount.toInt()}")
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = state.onlyQualified,
                        onClick = { onUpdateParams(null, null, null, null, !state.onlyQualified) },
                        label = { Text("Qualified Only") },
                        modifier = Modifier.testTag("arb_qualified_only_switch")
                    )
                    GoldMetallicButton(
                        text = if (state.isScanning) "Scanning..." else "Scan ${state.symbol} Books",
                        onClick = onScanNow,
                        enabled = !state.isScanning,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("arb_scan_button")
                    )
                }
            }
        }

        state.bannerMessage?.let { banner ->
            item {
                GlassPanelCard(highlightBorder = LgColors.Turquoise.copy(alpha = 0.5f)) {
                    Text(
                        text = banner,
                        color = LgColors.Turquoise,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        state.error?.let { err ->
            item {
                GlassPanelCard(highlightBorder = LgColors.Crimson.copy(alpha = 0.5f)) {
                    Text(
                        text = err,
                        color = LgColors.Crimson,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        if (state.isScanning) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = LgColors.Turquoise)
                }
            }
        }

        items(visibleOpportunities.take(12), key = { it.id }) { opp ->
            ArbitrageOpportunityCard(
                opp = opp,
                onInspect = { inspectedOpp = opp },
                onExecute = { onExecuteOpportunity(opp) }
            )
        }

        item {
            val supportedVenues = setOf("Kraken", "Coinbase", "NDAX")
            val usdBalances = vaultState.arbitrageInventory.filter { it.asset == "USD" && it.venue in supportedVenues }
            CyberFrameCard(title = "VENUE PAPER INVENTORY") {
                SectionHeader(
                    title = "${usdBalances.size} Active Exchanges",
                    subtitle = "${vaultState.arbitrageTrades.size} executed paper routes",
                    trailing = {
                        OutlinedButton(
                            onClick = onResetInventory,
                            modifier = Modifier.testTag("arb_reset_inventory_button")
                        ) {
                            Icon(Icons.Filled.RestartAlt, contentDescription = "Reset venue balances")
                        }
                    }
                )
                usdBalances.forEach { usd ->
                    val assetBalance = vaultState.arbitrageInventory
                        .firstOrNull { it.venue == usd.venue && it.asset == state.symbol }
                        ?.balance ?: 0.0
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ExchangeLogo(usd.venue, size = 22.dp)
                            Text(usd.venue, style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = Formatters.formatUsd(usd.balance) + " · " + Formatters.formatQty(assetBalance) + " " + state.symbol,
                            color = LgColors.CyanGlow,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }

        if (vaultState.arbitrageTrades.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Arbitrage Paper Journal",
                    subtitle = "Recent cross-exchange route executions"
                )
            }
            items(vaultState.arbitrageTrades.take(10), key = { "arb_${it.id}" }) { trade ->
                GlassPanelCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CoinAvatar(trade.symbol, size = 28.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(trade.symbol + ":", color = LgColors.GoldBright, style = MaterialTheme.typography.titleSmall)
                                    ExchangeLogo(trade.buyVenue, size = 16.dp)
                                    Text(trade.buyVenue, style = MaterialTheme.typography.titleSmall)
                                    Text("->", color = LgColors.Turquoise, style = MaterialTheme.typography.labelSmall)
                                    ExchangeLogo(trade.sellVenue, size = 16.dp)
                                    Text(trade.sellVenue, style = MaterialTheme.typography.titleSmall)
                                }
                                Text(
                                    text = "$" + String.format("%.0f", trade.notionalUsd) + " · " +
                                        Formatters.formatBps(trade.grossSpreadBps) + " · " +
                                        Formatters.formatTimeShort(trade.timestampMs),
                                    color = LgColors.InkMuted,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                        StatusPill("+" + Formatters.formatUsd(trade.worstCaseNetUsd), LgColors.Turquoise)
                    }
                }
            }
        }
    }
}

@Composable
private fun ArbitrageOpportunityCard(
    opp: ArbitrageOpportunity,
    onInspect: () -> Unit,
    onExecute: () -> Unit
) {
    val netPositive = opp.worstCaseNetUsd.toDouble() > 0.0
    GlassPanelCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onInspect),
        highlightBorder = if (opp.qualified) LgColors.Turquoise.copy(alpha = 0.5f) else LgColors.BorderHairline
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                    CoinAvatar(opp.symbol, size = 26.dp)
                    ExchangeLogo(opp.buyVenue, size = 18.dp)
                    Text(opp.buyVenue, style = MaterialTheme.typography.titleSmall)
                    Icon(
                        Icons.AutoMirrored.Filled.CompareArrows,
                        contentDescription = null,
                        tint = LgColors.Gold
                    )
                    ExchangeLogo(opp.sellVenue, size = 18.dp)
                    Text(opp.sellVenue, style = MaterialTheme.typography.titleSmall)
                }
                if (opp.qualified) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = "Qualified", tint = LgColors.Turquoise)
                } else {
                    Icon(Icons.Filled.Warning, contentDescription = "Blocked", tint = LgColors.AmberWarn)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    label = "Gross Spread",
                    value = Formatters.formatBps(opp.grossSpreadBps),
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Worst Net",
                    value = "$" + opp.worstCaseNetUsd,
                    valueColor = if (netPositive) LgColors.Turquoise else LgColors.Crimson,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Net bps",
                    value = Formatters.formatBps(opp.worstCaseNetBps),
                    valueColor = if (opp.worstCaseNetBps > 0.0) LgColors.Turquoise else LgColors.Crimson,
                    modifier = Modifier.weight(1f)
                )
            }
            if (!opp.qualified && opp.rejectionReasons.isNotEmpty()) {
                Text(
                    text = opp.rejectionReasons.first(),
                    color = LgColors.AmberWarn,
                    style = MaterialTheme.typography.labelMedium
                )
            } else if (opp.qualified) {
                Button(
                    onClick = onExecute,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LgColors.Turquoise,
                        contentColor = LgColors.ObsidianBg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("execute_arb_${opp.id}")
                ) {
                    Text("Execute Paper Arb (+$" + opp.worstCaseNetUsd + ")", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
