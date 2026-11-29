package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.models.FearGreedIndexData
import com.example.domain.models.FearGreedPoint
import com.example.domain.models.UiState
import com.example.ui.theme.LgColors
import com.example.ui.theme.RussoOneFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

private val ExtremeFearColor = Color(0xFFFF3B5C)
private val FearColor = Color(0xFFFF8C3B)
private val ExtremeGreedColor = Color(0xFF00F5D4)
private val GaugeTrackColor = Color(0xFF0A212B)

private fun fearGreedAccentFor(score: Int): Color = when {
    score < 25 -> ExtremeFearColor
    score < 45 -> FearColor
    score <= 55 -> LgColors.GoldBright
    score < 75 -> LgColors.Turquoise
    else -> ExtremeGreedColor
}

@Composable
fun FearGreedGaugeWidget223(
    fearGreedState: UiState<FearGreedIndexData>,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    CyberFrameCard(title = "CRYPTO FEAR & GREED INDEX", modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LiveAutoFeedBadge("AUTO")
            IconButton(
                onClick = onRefresh,
                modifier = Modifier.size(48.dp).testTag("refresh_fear_greed_button")
            ) {
                if (isRefreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = LgColors.GoldBright,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        Icons.Filled.Refresh,
                        contentDescription = "Refresh Crypto Fear & Greed Index",
                        tint = LgColors.GoldBright
                    )
                }
            }
        }
        when (fearGreedState) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxWidth().height(190.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(color = LgColors.Turquoise)
                        Text(
                            "Fetching live Fear & Greed Index...",
                            color = LgColors.InkSecondary,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
            is UiState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(LgColors.ElevatedSlate.copy(alpha = 0.7f))
                        .border(1.dp, LgColors.Crimson.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        fearGreedState.message,
                        color = LgColors.Crimson,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    GoldMetallicButton(
                        text = "Retry Live Feed",
                        onClick = onRefresh,
                        modifier = Modifier.fillMaxWidth().testTag("retry_fear_greed_button")
                    )
                }
            }
            is UiState.Success -> FearGreedLoadedContent(fearGreedState.data)
        }
    }
}

@Composable
private fun FearGreedLoadedContent(data: FearGreedIndexData) {
    val accent = fearGreedAccentFor(data.liveValue)
    val needleScore by animateFloatAsState(
        targetValue = data.liveValue.toFloat().coerceIn(0f, 100f),
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 200f),
        label = "fear_greed_needle_score"
    )
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(178.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            LgColors.ObsidianBg.copy(alpha = 0.94f),
                            LgColors.PanelSlate.copy(alpha = 0.85f)
                        )
                    )
                )
                .border(1.dp, LgColors.Gold.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(bottom = 18.dp)) {
                drawFearGreedGauge(accent, needleScore)
            }
            Row(
                modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text("0 FEAR", color = ExtremeFearColor, style = MaterialTheme.typography.labelSmall)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = data.liveValue.toString(),
                        color = accent,
                        fontFamily = RussoOneFontFamily,
                        fontSize = 34.sp,
                        modifier = Modifier.testTag("fear_greed_score_value")
                    )
                    StatusPill(data.liveClassification.uppercase(Locale.ROOT), accent)
                }
                Text("100 GREED", color = ExtremeGreedColor, style = MaterialTheme.typography.labelSmall)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            val adj = data.liveMomentumAdjustment
            val indexBase = when {
                adj > 0 -> "${data.apiValue} (+$adj live)"
                adj < 0 -> "${data.apiValue} ($adj live)"
                else -> "${data.apiValue} · ${data.apiClassification}"
            }
            MetricTile("Index Base", indexBase, LgColors.GoldBright, Modifier.weight(1.2f))
            val yesterday = data.yesterdayValue
            MetricTile(
                "Yesterday",
                yesterday?.let { "$it (${signed(data.liveValue - it)})" } ?: "--",
                yesterday?.let { fearGreedAccentFor(it) } ?: LgColors.InkMuted,
                Modifier.weight(1f)
            )
            val lastWeek = data.lastWeekValue
            MetricTile(
                "7D Ago",
                lastWeek?.let { "$it (${signed(data.liveValue - it)})" } ?: "--",
                lastWeek?.let { fearGreedAccentFor(it) } ?: LgColors.InkMuted,
                Modifier.weight(1f)
            )
        }

        if (data.history7d.size >= 2) {
            FearGreed7DayStrip(data.history7d)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Source: ${data.source}",
                style = MaterialTheme.typography.labelSmall,
                color = LgColors.InkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "Updated ${SimpleDateFormat("HH:mm", Locale.US).format(Date(data.updatedAtMs))}",
                style = MaterialTheme.typography.labelSmall,
                color = LgColors.Turquoise
            )
        }
    }
}

