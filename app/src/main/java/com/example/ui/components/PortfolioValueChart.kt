package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.Formatters
import com.example.domain.engine.PortfolioAnalyticsEngine
import com.example.domain.models.ExecutionMode
import com.example.domain.models.MarketTicker
import com.example.ui.theme.LgColors
import com.example.viewmodel.TradeUiState
import com.example.viewmodel.VaultUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

private const val DAY_MS = 86_400_000L
private const val PAPER_BASELINE_USD = 10_000.0

data class PortfolioValuePoint(
    val epochDayMs: Long,
    val dateIso: String,
    val fullDateLabel: String,
    val shortDateLabel: String,
    val totalValueUsd: Double,
    val previousValueUsd: Double,
    val dailyPnlUsd: Double,
    val dailyPnlPct: Double,
    val tradesCount: Int,
    val isToday: Boolean,
    val rsi: Double = 50.0
)

data class PortfolioRsiSummary(
    val latestRsi: Double,
    val statusLabel: String,
    val overboughtDays: Int,
    val oversoldDays: Int,
    val period: Int = 14
)

fun classifyPortfolioRsi(rsi: Double): String = when {
    !rsi.isFinite() -> "NEUTRAL"
    rsi >= 70.0 -> "OVERBOUGHT"
    rsi <= 30.0 -> "OVERSOLD"
    rsi >= 55.0 -> "BULLISH"
    rsi <= 45.0 -> "BEARISH"
    else -> "NEUTRAL"
}

/**
 * Computes Wilder's Relative Strength Index (0..100) for each point in a portfolio
 * value series so the chart can overlay overbought (>=70) and oversold (<=30) zones.
 */
fun attachPortfolioRsi(
    points: List<PortfolioValuePoint>,
    period: Int = 14
): Pair<List<PortfolioValuePoint>, PortfolioRsiSummary> {
    if (points.isEmpty()) {
        return emptyList<PortfolioValuePoint>() to PortfolioRsiSummary(50.0, "NEUTRAL", 0, 0, period)
    }
    val win = period.coerceIn(2, 50)
    var avgGain = 0.0
    var avgLoss = 0.0
    var sumGain = 0.0
    var sumLoss = 0.0
    var overboughtDays = 0
    var oversoldDays = 0

    val enriched = points.mapIndexed { idx, pt ->
        val prev = if (pt.previousValueUsd > 0.0) pt.previousValueUsd
        else if (idx > 0) points[idx - 1].totalValueUsd
        else pt.totalValueUsd
        val diff = pt.totalValueUsd - prev
        val gain = if (diff > 0.0) diff else 0.0
        val loss = if (diff < 0.0) -diff else 0.0

        if (idx < win) {
            sumGain += gain
            sumLoss += loss
            avgGain = sumGain / (idx + 1).toDouble()
            avgLoss = sumLoss / (idx + 1).toDouble()
        } else {
            avgGain = (avgGain * (win - 1) + gain) / win.toDouble()
            avgLoss = (avgLoss * (win - 1) + loss) / win.toDouble()
        }

        val rsi = when {
            avgGain == 0.0 && avgLoss == 0.0 -> 50.0
            avgLoss == 0.0 -> 100.0
            else -> {
                val rs = avgGain / avgLoss
                ((100.0 - 100.0 / (1.0 + rs)) * 10.0).roundToInt() / 10.0
            }
        }
        if (rsi >= 70.0) overboughtDays++
        else if (rsi <= 30.0) oversoldDays++
        pt.copy(rsi = rsi)
    }
    val latest = enriched.last().rsi
    return enriched to PortfolioRsiSummary(
        latestRsi = latest,
        statusLabel = classifyPortfolioRsi(latest),
        overboughtDays = overboughtDays,
        oversoldDays = oversoldDays,
        period = win
    )
}

data class PortfolioVolatilityMetrics(
    val score: Int,
    val dailyStdDevPct: Double,
    val annualizedPct: Double,
    val sampleDays: Int,
    val tierLabel: String
)

data class AssetVolumePoint(
    val symbol: String,
    val buyVolumeUsd: Double,
    val sellVolumeUsd: Double,
    val buyCount: Int,
    val sellCount: Int
) {
    val totalVolumeUsd: Double get() = buyVolumeUsd + sellVolumeUsd
    val tradesCount: Int get() = buyCount + sellCount
}

/**
 * Aggregates recorded trade log volume per asset symbol, split by Buy and Sell,
 * over the selected N-day UTC window.
 */
fun buildAssetVolumeSeries(
    vaultState: VaultUiState,
    days: Int = 30,
    nowMs: Long = System.currentTimeMillis()
): List<AssetVolumePoint> {
    val safeDays = days.coerceIn(7, 90)
    val todayStartMs = (nowMs / DAY_MS) * DAY_MS
    val windowStartMs = todayStartMs - (safeDays - 1) * DAY_MS
    val windowEndMs = todayStartMs + DAY_MS - 1L

    data class Acc(var buyVol: Double = 0.0, var sellVol: Double = 0.0, var buys: Int = 0, var sells: Int = 0)
    val map = mutableMapOf<String, Acc>()

    vaultState.tradeLog.forEach { trade ->
        if (trade.timestampMs !in windowStartMs..windowEndMs) return@forEach
        if (!trade.notionalUsd.isFinite() || trade.notionalUsd <= 0.0) return@forEach
        val sym = trade.symbol.trim().uppercase(Locale.US)
        if (sym.isEmpty()) return@forEach
        val acc = map.getOrPut(sym) { Acc() }
        if (trade.side.equals("BUY", ignoreCase = true)) {
            acc.buyVol += trade.notionalUsd
            acc.buys++
        } else if (trade.side.equals("SELL", ignoreCase = true)) {
            acc.sellVol += trade.notionalUsd
            acc.sells++
        }
    }

    return map.entries
        .map { (sym, acc) ->
            AssetVolumePoint(
                symbol = sym,
                buyVolumeUsd = acc.buyVol,
                sellVolumeUsd = acc.sellVol,
                buyCount = acc.buys,
                sellCount = acc.sells
            )
        }
        .filter { it.totalVolumeUsd > 0.0 }
        .sortedWith(compareByDescending<AssetVolumePoint> { it.totalVolumeUsd }.thenBy { it.symbol })
}

/**
 * Computes a 0..100 Volatility Score from the sample standard deviation (Bessel's correction)
 * of daily portfolio returns over the supplied window (default 30 days).
 */
