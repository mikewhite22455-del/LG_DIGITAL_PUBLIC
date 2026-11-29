package com.example.ui.components

import android.annotation.SuppressLint
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import com.example.ui.theme.RussoOneFontFamily
import com.example.R
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.Formatters
import com.example.domain.engine.TechnicalEngine
import com.example.domain.models.Candle
import com.example.domain.models.ChartOverlay
import com.example.domain.models.HistoryWindow
import com.example.domain.models.MarketTicker
import com.example.domain.models.PriceHistoryPoint
import com.example.domain.models.SignalAction
import com.example.domain.models.StrategyType
import com.example.domain.models.UiState
import com.example.ui.theme.LgColors
import com.example.ui.theme.TabLabelTextStyle

@Composable
fun CandlestickChart(
    candles: List<Candle>,
    overlay: ChartOverlay,
    modifier: Modifier = Modifier
) {
    val visible = remember(candles) { candles.takeLast(80) }
    var inspectedIndex by remember(visible) { mutableStateOf<Int?>(null) }

    if (visible.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(LgColors.ObsidianBg),
            contentAlignment = Alignment.Center
        ) {
            Text("No OHLC candles loaded", color = LgColors.InkMuted, style = MaterialTheme.typography.bodyMedium)
        }
        return
    }

    val closes = remember(visible) { visible.map { it.close } }
    val sma9 = remember(closes, overlay) { if (overlay == ChartOverlay.SMA_CROSS) TechnicalEngine.smaSeries(closes, 9) else emptyList() }
    val sma21 = remember(closes, overlay) { if (overlay == ChartOverlay.SMA_CROSS) TechnicalEngine.smaSeries(closes, 21) else emptyList() }
    val ema12 = remember(closes, overlay) { if (overlay == ChartOverlay.EMA_CROSS) TechnicalEngine.emaSeries(closes, 12) else emptyList() }
    val ema26 = remember(closes, overlay) { if (overlay == ChartOverlay.EMA_CROSS) TechnicalEngine.emaSeries(closes, 26) else emptyList() }
    val bb = remember(closes, overlay) { if (overlay == ChartOverlay.BOLLINGER) TechnicalEngine.bollingerSeries(closes, 20, 2.0) else emptyList() }
    val st = remember(visible, overlay) { if (overlay == ChartOverlay.SUPERTREND) TechnicalEngine.supertrendSeries(visible, 10, 3.0) else emptyList() }

    val inspected = inspectedIndex?.coerceIn(0, visible.lastIndex)?.let { visible[it] } ?: visible.last()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(LgColors.ObsidianBg.copy(alpha = 0.92f))
            .border(1.2.dp, LgColors.Gold.copy(alpha = 0.42f), RoundedCornerShape(14.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "O ${Formatters.formatUsd(inspected.open)}  H ${Formatters.formatUsd(inspected.high)}  L ${Formatters.formatUsd(inspected.low)}  C ${Formatters.formatUsd(inspected.close)}",
                style = MaterialTheme.typography.labelSmall,
                color = if (inspected.close >= inspected.open) LgColors.Turquoise else LgColors.Crimson
            )
            Text(
                text = Formatters.formatTimeShort(inspected.timestampSec * 1000L),
                style = MaterialTheme.typography.labelSmall,
                color = LgColors.InkMuted
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .pointerInput(visible) {
                    detectTapGestures { offset ->
                        val step = size.width / visible.size.coerceAtLeast(1).toFloat()
                        inspectedIndex = (offset.x / step).toInt().coerceIn(0, visible.lastIndex)
                    }
                }
                .pointerInput(visible) {
                    detectHorizontalDragGestures(
                        onDragStart = { inspectedIndex = null },
                        onDragEnd = { inspectedIndex = null },
                        onDragCancel = { inspectedIndex = null }
                    ) { change, _ ->
                        val step = size.width / visible.size.coerceAtLeast(1).toFloat()
                        inspectedIndex = (change.position.x / step).toInt().coerceIn(0, visible.lastIndex)
                    }
                }
                .testTag("ohlc_candlestick_canvas")
        ) {
            val w = size.width
            val h = size.height
            val priceH = h * 0.8f
            val volTop = h * 0.84f
            val volH = h * 0.16f
            var minLow = visible.minOf { it.low }
            var maxHigh = visible.maxOf { it.high }
            if (overlay == ChartOverlay.BOLLINGER) {
                bb.forEach { band ->
                    band.upper?.let { maxHigh = maxOf(maxHigh, it) }
                    band.lower?.let { minLow = minOf(minLow, it) }
                }
            }
            val pad = (maxHigh - minLow).coerceAtLeast(0.004 * maxHigh) * 0.08
            minLow -= pad
            val span = ((maxHigh + pad) - minLow).coerceAtLeast(1e-9)
            val maxVol = visible.maxOf { it.volume }.coerceAtLeast(1e-9)

            fun yFor(price: Double): Float = (priceH - ((price - minLow) / span) * priceH).toFloat()

            for (i in 0 until 4) {
                val gy = (i / 3f) * priceH
                drawLine(
                    color = LgColors.BorderHairline.copy(alpha = 0.35f),
                    start = Offset(0f, gy),
                    end = Offset(w, gy),
                    strokeWidth = 1f
                )
            }

            val step = w / visible.size
            val bodyW = maxOf(0.62f * step, 2f)
            visible.forEachIndexed { idx, c ->
                val cx = (idx + 0.5f) * step
                val color = if (c.close >= c.open) LgColors.Turquoise else LgColors.Crimson
                drawLine(
                    color = color.copy(alpha = 0.85f),
                    start = Offset(cx, yFor(c.high)),
                    end = Offset(cx, yFor(c.low)),
                    strokeWidth = maxOf(1.2f, bodyW * 0.16f)
                )
                val yo = yFor(c.open)
                val yc = yFor(c.close)
                drawRect(
                    color = color,
                    topLeft = Offset(cx - bodyW / 2f, minOf(yo, yc)),
                    size = Size(bodyW, maxOf(kotlin.math.abs(yc - yo), 2f))
                )
                val vh = ((c.volume / maxVol) * volH).toFloat().coerceAtLeast(1.5f)
                drawRect(
                    color = color.copy(alpha = 0.28f),
                    topLeft = Offset(cx - bodyW / 2f, volTop + (volH - vh)),
                    size = Size(bodyW, vh)
                )
            }

            fun drawOverlayLine(series: List<Double?>, color: Color, strokeWidth: Float = 2.4f) {
                val path = Path()
                var started = false
                series.forEachIndexed { idx, value ->
                    if (value != null) {
                        val x = (idx + 0.5f) * step
                        val y = yFor(value)
                        if (!started) {
                            path.moveTo(x, y)
                            started = true
                        } else {
                            path.lineTo(x, y)
                        }
                    }
                }
                if (started) {
                    drawPath(path, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
                }
            }

            when (overlay) {
                ChartOverlay.NONE -> Unit
                ChartOverlay.SMA_CROSS -> {
                    drawOverlayLine(sma9, LgColors.CyanGlow)
                    drawOverlayLine(sma21, LgColors.Gold)
                }
                ChartOverlay.EMA_CROSS -> {
                    drawOverlayLine(ema12, LgColors.Turquoise)
                    drawOverlayLine(ema26, LgColors.AmberWarn)
                }
                ChartOverlay.BOLLINGER -> {
                    drawOverlayLine(bb.map { it.upper }, LgColors.CyanGlow.copy(alpha = 0.8f), 1.8f)
                    drawOverlayLine(bb.map { it.mid }, LgColors.Gold.copy(alpha = 0.85f), 2.0f)
                    drawOverlayLine(bb.map { it.lower }, LgColors.CyanGlow.copy(alpha = 0.8f), 1.8f)
                }
                ChartOverlay.SUPERTREND -> {
                    for (i in 1 until st.size) {
                        val prev = st[i - 1]
                        val cur = st[i]
                        val pv = prev.value
                        val cv = cur.value
                        if (pv != null && cv != null) {
                            drawLine(
                                color = if (cur.bullish) LgColors.Turquoise else LgColors.Crimson,
                                start = Offset((i - 0.5f) * step, yFor(pv)),
                                end = Offset((i + 0.5f) * step, yFor(cv)),
                                strokeWidth = 2.8f
                            )
                        }
                    }
                }
            }

            inspectedIndex?.let { raw ->
                val x = (raw.coerceIn(0, visible.lastIndex) + 0.5f) * step
                drawLine(
                    color = LgColors.Gold.copy(alpha = 0.65f),
                    start = Offset(x, 0f),
                    end = Offset(x, h),
                    strokeWidth = 1.5f
                )
            }
        }
    }
}

