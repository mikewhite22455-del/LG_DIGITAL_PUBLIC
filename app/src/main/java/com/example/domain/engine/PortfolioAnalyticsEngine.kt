package com.example.domain.engine

import android.content.Context
import android.content.Intent
import com.example.core.Formatters
import com.example.domain.models.MarketTicker
import com.example.ui.components.PortfolioValuePoint
import com.example.ui.components.PortfolioVolatilityMetrics
import com.example.viewmodel.VaultUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class PortfolioOverlayPoint(
    val sma10: Double,
    val ema12: Double,
    val bbUpper: Double,
    val bbMid: Double,
    val bbLower: Double
)

data class DrawdownPoint(
    val dateIso: String,
    val shortLabel: String,
    val drawdownPct: Double,
    val equityUsd: Double,
    val peakUsd: Double
)

data class DrawdownRiskSummary(
    val points: List<DrawdownPoint>,
    val maxDrawdownPct: Double,
    val currentDrawdownPct: Double,
    val peakEquityUsd: Double,
    val peakDateLabel: String,
    val troughDateLabel: String,
    val sharpeRatio: Double,
    val sortinoRatio: Double,
    val calmarRatio: Double,
    val riskGrade: String
)

data class CorrelationMatrixResult(
    val symbols: List<String>,
    val matrix: List<List<Double>>,
    val avgPairwiseCorrelation: Double,
    val diversificationScore: Int,
    val highestPair: Triple<String, String, Double>?,
    val lowestPair: Triple<String, String, Double>?
)

data class DcaTrailingStopConfig(
    val symbol: String = "BTC",
    val dcaAmountUsd: Double = 250.0,
    val cadenceDays: Int = 7,
    val trailingStopPct: Double = 8.0,
    val takeProfitPct: Double = 25.0,
    val horizonDays: Int = 60
)

data class DcaTrailingStopResult(
    val symbol: String,
    val totalInvestedUsd: Double,
    val strategyFinalUsd: Double,
    val strategyRoiPct: Double,
    val buyAndHoldFinalUsd: Double,
    val buyAndHoldRoiPct: Double,
    val dcaBuysExecuted: Int,
    val trailingStopTriggers: Int,
    val takeProfitTriggers: Int,
    val maxDrawdownPct: Double,
    val strategyEquityCurve: List<Double>,
    val benchmarkEquityCurve: List<Double>
)

object PortfolioAnalyticsEngine {

    /**
     * Computes SMA(10), EMA(12), and Bollinger Bands (window=20 or available lookback, 2σ)
     * aligned 1:1 with the supplied portfolio value points.
     */
    fun computeOverlaySeries(
        points: List<PortfolioValuePoint>,
        smaPeriod: Int = 10,
        emaPeriod: Int = 12,
        bbPeriod: Int = 20,
        bbMultiplier: Double = 2.0
    ): List<PortfolioOverlayPoint> {
        if (points.isEmpty()) return emptyList()
        val k = 2.0 / (emaPeriod + 1).toDouble()
        var runningEma = points.first().totalValueUsd

        return points.indices.map { i ->
            val v = points[i].totalValueUsd
            runningEma = if (i == 0) v else (v * k) + (runningEma * (1.0 - k))

            val smaStart = max(0, i - smaPeriod + 1)
            var smaSum = 0.0
            for (j in smaStart..i) smaSum += points[j].totalValueUsd
            val sma10 = smaSum / (i - smaStart + 1).toDouble()

            val bbStart = max(0, i - bbPeriod + 1)
            val bbCount = i - bbStart + 1
            var bbSum = 0.0
            for (j in bbStart..i) bbSum += points[j].totalValueUsd
            val bbMid = bbSum / bbCount.toDouble()
            var variance = 0.0
            for (j in bbStart..i) {
                val d = points[j].totalValueUsd - bbMid
                variance += d * d
            }
            val std = if (bbCount > 1) sqrt(variance / bbCount.toDouble()) else 0.0
            val band = std * bbMultiplier
            PortfolioOverlayPoint(
                sma10 = sma10,
                ema12 = runningEma,
                bbUpper = bbMid + band,
                bbMid = bbMid,
                bbLower = (bbMid - band).coerceAtLeast(0.0)
            )
        }
    }

