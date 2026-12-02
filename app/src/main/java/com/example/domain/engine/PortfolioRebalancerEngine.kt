package com.example.domain.engine

import android.content.Context
import com.example.domain.models.MarketTicker
import com.example.viewmodel.VaultUiState
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.abs

data class RebalanceTargetAllocation(
    val symbol: String, // e.g. "BTC", "ETH", "SOL", or "USD" for cash reserve
    val targetPct: Double
)

enum class RebalanceActionType {
    BUY,
    SELL,
    HOLD
}

data class RebalanceOrderPlan(
    val symbol: String,
    val currentValueUsd: Double,
    val targetValueUsd: Double,
    val currentWeightPct: Double,
    val targetWeightPct: Double,
    val driftPct: Double,
    val deltaUsd: Double, // positive = BUY, negative = SELL
    val livePriceUsd: Double,
    val estimatedQty: Double,
    val action: RebalanceActionType,
    val exceedsThreshold: Boolean
)

data class PortfolioRebalanceSummary(
    val totalPortfolioUsd: Double,
    val totalTargetPct: Double,
    val driftThresholdPct: Double,
    val maxAbsoluteDriftPct: Double,
    val needsRebalance: Boolean,
    val totalSellUsd: Double,
    val totalBuyUsd: Double,
    val orders: List<RebalanceOrderPlan>
)

object RebalancerTargetStore {
    private const val PREFS_NAME = "lg_portfolio_rebalancer_v1"
    private const val KEY_TARGETS = "target_allocations_json"
    private const val KEY_DRIFT_THRESHOLD = "drift_threshold_pct"

    val DEFAULT_TARGETS = listOf(
        RebalanceTargetAllocation("BTC", 45.0),
        RebalanceTargetAllocation("ETH", 30.0),
        RebalanceTargetAllocation("SOL", 15.0),
        RebalanceTargetAllocation("USD", 10.0)
    )

    fun loadTargets(context: Context): List<RebalanceTargetAllocation> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_TARGETS, null) ?: return DEFAULT_TARGETS
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val sym = obj.optString("symbol").trim().uppercase(Locale.US)
                if (sym.isBlank()) return@mapNotNull null
                RebalanceTargetAllocation(
                    symbol = sym,
                    targetPct = obj.optDouble("targetPct", 0.0).coerceIn(0.0, 100.0)
                )
            }.ifEmpty { DEFAULT_TARGETS }
        }.getOrDefault(DEFAULT_TARGETS)
    }

    fun saveTargets(context: Context, targets: List<RebalanceTargetAllocation>) {
        val arr = JSONArray()
        targets.forEach { t ->
            arr.put(
                JSONObject().apply {
                    put("symbol", t.symbol.trim().uppercase(Locale.US))
                    put("targetPct", t.targetPct.coerceIn(0.0, 100.0))
                }
            )
        }
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TARGETS, arr.toString())
            .apply()
    }

    fun loadDriftThreshold(context: Context): Double {
        return context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getFloat(KEY_DRIFT_THRESHOLD, 3.0f)
            .toDouble()
            .coerceIn(1.0, 25.0)
    }

    fun saveDriftThreshold(context: Context, pct: Double) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putFloat(KEY_DRIFT_THRESHOLD, pct.coerceIn(1.0, 25.0).toFloat())
            .apply()
    }
}

object PortfolioRebalancerEngine {

    fun normalizeTargets(targets: List<RebalanceTargetAllocation>): List<RebalanceTargetAllocation> {
        val sum = targets.sumOf { it.targetPct.coerceAtLeast(0.0) }
        if (sum <= 0.0 || targets.isEmpty()) return targets
        val scaled = targets.map { t ->
            t.copy(targetPct = ((t.targetPct.coerceAtLeast(0.0) / sum) * 100.0))
        }
        val rounded = scaled.map { it.copy(targetPct = kotlin.math.round(it.targetPct * 10.0) / 10.0) }.toMutableList()
        val diff = 100.0 - rounded.sumOf { it.targetPct }
        if (rounded.isNotEmpty() && abs(diff) >= 0.05) {
            rounded[0] = rounded[0].copy(targetPct = (rounded[0].targetPct + diff).coerceIn(0.0, 100.0))
        }
        return rounded
    }