@Composable
fun EquitySparklineChart(
    curve: List<Double>,
    positive: Boolean,
    modifier: Modifier = Modifier
) {
    if (curve.size < 2) return
    val strokeColor = if (positive) LgColors.Turquoise else LgColors.Crimson
    val minV = remember(curve) { curve.min() }
    val maxV = remember(curve) { curve.max() }
    val span = (maxV - minV).coerceAtLeast(1e-6)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(LgColors.ObsidianBg.copy(alpha = 0.72f))
            .border(1.dp, LgColors.BorderHairline, RoundedCornerShape(10.dp))
            .padding(8.dp)
    ) {
        val w = size.width
        val h = size.height
        val linePath = Path()
        val fillPath = Path()
        curve.forEachIndexed { idx, v ->
            val x = (idx.toFloat() / (curve.lastIndex).coerceAtLeast(1)) * w
            val y = h - (((v - minV) / span).toFloat().coerceIn(0f, 1f) * h)
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, h)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(w, h)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(strokeColor.copy(alpha = 0.28f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            color = strokeColor,
            style = Stroke(width = 2.4f, cap = StrokeCap.Round)
        )
    }
}

@Composable
fun HourlyTrendSparkline(
    prices: List<Double>,
    positive: Boolean,
    modifier: Modifier = Modifier
) {
    val strokeColor = if (positive) LgColors.Turquoise else LgColors.Crimson
    Canvas(modifier = modifier) {
        if (prices.size < 2) {
            drawLine(
                color = strokeColor.copy(alpha = 0.5f),
                start = Offset(0f, size.height / 2f),
                end = Offset(size.width, size.height / 2f),
                strokeWidth = 2f
            )
            return@Canvas
        }
        val minP = prices.min()
        val maxP = prices.max()
        val span = (maxP - minP).coerceAtLeast(1e-6)
        val path = Path()
        prices.forEachIndexed { idx, p ->
            val x = (idx.toFloat() / prices.lastIndex.coerceAtLeast(1)) * size.width
            val y = size.height - (((p - minP) / span).toFloat().coerceIn(0f, 1f) * size.height)
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color = strokeColor, style = Stroke(width = 2.2f, cap = StrokeCap.Round))
    }
}