    /**
     * Computes rolling drawdown series, Max Drawdown %, Current Drawdown %,
     * annualized Sharpe Ratio, Sortino Ratio (downside deviation), and Calmar Ratio.
     */
    fun computeDrawdownAndRatios(
        points: List<PortfolioValuePoint>,
        riskFreeAnnualPct: Double = 4.0
    ): DrawdownRiskSummary {
        if (points.isEmpty()) {
            return DrawdownRiskSummary(
                points = emptyList(),
                maxDrawdownPct = 0.0,
                currentDrawdownPct = 0.0,
                peakEquityUsd = 0.0,
                peakDateLabel = "—",
                troughDateLabel = "—",
                sharpeRatio = 0.0,
                sortinoRatio = 0.0,
                calmarRatio = 0.0,
                riskGrade = "NEUTRAL"
            )
        }

        var runningPeak = points.first().totalValueUsd.coerceAtLeast(1.0)
        var peakLabel = points.first().shortDateLabel
        var maxDd = 0.0
        var troughLabel = points.first().shortDateLabel
        val ddPoints = ArrayList<DrawdownPoint>(points.size)
        val dailyReturns = ArrayList<Double>(points.size)

        points.forEachIndexed { idx, pt ->
            val eq = pt.totalValueUsd.coerceAtLeast(0.0)
            if (eq >= runningPeak) {
                runningPeak = eq.coerceAtLeast(1.0)
                peakLabel = pt.shortDateLabel
            }
            val ddPct = if (runningPeak > 0.0) ((eq - runningPeak) / runningPeak) * 100.0 else 0.0
            val absDd = abs(min(0.0, ddPct))
            if (absDd > maxDd) {
                maxDd = absDd
                troughLabel = pt.shortDateLabel
            }
            ddPoints.add(
                DrawdownPoint(
                    dateIso = pt.dateIso,
                    shortLabel = pt.shortDateLabel,
                    drawdownPct = min(0.0, ddPct),
                    equityUsd = eq,
                    peakUsd = runningPeak
                )
            )
            val prev = if (pt.previousValueUsd > 0.0) pt.previousValueUsd
            else if (idx > 0) points[idx - 1].totalValueUsd
            else eq
            if (prev > 0.0 && eq.isFinite()) {
                dailyReturns.add((eq - prev) / prev)
            }
        }

        val currentDd = abs(ddPoints.lastOrNull()?.drawdownPct ?: 0.0)
        val rfDaily = (riskFreeAnnualPct / 100.0) / 365.0
        var sharpe = 0.0
        var sortino = 0.0

        if (dailyReturns.size >= 2) {
            val mean = dailyReturns.sum() / dailyReturns.size.toDouble()
            val excessMean = mean - rfDaily
            val variance = dailyReturns.sumOf { r ->
                val d = r - mean
                d * d
            } / (dailyReturns.size - 1).toDouble()
            val stdDev = sqrt(variance)
            if (stdDev > 1e-9) {
                sharpe = (excessMean / stdDev) * sqrt(365.0)
            }

            val downsideSq = dailyReturns.sumOf { r ->
                val diff = min(0.0, r - rfDaily)
                diff * diff
            } / dailyReturns.size.toDouble()
            val downsideDev = sqrt(downsideSq)
            if (downsideDev > 1e-9) {
                sortino = (excessMean / downsideDev) * sqrt(365.0)
            } else if (excessMean > 0.0) {
                sortino = sharpe.coerceAtLeast(2.5)
            }
        }

        val firstEq = points.first().totalValueUsd.coerceAtLeast(1.0)
        val lastEq = points.last().totalValueUsd.coerceAtLeast(0.0)
        val totalRetPct = ((lastEq - firstEq) / firstEq) * 100.0
        val annualizedRetPct = totalRetPct * (365.0 / points.size.coerceAtLeast(1).toDouble())
        val calmar = if (maxDd > 0.05) annualizedRetPct / maxDd else 0.0

        val grade = when {
            sharpe >= 1.5 && maxDd <= 10.0 -> "INSTITUTIONAL"
            sharpe >= 0.8 && maxDd <= 18.0 -> "STRONG"
            sharpe >= 0.0 && maxDd <= 25.0 -> "BALANCED"
            else -> "HIGH RISK"
        }

        return DrawdownRiskSummary(
            points = ddPoints,
            maxDrawdownPct = maxDd,
            currentDrawdownPct = currentDd,
            peakEquityUsd = runningPeak,
            peakDateLabel = peakLabel,
            troughDateLabel = troughLabel,
            sharpeRatio = sharpe.coerceIn(-9.99, 9.99),
            sortinoRatio = sortino.coerceIn(-9.99, 9.99),
            calmarRatio = calmar.coerceIn(-9.99, 9.99),
            riskGrade = grade
        )
    }

