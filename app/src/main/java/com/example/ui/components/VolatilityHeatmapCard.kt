package com.example.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.core.Formatters
import com.example.ui.theme.LgColors
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class VolatilityHeatmapDay(
    val dateIso: String,
    val shortDateLabel: String,
    val fullDateLabel: String,
    val totalValueUsd: Double,
    val dailyReturnPct: Double,
    val dailyStdDevPct: Double,
    val score: Int,
    val level: Int,
    val tierLabel: String,
    val tradesCount: Int,
    val isToday: Boolean
)

data class VolatilityHeatmapSummary(
    val days: List<VolatilityHeatmapDay>,
    val peakDay: VolatilityHeatmapDay?,
    val avgStdDevPct: Double,
    val highRiskDays: Int
)

/**
 * Computes a 30-day Volatility Heatmap by calculating a trailing rolling sample
 * standard deviation of daily portfolio returns for each of the last 30 days.
 */
fun buildPortfolioVolatilityHeatmap(
    points: List<PortfolioValuePoint>,
    rollingWindow: Int = 5
): VolatilityHeatmapSummary {
    if (points.isEmpty()) {
        return VolatilityHeatmapSummary(emptyList(), null, 0.0, 0)
    }
    val win = rollingWindow.coerceIn(2, 14)
    val returns = points.mapIndexed { idx, pt ->
        val prev = when {
            pt.previousValueUsd > 0.0 -> pt.previousValueUsd
            idx > 0 && points[idx - 1].totalValueUsd > 0.0 -> points[idx - 1].totalValueUsd
            else -> 0.0
        }
        if (prev > 0.0 && pt.totalValueUsd.isFinite()) (pt.totalValueUsd - prev) / prev else 0.0
    }

    val allDays = points.mapIndexed { idx, pt ->
        val start = (idx - win + 1).coerceAtLeast(0)
        val slice = returns.subList(start, idx + 1)
        val stdDev = when {
            slice.size >= 2 -> {
                val mean = slice.sum() / slice.size.toDouble()
                val sumSq = slice.sumOf { r ->
                    val d = r - mean
                    d * d
                }
                sqrt(sumSq / (slice.size - 1).toDouble())
            }
            slice.size == 1 -> abs(slice[0])
            else -> 0.0
        }

        val dailyStdPct = stdDev * 100.0
        val dailyRetPct = returns[idx] * 100.0
        val score = (dailyStdPct * 20.0).roundToInt().coerceIn(0, 100)
        val (level, tier) = when {
            dailyStdPct < 0.01 -> 0 to "FLAT"
            score < 25 -> 1 to "LOW"
            score < 55 -> 2 to "MODERATE"
            score < 80 -> 3 to "ELEVATED"
            else -> 4 to "HIGH"
        }

        VolatilityHeatmapDay(
            dateIso = pt.dateIso,
            shortDateLabel = pt.shortDateLabel,
            fullDateLabel = pt.fullDateLabel,
            totalValueUsd = pt.totalValueUsd,
            dailyReturnPct = dailyRetPct,
            dailyStdDevPct = dailyStdPct,
            score = score,
            level = level,
            tierLabel = tier,
            tradesCount = pt.tradesCount,
            isToday = pt.isToday
        )
    }

    val last30 = allDays.takeLast(30)
    val peak = last30.maxByOrNull { it.dailyStdDevPct }
    val avg = if (last30.isNotEmpty()) last30.sumOf { it.dailyStdDevPct } / last30.size.toDouble() else 0.0
    val highRisk = last30.count { it.level >= 3 }
    return VolatilityHeatmapSummary(
        days = last30,
        peakDay = peak,
        avgStdDevPct = avg,
        highRiskDays = highRisk
    )
}

private fun heatmapToneColor(level: Int): Color = when (level) {
    4 -> LgColors.Crimson
    3 -> LgColors.AmberWarn
    2 -> LgColors.GoldBright
    1 -> LgColors.Turquoise
    else -> LgColors.BorderHairline
}