@Composable
fun AssetHistoricalView(
    symbol: String,
    ticker: MarketTicker?,
    selectedWindow: HistoryWindow,
    historyState: UiState<List<PriceHistoryPoint>>,
    quickSymbols: List<String>,
    onSelectSymbol: (String) -> Unit,
    onSelectWindow: (HistoryWindow) -> Unit,
    onRetry: () -> Unit,
    showAssetSelector: Boolean = true,
    onOpenInTrade: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    CyberFrameCard(
        title = "${symbol.uppercase()} HISTORICAL PERFORMANCE (${selectedWindow.label})",
        modifier = modifier
    ) {
        if (showAssetSelector && quickSymbols.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(quickSymbols, key = { it }) { sym ->
                    FilterChip(
                        selected = sym.equals(symbol, ignoreCase = true),
                        onClick = { onSelectSymbol(sym) },
                        label = { Text(sym, style = TabLabelTextStyle) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = LgColors.Turquoise.copy(alpha = 0.22f),
                            selectedLabelColor = LgColors.GoldBright
                        )
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                HistoryWindow.entries.forEach { win ->
                    FilterChip(
                        selected = win == selectedWindow,
                        onClick = { onSelectWindow(win) },
                        label = { Text(win.label, style = TabLabelTextStyle) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = LgColors.Turquoise.copy(alpha = 0.22f),
                            selectedLabelColor = LgColors.GoldBright
                        ),
                        modifier = Modifier.testTag("history_window_${win.label.lowercase()}")
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                ticker?.let {
                    Text(
                        text = Formatters.formatUsd(it.priceUsd),
                        style = MaterialTheme.typography.titleMedium,
                        color = LgColors.GoldBright,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(onClick = onRetry, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh history", tint = LgColors.Turquoise)
                }
            }
        }

        when (historyState) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = LgColors.Turquoise)
                }
            }
            is UiState.Error -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(historyState.message, color = LgColors.Crimson, style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(onClick = onRetry) { Text("Retry Feed") }
                }
            }
            is UiState.Success -> {
                val points = historyState.data
                if (points.size >= 2) {
                    val prices = points.map { it.priceUsd }
                    val deltaPct = ((prices.last() - prices.first()) / prices.first().coerceAtLeast(1e-9)) * 100.0
                    val up = deltaPct >= 0.0
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Period High: ${Formatters.formatUsd(prices.max())}", style = MaterialTheme.typography.labelSmall, color = LgColors.Turquoise)
                        StatusPill(text = Formatters.formatPct(deltaPct), color = if (up) LgColors.Turquoise else LgColors.Crimson)
                        Text("Low: ${Formatters.formatUsd(prices.min())}", style = MaterialTheme.typography.labelSmall, color = LgColors.InkSecondary)
                    }
                    EquitySparklineChart(
                        curve = prices,
                        positive = up,
                        modifier = Modifier.height(128.dp)
                    )
                } else {
                    Text("Waiting for historical points...", color = LgColors.InkMuted, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        if (onOpenInTrade != null) {
            OutlinedButton(
                onClick = { onOpenInTrade(symbol) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Icon(Icons.Filled.ShowChart, contentDescription = null, tint = LgColors.Turquoise, modifier = Modifier.padding(end = 6.dp))
                Text("Analyze $symbol in Trade & Backtest Desk", color = LgColors.GoldBright)
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TradingViewLiveChartWebView(
    symbol: String,
    interval: String = "60",
    height: Dp = 280.dp,
    modifier: Modifier = Modifier
) {
    val tvSymbol = remember(symbol) { "KRAKEN:${symbol.uppercase().replace("/", "")}USD" }
    val html = remember(tvSymbol, interval) {
        """
        <!DOCTYPE html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width, initial-scale=1.0">
          <style>html,body,#tv{margin:0;padding:0;width:100%;height:100%;background:#040F14;overflow:hidden;}</style>
        </head>
        <body>
          <div id="tv"></div>
          <script src="https://s3.tradingview.com/tv.js"></script>
          <script>
            if (window.TradingView) {
              new TradingView.widget({
                autosize: true,
                symbol: "$tvSymbol",
                interval: "$interval",
                timezone: "Etc/UTC",
                theme: "dark",
                style: "1",
                locale: "en",
                toolbar_bg: "#091B24",
                enable_publishing: false,
                hide_side_toolbar: true,
                allow_symbol_change: false,
                container_id: "tv"
              });
            }
          </script>
        </body>
        </html>
        """.trimIndent()
    }

    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                webViewClient = WebViewClient()
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.cacheMode = WebSettings.LOAD_DEFAULT
                setBackgroundColor(android.graphics.Color.parseColor("#040F14"))
                loadDataWithBaseURL("https://s3.tradingview.com", html, "text/html", "UTF-8", null)
            }
        },
        update = { webView ->
            webView.loadDataWithBaseURL("https://s3.tradingview.com", html, "text/html", "UTF-8", null)
        },
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, LgColors.BorderHairline, RoundedCornerShape(12.dp))
    )
}

@Composable
fun TradingViewFullChartDialog(
    symbol: String,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = LgColors.ObsidianBg,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${symbol.uppercase()}/USD · FULL LIVE CHART",
                        style = MaterialTheme.typography.titleMedium,
                        color = LgColors.GoldBright
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close full chart", tint = LgColors.Turquoise)
                    }
                }
                TradingViewLiveChartWebView(
                    symbol = symbol,
                    interval = "60",
                    height = 560.dp,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun StrategiesHeroChartButton(
    activeStrategyTitle: String,
    isActiveTab: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(82.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(
                width = if (isActiveTab) 2.dp else 1.4.dp,
                color = if (isActiveTab) LgColors.GoldBright else LgColors.Gold.copy(alpha = 0.72f),
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .testTag("strategies_hero_chart_button")
    ) {
        Image(
            painter = painterResource(R.drawable.img_trading_banner),
            contentDescription = "Strategies chart button",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            LgColors.ObsidianBg.copy(alpha = 0.86f),
                            LgColors.ObsidianBg.copy(alpha = 0.42f),
                            LgColors.TealAmbient.copy(alpha = 0.3f)
                        )
                    )
                )
        )
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "QUANT STRATEGIES",
                    color = LgColors.GoldBright,
                    fontSize = 15.sp,
                    letterSpacing = 1.sp,
                    fontFamily = RussoOneFontFamily
                )
                Text(
                    text = "Active: $activeStrategyTitle",
                    style = MaterialTheme.typography.bodySmall,
                    color = LgColors.Turquoise,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            StatusPill(
                text = if (isActiveTab) "OPEN" else "TAP CHART",
                color = if (isActiveTab) LgColors.Turquoise else LgColors.GoldBright
            )
        }
    }
}

@Composable
fun StrategyChartButtonCard(
    strategy: StrategyType,
    selected: Boolean,
    liveAction: SignalAction?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 94.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(
                width = if (selected) 2.dp else 1.2.dp,
                color = if (selected) LgColors.GoldBright else LgColors.Turquoise.copy(alpha = 0.42f),
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .testTag("strategy_card_${strategy.id}")
    ) {
        Image(
            painter = painterResource(R.drawable.img_trading_banner),
            contentDescription = "${strategy.title} strategy chart button",
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            LgColors.ObsidianBg.copy(alpha = 0.9f),
                            LgColors.PanelSlate.copy(alpha = 0.72f),
                            LgColors.ObsidianBg.copy(alpha = 0.45f)
                        )
                    )
                )
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = strategy.title.uppercase(),
                        fontFamily = RussoOneFontFamily,
                        fontSize = 14.sp,
                        letterSpacing = 0.6.sp,
                        color = if (selected) LgColors.GoldBright else LgColors.InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (selected) {
                        StatusPill(text = "ACTIVE", color = LgColors.Turquoise)
                    }
                }
                Text(
                    text = strategy.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = LgColors.InkSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (liveAction != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    SignalBadge(action = liveAction)
                }
            }
            Box(
                modifier = Modifier
                    .size(width = 84.dp, height = 56.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(LgColors.ObsidianBg.copy(alpha = 0.82f))
                    .border(
                        width = 1.2.dp,
                        color = if (selected) LgColors.Gold else LgColors.Turquoise.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp)
                    )
                    .padding(6.dp)
            ) {
                StrategyPatternMiniChart(strategy = strategy, modifier = Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun StrategyPatternMiniChart(strategy: StrategyType, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val mid = h * 0.5f
        drawLine(
            color = LgColors.BorderHairline.copy(alpha = 0.35f),
            start = Offset(0f, mid),
            end = Offset(w, mid),
            strokeWidth = 1f
        )
        when (strategy.ordinal % 4) {
            0 -> {
                val fast = Path().apply {
                    moveTo(0f, 0.78f * h)
                    cubicTo(w * 0.35f, h * 0.65f, 0.65f * w, h * 0.35f, w, h * 0.16f)
                }
                val slow = Path().apply {
                    moveTo(0f, 0.62f * h)
                    cubicTo(w * 0.4f, h * 0.6f, w * 0.6f, h * 0.48f, w, h * 0.3f)
                }
                drawPath(slow, LgColors.Gold, style = Stroke(width = 2.2f, cap = StrokeCap.Round))
                drawPath(fast, LgColors.Turquoise, style = Stroke(width = 2.8f, cap = StrokeCap.Round))
                drawCircle(LgColors.GoldBright, radius = 3.5f, center = Offset(w * 0.44f, h * 0.54f))
            }
            1 -> {
                val upper = Path().apply {
                    moveTo(0f, 0.25f * h)
                    lineTo(w * 0.5f, 0.16f * h)
                    lineTo(w, 0.22f * h)
                }
                val lower = Path().apply {
                    moveTo(0f, 0.8f * h)
                    lineTo(w * 0.5f, 0.86f * h)
                    lineTo(w, h * 0.74f)
                }
                val price = Path().apply {
                    moveTo(0f, 0.6f * h)
                    cubicTo(w * 0.28f, h * 0.88f, w * 0.55f, h * 0.18f, w, h * 0.35f)
                }
                drawPath(upper, LgColors.Gold.copy(alpha = 0.75f), style = Stroke(width = 1.6f))
                drawPath(lower, LgColors.Gold.copy(alpha = 0.75f), style = Stroke(width = 1.6f))
                drawPath(price, LgColors.Turquoise, style = Stroke(width = 2.6f, cap = StrokeCap.Round))
            }
            2 -> {
                val bars = listOf(-0.35f, -0.2f, 0.15f, 0.45f, 0.72f, 0.58f, 0.82f)
                val step = w / bars.size
                bars.forEachIndexed { i, v ->
                    val cx = (i + 0.5f) * step
                    val top = if (v >= 0f) (0.5f - v * 0.42f) * h else mid
                    val barH = (kotlin.math.abs(v) * h * 0.42f).coerceAtLeast(2f)
                    drawRect(
                        color = if (v >= 0f) LgColors.Turquoise else LgColors.Crimson,
                        topLeft = Offset(cx - step * 0.28f, top),
                        size = Size(step * 0.56f, barH)
                    )
                }
                val trend = Path().apply {
                    moveTo(0f, 0.68f * h)
                    lineTo(w * 0.5f, 0.42f * h)
                    lineTo(w, 0.2f * h)
                }
                drawPath(trend, LgColors.GoldBright, style = Stroke(width = 2.2f, cap = StrokeCap.Round))
            }
            else -> {
                listOf(0.24f, 0.48f, 0.74f).forEach { f ->
                    val y = f * h
                    drawLine(
                        color = LgColors.Gold.copy(alpha = 0.45f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.3f
                    )
                }
                val steps = Path().apply {
                    moveTo(0f, h * 0.74f)
                    lineTo(w * 0.28f, h * 0.56f)
                    lineTo(w * 0.5f, 0.64f * h)
                    lineTo(w * 0.74f, h * 0.3f)
                    lineTo(w, h * 0.14f)
                }
                drawPath(steps, LgColors.Turquoise, style = Stroke(width = 2.8f, cap = StrokeCap.Round))
                drawCircle(LgColors.GoldBright, radius = 3.6f, center = Offset(w, h * 0.14f))
            }
        }
    }
}
