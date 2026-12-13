package com.example.domain.engine

import com.example.data.local.PaperHoldingEntity
import com.example.data.local.isLiveAutopilotRecord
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
    val unpriced: Set<String> = emptySet(),
    val totalTrades: Int = 0,
    val autopilotTrades: Int = 0,
    val closedSellTrades: Int = 0,
    val unmatchedSales: Int = 0,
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

    fun paperOnly(t: TradeLogEntity) = !t.isLiveAutopilotRecord() &&
        !t.strategyId.startsWith("live_", true) && !t.strategyId.startsWith("LIVE")

    // The ledger expenses the entire buy fee immediately. Allocate it by quantity for
    // win/loss statistics only. The account curve must never subtract the fee twice.
    private fun matchedSales(log: List<TradeLogEntity>, holdings: List<PaperHoldingEntity>): List<TradeLogEntity> {
        val result = mutableListOf<TradeLogEntity>()
        for ((symbol, trades) in log.groupBy { it.symbol.uppercase(Locale.US) }) {
            val end = holdings.filter { it.symbol.equals(symbol, true) }.sumOf { it.quantity }
            val opening = end - trades.sumOf { if (it.side.equals("BUY", true)) it.quantity else -it.quantity }
            val tolerance = Math.ulp(maxOf(end, trades.maxOf { it.quantity })) * (trades.size + 1)
            if (!opening.isFinite()) continue
            var dustDeficit = if (opening < -tolerance) -opening else 0.0
            var qty = if (opening > tolerance) opening else 0.0
            var known = qty == 0.0
            var fees = 0.0
            val matched = mutableListOf<TradeLogEntity>()
            for (trade in trades) {
                val units = trade.quantity
                if (!units.isFinite() || units <= 0 || !trade.pnlUsd.isFinite()) break
                if (trade.side.equals("BUY", true)) {
                    qty += units
                    fees -= trade.pnlUsd
                } else if (trade.side.equals("SELL", true)) {
                    if (qty <= 0 || units > qty + tolerance) break
                    val rem = qty - units
                    val dustClosed = dustDeficit > tolerance &&
                        rem > tolerance &&
                        rem <= dustDeficit + tolerance &&
                        (rem <= 1e-8 + tolerance ||
                            (trade.priceUsd.isFinite() && trade.priceUsd > 0.0 && rem * trade.priceUsd < 0.50 + 1e-6))
                    val closed = rem <= tolerance || dustClosed
                    if (dustClosed) dustDeficit = (dustDeficit - rem).coerceAtLeast(0.0)
                    val allocated = if (closed) fees else fees * (units / qty)
                    if (known) matched += trade.copy(pnlUsd = trade.pnlUsd - allocated)
                    qty = if (closed) 0.0 else rem
                    fees = if (closed) 0.0 else fees - allocated
                    if (closed) known = true
                } else break
            }
            if (dustDeficit <= tolerance) result += matched
        }
        return result
    }

    fun computeReport(
        tradeLog: List<TradeLogEntity>,
        holdings: List<PaperHoldingEntity>,
        tickers: List<MarketTicker>,
        cashUsd: Double
    ): AutopilotPerformanceReport {
        val chronological = tradeLog.filter(::paperOnly).sortedWith(compareBy<TradeLogEntity> { it.timestampMs }.thenBy { it.id })
        val startingEquityUsd = cashUsd + holdings.sumOf { it.quantity * it.avgEntryPrice } -
            chronological.sumOf { it.pnlUsd }
        val priceBySym = tickers
            .filter { it.priceUsd.isFinite() && it.priceUsd > 0.0 }
            .associate { it.symbol.uppercase(Locale.US) to it.priceUsd }

        val sells = matchedSales(chronological, holdings)
        val wins = sells.filter { it.pnlUsd > 0.0 }
        val losses = sells.filter { it.pnlUsd < 0.0 }

        val grossProfit = wins.sumOf { it.pnlUsd }
        val grossLoss = abs(losses.sumOf { it.pnlUsd })
        val profitFactor = when {
            grossLoss > 0.0 -> grossProfit / grossLoss
            grossProfit > 0.0 -> Double.POSITIVE_INFINITY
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
            if (t.pnlUsd != 0.0) {
                runningEquity += t.pnlUsd
                curve += runningEquity
            }
        }

        val unrealizedBySym = mutableMapOf<String, Double>()
        val unpriced = mutableSetOf<String>()
        holdings.forEach { h ->
            val sym = h.symbol.uppercase(Locale.US)
            val px = priceBySym[sym] ?: run { unpriced += sym; return@forEach }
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
                val stratSells = sells.filter { normalizeStrategyKey(it.strategyId) == key }
                val stratWins = stratSells.count { it.pnlUsd > 0.0 }
                val wr = if (stratSells.isNotEmpty()) (stratWins.toDouble() / stratSells.size.toDouble()) * 100.0 else 0.0
                StrategyLeaderboardRow(
                    strategyKey = key,
                    displayName = formatStrategyName(key),
                    totalTrades = list.size,
                    sellTrades = stratSells.size,
                    wins = stratWins,
                    winRatePct = wr,
                    realizedPnlUsd = list.sumOf { it.pnlUsd },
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
            val realized = symTrades.sumOf { it.pnlUsd }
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
            unmatchedSales = chronological.count { it.side.equals("SELL", true) } - sells.size,
            winningSells = wins.size,
            losingSells = losses.size,
            winRatePct = winRate,
            profitFactor = profitFactor,
            unpriced = unpriced,
            totalRealizedPnlUsd = chronological.sumOf { it.pnlUsd },
            totalUnrealizedPnlUsd = totalUnrealized,
            avgWinUsd = avgWin,
            avgLossUsd = avgLoss,
            bestTradePnlUsd = bestSell?.pnlUsd ?: 0.0,
            bestTradeSymbol = bestSell?.symbol ?: "—",
            worstTradePnlUsd = worstSell?.pnlUsd ?: 0.0,
            worstTradeSymbol = worstSell?.symbol ?: "—",
            equityCurve = if (unpriced.isEmpty()) curve else emptyList(),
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