@Composable
fun VolatilityHeatmapCard(
    summary: VolatilityHeatmapSummary,
    modifier: Modifier = Modifier
) {
    if (summary.days.isEmpty()) return

    var selectedIso by remember(summary.days) { mutableStateOf<String?>(null) }
    val activeDay = remember(summary, selectedIso) {
        summary.days.firstOrNull { it.dateIso == selectedIso }
            ?: summary.peakDay?.takeIf { it.dailyStdDevPct > 0.0 }
            ?: summary.days.last()
    }
    val activeColor = heatmapToneColor(activeDay.level)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(LgColors.ElevatedSlate.copy(alpha = 0.5f))
            .border(1.dp, LgColors.BorderHairline.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 9.dp)
            .testTag("volatility_heatmap_card"),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        // Header + Peak Risk Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "VOLATILITY HEATMAP (30D σ)",
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.GoldBright,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Avg σ ${"%.2f".format(summary.avgStdDevPct)}% · ${summary.highRiskDays}/${summary.days.size} high-risk days",
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.InkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            summary.peakDay?.let { peak ->
                StatusPill(
                    text = "PEAK ${"%.2f".format(peak.dailyStdDevPct)}%",
                    color = heatmapToneColor(peak.level)
                )
            }
        }

        // 5-Row x 6-Column 30-Day Heatmap Grid
        val rows = remember(summary.days) { summary.days.chunked(6) }
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            rows.forEachIndexed { rowIdx, rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    rowItems.forEachIndexed { colIdx, day ->
                        val cellIndex = rowIdx * 6 + colIdx
                        val tone = heatmapToneColor(day.level)
                        val isSelected = activeDay.dateIso == day.dateIso
                        val bgAlpha = when (day.level) {
                            4 -> 0.36f
                            3 -> 0.30f
                            2 -> 0.25f
                            1 -> 0.20f
                            else -> 0.28f
                        }
                        val cellBg = if (day.level == 0) {
                            LgColors.ObsidianBg.copy(alpha = 0.72f)
                        } else {
                            tone.copy(alpha = bgAlpha)
                        }
                        val borderCol = when {
                            isSelected -> LgColors.GoldBright
                            day.isToday -> LgColors.Turquoise.copy(alpha = 0.7f)
                            day.level == 0 -> LgColors.BorderHairline.copy(alpha = 0.55f)
                            else -> tone.copy(alpha = 0.65f)
                        }

                        val interactionSource = remember(day.dateIso) { MutableInteractionSource() }
                        val isPressed by interactionSource.collectIsPressedAsState()
                        val tileScale by animateFloatAsState(
                            targetValue = when {
                                isPressed -> 0.94f
                                isSelected -> 1.07f
                                else -> 1f
                            },
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "heatmapTileScale"
                        )
                        val animatedBorderCol by animateColorAsState(
                            targetValue = borderCol,
                            animationSpec = tween(durationMillis = 200),
                            label = "heatmapTileBorder"
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .zIndex(if (isSelected) 1f else 0f)
                                .graphicsLayer {
                                    scaleX = tileScale
                                    scaleY = tileScale
                                }
                                .clip(RoundedCornerShape(7.dp))
                                .background(cellBg)
                                .border(
                                    width = if (isSelected) 1.4.dp else 0.8.dp,
                                    color = animatedBorderCol,
                                    shape = RoundedCornerShape(7.dp)
                                )
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = LocalIndication.current
                                ) {
                                    selectedIso = if (selectedIso == day.dateIso) null else day.dateIso
                                }
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                                .testTag("volatility_heatmap_cell_$cellIndex")
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = day.shortDateLabel.substringAfter(" "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (day.isToday) LgColors.Turquoise else LgColors.InkMuted,
                                        maxLines = 1
                                    )
                                    if (day.tradesCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(LgColors.GoldBright)
                                        )
                                    }
                                }
                                Text(
                                    text = "${"%.1f".format(day.dailyStdDevPct)}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (day.level == 0) LgColors.InkMuted else LgColors.InkPrimary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Clip
                                )
                            }
                        }
                    }
                    // Keep final row aligned if fewer than 6 items
                    repeat((6 - rowItems.size).coerceAtLeast(0)) {
                        Box(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // Selected / Peak Day Risk Inspector Strip with Crossfade transition
        val animatedInspectorBorder by animateColorAsState(
            targetValue = activeColor.copy(alpha = 0.55f),
            animationSpec = tween(durationMillis = 220),
            label = "heatmapInspectorBorder"
        )
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = LgColors.ObsidianBg.copy(alpha = 0.82f),
            border = BorderStroke(1.dp, animatedInspectorBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("volatility_heatmap_inspector")
        ) {
            Crossfade(
                targetState = activeDay,
                animationSpec = tween(durationMillis = 220),
                label = "volatilityHeatmapInspectorCrossfade"
            ) { inspected ->
                val inspectedColor = heatmapToneColor(inspected.level)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${inspected.fullDateLabel} · σ ${"%.2f".format(inspected.dailyStdDevPct)}%/day",
                            style = MaterialTheme.typography.labelSmall,
                            color = LgColors.InkPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val retPrefix = if (inspected.dailyReturnPct > 0.0) "+" else ""
                        Text(
                            text = "Ret $retPrefix${"%.2f".format(inspected.dailyReturnPct)}% · Score ${inspected.score}/100 · ${Formatters.formatCompactUsd(inspected.totalValueUsd)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = LgColors.InkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    StatusPill(
                        text = inspected.tierLabel,
                        color = if (inspected.level == 0) LgColors.Turquoise else inspectedColor
                    )
                }
            }
        }

        // Compact 5-Tier Risk Legend
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                0 to "Flat",
                1 to "Low",
                2 to "Mod",
                3 to "Elev",
                4 to "High"
            ).forEach { (lvl, lbl) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                                if (lvl == 0) LgColors.ObsidianBg else heatmapToneColor(lvl).copy(alpha = 0.78f)
                            )
                            .border(0.6.dp, heatmapToneColor(lvl), RoundedCornerShape(2.dp))
                    )
                    Text(
                        text = lbl,
                        style = MaterialTheme.typography.labelSmall,
                        color = LgColors.InkMuted
                    )
                }
            }
        }
    }
}