    /**
     * Computes pairwise Pearson return correlation across held + tracked tickers
     * using each ticker's live hourly price series (with 24h OHLC fallback when short).
     */
    fun computeCorrelationMatrix(
        tickers: List<MarketTicker>,
        heldSymbols: Set<String> = emptySet(),
        maxAssets: Int = 6
    ): CorrelationMatrixResult {
        val prioritized = tickers
            .filter { it.priceUsd > 0.0 }
            .sortedWith(
                compareByDescending<MarketTicker> { heldSymbols.contains(it.symbol.uppercase(Locale.US)) }
                    .thenByDescending { it.hourlyPrices.size >= 6 }
                    .thenByDescending { it.volume24hUsd }
            )
            .distinctBy { it.symbol.uppercase(Locale.US) }
            .take(maxAssets)

        if (prioritized.size < 2) {
            return CorrelationMatrixResult(
                symbols = prioritized.map { it.symbol.uppercase(Locale.US) },
                matrix = emptyList(),
                avgPairwiseCorrelation = 0.0,
                diversificationScore = 100,
                highestPair = null,
                lowestPair = null
            )
        }

        val returnSeries: List<List<Double>> = prioritized.map { ticker ->
            val prices = if (ticker.hourlyPrices.size >= 4) {
                ticker.hourlyPrices.filter { it > 0.0 && it.isFinite() }
            } else {
                val open24 = ticker.priceUsd / (1.0 + (ticker.change24hPct.coerceIn(-80.0, 400.0) / 100.0))
                val lo = if (ticker.low24h > 0.0) ticker.low24h else min(open24, ticker.priceUsd) * 0.99
                val hi = if (ticker.high24h > 0.0) ticker.high24h else max(open24, ticker.priceUsd) * 1.01
                listOf(open24, lo, (lo + hi) * 0.5, hi, ticker.priceUsd)
            }
            if (prices.size < 2) emptyList()
            else (1 until prices.size).map { idx ->
                val prev = prices[idx - 1].coerceAtLeast(1e-9)
                (prices[idx] - prev) / prev
            }
        }

        val n = prioritized.size
        val symbols = prioritized.map { it.symbol.uppercase(Locale.US) }
        val matrix = MutableList(n) { MutableList(n) { 0.0 } }
        var pairSum = 0.0
        var pairCount = 0
        var highest: Triple<String, String, Double>? = null
        var lowest: Triple<String, String, Double>? = null

        for (i in 0 until n) {
            matrix[i][i] = 1.0
            for (j in (i + 1) until n) {
                val r = pearson(returnSeries[i], returnSeries[j])
                matrix[i][j] = r
                matrix[j][i] = r
                pairSum += r
                pairCount++
                if (highest == null || r > highest.third) highest = Triple(symbols[i], symbols[j], r)
                if (lowest == null || r < lowest.third) lowest = Triple(symbols[i], symbols[j], r)
            }
        }

        val avgCorr = if (pairCount > 0) pairSum / pairCount.toDouble() else 0.0
        val divScore = ((1.0 - avgCorr.coerceIn(0.0, 1.0)) * 100.0).roundToInt().coerceIn(5, 100)

        return CorrelationMatrixResult(
            symbols = symbols,
            matrix = matrix,
            avgPairwiseCorrelation = avgCorr,
            diversificationScore = divScore,
            highestPair = highest,
            lowestPair = lowest
        )
    }

