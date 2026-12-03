package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.Formatters
import com.example.domain.models.FearGreedIndexData
import com.example.domain.models.MarketBreadth
import com.example.domain.models.MarketTicker
import com.example.domain.models.UiState
import com.example.ui.theme.LgColors
import com.example.ui.theme.TabLabelTextStyle
import com.example.viewmodel.ArbitrageUiState
import com.example.viewmodel.ConfiguredExchangePriceRow

@Composable
fun FearGreedGaugeWidget(
    fearGreedState: UiState<FearGreedIndexData>,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    FearGreedGaugeWidget223(fearGreedState, isRefreshing, onRefresh, modifier)
}

@Composable
fun LiveTelemetryCommandCard(
    selectedSymbol: String,
    breadth: MarketBreadth?,
    tickers: List<MarketTicker>,
    arbitrageState: ArbitrageUiState,
    onSelectTicker: (MarketTicker) -> Unit,
    onSelectSymbol: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LiveTelemetryCommandCard223(
        selectedSymbol = selectedSymbol,
        breadth = breadth,
        tickers = tickers,
        arbitrageState = arbitrageState,
        onSelectTicker = onSelectTicker,
        onSelectSymbol = onSelectSymbol,
        modifier = modifier
    )
}

@Composable
fun PriceSummaryDashboardCard(
    rows: List<ConfiguredExchangePriceRow>,
    configuredExchangeIds: List<String>,
    selectedExchangeFilter: String,
    isRefreshing: Boolean,
    lastUpdatedMs: Long,
    errorMessage: String?,
    onSelectExchangeFilter: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenExchangeConfig: () -> Unit,
    onSelectPair: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val filters = listOf("ALL", "kraken", "coinbase", "kucoin", "bitstamp", "binance", "gemini")
    val filtered = if (selectedExchangeFilter == "ALL") {
        rows
    } else {
        rows.filter { it.exchangeId.equals(selectedExchangeFilter, ignoreCase = true) }
    }

    CyberFrameCard(title = "EXCHANGE PRICE SUMMARY FEED", modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (configuredExchangeIds.isEmpty()) "Public spot feeds (connect keys for live orders)" else "Configured: ${configuredExchangeIds.joinToString(", ") { it.uppercase() }}",
                style = MaterialTheme.typography.labelSmall,
                color = LgColors.InkSecondary,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onRefresh, enabled = !isRefreshing, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh exchange prices", tint = LgColors.Turquoise)
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(filters) { f ->
                FilterChip(
                    selected = selectedExchangeFilter.equals(f, ignoreCase = true),
                    onClick = { onSelectExchangeFilter(f) },
                    label = { Text(f.uppercase(), style = TabLabelTextStyle) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = LgColors.Turquoise.copy(alpha = 0.22f),
                        selectedLabelColor = LgColors.GoldBright
                    )
                )
            }
        }

        if (errorMessage != null) {
            Text(errorMessage, color = LgColors.Crimson, style = MaterialTheme.typography.bodySmall)
        }

        if (filtered.isEmpty() && isRefreshing) {
            Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = LgColors.Turquoise, modifier = Modifier.size(24.dp))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "PAIR",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = LgColors.InkMuted,
                        modifier = Modifier.weight(1.2f)
                    )
                    Text(
                        text = "PRICE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = LgColors.InkMuted,
                        modifier = Modifier.weight(0.9f)
                    )
                    Text(
                        text = "24H",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = LgColors.InkMuted
                    )
                }
                filtered.take(6).forEach { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(LgColors.ElevatedSlate.copy(alpha = 0.65f))
                            .border(1.dp, LgColors.BorderHairline, RoundedCornerShape(10.dp))
                            .clickable { onSelectPair(row.symbol) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1.2f)
                        ) {
                            CoinAvatar(row.symbol, size = 26.dp)
                            Column {
                                Text(row.pairLabel, style = MaterialTheme.typography.titleSmall, color = LgColors.InkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(row.exchangeName, style = MaterialTheme.typography.labelSmall, color = LgColors.InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Text(
                            text = Formatters.formatUsd(row.priceUsd),
                            style = MaterialTheme.typography.labelLarge,
                            color = LgColors.GoldBright,
                            maxLines = 1,
                            modifier = Modifier.weight(0.9f)
                        )
                        TrendChangeBadge(
                            changePct = row.change24hPct,
                            compact = true,
                            modifier = Modifier.testTag("summary_24h_trend_${row.exchangeId}_${row.symbol}")
                        )
                    }
                }
            }
        }

        if (lastUpdatedMs > 0L) {
            Text(
                text = "Synced ${Formatters.formatTimeShort(lastUpdatedMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = LgColors.InkMuted
            )
        }

        if (configuredExchangeIds.isEmpty()) {
            OutlinedButton(
                onClick = onOpenExchangeConfig,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Icon(Icons.Filled.Key, contentDescription = null, tint = LgColors.GoldBright, modifier = Modifier.padding(end = 6.dp))
                Text("Connect Exchange API Keys", color = LgColors.GoldBright)
            }
        }
    }
}

@Composable
fun PriceSummaryDashboardScreen(
    rows: List<ConfiguredExchangePriceRow>,
    configuredExchangeIds: List<String>,
    selectedExchangeFilter: String,
    isRefreshing: Boolean,
    lastUpdatedMs: Long,
    errorMessage: String?,
    onSelectExchangeFilter: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenExchangeConfig: () -> Unit,
    onSelectPair: (String) -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    LgCircuitBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            Surface(color = LgColors.PanelSlate.copy(alpha = 0.96f)) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = LgColors.Turquoise)
                            }
                            Text(
                                text = "EXCHANGE PRICE SUMMARY",
                                style = MaterialTheme.typography.titleMedium,
                                color = LgColors.GoldBright,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = onRefresh, enabled = !isRefreshing) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = LgColors.Turquoise)
                        }
                    }
                    HorizontalDivider(color = LgColors.Gold.copy(alpha = 0.45f))
                }
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    PriceSummaryDashboardCard(
                        rows = rows,
                        configuredExchangeIds = configuredExchangeIds,
                        selectedExchangeFilter = selectedExchangeFilter,
                        isRefreshing = isRefreshing,
                        lastUpdatedMs = lastUpdatedMs,
                        errorMessage = errorMessage,
                        onSelectExchangeFilter = onSelectExchangeFilter,
                        onRefresh = onRefresh,
                        onOpenExchangeConfig = onOpenExchangeConfig,
                        onSelectPair = onSelectPair
                    )
                }
            }
        }
    }
}