fun computePortfolioVolatility(points: List<PortfolioValuePoint>): PortfolioVolatilityMetrics {
    val dailyReturns = points.mapNotNull { pt ->
        if (pt.previousValueUsd > 0.0 && pt.totalValueUsd.isFinite()) {
            (pt.totalValueUsd - pt.previousValueUsd) / pt.previousValueUsd
        } else {
            null
        }
    }
    val n = dailyReturns.size
    if (n < 2) {
        return PortfolioVolatilityMetrics(
            score = 0,
            dailyStdDevPct = 0.0,
            annualizedPct = 0.0,
            sampleDays = n,
            tierLabel = "FLAT"
        )
    }
    val mean = dailyReturns.sum() / n.toDouble()
    val sumSq = dailyReturns.sumOf { r ->
        val d = r - mean
        d * d
    }
    val stdDev = sqrt(sumSq / (n - 1).toDouble())
    val dailyPct = stdDev * 100.0
    val annualizedPct = dailyPct * sqrt(365.0)
    val score = (dailyPct * 20.0).roundToInt().coerceIn(0, 100)
    val tier = when {
        dailyPct < 0.01 -> "FLAT"
        score < 25 -> "LOW"
        score < 55 -> "MODERATE"
        score < 80 -> "ELEVATED"
        else -> "HIGH"
    }
    return PortfolioVolatilityMetrics(
        score = score,
        dailyStdDevPct = dailyPct,
        annualizedPct = annualizedPct,
        sampleDays = n,
        tierLabel = tier
    )
}

/**
 * Projects a live exchange account snapshot (e.g. Live Kraken Pro) into a VaultUiState
 * so all portfolio charts, RSI/Bollinger/SMA overlays, daily P&L, volatility, drawdown,
 * and correlation analytics operate natively on real live balances without paper data bleed.
 */
fun projectLiveVaultStateForAnalytics(
    vaultState: VaultUiState,
    tradeState: TradeUiState?,
    tickers: List<MarketTicker>
): VaultUiState {
    if (tradeState?.executionMode != ExecutionMode.LIVE) return vaultState
    val liveSnap = tradeState.liveAccountSnapshot
    val tickerBySym = tickers.associateBy { it.symbol.uppercase(Locale.US) }

    val liveHoldings = liveSnap?.holdings.orEmpty().map { h ->
        val sym = h.symbol.uppercase(Locale.US)
        val t = tickerBySym[sym]
        val livePx = t?.priceUsd?.takeIf { it > 0.0 && it.isFinite() }
            ?: if (h.quantity > 0.0) h.valueUsd / h.quantity else 0.0
        val chg24h = t?.change24hPct?.takeIf { it.isFinite() && it > -99.0 && it < 500.0 } ?: 0.0
        val refEntryPx = if (livePx > 0.0) livePx / (1.0 + chg24h / 100.0) else 0.0
        com.example.data.local.PaperHoldingEntity(
            symbol = sym,
            quantity = h.quantity,
            avgEntryPrice = refEntryPx,
            updatedAtMs = liveSnap?.syncedAtMs ?: System.currentTimeMillis()
        )
    }

    var live24hDeltaUsd = 0.0
    var prevHoldingsTotalUsd = 0.0
    liveSnap?.holdings.orEmpty().forEach { h ->
        val t = tickerBySym[h.symbol.uppercase(Locale.US)]
        val chg = t?.change24hPct?.takeIf { it.isFinite() && it > -99.0 && it < 500.0 } ?: 0.0
        val prevVal = h.valueUsd / (1.0 + chg / 100.0)
        prevHoldingsTotalUsd += prevVal
        live24hDeltaUsd += (h.valueUsd - prevVal)
    }

    val cashUsd = (liveSnap?.availableCashUsd ?: 0.0).coerceAtLeast(0.0)
    val holdingsUsd = (liveSnap?.holdingsValueUsd ?: 0.0).coerceAtLeast(0.0)
    val totalEqUsd = (liveSnap?.totalEquityUsd ?: (cashUsd + holdingsUsd)).coerceAtLeast(0.0)
    val prevEqUsd = (cashUsd + prevHoldingsTotalUsd).coerceAtLeast(0.0)
    val dailyPct = if (prevEqUsd > 0.0) (live24hDeltaUsd / prevEqUsd) * 100.0 else 0.0

    val liveTradeLog = vaultState.tradeLog.filter { entry ->
        entry.strategyId.contains("LIVE", ignoreCase = true) ||
            entry.reason.contains("LIVE", ignoreCase = true) ||
            entry.reason.contains("KRAKEN", ignoreCase = true)
    }
    val cutoff24h = System.currentTimeMillis() - DAY_MS
    val realized24h = liveTradeLog
        .filter { it.timestampMs >= cutoff24h && it.side.equals("SELL", ignoreCase = true) }
        .sumOf { it.pnlUsd }

    return vaultState.copy(
        account = vaultState.account.copy(usdBalance = cashUsd),
        holdings = liveHoldings,
        tradeLog = liveTradeLog,
        totalPortfolioEquityUsd = totalEqUsd,
        holdingsValueUsd = holdingsUsd,
        dailyPnlUsd = live24hDeltaUsd,
        dailyPnlPct = dailyPct,
        unrealizedPnlUsd = live24hDeltaUsd,
        realizedTodayPnlUsd = realized24h,
        totalReturnUsd = live24hDeltaUsd
    )
}

/**
 * Reconstructs a real daily portfolio value series from the active account's current balances,
 * holdings, recorded trade log, and live ticker quotes, with 1-day lookback for accurate daily P&L.
 */
