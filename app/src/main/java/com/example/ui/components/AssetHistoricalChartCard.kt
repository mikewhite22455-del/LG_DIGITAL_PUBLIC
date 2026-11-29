package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.Formatters
import com.example.domain.models.HistoryWindow
import com.example.domain.models.MarketTicker
import com.example.domain.models.PriceHistoryPoint
import com.example.domain.models.UiState
import com.example.ui.theme.LgColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun hpTimeShort(epochMillis: Long): String =
    SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(epochMillis))

private fun hpHourMinute(epochMillis: Long): String =
    SimpleDateFormat("HH:mm", Locale.US).format(Date(epochMillis))

private fun hpPointTime(window: HistoryWindow, epochSec: Long): String {
    val ms = epochSec * 1000
    return if (window == HistoryWindow.D7) hpTimeShort(ms) else hpHourMinute(ms)
}

/**
 * Faithful port of the 2.2.3 "HISTORICAL PERFORMANCE · SYMBOL" card (AssetHistoricalViewKt).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssetHistoricalChartCard(
    symbol: String,
    ticker: MarketTicker?,
    selectedWindow: HistoryWindow,
    historyState: UiState<List<PriceHistoryPoint>>,
    quickSymbols: List<String>,
    onSelectSymbol: (String) -> Unit,
    onSelectWindow: (HistoryWindow) -> Unit,
    onRetry: () -> Unit,
    onOpenInTrade: ((String) -> Unit)? = null,
    showAssetSelector: Boolean = true,
    modifier: Modifier = Modifier
) {
    val points = (historyState as? UiState.Success)?.data.orEmpty()
    var inspectedIndex by remember(symbol, points, selectedWindow) { mutableStateOf<Int?>(null) }
    val firstPrice = points.firstOrNull()?.priceUsd
    val inspectedPoint = inspectedIndex?.let { points.getOrNull(it) } ?: points.lastOrNull()
    val displayPrice = inspectedPoint?.priceUsd ?: (ticker?.priceUsd ?: 0.0)
    val changePct = if (firstPrice != null && firstPrice > 0.0 && inspectedPoint != null) {
        ((inspectedPoint.priceUsd - firstPrice) / firstPrice) * 100.0
    } else {
        ticker?.change24hPct ?: 0.0
    }
    val changeColor = if (changePct >= 0.0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    val dropdownSymbols = remember(symbol, quickSymbols) { (listOf(symbol) + quickSymbols).distinct() }

    CyberFrameCard(
        title = "HISTORICAL PERFORMANCE · $symbol",
        modifier = modifier
            .fillMaxWidth()
            .testTag("asset_historical_view_$symbol")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CoinAvatar(symbol, size = 40.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${ticker?.name ?: symbol} ($symbol)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val inspecting = inspectedIndex != null && inspectedPoint != null
                        Text(
                            text = if (inspecting) {
                                "${selectedWindow.subtitle} · ${hpPointTime(selectedWindow, inspectedPoint!!.timestampSec)}"
                            } else {
                                "${selectedWindow.subtitle} Performance · Scrub to inspect"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (inspecting) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (displayPrice > 0.0) Formatters.formatUsd(displayPrice) else "--",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    StatusPill(text = Formatters.formatPct(changePct), color = changeColor)
                }
            }

            if (showAssetSelector) {
                CoinDropdownSelector(
                    selectedSymbol = symbol,
                    symbols = dropdownSymbols,
                    onSelectSymbol = onSelectSymbol,
                    label = "Chart Coin",
                    testTag = "history_asset_dropdown",
                    showCatalogScope = false
                )
            }

            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("history_window_selector")
            ) {
                HistoryWindow.entries.forEachIndexed { index, window ->
                    SegmentedButton(
                        selected = selectedWindow == window,
                        onClick = { onSelectWindow(window) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = HistoryWindow.entries.size),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            inactiveContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("history_window_${window.label.lowercase()}")
                    ) {
                        Text(window.label, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(LgColors.ObsidianBg.copy(alpha = 0.92f))
                    .border(1.2.dp, LgColors.Gold.copy(alpha = 0.42f), RoundedCornerShape(14.dp))
                    .padding(12.dp)
            ) {
                when (historyState) {
                    is UiState.Loading -> CenteredChartPlaceholder {
                        CircularProgressIndicator(
                            modifier = Modifier.size(30.dp),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Loading ${selectedWindow.subtitle.lowercase(Locale.ROOT)} $symbol chart...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    is UiState.Error -> CenteredChartPlaceholder {
                        Icon(
                            Icons.Filled.ShowChart,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = historyState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        FilledTonalButton(
                            onClick = onRetry,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("history_retry_button")
                        ) {
                            Icon(
                                Icons.Filled.Refresh,
                                contentDescription = null,
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .size(18.dp)
                            )
                            Text("Retry ${selectedWindow.label} History")
                        }
                    }
                    is UiState.Success -> {
                        if (points.size < 2) {
                            CenteredChartPlaceholder {
                                Text(
                                    text = "Insufficient data points for $symbol (${selectedWindow.label})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                FilledTonalButton(
                                    onClick = onRetry,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Reload Chart")
                                }
                            }
                        } else {
                            HistoricalAreaChartCanvas(
                                points = points,
                                window = selectedWindow,
                                lineColor = changeColor,
                                inspectedIndex = inspectedIndex,
                                onInspectIndex = { inspectedIndex = it }
                            )
                        }
                    }
                }
            }

            if (points.size >= 2) {
                val high = remember(points) { points.maxOf { it.priceUsd } }
                val low = remember(points) { points.minOf { it.priceUsd } }
                val openPrice = points.first().priceUsd
                val delta = (inspectedIndex?.let { points.getOrNull(it)?.priceUsd } ?: points.last().priceUsd) - openPrice
                val deltaSign = if (delta >= 0.0) "+" else ""
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    MetricTile("Open", Formatters.formatUsd(openPrice), modifier = Modifier.weight(1f))
                    MetricTile(
                        "${selectedWindow.label} High",
                        Formatters.formatUsd(high),
                        MaterialTheme.colorScheme.primary,
                        Modifier.weight(1f)
                    )
                    MetricTile(
                        "${selectedWindow.label} Low",
                        Formatters.formatUsd(low),
                        MaterialTheme.colorScheme.error,
                        Modifier.weight(1f)
                    )
                    MetricTile(
                        "Delta",
                        deltaSign + Formatters.formatUsd(delta),
                        changeColor,
                        Modifier.weight(1f)
                    )
                }
            }

            if (onOpenInTrade != null) {
                GoldMetallicButton(
                    text = "Open $symbol in Trade & Backtest",
                    onClick = { onOpenInTrade(symbol) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("history_open_trade_button")
                )
            }
        }
    }
}

@Composable
private fun CenteredChartPlaceholder(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        content = content
    )
}

@Composable
private fun HistoricalAreaChartCanvas(
    points: List<PriceHistoryPoint>,
    window: HistoryWindow,
    lineColor: Color,
    inspectedIndex: Int?,
    onInspectIndex: (Int?) -> Unit
) {
    val minPrice = remember(points) { points.minOf { it.priceUsd } }
    val maxPrice = remember(points) { points.maxOf { it.priceUsd } }
    val midPrice = (minPrice + maxPrice) * 0.5
    val firstLabel = hpPointTime(window, points.first().timestampSec)
    val midLabel = hpPointTime(window, points[points.size / 2].timestampSec)
    val lastLabel = hpPointTime(window, points.last().timestampSec)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("historical_area_canvas")
                    .pointerInput(points, inspectedIndex) {
                        detectTapGestures { offset ->
                            val step = size.width / maxOf(points.size - 1, 1)
                            val idx = ((offset.x / step) + 0.5f).toInt().coerceIn(0, points.lastIndex)
                            onInspectIndex(if (inspectedIndex != null && inspectedIndex == idx) null else idx)
                        }
                    }
                    .pointerInput(points) {
                        detectHorizontalDragGestures(
                            onDragEnd = { onInspectIndex(null) },
                            onDragCancel = { onInspectIndex(null) }
                        ) { change, _ ->
                            val step = size.width / maxOf(points.size - 1, 1)
                            onInspectIndex(((change.position.x / step) + 0.5f).toInt().coerceIn(0, points.lastIndex))
                        }
                    }
            ) {
                drawHistoricalChart(points, maxPrice, minPrice, lineColor, inspectedIndex)
            }
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .padding(top = 4.dp, end = 4.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text(Formatters.formatUsd(maxPrice), style = MaterialTheme.typography.labelSmall, color = LgColors.InkMuted)
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    Formatters.formatUsd(midPrice),
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.InkMuted.copy(alpha = 0.75f)
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(Formatters.formatUsd(minPrice), style = MaterialTheme.typography.labelSmall, color = LgColors.InkMuted)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(firstLabel, style = MaterialTheme.typography.labelSmall, color = LgColors.InkMuted)
            Text(midLabel, style = MaterialTheme.typography.labelSmall, color = LgColors.InkMuted)
            Text(lastLabel, style = MaterialTheme.typography.labelSmall, color = LgColors.InkMuted)
        }
    }
}

private fun DrawScope.drawHistoricalChart(
    points: List<PriceHistoryPoint>,
    maxPrice: Double,
    minPrice: Double,
    lineColor: Color,
    inspectedIndex: Int?
) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f || points.size < 2) return

    val pad = maxOf(maxPrice - minPrice, 0.002 * maxPrice) * 0.1
    val lo = minPrice - pad
    val range = maxOf((maxPrice + pad) - lo, 1e-9)
    fun yFor(price: Double): Float = h - (((price - lo) / range).toFloat().coerceIn(0f, 1f) * h)
    fun xFor(i: Int): Float = (i.toFloat() / (points.size - 1)) * w

    val gridColor = LgColors.BorderHairline.copy(alpha = 0.35f)
    listOf(0.15f, 0.5f, 0.85f).forEach { frac ->
        val y = frac * h
        drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
    }

    val openY = yFor(points.first().priceUsd)
    drawLine(
        color = LgColors.Gold.copy(alpha = 0.45f),
        start = Offset(0f, openY),
        end = Offset(w, openY),
        strokeWidth = 1.5f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
    )

    val offsets = points.indices.map { Offset(xFor(it), yFor(points[it].priceUsd)) }
    val line = Path().apply {
        moveTo(offsets.first().x, offsets.first().y)
        for (i in 1 until offsets.size) {
            val prev = offsets[i - 1]
            val cur = offsets[i]
            val midX = (prev.x + cur.x) * 0.5f
            cubicTo(midX, prev.y, midX, cur.y, cur.x, cur.y)
        }
    }
    val fill = Path().apply {
        addPath(line)
        lineTo(offsets.last().x, h)
        lineTo(offsets.first().x, h)
        close()
    }
    drawPath(
        path = fill,
        brush = Brush.verticalGradient(
            listOf(lineColor.copy(alpha = 0.34f), lineColor.copy(alpha = 0.06f), Color.Transparent)
        )
    )
    drawPath(line, lineColor, style = Stroke(width = 4.2f, cap = StrokeCap.Round))

    val markerIdx = inspectedIndex?.coerceIn(0, offsets.lastIndex) ?: offsets.lastIndex
    val marker = offsets[markerIdx]
    if (inspectedIndex != null) {
        drawLine(
            color = LgColors.Gold.copy(alpha = 0.75f),
            start = Offset(marker.x, 0f),
            end = Offset(marker.x, h),
            strokeWidth = 2f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
        )
    }
    drawCircle(lineColor.copy(alpha = 0.28f), radius = if (inspectedIndex != null) 14f else 10f, center = marker)
    drawCircle(LgColors.ObsidianBg, radius = 6f, center = marker)
    drawCircle(if (inspectedIndex != null) LgColors.Gold else lineColor, radius = 4.5f, center = marker)
}
