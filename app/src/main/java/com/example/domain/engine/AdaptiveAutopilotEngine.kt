package com.example.domain.engine

import android.content.Context
import com.example.domain.models.AdaptiveOpportunity
import com.example.domain.models.Candle
import com.example.domain.models.ChartTimeframe
import com.example.domain.models.ExecutionMode
import com.example.domain.models.LiveExecutionRoute
import com.example.domain.models.RiskProfile
import com.example.domain.models.SignalAction
import com.example.domain.models.StrategySignal
import com.example.domain.models.StrategyType
import org.json.JSONObject
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

data class AutopilotAdvancedConfig(
    val trailingStopPct: Double = 6.0,
    val takeProfitPct: Double = 15.0,
    val hardStopLossPct: Double = 5.0,
    val partialTakeProfit: Boolean = true,
    val maxConcurrentCoins: Int = 5,
    val volatilitySizing: Boolean = true,
    val autoProfitRotation: Boolean = true,
    val minConsensusStrategies: Int = 3,
    val cooldownMinutes: Int = 15,
    val exchangeNativeStopLoss: Boolean = true,
    val maxSpreadBps: Int = 120
)

data class AutopilotEvaluatedAsset(
    val opportunity: AdaptiveOpportunity,
    val buyVotes: Int,
    val sellVotes: Int,
    val holdVotes: Int,
    val totalStrategies: Int,
    val atrPct: Double,
    val rsi14: Double,
    val regime: String,
    val consensusAction: SignalAction
)

data class AutopilotManagedPosition(
    val symbol: String,
    val quantity: Double,
    val avgEntryPrice: Double,
    val currentPrice: Double,
    val peakPrice: Double,
    val marketValueUsd: Double,
    val unrealizedPnlUsd: Double,
    val unrealizedPnlPct: Double,
    val drawdownFromPeakPct: Double,
    val trailingStopPrice: Double,
    val hardStopPrice: Double,
    val takeProfitPrice: Double,
    val protectionAction: String?, // null = hold, or "STOP_LOSS" / "TRAILING_STOP" / "TAKE_PROFIT_PARTIAL" / "TAKE_PROFIT_FULL"
    val protectionReason: String?
)

data class AutopilotTelemetrySummary(
    val cycleCount: Int = 0,
    val lastCycleAtMs: Long = 0L,
    val lastActionSummary: String = "Standby — tap START AUTOPILOT or Run Cycle Now.",
    val autopilotBuyCount: Int = 0,
    val autopilotSellCount: Int = 0,
    val autopilotRealizedPnlUsd: Double = 0.0,
    val realizedPnlAvailable: Boolean = false,
    val protectionExitsCount: Int = 0,
    val rotationSwapsCount: Int = 0,
    val managedPositions: List<AutopilotManagedPosition> = emptyList(),
    val consensusBySymbol: Map<String, Pair<Int, Int>> = emptyMap(), // sym -> (buyVotes, totalStrategies)
    val regimeBySymbol: Map<String, String> = emptyMap(),
    val isCycleRunning: Boolean = false,
    val drawdownLockActive: Boolean = false,
    val manualEntriesHalted: Boolean = false,
    val currentDrawdownPct: Double = 0.0,
    val maxDrawdownPct: Double = 12.0
)

object AutopilotConfigStore {
    private const val PREFS_NAME = "lg_adaptive_autopilot_v2"
    private const val KEY_CONFIG = "config_json"
    private const val KEY_PEAKS = "peaks_json"
    private const val KEY_ENTRIES = "entries_json"
    private const val KEY_COOLDOWNS = "cooldowns_json"
    private const val KEY_TP_TRIMMED = "tp_trimmed_json"
    private const val KEY_LIVE_PEAK_EQUITY = "live_peak_equity_usd"
    private const val KEY_MANUAL_ENTRIES_HALTED = "manual_entries_halted"
    private const val KEY_NATIVE_STOP_ORDERS = "native_stop_orders_json"
    private const val KEY_EXECUTION_MODE = "persisted_execution_mode"
    private const val KEY_LIVE_EXECUTION_ROUTE = "persisted_live_execution_route"
    private const val KEY_RESTRICTED_SYMBOLS = "restricted_symbols_json"
    private const val DEFAULT_RESTRICTION_TTL_MS = 7L * 24L * 60L * 60L * 1000L