fun buildPortfolioValueSeries(
    vaultState: VaultUiState,
    tickers: List<MarketTicker>,
    days: Int = 14,
    nowMs: Long = System.currentTimeMillis()
): List<PortfolioValuePoint> {
    val safeDays = days.coerceIn(7, 90)
    val totalDays = safeDays + 1

    val utcTz = TimeZone.getTimeZone("UTC")
    val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = utcTz }
    val fullFmt = SimpleDateFormat("EEE, MMM d, yyyy", Locale.US).apply { timeZone = utcTz }
    val shortFmt = SimpleDateFormat("MMM d", Locale.US).apply { timeZone = utcTz }

    val todayStartMs = (nowMs / DAY_MS) * DAY_MS
    val dayStarts = LongArray(totalDays) { i -> todayStartMs - (totalDays - 1 - i) * DAY_MS }
    val dayIsoKeys = Array(totalDays) { i -> isoFmt.format(Date(dayStarts[i])) }
    val dayIndexByIso = dayIsoKeys.withIndex().associate { (idx, iso) -> iso to idx }

    val livePriceBySym = tickers.associate { it.symbol.uppercase(Locale.US) to it.priceUsd }
    val change24hBySym = tickers.associate { it.symbol.uppercase(Locale.US) to it.change24hPct }

    // Group recorded paper trades by UTC day and gather anchor prices per symbol
    val tradesByIso = mutableMapOf<String, MutableList<com.example.data.local.TradeLogEntity>>()
    val anchorsBySym = mutableMapOf<String, MutableList<Pair<Int, Double>>>()

    vaultState.tradeLog.forEach { trade ->
        val iso = isoFmt.format(Date(trade.timestampMs))
        tradesByIso.getOrPut(iso) { mutableListOf() }.add(trade)
        val sym = trade.symbol.uppercase(Locale.US)
        val idx = dayIndexByIso[iso]
        if (idx != null && trade.priceUsd > 0.0 && trade.priceUsd.isFinite()) {
            anchorsBySym.getOrPut(sym) { mutableListOf() }.add(idx to trade.priceUsd)
        }
    }

    // Walk backward from current cash and holdings to reconstruct daily end-of-day states
    var runningCash = vaultState.account.usdBalance.coerceAtLeast(0.0)
    val runningQty = mutableMapOf<String, Double>()
    vaultState.holdings.forEach { h ->
        if (h.quantity > 0.0) runningQty[h.symbol.uppercase(Locale.US)] = h.quantity
    }

    data class DayState(
        val epochDayMs: Long,
        val iso: String,
        val cashUsd: Double,
        val holdings: Map<String, Double>,
        val tradesCount: Int
    )

    val dayStates = arrayOfNulls<DayState>(totalDays)
    for (idx in (totalDays - 1) downTo 0) {
        val iso = dayIsoKeys[idx]
        val dayTrades = tradesByIso[iso].orEmpty()
        dayStates[idx] = DayState(
            epochDayMs = dayStarts[idx],
            iso = iso,
            cashUsd = runningCash.coerceAtLeast(0.0),
            holdings = runningQty.toMap(),
            tradesCount = dayTrades.size
        )
        // Undo this day's trades to derive the prior day's closing state
        dayTrades.forEach { t ->
            val sym = t.symbol.uppercase(Locale.US)
            val isBuy = t.side.equals("BUY", ignoreCase = true)
            if (isBuy) {
                runningCash += t.notionalUsd
                runningQty[sym] = ((runningQty[sym] ?: 0.0) - t.quantity).coerceAtLeast(0.0)
            } else {
                runningCash = (runningCash - t.notionalUsd).coerceAtLeast(0.0)
                runningQty[sym] = (runningQty[sym] ?: 0.0) + t.quantity
            }
        }
    }

    val avgEntryBySym = vaultState.holdings.associate { it.symbol.uppercase(Locale.US) to it.avgEntryPrice }
    val lastIdx = totalDays - 1

    fun estimatePrice(sym: String, idx: Int): Double {
        val live = livePriceBySym[sym]?.takeIf { it > 0.0 && it.isFinite() }
        if (idx == lastIdx && live != null) return live

        val pts = mutableListOf<Pair<Int, Double>>()
        anchorsBySym[sym]?.let { pts.addAll(it) }
        if (live != null) {
            val chg = change24hBySym[sym]
            if (chg != null && chg.isFinite() && chg > -99.0 && chg < 500.0) {
                val yesterdayPx = live / (1.0 + chg / 100.0)
                if (pts.none { it.first == lastIdx - 1 }) {
                    pts.add((lastIdx - 1) to yesterdayPx)
                }
            }
            pts.add(lastIdx to live)
        } else {
            avgEntryBySym[sym]?.takeIf { it > 0.0 }?.let { return it }
        }
        if (pts.isEmpty()) return avgEntryBySym[sym] ?: 0.0
        pts.sortBy { it.first }
        if (idx <= pts.first().first) return pts.first().second
        if (idx >= pts.last().first) return pts.last().second
        for (i in 0 until pts.lastIndex) {
            val (i0, p0) = pts[i]
            val (i1, p1) = pts[i + 1]
            if (idx == i0) return p0
            if (idx == i1) return p1
            if (idx in (i0 + 1) until i1) {
                val ratio = (idx - i0).toDouble() / (i1 - i0).toDouble()
                return p0 + (p1 - p0) * ratio
            }
        }
        return pts.last().second
    }

    val rawValues = DoubleArray(totalDays) { idx ->
        val st = dayStates[idx]!!
        if (idx == lastIdx) {
            vaultState.totalPortfolioEquityUsd
        } else {
            var holdVal = 0.0
            st.holdings.forEach { (sym, qty) ->
                if (qty > 0.0) holdVal += qty * estimatePrice(sym, idx)
            }
            (st.cashUsd + holdVal).coerceAtLeast(0.0)
        }
    }

    return (1 until totalDays).map { idx ->
        val st = dayStates[idx]!!
        val isToday = idx == lastIdx
        val value = rawValues[idx]
        val prev = rawValues[idx - 1].takeIf { it > 0.0 } ?: PAPER_BASELINE_USD
        val dailyPnl = if (isToday && abs(vaultState.dailyPnlUsd) > 0.001) {
            vaultState.dailyPnlUsd
        } else {
            value - prev
        }
        val dailyPct = if (isToday && abs(vaultState.dailyPnlPct) > 0.0001) {
            vaultState.dailyPnlPct
        } else if (prev > 0.0) {
            ((value - prev) / prev) * 100.0
        } else {
            0.0
        }
        val dt = Date(st.epochDayMs)
        PortfolioValuePoint(
            epochDayMs = st.epochDayMs,
            dateIso = st.iso,
            fullDateLabel = fullFmt.format(dt),
            shortDateLabel = shortFmt.format(dt),
            totalValueUsd = value,
            previousValueUsd = prev,
            dailyPnlUsd = dailyPnl,
            dailyPnlPct = dailyPct,
            tradesCount = st.tradesCount,
            isToday = isToday
        )
    }
}