    private fun pearson(a: List<Double>, b: List<Double>): Double {
        val len = min(a.size, b.size)
        if (len < 2) return 0.0
        val xa = a.takeLast(len)
        val xb = b.takeLast(len)
        val meanA = xa.sum() / len.toDouble()
        val meanB = xb.sum() / len.toDouble()
        var num = 0.0
        var denA = 0.0
        var denB = 0.0
        for (i in 0 until len) {
            val da = xa[i] - meanA
            val db = xb[i] - meanB
            num += da * db
            denA += da * da
            denB += db * db
        }
        val denom = sqrt(denA * denB)
        if (denom < 1e-12) return 0.0
        return (num / denom).coerceIn(-1.0, 1.0)
    }

    /**
     * Simulates recurring Dollar-Cost Averaging + automated Trailing Stop-Loss / Take-Profit
     * across an asset's recent live price curve (or derived multi-step curve from 24h range).
     */
    fun simulateDcaAndTrailingStop(
        ticker: MarketTicker?,
        config: DcaTrailingStopConfig
    ): DcaTrailingStopResult {
        val sym = (ticker?.symbol ?: config.symbol).uppercase(Locale.US)
        val rawPrices = buildSimulationPricePath(ticker, config.horizonDays.coerceIn(14, 120))
        if (rawPrices.size < 2) {
            return DcaTrailingStopResult(
                symbol = sym,
                totalInvestedUsd = 0.0,
                strategyFinalUsd = 0.0,
                strategyRoiPct = 0.0,
                buyAndHoldFinalUsd = 0.0,
                buyAndHoldRoiPct = 0.0,
                dcaBuysExecuted = 0,
                trailingStopTriggers = 0,
                takeProfitTriggers = 0,
                maxDrawdownPct = 0.0,
                strategyEquityCurve = emptyList(),
                benchmarkEquityCurve = emptyList()
            )
        }

        val cadence = config.cadenceDays.coerceIn(1, 30)
        val dcaAmt = config.dcaAmountUsd.coerceIn(10.0, 50_000.0)
        val trailFrac = (config.trailingStopPct / 100.0).coerceIn(0.005, 0.80)
        val tpFrac = (config.takeProfitPct / 100.0).coerceIn(0.01, 5.0)

        var cashReserve = 0.0
        var qty = 0.0
        var avgCost = 0.0
        var trailingPeakPrice = 0.0
        var totalInvested = 0.0
        var dcaBuys = 0
        var stopTriggers = 0
        var tpTriggers = 0
        var peakStrategyEq = 0.0
        var maxDd = 0.0

        val strategyCurve = ArrayList<Double>(rawPrices.size)
        val bhCurve = ArrayList<Double>(rawPrices.size)
        var bhQty = 0.0

        rawPrices.forEachIndexed { dayIdx, px ->
            if (dayIdx % cadence == 0) {
                totalInvested += dcaAmt
                val newQty = dcaAmt / px
                val prevCost = qty * avgCost
                qty += newQty
                avgCost = if (qty > 0.0) (prevCost + dcaAmt) / qty else px
                trailingPeakPrice = max(trailingPeakPrice, px)
                dcaBuys++
                bhQty += newQty
            }

            if (qty > 0.0) {
                if (px > trailingPeakPrice) trailingPeakPrice = px
                val dropFromPeak = if (trailingPeakPrice > 0.0) (trailingPeakPrice - px) / trailingPeakPrice else 0.0
                val gainFromAvg = if (avgCost > 0.0) (px - avgCost) / avgCost else 0.0

                if (dropFromPeak >= trailFrac) {
                    cashReserve += qty * px
                    qty = 0.0
                    avgCost = 0.0
                    trailingPeakPrice = 0.0
                    stopTriggers++
                } else if (gainFromAvg >= tpFrac) {
                    // Lock 50% gains into cash on Take-Profit hit
                    val trimQty = qty * 0.5
                    cashReserve += trimQty * px
                    qty -= trimQty
                    trailingPeakPrice = px
                    tpTriggers++
                }
            }

            val stratEq = cashReserve + qty * px
            val bhEq = bhQty * px
            strategyCurve.add(stratEq)
            bhCurve.add(bhEq)

            if (stratEq > peakStrategyEq) peakStrategyEq = stratEq
            if (peakStrategyEq > 0.0) {
                val dd = ((peakStrategyEq - stratEq) / peakStrategyEq) * 100.0
                if (dd > maxDd) maxDd = dd
            }
        }

        val finalStrat = strategyCurve.lastOrNull() ?: 0.0
        val finalBh = bhCurve.lastOrNull() ?: 0.0
        val stratRoi = if (totalInvested > 0.0) ((finalStrat - totalInvested) / totalInvested) * 100.0 else 0.0
        val bhRoi = if (totalInvested > 0.0) ((finalBh - totalInvested) / totalInvested) * 100.0 else 0.0

        return DcaTrailingStopResult(
            symbol = sym,
            totalInvestedUsd = totalInvested,
            strategyFinalUsd = finalStrat,
            strategyRoiPct = stratRoi,
            buyAndHoldFinalUsd = finalBh,
            buyAndHoldRoiPct = bhRoi,
            dcaBuysExecuted = dcaBuys,
            trailingStopTriggers = stopTriggers,
            takeProfitTriggers = tpTriggers,
            maxDrawdownPct = maxDd,
            strategyEquityCurve = strategyCurve,
            benchmarkEquityCurve = bhCurve
        )
    }