private fun signed(delta: Int): String = if (delta >= 0) "+$delta" else "$delta"

private fun DrawScope.drawFearGreedGauge(accent: Color, needleScore: Float) {
    val radius = minOf(size.width * 0.86f, size.height * 1.66f) / 2f
    val cx = size.width / 2f
    val cy = size.height - 8f
    val topLeft = Offset(cx - radius, cy - radius)
    val arcSize = Size(radius * 2f, radius * 2f)
    val glowCenter = Offset(cx, cy - 0.25f * radius)
    val glowRadius = 0.95f * radius

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(accent.copy(alpha = 0.22f), Color.Transparent),
            center = glowCenter,
            radius = glowRadius
        ),
        radius = glowRadius,
        center = glowCenter
    )
    drawArc(
        color = GaugeTrackColor,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(width = 28f, cap = StrokeCap.Round)
    )
    val segments = listOf(
        Triple(180f, 41.5f, ExtremeFearColor),
        Triple(224f, 34f, FearColor),
        Triple(260.5f, 19f, LgColors.GoldBright),
        Triple(282f, 33.5f, LgColors.Turquoise),
        Triple(318f, 42f, ExtremeGreedColor)
    )
    for ((start, sweep, color) in segments) {
        drawArc(
            color = color.copy(alpha = 0.22f),
            startAngle = start,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = 30f, cap = StrokeCap.Butt)
        )
        drawArc(
            color = color,
            startAngle = start,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = 22f, cap = StrokeCap.Butt)
        )
    }
    for (i in 0..20) {
        val angle = Math.toRadians((i / 20.0) * 180.0 + 180.0)
        val major = i % 5 == 0
        val outer = (radius - 15.84f).toDouble()
        val inner = outer - if (major) 14.0 else 7.0
        val tickColor = if (major) LgColors.GoldBright.copy(alpha = 0.85f) else LgColors.InkMuted.copy(alpha = 0.45f)
        drawLine(
            color = tickColor,
            start = Offset(cx + (cos(angle) * outer).toFloat(), cy + (outer * sin(angle)).toFloat()),
            end = Offset(cx + (cos(angle) * inner).toFloat(), cy + (inner * sin(angle)).toFloat()),
            strokeWidth = if (major) 2.6f else 1.4f,
            cap = StrokeCap.Round
        )
    }
    val needleAngle = Math.toRadians((needleScore / 100.0) * 180.0 + 180.0)
    val needleLen = (radius - 9.9f).toDouble()
    val tip = Offset(cx + (cos(needleAngle) * needleLen).toFloat(), cy + (needleLen * sin(needleAngle)).toFloat())
    val hub = Offset(cx, cy)
    drawLine(accent.copy(alpha = 0.42f), hub, tip, strokeWidth = 10f, cap = StrokeCap.Round)
    drawLine(
        brush = Brush.linearGradient(
            colors = listOf(LgColors.GoldDark, LgColors.GoldBright, Color.White),
            start = hub,
            end = tip
        ),
        start = hub,
        end = tip,
        strokeWidth = 5f,
        cap = StrokeCap.Round
    )
    drawCircle(accent, radius = 6.5f, center = tip)
    drawCircle(LgColors.GoldBright, radius = 12f, center = hub)
    drawCircle(LgColors.ObsidianBg, radius = 5.5f, center = hub)
}

@Composable
private fun FearGreed7DayStrip(points: List<FearGreedPoint>) {
    val dayFormat = SimpleDateFormat("EEE", Locale.US)
    val shown = points.takeLast(7)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(LgColors.ElevatedSlate.copy(alpha = 0.62f))
            .border(1.dp, LgColors.BorderHairline.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            "7-DAY FEAR & GREED TREND",
            color = LgColors.Gold,
            style = MaterialTheme.typography.labelSmall
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            shown.forEachIndexed { index, point ->
                val accent = fearGreedAccentFor(point.value)
                val isNow = index == shown.lastIndex
                val barShape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        point.value.toString(),
                        color = if (isNow) LgColors.GoldBright else accent,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(((point.value / 100f) * 32f + 12f).dp)
                            .clip(barShape)
                            .background(
                                Brush.verticalGradient(listOf(accent, accent.copy(alpha = 0.35f)))
                            )
                            .border(
                                if (isNow) 1.2.dp else 0.5.dp,
                                if (isNow) LgColors.GoldBright else accent.copy(alpha = 0.6f),
                                barShape
                            )
                    )
                    Text(
                        if (isNow) "NOW" else dayFormat.format(Date(point.timestampSec * 1000)).uppercase(Locale.ROOT),
                        color = if (isNow) LgColors.Turquoise else LgColors.InkMuted,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
