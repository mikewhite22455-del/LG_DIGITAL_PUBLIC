package com.example.core

import android.content.Context
import com.example.domain.engine.KrakenScreenerEngine
import com.example.domain.models.MarketTicker
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

enum class AlertDirection(val code: String, val label: String, val unitSuffix: String) {
    ABOVE("ABOVE", "Price Above", "USD"),
    BELOW("BELOW", "Price Below", "USD"),
    PCT_UP("PCT_UP", "24h Move +%", "%"),
    PCT_DOWN("PCT_DOWN", "24h Move -%", "%"),
    RSI_BELOW("RSI_BELOW", "RSI Oversold <", "RSI"),
    RSI_ABOVE("RSI_ABOVE", "RSI Overbought >", "RSI");

    companion object {
        fun fromCode(code: String?): AlertDirection =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: ABOVE
    }
}

data class PriceRsiAlertRule(
    val id: String,
    val symbol: String,
    val direction: AlertDirection,
    val threshold: Double,
    val enabled: Boolean = true,
    val lastTriggeredAtMs: Long = 0L,
    val lastTriggeredSummary: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
) {
    fun formatRuleDescription(): String = when (direction) {
        AlertDirection.ABOVE -> "$symbol ≥ ${Formatters.formatUsd(threshold)}"
        AlertDirection.BELOW -> "$symbol ≤ ${Formatters.formatUsd(threshold)}"
        AlertDirection.PCT_UP -> "$symbol 24h ≥ +${"%.1f".format(Locale.US, threshold)}%"
        AlertDirection.PCT_DOWN -> "$symbol 24h ≤ -${"%.1f".format(Locale.US, threshold)}%"
        AlertDirection.RSI_BELOW -> "$symbol RSI(14) ≤ ${"%.0f".format(Locale.US, threshold)}"
        AlertDirection.RSI_ABOVE -> "$symbol RSI(14) ≥ ${"%.0f".format(Locale.US, threshold)}"
    }
}

data class AlertTriggerEvent(
    val id: String,
    val symbol: String,
    val title: String,
    val message: String,
    val triggeredAtMs: Long
)

data class CustomWatchlist(
    val id: String,
    val name: String,
    val symbols: List<String>,
    val pinnedToWidget: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis()
)

object WatchlistAndAlertStore {

    private const val PREFS_NAME = "lg_research_watchlists_alerts_v1"
    private const val KEY_WATCHLISTS = "custom_watchlists_json"
    private const val KEY_ALERTS = "price_rsi_alerts_json"
    private const val KEY_HISTORY = "alert_trigger_history_json"
    private const val ALERT_COOLDOWN_MS = 30L * 60L * 1000L