    private fun buildSimulationPricePath(ticker: MarketTicker?, steps: Int): List<Double> {
        val basePrice = ticker?.priceUsd?.takeIf { it > 0.0 && it.isFinite() } ?: return emptyList()
        val hourly = ticker.hourlyPrices.filter { it > 0.0 && it.isFinite() }
        if (hourly.size >= 12) {
            // Resample live hourly sparkline cleanly to requested steps
            return List(steps) { idx ->
                val pos = (idx.toDouble() / (steps - 1).coerceAtLeast(1)) * (hourly.lastIndex)
                val lo = pos.toInt().coerceIn(0, hourly.lastIndex)
                val hi = (lo + 1).coerceIn(0, hourly.lastIndex)
                val frac = pos - lo
                hourly[lo] + (hourly[hi] - hourly[lo]) * frac
            }
        }
        val chg = ticker.change24hPct.coerceIn(-40.0, 80.0)
        val startPx = basePrice / (1.0 + chg / 100.0)
        val rangeAmp = ((ticker.high24h - ticker.low24h).takeIf { it > 0.0 } ?: (basePrice * 0.04)) * 0.55
        return List(steps) { idx ->
            val t = idx.toDouble() / (steps - 1).coerceAtLeast(1)
            val drift = startPx + (basePrice - startPx) * t
            val wave = kotlin.math.sin(t * Math.PI * 3.2) * rangeAmp * (1.0 - t * 0.3)
            (drift + wave).coerceAtLeast(basePrice * 0.2)
        }
    }

    /**
     * Generates a complete UTF-8 CSV ledger of executed paper trades plus summary rows.
     */
    fun buildTradeLedgerCsv(
        vaultState: VaultUiState,
        volatility: PortfolioVolatilityMetrics,
        drawdown: DrawdownRiskSummary
    ): String {
        val isoFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val sb = StringBuilder()
        sb.appendLine("# LG Digital Portfolio & Trade Ledger Export")
        sb.appendLine("# Exported UTC,${isoFmt.format(Date())}")
        sb.appendLine("# Total Equity USD,${"%.2f".format(Locale.US, vaultState.totalPortfolioEquityUsd)}")
        sb.appendLine("# Cash USD,${"%.2f".format(Locale.US, vaultState.account.usdBalance)}")
        sb.appendLine("# Unrealized PnL USD,${"%.2f".format(Locale.US, vaultState.unrealizedPnlUsd)}")
        sb.appendLine("# Max Drawdown %,${"%.2f".format(Locale.US, drawdown.maxDrawdownPct)}")
        sb.appendLine("# Sharpe Ratio,${"%.2f".format(Locale.US, drawdown.sharpeRatio)}")
        sb.appendLine("# Sortino Ratio,${"%.2f".format(Locale.US, drawdown.sortinoRatio)}")
        sb.appendLine("# Volatility Score,${volatility.score}/100 (${volatility.tierLabel})")
        sb.appendLine("TimestampUTC,Symbol,Side,Quantity,PriceUSD,NotionalUSD,RealizedPnLUSD,Strategy,Reason")
        vaultState.tradeLog.forEach { t ->
            val safeReason = t.reason.replace("\"", "'").replace(",", ";")
            sb.appendLine(
                "${isoFmt.format(Date(t.timestampMs))},${t.symbol},${t.side},${"%.8f".format(Locale.US, t.quantity)},${"%.4f".format(Locale.US, t.priceUsd)},${"%.2f".format(Locale.US, t.notionalUsd)},${"%.2f".format(Locale.US, t.pnlUsd)},${t.strategyId},\"$safeReason\""
            )
        }
        return sb.toString()
    }