    fun loadExecutionMode(context: Context): ExecutionMode {
        if (!com.example.data.remote.ReviewTrading.enabled) return ExecutionMode.PAPER
        val raw = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_EXECUTION_MODE, ExecutionMode.PAPER.name)
        return ExecutionMode.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
            ?: ExecutionMode.PAPER
    }

    fun saveExecutionMode(context: Context, mode: ExecutionMode) {
        val safeMode = if (com.example.data.remote.ReviewTrading.enabled) mode else ExecutionMode.PAPER
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_EXECUTION_MODE, safeMode.name)
            .commit()
    }

    fun loadLiveExecutionRoute(context: Context): LiveExecutionRoute {
        val raw = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LIVE_EXECUTION_ROUTE, LiveExecutionRoute.KRAKEN_DIRECT.name)
        return LiveExecutionRoute.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
            ?: LiveExecutionRoute.KRAKEN_DIRECT
    }

    fun saveLiveExecutionRoute(context: Context, route: LiveExecutionRoute) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LIVE_EXECUTION_ROUTE, route.name)
            .commit()
    }

    fun loadConfig(context: Context): AutopilotAdvancedConfig {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_CONFIG, null) ?: return AutopilotAdvancedConfig()
        return runCatching {
            val o = JSONObject(raw)
            AutopilotAdvancedConfig(
                trailingStopPct = o.optDouble("trailingStopPct", 6.0).coerceIn(1.5, 25.0),
                takeProfitPct = o.optDouble("takeProfitPct", 15.0).coerceIn(3.0, 100.0),
                hardStopLossPct = o.optDouble("hardStopLossPct", 5.0).coerceIn(1.5, 25.0),
                partialTakeProfit = o.optBoolean("partialTakeProfit", true),
                maxConcurrentCoins = o.optInt("maxConcurrentCoins", 5).coerceIn(1, 8),
                volatilitySizing = o.optBoolean("volatilitySizing", true),
                autoProfitRotation = o.optBoolean("autoProfitRotation", true),
                minConsensusStrategies = o.optInt("minConsensusStrategies", 3).coerceIn(1, 8),
                cooldownMinutes = o.optInt("cooldownMinutes", 15).coerceIn(0, 120),
                exchangeNativeStopLoss = o.optBoolean("exchangeNativeStopLoss", true),
                maxSpreadBps = o.optInt("maxSpreadBps", 120).coerceIn(0, 300)
            )
        }.getOrDefault(AutopilotAdvancedConfig())
    }

    fun saveConfig(context: Context, config: AutopilotAdvancedConfig) {
        val o = JSONObject().apply {
            put("trailingStopPct", config.trailingStopPct)
            put("takeProfitPct", config.takeProfitPct)
            put("hardStopLossPct", config.hardStopLossPct)
            put("partialTakeProfit", config.partialTakeProfit)
            put("maxConcurrentCoins", config.maxConcurrentCoins)
            put("volatilitySizing", config.volatilitySizing)
            put("autoProfitRotation", config.autoProfitRotation)
            put("minConsensusStrategies", config.minConsensusStrategies)
            put("cooldownMinutes", config.cooldownMinutes)
            put("exchangeNativeStopLoss", config.exchangeNativeStopLoss)
            put("maxSpreadBps", config.maxSpreadBps)
        }
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CONFIG, o.toString())
            .apply()
    }

    // Leave existing live stops and peaks intact. Paper trades get separate state.
    private fun bookKey(context: Context, key: String) =
        if (loadExecutionMode(context) == ExecutionMode.PAPER) "paper_$key" else key

    fun loadPeakPrices(context: Context): MutableMap<String, Double> {
        val raw = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(bookKey(context, KEY_PEAKS), null) ?: return mutableMapOf()
        val out = mutableMapOf<String, Double>()
        runCatching {
            val o = JSONObject(raw)
            val keys = o.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = o.optDouble(k, 0.0)
                if (v > 0.0) out[k.uppercase(Locale.US)] = v
            }
        }
        return out
    }

    fun savePeakPrices(context: Context, peaks: Map<String, Double>) {
        val o = JSONObject()
        peaks.forEach { (k, v) -> if (v > 0.0) o.put(k.uppercase(Locale.US), v) }
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(bookKey(context, KEY_PEAKS), o.toString())
            .apply()
    }

    /** Average entry / cost basis used for live protective SL/TP when the exchange snapshot has no avg fill. */
    fun loadEntryPrices(context: Context): MutableMap<String, Double> {
        val raw = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(bookKey(context, KEY_ENTRIES), null) ?: return mutableMapOf()
        val out = mutableMapOf<String, Double>()
        runCatching {
            val o = JSONObject(raw)
            val keys = o.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = o.optDouble(k, 0.0)
                if (v > 0.0) out[k.uppercase(Locale.US)] = v
            }
        }
        return out
    }

    fun saveEntryPrices(context: Context, entries: Map<String, Double>) {
        val o = JSONObject()
        entries.forEach { (k, v) -> if (v > 0.0) o.put(k.uppercase(Locale.US), v) }
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(bookKey(context, KEY_ENTRIES), o.toString())
            .apply()
    }

    fun loadLivePeakEquityUsd(context: Context): Double =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getFloat(KEY_LIVE_PEAK_EQUITY, 0f).toDouble().coerceAtLeast(0.0)

    fun saveLivePeakEquityUsd(context: Context, peakUsd: Double) {
        if (!peakUsd.isFinite() || peakUsd <= 0.0) return
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putFloat(KEY_LIVE_PEAK_EQUITY, peakUsd.toFloat())
            .apply()
    }

    fun resetLivePeakEquityUsd(context: Context, newPeakUsd: Double) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (newPeakUsd.isFinite() && newPeakUsd > 0.0) {
            prefs.edit().putFloat(KEY_LIVE_PEAK_EQUITY, newPeakUsd.toFloat()).apply()
        } else {
            prefs.edit().remove(KEY_LIVE_PEAK_EQUITY).apply()
        }
    }

    fun isManualEntriesHalted(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_MANUAL_ENTRIES_HALTED, false)

    fun setManualEntriesHalted(context: Context, halted: Boolean) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_MANUAL_ENTRIES_HALTED, halted)
            .apply()
    }

    /** Prevents MainViewModel cycle and background service from double-firing live orders. */
    // Both runners live in the same Android process. A slow scan must never outlive
    // a lease, and process death must never leave a persisted lock behind.
    private val cycle = CycleGate()
    fun tryAcquireCycleLock(owner: String) = cycle.acquire(owner)
    fun releaseCycleLock(owner: String) = cycle.release(owner)
    fun isCycleLocked() = cycle.locked()

    fun loadCooldowns(context: Context): MutableMap<String, Long> {
        val raw = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(bookKey(context, KEY_COOLDOWNS), null) ?: return mutableMapOf()
        val out = mutableMapOf<String, Long>()
        runCatching {
            val o = JSONObject(raw)
            val keys = o.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = o.optLong(k, 0L)
                if (v > 0L) out[k.uppercase(Locale.US)] = v
            }
        }
        return out
    }

    fun saveCooldowns(context: Context, cooldowns: Map<String, Long>) {
        val o = JSONObject()
        cooldowns.forEach { (k, v) -> if (v > 0L) o.put(k.uppercase(Locale.US), v) }
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(bookKey(context, KEY_COOLDOWNS), o.toString())
            .apply()
    }

    fun loadTpTrimmedSymbols(context: Context): MutableSet<String> {
        val raw = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(bookKey(context, KEY_TP_TRIMMED), null) ?: return mutableSetOf()
        return raw.split(",").map { it.trim().uppercase(Locale.US) }.filter { it.isNotBlank() }.toMutableSet()
    }

    fun saveTpTrimmedSymbols(context: Context, symbols: Set<String>) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(bookKey(context, KEY_TP_TRIMMED), symbols.joinToString(","))
            .apply()
    }

    /** Tracks active exchange-native resting stop-loss order IDs (symbol -> exchange txid). */
    fun loadNativeStopOrderIds(context: Context): MutableMap<String, String> {
        val raw = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_NATIVE_STOP_ORDERS, null) ?: return mutableMapOf()
        val out = mutableMapOf<String, String>()
        runCatching {
            val o = JSONObject(raw)
            val keys = o.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = o.optString(k, "").trim()
                if (v.isNotBlank()) out[k.uppercase(Locale.US)] = v
            }
        }
        return out
    }

    fun saveNativeStopOrderIds(context: Context, orderIds: Map<String, String>) {
        val o = JSONObject()
        orderIds.forEach { (k, v) -> if (v.isNotBlank()) o.put(k.uppercase(Locale.US), v.trim()) }
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_NATIVE_STOP_ORDERS, o.toString())
            .apply()
    }

    /**
     * Returns symbols quarantined on [exchangeKey] due to regional/jurisdiction or pair restrictions
     * (for example, Kraken Pro `trading restricted for CA:ON`). Expired entries are pruned lazily.
     */
    fun loadActiveRestrictedSymbolSet(
        context: Context,
        exchangeKey: String,
        nowMs: Long = System.currentTimeMillis()
    ): MutableSet<String> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_RESTRICTED_SYMBOLS, null) ?: return mutableSetOf()
        val scope = exchangeKey.trim().uppercase(Locale.US)
        val active = mutableSetOf<String>()
        runCatching {
            val root = JSONObject(raw)
            val scoped = root.optJSONObject(scope) ?: return@runCatching
            val keys = scoped.keys()
            while (keys.hasNext()) {
                val sym = keys.next()
                val expiresAt = scoped.optLong(sym, 0L)
                if (expiresAt > nowMs) active.add(sym.uppercase(Locale.US))
            }
        }
        return active
    }

    fun markRestrictedSymbol(
        context: Context,
        exchangeKey: String,
        symbol: String,
        ttlMs: Long = DEFAULT_RESTRICTION_TTL_MS,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val sym = symbol.trim().uppercase(Locale.US)
        val scope = exchangeKey.trim().uppercase(Locale.US)
        if (sym.isBlank() || scope.isBlank()) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val root = runCatching {
            JSONObject(prefs.getString(KEY_RESTRICTED_SYMBOLS, null) ?: "{}")
        }.getOrElse { JSONObject() }
        val scoped = root.optJSONObject(scope) ?: JSONObject()
        // Prune expired entries while adding the new one.
        val cleaned = JSONObject()
        val keys = scoped.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val exp = scoped.optLong(k, 0L)
            if (exp > nowMs) cleaned.put(k.uppercase(Locale.US), exp)
        }
        cleaned.put(sym, nowMs + ttlMs.coerceAtLeast(60_000L))
        root.put(scope, cleaned)
        prefs.edit().putString(KEY_RESTRICTED_SYMBOLS, root.toString()).apply()
    }
}