    fun loadWatchlists(context: Context): List<CustomWatchlist> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_WATCHLISTS, null)
        if (raw.isNullOrBlank()) {
            val defaults = listOf(
                CustomWatchlist(
                    id = "core_kraken",
                    name = "Core Kraken",
                    symbols = listOf("BTC", "ETH", "SOL", "XRP", "LINK", "ADA"),
                    pinnedToWidget = true
                ),
                CustomWatchlist(
                    id = "alt_momentum",
                    name = "Altcoin Momentum",
                    symbols = listOf("AVAX", "DOGE", "SUI", "DOT", "NEAR", "UNI"),
                    pinnedToWidget = false
                )
            )
            saveWatchlists(context, defaults)
            return defaults
        }
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = obj.optString("id").ifBlank { "wl_$i" }
                val name = obj.optString("name").ifBlank { "Watchlist" }
                val symsArr = obj.optJSONArray("symbols") ?: JSONArray()
                val syms = (0 until symsArr.length())
                    .mapNotNull { j -> symsArr.optString(j).trim().uppercase(Locale.US).takeIf { it.isNotBlank() } }
                    .distinct()
                CustomWatchlist(
                    id = id,
                    name = name,
                    symbols = syms,
                    pinnedToWidget = obj.optBoolean("pinnedToWidget", false),
                    updatedAtMs = obj.optLong("updatedAtMs", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveWatchlists(context: Context, lists: List<CustomWatchlist>) {
        val arr = JSONArray()
        lists.forEach { wl ->
            val symsArr = JSONArray()
            wl.symbols.forEach { symsArr.put(it.uppercase(Locale.US)) }
            arr.put(
                JSONObject().apply {
                    put("id", wl.id)
                    put("name", wl.name)
                    put("symbols", symsArr)
                    put("pinnedToWidget", wl.pinnedToWidget)
                    put("updatedAtMs", wl.updatedAtMs)
                }
            )
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_WATCHLISTS, arr.toString())
            .apply()
    }

    fun loadAlerts(context: Context): List<PriceRsiAlertRule> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_ALERTS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val sym = obj.optString("symbol").trim().uppercase(Locale.US)
                if (sym.isBlank()) return@mapNotNull null
                PriceRsiAlertRule(
                    id = obj.optString("id").ifBlank { "${sym}_${i}" },
                    symbol = sym,
                    direction = AlertDirection.fromCode(obj.optString("direction")),
                    threshold = obj.optDouble("threshold", 0.0),
                    enabled = obj.optBoolean("enabled", true),
                    lastTriggeredAtMs = obj.optLong("lastTriggeredAtMs", 0L),
                    lastTriggeredSummary = obj.optString("lastTriggeredSummary", ""),
                    createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveAlerts(context: Context, alerts: List<PriceRsiAlertRule>) {
        val arr = JSONArray()
        alerts.forEach { a ->
            arr.put(
                JSONObject().apply {
                    put("id", a.id)
                    put("symbol", a.symbol.uppercase(Locale.US))
                    put("direction", a.direction.code)
                    put("threshold", a.threshold)
                    put("enabled", a.enabled)
                    put("lastTriggeredAtMs", a.lastTriggeredAtMs)
                    put("lastTriggeredSummary", a.lastTriggeredSummary)
                    put("createdAtMs", a.createdAtMs)
                }
            )
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ALERTS, arr.toString())
            .apply()
    }

    fun loadTriggerHistory(context: Context): List<AlertTriggerEvent> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                AlertTriggerEvent(
                    id = obj.optString("id"),
                    symbol = obj.optString("symbol"),
                    title = obj.optString("title"),
                    message = obj.optString("message"),
                    triggeredAtMs = obj.optLong("triggeredAtMs", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun appendTriggerHistory(context: Context, events: List<AlertTriggerEvent>) {
        if (events.isEmpty()) return
        val merged = (events + loadTriggerHistory(context)).distinctBy { it.id }.take(40)
        val arr = JSONArray()
        merged.forEach { ev ->
            arr.put(
                JSONObject().apply {
                    put("id", ev.id)
                    put("symbol", ev.symbol)
                    put("title", ev.title)
                    put("message", ev.message)
                    put("triggeredAtMs", ev.triggeredAtMs)
                }
            )
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_HISTORY, arr.toString())
            .apply()
    }

    data class AlertEvaluationOutcome(
        val updatedAlerts: List<PriceRsiAlertRule>,
        val triggeredEvents: List<AlertTriggerEvent>
    )

    fun evaluateAlerts(
        alerts: List<PriceRsiAlertRule>,
        tickersBySymbol: Map<String, MarketTicker>,
        nowMs: Long = System.currentTimeMillis(),
        ignoreCooldown: Boolean = false
    ): AlertEvaluationOutcome {
        val triggered = ArrayList<AlertTriggerEvent>()
        val updated = alerts.map { rule ->
            if (!rule.enabled) return@map rule
            if (!ignoreCooldown && rule.lastTriggeredAtMs > 0L && (nowMs - rule.lastTriggeredAtMs) < ALERT_COOLDOWN_MS) {
                return@map rule
            }
            val ticker = tickersBySymbol[rule.symbol.uppercase(Locale.US)] ?: return@map rule
            if (ticker.priceUsd <= 0.0) return@map rule
            val rsi = KrakenScreenerEngine.computeRsi14(ticker)

            val hit = when (rule.direction) {
                AlertDirection.ABOVE -> ticker.priceUsd >= rule.threshold
                AlertDirection.BELOW -> ticker.priceUsd <= rule.threshold
                AlertDirection.PCT_UP -> ticker.change24hPct >= rule.threshold
                AlertDirection.PCT_DOWN -> ticker.change24hPct <= -rule.threshold
                AlertDirection.RSI_BELOW -> rsi <= rule.threshold
                AlertDirection.RSI_ABOVE -> rsi >= rule.threshold
            }

            if (hit) {
                val title = "LG Alert · ${rule.formatRuleDescription()}"
                val detail = "Spot ${Formatters.formatUsd(ticker.priceUsd)} (${Formatters.formatPct(ticker.change24hPct)} 24h) · RSI(14) ${"%.1f".format(Locale.US, rsi)}"
                triggered.add(
                    AlertTriggerEvent(
                        id = "${rule.id}_$nowMs",
                        symbol = rule.symbol,
                        title = title,
                        message = detail,
                        triggeredAtMs = nowMs
                    )
                )
                rule.copy(
                    lastTriggeredAtMs = nowMs,
                    lastTriggeredSummary = detail
                )
            } else {
                rule
            }
        }
        return AlertEvaluationOutcome(updatedAlerts = updated, triggeredEvents = triggered)
    }
}
