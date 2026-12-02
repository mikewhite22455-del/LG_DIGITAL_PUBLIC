package com.example.widget

import android.content.Context
import com.example.domain.models.MarketTicker
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class WidgetCoinQuote(
    val symbol: String,
    val priceUsd: Double,
    val change24hPct: Double
)

data class WidgetPortfolioSnapshot(
    val totalEquityUsd: Double = 10_000.0,
    val dailyPnlUsd: Double = 0.0,
    val dailyPnlPct: Double = 0.0,
    val holdingsCount: Int = 0,
    val pinnedSymbols: List<String> = listOf("BTC", "ETH", "SOL", "XRP"),
    val quotes: List<WidgetCoinQuote> = emptyList(),
    val updatedAtMs: Long = 0L
)

object LgWidgetDataStore {

    private const val PREFS_NAME = "lg_home_widget_snapshot_v1"
    private const val KEY_EQUITY = "total_equity_usd"
    private const val KEY_PNL_USD = "daily_pnl_usd"
    private const val KEY_PNL_PCT = "daily_pnl_pct"
    private const val KEY_HOLDINGS_COUNT = "holdings_count"
    private const val KEY_PINNED_CSV = "pinned_symbols_csv"
    private const val KEY_QUOTES_JSON = "quotes_json"
    private const val KEY_UPDATED_MS = "updated_at_ms"

    private val DEFAULT_PINNED = listOf("BTC", "ETH", "SOL", "XRP")

    fun loadPinnedSymbols(context: Context): List<String> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val csv = prefs.getString(KEY_PINNED_CSV, null) ?: return DEFAULT_PINNED
        return csv.split(",")
            .map { it.trim().uppercase(Locale.US) }
            .filter { it.isNotBlank() }
            .distinct()
            .take(4)
            .ifEmpty { DEFAULT_PINNED }
    }

    fun savePinnedSymbols(context: Context, symbols: List<String>) {
        val cleaned = symbols
            .map { it.trim().uppercase(Locale.US) }
            .filter { it.isNotBlank() }
            .distinct()
            .take(4)
            .ifEmpty { DEFAULT_PINNED }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PINNED_CSV, cleaned.joinToString(","))
            .apply()
    }

    fun updatePortfolioAndQuotes(
        context: Context,
        totalEquityUsd: Double,
        dailyPnlUsd: Double,
        dailyPnlPct: Double,
        holdingsCount: Int,
        tickers: List<MarketTicker>
    ) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val pinned = loadPinnedSymbols(context)
        val bySym = tickers.associateBy { it.symbol.uppercase(Locale.US) }
        val existingQuotes = loadSnapshot(context).quotes.associateBy { it.symbol.uppercase(Locale.US) }

        val updatedQuotes = pinned.mapNotNull { sym ->
            val live = bySym[sym]
            when {
                live != null && live.priceUsd > 0.0 -> WidgetCoinQuote(sym, live.priceUsd, live.change24hPct)
                existingQuotes[sym] != null -> existingQuotes[sym]
                else -> null
            }
        }

        prefs.edit()
            .putFloat(KEY_EQUITY, totalEquityUsd.toFloat())
            .putFloat(KEY_PNL_USD, dailyPnlUsd.toFloat())
            .putFloat(KEY_PNL_PCT, dailyPnlPct.toFloat())
            .putInt(KEY_HOLDINGS_COUNT, holdingsCount)
            .putString(KEY_QUOTES_JSON, encodeQuotes(updatedQuotes))
            .putLong(KEY_UPDATED_MS, System.currentTimeMillis())
            .apply()
    }

    fun updatePinnedQuotes(context: Context, tickers: List<MarketTicker>) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val pinned = loadPinnedSymbols(context)
        val bySym = tickers.associateBy { it.symbol.uppercase(Locale.US) }
        val existingQuotes = loadSnapshot(context).quotes.associateBy { it.symbol.uppercase(Locale.US) }

        val updatedQuotes = pinned.mapNotNull { sym ->
            val live = bySym[sym]
            when {
                live != null && live.priceUsd > 0.0 -> WidgetCoinQuote(sym, live.priceUsd, live.change24hPct)
                existingQuotes[sym] != null -> existingQuotes[sym]
                else -> null
            }
        }

        prefs.edit()
            .putString(KEY_QUOTES_JSON, encodeQuotes(updatedQuotes))
            .putLong(KEY_UPDATED_MS, System.currentTimeMillis())
            .apply()
    }

    fun loadSnapshot(context: Context): WidgetPortfolioSnapshot {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val pinned = loadPinnedSymbols(context)
        val rawQuotes = prefs.getString(KEY_QUOTES_JSON, null)
        val quotes = if (rawQuotes.isNullOrBlank()) {
            emptyList()
        } else {
            runCatching {
                val arr = JSONArray(rawQuotes)
                (0 until arr.length()).mapNotNull { i ->
                    val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                    val sym = obj.optString("symbol").trim().uppercase(Locale.US)
                    if (sym.isBlank()) return@mapNotNull null
                    WidgetCoinQuote(
                        symbol = sym,
                        priceUsd = obj.optDouble("priceUsd", 0.0),
                        change24hPct = obj.optDouble("change24hPct", 0.0)
                    )
                }
            }.getOrDefault(emptyList())
        }

        return WidgetPortfolioSnapshot(
            totalEquityUsd = prefs.getFloat(KEY_EQUITY, 10_000f).toDouble(),
            dailyPnlUsd = prefs.getFloat(KEY_PNL_USD, 0f).toDouble(),
            dailyPnlPct = prefs.getFloat(KEY_PNL_PCT, 0f).toDouble(),
            holdingsCount = prefs.getInt(KEY_HOLDINGS_COUNT, 0),
            pinnedSymbols = pinned,
            quotes = quotes,
            updatedAtMs = prefs.getLong(KEY_UPDATED_MS, 0L)
        )
    }

    private fun encodeQuotes(quotes: List<WidgetCoinQuote>): String {
        val arr = JSONArray()
        quotes.forEach { q ->
            arr.put(
                JSONObject().apply {
                    put("symbol", q.symbol)
                    put("priceUsd", q.priceUsd)
                    put("change24hPct", q.change24hPct)
                }
            )
        }
        return arr.toString()
    }
}