    fun computeRebalancePlan(
        vaultState: VaultUiState,
        tickers: List<MarketTicker>,
        targets: List<RebalanceTargetAllocation>,
        driftThresholdPct: Double = 3.0,
        minTradeUsd: Double = 10.0
    ): PortfolioRebalanceSummary {
        val priceBySym = tickers
            .filter { it.priceUsd > 0.0 }
            .associate { it.symbol.uppercase(Locale.US) to it.priceUsd }

        val currentValBySym = LinkedHashMap<String, Double>()
        currentValBySym["USD"] = vaultState.account.usdBalance.coerceAtLeast(0.0)
        vaultState.holdings.forEach { h ->
            val sym = h.symbol.uppercase(Locale.US)
            val px = priceBySym[sym] ?: h.avgEntryPrice
            val valUsd = (h.quantity * px).coerceAtLeast(0.0)
            if (valUsd > 0.01) {
                currentValBySym[sym] = valUsd
            }
        }

        val totalPortfolio = currentValBySym.values.sum().coerceAtLeast(vaultState.totalPortfolioEquityUsd.coerceAtLeast(0.0))
        val targetMap = LinkedHashMap<String, Double>()
        targets.forEach { t ->
            val sym = t.symbol.trim().uppercase(Locale.US)
            if (sym.isNotBlank()) targetMap[sym] = t.targetPct.coerceIn(0.0, 100.0)
        }
        val totalTargetPct = targetMap.values.sum()

        // Include every targeted coin AND any currently held coin not in targets (target = 0% -> SELL)
        val allSymbols = LinkedHashSet<String>().apply {
            addAll(targetMap.keys)
            addAll(currentValBySym.keys)
        }

        val plans = allSymbols.map { sym ->
            val currentUsd = currentValBySym[sym] ?: 0.0
            val rawTargetPct = targetMap[sym] ?: 0.0
            val effectiveTargetPct = if (totalTargetPct > 0.0) (rawTargetPct / totalTargetPct) * 100.0 else 0.0
            val currentPct = if (totalPortfolio > 0.0) (currentUsd / totalPortfolio) * 100.0 else 0.0
            val targetUsd = totalPortfolio * (effectiveTargetPct / 100.0)
            val deltaUsd = targetUsd - currentUsd
            val driftPct = currentPct - effectiveTargetPct // positive = overweight, negative = underweight
            val livePx = if (sym == "USD") 1.0 else (priceBySym[sym]
                ?: vaultState.holdings.firstOrNull { it.symbol.equals(sym, ignoreCase = true) }?.avgEntryPrice
                ?: 0.0)

            val exceeds = abs(driftPct) >= driftThresholdPct && abs(deltaUsd) >= minTradeUsd
            val action = when {
                sym == "USD" -> RebalanceActionType.HOLD
                !exceeds -> RebalanceActionType.HOLD
                deltaUsd > 0.0 -> RebalanceActionType.BUY
                else -> RebalanceActionType.SELL
            }
            val qty = if (livePx > 0.0) abs(deltaUsd) / livePx else 0.0

            RebalanceOrderPlan(
                symbol = sym,
                currentValueUsd = currentUsd,
                targetValueUsd = targetUsd,
                currentWeightPct = currentPct,
                targetWeightPct = effectiveTargetPct,
                driftPct = driftPct,
                deltaUsd = deltaUsd,
                livePriceUsd = livePx,
                estimatedQty = qty,
                action = action,
                exceedsThreshold = exceeds
            )
        }.sortedWith(
            compareBy<RebalanceOrderPlan> {
                when (it.action) {
                    RebalanceActionType.SELL -> 0
                    RebalanceActionType.BUY -> 1
                    RebalanceActionType.HOLD -> 2
                }
            }.thenByDescending { abs(it.deltaUsd) }
        )

        val maxDrift = plans.maxOfOrNull { abs(it.driftPct) } ?: 0.0
        val sellOrders = plans.filter { it.action == RebalanceActionType.SELL }
        val buyOrders = plans.filter { it.action == RebalanceActionType.BUY }

        return PortfolioRebalanceSummary(
            totalPortfolioUsd = totalPortfolio,
            totalTargetPct = totalTargetPct,
            driftThresholdPct = driftThresholdPct,
            maxAbsoluteDriftPct = maxDrift,
            needsRebalance = sellOrders.isNotEmpty() || buyOrders.isNotEmpty(),
            totalSellUsd = sellOrders.sumOf { abs(it.deltaUsd) },
            totalBuyUsd = buyOrders.sumOf { abs(it.deltaUsd) },
            orders = plans
        )
    }

    /**
     * Computes a SELL-first, BUY-second rebalance plan directly from a live synced exchange snapshot
     * (e.g., Kraken Pro real spot balances + USD cash).
     */
    fun computeLiveRebalancePlan(
        liveSnapshot: com.example.domain.models.LiveAccountSnapshot?,
        tickers: List<MarketTicker>,
        targets: List<RebalanceTargetAllocation>,
        driftThresholdPct: Double = 3.0,
        minTradeUsd: Double = 10.0
    ): PortfolioRebalanceSummary {
        val snap = liveSnapshot ?: return PortfolioRebalanceSummary(
            totalPortfolioUsd = 0.0,
            totalTargetPct = targets.sumOf { it.targetPct },
            driftThresholdPct = driftThresholdPct,
            maxAbsoluteDriftPct = 0.0,
            needsRebalance = false,
            totalSellUsd = 0.0,
            totalBuyUsd = 0.0,
            orders = emptyList()
        )
        val virtualHoldings = snap.holdings.map { lh ->
            com.example.data.local.PaperHoldingEntity(
                symbol = lh.symbol.uppercase(Locale.US),
                quantity = lh.quantity,
                avgEntryPrice = lh.priceUsd
            )
        }
        val virtualVault = VaultUiState(
            account = com.example.data.local.PaperAccountEntity(usdBalance = snap.availableCashUsd),
            holdings = virtualHoldings,
            totalPortfolioEquityUsd = snap.totalEquityUsd
        )
        return computeRebalancePlan(
            vaultState = virtualVault,
            tickers = tickers,
            targets = targets,
            driftThresholdPct = driftThresholdPct,
            minTradeUsd = minTradeUsd
        )
    }
}