@Composable
fun PortfolioValueLineChart(
    vaultState: VaultUiState,
    tickers: List<MarketTicker>,
    showExtendedAnalytics: Boolean = false,
    onSaveCloudStrategy: ((symbol: String, dcaUsd: Double, cadenceDays: Int, trailPct: Double, tpPct: Double) -> Unit)? = null,
    isLiveMode: Boolean = false,
    venueLabel: String = "KRAKEN",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val rangeOptions = remember { listOf(7, 14, 30) }
    var selectedRange by remember { mutableStateOf(30) }
    var hoveredIndex by remember { mutableStateOf<Int?>(null) }
    var pinnedIndex by remember { mutableStateOf<Int?>(null) }
    var showRsiOverlay by remember { mutableStateOf(true) }
    var showBollingerOverlay by remember { mutableStateOf(true) }
    var showMaOverlay by remember { mutableStateOf(false) }

    val (points, rsiSummary) = remember(
        vaultState.account.usdBalance,
        vaultState.totalPortfolioEquityUsd,
        vaultState.dailyPnlUsd,
        vaultState.holdings,
        vaultState.tradeLog,
        tickers,
        selectedRange
    ) {
        attachPortfolioRsi(buildPortfolioValueSeries(vaultState, tickers, selectedRange), period = 14)
    }

    if (points.size < 2) return

    val volatility = remember(points) { computePortfolioVolatility(points) }
    val overlaySeries = remember(points) { PortfolioAnalyticsEngine.computeOverlaySeries(points) }
    val drawdownSummary = remember(points) { PortfolioAnalyticsEngine.computeDrawdownAndRatios(points) }
    val heldSymbols = remember(vaultState.holdings) { vaultState.holdings.map { it.symbol.uppercase(Locale.US) }.toSet() }
    val correlationMatrix = remember(tickers, heldSymbols) {
        PortfolioAnalyticsEngine.computeCorrelationMatrix(tickers, heldSymbols, maxAssets = 6)
    }
    val volatilityHeatmap = remember(
        vaultState.account.usdBalance,
        vaultState.totalPortfolioEquityUsd,
        vaultState.dailyPnlUsd,
        vaultState.holdings,
        vaultState.tradeLog,
        tickers,
        points,
        selectedRange
    ) {
        val thirtyDaySeries = if (selectedRange == 30) {
            points
        } else {
            buildPortfolioValueSeries(vaultState, tickers, 30)
        }
        buildPortfolioVolatilityHeatmap(thirtyDaySeries, rollingWindow = 5)
    }
    val assetVolume = remember(vaultState.tradeLog, selectedRange) {
        buildAssetVolumeSeries(vaultState, selectedRange)
    }
    val activeIndex = (hoveredIndex ?: pinnedIndex)?.coerceIn(0, points.lastIndex)
    val inspectedPoint = activeIndex?.let { points[it] }
    val firstVal = points.first().totalValueUsd
    val lastVal = points.last().totalValueUsd
    val netUp = lastVal >= firstVal
    val lineColor = if (netUp) LgColors.Turquoise else LgColors.Crimson
    val rsiLineColor = Color(0xFFA78BFA)
    val rsiAccentColor = when (rsiSummary.statusLabel) {
        "OVERBOUGHT" -> LgColors.Crimson
        "OVERSOLD" -> LgColors.Turquoise
        "BULLISH" -> LgColors.Turquoise
        "BEARISH" -> LgColors.GoldBright
        else -> rsiLineColor
    }

    val baselineAnchor = if (isLiveMode) points.first().totalValueUsd else PAPER_BASELINE_USD
    val minVal = remember(points, baselineAnchor) { minOf(points.minOf { it.totalValueUsd }, baselineAnchor) }
    val maxVal = remember(points, baselineAnchor) { maxOf(points.maxOf { it.totalValueUsd }, baselineAnchor) }
    val rawSpan = maxVal - minVal
    val minFallbackPad = if (isLiveMode) (maxVal * 0.05).coerceAtLeast(1.0) else 250.0
    val pad = if (rawSpan > 0.5) rawSpan * 0.22 else minFallbackPad
    val domainMin = (minVal - pad).coerceAtLeast(0.0)
    val domainMax = maxVal + pad
    val domainSpan = (domainMax - domainMin).coerceAtLeast(1.0)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(LgColors.ObsidianBg.copy(alpha = 0.75f))
            .border(1.dp, LgColors.BorderHairline, RoundedCornerShape(12.dp))
            .padding(12.dp)
            .testTag("portfolio_value_line_chart"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header + Range Switcher
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isLiveMode) "LIVE $venueLabel PORTFOLIO CURVE" else "PORTFOLIO VALUE CURVE",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isLiveMode) LgColors.Turquoise else LgColors.GoldBright,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (inspectedPoint != null) {
                        "Inspecting ${inspectedPoint.fullDateLabel}"
                    } else {
                        "Hover or drag chart for daily P&L & RSI tooltip"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.InkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                rangeOptions.forEach { d ->
                    val isSelected = selectedRange == d
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSelected) LgColors.Turquoise.copy(alpha = 0.18f) else LgColors.ElevatedSlate.copy(alpha = 0.6f),
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) LgColors.Turquoise.copy(alpha = 0.6f) else LgColors.BorderHairline
                        ),
                        modifier = Modifier
                            .clickable {
                                selectedRange = d
                                hoveredIndex = null
                                pinnedIndex = null
                            }
                            .testTag("portfolio_chart_range_${d}d")
                    ) {
                        Text(
                            text = "${d}D",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) LgColors.Turquoise else LgColors.InkMuted,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // RSI (14), Bollinger Bands & SMA/EMA Overlay Toggles
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(LgColors.ElevatedSlate.copy(alpha = 0.45f))
                .border(
                    1.dp,
                    if (showRsiOverlay || showBollingerOverlay || showMaOverlay) rsiLineColor.copy(alpha = 0.4f) else LgColors.BorderHairline,
                    RoundedCornerShape(8.dp)
                )
                .padding(horizontal = 9.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (showRsiOverlay) rsiLineColor.copy(alpha = 0.2f) else LgColors.ObsidianBg.copy(alpha = 0.7f),
                        border = BorderStroke(
                            1.dp,
                            if (showRsiOverlay) rsiLineColor.copy(alpha = 0.65f) else LgColors.BorderHairline
                        ),
                        modifier = Modifier
                            .clickable { showRsiOverlay = !showRsiOverlay }
                            .testTag("portfolio_chart_rsi_toggle")
                    ) {
                        Text(
                            text = if (showRsiOverlay) "RSI: ON" else "RSI: OFF",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (showRsiOverlay) rsiLineColor else LgColors.InkMuted,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (showBollingerOverlay) LgColors.CyanGlow.copy(alpha = 0.2f) else LgColors.ObsidianBg.copy(alpha = 0.7f),
                        border = BorderStroke(
                            1.dp,
                            if (showBollingerOverlay) LgColors.CyanGlow.copy(alpha = 0.65f) else LgColors.BorderHairline
                        ),
                        modifier = Modifier
                            .clickable { showBollingerOverlay = !showBollingerOverlay }
                            .testTag("portfolio_chart_bb_toggle")
                    ) {
                        Text(
                            text = if (showBollingerOverlay) "BB(20): ON" else "BB(20): OFF",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (showBollingerOverlay) LgColors.CyanGlow else LgColors.InkMuted,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (showMaOverlay) LgColors.GoldBright.copy(alpha = 0.2f) else LgColors.ObsidianBg.copy(alpha = 0.7f),
                        border = BorderStroke(
                            1.dp,
                            if (showMaOverlay) LgColors.GoldBright.copy(alpha = 0.65f) else LgColors.BorderHairline
                        ),
                        modifier = Modifier
                            .clickable { showMaOverlay = !showMaOverlay }
                            .testTag("portfolio_chart_ma_toggle")
                    ) {
                        Text(
                            text = if (showMaOverlay) "SMA/EMA: ON" else "SMA/EMA: OFF",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (showMaOverlay) LgColors.GoldBright else LgColors.InkMuted,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
                StatusPill(
                    text = rsiSummary.statusLabel,
                    color = rsiAccentColor
                )
            }
            Text(
                text = "RSI ${"%.1f".format(rsiSummary.latestRsi)} (OB:${rsiSummary.overboughtDays}d OS:${rsiSummary.oversoldDays}d) · MaxDD -${"%.1f".format(drawdownSummary.maxDrawdownPct)}% · Sharpe ${"%.2f".format(drawdownSummary.sharpeRatio)}",
                style = MaterialTheme.typography.labelSmall,
                color = LgColors.InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("portfolio_rsi_summary_text")
            )
        }

        // Volatility Score & Adjusted Return Analytics Strip
        PortfolioVolatilityCard(
            volatility = volatility,
            windowDays = selectedRange,
            totalReturnUsd = vaultState.totalReturnUsd
        )

        // Custom Interactive Tooltip Card (rendered cleanly on hover/touch/pin)
        if (inspectedPoint != null) {
            PortfolioTooltipCard(
                point = inspectedPoint,
                isPinned = pinnedIndex != null && hoveredIndex == null,
                showRsiOverlay = showRsiOverlay,
                onDismiss = {
                    hoveredIndex = null
                    pinnedIndex = null
                }
            )
        }

        // Interactive Canvas with Hover + Touch Scrubbing + Tap Pinning
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(152.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(points) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull() ?: continue
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val frac = (change.position.x / w).coerceIn(0f, 1f)
                                val idx = (frac * points.lastIndex).roundToInt().coerceIn(0, points.lastIndex)

                                when (event.type) {
                                    PointerEventType.Enter,
                                    PointerEventType.Move -> {
                                        hoveredIndex = idx
                                        if (change.pressed) {
                                            pinnedIndex = idx
                                        }
                                    }
                                    PointerEventType.Press -> {
                                        hoveredIndex = idx
                                        pinnedIndex = if (pinnedIndex == idx) null else idx
                                    }
                                    PointerEventType.Exit -> {
                                        hoveredIndex = null
                                    }
                                    PointerEventType.Release -> {
                                        // Keep pinnedIndex if tapped/dragged so mobile users can read the tooltip
                                        hoveredIndex = null
                                    }
                                    else -> Unit
                                }
                            }
                        }
                    }
                    .testTag("portfolio_value_chart_canvas")
            ) {
                val w = size.width
                val h = size.height
                val padTop = 10f
                val padBottom = 10f
                val chartH = (h - padTop - padBottom).coerceAtLeast(1f)

                fun xFor(i: Int): Float = (i.toFloat() / points.lastIndex.coerceAtLeast(1)) * w
                fun yFor(v: Double): Float {
                    val frac = ((v - domainMin) / domainSpan).toFloat().coerceIn(0f, 1f)
                    return padTop + chartH * (1f - frac)
                }
                fun yForRsi(rsi: Double): Float {
                    val frac = (rsi / 100.0).toFloat().coerceIn(0f, 1f)
                    return padTop + chartH * (1f - frac)
                }

                // RSI Overbought (>=70) and Oversold (<=30) shaded bands
                if (showRsiOverlay) {
                    val yOb = yForRsi(70.0)
                    val yOs = yForRsi(30.0)
                    drawRect(
                        color = LgColors.Crimson.copy(alpha = 0.08f),
                        topLeft = Offset(0f, padTop),
                        size = Size(w, (yOb - padTop).coerceAtLeast(0f))
                    )
                    drawRect(
                        color = LgColors.Turquoise.copy(alpha = 0.08f),
                        topLeft = Offset(0f, yOs),
                        size = Size(w, (h - padBottom - yOs).coerceAtLeast(0f))
                    )
                    drawLine(
                        color = LgColors.Crimson.copy(alpha = 0.55f),
                        start = Offset(0f, yOb),
                        end = Offset(w, yOb),
                        strokeWidth = 1.2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    )
                    drawLine(
                        color = LgColors.Turquoise.copy(alpha = 0.55f),
                        start = Offset(0f, yOs),
                        end = Offset(w, yOs),
                        strokeWidth = 1.2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    )
                }

                // Subtle horizontal gridlines
                for (g in 1..3) {
                    val gy = padTop + (chartH / 4f) * g
                    drawLine(
                        color = LgColors.BorderHairline.copy(alpha = 0.4f),
                        start = Offset(0f, gy),
                        end = Offset(w, gy),
                        strokeWidth = 1f
                    )
                }

                // Gold dashed starting-capital baseline ($10,000)
                val baselineY = yFor(PAPER_BASELINE_USD)
                drawLine(
                    color = LgColors.Gold.copy(alpha = 0.65f),
                    start = Offset(0f, baselineY),
                    end = Offset(w, baselineY),
                    strokeWidth = 1.4f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                )

                // Area fill & line path
                val linePath = Path()
                val fillPath = Path()
                points.forEachIndexed { idx, pt ->
                    val x = xFor(idx)
                    val y = yFor(pt.totalValueUsd)
                    if (idx == 0) {
                        linePath.moveTo(x, y)
                        fillPath.moveTo(x, h - padBottom)
                        fillPath.lineTo(x, y)
                    } else {
                        linePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                }
                fillPath.lineTo(w, h - padBottom)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(lineColor.copy(alpha = 0.24f), Color.Transparent)
                    )
                )

                // Bollinger Bands (20, 2σ) shaded channel + boundary lines
                if (showBollingerOverlay && overlaySeries.size == points.size) {
                    val bbUpperPath = Path()
                    val bbLowerPath = Path()
                    val bbFillPath = Path()
                    overlaySeries.forEachIndexed { idx, ov ->
                        val bx = xFor(idx)
                        val uy = yFor(ov.bbUpper)
                        val ly = yFor(ov.bbLower)
                        if (idx == 0) {
                            bbUpperPath.moveTo(bx, uy)
                            bbLowerPath.moveTo(bx, ly)
                            bbFillPath.moveTo(bx, uy)
                        } else {
                            bbUpperPath.lineTo(bx, uy)
                            bbLowerPath.lineTo(bx, ly)
                            bbFillPath.lineTo(bx, uy)
                        }
                    }
                    for (idx in overlaySeries.lastIndex downTo 0) {
                        bbFillPath.lineTo(xFor(idx), yFor(overlaySeries[idx].bbLower))
                    }
                    bbFillPath.close()
                    drawPath(
                        path = bbFillPath,
                        color = LgColors.CyanGlow.copy(alpha = 0.08f)
                    )
                    drawPath(
                        path = bbUpperPath,
                        color = LgColors.CyanGlow.copy(alpha = 0.55f),
                        style = Stroke(width = 1.2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 5f), 0f))
                    )
                    drawPath(
                        path = bbLowerPath,
                        color = LgColors.CyanGlow.copy(alpha = 0.55f),
                        style = Stroke(width = 1.2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 5f), 0f))
                    )
                }

                // SMA(10) & EMA(12) moving average lines
                if (showMaOverlay && overlaySeries.size == points.size) {
                    val smaPath = Path()
                    val emaPath = Path()
                    overlaySeries.forEachIndexed { idx, ov ->
                        val mx = xFor(idx)
                        val sy = yFor(ov.sma10)
                        val ey = yFor(ov.ema12)
                        if (idx == 0) {
                            smaPath.moveTo(mx, sy)
                            emaPath.moveTo(mx, ey)
                        } else {
                            smaPath.lineTo(mx, sy)
                            emaPath.lineTo(mx, ey)
                        }
                    }
                    drawPath(
                        path = smaPath,
                        color = LgColors.GoldBright.copy(alpha = 0.85f),
                        style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawPath(
                        path = emaPath,
                        color = Color(0xFF38BDF8).copy(alpha = 0.85f),
                        style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 4f), 0f))
                    )
                }

                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                // RSI (14) Overlay dashed line & Overbought/Oversold signal dots
                if (showRsiOverlay) {
                    val rsiPath = Path()
                    points.forEachIndexed { idx, pt ->
                        val rx = xFor(idx)
                        val ry = yForRsi(pt.rsi)
                        if (idx == 0) rsiPath.moveTo(rx, ry) else rsiPath.lineTo(rx, ry)
                    }
                    drawPath(
                        path = rsiPath,
                        color = rsiLineColor.copy(alpha = 0.92f),
                        style = Stroke(
                            width = 1.8.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 7f), 0f)
                        )
                    )
                    points.forEachIndexed { idx, pt ->
                        if (pt.rsi >= 70.0 || pt.rsi <= 30.0) {
                            val rx = xFor(idx)
                            val ry = yForRsi(pt.rsi)
                            drawCircle(
                                color = LgColors.ObsidianBg,
                                radius = 4.6f,
                                center = Offset(rx, ry)
                            )
                            drawCircle(
                                color = if (pt.rsi >= 70.0) LgColors.Crimson else LgColors.Turquoise,
                                radius = 3.1f,
                                center = Offset(rx, ry)
                            )
                        }
                    }
                }

                // Trade execution dots & latest dot
                points.forEachIndexed { idx, pt ->
                    if (pt.tradesCount > 0 || pt.isToday) {
                        val cx = xFor(idx)
                        val cy = yFor(pt.totalValueUsd)
                        drawCircle(
                            color = LgColors.ObsidianBg,
                            radius = if (pt.isToday) 5.5f else 4.5f,
                            center = Offset(cx, cy)
                        )
                        drawCircle(
                            color = if (pt.isToday) LgColors.Turquoise else LgColors.GoldBright,
                            radius = if (pt.isToday) 3.8f else 3f,
                            center = Offset(cx, cy)
                        )
                    }
                }

                // Active crosshair + highlighted point dot on hover/touch
                if (activeIndex != null) {
                    val pt = points[activeIndex]
                    val ax = xFor(activeIndex)
                    val ay = yFor(pt.totalValueUsd)
                    drawLine(
                        color = LgColors.GoldBright.copy(alpha = 0.85f),
                        start = Offset(ax, padTop),
                        end = Offset(ax, h - padBottom),
                        strokeWidth = 1.6f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                    )
                    if (showRsiOverlay) {
                        val ary = yForRsi(pt.rsi)
                        drawCircle(
                            color = LgColors.ObsidianBg,
                            radius = 6f,
                            center = Offset(ax, ary)
                        )
                        drawCircle(
                            color = rsiLineColor,
                            radius = 4f,
                            center = Offset(ax, ary)
                        )
                    }
                    drawCircle(
                        color = LgColors.GoldBright.copy(alpha = 0.28f),
                        radius = 12f,
                        center = Offset(ax, ay)
                    )
                    drawCircle(
                        color = LgColors.ObsidianBg,
                        radius = 7f,
                        center = Offset(ax, ay)
                    )
                    drawCircle(
                        color = LgColors.GoldBright,
                        radius = 5f,
                        center = Offset(ax, ay)
                    )
                }
            }
        }

        // X-axis date ticks (Start · Mid · Today)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = points.first().shortDateLabel,
                style = MaterialTheme.typography.labelSmall,
                color = LgColors.InkMuted
            )
            Text(
                text = points[points.size / 2].shortDateLabel,
                style = MaterialTheme.typography.labelSmall,
                color = LgColors.InkMuted
            )
            Text(
                text = "${points.last().shortDateLabel} (Today)",
                style = MaterialTheme.typography.labelSmall,
                color = LgColors.Turquoise
            )
        }

        if (showExtendedAnalytics) {
            // 30-Day Daily Standard Deviation Volatility Heatmap
            VolatilityHeatmapCard(
                summary = volatilityHeatmap
            )

            // Max Drawdown & Risk Ratios (Sharpe / Sortino)
            DrawdownAndRatiosCard(
                summary = drawdownSummary
            )

            // Asset Correlation Heatmap (Concentration & Diversification Check)
            AssetCorrelationHeatmapCard(
                result = correlationMatrix
            )

            // DCA & Trailing Stop-Loss / Take-Profit Strategy Simulator
            DcaTrailingStopSimulatorCard(
                tickers = tickers,
                onSaveCloudStrategy = onSaveCloudStrategy
            )

            // Volume by Asset Stacked Bar Chart (Buys vs Sells over selected window)
            VolumeByAssetBarChart(
                items = assetVolume,
                windowDays = selectedRange
            )

            // One-Tap CSV Ledger & Executive P&L Risk Report Export
            PortfolioExportActionBar(
                onExportCsv = {
                    val csv = PortfolioAnalyticsEngine.buildTradeLedgerCsv(vaultState, volatility, drawdownSummary)
                    PortfolioAnalyticsEngine.launchShareText(
                        context = context,
                        subject = "LG Digital Trade Ledger (CSV)",
                        mimeType = "text/csv",
                        body = csv
                    )
                },
                onExportReport = {
                    val report = PortfolioAnalyticsEngine.buildPerformanceReportText(vaultState, volatility, drawdownSummary)
                    PortfolioAnalyticsEngine.launchShareText(
                        context = context,
                        subject = "LG Digital Portfolio Performance & Risk Report",
                        mimeType = "text/plain",
                        body = report
                    )
                }
            )
        }
    }
}