object AdaptiveAutopilotEngine {
    fun validHistory(candles: List<Candle>, timeframe: ChartTimeframe, asOfSec: Long?, minimum: Int): Boolean {
        if (candles.size < minimum || candles.isEmpty()) return false
        if (asOfSec != null) {
            val latest = candles.last().timestampSec
            if (latest <= 0L || latest > asOfSec || asOfSec - latest >= timeframe.krakenInterval * 120L) return false
        }
        return candles.all { c ->
            c.open.isFinite() && c.close.isFinite() && c.low.isFinite() && c.high.isFinite() &&
                c.low > 0 && c.low <= minOf(c.open, c.close) && c.high >= maxOf(c.open, c.close) &&
                c.volume.isFinite() && c.volume >= 0
        } && (1 until candles.size).all { candles[it].timestampSec > candles[it - 1].timestampSec }
    }


    /**
     * Evaluates ALL 11 quant strategies simultaneously on a coin's OHLC candles to produce:
     * - Profit-maximizing strategy selection (weighted by return, win rate, low drawdown, and live signal)
     * - Multi-strategy ensemble consensus (BUY vs SELL vs HOLD vote counts)
     * - ATR(14)% volatility & RSI(14) regime classification
     */
    fun evaluateCoinEnsemble(
        symbol: String,
        exchangeName: String,
        pairLabel: String,
        priceUsd: Double,
        change24hPct: Double,
        volume24hUsd: Double,
        candles: List<Candle>,
        timeframe: ChartTimeframe,
        feeBps: Double,
        slippageBps: Double,
        minConsensus: Int = 3,
        asOfSec: Long? = null,
        spreadBps: Double = 0.0
    ): AutopilotEvaluatedAsset? {
        // Only online scans supply a clock. Accept the forming or last completed bar.
        if (!validHistory(candles, timeframe, asOfSec, 40)) return null
        // Model half the bid/ask spread on each leg, in addition to order slippage.
        val friction = slippageBps + spreadBps / 2.0
        if (!spreadBps.isFinite() || spreadBps < 0 ||
            feeBps + friction >= 10_000.0 || !priceUsd.isFinite() || priceUsd <= 0.0 ||
            !change24hPct.isFinite() || !volume24hUsd.isFinite() || volume24hUsd < 0 ||
            !feeBps.isFinite() || feeBps < 0 || !slippageBps.isFinite() || slippageBps < 0
        ) return null
        val closes = candles.map { it.close }
        val lastClose = closes.lastOrNull()?.takeIf { it > 0.0 } ?: priceUsd
        if (lastClose <= 0.0) return null

        val rsi14 = TechnicalEngine.rsiSeries(closes, 14).lastOrNull() ?: 50.0
        val atr14 = TechnicalEngine.atrSeries(candles, 14).lastOrNull() ?: (lastClose * 0.025)
        val atrPct = ((atr14 / lastClose) * 100.0).coerceIn(0.3, 25.0)
        val sma9 = TechnicalEngine.smaSeries(closes, 9).lastOrNull() ?: lastClose
        val sma21 = TechnicalEngine.smaSeries(closes, 21).lastOrNull() ?: lastClose

        val regime = when {
            atrPct >= 4.5 && lastClose > sma9 -> "BREAKOUT UP"
            atrPct >= 4.5 && lastClose < sma9 -> "HIGH VOL DROP"
            sma9 > sma21 * 1.004 && rsi14 in 48.0..74.0 -> "UPTREND"
            sma9 < sma21 * 0.996 && rsi14 < 48.0 -> "DOWNTREND"
            rsi14 <= 34.0 -> "OVERSOLD BOUNCE"
            rsi14 >= 72.0 -> "OVERBOUGHT"
            else -> "RANGE"
        }

        var buyVotes = 0
        var sellVotes = 0
        var holdVotes = 0
        var bestStrat = StrategyType.TREND_CROSS
        var bestSig: StrategySignal = TechnicalEngine.evaluateStrategy(candles, bestStrat)
        var bestBt = TechnicalEngine.runBacktest(symbol, candles, bestStrat, timeframe, feeBps, friction)
        var bestScore = Double.NEGATIVE_INFINITY

        StrategyType.entries.forEach { strat ->
            val sig = TechnicalEngine.evaluateStrategy(candles, strat)
            when (sig.action) {
                SignalAction.BUY -> buyVotes++
                SignalAction.SELL -> sellVotes++
                SignalAction.HOLD -> holdVotes++
            }
            val bt = TechnicalEngine.runBacktest(symbol, candles, strat, timeframe, feeBps, friction)
            val actBonus = when (sig.action) {
                SignalAction.BUY -> 16.0 + sig.confidence * 14.0
                SignalAction.SELL -> 8.0 + sig.confidence * 9.0
                SignalAction.HOLD -> 0.0
            }
            val tradeCountQuality = if (bt.totalTrades >= 2) 4.0 else 0.0
            val score = (bt.totalReturnPct * 1.85) +
                (bt.winRatePct * 0.38) -
                (bt.maxDrawdownPct * 0.95) +
                actBonus +
                tradeCountQuality +
                (change24hPct.coerceIn(-12.0, 24.0) * 0.42)

            if (score > bestScore) {
                bestScore = score
                bestStrat = strat
                bestSig = sig
                bestBt = bt
            }
        }

        val totalStrats = StrategyType.entries.size
        val consensusBonus = when {
            buyVotes >= minConsensus && buyVotes > sellVotes -> buyVotes * 1.8
            sellVotes >= minConsensus && sellVotes > buyVotes -> sellVotes * 1.2
            else -> -4.0
        }

        val consensusAction = when {
            bestSig.action == SignalAction.BUY && buyVotes >= minConsensus && buyVotes > sellVotes -> SignalAction.BUY
            bestSig.action == SignalAction.SELL && sellVotes >= max(2, minConsensus - 1) && sellVotes >= buyVotes -> SignalAction.SELL
            buyVotes >= max(minConsensus + 1, 5) && buyVotes >= sellVotes + 2 -> SignalAction.BUY
            sellVotes >= max(minConsensus + 1, 5) && sellVotes >= buyVotes + 2 -> SignalAction.SELL
            else -> SignalAction.HOLD
        }

        val normalizedScore = (48.0 + (bestScore + consensusBonus) * 0.62).coerceIn(10.0, 99.0)
        val enrichedReason = "[$regime · $buyVotes/$totalStrats BUY · ATR ${"%.1f".format(Locale.US, atrPct)}%] ${bestSig.reason}"

        val opp = AdaptiveOpportunity(
            symbol = symbol.uppercase(Locale.US),
            exchangeName = exchangeName,
            pairLabel = pairLabel,
            // Indicators are relative to the candle series. Order sizing needs the converted venue mark.
            priceUsd = priceUsd,
            change24hPct = change24hPct,
            volume24hUsd = volume24hUsd,
            recommendedStrategy = bestStrat,
            signalAction = consensusAction,
            signalConfidence = ((bestSig.confidence * 0.65) + (max(buyVotes, sellVotes).toDouble() / totalStrats.toDouble()) * 0.35)
                .coerceIn(0.1, 0.99),
            backtestReturnPct = bestBt.totalReturnPct,
            winRatePct = bestBt.winRatePct,
            maxDrawdownPct = bestBt.maxDrawdownPct,
            profitScore = normalizedScore,
            reason = enrichedReason
        )

        return AutopilotEvaluatedAsset(
            opportunity = opp,
            buyVotes = buyVotes,
            sellVotes = sellVotes,
            holdVotes = holdVotes,
            totalStrategies = totalStrats,
            atrPct = atrPct,
            rsi14 = rsi14,
            regime = regime,
            consensusAction = consensusAction
        )
    }

