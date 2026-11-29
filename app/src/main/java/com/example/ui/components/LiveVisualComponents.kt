package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.Formatters
import com.example.domain.models.MarketBreadth
import com.example.domain.models.MarketTicker
import com.example.ui.theme.LgColors
import com.example.ui.theme.RussoOneFontFamily
import com.example.ui.theme.TabLabelTextStyle
import com.example.ui.theme.TradingViewFontFamily
import com.example.viewmodel.ArbitrageUiState
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

object TradingViewLinks {
    fun tvSymbolFor(symbol: String): String =
        "BINANCE:" + symbol.trim().uppercase(Locale.ROOT)
            .removeSuffix("USD").removeSuffix("-USD").removeSuffix("/USD") + "USDT"

    fun chartUrlFor(symbol: String): String =
        "https://www.tradingview.com/chart/?symbol=CRYPTO%3A" + symbol.trim().uppercase(Locale.ROOT)
            .removeSuffix("USD").removeSuffix("-USD").removeSuffix("/USD") + "USD"
}

@Composable
fun LiveAutoFeedBadge(
    label: String = "LIVE AUTO FEED",
    modifier: Modifier = Modifier
) {
    val pulseTransition = rememberInfiniteTransition(label = "livePulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(950, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulseAlpha"
    )
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = LgColors.Turquoise.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, LgColors.Turquoise.copy(alpha = 0.65f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(LgColors.Turquoise.copy(alpha = pulseAlpha))
            )
            Text(
                text = label,
                color = LgColors.Turquoise,
                fontSize = 10.sp,
                fontFamily = RussoOneFontFamily,
                letterSpacing = 0.8.sp
            )
        }
    }
}