@Composable
private fun PortfolioTooltipCard(
    point: PortfolioValuePoint,
    isPinned: Boolean,
    showRsiOverlay: Boolean = true,
    onDismiss: () -> Unit
) {
    val isDailyUp = point.dailyPnlUsd > 0.0
    val isDailyDown = point.dailyPnlUsd < 0.0
    val dailyColor = when {
        isDailyUp -> LgColors.Turquoise
        isDailyDown -> LgColors.Crimson
        else -> LgColors.InkSecondary
    }
    val signedDelta = (if (point.dailyPnlUsd > 0.0) "+" else "") + Formatters.formatUsd(point.dailyPnlUsd)
    val pctArrow = when {
        isDailyUp -> "▲"
        isDailyDown -> "▼"
        else -> "•"
    }
    val signedPct = "$pctArrow ${Formatters.formatPct(point.dailyPnlPct)}"

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = LgColors.ElevatedSlate.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, LgColors.GoldBright.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("portfolio_value_tooltip_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Exact Date Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = point.fullDateLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = LgColors.GoldBright,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("tooltip_exact_date")
                    )
                    Text(
                        text = "UTC · ${point.dateIso}" + if (point.isToday) " · LIVE" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = LgColors.InkMuted
                    )
                }
                if (isPinned) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(LgColors.ObsidianBg.copy(alpha = 0.7f))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Clear pinned tooltip",
                            tint = LgColors.InkSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Total Value + Daily P&L Change Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "TOTAL VALUE",
                        style = MaterialTheme.typography.labelSmall,
                        color = LgColors.InkMuted
                    )
                    Text(
                        text = Formatters.formatUsd(point.totalValueUsd),
                        style = MaterialTheme.typography.titleMedium,
                        color = LgColors.InkPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("tooltip_total_value")
                    )
                }

                Spacer(modifier = Modifier.size(8.dp))

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = dailyColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, dailyColor.copy(alpha = 0.45f)),
                    modifier = Modifier.widthIn(min = 124.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = if (isDailyDown) Icons.AutoMirrored.Filled.TrendingDown else Icons.AutoMirrored.Filled.TrendingUp,
                                contentDescription = null,
                                tint = dailyColor,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "DAILY P&L",
                                style = MaterialTheme.typography.labelSmall,
                                color = dailyColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = signedDelta,
                            style = MaterialTheme.typography.labelLarge,
                            color = dailyColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("tooltip_daily_pnl")
                        )
                        Text(
                            text = signedPct,
                            style = MaterialTheme.typography.labelSmall,
                            color = dailyColor
                        )
                    }
                }
            }

            // RSI (14) Momentum Reading when overlay is enabled
            if (showRsiOverlay) {
                val rsiLabel = classifyPortfolioRsi(point.rsi)
                val rsiColor = when (rsiLabel) {
                    "OVERBOUGHT" -> LgColors.Crimson
                    "OVERSOLD", "BULLISH" -> LgColors.Turquoise
                    "BEARISH" -> LgColors.GoldBright
                    else -> Color(0xFFA78BFA)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(rsiColor.copy(alpha = 0.1f))
                        .border(1.dp, rsiColor.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "RSI (14): ${"%.1f".format(point.rsi)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = rsiColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("tooltip_rsi_value")
                    )
                    StatusPill(
                        text = rsiLabel,
                        color = rsiColor
                    )
                }
            }

            // Prior Close & Daily Orders Footer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Prior Close: ${Formatters.formatUsd(point.previousValueUsd)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.InkSecondary
                )
                Text(
                    text = if (point.tradesCount == 1) "1 order executed" else "${point.tradesCount} orders executed",
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.InkMuted
                )
            }
        }
    }
}