    /**
     * Evaluates an open position for protective exits:
     * 1. Hard Stop-Loss below average entry
     * 2. Dynamic Trailing Stop-Loss from high-water mark (automatically tightens 35% once up >= +10%)
     * 3. Take-Profit Lock (50% partial trim if enabled and not yet trimmed, or full exit)
     */
    fun evaluatePositionProtection(
        symbol: String,
        quantity: Double,
        avgEntryPrice: Double,
        currentPrice: Double,
        previousPeakPrice: Double,
        alreadyTpTrimmed: Boolean,
        config: AutopilotAdvancedConfig
    ): AutopilotManagedPosition {
        val safeEntry = if (avgEntryPrice > 0.0) avgEntryPrice else currentPrice
        val peak = maxOf(previousPeakPrice, currentPrice, safeEntry)
        val marketVal = quantity * currentPrice
        val costBasis = quantity * safeEntry
        val unrealizedUsd = marketVal - costBasis
        val unrealizedPct = if (safeEntry > 0.0) ((currentPrice - safeEntry) / safeEntry) * 100.0 else 0.0
        val peakGainPct = if (safeEntry > 0.0) ((peak - safeEntry) / safeEntry) * 100.0 else 0.0
        val ddFromPeakPct = if (peak > 0.0) ((peak - currentPrice) / peak) * 100.0 else 0.0

        // Tighten trailing stop automatically after +10% profit to protect runners
        val effectiveTrailPct = if (peakGainPct >= 10.0) {
            (config.trailingStopPct * 0.65).coerceAtLeast(2.0).coerceAtMost(config.trailingStopPct)
        } else {
            config.trailingStopPct
        }

        val trailingStopPx = peak * (1.0 - effectiveTrailPct / 100.0)
        val hardStopPx = safeEntry * (1.0 - config.hardStopLossPct / 100.0)
        val takeProfitPx = safeEntry * (1.0 + config.takeProfitPct / 100.0)

        val (action, reason) = when {
            unrealizedPct <= -config.hardStopLossPct -> {
                "STOP_LOSS" to "Hard Stop-Loss triggered (${"%.2f".format(Locale.US, unrealizedPct)}% <= -${"%.1f".format(Locale.US, config.hardStopLossPct)}%)"
            }
            peakGainPct >= 2.0 && ddFromPeakPct >= effectiveTrailPct -> {
                "TRAILING_STOP" to "Trailing Stop triggered (-${"%.2f".format(Locale.US, ddFromPeakPct)}% from peak $${"%.2f".format(Locale.US, peak)})"
            }
            unrealizedPct >= config.takeProfitPct && config.partialTakeProfit && !alreadyTpTrimmed && marketVal >= 25.0 -> {
                "TAKE_PROFIT_PARTIAL" to "Take-Profit +${"%.2f".format(Locale.US, unrealizedPct)}% hit — locking 50% gains & trailing runner"
            }
            unrealizedPct >= config.takeProfitPct && (!config.partialTakeProfit || !alreadyTpTrimmed) -> {
                "TAKE_PROFIT_FULL" to "Take-Profit +${"%.2f".format(Locale.US, unrealizedPct)}% hit — full profit lock"
            }
            else -> null to null
        }

        return AutopilotManagedPosition(
            symbol = symbol.uppercase(Locale.US),
            quantity = quantity,
            avgEntryPrice = safeEntry,
            currentPrice = currentPrice,
            peakPrice = peak,
            marketValueUsd = marketVal,
            unrealizedPnlUsd = unrealizedUsd,
            unrealizedPnlPct = unrealizedPct,
            drawdownFromPeakPct = ddFromPeakPct,
            trailingStopPrice = trailingStopPx,
            hardStopPrice = hardStopPx,
            takeProfitPrice = takeProfitPx,
            protectionAction = action,
            protectionReason = reason
        )
    }

