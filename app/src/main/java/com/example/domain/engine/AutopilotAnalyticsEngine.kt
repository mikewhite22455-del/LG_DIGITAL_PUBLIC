package com.example.domain.engine

import com.example.data.local.PaperHoldingEntity
import com.example.data.local.TradeLogEntity
import com.example.domain.models.MarketTicker
import com.example.domain.models.StrategyType
import java.util.Locale
import kotlin.math.abs

data class StrategyLeaderboardRow(
    val strategyKey: String,
    val displayName: String,
    val totalTrades: Int,
    val sellTrades: Int,
    val wins: Int,
    val winRatePct: Double,
    val realizedPnlUsd: Double,
    val totalVolumeUsd: Double
)

data class CoinPerformanceRow(
    val symbol: String,
    val tradeCount: Int,
    val realizedPnlUsd: Double,
    val unrealizedPnlUsd: Double,
    val netPnlUsd: Double,
    val totalVolumeUsd: Double
)

data class AutopilotPerformanceReport(
    val totalTrades: Int = 0,
    val autopilotTrades: Int = 0,
    val closedSellTrades: Int = 0,
    val winningSells: Int = 0,
    val losingSells: Int = 0,
    val winRatePct: Double = 0.0,
    val profitFactor: Double = 0.0,
    val totalRealizedPnlUsd: Double = 0.0,
    val totalUnrealizedPnlUsd: Double = 0.0,
    val avgWinUsd: Double = 0.0,
    val avgLossUsd: Double = 0.0,
    val bestTradePnlUsd: Double = 0.0,
    val bestTradeSymbol: String = "—",
    val worstTradePnlUsd: Double = 0.0,
    val worstTradeSymbol: String = "—",
    val equityCurve: List<Double> = emptyList(),
    val strategyLeaderboard: List<StrategyLeaderboardRow> = emptyList(),
    val coinLeaderboard: List<CoinPerformanceRow> = emptyList()
)

object AutopilotAnalyticsEngine {