@Composable
fun RadialTelemetryGauge(
    label: String,
    value0To100: Float,
    readoutText: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val value = value0To100.coerceIn(0f, 100f)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(LgColors.ObsidianBg.copy(alpha = 0.86f))
            .border(1.dp, LgColors.Gold.copy(alpha = 0.42f), RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().height(64.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRadialGauge(value, accentColor)
            }
            Text(
                text = readoutText,
                color = accentColor,
                fontFamily = RussoOneFontFamily,
                fontSize = 13.sp,
                maxLines = 1
            )
        }
        Text(
            text = label.uppercase(Locale.ROOT),
            color = LgColors.Gold,
            fontFamily = RussoOneFontFamily,
            fontSize = 10.sp,
            letterSpacing = 0.7.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun DrawScope.drawRadialGauge(value: Float, accent: Color) {
    val w = size.width
    val h = size.height
    val diameter = minOf(0.86f * w, 1.62f * h)
    val radius = diameter / 2f
    val left = (w - diameter) / 2f
    val top = (h - radius) - 4f
    val center = Offset(w / 2f, top + radius)
    val arcSize = Size(diameter, diameter)
    drawArc(
        color = LgColors.BorderHairline.copy(alpha = 0.55f),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(left, top),
        size = arcSize,
        style = Stroke(width = 11f, cap = StrokeCap.Round)
    )
    drawArc(
        brush = Brush.horizontalGradient(listOf(LgColors.Crimson, LgColors.Gold, LgColors.Turquoise)),
        startAngle = 180f,
        sweepAngle = (value / 100f) * 180f,
        useCenter = false,
        topLeft = Offset(left, top),
        size = arcSize,
        style = Stroke(width = 11f, cap = StrokeCap.Round)
    )
    for (i in 0 until 7) {
        val a = Math.toRadians(i * 30.0 + 180.0)
        val outer = (radius - 8f).toDouble()
        val inner = (radius - 14f).toDouble()
        drawLine(
            color = LgColors.Gold.copy(alpha = 0.55f),
            start = Offset(center.x + (cos(a) * inner).toFloat(), center.y + (inner * sin(a)).toFloat()),
            end = Offset(center.x + (cos(a) * outer).toFloat(), center.y + (outer * sin(a)).toFloat()),
            strokeWidth = 1.6f
        )
    }
    val needle = Math.toRadians((value / 100.0) * 180.0 + 180.0)
    val len = (radius - 12f).toDouble()
    drawLine(
        color = LgColors.GoldBright,
        start = center,
        end = Offset(center.x + (cos(needle) * len).toFloat(), center.y + (len * sin(needle)).toFloat()),
        strokeWidth = 3f,
        cap = StrokeCap.Round
    )
    drawCircle(accent, radius = 5f, center = center)
}

@Composable
fun LiveRadarScannerCanvas(
    tickers: List<MarketTicker>,
    onSelectTicker: (MarketTicker) -> Unit,
    modifier: Modifier = Modifier
) {
    val sweepTransition = rememberInfiniteTransition(label = "radarSweep")
    val sweep by sweepTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "sweepAngle"
    )
    val radarList = remember(tickers) {
        tickers.sortedByDescending { abs(it.change24hPct) }.take(6)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(LgColors.ObsidianBg.copy(alpha = 0.9f))
            .border(1.dp, LgColors.Turquoise.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(112.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRadar(radarList, sweep)
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Radar,
                    contentDescription = null,
                    tint = LgColors.Turquoise,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "LIVE SCANNER",
                    color = LgColors.GoldBright,
                    fontFamily = RussoOneFontFamily,
                    fontSize = 12.sp,
                    letterSpacing = 0.8.sp
                )
            }
            if (radarList.isEmpty()) {
                Text(
                    text = "Syncing live spot feeds...",
                    color = LgColors.InkMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                radarList.take(4).forEach { t ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(LgColors.ElevatedSlate.copy(alpha = 0.65f))
                            .clickable { onSelectTicker(t) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CoinAvatar(t.symbol, 18.dp)
                            Text(
                                text = t.symbol,
                                color = LgColors.InkPrimary,
                                fontFamily = RussoOneFontFamily,
                                fontSize = 11.sp
                            )
                        }
                        Text(
                            text = Formatters.formatPct(t.change24hPct),
                            color = if (t.change24hPct >= 0.0) LgColors.Turquoise else LgColors.Crimson,
                            fontFamily = RussoOneFontFamily,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawRadar(list: List<MarketTicker>, sweepAngle: Float) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val radius = minOf(cx, cy) - 4f
    val center = Offset(cx, cy)
    for (f in listOf(0.33f, 0.66f, 1f)) {
        drawCircle(
            color = LgColors.Turquoise.copy(alpha = 0.25f),
            radius = f * radius,
            center = center,
            style = Stroke(width = 1.4f)
        )
    }
    drawLine(
        LgColors.Gold.copy(alpha = 0.22f),
        Offset(cx - radius, cy),
        Offset(cx + radius, cy),
        strokeWidth = 1.2f
    )
    drawLine(
        LgColors.Gold.copy(alpha = 0.22f),
        Offset(cx, cy - radius),
        Offset(cx, cy + radius),
        strokeWidth = 1.2f
    )
    rotate(degrees = sweepAngle, pivot = center) {
        drawArc(
            brush = Brush.sweepGradient(
                colorStops = arrayOf(
                    0f to Color.Transparent,
                    0.78f to Color.Transparent,
                    0.94f to LgColors.Turquoise.copy(alpha = 0.26f),
                    1f to LgColors.Turquoise.copy(alpha = 0.72f)
                ),
                center = center
            ),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = true,
            topLeft = Offset(cx - radius, cy - radius),
            size = Size(radius * 2f, radius * 2f)
        )
        drawLine(
            LgColors.Turquoise,
            center,
            Offset(cx + radius, cy),
            strokeWidth = 2.4f,
            cap = StrokeCap.Round
        )
    }
    list.forEachIndexed { i, t ->
        val a = Math.toRadians((i * 58 + 24).toDouble())
        val frac = ((minOf(abs(t.change24hPct).toFloat(), 12f) / 18f) + 0.32f).coerceIn(0.28f, 0.9f)
        val r = (frac * radius).toDouble()
        val p = Offset(cx + (cos(a) * r).toFloat(), cy + (r * sin(a)).toFloat())
        val c = if (t.change24hPct >= 0.0) LgColors.Turquoise else LgColors.GoldBright
        drawCircle(c.copy(alpha = 0.35f), radius = 8f, center = p)
        drawCircle(c, radius = 3.8f, center = p)
    }
    drawCircle(LgColors.Gold, radius = 4f, center = center)
}

private val FallbackTelemetrySymbols = listOf("BTC", "ETH", "SOL", "XRP", "ADA", "AVAX", "LINK", "DOT", "DOGE", "LTC")

@Composable
fun LiveTelemetryCommandCard223(
    selectedSymbol: String,
    breadth: MarketBreadth?,
    tickers: List<MarketTicker>,
    arbitrageState: ArbitrageUiState,
    onSelectTicker: (MarketTicker) -> Unit,
    onSelectSymbol: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uriHandler = LocalUriHandler.current
    var showEmbeddedTv by remember { mutableStateOf(false) }
    var showFullTv by remember { mutableStateOf(false) }

    if (showFullTv) {
        TradingViewFullChartDialog(symbol = selectedSymbol, onDismiss = { showFullTv = false })
    }

    val momentum = remember(breadth) {
        if (breadth == null || breadth.totalAssets == 0) {
            54f
        } else {
            val advRatio = breadth.advancing.toFloat() / breadth.totalAssets.toFloat() * 100f
            val boost = (breadth.avgChangePct.toFloat() * 4f).coerceIn(-25f, 25f)
            (advRatio * 0.75f + 25f + boost).coerceIn(5f, 98f)
        }
    }
    val volatility = remember(tickers) {
        if (tickers.isEmpty()) {
            42f
        } else {
            val avgRange = tickers.mapNotNull { t ->
                if (t.low24h > 0.0) ((t.high24h - t.low24h) / t.low24h) * 100.0 else null
            }.average().takeIf { !it.isNaN() } ?: 4.0
            (avgRange.toFloat() * 8.5f).coerceIn(8f, 96f)
        }
    }
    val arbHeat = remember(arbitrageState.opportunities) {
        val opps = arbitrageState.opportunities
        val qualified = opps.count { it.qualified }
        val best = opps.maxOfOrNull { it.worstCaseNetBps } ?: 0.0
        (qualified * 18f + best.toFloat().coerceAtLeast(0f) * 1.4f).coerceIn(10f, 98f)
    }

    CyberFrameCard(title = "LIVE METERS · SCANNER · TRADINGVIEW", modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LiveAutoFeedBadge("AUTO LIVE · 15S")
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Top
            ) {
                FilterChip(
                    selected = showEmbeddedTv,
                    onClick = { showEmbeddedTv = !showEmbeddedTv },
                    label = {
                        Text(
                            if (showEmbeddedTv) "HIDE TV" else "TV LIVE",
                            style = TabLabelTextStyle
                        )
                    },
                    modifier = Modifier.testTag("toggle_embedded_tv_chip"),
                    leadingIcon = {
                        Icon(
                            Icons.Filled.CandlestickChart,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = LgColors.Turquoise.copy(alpha = 0.24f),
                        selectedLabelColor = LgColors.GoldBright
                    )
                )
                FilterChip(
                    selected = false,
                    onClick = { showFullTv = true },
                    label = { Text("FULL", color = LgColors.Gold, style = TabLabelTextStyle) },
                    modifier = Modifier.testTag("open_full_tv_dialog_chip"),
                    leadingIcon = {
                        Icon(
                            Icons.Filled.ShowChart,
                            contentDescription = null,
                            tint = LgColors.Gold,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
            }
        }

        CoinDropdownSelector(
            selectedSymbol = selectedSymbol,
            symbols = if (tickers.isEmpty()) FallbackTelemetrySymbols else tickers.map { it.symbol },
            onSelectSymbol = onSelectSymbol,
            modifier = Modifier.fillMaxWidth(),
            label = "Live TradingView & Telemetry Coin",
            testTag = "home_telemetry_coin_dropdown"
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            RadialTelemetryGauge(
                label = "Momentum",
                value0To100 = momentum,
                readoutText = "${momentum.toInt()}%",
                accentColor = if (momentum >= 50f) LgColors.Turquoise else LgColors.Crimson,
                modifier = Modifier.weight(1f)
            )
            RadialTelemetryGauge(
                label = "Volatility",
                value0To100 = volatility,
                readoutText = "${volatility.toInt()}%",
                accentColor = LgColors.GoldBright,
                modifier = Modifier.weight(1f)
            )
            RadialTelemetryGauge(
                label = "Arb Heat",
                value0To100 = arbHeat,
                readoutText = "${arbHeat.toInt()}%",
                accentColor = LgColors.CyanGlow,
                modifier = Modifier.weight(1f)
            )
        }

        LiveRadarScannerCanvas(tickers = tickers, onSelectTicker = onSelectTicker)

        if (showEmbeddedTv) {
            TradingViewLiveChartWebView(symbol = selectedSymbol, interval = "60", height = 290.dp)
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(LgColors.ElevatedSlate.copy(alpha = 0.72f))
                .border(1.dp, LgColors.Gold.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                .clickable {
                    runCatching { uriHandler.openUri(TradingViewLinks.chartUrlFor(selectedSymbol)) }
                }
                .padding(horizontal = 12.dp, vertical = 10.dp)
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
                    CoinAvatar(selectedSymbol, 22.dp)
                    Text(
                        text = "OPEN $selectedSymbol ON",
                        color = LgColors.GoldBright,
                        fontSize = 11.5.sp,
                        fontFamily = TradingViewFontFamily
                    )
                    TradingViewBrandMark(iconSize = 16.dp, showWordmark = true, tint = LgColors.InkPrimary)
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = "Open TradingView chart",
                    tint = LgColors.Turquoise,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