    /**
     * Computes ATR volatility-adjusted + conviction-weighted USD buy size.
     * Hard limit is available cash (and any remaining daily budget); risk-profile
     * notional caps are intentionally uncapped so buys are never blocked by a daily ceiling.
     */
    fun computeVolatilityAdjustedOrderUsd(
        profile: RiskProfile,
        cashRemainingUsd: Double,
        dailyRemainingUsd: Double,
        atrPct: Double,
        profitScore: Double,
        config: AutopilotAdvancedConfig
    ): Double {
        if (!cashRemainingUsd.isFinite() || !dailyRemainingUsd.isFinite() ||
            !atrPct.isFinite() || atrPct < 0 || !profitScore.isFinite() || profitScore !in 0.0..100.0
        ) return 0.0
        val orderCap = if (RiskProfile.isUnlimited(profile.maxOrderUsd)) {
            cashRemainingUsd
        } else {
            profile.maxOrderUsd
        }
        val dailyCap = if (RiskProfile.isUnlimited(profile.maxDailyNotionalUsd)) {
            cashRemainingUsd
        } else {
            dailyRemainingUsd
        }
        val hardCap = minOf(orderCap, cashRemainingUsd * 0.95, dailyCap, dailyRemainingUsd)
        if (hardCap < 10.0) return 0.0
        if (!config.volatilitySizing) return hardCap

        // Baseline target volatility ~2.8% ATR; scale down on wild coins, scale up cleanly on high-conviction steady trends
        val volScale = (2.8 / atrPct.coerceIn(1.0, 10.0)).coerceIn(0.45, 1.15)
        val convictionScale = (0.65 + ((profitScore - 50.0).coerceIn(0.0, 49.0) / 49.0) * 0.45).coerceIn(0.65, 1.10)
        return (hardCap * volScale * convictionScale).coerceIn(10.0, hardCap)
    }

