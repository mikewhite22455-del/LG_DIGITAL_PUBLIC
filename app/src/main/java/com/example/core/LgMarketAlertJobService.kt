package com.example.core

import android.app.job.JobParameters
import android.app.job.JobService
import com.example.data.remote.MarketApiClient
import com.example.widget.LgPortfolioWidgetProvider
import com.example.widget.LgTickerWatchWidgetProvider
import com.example.widget.LgWidgetDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Periodic Android JobService that polls live Kraken public tickers for active user alerts
 * and pinned Home Screen widget coins, dispatching local push notifications when rules trigger.
 */
class LgMarketAlertJobService : JobService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var runningJob: Job? = null

    override fun onStartJob(params: JobParameters?): Boolean {
        val appContext = applicationContext
        runningJob = serviceScope.launch {
            try {
                val alerts = WatchlistAndAlertStore.loadAlerts(appContext)
                val pinnedSymbols = LgWidgetDataStore.loadPinnedSymbols(appContext)
                val activeAlertSymbols = alerts.filter { it.enabled }.map { it.symbol }
                val allNeeded = (activeAlertSymbols + pinnedSymbols).distinct()

                if (allNeeded.isNotEmpty()) {
                    val client = MarketApiClient()
                    val fetched = client.fetchKrakenBulkTickers(allNeeded).getOrDefault(emptyList())
                    if (fetched.isNotEmpty()) {
                        val tickerMap = fetched.associateBy { it.symbol.uppercase() }

                        // 1. Evaluate Price & RSI alerts and push notifications
                        if (alerts.any { it.enabled }) {
                            val outcome = WatchlistAndAlertStore.evaluateAlerts(
                                alerts = alerts,
                                tickersBySymbol = tickerMap
                            )
                            if (outcome.triggeredEvents.isNotEmpty()) {
                                WatchlistAndAlertStore.saveAlerts(appContext, outcome.updatedAlerts)
                                WatchlistAndAlertStore.appendTriggerHistory(appContext, outcome.triggeredEvents)
                                AlertNotificationManager.postAlertEvents(appContext, outcome.triggeredEvents)
                            }
                        }

                        // 2. Refresh Android Home Screen Widgets with latest Kraken quotes
                        LgWidgetDataStore.updatePinnedQuotes(appContext, fetched)
                        LgPortfolioWidgetProvider.refreshAll(appContext)
                        LgTickerWatchWidgetProvider.refreshAll(appContext)
                    }
                }

                // 3. Watchdog: keep Autopilot & Optimizer Scanner alive in the user's persisted LIVE/PAPER mode
                if (
                    AutopilotForegroundService.isAutopilotArmedPref(appContext) &&
                    AutopilotForegroundService.isBackgroundEnabledPref(appContext) &&
                    !AutopilotForegroundService.isRunning.value
                ) {
                    val mode = com.example.domain.engine.AutopilotConfigStore.loadExecutionMode(appContext)
                    val route = com.example.domain.engine.AutopilotConfigStore.loadLiveExecutionRoute(appContext)
                    val profile = AutopilotForegroundService.loadSavedProfileName(appContext)
                    AutopilotForegroundService.start(appContext, mode, route, profile)
                }

                // 4. Home Mine Z15 Pro thermal & offline watchdog (remote telemetry alerts)
                runCatching { HomeMineWatchdog.runHealthCheck(appContext) }
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        runningJob?.cancel()
        return true
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