    /**
     * Generates a readable executive P&L, Drawdown, Sharpe/Sortino & Volatility report.
     */
    fun buildPerformanceReportText(
        vaultState: VaultUiState,
        volatility: PortfolioVolatilityMetrics,
        drawdown: DrawdownRiskSummary
    ): String {
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm 'UTC'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date())
        val sb = StringBuilder()
        sb.appendLine("LG DIGITAL — PORTFOLIO PERFORMANCE & RISK REPORT")
        sb.appendLine("Generated: $dateStr")
        sb.appendLine("==================================================")
        sb.appendLine("Total Portfolio Equity : ${Formatters.formatUsd(vaultState.totalPortfolioEquityUsd)}")
        sb.appendLine("Available Cash         : ${Formatters.formatUsd(vaultState.account.usdBalance)}")
        sb.appendLine("Open Holdings Value    : ${Formatters.formatUsd(vaultState.holdingsValueUsd)}")
        sb.appendLine("Unrealized P&L         : ${Formatters.formatUsd(vaultState.unrealizedPnlUsd)}")
        sb.appendLine("Realized 24h P&L       : ${Formatters.formatUsd(vaultState.realizedTodayPnlUsd)}")
        sb.appendLine("All-Time Return        : ${Formatters.formatUsd(vaultState.totalReturnUsd)}")
        sb.appendLine("--------------------------------------------------")
        sb.appendLine("RISK & QUANT RATIOS")
        sb.appendLine("Volatility Score       : ${volatility.score}/100 (${volatility.tierLabel})")
        sb.appendLine("Daily Std Dev (σ)      : ${"%.2f".format(Locale.US, volatility.dailyStdDevPct)}%/day (${"%.1f".format(Locale.US, volatility.annualizedPct)}% ann.)")
        sb.appendLine("Max Drawdown           : -${"%.2f".format(Locale.US, drawdown.maxDrawdownPct)}% (Trough: ${drawdown.troughDateLabel})")
        sb.appendLine("Current Drawdown       : -${"%.2f".format(Locale.US, drawdown.currentDrawdownPct)}%")
        sb.appendLine("Sharpe Ratio           : ${"%.2f".format(Locale.US, drawdown.sharpeRatio)}")
        sb.appendLine("Sortino Ratio          : ${"%.2f".format(Locale.US, drawdown.sortinoRatio)}")
        sb.appendLine("Risk Grade             : ${drawdown.riskGrade}")
        sb.appendLine("--------------------------------------------------")
        sb.appendLine("OPEN POSITIONS (${vaultState.holdings.size})")
        if (vaultState.holdings.isEmpty()) {
            sb.appendLine("  None (100% cash allocation)")
        } else {
            vaultState.holdings.forEach { h ->
                sb.appendLine("  ${h.symbol}: qty=${Formatters.formatQty(h.quantity)} @ avg ${Formatters.formatUsd(h.avgEntryPrice)}")
            }
        }
        sb.appendLine("--------------------------------------------------")
        sb.appendLine("RECENT TRADES (${vaultState.tradeLog.size} total, showing up to 15)")
        vaultState.tradeLog.take(15).forEach { t ->
            sb.appendLine("  ${t.side} ${t.symbol} ${Formatters.formatUsd(t.notionalUsd)} @ ${Formatters.formatUsd(t.priceUsd)}")
        }
        return sb.toString()
    }

    fun launchShareText(context: Context, subject: String, mimeType: String, body: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        val chooser = Intent.createChooser(sendIntent, subject).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }
}
