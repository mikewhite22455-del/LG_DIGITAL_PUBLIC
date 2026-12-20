package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.remote.MiningPayoutMoverRow
import com.example.domain.engine.AsicMinerValueRanker
import com.example.domain.engine.NiceHashProfitLabEngine
import com.example.domain.engine.PoolProfitCompareEngine
import com.example.domain.models.BaseFiatCurrency
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.theme.NiceHashColors
import com.example.ui.theme.NiceHashFontFamily
import com.example.viewmodel.DailyPayoutMoversUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class PayoutBoardView(val label: String) {
    MOVERS("Payout Movers"),
    TOP_ASICS("Top ASIC Miners")
}

private enum class MoverSortMode(val label: String) {
    BIGGEST_BEST("Biggest & Best"),
    GAINERS("Top Gainers"),
    LOSERS("Top Losers"),
    HIGHEST_PAYOUT("Highest Payout")
}

/**
 * Real-time Daily Mining Payout Estimator (Top Gainers & Top Losers by Algorithm & Pool)
 * paired with a live ASICMinerValue-style Top Daily Earning Machines leaderboard in CAD/USD.
 */
@Composable
fun DailyPayoutMoversSection(
    state: DailyPayoutMoversUiState,
    selectedFiat: BaseFiatCurrency,
    usdToCadRate: Double,
    onRefresh: () -> Unit,
    onToggleAutoRefresh: (Boolean) -> Unit,
    initialView: PayoutBoardView = PayoutBoardView.MOVERS,
    onAddAsicToFleet: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val fx = if (selectedFiat == BaseFiatCurrency.CAD) usdToCadRate.takeIf { it in 0.8..2.5 } ?: 1.38 else 1.0
    var activeView by remember(initialView) { mutableStateOf(initialView) }
    var kwhUsd by remember { mutableDoubleStateOf(0.08) }
    var moverSort by remember { mutableStateOf(MoverSortMode.BIGGEST_BEST) }
    var selectedPool by remember { mutableStateOf("All") }
    var rigScale by remember { mutableDoubleStateOf(1.0) }
    var expandedRowId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (state.rows.isEmpty() && !state.isLoading) {
            onRefresh()
        }
        if (state.autoRefreshEnabled) {
            onToggleAutoRefresh(true)
        }
    }

    val pools = remember(state.rows) {
        val rankedPools = state.rows
            .groupBy { it.poolName }
            .entries
            .sortedBy { (_, list) -> list.minOfOrNull { it.poolTier } ?: 99 }
            .map { it.key }
        listOf("All") + rankedPools
    }

    val filteredMovers = remember(state.rows, moverSort, selectedPool) {
        val base = if (selectedPool == "All") {
            state.rows
        } else {
            state.rows.filter { it.poolName.equals(selectedPool, ignoreCase = true) }
        }
        when (moverSort) {
            MoverSortMode.BIGGEST_BEST -> base.sortedWith(
                compareBy<MiningPayoutMoverRow> { it.poolTier }
                    .thenByDescending { it.dailyNetAfterFeeUsd }
            )
            MoverSortMode.GAINERS -> base.sortedByDescending { it.change24hPct }
            MoverSortMode.LOSERS -> base.sortedBy { it.change24hPct }
            MoverSortMode.HIGHEST_PAYOUT -> base.sortedByDescending { it.dailyNetAfterFeeUsd }
        }
    }

    val topGainer = remember(state.rows) { state.rows.maxByOrNull { it.change24hPct } }
    val topLoser = remember(state.rows) { state.rows.minByOrNull { it.change24hPct } }

    val rankedMachines = remember(state.rows, kwhUsd) {
        AsicMinerValueRanker.rankMachines(state.rows, kwhUsd = kwhUsd)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("daily_payout_movers_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // LIVE CONTROL HEADER
        NiceHashBrandedCard(highlightBorder = true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (state.autoRefreshEnabled) NiceHashColors.ProfitTeal else NiceHashColors.Yellow)
                        )
                        Text(
                            text = if (state.autoRefreshEnabled) "REAL-TIME LIVE FEED (30s)" else "LIVE FEED · MANUAL",
                            fontFamily = DmMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = NiceHashColors.ProfitTeal
                        )
                    }
                    Text(
                        text = "Daily Payout Movers & Top ASICs",
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        color = NiceHashColors.InkWhite
                    )
                    val stamp = if (state.fetchedAtMs > 0L) {
                        val t = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(state.fetchedAtMs))
                        "${state.liveSourcesLabel} · $t · ${selectedFiat.code}"
                    } else {
                        "Fetching NiceHash API v2 + ViaBTC live pool payouts..."
                    }
                    Text(
                        text = stamp,
                        fontFamily = DmMonoFontFamily,
                        fontSize = 10.sp,
                        color = NiceHashColors.InkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = onRefresh,
                    enabled = !state.isLoading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NiceHashColors.Yellow,
                        contentColor = NiceHashColors.Charcoal
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 42.dp)
                        .testTag("payout_movers_refresh_button")
                ) {
                    if (state.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = NiceHashColors.Charcoal
                        )
                    } else {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh payouts", modifier = Modifier.size(15.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (state.isLoading) "Sync" else "Live",
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.5.sp
                    )
                }
            }

            // Primary Switch: Payout Movers (Algos & Pools) vs Top ASIC Miners (ASICMinerValue)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PayoutBoardView.entries.forEach { view ->
                    val isSel = activeView == view
                    FilterChip(
                        selected = isSel,
                        onClick = { activeView = view },
                        leadingIcon = {
                            Icon(
                                imageVector = if (view == PayoutBoardView.MOVERS) Icons.AutoMirrored.Filled.TrendingUp else Icons.Filled.Memory,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = {
                            Text(
                                text = view.label,
                                fontFamily = NiceHashFontFamily,
                                fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NiceHashColors.Yellow,
                            selectedLabelColor = NiceHashColors.Charcoal,
                            selectedLeadingIconColor = NiceHashColors.Charcoal,
                            containerColor = NiceHashColors.CardElevated,
                            labelColor = NiceHashColors.InkWhite,
                            iconColor = NiceHashColors.Yellow
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("payout_board_view_${view.name.lowercase(Locale.US)}")
                    )
                }
            }

            // Shared Power Rate ($/kWh) & Auto-Refresh Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Power:",
                    fontFamily = DmMonoFontFamily,
                    fontSize = 10.5.sp,
                    color = NiceHashColors.InkMuted
                )
                listOf(0.00, 0.06, 0.08, 0.10, 0.12, 0.15).forEach { rate ->
                    val isSel = kotlin.math.abs(kwhUsd - rate) < 0.005
                    FilterChip(
                        selected = isSel,
                        onClick = { kwhUsd = rate },
                        label = {
                            Text(
                                text = if (rate == 0.0) "Gross" else "$${"%.2f".format(Locale.US, rate)}/kWh",
                                fontFamily = DmMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NiceHashColors.ProfitTeal.copy(alpha = 0.24f),
                            selectedLabelColor = NiceHashColors.ProfitTeal,
                            containerColor = NiceHashColors.CardElevated,
                            labelColor = NiceHashColors.InkSecondary
                        ),
                        modifier = Modifier.testTag("payout_power_rate_${(rate * 100).toInt()}")
                    )
                }
                FilterChip(
                    selected = state.autoRefreshEnabled,
                    onClick = { onToggleAutoRefresh(!state.autoRefreshEnabled) },
                    label = {
                        Text(
                            text = if (state.autoRefreshEnabled) "Auto 30s ON" else "Auto OFF",
                            fontFamily = DmMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NiceHashColors.Yellow.copy(alpha = 0.22f),
                        selectedLabelColor = NiceHashColors.Yellow,
                        containerColor = NiceHashColors.CardElevated,
                        labelColor = NiceHashColors.InkMuted
                    ),
                    modifier = Modifier.testTag("payout_auto_refresh_chip")
                )
            }

            state.error?.let { err ->
                Text(
                    text = err,
                    fontFamily = DmMonoFontFamily,
                    fontSize = 11.sp,
                    color = NiceHashColors.LossRed
                )
            }
        }

        if (activeView == PayoutBoardView.TOP_ASICS) {
            TopAsicMinersLeaderboard(
                machines = rankedMachines,
                isLoading = state.isLoading,
                selectedFiat = selectedFiat,
                fx = fx,
                kwhUsd = kwhUsd,
                onAddToFleet = onAddAsicToFleet
            )
        } else {
            // HERO TOP GAINER & TOP LOSER SPOTLIGHT CARDS
            if (topGainer != null && topLoser != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MoverSpotlightTile(
                        title = "TOP GAINER (24H)",
                        row = topGainer,
                        selectedFiat = selectedFiat,
                        fx = fx,
                        isGainer = true,
                        modifier = Modifier.weight(1f)
                    )
                    MoverSpotlightTile(
                        title = "TOP LOSER (24H)",
                        row = topLoser,
                        selectedFiat = selectedFiat,
                        fx = fx,
                        isGainer = false,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // SORT TABS (BIGGEST & BEST / TOP GAINERS / TOP LOSERS / HIGHEST PAYOUT) + POOL & SCALE FILTERS
            NiceHashBrandedCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MoverSortMode.entries.forEach { mode ->
                        val isSel = moverSort == mode
                        FilterChip(
                            selected = isSel,
                            onClick = { moverSort = mode },
                            label = {
                                Text(
                                    text = mode.label,
                                    fontFamily = NiceHashFontFamily,
                                    fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = when (mode) {
                                    MoverSortMode.BIGGEST_BEST -> NiceHashColors.Yellow
                                    MoverSortMode.GAINERS -> NiceHashColors.ProfitTeal
                                    MoverSortMode.LOSERS -> NiceHashColors.LossRed
                                    MoverSortMode.HIGHEST_PAYOUT -> NiceHashColors.Yellow
                                },
                                selectedLabelColor = NiceHashColors.Charcoal,
                                containerColor = NiceHashColors.CardElevated,
                                labelColor = NiceHashColors.InkWhite
                            ),
                            modifier = Modifier.testTag("mover_sort_${mode.name.lowercase(Locale.US)}")
                        )
                    }
                }

                // Pool Filter Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    pools.forEach { pool ->
                        val isSel = selectedPool == pool
                        val resolvedPool = PartnerBrand.resolve(pool)
                        FilterChip(
                            selected = isSel,
                            onClick = { selectedPool = pool },
                            leadingIcon = if (resolvedPool != null) {
                                { PartnerBrandLogo(brand = resolvedPool, size = 16.dp) }
                            } else {
                                null
                            },
                            label = {
                                if (resolvedPool != null) {
                                    Text(
                                        text = officialBrandLettering(pool, fontSize = 11.sp),
                                        maxLines = 1
                                    )
                                } else {
                                    Text(
                                        text = pool,
                                        fontFamily = NiceHashFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                }
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NiceHashColors.Yellow.copy(alpha = 0.24f),
                                selectedLabelColor = NiceHashColors.Yellow,
                                containerColor = NiceHashColors.CardElevated,
                                labelColor = NiceHashColors.InkSecondary
                            )
                        )
                    }
                }

                // Rig Scale Multiplier Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Scale:",
                        fontFamily = DmMonoFontFamily,
                        fontSize = 10.5.sp,
                        color = NiceHashColors.InkMuted
                    )
                    listOf(0.5, 1.0, 2.0, 5.0, 10.0).forEach { mult ->
                        val isSel = kotlin.math.abs(rigScale - mult) < 0.01
                        FilterChip(
                            selected = isSel,
                            onClick = { rigScale = mult },
                            label = {
                                Text(
                                    text = if (mult == 1.0) "1× Rig" else "${if (mult % 1.0 == 0.0) mult.toInt() else mult}×",
                                    fontFamily = DmMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.5.sp
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NiceHashColors.Yellow,
                                selectedLabelColor = NiceHashColors.Charcoal,
                                containerColor = NiceHashColors.CardElevated,
                                labelColor = NiceHashColors.InkSecondary
                            )
                        )
                    }
                }

                if (filteredMovers.isEmpty()) {
                    Text(
                        text = if (state.isLoading) "Loading live algorithm & pool payout movers..."
                        else "No live payout rows yet. Tap Live to sync NiceHash & ViaBTC feeds.",
                        fontFamily = NiceHashFontFamily,
                        fontSize = 12.sp,
                        color = NiceHashColors.InkMuted
                    )
                } else {
                    filteredMovers.take(20).forEachIndexed { idx, row ->
                        PayoutMoverCard(
                            rank = idx + 1,
                            row = row,
                            selectedFiat = selectedFiat,
                            fx = fx,
                            rigScale = rigScale,
                            kwhUsd = kwhUsd,
                            expanded = expandedRowId == row.id,
                            onToggleExpand = {
                                expandedRowId = if (expandedRowId == row.id) null else row.id
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MoverSpotlightTile(
    title: String,
    row: MiningPayoutMoverRow,
    selectedFiat: BaseFiatCurrency,
    fx: Double,
    isGainer: Boolean,
    modifier: Modifier = Modifier
) {
    val accent = if (isGainer) NiceHashColors.ProfitTeal else NiceHashColors.LossRed
    val dailyFiat = row.dailyNetAfterFeeUsd * fx
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(NiceHashColors.CardDark)
            .border(1.2.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
            .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (isGainer) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = title,
                fontFamily = DmMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.5.sp,
                color = accent,
                maxLines = 1
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            NiceHashCoinLogoBadge(symbol = row.coinSymbol, size = 24.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = row.algorithmTitle,
                    fontFamily = NiceHashFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.sp,
                    color = NiceHashColors.InkWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                PartnerBrandWordmark(
                    name = row.poolName,
                    logoSize = 14.dp,
                    fontSize = 10.sp
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${NiceHashProfitLabEngine.formatFiatAmount(dailyFiat, selectedFiat)}/d",
                fontFamily = DmMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = NiceHashColors.Yellow
            )
            Text(
                text = String.format(Locale.US, "%+.1f%%", row.change24hPct),
                fontFamily = DmMonoFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 11.5.sp,
                color = accent
            )
        }
    }
}

@Composable
private fun PayoutMoverCard(
    rank: Int,
    row: MiningPayoutMoverRow,
    selectedFiat: BaseFiatCurrency,
    fx: Double,
    rigScale: Double,
    kwhUsd: Double,
    expanded: Boolean,
    onToggleExpand: () -> Unit
) {
    val isUp = row.change24hPct >= 0.0
    val deltaColor = if (isUp) NiceHashColors.ProfitTeal else NiceHashColors.LossRed
    val scaledNetAfterFeeUsd = row.dailyNetAfterFeeUsd * rigScale
    val powerUsd = PoolProfitCompareEngine.powerCostUsdPerDay((row.benchmarkWatts * rigScale).toInt(), kwhUsd)
    val displayUsd = if (kwhUsd > 0.0) scaledNetAfterFeeUsd - powerUsd else scaledNetAfterFeeUsd
    val displayFiat = displayUsd * fx

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(NiceHashColors.CardElevated)
            .border(
                width = 1.dp,
                color = if (expanded) NiceHashColors.Yellow.copy(alpha = 0.7f) else NiceHashColors.BorderHairline,
                shape = RoundedCornerShape(13.dp)
            )
            .clickable { onToggleExpand() }
            .padding(10.dp)
            .testTag("payout_mover_row_${row.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "#$rank",
                fontFamily = DmMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp,
                color = NiceHashColors.Yellow,
                modifier = Modifier.width(24.dp)
            )
            NiceHashCoinLogoBadge(symbol = row.coinSymbol, size = 30.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = row.algorithmTitle,
                    fontFamily = NiceHashFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.5.sp,
                    color = NiceHashColors.InkWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(NiceHashColors.Yellow.copy(alpha = 0.14f))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        PartnerBrandWordmark(
                            name = row.poolName,
                            logoSize = 14.dp,
                            fontSize = 9.5.sp
                        )
                    }
                    Text(
                        text = row.benchmarkLabel,
                        fontFamily = DmMonoFontFamily,
                        fontSize = 9.5.sp,
                        color = NiceHashColors.InkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Mini Sparkline
            MiniPayoutSparkline(
                points = row.historyUsd,
                lineColor = deltaColor,
                modifier = Modifier
                    .width(44.dp)
                    .height(22.dp)
            )

            // Daily Payout + 24h % Badge
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${NiceHashProfitLabEngine.formatFiatAmount(displayFiat, selectedFiat, signed = kwhUsd > 0.0)}/d",
                    fontFamily = DmMonoFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.5.sp,
                    color = if (displayUsd >= 0.0) NiceHashColors.InkWhite else NiceHashColors.LossRed
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(deltaColor.copy(alpha = 0.18f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = String.format(Locale.US, "%+.1f%%", row.change24hPct),
                        fontFamily = DmMonoFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 10.sp,
                        color = deltaColor
                    )
                }
            }
        }

        if (expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(NiceHashColors.Charcoal)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "30d Est: ${NiceHashProfitLabEngine.formatFiatAmount(displayFiat * 30.0, selectedFiat, signed = kwhUsd > 0.0)}",
                        fontFamily = DmMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = NiceHashColors.ProfitTeal
                    )
                    Text(
                        text = "365d Est: ${NiceHashProfitLabEngine.formatFiatAmount(displayFiat * 365.0, selectedFiat, signed = kwhUsd > 0.0)}",
                        fontFamily = DmMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = NiceHashColors.YellowBright
                    )
                }
                Text(
                    text = "Gross ${NiceHashProfitLabEngine.formatFiatAmount(row.dailyGrossUsd * rigScale * fx, selectedFiat)}/d · Fee ${"%.1f".format(Locale.US, row.poolFeePct)}% · Power -${NiceHashProfitLabEngine.formatFiatAmount(powerUsd * fx, selectedFiat)}/d · ${row.activeRigsOrHashLabel}",
                    fontFamily = DmMonoFontFamily,
                    fontSize = 10.sp,
                    color = NiceHashColors.InkSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${row.sourceLabel} · ${NiceHashProfitLabEngine.formatBtcSub(row.dailyNetBtc * rigScale)}/d",
                        fontFamily = DmMonoFontFamily,
                        fontSize = 10.sp,
                        color = NiceHashColors.InkMuted
                    )
                    NiceHashBrandedLinkButton(
                        text = "Open ${row.poolName}",
                        url = row.poolUrl,
                        filled = row.poolName.equals("NiceHash", ignoreCase = true),
                        compact = true
                    )
                }
            }
        }
    }
}

@Composable
fun MiniPayoutSparkline(
    points: List<Double>,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (points.size < 2) return@Canvas
        val minV = points.minOrNull() ?: 0.0
        val maxV = points.maxOrNull() ?: 1.0
        val span = (maxV - minV).takeIf { it > 1e-9 } ?: 1.0
        val path = Path()
        points.forEachIndexed { idx, v ->
            val x = (idx.toFloat() / (points.size - 1).toFloat()) * size.width
            val norm = ((v - minV) / span).toFloat().coerceIn(0f, 1f)
            val y = size.height - (norm * (size.height - 4f)) - 2f
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        val lastX = size.width
        val lastNorm = ((points.last() - minV) / span).toFloat().coerceIn(0f, 1f)
        val lastY = size.height - (lastNorm * (size.height - 4f)) - 2f
        drawCircle(color = lineColor, radius = 2.5.dp.toPx(), center = Offset(lastX, lastY))
    }
}