@Composable
private fun PortfolioVolatilityCard(
    volatility: PortfolioVolatilityMetrics,
    windowDays: Int,
    totalReturnUsd: Double = 0.0
) {
    val targetAccentColor = when (volatility.tierLabel) {
        "HIGH" -> LgColors.Crimson
        "ELEVATED" -> LgColors.AmberWarn
        "MODERATE" -> LgColors.GoldBright
        else -> LgColors.Turquoise
    }
    val targetProgress = if (volatility.score > 0) {
        (volatility.score / 100f).coerceIn(0.06f, 1f)
    } else {
        0f
    }
    val accentColor by animateColorAsState(
        targetValue = targetAccentColor,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "volatilityAccentColor"
    )
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing),
        label = "volatilityMeterProgress"
    )

    val hasVol = volatility.score > 0
    val pnlPerVolPoint = if (hasVol) totalReturnUsd / volatility.score.toDouble() else 0.0
    val totalReturnPct = (totalReturnUsd / PAPER_BASELINE_USD) * 100.0
    val sigmaDenom = if (volatility.dailyStdDevPct > 0.0) volatility.dailyStdDevPct else volatility.score / 20.0
    val returnToSigma = if (hasVol && sigmaDenom > 0.0) totalReturnPct / sigmaDenom else 0.0
    val adjColor = when {
        !hasVol -> LgColors.InkMuted
        pnlPerVolPoint > 0.0 -> LgColors.Turquoise
        pnlPerVolPoint < 0.0 -> LgColors.Crimson
        else -> LgColors.InkSecondary
    }
    val adjHeadline = if (hasVol) {
        val prefix = if (pnlPerVolPoint > 0.0) "+" else ""
        "$prefix${Formatters.formatUsd(pnlPerVolPoint)}/pt"
    } else {
        "—"
    }
    val adjRatioText = if (hasVol) {
        val prefix = if (returnToSigma > 0.0) "+" else ""
        "Ret/σ $prefix${"%.2f".format(returnToSigma)}×"
    } else {
        "Ret/σ —"
    }

    var alertEnabled by remember { mutableStateOf(true) }
    var alertThreshold by remember { mutableStateOf(55) }
    var alertArmed by remember { mutableStateOf(true) }
    var showAlertBanner by remember { mutableStateOf(false) }

    val isBreached = alertEnabled && volatility.score > alertThreshold
    LaunchedEffect(alertEnabled, alertThreshold, volatility.score) {
        if (!alertEnabled) {
            showAlertBanner = false
        } else if (volatility.score > alertThreshold && alertArmed) {
            showAlertBanner = true
            alertArmed = false
        } else if (volatility.score <= alertThreshold) {
            alertArmed = true
            showAlertBanner = false
        }
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = LgColors.ElevatedSlate.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, if (isBreached) LgColors.Crimson.copy(alpha = 0.7f) else accentColor.copy(alpha = 0.42f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("portfolio_volatility_score_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "VOLATILITY SCORE (${windowDays}D σ)",
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.InkMuted,
                    fontWeight = FontWeight.Bold
                )
                StatusPill(
                    text = volatility.tierLabel,
                    color = accentColor
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = "${volatility.score}/100",
                    style = MaterialTheme.typography.titleMedium,
                    color = LgColors.InkPrimary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("portfolio_volatility_score_value")
                )
                Text(
                    text = "σ ${"%.2f".format(volatility.dailyStdDevPct)}%/day · ${"%.1f".format(volatility.annualizedPct)}% ann.",
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("portfolio_volatility_stddev_text")
                )
            }
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = accentColor,
                trackColor = LgColors.BorderHairline.copy(alpha = 0.55f)
            )
            // Automated Risk Threshold Alert Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (alertEnabled) LgColors.GoldBright.copy(alpha = 0.16f) else LgColors.ObsidianBg.copy(alpha = 0.6f),
                        border = BorderStroke(
                            1.dp,
                            if (alertEnabled) LgColors.GoldBright.copy(alpha = 0.55f) else LgColors.BorderHairline
                        ),
                        modifier = Modifier
                            .clickable {
                                alertEnabled = !alertEnabled
                                if (alertEnabled) alertArmed = true
                            }
                            .testTag("volatility_alert_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = "Toggle volatility threshold alert",
                                tint = if (alertEnabled) LgColors.GoldBright else LgColors.InkMuted,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = if (alertEnabled) "Alert > $alertThreshold" else "Alert Off",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (alertEnabled) LgColors.GoldBright else LgColors.InkMuted,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (alertEnabled) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = LgColors.ObsidianBg.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, LgColors.BorderHairline),
                            modifier = Modifier
                                .clickable {
                                    alertThreshold = (alertThreshold - 5).coerceAtLeast(10)
                                    alertArmed = true
                                }
                                .testTag("volatility_threshold_minus")
                        ) {
                            Text(
                                text = "-5",
                                style = MaterialTheme.typography.labelSmall,
                                color = LgColors.InkSecondary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = LgColors.ObsidianBg.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, LgColors.BorderHairline),
                            modifier = Modifier
                                .clickable {
                                    alertThreshold = (alertThreshold + 5).coerceAtMost(95)
                                    alertArmed = true
                                }
                                .testTag("volatility_threshold_plus")
                        ) {
                            Text(
                                text = "+5",
                                style = MaterialTheme.typography.labelSmall,
                                color = LgColors.InkSecondary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                StatusPill(
                    text = when {
                        !alertEnabled -> "MUTED"
                        isBreached -> "BREACHED"
                        else -> "ARMED"
                    },
                    color = when {
                        !alertEnabled -> LgColors.InkMuted
                        isBreached -> LgColors.Crimson
                        else -> LgColors.Turquoise
                    }
                )
            }
            AnimatedVisibility(visible = showAlertBanner) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = LgColors.Crimson.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, LgColors.AmberWarn.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("volatility_alert_toast_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "HIGH-VOLATILITY ALERT",
                                style = MaterialTheme.typography.labelSmall,
                                color = LgColors.AmberWarn,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Score ${volatility.score}/100 exceeded $alertThreshold (${"%.2f".format(volatility.dailyStdDevPct)}%/day). Consider rebalancing risk.",
                                style = MaterialTheme.typography.labelSmall,
                                color = LgColors.InkPrimary
                            )
                        }
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Dismiss volatility alert",
                            tint = LgColors.InkSecondary,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { showAlertBanner = false }
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ADJUSTED RETURN",
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.InkMuted
                )
                Text(
                    text = "$adjHeadline · $adjRatioText",
                    style = MaterialTheme.typography.labelSmall,
                    color = adjColor,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("portfolio_adjusted_return_value")
                )
            }
        }
    }
}

