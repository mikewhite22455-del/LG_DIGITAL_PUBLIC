package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.Formatters
import com.example.domain.engine.CorrelationMatrixResult
import com.example.domain.engine.DcaTrailingStopConfig
import com.example.domain.engine.DrawdownRiskSummary
import com.example.domain.engine.PortfolioAnalyticsEngine
import com.example.domain.models.MarketTicker
import com.example.ui.theme.LgColors
import java.util.Locale
import kotlin.math.abs

@Composable
fun DrawdownAndRatiosCard(
    summary: DrawdownRiskSummary,
    modifier: Modifier = Modifier
) {
    val gradeColor = when (summary.riskGrade) {
        "INSTITUTIONAL", "STRONG" -> LgColors.Turquoise
        "BALANCED" -> LgColors.GoldBright
        else -> LgColors.Crimson
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(LgColors.ElevatedSlate.copy(alpha = 0.58f))
            .border(1.dp, LgColors.BorderHairline, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 9.dp)
            .testTag("drawdown_and_ratios_card"),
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
                Icon(
                    imageVector = Icons.Filled.TrendingDown,
                    contentDescription = "Drawdown and Risk Ratios",
                    tint = LgColors.Crimson,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "MAX DRAWDOWN & RISK RATIOS",
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.GoldBright,
                    fontWeight = FontWeight.Bold
                )
            }
            StatusPill(text = summary.riskGrade, color = gradeColor)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            RatioMiniTile(
                label = "MAX DD",
                value = "-${"%.2f".format(Locale.US, summary.maxDrawdownPct)}%",
                accent = if (summary.maxDrawdownPct > 15.0) LgColors.Crimson else LgColors.GoldBright,
                modifier = Modifier.weight(1f).testTag("kpi_max_drawdown")
            )
            RatioMiniTile(
                label = "CURRENT DD",
                value = "-${"%.2f".format(Locale.US, summary.currentDrawdownPct)}%",
                accent = if (summary.currentDrawdownPct > 5.0) LgColors.Crimson else LgColors.Turquoise,
                modifier = Modifier.weight(1f).testTag("kpi_current_drawdown")
            )
            RatioMiniTile(
                label = "SHARPE",
                value = "${"%.2f".format(Locale.US, summary.sharpeRatio)}",
                accent = if (summary.sharpeRatio >= 1.0) LgColors.Turquoise else if (summary.sharpeRatio >= 0.0) LgColors.GoldBright else LgColors.Crimson,
                modifier = Modifier.weight(1f).testTag("kpi_sharpe_ratio")
            )
            RatioMiniTile(
                label = "SORTINO",
                value = "${"%.2f".format(Locale.US, summary.sortinoRatio)}",
                accent = if (summary.sortinoRatio >= 1.2) LgColors.Turquoise else if (summary.sortinoRatio >= 0.0) LgColors.GoldBright else LgColors.Crimson,
                modifier = Modifier.weight(1f).testTag("kpi_sortino_ratio")
            )
        }

        if (summary.points.size >= 2) {
            val maxDepth = summary.maxDrawdownPct.coerceAtLeast(1.0)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(LgColors.ObsidianBg.copy(alpha = 0.65f))
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .testTag("drawdown_area_canvas")
            ) {
                val w = size.width
                val h = size.height
                val linePath = Path()
                val fillPath = Path()
                val count = summary.points.lastIndex.coerceAtLeast(1)

                summary.points.forEachIndexed { idx, pt ->
                    val x = (idx.toFloat() / count) * w
                    val frac = (abs(pt.drawdownPct) / maxDepth).toFloat().coerceIn(0f, 1f)
                    val y = frac * (h - 4f) + 2f
                    if (idx == 0) {
                        linePath.moveTo(x, y)
                        fillPath.moveTo(x, 0f)
                        fillPath.lineTo(x, y)
                    } else {
                        linePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                }
                fillPath.lineTo(w, 0f)
                fillPath.close()

                drawLine(
                    color = LgColors.BorderHairline.copy(alpha = 0.7f),
                    start = Offset(0f, 1f),
                    end = Offset(w, 1f),
                    strokeWidth = 1f
                )
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(LgColors.Crimson.copy(alpha = 0.08f), LgColors.Crimson.copy(alpha = 0.36f))
                    )
                )
                drawPath(
                    path = linePath,
                    color = LgColors.Crimson,
                    style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                )
            }
            Text(
                text = "Peak ${Formatters.formatUsd(summary.peakEquityUsd)} (${summary.peakDateLabel}) · Trough ${summary.troughDateLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = LgColors.InkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RatioMiniTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(LgColors.ObsidianBg.copy(alpha = 0.72f))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = LgColors.InkMuted,
            maxLines = 1
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = accent,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
fun AssetCorrelationHeatmapCard(
    result: CorrelationMatrixResult,
    modifier: Modifier = Modifier
) {
    if (result.symbols.size < 2 || result.matrix.isEmpty()) return
    var selectedPair by remember(result.symbols) { mutableStateOf(result.highestPair) }

    val divColor = when {
        result.diversificationScore >= 60 -> LgColors.Turquoise
        result.diversificationScore >= 35 -> LgColors.GoldBright
        else -> LgColors.Crimson
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(LgColors.ElevatedSlate.copy(alpha = 0.56f))
            .border(1.dp, LgColors.BorderHairline, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 9.dp)
            .testTag("asset_correlation_heatmap_card"),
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
                Icon(
                    imageVector = Icons.Filled.GridOn,
                    contentDescription = "Asset correlation matrix",
                    tint = LgColors.Turquoise,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "ASSET CORRELATION HEATMAP",
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.GoldBright,
                    fontWeight = FontWeight.Bold
                )
            }
            StatusPill(
                text = "DIV ${result.diversificationScore}/100",
                color = divColor
            )
        }

        // Header Row with Coin Logos
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(modifier = Modifier.weight(1.25f))
            result.symbols.forEach { sym ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    CoinAvatar(symbol = sym, size = 16.dp)
                    Text(
                        text = sym.take(4),
                        style = MaterialTheme.typography.labelSmall,
                        color = LgColors.InkSecondary,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }
        }

        // Matrix Rows with Coin Logos
        result.symbols.forEachIndexed { rIdx, rowSym ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1.25f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CoinAvatar(symbol = rowSym, size = 16.dp)
                    Text(
                        text = rowSym.take(4),
                        style = MaterialTheme.typography.labelSmall,
                        color = LgColors.InkSecondary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
                result.symbols.forEachIndexed { cIdx, colSym ->
                    val corr = result.matrix[rIdx][cIdx]
                    val isDiag = rIdx == cIdx
                    val cellColor = when {
                        isDiag -> LgColors.ObsidianBg.copy(alpha = 0.85f)
                        corr >= 0.75 -> LgColors.Crimson.copy(alpha = 0.55f)
                        corr >= 0.45 -> LgColors.GoldBright.copy(alpha = 0.36f)
                        corr >= 0.0 -> LgColors.Turquoise.copy(alpha = 0.24f)
                        else -> Color(0xFF0EA5E9).copy(alpha = 0.45f)
                    }
                    val textColor = when {
                        isDiag -> LgColors.InkMuted
                        corr >= 0.75 -> Color.White
                        else -> LgColors.InkPrimary
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(28.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(cellColor)
                            .clickable(enabled = !isDiag) {
                                selectedPair = Triple(rowSym, colSym, corr)
                            }
                            .testTag("corr_cell_${rowSym}_${colSym}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isDiag) "1.0" else "%.2f".format(Locale.US, corr),
                            style = MaterialTheme.typography.labelSmall,
                            color = textColor,
                            fontWeight = if (!isDiag && corr >= 0.75) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        selectedPair?.let { (a, b, r) ->
            val riskNote = when {
                r >= 0.75 -> "High concentration — $a & $b move strongly together."
                r >= 0.40 -> "Moderate co-movement between $a & $b."
                r >= 0.0 -> "Low correlation — good diversification pair."
                else -> "Inverse movement — strong hedge pair."
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.testTag("corr_selected_pair_note")
            ) {
                CoinAvatar(symbol = a, size = 18.dp)
                CoinAvatar(symbol = b, size = 18.dp)
                Text(
                    text = "$a / $b: ${"%.2f".format(Locale.US, r)} · $riskNote",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (r >= 0.75) LgColors.AmberWarn else LgColors.Turquoise,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun DcaTrailingStopSimulatorCard(
    tickers: List<MarketTicker>,
    initialSymbol: String = "BTC",
    overrideTicker: MarketTicker? = null,
    isLoadingCoinHistory: Boolean = false,
    onSelectDcaSymbol: ((String) -> Unit)? = null,
    onSaveCloudStrategy: ((symbol: String, dcaUsd: Double, cadenceDays: Int, trailPct: Double, tpPct: Double) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val catalog = com.example.core.ExchangeCoinCatalogStore.snapshot
    val allKrakenSymbols = remember(catalog.triExchangeCoins, catalog.coins, tickers) {
        val merged = LinkedHashSet<String>()
        tickers.filter { it.priceUsd > 0.0 }.forEach { merged.add(it.symbol.uppercase()) }
        catalog.allKrakenEnabledSymbols().forEach { merged.add(it) }
        merged.toList()
    }
    val quickCoins = remember(tickers) {
        tickers.filter { it.priceUsd > 0.0 }.take(8)
    }
    var selectedSymbol by remember(initialSymbol) { mutableStateOf(initialSymbol.uppercase()) }
    var dcaAmountUsd by remember { mutableDoubleStateOf(250.0) }
    var cadenceDays by remember { mutableIntStateOf(7) }
    var trailingStopPct by remember { mutableDoubleStateOf(8.0) }
    var takeProfitPct by remember { mutableDoubleStateOf(25.0) }

    val selectedTicker = remember(tickers, overrideTicker, selectedSymbol) {
        when {
            overrideTicker != null && overrideTicker.symbol.equals(selectedSymbol, ignoreCase = true) && overrideTicker.priceUsd > 0.0 ->
                overrideTicker
            else -> tickers.firstOrNull { it.symbol.equals(selectedSymbol, ignoreCase = true) && it.priceUsd > 0.0 }
                ?: overrideTicker?.takeIf { it.priceUsd > 0.0 }
                ?: tickers.firstOrNull { it.priceUsd > 0.0 }
        }
    }

    val simResult = remember(selectedTicker, selectedSymbol, dcaAmountUsd, cadenceDays, trailingStopPct, takeProfitPct) {
        PortfolioAnalyticsEngine.simulateDcaAndTrailingStop(
            ticker = selectedTicker,
            config = DcaTrailingStopConfig(
                symbol = selectedSymbol,
                dcaAmountUsd = dcaAmountUsd,
                cadenceDays = cadenceDays,
                trailingStopPct = trailingStopPct,
                takeProfitPct = takeProfitPct,
                horizonDays = 60
            )
        )
    }

    val beatsBenchmark = simResult.strategyRoiPct >= simResult.buyAndHoldRoiPct
    val annualContribution = (365.0 / cadenceDays.coerceAtLeast(1)) * dcaAmountUsd
    val projectedAnnualRate = (simResult.strategyRoiPct / 100.0).coerceIn(-0.45, 0.85)
    fun projectYears(years: Int): Double {
        var bal = 0.0
        repeat(years) {
            bal = (bal + annualContribution) * (1.0 + projectedAnnualRate * 0.5)
        }
        return bal.coerceAtLeast(0.0)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(LgColors.ElevatedSlate.copy(alpha = 0.56f))
            .border(1.dp, LgColors.Turquoise.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .testTag("dca_trailing_stop_simulator_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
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
                CoinAvatar(symbol = selectedSymbol, size = 26.dp)
                Column {
                    Text(
                        text = "DCA & TRAILING STOP SIMULATOR (60D)",
                        style = MaterialTheme.typography.labelSmall,
                        color = LgColors.GoldBright,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (selectedTicker != null && selectedTicker.symbol.equals(selectedSymbol, ignoreCase = true)) {
                            "$selectedSymbol Spot ${Formatters.formatUsd(selectedTicker.priceUsd)} · Kraken Live"
                        } else {
                            "$selectedSymbol · All ${allKrakenSymbols.size} Kraken Coins Enabled"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = LgColors.InkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (isLoadingCoinHistory) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = LgColors.Turquoise
                )
            } else {
                StatusPill(
                    text = if (beatsBenchmark) "OUTPERFORMS" else "PROTECTIVE",
                    color = if (beatsBenchmark) LgColors.Turquoise else LgColors.GoldBright
                )
            }
        }

        // Full-Kraken searchable coin dropdown selector
        CoinDropdownSelector(
            selectedSymbol = selectedSymbol,
            symbols = allKrakenSymbols,
            onSelectSymbol = { sym ->
                val clean = sym.uppercase()
                selectedSymbol = clean
                onSelectDcaSymbol?.invoke(clean)
            },
            label = "DCA Kraken Asset (${allKrakenSymbols.size} Coins)",
            testTag = "dca_kraken_coin_dropdown",
            showCatalogScope = true
        )

        // Quick-pick chips with coin logos
        if (quickCoins.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(quickCoins, key = { it.symbol }) { coin ->
                    val active = coin.symbol.equals(selectedSymbol, ignoreCase = true)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (active) LgColors.Turquoise.copy(alpha = 0.22f) else LgColors.ObsidianBg.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, if (active) LgColors.Turquoise else LgColors.BorderHairline),
                        modifier = Modifier
                            .clickable {
                                selectedSymbol = coin.symbol.uppercase()
                                onSelectDcaSymbol?.invoke(coin.symbol.uppercase())
                            }
                            .testTag("dca_coin_${coin.symbol}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            CoinAvatar(symbol = coin.symbol, size = 16.dp)
                            Text(
                                text = coin.symbol,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) LgColors.Turquoise else LgColors.InkSecondary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Recurring Cadence selector chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(1 to "Daily", 7 to "Weekly", 14 to "Bi-Weekly", 30 to "Monthly").forEach { (days, lbl) ->
                val active = cadenceDays == days
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (active) LgColors.GoldBright.copy(alpha = 0.18f) else LgColors.ObsidianBg.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, if (active) LgColors.GoldBright else LgColors.BorderHairline),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { cadenceDays = days }
                        .testTag("dca_cadence_${days}d")
                ) {
                    Text(
                        text = lbl,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (active) LgColors.GoldBright else LgColors.InkSecondary,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }
            }
        }

        // Interactive parameter steppers
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ParamStepperChip(
                label = "DCA BUY",
                value = "$${dcaAmountUsd.toInt()}/${cadenceDays}d",
                onMinus = { dcaAmountUsd = (dcaAmountUsd - 50.0).coerceAtLeast(50.0) },
                onPlus = { dcaAmountUsd = (dcaAmountUsd + 50.0).coerceAtMost(2000.0) },
                modifier = Modifier.weight(1f)
            )
            ParamStepperChip(
                label = "TRAIL STOP",
                value = "${"%.0f".format(Locale.US, trailingStopPct)}%",
                onMinus = { trailingStopPct = (trailingStopPct - 2.0).coerceAtLeast(2.0) },
                onPlus = { trailingStopPct = (trailingStopPct + 2.0).coerceAtMost(30.0) },
                modifier = Modifier.weight(1f)
            )
            ParamStepperChip(
                label = "TAKE PROFIT",
                value = "${"%.0f".format(Locale.US, takeProfitPct)}%",
                onMinus = { takeProfitPct = (takeProfitPct - 5.0).coerceAtLeast(5.0) },
                onPlus = { takeProfitPct = (takeProfitPct + 5.0).coerceAtMost(100.0) },
                modifier = Modifier.weight(1f)
            )
        }

        // Simulation KPI results
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            RatioMiniTile(
                label = "DCA+STOP",
                value = "${if (simResult.strategyRoiPct >= 0) "+" else ""}${"%.1f".format(Locale.US, simResult.strategyRoiPct)}%",
                accent = if (simResult.strategyRoiPct >= 0.0) LgColors.Turquoise else LgColors.Crimson,
                modifier = Modifier.weight(1f).testTag("dca_strategy_roi")
            )
            RatioMiniTile(
                label = "PLAIN DCA",
                value = "${if (simResult.buyAndHoldRoiPct >= 0) "+" else ""}${"%.1f".format(Locale.US, simResult.buyAndHoldRoiPct)}%",
                accent = LgColors.GoldBright,
                modifier = Modifier.weight(1f)
            )
            RatioMiniTile(
                label = "STOPS / TP",
                value = "${simResult.trailingStopTriggers} / ${simResult.takeProfitTriggers}",
                accent = LgColors.CyanGlow,
                modifier = Modifier.weight(1f)
            )
            RatioMiniTile(
                label = "MAX DD",
                value = "-${"%.1f".format(Locale.US, simResult.maxDrawdownPct)}%",
                accent = if (simResult.maxDrawdownPct > 12.0) LgColors.Crimson else LgColors.Turquoise,
                modifier = Modifier.weight(1f)
            )
        }

        // Multi-Year DCA Projection Strip (1Y / 3Y / 5Y)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            RatioMiniTile(
                label = "1Y PROJ",
                value = Formatters.formatCompactUsd(projectYears(1)),
                accent = LgColors.Turquoise,
                modifier = Modifier.weight(1f)
            )
            RatioMiniTile(
                label = "3Y PROJ",
                value = Formatters.formatCompactUsd(projectYears(3)),
                accent = LgColors.GoldBright,
                modifier = Modifier.weight(1f)
            )
            RatioMiniTile(
                label = "5Y PROJ",
                value = Formatters.formatCompactUsd(projectYears(5)),
                accent = LgColors.CyanGlow,
                modifier = Modifier.weight(1f)
            )
        }

        Text(
            text = "60D Backtest: Invested ${Formatters.formatUsd(simResult.totalInvestedUsd)} (${simResult.dcaBuysExecuted} buys) → Strategy ${Formatters.formatUsd(simResult.strategyFinalUsd)} vs Plain DCA ${Formatters.formatUsd(simResult.buyAndHoldFinalUsd)}",
            style = MaterialTheme.typography.labelSmall,
            color = LgColors.InkSecondary
        )

        if (onSaveCloudStrategy != null) {
            OutlinedButton(
                onClick = {
                    onSaveCloudStrategy(
                        selectedSymbol,
                        dcaAmountUsd,
                        cadenceDays,
                        trailingStopPct,
                        takeProfitPct
                    )
                },
                border = BorderStroke(1.dp, LgColors.GoldBright.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("dca_save_cloud_rule_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudUpload,
                    contentDescription = "Save DCA rule to cloud",
                    tint = LgColors.GoldBright,
                    modifier = Modifier.size(16.dp).padding(end = 6.dp)
                )
                Text("Save $selectedSymbol DCA Plan to Cloud", color = LgColors.GoldBright)
            }
        }
    }
}

@Composable
private fun ParamStepperChip(
    label: String,
    value: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(LgColors.ObsidianBg.copy(alpha = 0.72f))
            .border(1.dp, LgColors.BorderHairline, RoundedCornerShape(8.dp))
            .padding(horizontal = 6.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = LgColors.InkMuted, maxLines = 1)
        Text(text = value, style = MaterialTheme.typography.labelMedium, color = LgColors.InkPrimary, fontWeight = FontWeight.Bold, maxLines = 1)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "−",
                style = MaterialTheme.typography.labelLarge,
                color = LgColors.GoldBright,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(LgColors.ElevatedSlate)
                    .clickable(onClick = onMinus)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            )
            Text(
                text = "+",
                style = MaterialTheme.typography.labelLarge,
                color = LgColors.Turquoise,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(LgColors.ElevatedSlate)
                    .clickable(onClick = onPlus)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
fun PortfolioExportActionBar(
    onExportCsv: () -> Unit,
    onExportReport: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("portfolio_export_action_bar"),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilledTonalButton(
            onClick = onExportCsv,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = LgColors.Turquoise.copy(alpha = 0.16f),
                contentColor = LgColors.Turquoise
            ),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("export_csv_ledger_button")
        ) {
            Icon(
                imageVector = Icons.Filled.Download,
                contentDescription = "Export CSV ledger",
                modifier = Modifier.size(16.dp).padding(end = 4.dp)
            )
            Text("Export CSV", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        OutlinedButton(
            onClick = onExportReport,
            border = BorderStroke(1.dp, LgColors.GoldBright.copy(alpha = 0.65f)),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("export_pnl_report_button")
        ) {
            Icon(
                imageVector = Icons.Filled.Description,
                contentDescription = "Share P&L and Risk Report",
                tint = LgColors.GoldBright,
                modifier = Modifier.size(16.dp).padding(end = 4.dp)
            )
            Text("P&L Report", color = LgColors.GoldBright, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
