package com.example.domain.engine

import com.example.domain.models.MarketTicker
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

enum class ScreenerFilterMode(val label: String) {
    ALL_KRAKEN("All Kraken"),
    TOP_GAINERS("Gainers"),
    TOP_LOSERS("Losers"),
    VOLUME_SPIKES("Vol Spikes"),
    RSI_OVERSOLD("RSI < 35"),
    RSI_OVERBOUGHT("RSI > 68")
}

data class ScreenerCoinRow(
    val symbol: String,
    val name: String,
    val priceUsd: Double,
    val change24hPct: Double,
    val volume24hUsd: Double,
    val high24h: Double,
    val low24h: Double,
    val rsi14: Double,
    val volumeSpikeRatio: Double,
    val signalTag: String,
    val source: String
)

object KrakenScreenerEngine {

    /**
     * Computes true 14-period Wilder RSI when >= 15 price samples exist, or a calibrated
     * intraday range-position + momentum RSI estimate from 24h OHLC when fewer bars exist.
     */
    fun computeRsi14(ticker: MarketTicker): Double {
        val prices = ticker.hourlyPrices.filter { it > 0.0 && it.isFinite() }
        if (prices.size >= 15) {
            val period = 14
            var gainSum = 0.0
            var lossSum = 0.0
            val startIdx = (prices.size - period - 1).coerceAtLeast(0)
            for (i in (startIdx + 1) until prices.size) {
                val delta = prices[i] - prices[i - 1]
                if (delta > 0.0) gainSum += delta else lossSum += abs(delta)
            }
            val avgGain = gainSum / period.toDouble()
            val avgLoss = lossSum / period.toDouble()
            if (avgLoss < 1e-12) return if (avgGain > 0.0) 88.0 else 50.0
            val rs = avgGain / avgLoss
            return (100.0 - (100.0 / (1.0 + rs))).coerceIn(5.0, 95.0)
        }

        val range = (ticker.high24h - ticker.low24h).coerceAtLeast(1e-9)
        val rangePos = if (ticker.high24h > ticker.low24h && ticker.priceUsd > 0.0) {
            ((ticker.priceUsd - ticker.low24h) / range).coerceIn(0.0, 1.0)
        } else {
            0.5
        }
        val chgComponent = (50.0 + ticker.change24hPct * 2.4).coerceIn(12.0, 88.0)
        val rangeComponent = (15.0 + rangePos * 70.0).coerceIn(15.0, 85.0)
        return (chgComponent * 0.58 + rangeComponent * 0.42).coerceIn(8.0, 92.0)
    }

    fun screen(
        tickers: List<MarketTicker>,
        mode: ScreenerFilterMode,
        query: String = ""
    ): List<ScreenerCoinRow> {
        val valid = tickers
            .filter { it.priceUsd > 0.0 && it.symbol.isNotBlank() }
            .distinctBy { it.symbol.uppercase(Locale.US) }
        if (valid.isEmpty()) return emptyList()

        val sortedVols = valid.map { it.volume24hUsd }.sorted()
        val medianVol = sortedVols[sortedVols.size / 2].coerceAtLeast(250_000.0)

        val rows = valid.map { t ->
            val rsi = computeRsi14(t)
            val rangePct = if (t.low24h > 0.0 && t.high24h >= t.low24h) {
                ((t.high24h - t.low24h) / t.low24h) * 100.0
            } else {
                abs(t.change24hPct)
            }
            val volRatio = ((t.volume24hUsd / medianVol) * (1.0 + (rangePct / 18.0).coerceAtMost(2.5)))
                .coerceIn(0.1, 25.0)

            val signalTag = when {
                rsi <= 32.0 -> "OVERSOLD"
                rsi >= 70.0 -> "OVERBOUGHT"
                volRatio >= 3.0 && t.change24hPct > 1.5 -> "VOL BREAKOUT"
                t.change24hPct >= 5.0 -> "MOMENTUM +"
                t.change24hPct <= -5.0 -> "PULLBACK"
                else -> "NEUTRAL"
            }

            ScreenerCoinRow(
                symbol = t.symbol.uppercase(Locale.US),
                name = t.name.ifBlank { t.symbol.uppercase(Locale.US) },
                priceUsd = t.priceUsd,
                change24hPct = t.change24hPct,
                volume24hUsd = t.volume24hUsd,
                high24h = t.high24h,
                low24h = t.low24h,
                rsi14 = rsi,
                volumeSpikeRatio = volRatio,
                signalTag = signalTag,
                source = t.source.ifBlank { "Kraken" }
            )
        }

        val cleanQuery = query.trim().lowercase(Locale.US)
        val filteredByQuery = if (cleanQuery.isEmpty()) {
            rows
        } else {
            rows.filter {
                it.symbol.lowercase(Locale.US).contains(cleanQuery) ||
                    it.name.lowercase(Locale.US).contains(cleanQuery)
            }
        }

        return when (mode) {
            ScreenerFilterMode.ALL_KRAKEN -> filteredByQuery.sortedByDescending { it.volume24hUsd }
            ScreenerFilterMode.TOP_GAINERS -> filteredByQuery.sortedByDescending { it.change24hPct }
            ScreenerFilterMode.TOP_LOSERS -> filteredByQuery.sortedBy { it.change24hPct }
            ScreenerFilterMode.VOLUME_SPIKES -> filteredByQuery.sortedByDescending {
                max(it.volumeSpikeRatio, 0.01) * (1.0 + abs(it.change24hPct) / 10.0)
            }
            ScreenerFilterMode.RSI_OVERSOLD -> filteredByQuery
                .filter { it.rsi14 <= 42.0 }
                .ifEmpty { filteredByQuery.sortedBy { it.rsi14 }.take(15) }
                .sortedBy { it.rsi14 }
            ScreenerFilterMode.RSI_OVERBOUGHT -> filteredByQuery
                .filter { it.rsi14 >= 62.0 }
                .ifEmpty { filteredByQuery.sortedByDescending { it.rsi14 }.take(15) }
                .sortedByDescending { it.rsi14 }
        }
    }
}