@Composable
fun VolumeByAssetBarChart(
    items: List<AssetVolumePoint>,
    windowDays: Int
) {
    var selectedSymbol by remember(items, windowDays) { mutableStateOf<String?>(null) }
    val totalBuy = remember(items) { items.sumOf { it.buyVolumeUsd } }
    val totalSell = remember(items) { items.sumOf { it.sellVolumeUsd } }
    val totalAll = totalBuy + totalSell
    val visibleItems = remember(items) { items.take(8) }
    val maxVol = remember(visibleItems) { visibleItems.maxOfOrNull { it.totalVolumeUsd } ?: 0.0 }
    val selectedItem = selectedSymbol?.let { sym -> visibleItems.firstOrNull { it.symbol == sym } }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(LgColors.ElevatedSlate.copy(alpha = 0.5f))
            .border(1.dp, LgColors.BorderHairline.copy(alpha = 0.8f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 9.dp)
            .testTag("volume_by_asset_bar_chart"),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "VOLUME BY ASSET (${windowDays}D)",
                style = MaterialTheme.typography.labelSmall,
                color = LgColors.GoldBright,
                fontWeight = FontWeight.Bold
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(LgColors.Turquoise)
                    )
                    Text("Buy", style = MaterialTheme.typography.labelSmall, color = LgColors.InkSecondary)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(LgColors.Crimson)
                    )
                    Text("Sell", style = MaterialTheme.typography.labelSmall, color = LgColors.InkSecondary)
                }
            }
        }

        if (visibleItems.isEmpty() || maxVol <= 0.0) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No trade volume in the last ${windowDays}D — place a buy or sell to compare asset activity.",
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.InkMuted
                )
            }
            return
        }

        if (selectedItem != null) {
            val share = if (totalAll > 0.0) (selectedItem.totalVolumeUsd / totalAll) * 100.0 else 0.0
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = LgColors.ObsidianBg.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, LgColors.GoldBright.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("volume_by_asset_tooltip")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        CoinAvatar(symbol = selectedItem.symbol, size = 22.dp)
                        Column {
                            Text(
                                text = "${selectedItem.symbol} · ${Formatters.formatCompactUsd(selectedItem.totalVolumeUsd)} (${"%.0f".format(share)}%)",
                                style = MaterialTheme.typography.labelSmall,
                                color = LgColors.GoldBright,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Buy ${Formatters.formatCompactUsd(selectedItem.buyVolumeUsd)} (${selectedItem.buyCount}) · Sell ${Formatters.formatCompactUsd(selectedItem.sellVolumeUsd)} (${selectedItem.sellCount})",
                                style = MaterialTheme.typography.labelSmall,
                                color = LgColors.InkSecondary
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Clear selected asset",
                        tint = LgColors.InkMuted,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { selectedSymbol = null }
                    )
                }
            }
        }

        // Stacked Buy (Turquoise) + Sell (Crimson) Bar Chart per Asset
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(98.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            visibleItems.forEach { item ->
                val isSelected = selectedSymbol == item.symbol
                val buyFrac = (item.buyVolumeUsd / maxVol).toFloat().coerceIn(0f, 1f)
                val sellFrac = (item.sellVolumeUsd / maxVol).toFloat().coerceIn(0f, 1f)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            selectedSymbol = if (isSelected) null else item.symbol
                        }
                        .testTag("asset_volume_bar_${item.symbol}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Text(
                        text = Formatters.formatCompactUsd(item.totalVolumeUsd),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) LgColors.GoldBright else LgColors.InkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.72f)
                            .height(62.dp)
                            .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                            .background(LgColors.ObsidianBg.copy(alpha = 0.55f))
                            .border(
                                width = if (isSelected) 1.2.dp else 0.5.dp,
                                color = if (isSelected) LgColors.GoldBright else LgColors.BorderHairline.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp)
                            ),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            if (sellFrac > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height((62f * sellFrac).coerceAtLeast(3f).dp)
                                        .background(LgColors.Crimson)
                                )
                            }
                            if (buyFrac > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height((62f * buyFrac).coerceAtLeast(3f).dp)
                                        .background(LgColors.Turquoise)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    CoinAvatar(symbol = item.symbol, size = 18.dp)
                    Text(
                        text = item.symbol,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) LgColors.GoldBright else LgColors.InkPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

