package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.core.Formatters
import com.example.data.remote.MarketApiClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class LgTickerWatchWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { id ->
            updateSingleWidget(context, appWidgetManager, id)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH_TICKER_WIDGET) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val pinned = LgWidgetDataStore.loadPinnedSymbols(context)
                    val fetched = MarketApiClient().fetchKrakenBulkTickers(pinned).getOrDefault(emptyList())
                    if (fetched.isNotEmpty()) {
                        LgWidgetDataStore.updatePinnedQuotes(context, fetched)
                    }
                    refreshAll(context)
                    LgPortfolioWidgetProvider.refreshAll(context)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    companion object {
        const val ACTION_REFRESH_TICKER_WIDGET = "com.example.widget.ACTION_REFRESH_TICKER_WIDGET"

        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, LgTickerWatchWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            ids.forEach { id ->
                updateSingleWidget(context, manager, id)
            }
        }

        private fun updateSingleWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val snap = LgWidgetDataStore.loadSnapshot(context)
            val views = RemoteViews(context.packageName, R.layout.widget_ticker_watch)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPending = PendingIntent.getActivity(
                context,
                2001,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_ticker_root, openPending)

            val refreshIntent = Intent(context, LgTickerWatchWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_TICKER_WIDGET
            }
            val refreshPending = PendingIntent.getBroadcast(
                context,
                2002,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_ticker_refresh_btn, refreshPending)

            val updatedLabel = if (snap.updatedAtMs > 0L) {
                "KRAKEN · ${SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(snap.updatedAtMs))}"
            } else {
                "KRAKEN PINNED COINS"
            }
            views.setTextViewText(R.id.widget_ticker_header, updatedLabel)

            val slots = listOf(
                Triple(R.id.ticker_slot1_sym, R.id.ticker_slot1_price, R.id.ticker_slot1_chg),
                Triple(R.id.ticker_slot2_sym, R.id.ticker_slot2_price, R.id.ticker_slot2_chg),
                Triple(R.id.ticker_slot3_sym, R.id.ticker_slot3_price, R.id.ticker_slot3_chg),
                Triple(R.id.ticker_slot4_sym, R.id.ticker_slot4_price, R.id.ticker_slot4_chg)
            )
            val bySym = snap.quotes.associateBy { it.symbol.uppercase(Locale.US) }
            slots.forEachIndexed { idx, (symId, priceId, chgId) ->
                val sym = snap.pinnedSymbols.getOrNull(idx) ?: "—"
                val quote = bySym[sym]
                views.setTextViewText(symId, sym)
                views.setTextViewText(
                    priceId,
                    if (quote != null && quote.priceUsd > 0.0) Formatters.formatUsd(quote.priceUsd) else "—"
                )
                val chg = quote?.change24hPct ?: 0.0
                views.setTextViewText(chgId, if (quote != null) Formatters.formatPct(chg) else "—")
                views.setTextColor(
                    chgId,
                    if (chg >= 0.0) Color.parseColor("#2CE8C6") else Color.parseColor("#FF5E7E")
                )
            }

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
