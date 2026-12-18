package com.example.core

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.local.EncryptedExchangeCredentialStore
import com.example.data.local.TradingRepository
import com.example.data.remote.LiveTradingClient
import com.example.data.remote.MarketApiClient
import com.example.domain.engine.AdaptiveAutopilotEngine
import com.example.domain.engine.AutopilotConfigStore
import com.example.domain.engine.OpenOrdersEngine
import com.example.domain.engine.PaperOpenOrderStore
import com.example.domain.engine.TechnicalEngine
import com.example.domain.models.ChartTimeframe
import com.example.domain.models.ConnectedExchange
import com.example.domain.models.ExecutionMode
import com.example.domain.models.LiveExecutionRoute
import com.example.domain.models.RiskProfile
import com.example.domain.models.SignalAction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.max

/**
 * User-visible dataSync Foreground Service that keeps Adaptive Autopilot v2
 * scanning markets, checking Hard Stop-Loss / Dynamic Trailing Stop / Take-Profit locks,
 * evaluating paper limit/stop orders, and executing buys & sells even while the app
 * is backgrounded or the screen is off.
 */
class AutopilotForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var loopJob: Job? = null

    init {
        AccountServiceWork.register(checkNotNull(serviceScope.coroutineContext[Job]))
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Recheck on delivery, including queued scans and sticky process recreation.
        if (AccountDeletionRecovery.load(applicationContext).retryLocalCleanup ||
            (intent?.action != ACTION_PAUSE && intent?.action != ACTION_STOP &&
                !isBackgroundEnabledPref(applicationContext))
        ) {
            // A previously dispatched foreground start still needs its notification.
            // Never arm the account or start a scan for this stale request.
            if (intent?.action == ACTION_START && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching {
                    ensureChannel(this)
                    promoteMonitor(buildNotification("OFF", "Stopped", "Background monitoring disabled."))
                }
            }
            stopSelfSafely()
            _statusText.value = "Background monitoring off. Review orders before enabling it again."
            return START_NOT_STICKY
        }
        when (intent?.action) {
            ACTION_PAUSE -> {
                setAutopilotArmedPref(applicationContext, false)
                serviceScope.launch {
                    runCatching {
                        val db = AppDatabase.getInstance(applicationContext)
                        TradingRepository(db.appDao()).updateAccountConfig(autopilotRunning = false)
                    }
                    stopSelfSafely()
                }
                return START_NOT_STICKY
            }
            ACTION_STOP -> {
                stopSelfSafely()
                return START_NOT_STICKY
            }
            ACTION_SCAN_NOW -> {
                val mode = AutopilotConfigStore.loadExecutionMode(applicationContext)
                val route = AutopilotConfigStore.loadLiveExecutionRoute(applicationContext)
                val savedProfile = loadSavedProfileName(applicationContext)
                updateNotification(
                    if (mode == ExecutionMode.LIVE) "LIVE (${route.shortBadge})" else "PAPER",
                    savedProfile,
                    "Running instant Autopilot & Optimizer scan..."
                )
                startMonitoringLoop(savedProfile)
                return START_STICKY
            }
        }

        val persistedMode = AutopilotConfigStore.loadExecutionMode(applicationContext)
        val persistedRoute = AutopilotConfigStore.loadLiveExecutionRoute(applicationContext)
        val isLive = if (!com.example.data.remote.ReviewTrading.enabled) false else if (intent?.hasExtra(EXTRA_IS_LIVE) == true) {
            intent.getBooleanExtra(EXTRA_IS_LIVE, persistedMode == ExecutionMode.LIVE)
        } else {
            persistedMode == ExecutionMode.LIVE || loadSavedLiveFlag(applicationContext)
        }
        val routeName = intent?.getStringExtra(EXTRA_ROUTE_NAME) ?: persistedRoute.name
        val profileName = intent?.getStringExtra(EXTRA_PROFILE_NAME) ?: loadSavedProfileName(applicationContext)
        saveServicePrefs(applicationContext, isLive, routeName, profileName)
        setAutopilotArmedPref(applicationContext, true)

        ensureChannel(this)
        val initialNotif = buildNotification(
            modeLabel = if (isLive) "LIVE ($routeName)" else "PAPER",
            profileName = profileName,
            detail = "Background scan starting. Android may limit runtime."
        )
        runCatching {
            promoteMonitor(initialNotif)
        }.onFailure {
            suspendBackgroundMonitoring()
            return START_NOT_STICKY
        }
        _isRunning.value = true
        _statusText.value = "Autopilot & Optimizer Scanner active ($profileName · ${if (isLive) "LIVE" else "PAPER"})"

        startMonitoringLoop(profileName)
        return START_STICKY
    }

    private fun promoteMonitor(initialNotif: Notification) {
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            initialNotif,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            } else {
                0
            }
        )
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        // If user swipes the app away from Recents while Autopilot is armed, keep LIVE Autopilot & Optimizer running.
        if (isAutopilotArmedPref(applicationContext) && isBackgroundEnabledPref(applicationContext)) {
            val mode = AutopilotConfigStore.loadExecutionMode(applicationContext)
            val route = AutopilotConfigStore.loadLiveExecutionRoute(applicationContext)
            val profile = loadSavedProfileName(applicationContext)
            start(applicationContext, mode, route, profile)
        }
    }

    private fun startMonitoringLoop(profileName: String) {
        loopJob?.cancel()
        loopJob = serviceScope.launch {
            val apiClient = MarketApiClient()
            val liveClient = LiveTradingClient(com.example.domain.engine.KrakenMarketJournal(noBackupFilesDir))
            val credStore = EncryptedExchangeCredentialStore(applicationContext)
            val db = AppDatabase.getInstance(applicationContext)
            val repo = TradingRepository(db.appDao())
            var cycleCounter = 0

            while (isActive) {
                cycleCounter++
                runCatching {
                    val acct = db.appDao().observeAccount().first() ?: return@runCatching
                    if (!acct.autopilotRunning) {
                        setAutopilotArmedPref(applicationContext, false)
                        stopSelfSafely()
                        return@launch
                    }
                    // Always read the latest persisted LIVE/PAPER mode & route so we NEVER revert to PAPER.
                    val currentMode = AutopilotConfigStore.loadExecutionMode(applicationContext)
                    val route = AutopilotConfigStore.loadLiveExecutionRoute(applicationContext)
                    if ((currentMode == ExecutionMode.LIVE && !com.example.data.remote.ReviewTrading.enabled) ||
                        !route.supported || !isAutopilotArmedPref(applicationContext)) {
                        setAutopilotArmedPref(applicationContext, false)
                        stopSelfSafely()
                        return@launch
                    }
                    val isLive = currentMode == ExecutionMode.LIVE
                    val routeName = route.name

                    if (TechnicalEngine.isInsideStopSchedule(acct.stopSchedule)) {
                        updateNotification(
                            if (isLive) "LIVE (${route.shortBadge})" else "PAPER",
                            profileName,
                            "Quiet window active (${acct.stopSchedule}) — standing by."
                        )
                        return@runCatching
                    }

                    val creds = credStore.getCredentials()
                    if (isLive && liveClient.getConnectorStatuses(creds).none { it.route == route && it.supportsLiveAutopilot }) {
                        val message = "${route.shortBadge} is unavailable for live Autopilot. No orders sent."
                        _statusText.value = message
                        updateNotification("READ ONLY", profileName, message)
                        return@runCatching
                    }

                    // Avoid colliding with the in-app live autopilot cycle.
                    if (AutopilotConfigStore.isCycleLocked()) {
                        updateNotification(
                            if (isLive) "LIVE (${route.shortBadge})" else "PAPER",
                            profileName,
                            "In-app Autopilot & Optimizer active — BG standing by."
                        )
                        return@runCatching
                    }
                    if (!AutopilotConfigStore.tryAcquireCycleLock("bg_service")) {
                        return@runCatching
                    }

                    try {
                    val cfg = AutopilotConfigStore.loadConfig(applicationContext)
                    val profile = RiskProfile.entries.firstOrNull { it.label == acct.riskProfile } ?: RiskProfile.MEDIUM
                    val paperHoldings = db.appDao().observeHoldings().first()
                    val openPaperOrders = if (isLive) emptyList() else PaperOpenOrderStore.loadOrders(applicationContext)
                    val liveExchange = when (route) {
                        LiveExecutionRoute.KRAKEN_DIRECT -> ConnectedExchange.KRAKEN
                        LiveExecutionRoute.COINBASE_DIRECT -> ConnectedExchange.COINBASE
                        LiveExecutionRoute.KUCOIN_DIRECT -> ConnectedExchange.KUCOIN
                        LiveExecutionRoute.BITSTAMP_DIRECT -> ConnectedExchange.BITSTAMP
                        LiveExecutionRoute.BINANCE_DIRECT -> ConnectedExchange.BINANCE
                        LiveExecutionRoute.GEMINI_DIRECT -> ConnectedExchange.GEMINI
                        LiveExecutionRoute.NDAX_DIRECT -> ConnectedExchange.NDAX
                        LiveExecutionRoute.DYDX_DIRECT -> ConnectedExchange.DYDX
                    }
                    val entryPrices = AutopilotConfigStore.loadEntryPrices(applicationContext)

                    data class ManagedHolding(val symbol: String, val quantity: Double, val avgEntryPrice: Double)

                    var syncedBook: com.example.domain.models.LiveAccountSnapshot? = null
                    var entryBlock: String? = null
                    var liveEquityUsd = 0.0
                    var liveCashUsd = if (isLive) 0.0 else acct.usdBalance
                    var drawdownLocked = false
                    val manualEntriesHalted = AutopilotConfigStore.isManualEntriesHalted(applicationContext)
                    // Live mode must protect the synced exchange book, not the paper vault.
                    val managedHoldings: List<ManagedHolding> = if (isLive) {
                        val seedSyms = (
                            paperHoldings.map { it.symbol } +
                                openPaperOrders.map { it.symbol } +
                                entryPrices.keys +
                                listOf("BTC", "ETH", "SOL", "XRP")
                            ).distinct()
                        val seedPrices = apiClient.fetchKrakenBulkTickers(seedSyms)
                            .getOrDefault(emptyList())
                            .filter { it.priceUsd > 0.0 }
                            .associate { it.symbol.uppercase(Locale.US) to it.priceUsd }
                            .toMutableMap()
                        entryPrices.forEach { (sym, entryPx) ->
                            if (entryPx > 0.0) seedPrices.putIfAbsent(sym.uppercase(Locale.US), entryPx)
                        }
                        val liveSnap = liveClient.fetchLiveAccountBalance(
                            route = route,
                            stored = creds,
                            spotPricesUsd = seedPrices,
                            usdToCadRate = apiClient.optimizerFxRate(),
                            allowExitOnlyOnMissingCadFx = true
                        ).getOrNull()?.takeIf { it.isSynced }
                        if (liveSnap == null || liveSnap.route != route) {
                            _statusText.value = "Live sync unavailable. Check exchange positions."
                            return@runCatching
                        }
                        run {
                            liveCashUsd = liveSnap.availableCashUsd
                            syncedBook = liveSnap
                            liveEquityUsd = liveSnap.totalEquityUsd
                            val hasUnpricedHolding = liveSnap.holdings.any { it.quantity > 1e-8 && it.priceUsd <= 0.0 } &&
                                liveSnap.totalEquityUsd <= liveSnap.availableCashUsd + liveSnap.holdings.sumOf { it.valueUsd } + 1.0
                            val liveEq = liveSnap.totalEquityUsd
                            if (!liveSnap.exitOnly && liveEq > 0.0 && !hasUnpricedHolding) {
                                val peak = max(AutopilotConfigStore.loadLivePeakEquityUsd(applicationContext), liveEq)
                                AutopilotConfigStore.saveLivePeakEquityUsd(applicationContext, peak)
                                val liveDd = ((peak - liveEq) / peak) * 100.0
                                if (liveDd >= acct.maxDrawdownPct) {
                                    drawdownLocked = true
                                    updateNotification("LIVE", profileName, "Live drawdown ${"%.1f".format(Locale.US, liveDd)}% — protective exits active; new buys paused.")
                                }
                            }
                        }
                        liveSnap?.holdings
                            ?.filter { it.quantity > 0.0 }
                            ?.map { lh ->
                                val sym = lh.symbol.uppercase(Locale.US)
                                val fromStore = entryPrices[sym]?.takeIf { it > 0.0 }
                                val fromLog = repo.estimateLiveAvgEntry(sym)
                                val entry = fromStore ?: fromLog
                                if (entry != null && entryPrices[sym] == null) entryPrices[sym] = entry
                                // Unknown basis -> mark for trailing-only; do not persist mark.
                                ManagedHolding(sym, lh.quantity, entry ?: lh.priceUsd)
                            }
                            .orEmpty()
                    } else {
                        val paperHoldVal = paperHoldings.sumOf { it.quantity * it.avgEntryPrice }
                        val paperEq = acct.usdBalance + paperHoldVal
                        val paperPeak = max(acct.peakEquityUsd, paperEq)
                        if (paperPeak > 0.0) {
                            val paperDd = ((paperPeak - paperEq) / paperPeak) * 100.0
                            if (paperDd >= acct.maxDrawdownPct) {
                                drawdownLocked = true
                                updateNotification("PAPER", profileName, "Paper drawdown ${"%.1f".format(Locale.US, paperDd)}% — protective exits active; new buys paused.")
                            }
                        }
                        paperHoldings.filter { it.quantity > 0.0 }.map {
                            ManagedHolding(it.symbol.uppercase(Locale.US), it.quantity, it.avgEntryPrice)
                        }
                    }

                    val heldSymbols = managedHoldings.map { it.symbol }.distinct().toMutableSet()
                    val watchSymbols = (heldSymbols + openPaperOrders.map { it.symbol } + listOf("BTC", "ETH", "SOL", "XRP")).distinct()

                    val tickers = apiClient.fetchKrakenBulkTickers(watchSymbols).getOrDefault(emptyList())
                    val priceBySym = tickers.filter { it.priceUsd > 0.0 }.associate { it.symbol.uppercase(Locale.US) to it.priceUsd }.toMutableMap()

                    // 1. Evaluate Paper resting Limit / Stop-Limit / Take-Profit orders
                    if (!isLive && openPaperOrders.isNotEmpty()) {
                        val remaining = mutableListOf<com.example.domain.engine.OpenOrderItem>()
                        var changed = false
                        openPaperOrders.forEach { original ->
                            val livePx = priceBySym[original.symbol] ?: 0.0
                            val ord = OpenOrdersEngine.updateTrigger(original, livePx)
                            if (ord != original) changed = true
                            if (livePx > 0.0 && OpenOrdersEngine.shouldPaperOrderTrigger(ord, livePx)) {
                                val execRes = if (ord.isBuy) {
                                    repo.executePaperBuy(
                                        symbol = ord.symbol,
                                        notionalUsd = ord.notionalUsd,
                                        priceUsd = livePx,
                                        strategyId = "${ord.orderType.name.lowercase(Locale.US)}_order",
                                        reason = "Background ${ord.orderType.label} BUY triggered @ ${Formatters.formatUsd(livePx)}"
                                    )
                                } else {
                                    repo.executePaperSell(
                                        symbol = ord.symbol,
                                        notionalUsd = ord.notionalUsd,
                                        priceUsd = livePx,
                                        strategyId = "${ord.orderType.name.lowercase(Locale.US)}_order",
                                        reason = "Background ${ord.orderType.label} SELL triggered @ ${Formatters.formatUsd(livePx)}"
                                    )
                                }
                                if (execRes.isSuccess) {
                                    changed = true
                                    AlertNotificationManager.postAlertNotification(
                                        context = applicationContext,
                                        notificationId = (ord.id.hashCode() and 0x7FFFFFFF).coerceAtLeast(4500),
                                        title = "${ord.orderType.label} ${if (ord.isBuy) "BUY" else "SELL"} Filled · ${ord.symbol}",
                                        body = execRes.getOrNull().orEmpty()
                                    )
                                } else {
                                    remaining += ord
                                }
                            } else {
                                remaining += ord
                            }
                        }
                        if (changed) PaperOpenOrderStore.saveOrders(applicationContext, remaining)
                    }

                    // 2. Evaluate protective exits (Hard SL / Dynamic Trailing Stop / Take-Profit) on every held coin
                    val peaks = AutopilotConfigStore.loadPeakPrices(applicationContext)
                    val tpTrimmed = AutopilotConfigStore.loadTpTrimmedSymbols(applicationContext)
                    val cooldowns = AutopilotConfigStore.loadCooldowns(applicationContext)
                    var exitNotice: String? = null
                    var actionsTaken = 0

                    val remainingHeld = managedHoldings.toMutableList()
                    remainingHeld.toList().forEach { h ->
                        val sym = h.symbol.uppercase(Locale.US)
                        val px = priceBySym[sym] ?: return@forEach
                        val prevPeak = peaks[sym] ?: max(h.avgEntryPrice, px)
                        val pos = AdaptiveAutopilotEngine.evaluatePositionProtection(
                            symbol = sym,
                            quantity = h.quantity,
                            avgEntryPrice = h.avgEntryPrice,
                            currentPrice = px,
                            previousPeakPrice = prevPeak,
                            alreadyTpTrimmed = sym in tpTrimmed,
                            config = cfg
                        )
                        peaks[sym] = pos.peakPrice
                        val act = pos.protectionAction
                        if (act != null) {
                            val isPartial = act == "TAKE_PROFIT_PARTIAL"
                            val sellUsd = if (isPartial) pos.marketValueUsd * 0.50 else pos.marketValueUsd
                            if (sellUsd >= 10.0) {
                                val strategyId = "adaptive_bg_$act"
                                val reason = pos.protectionReason ?: "Background $act"
                                val resOk = if (isLive) {
                                    if (route == LiveExecutionRoute.KRAKEN_DIRECT) {
                                        if (AutopilotConfigStore.loadExecutionMode(applicationContext) != currentMode ||
                                            AutopilotConfigStore.loadLiveExecutionRoute(applicationContext) != route) {
                                            exitNotice = "$sym · Execution changed. Verify the Kraken position."
                                            return@forEach
                                        }
                                        val stopIds = AutopilotConfigStore.loadNativeStopOrderIds(applicationContext)
                                        val stopTxid = stopIds[sym]
                                        val blocked = liveClient.pendingExitBlock(sym) ?: com.example.domain.engine.KrakenStopChecks.exitBlock(
                                            sym, sellUsd, px, syncedBook, System.currentTimeMillis(), stopTxid, isPartial)
                                        if (blocked != null) {
                                            exitNotice = "$sym · $blocked"
                                            return@forEach
                                        }
                                        if (!stopTxid.isNullOrBlank()) {
                                            if (liveClient.cancelKrakenOrder(stopTxid, creds).isFailure) {
                                                AutopilotConfigStore.setManualEntriesHalted(applicationContext, true)
                                                exitNotice = "$sym · Stop cancellation unconfirmed. Check Kraken."
                                                repo.logMemory("STOP_CANCEL_FAILED", sym, "Verify Kraken stop before selling.")
                                                return@forEach
                                            }
                                            stopIds.remove(sym)
                                            AutopilotConfigStore.saveNativeStopOrderIds(applicationContext, stopIds)
                                        }
                                    }
                                    if (AutopilotConfigStore.loadExecutionMode(applicationContext) != currentMode ||
                                        AutopilotConfigStore.loadLiveExecutionRoute(applicationContext) != route) {
                                        AutopilotConfigStore.setManualEntriesHalted(applicationContext, true)
                                        exitNotice = "$sym · Execution changed. Verify stop coverage immediately."
                                        return@forEach
                                    }
                                    liveClient.executeLiveOrder(
                                        route = route,
                                        connectedExchange = liveExchange,
                                        symbol = sym,
                                        isBuy = false,
                                        notionalUsd = sellUsd,
                                        priceUsd = px,
                                        strategyId = strategyId,
                                        stored = creds
                                    ).onSuccess { receipt ->
                                        repo.recordLiveAutopilotFill(
                                            symbol = sym,
                                            isBuy = false,
                                            notionalUsd = receipt.notionalUsd,
                                            priceUsd = receipt.fillPriceUsd ?: px,
                                            strategyId = strategyId,
                                            reason = reason,
                                            exchangeOrderId = receipt.exchangeOrderId
                                        )
                                    }.onFailure { err ->
                                        AutopilotConfigStore.setManualEntriesHalted(applicationContext, true)
                                        if (err is com.example.domain.engine.UnconfirmedOrder) {
                                            repo.logMemory("KRAKEN_UNCONFIRMED", sym, "Verify order · ID ${err.id.orEmpty()}")
                                        }
                                        exitNotice = "$sym · Exit failed. Verify balance and stop immediately."
                                        repo.logMemory("EXIT_FAILED", sym, "Verify balance and stop immediately.")
                                    }.isSuccess
                                } else {
                                    repo.executePaperSell(
                                        symbol = sym,
                                        notionalUsd = sellUsd,
                                        priceUsd = px,
                                        strategyId = strategyId,
                                        reason = reason
                                    ).isSuccess
                                }
                                if (resOk) {
                                    actionsTaken++
                                    if (!isLive) liveCashUsd += sellUsd * 0.999
                                    if (isPartial) {
                                        tpTrimmed.add(sym)
                                        val leftQty = (h.quantity * 0.50).coerceAtLeast(0.0)
                                        remainingHeld.removeAll { it.symbol == sym }
                                        if (leftQty * px >= 10.0) {
                                            remainingHeld += ManagedHolding(sym, leftQty, h.avgEntryPrice)
                                        } else {
                                            heldSymbols.remove(sym)
                                        }
                                    } else {
                                        remainingHeld.removeAll { it.symbol == sym }
                                        heldSymbols.remove(sym)
                                        peaks.remove(sym)
                                        entryPrices.remove(sym)
                                        tpTrimmed.remove(sym)
                                        cooldowns[sym] = System.currentTimeMillis()
                                    }
                                    AlertNotificationManager.postAlertNotification(
                                        context = applicationContext,
                                        notificationId = ((sym + act).hashCode() and 0x7FFFFFFF).coerceAtLeast(5000),
                                        title = "BG Autopilot $act · $sym",
                                        body = reason
                                    )
                                }
                            }
                        }
                    }

                    // 3. Continuous Optimizer Scanner + Opportunistic BUY into open live/paper slots
                    var openCount = remainingHeld.count {
                        (it.quantity * (priceBySym[it.symbol] ?: it.avgEntryPrice)) >= 10.0
                    }
                    val restrictedSymbols = if (isLive) {
                        AutopilotConfigStore.loadActiveRestrictedSymbolSet(applicationContext, route.name)
                    } else {
                        mutableSetOf()
                    }
                    val exitOnly = syncedBook?.exitOnly == true
                    val scan = if (exitOnly) null else
                        apiClient.scanEntireExchangeMarket(liveExchange, apiClient.optimizerFxRate()).getOrNull()
                    val scannedMarketsCount = scan?.totalMarketsScanned ?: 0
                    val topScannedSymbol = scan?.candidates?.firstOrNull()?.symbol?.uppercase(Locale.US)
                    if (!exitOnly && exitNotice == null && (!isLive || actionsTaken == 0) && !drawdownLocked && !manualEntriesHalted && openCount < cfg.maxConcurrentCoins && liveCashUsd >= 10.0) {
                        val topCand = scan?.candidates?.take(12).orEmpty()
                        for (tk in topCand) {
                            val sym = tk.symbol.uppercase(Locale.US)
                            if (sym in heldSymbols || sym in restrictedSymbols) continue
                            if (isLive && route == LiveExecutionRoute.KRAKEN_DIRECT && liveClient.restrictedBuy(creds, sym)) continue
                            val lastCd = cooldowns[sym] ?: 0L
                            if (cfg.cooldownMinutes > 0 && (System.currentTimeMillis() - lastCd) < cfg.cooldownMinutes * 60_000L) continue
                            val candles = apiClient.fetchCandles(sym, ChartTimeframe.H1).getOrNull()?.takeIf { it.size >= 30 } ?: continue
                            val eval = AdaptiveAutopilotEngine.evaluateCoinEnsemble(
                                symbol = sym,
                                exchangeName = tk.exchangeName,
                                pairLabel = tk.pairLabel,
                                priceUsd = tk.priceUsd,
                                change24hPct = tk.change24hPct,
                                volume24hUsd = tk.volume24hUsd,
                                candles = candles,
                                timeframe = ChartTimeframe.H1,
                                feeBps = 10.0,
                                slippageBps = 5.0,
                                minConsensus = cfg.minConsensusStrategies,
                                spreadBps = tk.spreadBps, asOfSec = System.currentTimeMillis() / 1000L
                            ) ?: continue
                            if (eval.consensusAction == SignalAction.BUY && eval.opportunity.profitScore >= 64.0) {
                                if (acct.htfConfirmation) {
                                    val h4 = apiClient.fetchCandles(sym, ChartTimeframe.H4).getOrNull() ?: continue
                                    if (!AdaptiveAutopilotEngine.validHistory(h4, ChartTimeframe.H4, System.currentTimeMillis() / 1000L, 30) ||
                                        TechnicalEngine.evaluateStrategy(h4,
                                            com.example.domain.models.StrategyType.TREND_CROSS).action == SignalAction.SELL) continue
                                }
                                if (cfg.maxSpreadBps > 0) {
                                    val liveSpread = apiClient.fetchLiveSpreadBps(sym)
                                    if (!com.example.domain.engine.ExecutionChecks.allowsSpread(cfg.maxSpreadBps, liveSpread)) continue
                                }
                                val dailyRemainingUsd = if (RiskProfile.isUnlimited(profile.maxDailyNotionalUsd)) {
                                    liveCashUsd
                                } else {
                                    (profile.maxDailyNotionalUsd - repo.dailyNotionalUsedToday()).coerceAtLeast(0.0)
                                }
                                val proposed = AdaptiveAutopilotEngine.computeVolatilityAdjustedOrderUsd(
                                    profile = profile,
                                    cashRemainingUsd = liveCashUsd,
                                    dailyRemainingUsd = dailyRemainingUsd,
                                    atrPct = eval.atrPct,
                                    profitScore = eval.opportunity.profitScore,
                                    config = cfg
                                )
                                val orderUsd = if (isLive) com.example.domain.engine.EntryBudget.limit(
                                    proposed, liveCashUsd, liveEquityUsd, cfg.maxConcurrentCoins, openCount
                                ) else proposed
                                if (orderUsd >= 10.0) {
                                    val px = eval.opportunity.priceUsd
                                    val strategyId = "adaptive_${eval.opportunity.recommendedStrategy.id}"
                                    val reason = "BG Autopilot Ensemble BUY: ${eval.opportunity.reason}"
                                    if (AutopilotConfigStore.isManualEntriesHalted(applicationContext) ||
                                        AutopilotConfigStore.loadExecutionMode(applicationContext) != currentMode ||
                                        AutopilotConfigStore.loadLiveExecutionRoute(applicationContext) != route ||
                                        db.appDao().observeAccount().first()?.autopilotRunning != true) break
                                    if (isLive) {
                                        val book = syncedBook ?: break
                                        if (route == LiveExecutionRoute.KRAKEN_DIRECT && cfg.exchangeNativeStopLoss) {
                                            entryBlock = liveClient.krakenEntryBlock(creds, book)
                                            if (entryBlock != null) break
                                        }
                                        if (System.currentTimeMillis() - book.syncedAtMs !in 0L..45_000L ||
                                            AutopilotConfigStore.isManualEntriesHalted(applicationContext)) break
                                    }
                                    var entryMark = px
                                    val buyOk = if (isLive) {
                                        liveClient.executeLiveOrder(
                                            route = route,
                                            connectedExchange = liveExchange,
                                            symbol = sym,
                                            isBuy = true,
                                            notionalUsd = orderUsd,
                                            priceUsd = px,
                                            strategyId = strategyId,
                                            stored = creds,
                                            requiresUsdStop = cfg.exchangeNativeStopLoss
                                        ).onSuccess { receipt ->
                                            entryMark = receipt.fillPriceUsd ?: px
                                            repo.recordLiveAutopilotFill(
                                                symbol = sym,
                                                isBuy = true,
                                                notionalUsd = receipt.notionalUsd,
                                                priceUsd = entryMark,
                                                strategyId = strategyId,
                                                reason = reason,
                                                exchangeOrderId = receipt.exchangeOrderId
                                            )
                                            repo.recordAutopilotNotional(receipt.notionalUsd)
                                            if (route == LiveExecutionRoute.KRAKEN_DIRECT && cfg.exchangeNativeStopLoss && px > 0.0) {
                                                val stopPx = entryMark * (1.0 - (cfg.hardStopLossPct / 100.0))
                                                val stopQty = (receipt.filledQuantity ?: (orderUsd / px)) * 0.996
                                                if (stopPx > 0.0 && stopQty > 0.0) {
                                                    liveClient.placeKrakenNativeStopLossOrder(
                                                        symbol = sym,
                                                        quantity = stopQty,
                                                        stopPriceUsd = stopPx,
                                                        stored = creds
                                                    ).onSuccess { slReceipt ->
                                                        val stopIds = AutopilotConfigStore.loadNativeStopOrderIds(applicationContext)
                                                        stopIds[sym] = slReceipt.exchangeOrderId
                                                        AutopilotConfigStore.saveNativeStopOrderIds(applicationContext, stopIds)
                                                        repo.logMemory("NATIVE_STOP_ARMED", sym,
                                                            "Armed Kraken resting stop-loss ${slReceipt.exchangeOrderId} @ ${Formatters.formatUsd(stopPx)}.")
                                                    }.onFailure {
                                                        AutopilotConfigStore.setManualEntriesHalted(applicationContext, true)
                                                        repo.logMemory("STOP_UNCONFIRMED", sym, "Verify Kraken stop. New entries paused.")
                                                    }
                                                }
                                            }
                                        }.onFailure { err ->
                                            if (err is com.example.domain.engine.UnconfirmedOrder) {
                                                AutopilotConfigStore.setManualEntriesHalted(applicationContext, true)
                                                repo.logMemory("KRAKEN_UNCONFIRMED", sym, "Verify order · ID ${err.id.orEmpty()}")
                                            }
                                            if (AdaptiveAutopilotEngine.isExchangeSymbolRestrictionError(err.message)) {
                                                restrictedSymbols.add(sym)
                                                AutopilotConfigStore.markRestrictedSymbol(applicationContext, route.name, sym)
                                                repo.logMemory(
                                                    "REGION_RESTRICTED_SKIP",
                                                    sym,
                                                    "BG Autopilot skipped $sym (region-restricted on ${route.shortBadge}; auto-excluded for 7d): ${err.message.orEmpty()}"
                                                )
                                            }
                                        }.isSuccess
                                    } else {
                                        repo.executePaperBuy(
                                            symbol = sym,
                                            notionalUsd = orderUsd,
                                            priceUsd = px,
                                            strategyId = strategyId,
                                            reason = reason
                                        ).isSuccess
                                    }
                                    if (buyOk) {
                                        actionsTaken++
                                        liveCashUsd = (liveCashUsd - orderUsd).coerceAtLeast(0.0)
                                        peaks[sym] = entryMark
                                        entryPrices[sym] = entryMark
                                        heldSymbols.add(sym)
                                        openCount++
                                        cooldowns[sym] = System.currentTimeMillis()
                                        AlertNotificationManager.postAlertNotification(
                                            context = applicationContext,
                                            notificationId = ((sym + System.currentTimeMillis()).hashCode() and 0x7FFFFFFF).coerceAtLeast(6000),
                                            title = "BG Autopilot BUY · $sym",
                                            body = reason
                                        )
                                        break
                                    }
                                }
                            }
                        }
                    }

                    AutopilotConfigStore.savePeakPrices(applicationContext, peaks)
                    AutopilotConfigStore.saveEntryPrices(applicationContext, entryPrices)
                    AutopilotConfigStore.saveTpTrimmedSymbols(applicationContext, tpTrimmed)
                    AutopilotConfigStore.saveCooldowns(applicationContext, cooldowns)

                    if (scannedMarketsCount > 0) {
                        _lastScanMarketsCount.value = scannedMarketsCount
                        _lastTopPickSymbol.value = topScannedSymbol.orEmpty()
                        _lastScanAtMs.value = System.currentTimeMillis()
                    }

                    val scanTag = if (scannedMarketsCount > 0) {
                        " · Scanner: $scannedMarketsCount mkts${topScannedSymbol?.let { " (Top $it)" }.orEmpty()}"
                    } else ""
                    val detail = backgroundProtectiveExitStatus(exitOnly, actionsTaken, exitNotice) ?: when {
                        entryBlock != null -> "Buy skipped. $entryBlock"
                        drawdownLocked -> "Drawdown lock · $openCount slots used; new buys paused.$scanTag"
                        manualEntriesHalted -> "Exit-Only · $openCount slots used; new buys paused.$scanTag"
                        actionsTaken > 0 -> "Executed $actionsTaken BG order(s) · $openCount slots used · TSL -${"%.1f".format(Locale.US, cfg.trailingStopPct)}%$scanTag"
                        else -> "Active · $openCount/${cfg.maxConcurrentCoins} slots (US$10+)$scanTag"
                    }
                    _statusText.value = detail
                    updateNotification(if (isLive) "LIVE (${route.shortBadge})" else "PAPER", profileName, detail)

                    // Every ~5 minutes, also run Z15 Pro / Home Mine thermal & offline watchdog
                    if (cycleCounter % 5 == 1) {
                        runCatching { HomeMineWatchdog.runHealthCheck(applicationContext) }
                    }
                    } finally {
                        AutopilotConfigStore.releaseCycleLock("bg_service")
                    }
                }.onFailure {
                    if (it is kotlinx.coroutines.CancellationException) throw it
                    _statusText.value = "Autopilot cycle interrupted. Verify positions and orders."
                }

                delay(60_000L)
            }
        }
    }

    private fun updateNotification(modeLabel: String, profileName: String, detail: String) {
        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        mgr.notify(NOTIFICATION_ID, buildNotification(modeLabel, profileName, detail))
    }

    private fun buildNotification(modeLabel: String, profileName: String, detail: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val scanNowIntent = Intent(this, AutopilotForegroundService::class.java).apply {
            action = ACTION_SCAN_NOW
        }
        val scanNowPending = PendingIntent.getService(
            this,
            NOTIFICATION_ID + 2,
            scanNowIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseIntent = Intent(this, AutopilotForegroundService::class.java).apply {
            action = ACTION_PAUSE
        }
        val pausePending = PendingIntent.getService(
            this,
            NOTIFICATION_ID + 1,
            pauseIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("LG Autopilot Active · $modeLabel · $profileName")
            .setContentText(detail)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPending)
            .addAction(0, "Scan Now", scanNowPending)
            .addAction(0, "Pause Autopilot", pausePending)
            .build()
    }

    private fun stopSelfSafely() {
        loopJob?.cancel()
        _isRunning.value = false
        _statusText.value = "Background Autopilot stopped."
        runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        // Android gives dataSync services only a few seconds to stop.
        suspendBackgroundMonitoring()
    }

    private fun suspendBackgroundMonitoring() {
        // apply() updates readers immediately without blocking Android's timeout deadline.
        disableBackgroundMonitoring(applicationContext)
        stopSelfSafely()
        _statusText.value = BACKGROUND_WARNING
    }

    override fun onDestroy() {
        _isRunning.value = false
        loopJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "lg_autopilot_bg_channel"
        private const val NOTIFICATION_ID = 7701
        private const val PREFS_NAME = "lg_bg_autopilot_service_v1"
        private const val KEY_BG_ENABLED = "bg_enabled"
        private const val KEY_AUTOPILOT_ARMED = "autopilot_armed"
        private const val KEY_IS_LIVE = "is_live"
        private const val KEY_ROUTE = "route_name"
        private const val KEY_PROFILE = "profile_name"

        const val ACTION_START = "com.example.core.ACTION_START_AUTOPILOT_BG"
        const val ACTION_STOP = "com.example.core.ACTION_STOP_AUTOPILOT_BG"
        const val ACTION_PAUSE = "com.example.core.ACTION_PAUSE_AUTOPILOT_BG"
        const val ACTION_SCAN_NOW = "com.example.core.ACTION_SCAN_NOW_AUTOPILOT_BG"
        const val EXTRA_IS_LIVE = "extra_is_live"
        const val EXTRA_ROUTE_NAME = "extra_route_name"
        const val EXTRA_PROFILE_NAME = "extra_profile_name"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _statusText = MutableStateFlow("Auto-keeps Autopilot & Optimizer Scanner running when app is closed.")
        val statusText: StateFlow<String> = _statusText.asStateFlow()

        private val _lastScanMarketsCount = MutableStateFlow(0)
        val lastScanMarketsCount: StateFlow<Int> = _lastScanMarketsCount.asStateFlow()

        private val _lastTopPickSymbol = MutableStateFlow("")
        val lastTopPickSymbol: StateFlow<String> = _lastTopPickSymbol.asStateFlow()

        private val _lastScanAtMs = MutableStateFlow(0L)
        val lastScanAtMs: StateFlow<Long> = _lastScanAtMs.asStateFlow()

        fun isBackgroundEnabledPref(context: Context): Boolean =
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_BG_ENABLED, true)

        fun setBackgroundEnabledPref(context: Context, enabled: Boolean) {
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_BG_ENABLED, enabled)
                .commit()
        }

        fun isAutopilotArmedPref(context: Context): Boolean =
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_AUTOPILOT_ARMED, false)

        fun setAutopilotArmedPref(context: Context, armed: Boolean) {
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_AUTOPILOT_ARMED, armed)
                .commit()
        }

        private fun saveServicePrefs(context: Context, isLive: Boolean, routeName: String, profileName: String) {
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_IS_LIVE, isLive)
                .putString(KEY_ROUTE, routeName)
                .putString(KEY_PROFILE, profileName)
                .commit()
        }

        private fun loadSavedLiveFlag(context: Context): Boolean =
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_IS_LIVE, false)

        private fun loadSavedRouteName(context: Context): String =
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_ROUTE, LiveExecutionRoute.KRAKEN_DIRECT.name)
                ?: LiveExecutionRoute.KRAKEN_DIRECT.name

        fun loadSavedProfileName(context: Context): String =
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_PROFILE, "Balanced Core")
                ?: "Balanced Core"

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
                if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
                    val ch = NotificationChannel(
                        CHANNEL_ID,
                        "Adaptive Autopilot Background Monitor",
                        NotificationManager.IMPORTANCE_LOW
                    ).apply {
                        description = "Shows live LG Digital Adaptive Autopilot status while running in the background."
                    }
                    mgr.createNotificationChannel(ch)
                }
            }
        }

        private const val BACKGROUND_WARNING =
            "Android stopped background monitoring. Review orders and re-enable background monitoring manually."

        private fun disableBackgroundMonitoring(context: Context) {
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_BG_ENABLED, false).apply()
        }

        fun start(context: Context, executionMode: ExecutionMode, route: LiveExecutionRoute, profileName: String) {
            if (!isBackgroundEnabledPref(context)) return
            if (executionMode == ExecutionMode.LIVE && !com.example.data.remote.ReviewTrading.enabled) return
            ensureChannel(context)
            val intent = Intent(context, AutopilotForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_IS_LIVE, executionMode == ExecutionMode.LIVE)
                putExtra(EXTRA_ROUTE_NAME, route.name)
                putExtra(EXTRA_PROFILE_NAME, profileName)
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }.onFailure {
                if (!_isRunning.value) {
                    // Dispatch may be temporarily restricted for a background watchdog.
                    _statusText.value = "Android blocked the start. Check orders and reopen the app."
                }
            }
        }

        fun stop(context: Context) {
            runCatching {
                val intent = Intent(context, AutopilotForegroundService::class.java).apply {
                    action = ACTION_STOP
                }
                context.startService(intent)
            }
            _isRunning.value = false
        }
    }
}