    /**
     * Detects exchange rejection messages indicating a specific symbol cannot be traded in the
     * user's jurisdiction or is unavailable on the venue (e.g. Kraken Pro
     * `EAccount:Invalid permissions:TNSR trading restricted for CA:ON`).
     * Transient errors (rate limits, network timeouts, insufficient funds, missing API trade scope)
     * must return false so valid coins are not falsely quarantined.
     */
    fun isExchangeSymbolRestrictionError(errorMessage: String?): Boolean {
        val msg = errorMessage?.lowercase(Locale.US)?.trim().orEmpty()
        if (msg.isBlank()) return false
        val directMarkers = listOf(
            "trading restricted",
            "restricted for",
            "not available in your region",
            "not available in your jurisdiction",
            "not supported in your region",
            "not supported in your jurisdiction",
            "unavailable in your region",
            "geo-restricted",
            "georestricted",
            "prohibited in your",
            "not allowed to trade",
            "unknown asset pair",
            "invalid asset pair",
            "pair is suspended",
            "market is suspended",
            "symbol is not tradable",
            "not tradable",
            "not tradeable",
            "delisted"
        )
        if (directMarkers.any { msg.contains(it) }) return true
        // Kraken returns "EAccount:Invalid permissions:<SYM> trading restricted for <REGION>"
        if (msg.contains("invalid permissions") && (msg.contains("restricted") || msg.contains("jurisdiction") || msg.contains("region"))) {
            return true
        }
        return false
    }
}

internal class CycleGate {
    private val active = java.util.concurrent.atomic.AtomicReference<String?>(null)
    fun acquire(owner: String) = active.compareAndSet(null, owner)
    fun locked() = active.get() != null
    fun release(owner: String) {
        val current = active.get()
        if (current == owner) active.compareAndSet(current, null)
    }
}