    fun computeReport(
        tradeLog: List<TradeLogEntity>,
        holdings: List<PaperHoldingEntity>,
        tickers: List<MarketTicker>,
        startingEquityUsd: Double = 10_000.0
    ): AutopilotPerformanceReport {
        val chronological = tradeLog.sortedBy { it.timestampMs }
        val priceBySym = tickers
            .filter { it.priceUsd > 0.0 }
            .associate { it.symbol.uppercase(Locale.US) to it.priceUsd }

        val sells = chronological.filter { it.side.equals("SELL", ignoreCase = true) }
        val wins = sells.filter { it.pnlUsd > 0.0 }
        val losses = sells.filter { it.pnlUsd < 0.0 }

        val grossProfit = wins.sumOf { it.pnlUsd }
        val grossLoss = abs(losses.sumOf { it.pnlUsd })
        val profitFactor = when {
            grossLoss > 0.01 -> (grossProfit / grossLoss).coerceAtMost(99.9)
            grossProfit > 0.0 -> 99.9
            else -> 0.0
        }
        val winRate = if (sells.isNotEmpty()) (wins.size.toDouble() / sells.size.toDouble()) * 100.0 else 0.0
        val avgWin = if (wins.isNotEmpty()) grossProfit / wins.size else 0.0
        val avgLoss = if (losses.isNotEmpty()) -grossLoss / losses.size else 0.0

        val bestSell = sells.maxByOrNull { it.pnlUsd }
        val worstSell = sells.minByOrNull { it.pnlUsd }

        // Build cumulative equity curve from realized P&L + current unrealized
        val curve = mutableListOf(startingEquityUsd)
        var runningEquity = startingEquityUsd
        chronological.forEach { t ->
            if (t.side.equals("SELL", ignoreCase = true)) {
                runningEquity += t.pnlUsd
                curve += runningEquity
            }
        }

        val unrealizedBySym = mutableMapOf<String, Double>()
        holdings.forEach { h ->
            val sym = h.symbol.uppercase(Locale.US)
            val px = priceBySym[sym] ?: h.avgEntryPrice
            val unreal = (px - h.avgEntryPrice) * h.quantity
            unrealizedBySym[sym] = (unrealizedBySym[sym] ?: 0.0) + unreal
        }
        val totalUnrealized = unrealizedBySym.values.sum()
        if (curve.size == 1) {
            curve += (startingEquityUsd + totalUnrealized)
        } else {
            curve += (runningEquity + totalUnrealized)
        }

        // Strategy Leaderboard
        val strategyRows = chronological
            .groupBy { normalizeStrategyKey(it.strategyId) }
            .map { (key, list) ->
                val stratSells = list.filter { it.side.equals("SELL", ignoreCase = true) }
                val stratWins = stratSells.count { it.pnlUsd > 0.0 }
                val wr = if (stratSells.isNotEmpty()) (stratWins.toDouble() / stratSells.size.toDouble()) * 100.0 else 0.0
                StrategyLeaderboardRow(
                    strategyKey = key,
                    displayName = formatStrategyName(key),
                    totalTrades = list.size,
                    sellTrades = stratSells.size,
                    wins = stratWins,
                    winRatePct = wr,
                    realizedPnlUsd = stratSells.sumOf { it.pnlUsd },
                    totalVolumeUsd = list.sumOf { it.notionalUsd }
                )
            }
            .sortedWith(
                compareByDescending<StrategyLeaderboardRow> { it.realizedPnlUsd }
                    .thenByDescending { it.totalTrades }
            )

        // Coin Leaderboard
        val allCoins = LinkedHashSet<String>().apply {
            chronological.forEach { add(it.symbol.uppercase(Locale.US)) }
            unrealizedBySym.keys.forEach { add(it) }
        }
        val coinRows = allCoins.map { sym ->
            val symTrades = chronological.filter { it.symbol.equals(sym, ignoreCase = true) }
            val realized = symTrades.filter { it.side.equals("SELL", ignoreCase = true) }.sumOf { it.pnlUsd }
            val unrealized = unrealizedBySym[sym] ?: 0.0
            CoinPerformanceRow(
                symbol = sym,
                tradeCount = symTrades.size,
                realizedPnlUsd = realized,
                unrealizedPnlUsd = unrealized,
                netPnlUsd = realized + unrealized,
                totalVolumeUsd = symTrades.sumOf { it.notionalUsd }
            )
        }.sortedByDescending { it.netPnlUsd }

        return AutopilotPerformanceReport(
            totalTrades = chronological.size,
            autopilotTrades = chronological.count { it.strategyId.startsWith("adaptive_") },
            closedSellTrades = sells.size,
            winningSells = wins.size,
            losingSells = losses.size,
            winRatePct = winRate,
            profitFactor = profitFactor,
            totalRealizedPnlUsd = sells.sumOf { it.pnlUsd },
            totalUnrealizedPnlUsd = totalUnrealized,
            avgWinUsd = avgWin,
            avgLossUsd = avgLoss,
            bestTradePnlUsd = bestSell?.pnlUsd ?: 0.0,
            bestTradeSymbol = bestSell?.symbol ?: "—",
            worstTradePnlUsd = worstSell?.pnlUsd ?: 0.0,
            worstTradeSymbol = worstSell?.symbol ?: "—",
            equityCurve = curve,
            strategyLeaderboard = strategyRows,
            coinLeaderboard = coinRows
        )
    }

    private fun normalizeStrategyKey(raw: String): String {
        return raw.trim().lowercase(Locale.US).ifBlank { "manual" }
    }

    private fun formatStrategyName(key: String): String {
        val cleanId = key
            .removePrefix("adaptive_")
            .removePrefix("manual_")
            .removePrefix("paper_")
        val matched = StrategyType.entries.firstOrNull { it.id.equals(cleanId, ignoreCase = true) }
        return when {
            key.startsWith("rebalancer_") -> "Portfolio Rebalancer"
            key.startsWith("limit_") || key.startsWith("stop_") || key.startsWith("tp_") -> "Limit / Stop Desk"
            matched != null && key.startsWith("adaptive_") -> "Autopilot · ${matched.title}"
            matched != null -> "Desk · ${matched.title}"
            else -> key.replace('_', ' ').replaceFirstChar { it.uppercase() }
        }
    }
}
