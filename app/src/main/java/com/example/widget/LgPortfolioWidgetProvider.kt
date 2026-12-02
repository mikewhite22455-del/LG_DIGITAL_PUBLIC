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

class LgPortfolioWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { widgetId ->
            updateSingleWidget(context, appWidgetManager, widgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH_PORTFOLIO_WIDGET) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val pinned = LgWidgetDataStore.loadPinnedSymbols(context)
                    val fetched = MarketApiClient().fetchKrakenBulkTickers(pinned).getOrDefault(emptyList())
                    if (fetched.isNotEmpty()) {
                        LgWidgetDataStore.updatePinnedQuotes(context, fetched)
                    }
                    refreshAll(context)
                    LgTickerWatchWidgetProvider.refreshAll(context)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    companion object {
        const val ACTION_REFRESH_PORTFOLIO_WIDGET = "com.example.widget.ACTION_REFRESH_PORTFOLIO_WIDGET"

        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, LgPortfolioWidgetProvider::class.java)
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
            val views = RemoteViews(context.packageName, R.layout.widget_portfolio_summary)

            // Open LG Digital on root tap
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPending = PendingIntent.getActivity(
                context,
                1001,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_portfolio_root, openPending)

            // Refresh button tap
            val refreshIntent = Intent(context, LgPortfolioWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_PORTFOLIO_WIDGET
            }
            val refreshPending = PendingIntent.getBroadcast(
                context,
                1002,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_refresh_btn, refreshPending)

            views.setTextViewText(R.id.widget_equity_value, Formatters.formatUsd(snap.totalEquityUsd))

            val isPos = snap.dailyPnlUsd >= 0.0
            val sign = if (isPos) "+" else ""
            val pnlText = "$sign${Formatters.formatUsd(snap.dailyPnlUsd)} (${Formatters.formatPct(snap.dailyPnlPct)})"
            views.setTextViewText(R.id.widget_pnl_badge, pnlText)
            views.setTextColor(
                R.id.widget_pnl_badge,
                if (isPos) Color.parseColor("#2CE8C6") else Color.parseColor("#FF5E7E")
            )
            views.setInt(
                R.id.widget_pnl_badge,
                "setBackgroundResource",
                if (isPos) R.drawable.bg_widget_pill_green else R.drawable.bg_widget_pill_red
            )

            val updatedLabel = if (snap.updatedAtMs > 0L) {
                "Kraken Live · ${SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(snap.updatedAtMs))}"
            } else {
                "Tap ↻ for Live Kraken"
            }
            views.setTextViewText(R.id.widget_updated_label, updatedLabel)

            // Populate up to 3 pinned coin rows
            val rowIds = listOf(
                Triple(R.id.widget_coin1_sym, R.id.widget_coin1_price, R.id.widget_coin1_chg),
                Triple(R.id.widget_coin2_sym, R.id.widget_coin2_price, R.id.widget_coin2_chg),
                Triple(R.id.widget_coin3_sym, R.id.widget_coin3_price, R.id.widget_coin3_chg)
            )
            val bySym = snap.quotes.associateBy { it.symbol.uppercase(Locale.US) }
            rowIds.forEachIndexed { idx, (symId, priceId, chgId) ->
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
