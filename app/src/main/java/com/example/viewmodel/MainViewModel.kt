package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AccountDeletionUiState
import com.example.core.deleteAccountAndLocalDataInOrder
import com.example.core.toUiState
import com.example.core.CoinAssets
import com.example.core.Formatters
import com.example.data.local.AppDatabase
import com.example.data.local.isLiveAutopilotRecord
import com.example.data.local.EncryptedExchangeCredentialStore
import com.example.data.local.PayoutRuleEntity
import com.example.data.local.PriceTriggerEntity
import com.example.data.local.TradingRepository
import com.example.data.remote.AdvisorMessage
import com.example.data.remote.AiAdvisorRepository
import com.example.data.remote.ExchangePingService
import com.example.data.remote.LiveTradingClient
import com.example.data.remote.ParallelAutopilot
import com.example.data.remote.SpotVenue
import com.example.data.remote.SpotResult
import com.example.data.remote.SpotGrant
import com.example.data.remote.MarketApiClient
import com.example.core.AsicFarmStore
import com.example.core.AsicHardwarePreset
import com.example.core.RemoteMiningPoolProvider
import com.example.core.SavedAsicRigConfig
import com.example.core.SavedRemotePoolAccount
import com.example.data.remote.AsicFarmClient
import com.example.data.remote.NiceHashMarketplaceClient
import com.example.domain.engine.AdaptiveAutopilotEngine
import com.example.domain.engine.ArbitrageEngine
import com.example.domain.engine.AutopilotAdvancedConfig
import com.example.domain.engine.AutopilotConfigStore
import com.example.domain.engine.ExecutionChecks
import com.example.domain.engine.AutopilotManagedPosition
import com.example.domain.engine.PortfolioRebalancerEngine
import com.example.domain.engine.RebalanceActionType
import com.example.domain.engine.RebalanceTargetAllocation
import com.example.domain.engine.RebalancerTargetStore
import com.example.domain.engine.TechnicalEngine
import com.example.domain.models.AdaptiveOpportunity
import com.example.domain.models.ArbitrageMode
import com.example.domain.models.ArbitrageOpportunity
import com.example.domain.models.BaseFiatCurrency
import com.example.domain.models.Candle
import com.example.domain.models.ChartOverlay
import com.example.domain.models.ChartTimeframe
import com.example.domain.models.ConnectedExchange
import com.example.domain.models.ExecutionMode
import com.example.domain.models.FearGreedIndexData
import com.example.domain.models.HistoryWindow
import com.example.domain.models.IndicatorBacktestConfig
import com.example.domain.models.LiveAccountSnapshot
import com.example.domain.models.LiveExecutionRoute
import com.example.domain.models.MarketBreadth
import com.example.domain.models.MarketTicker
import com.example.domain.models.RiskProfile
import com.example.domain.models.SignalAction
import com.example.domain.models.StrategyType
import com.example.domain.models.UiState
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlin.math.max

class MainViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        /** Adaptive Autopilot may hold this many different coins at the same time. */
        const val MAX_AUTOPILOT_COINS = 5
    }

    private val db = AppDatabase.getInstance(application)
    private val repository = TradingRepository(db.appDao())
    private val credentialStore = EncryptedExchangeCredentialStore(application)
    private val apiClient = MarketApiClient()
    private val niceHashClient = NiceHashMarketplaceClient()
    private val niceHashOptimizerClient = com.example.data.remote.NiceHashOptimizerClient()
    private val viaBtcPublicClient = com.example.data.remote.ViaBtcPublicClient()
    private val niceHashWorkerClient = com.example.data.remote.NiceHashWorkerMonitorClient()
    private val niceHashVmdsStore = com.example.data.local.EncryptedNiceHashCredentialStore(application)
    private val virtualPackageClient = com.example.data.remote.NiceHashVirtualPackageClient()
    private val dailyPayoutMoversClient = com.example.data.remote.DailyPayoutMoversClient(viaBtcPublicClient)
    private val asicFarmClient = AsicFarmClient()
    private val krakenJournal = com.example.domain.engine.KrakenMarketJournal(application.noBackupFilesDir)
    private val liveTradingClient = LiveTradingClient(krakenJournal)
    private val exchangePingService = ExchangePingService(credentialStore, liveTradingClient)
    private val aiRepository = AiAdvisorRepository()
    private var niceHashPollJob: kotlinx.coroutines.Job? = null
    private var homeMinePollJob: kotlinx.coroutines.Job? = null
    private var payoutMoversPollJob: kotlinx.coroutines.Job? = null

    private val _marketsState = MutableStateFlow(MarketsUiState())
    val marketsState: StateFlow<MarketsUiState> = _marketsState.asStateFlow()

    private val _tradeState = MutableStateFlow(
        TradeUiState(
            executionMode = if (com.example.data.remote.ReviewTrading.enabled) AutopilotConfigStore.loadExecutionMode(application) else ExecutionMode.PAPER,
            liveExecutionRoute = AutopilotConfigStore.loadLiveExecutionRoute(application),
            backgroundAutopilotEnabled = com.example.core.AutopilotForegroundService.isBackgroundEnabledPref(application),
            liveConnectors = liveTradingClient.getConnectorStatuses()
        )
    )
    val tradeState: StateFlow<TradeUiState> = _tradeState.asStateFlow()

    private val _arbitrageState = MutableStateFlow(ArbitrageUiState())
    val arbitrageState: StateFlow<ArbitrageUiState> = _arbitrageState.asStateFlow()

    private val _labsState = MutableStateFlow(LabsUiState())
    val labsState: StateFlow<LabsUiState> = _labsState.asStateFlow()

    private val _vaultState = MutableStateFlow(VaultUiState())
    val vaultState: StateFlow<VaultUiState> = _vaultState.asStateFlow()

    private val _advisorState = MutableStateFlow(AdvisorUiState())
    val advisorState: StateFlow<AdvisorUiState> = _advisorState.asStateFlow()

    private val _exchangeConfigState = MutableStateFlow(ExchangeConfigUiState())
    val exchangeConfigState: StateFlow<ExchangeConfigUiState> = _exchangeConfigState.asStateFlow()

    private val _accountDeletionState = MutableStateFlow(com.example.core.AccountDeletionRecovery.load(application))
    val accountDeletionState: StateFlow<AccountDeletionUiState> = _accountDeletionState.asStateFlow()

    private var cachedCandles: List<Candle> = emptyList()

    init {
        // After a process interruption, do not restart writers against data awaiting cleanup.
        if (!_accountDeletionState.value.retryLocalCleanup) initializeDesk()
    }

    private fun initializeDesk() {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
        observeEncryptedCredentials()
        observeVaultStreams()
        com.example.core.ExchangeCoinCatalogStore.onRequestRefresh = { ex ->
            refreshExchangeCoinCatalog(overrideExchange = ex)
        }
        com.example.core.ExchangeCoinCatalogStore.onRequestTriExchangeRefresh = {
            refreshTriExchangeCoinCatalog()
        }
        refreshTriExchangeCoinCatalog()
        refreshExchangeCoinCatalog()
        refreshMarkets()
        refreshPriceSummaryDashboard()
        refreshFearAndGreed()
        refreshFxRate()
        refreshNews()
        loadAssetHistory("BTC", HistoryWindow.H24)
        loadTradeContext("BTC", ChartTimeframe.H1, StrategyType.TREND_CROSS)
        scanEntireExchangeForProfit(autoApplyBest = false)
        scanArbitrage()
        scanBreakouts()
        searchDexPairs("SOL")
        loadMiningQuotes()
        initHomeMineFleet()
        initWatchlistsAlertsAndWidgets()
        if (_tradeState.value.executionMode == ExecutionMode.LIVE) {
            refreshLiveAccountBalance(silent = false)
        }
        startAutoLiveTelemetryLoop()
        observeLiveAdvisorContext()
    }

    private var credentialGeneration = 0L

    private fun observeEncryptedCredentials() {
        viewModelScope.launch {
            var previous: com.example.data.local.EncryptedExchangeCredentials? = null
            credentialStore.credentialsFlow.collect { creds ->
                credentialGeneration++
                auditGeneration++
                _tradeState.update { it.copy(krakenAudit = "", krakenChecking = false, pendingKraken = emptyMap()) }
                _exchangeConfigState.update { it.copy(credentials = creds) }
                val connectors = liveTradingClient.getConnectorStatuses(creds)
                val currentTrade = _tradeState.value
                val route = currentTrade.liveExecutionRoute
                val status = connectors.firstOrNull { it.route == route }
                val changed = previous?.let { old ->
                    when (route) {
                        LiveExecutionRoute.KRAKEN_DIRECT -> old.krakenApiKey != creds.krakenApiKey ||
                            old.krakenApiSecret != creds.krakenApiSecret
                        LiveExecutionRoute.COINBASE_DIRECT -> old.coinbaseApiKey != creds.coinbaseApiKey ||
                            old.coinbaseApiSecret != creds.coinbaseApiSecret
                        LiveExecutionRoute.NDAX_DIRECT -> old.ndaxUserId != creds.ndaxUserId ||
                            old.ndaxApiKey != creds.ndaxApiKey || old.ndaxApiSecret != creds.ndaxApiSecret
                        else -> true
                    }
                } ?: false
                previous = creds
                val pause = status?.requiresPause(currentTrade.executionMode, changed) != false ||
                    (currentTrade.executionMode == ExecutionMode.LIVE && !com.example.data.remote.ReviewTrading.enabled)
                if (pause) {
                    stopParallelSession()
                    cycleGeneration++
                    val ctx = getApplication<Application>().applicationContext
                    com.example.core.AutopilotForegroundService.setAutopilotArmedPref(ctx, false)
                    AutopilotConfigStore.saveExecutionMode(ctx, ExecutionMode.PAPER)
                    ctx.stopService(android.content.Intent(ctx, com.example.core.AutopilotForegroundService::class.java))
                    viewModelScope.launch { repository.updateAccountConfig(autopilotRunning = false) }
                }
                _tradeState.update { st ->
                    st.copy(
                        executionMode = if (pause) ExecutionMode.PAPER else st.executionMode,
                        liveAccountSnapshot = null, liveBalanceError = null, isSyncingLiveBalance = false,
                        liveConnectors = connectors,
                        statusBanner = if (pause) "Account access changed. Autopilot paused in Paper Mode. Review before restarting." else st.statusBanner
                    )
                }
                _labsState.update { it.copy(homeMine = it.homeMine.copy(hasNiceHashApiKeys = creds.hasNiceHash)) }
                if (_tradeState.value.executionMode == ExecutionMode.LIVE) {
                    refreshLiveAccountBalance(silent = true)
                }
                refreshPriceSummaryDashboard(silent = true)
                refreshExchangeCoinCatalog()
            }
        }
    }

    /**
     * Always fetches the complete live catalog of EVERY tradable coin supported by
     * Kraken, Coinbase, and KuCoin for the Dashboard autocomplete search dropdown.
     */
    fun refreshTriExchangeCoinCatalog() {
        viewModelScope.launch {
            com.example.core.ExchangeCoinCatalogStore.update { st ->
                st.copy(
                    isLoadingTriExchange = true,
                    triExchangeError = null
                )
            }

            apiClient.fetchFullExchangeCoinCatalog(listOf("kraken", "coinbase", "ndax"))
                .onSuccess { coins ->
                    val krakenCount = coins.count { c -> c.exchanges.any { it.equals("Kraken", ignoreCase = true) } }
                    val coinbaseCount = coins.count { c -> c.exchanges.any { it.equals("Coinbase", ignoreCase = true) } }
                    val ndaxCount = coins.count { c -> c.exchanges.any { it.equals("NDAX", ignoreCase = true) } }
                    val now = System.currentTimeMillis()
                    com.example.core.ExchangeCoinCatalogStore.update { st ->
                        st.copy(
                            triExchangeCoins = coins,
                            krakenCount = krakenCount,
                            coinbaseCount = coinbaseCount,
                            ndaxCount = ndaxCount,
                            isLoadingTriExchange = false,
                            triExchangeUpdatedMs = now,
                            triExchangeError = null,
                            coins = if (st.selectedFilter == ConnectedExchange.ALL_CONNECTED && st.attachedExchangeIds.isEmpty()) {
                                coins
                            } else {
                                st.coins
                            }
                        )
                    }
                }
                .onFailure { err ->
                    com.example.core.ExchangeCoinCatalogStore.update { st ->
                        st.copy(
                            isLoadingTriExchange = false,
                            triExchangeError = err.localizedMessage ?: "Kraken · Coinbase · NDAX sync delayed"
                        )
                    }
                }
        }
    }

    /**
     * Fetches the complete live list of EVERY coin offered by Kraken, Coinbase, KuCoin,
     * or whichever exchange(s) are currently attached/selected for coin dropdowns.
     */
    fun refreshExchangeCoinCatalog(overrideExchange: ConnectedExchange? = null) {
        viewModelScope.launch {
            val creds = _exchangeConfigState.value.credentials
            val attachedIds = buildList {
                if (creds.hasKraken) add("kraken")
                if (creds.hasCoinbase) add("coinbase")
                if (creds.hasNdax) add("ndax")
            }

            val effectiveFilter = overrideExchange ?: when {
                attachedIds.size == 1 -> when (attachedIds.first()) {
                    "kraken" -> ConnectedExchange.KRAKEN
                    "coinbase" -> ConnectedExchange.COINBASE
                    "kucoin" -> ConnectedExchange.KUCOIN
                    "bitstamp" -> ConnectedExchange.BITSTAMP
                    "binance" -> ConnectedExchange.BINANCE
                    "gemini" -> ConnectedExchange.GEMINI
                    "ndax" -> ConnectedExchange.NDAX
                    "dydx" -> ConnectedExchange.DYDX
                    else -> ConnectedExchange.ALL_CONNECTED
                }
                else -> ConnectedExchange.ALL_CONNECTED
            }

            val targetExchangeIds = when (effectiveFilter) {
                ConnectedExchange.KRAKEN -> listOf("kraken")
                ConnectedExchange.COINBASE -> listOf("coinbase")
                ConnectedExchange.KUCOIN -> listOf("kucoin")
                ConnectedExchange.BITSTAMP -> listOf("bitstamp")
                ConnectedExchange.BINANCE -> listOf("binance")
                ConnectedExchange.GEMINI -> listOf("gemini")
                ConnectedExchange.NDAX -> listOf("ndax")
                ConnectedExchange.DYDX -> listOf("dydx")
                ConnectedExchange.ALL_CONNECTED -> attachedIds.ifEmpty {
                    listOf("kraken", "coinbase", "ndax")
                }
            }

            val scopeLabel = when {
                overrideExchange == null && attachedIds.isNotEmpty() -> {
                    attachedIds.joinToString(" + ") { id ->
                        when (id) {
                            "ndax" -> "NDAX"
                            "dydx" -> "dYdX"
                            else -> id.replaceFirstChar { it.uppercase() }
                        }
                    }
                }
                effectiveFilter == ConnectedExchange.ALL_CONNECTED -> {
                    if (attachedIds.isNotEmpty()) {
                        attachedIds.joinToString(" + ") { id ->
                            when (id) {
                                "ndax" -> "NDAX"
                                "dydx" -> "dYdX"
                                else -> id.replaceFirstChar { c -> c.uppercase() }
                            }
                        }
                    } else {
                        "Kraken · Coinbase · NDAX"
                    }
                }
                else -> effectiveFilter.shortLabel
            }

            com.example.core.ExchangeCoinCatalogStore.update { st ->
                st.copy(
                    activeScopeLabel = scopeLabel,
                    selectedFilter = effectiveFilter,
                    attachedExchangeIds = attachedIds,
                    isLoading = true,
                    errorMessage = null
                )
            }

            apiClient.fetchFullExchangeCoinCatalog(targetExchangeIds)
                .onSuccess { coins ->
                    com.example.core.ExchangeCoinCatalogStore.update { st ->
                        st.copy(
                            activeScopeLabel = scopeLabel,
                            selectedFilter = effectiveFilter,
                            attachedExchangeIds = attachedIds,
                            coins = coins,
                            isLoading = false,
                            lastUpdatedMs = System.currentTimeMillis(),
                            errorMessage = null
                        )
                    }
                }
                .onFailure { err ->
                    com.example.core.ExchangeCoinCatalogStore.update { st ->
                        st.copy(
                            isLoading = false,
                            errorMessage = err.localizedMessage ?: "Live catalog refresh failed"
                        )
                    }
                }
        }
    }

    fun saveKrakenCredentials(apiKey: String, apiSecret: String) {
        viewModelScope.launch {
            credentialStore.saveKrakenCredentials(apiKey, apiSecret)
            repository.logMemory("VAULT_API_SAVED", "KRAKEN", "Kraken Pro API credentials encrypted (AES-256-GCM) in local DataStore.")
            _exchangeConfigState.update {
                it.copy(statusMessage = "Kraken Pro credentials encrypted. Verifying live API connectivity...")
            }
            testExchangeConnection("kraken")
            if (_tradeState.value.executionMode == ExecutionMode.LIVE) {
                refreshLiveAccountBalance(silent = false)
            }
        }
    }

    fun saveCoinbaseCredentials(apiKey: String, apiSecret: String) {
        viewModelScope.launch {
            credentialStore.saveCoinbaseCredentials(apiKey, apiSecret)
            repository.logMemory("VAULT_API_SAVED", "COINBASE", "Coinbase Advanced API credentials encrypted (AES-256-GCM) in local DataStore.")
            _exchangeConfigState.update {
                it.copy(statusMessage = "Coinbase credentials encrypted. Verifying live API connectivity...")
            }
            testExchangeConnection("coinbase")
            if (_tradeState.value.executionMode == ExecutionMode.LIVE) {
                refreshLiveAccountBalance(silent = false)
            }
        }
    }

    fun saveKuCoinCredentials(apiKey: String, apiSecret: String, passphrase: String) {
        viewModelScope.launch {
            credentialStore.saveKuCoinCredentials(apiKey, apiSecret, passphrase)
            repository.logMemory("VAULT_API_SAVED", "KUCOIN", "KuCoin Spot API credentials encrypted (AES-256-GCM) in local DataStore.")
            _exchangeConfigState.update {
                it.copy(statusMessage = "KuCoin credentials encrypted. Verifying live API connectivity...")
            }
            testExchangeConnection("kucoin")
            if (_tradeState.value.executionMode == ExecutionMode.LIVE) {
                refreshLiveAccountBalance(silent = false)
            }
        }
    }

    fun saveBitstampCredentials(apiKey: String, apiSecret: String) {
        viewModelScope.launch {
            credentialStore.saveBitstampCredentials(apiKey, apiSecret)
            repository.logMemory("VAULT_API_SAVED", "BITSTAMP", "Bitstamp API credentials encrypted (AES-256-GCM) in local DataStore.")
            _exchangeConfigState.update {
                it.copy(statusMessage = "Bitstamp credentials encrypted. Verifying live API connectivity...")
            }
            testExchangeConnection("bitstamp")
            if (_tradeState.value.executionMode == ExecutionMode.LIVE) {
                refreshLiveAccountBalance(silent = false)
            }
        }
    }

    fun saveBinanceCredentials(apiKey: String, apiSecret: String) {
        viewModelScope.launch {
            credentialStore.saveBinanceCredentials(apiKey, apiSecret)
            repository.logMemory("VAULT_API_SAVED", "BINANCE", "Binance Spot API credentials encrypted (AES-256-GCM) in local DataStore.")
            _exchangeConfigState.update {
                it.copy(statusMessage = "Binance Spot credentials encrypted. Verifying live API connectivity...")
            }
            testExchangeConnection("binance")
            if (_tradeState.value.executionMode == ExecutionMode.LIVE) {
                refreshLiveAccountBalance(silent = false)
            }
        }
    }

    fun saveGeminiCredentials(apiKey: String, apiSecret: String) {
        viewModelScope.launch {
            credentialStore.saveGeminiCredentials(apiKey, apiSecret)
            repository.logMemory("VAULT_API_SAVED", "GEMINI", "Gemini Spot API credentials encrypted (AES-256-GCM) in local DataStore.")
            _exchangeConfigState.update {
                it.copy(statusMessage = "Gemini credentials encrypted. Verifying live API connectivity...")
            }
            testExchangeConnection("gemini")
            if (_tradeState.value.executionMode == ExecutionMode.LIVE) {
                refreshLiveAccountBalance(silent = false)
            }
        }
    }

    fun saveNdaxCredentials(userId: String, apiKey: String, apiSecret: String) {
        viewModelScope.launch {
            credentialStore.saveNdaxCredentials(userId, apiKey, apiSecret)
            repository.logMemory("VAULT_API_SAVED", "NDAX", "NDAX Canada API credentials encrypted (AES-256-GCM) in local DataStore.")
            _exchangeConfigState.update {
                it.copy(statusMessage = "NDAX Canada credentials encrypted. Verifying live AlphaPoint API connectivity...")
            }
            testExchangeConnection("ndax")
            if (_tradeState.value.executionMode == ExecutionMode.LIVE) {
                refreshLiveAccountBalance(silent = false)
            }
        }
    }

    fun saveDydxCredentials(walletAddress: String, subaccountNumber: String) {
        viewModelScope.launch {
            val cleanSub = subaccountNumber.trim().ifBlank { "0" }
            credentialStore.saveDydxCredentials(walletAddress, cleanSub)
            repository.logMemory("VAULT_API_SAVED", "DYDX", "dYdX v4 non-custodial wallet address saved (AES-256-GCM) in local DataStore.")
            _exchangeConfigState.update {
                it.copy(statusMessage = "dYdX v4 wallet saved (read-only on-chain sync). Verifying Indexer connectivity...")
            }
            testExchangeConnection("dydx")
            if (_tradeState.value.executionMode == ExecutionMode.LIVE) {
                refreshLiveAccountBalance(silent = false)
            }
        }
    }

    fun saveLgServerToken(token: String) {
        viewModelScope.launch {
            credentialStore.saveLgServerToken(token)
            repository.logMemory("VAULT_API_SAVED", "LG_SERVER", "LG Render server bearer token encrypted (AES-256-GCM) in local DataStore.")
            _exchangeConfigState.update {
                it.copy(statusMessage = if (token.isBlank()) "LG Render server token cleared." else "LG Render server token encrypted and saved.")
            }
        }
    }

    fun setAutoVerifyExchanges(enabled: Boolean) {
        _exchangeConfigState.update { it.copy(autoVerifyEnabled = enabled) }
    }

    fun testExchangeConnection(exchangeId: String) {
        viewModelScope.launch {
            val id = exchangeId.lowercase()
            _exchangeConfigState.update { st ->
                st.copy(
                    testingExchangeId = id,
                    connectionStatuses = st.connectionStatuses + (
                        id to ExchangeConnectionStatus(
                            exchangeId = id,
                            state = ExchangeHealthState.CHECKING,
                            detail = "Pinging public gateway & signed HTTPS endpoint...",
                            lastCheckedMs = System.currentTimeMillis()
                        )
                    )
                )
            }
            val report = exchangePingService.pingExchange(id)
            val status = report.status
            _exchangeConfigState.update { st ->
                val updatedHistory = (listOf(report.logEntry) + st.pingHistory).take(12)
                st.copy(
                    testingExchangeId = if (st.testingExchangeId == id) null else st.testingExchangeId,
                    connectionStatuses = st.connectionStatuses + (id to status),
                    connectionTestResults = st.connectionTestResults + (id to status.detail),
                    pingHistory = updatedHistory,
                    statusMessage = status.detail
                )
            }
        }
    }

    /**
     * Runs the dedicated ExchangePingService concurrently against Kraken Pro and Coinbase Advanced
     * using locally stored AES-256-GCM encrypted credentials.
     */
    fun pingKrakenAndCoinbase() {
        viewModelScope.launch {
            val targets = listOf("kraken", "coinbase")
            _exchangeConfigState.update { st ->
                val checkingMap = st.connectionStatuses.toMutableMap()
                targets.forEach { id ->
                    checkingMap[id] = ExchangeConnectionStatus(
                        exchangeId = id,
                        state = ExchangeHealthState.CHECKING,
                        detail = "Pinging ${id.replaceFirstChar { it.uppercase() }} gateway & encrypted credentials...",
                        lastCheckedMs = System.currentTimeMillis()
                    )
                }
                st.copy(
                    isPingingKrakenCoinbase = true,
                    connectionStatuses = checkingMap
                )
            }

            val batch = exchangePingService.pingKrakenAndCoinbase()
            _exchangeConfigState.update { st ->
                val updatedHistory = (batch.logEntries + st.pingHistory).take(12)
                st.copy(
                    isPingingKrakenCoinbase = false,
                    connectionStatuses = st.connectionStatuses + batch.statuses,
                    connectionTestResults = st.connectionTestResults + batch.statuses
                        .filterValues { it.state != ExchangeHealthState.NOT_CONFIGURED }
                        .mapValues { it.value.detail },
                    pingHistory = updatedHistory,
                    statusMessage = batch.summaryMessage
                )
            }
        }
    }

    fun verifyAllExchangeConnections() {
        viewModelScope.launch {
            val exchangeIds = listOf("kraken", "coinbase", "ndax")
            _exchangeConfigState.update { st ->
                val checkingMap = st.connectionStatuses.toMutableMap()
                exchangeIds.forEach { id ->
                    checkingMap[id] = ExchangeConnectionStatus(
                        exchangeId = id,
                        state = ExchangeHealthState.CHECKING,
                        detail = "Pinging public gateway & signed API...",
                        lastCheckedMs = System.currentTimeMillis()
                    )
                }
                st.copy(
                    isVerifyingAll = true,
                    connectionStatuses = checkingMap
                )
            }

            val batch = exchangePingService.pingAllExchanges()
            _exchangeConfigState.update { st ->
                val updatedHistory = (batch.logEntries + st.pingHistory).take(12)
                st.copy(
                    isVerifyingAll = false,
                    connectionStatuses = st.connectionStatuses + batch.statuses,
                    connectionTestResults = st.connectionTestResults + batch.statuses
                        .filterValues { it.state != ExchangeHealthState.NOT_CONFIGURED }
                        .mapValues { it.value.detail },
                    pingHistory = updatedHistory,
                    statusMessage = batch.summaryMessage
                )
            }
        }
    }

    fun clearExchangeCredentials(exchangeId: String) {
        viewModelScope.launch {
            val id = exchangeId.lowercase()
            credentialStore.clearExchange(id)
            if (id == "lg_server") return@launch
            _exchangeConfigState.update { st ->
                st.copy(
                    connectionTestResults = st.connectionTestResults - id,
                    connectionStatuses = st.connectionStatuses + (
                        id to ExchangeConnectionStatus(
                            exchangeId = id,
                            state = ExchangeHealthState.NOT_CONFIGURED,
                            detail = "Awaiting encrypted API keys",
                            lastCheckedMs = System.currentTimeMillis()
                        )
                    ),
                    statusMessage = "Cleared ${id.uppercase()} encrypted credentials."
                )
            }
        }
    }

    fun clearAllExchangeCredentials() {
        viewModelScope.launch {
            credentialStore.clearAll()
            repository.logMemory("VAULT_API_WIPED", "SECURITY", "All locally encrypted exchange API keys wiped by operator.")
            _exchangeConfigState.update {
                it.copy(
                    connectionTestResults = emptyMap(),
                    connectionStatuses = mapOf(
                        "kraken" to ExchangeConnectionStatus("kraken", ExchangeHealthState.NOT_CONFIGURED, detail = "Awaiting encrypted API keys"),
                        "coinbase" to ExchangeConnectionStatus("coinbase", ExchangeHealthState.NOT_CONFIGURED, detail = "Awaiting encrypted API keys"),
                        "kucoin" to ExchangeConnectionStatus("kucoin", ExchangeHealthState.NOT_CONFIGURED, detail = "Awaiting encrypted API keys"),
                        "bitstamp" to ExchangeConnectionStatus("bitstamp", ExchangeHealthState.NOT_CONFIGURED, detail = "Awaiting encrypted API keys"),
                        "binance" to ExchangeConnectionStatus("binance", ExchangeHealthState.NOT_CONFIGURED, detail = "Awaiting encrypted API keys"),
                        "gemini" to ExchangeConnectionStatus("gemini", ExchangeHealthState.NOT_CONFIGURED, detail = "Awaiting encrypted API keys"),
                        "ndax" to ExchangeConnectionStatus("ndax", ExchangeHealthState.NOT_CONFIGURED, detail = "Awaiting encrypted API keys"),
                        "dydx" to ExchangeConnectionStatus("dydx", ExchangeHealthState.NOT_CONFIGURED, detail = "Awaiting public dydx1... wallet address")
                    ),
                    statusMessage = "All local encrypted exchange keys wiped."
                )
            }
        }
    }

    /**
     * Continuously streams live spot quotes, active OHLC candles, historical charts,
     * Crypto Fear & Greed Index, full-exchange Adaptive Trader profit scans,
     * cross-exchange arbitrage spreads, and breakout radar telemetry automatically.
     */
    private fun startAutoLiveTelemetryLoop() {
        viewModelScope.launch {
            var tick = 0
            while (isActive) {
                delay(15_000L)
                tick++
                refreshMarkets()
                refreshPriceSummaryDashboard(silent = true)
                silentRefreshTradeCandles()
                silentRefreshAssetHistory()
                if (tick % 2 == 0) {
                    scanArbitrage()
                    scanBreakouts()
                    if (_tradeState.value.executionMode == ExecutionMode.LIVE) {
                        refreshLiveAccountBalance(silent = true)
                    }
                }
                if (tick % 4 == 0) {
                    refreshFearAndGreed()
                    if (_vaultState.value.account.autopilotRunning) {
                        runAutopilotCycle()
                    } else {
                        scanEntireExchangeForProfit()
                    }
                }
            }
        }
    }

    fun selectPriceSummaryExchangeFilter(exchangeId: String) {
        _marketsState.update { it.copy(priceSummaryExchangeFilter = exchangeId.uppercase()) }
    }

    fun refreshPriceSummaryDashboard(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) {
                _marketsState.update { it.copy(isRefreshingPriceSummary = true, priceSummaryError = null) }
            }
            val creds = credentialStore.getCredentials()
            val configured = buildList {
                if (creds.hasKraken || isRealSecretValue(com.example.BuildConfig.KRAKEN_API_KEY, com.example.BuildConfig.KRAKEN_API_SECRET)) add("kraken")
                if (creds.hasCoinbase || isRealSecretValue(com.example.BuildConfig.COINBASE_API_KEY, com.example.BuildConfig.COINBASE_API_SECRET)) add("coinbase")
                if (creds.hasNdax || isRealSecretValue(com.example.BuildConfig.NDAX_USER_ID, com.example.BuildConfig.NDAX_API_KEY, com.example.BuildConfig.NDAX_API_SECRET)) add("ndax")
            }
            val targetExchanges = if (configured.isNotEmpty()) configured else listOf("kraken", "coinbase", "ndax")
            apiClient.fetchPrimaryPairsForExchanges(
                exchangeIds = targetExchanges,
                configuredExchangeIds = configured.toSet()
            ).onSuccess { rows ->
                _marketsState.update { st ->
                    val currentFilter = st.priceSummaryExchangeFilter
                    val validFilter = if (currentFilter == "ALL" || rows.any { it.exchangeId.equals(currentFilter, ignoreCase = true) }) {
                        currentFilter
                    } else {
                        "ALL"
                    }
                    st.copy(
                        priceSummaryRows = rows,
                        configuredSummaryExchanges = configured,
                        isRefreshingPriceSummary = false,
                        priceSummaryUpdatedMs = System.currentTimeMillis(),
                        priceSummaryExchangeFilter = validFilter,
                        priceSummaryError = null
                    )
                }
            }.onFailure { err ->
                _marketsState.update { st ->
                    st.copy(
                        configuredSummaryExchanges = configured,
                        isRefreshingPriceSummary = false,
                        priceSummaryError = err.message ?: "Unable to fetch live exchange prices"
                    )
                }
            }
        }
    }

    private fun isRealSecretValue(vararg values: String): Boolean =
        values.all { v ->
            val t = v.trim()
            t.isNotBlank() && !t.endsWith("_DEFAULT_VALUE") && !t.endsWith("_PLACEHOLDER")
        }

    fun refreshFxRate() {
        viewModelScope.launch {
            apiClient.fetchUsdToCadRate().onSuccess { rate ->
                _tradeState.update { it.copy(usdToCadRate = rate) }
            }
        }
    }

    fun selectBaseCurrency(currency: BaseFiatCurrency) {
        _tradeState.update {
            it.copy(
                baseCurrency = currency,
                statusBanner = "Adaptive Trader funding currency set to ${currency.displayLabel} (1 USD = ${"%.3f".format(it.usdToCadRate)} CAD)."
            )
        }
        refreshFxRate()
    }

    fun selectConnectedExchange(exchange: ConnectedExchange) {
        val safeExchange = exchange.coerceSupported()
        _tradeState.update { it.copy(connectedExchange = safeExchange) }
        refreshExchangeCoinCatalog(overrideExchange = safeExchange)
        scanEntireExchangeForProfit(autoApplyBest = false)
    }

    fun applyAdaptiveOpportunity(opp: AdaptiveOpportunity) {
        loadTradeContext(opp.symbol, _tradeState.value.timeframe, opp.recommendedStrategy)
        _tradeState.update {
            it.copy(
                statusBanner = "Adaptive target locked: ${opp.symbol} on ${opp.exchangeName} · ${opp.recommendedStrategy.title} (Score ${opp.profitScore.toInt()}, Backtest ${Formatters.formatPct(opp.backtestReturnPct)})."
            )
        }
    }

    /**
     * Scans the entire connected exchange(s) for all liquid coins, fetches OHLC history for the
     * top movers, evaluates ALL 11 quant strategies on each coin, and ranks every coin+strategy
     * combination by profit-optimization score.
     */
    fun scanEntireExchangeForProfit(autoApplyBest: Boolean = false) {
        viewModelScope.launch {
            val currentTrade = _tradeState.value
            if (currentTrade.isScanningExchange) return@launch
            val scanStarted = System.currentTimeMillis()
            _tradeState.update { it.copy(isScanningExchange = true, lastExchangeScanMs = 0L, adaptiveOpportunities = emptyList()) }

            val scanResult = apiClient.scanEntireExchangeMarket(
                exchange = currentTrade.connectedExchange,
                usdToCadRate = apiClient.optimizerFxRate()
            )

            scanResult.onSuccess { res ->
                val cfg = _tradeState.value.autopilotConfig
                val heldQty = activeHeldQtyMap(_tradeState.value)
                val heldSyms = heldQty.keys
                val candidateMap = LinkedHashMap<String, com.example.domain.models.ExchangeMarketTicker>()
                res.candidates.take(14).forEach { candidateMap[it.symbol.uppercase()] = it }
                res.candidates.drop(14).filter { it.symbol.uppercase() in heldSyms }
                    .forEach { candidateMap[it.symbol.uppercase()] = it }

                // Use listed quotes only. Protection checks run separately from profit ranking.
                val evaluatedAssets = candidateMap.values.map { ticker ->
                    async {
                        val candles = apiClient.fetchCandles(ticker.symbol, currentTrade.timeframe)
                            .getOrNull()
                            ?.takeIf { it.size >= 30 }
                            ?: return@async null
                        AdaptiveAutopilotEngine.evaluateCoinEnsemble(
                            symbol = ticker.symbol,
                            exchangeName = ticker.exchangeName,
                            pairLabel = ticker.pairLabel,
                            priceUsd = ticker.priceUsd,
                            change24hPct = ticker.change24hPct,
                            volume24hUsd = ticker.volume24hUsd,
                            candles = candles,
                            timeframe = currentTrade.timeframe,
                            feeBps = currentTrade.feeBps,
                            slippageBps = currentTrade.slippageBps,
                            minConsensus = cfg.minConsensusStrategies,
                            spreadBps = ticker.spreadBps, asOfSec = System.currentTimeMillis() / 1000L
                        )
                    }
                }.awaitAll().filterNotNull().sortedByDescending { it.opportunity.profitScore }

                val latest = _tradeState.value
                if (latest.connectedExchange != currentTrade.connectedExchange ||
                    latest.executionMode != currentTrade.executionMode ||
                    latest.liveExecutionRoute != currentTrade.liveExecutionRoute ||
                    latest.timeframe != currentTrade.timeframe ||
                    !ExecutionChecks.currentScan(scanStarted, System.currentTimeMillis())) {
                    _tradeState.update { it.copy(isScanningExchange = false, exchangeScanSummary = "Scan expired or changed. Refresh markets.") }
                    return@launch
                }
                val evaluated = evaluatedAssets.map { it.opportunity }
                val consensusMap = evaluatedAssets.associate { it.opportunity.symbol to (it.buyVotes to it.totalStrategies) }
                val regimeMap = evaluatedAssets.associate { it.opportunity.symbol to it.regime }

                val topPick = evaluated.firstOrNull()
                val venuesLabel = res.venuesScanned.joinToString(" · ")
                val summary = if (topPick != null) {
                    "Scanned ${res.totalMarketsScanned} markets across $venuesLabel -> Top profit pick: ${topPick.symbol} (${topPick.recommendedStrategy.title}, ${Formatters.formatPct(topPick.backtestReturnPct)} backtest, Score ${topPick.profitScore.toInt()})"
                } else {
                    "Scanned ${res.totalMarketsScanned} markets across $venuesLabel"
                }

                _tradeState.update { st ->
                    st.copy(
                        isScanningExchange = false,
                        totalExchangeMarketsScanned = res.totalMarketsScanned,
                        venuesScannedLabel = venuesLabel,
                        adaptiveOpportunities = evaluated,
                        exchangeScanSummary = summary,
                        lastExchangeScanMs = scanStarted,
                        autopilotTelemetry = st.autopilotTelemetry.copy(
                            consensusBySymbol = consensusMap,
                            regimeBySymbol = regimeMap
                        )
                    )
                }
                refreshAutopilotTelemetrySnapshot()

                if (autoApplyBest && topPick != null) {
                    loadTradeContext(topPick.symbol, currentTrade.timeframe, topPick.recommendedStrategy)
                }
            }.onFailure { err ->
                _tradeState.update {
                    it.copy(
                        isScanningExchange = false,
                        exchangeScanSummary = err.localizedMessage ?: "Exchange scan failed — check connection"
                    )
                }
            }
        }
    }

    private fun silentRefreshAssetHistory() {
        val current = _marketsState.value
        val sym = current.selectedHistorySymbol
        val win = current.historyWindow
        viewModelScope.launch {
            apiClient.fetchAssetHistory(sym, win).onSuccess { pts ->
                if (_marketsState.value.selectedHistorySymbol == sym &&
                    _marketsState.value.historyWindow == win
                ) {
                    _marketsState.update { it.copy(historyState = UiState.Success(pts)) }
                }
            }
        }
    }

    private fun silentRefreshTradeCandles() {
        val current = _tradeState.value
        viewModelScope.launch {
            apiClient.fetchCandles(current.symbol, current.timeframe).onSuccess { candles ->
                if (_tradeState.value.symbol == current.symbol &&
                    _tradeState.value.timeframe == current.timeframe
                ) {
                    cachedCandles = candles
                    _tradeState.update { it.copy(candlesState = UiState.Success(candles)) }
                    recomputeSignalAndBacktest(_tradeState.value.strategy)
                }
            }
        }
    }

    private fun observeVaultStreams() {
        viewModelScope.launch {
            val coreFlow = combine(
                repository.account,
                repository.holdings,
                repository.tradeLog,
                repository.agentMemory,
                repository.watchlist
            ) { acct, holdings, logs, mem, watch ->
                CoreVaultTuple(acct, holdings, logs, mem, watch)
            }
            val marketArbFlow = combine(
                repository.watchWallets,
                repository.arbitrageInventory,
                repository.arbitrageTrades,
                _marketsState
            ) { wallets, arbInv, arbTrades, mkts ->
                MarketArbTuple(wallets, arbInv, arbTrades, mkts)
            }
            val alertsFlow = combine(
                repository.priceTriggers,
                repository.payoutRule
            ) { triggers, rule ->
                Pair(triggers, rule ?: PayoutRuleEntity())
            }

            combine(coreFlow, marketArbFlow, alertsFlow) { core, marketArb, alertsPair ->
                val account = core.account ?: com.example.data.local.PaperAccountEntity()
                val (triggers, payoutRule) = alertsPair

                val tickerMap = (marketArb.markets.tickersState as? UiState.Success)?.data
                    ?.associateBy { it.symbol } ?: emptyMap()

                val nowMs = System.currentTimeMillis()
                val cutoff24hMs = nowMs - 86_400_000L

                var holdingsValue = 0.0
                var unrealizedPnl = 0.0
                var holdingsDailyDelta = 0.0

                core.holdings.forEach { h ->
                    val ticker = tickerMap[h.symbol]
                    val px = ticker?.priceUsd ?: h.avgEntryPrice
                    holdingsValue += h.quantity * px
                    unrealizedPnl += h.quantity * (px - h.avgEntryPrice)

                    holdingsDailyDelta += if (h.updatedAtMs < cutoff24hMs && ticker != null) {
                        val factor = 1.0 + (ticker.change24hPct / 100.0)
                        val px24hAgo = if (factor > 0.05) px / factor else px
                        h.quantity * (px - px24hAgo)
                    } else {
                        h.quantity * (px - h.avgEntryPrice)
                    }
                }

                val realizedTrades24h = core.tradeLog
                    .filter { it.timestampMs in cutoff24hMs..nowMs && com.example.domain.engine.AutopilotAnalyticsEngine.paperOnly(it) }
                    .sumOf { it.pnlUsd }
                val realizedArb24h = marketArb.arbTrades
                    .filter { it.timestampMs >= cutoff24hMs }
                    .sumOf { it.worstCaseNetUsd }
                val realizedToday = realizedTrades24h + realizedArb24h

                val dailyPnlUsd = holdingsDailyDelta + realizedToday
                val totalEq = account.usdBalance + holdingsValue
                val priorBase = (totalEq - holdingsDailyDelta - realizedTrades24h).coerceAtLeast(1.0)
                val dailyPnlPct = (dailyPnlUsd / priorBase) * 100.0
                val totalReturnUsd = totalEq - 10_000.0

                val peak = max(account.peakEquityUsd, totalEq)
                val ddPct = if (peak > 0.0) ((peak - totalEq) / peak) * 100.0 else 0.0

                VaultUiState(
                    account = account,
                    holdings = core.holdings,
                    tradeLog = core.tradeLog,
                    agentMemory = core.agentMemory,
                    watchlist = core.watchlist,
                    watchWallets = marketArb.wallets,
                    arbitrageInventory = marketArb.arbInventory,
                    arbitrageTrades = marketArb.arbTrades,
                    priceTriggers = triggers,
                    payoutRule = payoutRule,
                    totalPortfolioEquityUsd = totalEq,
                    holdingsValueUsd = holdingsValue,
                    dailyPnlUsd = dailyPnlUsd,
                    dailyPnlPct = dailyPnlPct,
                    unrealizedPnlUsd = unrealizedPnl,
                    realizedTodayPnlUsd = realizedToday,
                    totalReturnUsd = totalReturnUsd,
                    currentDrawdownPct = ddPct
                )
            }.collect { newState ->
                _vaultState.value = newState
            }
        }
    }

    private data class CoreVaultTuple(
        val account: com.example.data.local.PaperAccountEntity?,
        val holdings: List<com.example.data.local.PaperHoldingEntity>,
        val tradeLog: List<com.example.data.local.TradeLogEntity>,
        val agentMemory: List<com.example.data.local.AgentMemoryEntity>,
        val watchlist: List<com.example.data.local.ResearchWatchlistEntity>
    )

    private data class MarketArbTuple(
        val wallets: List<com.example.data.local.WatchWalletEntity>,
        val arbInventory: List<com.example.data.local.ArbitrageInventoryEntity>,
        val arbTrades: List<com.example.data.local.ArbitrageTradeEntity>,
        val markets: MarketsUiState
    )

    fun refreshMarkets() {
        viewModelScope.launch {
            val hasData = _marketsState.value.tickersState is UiState.Success
            _marketsState.update {
                if (hasData) it.copy(isRefreshing = true)
                else it.copy(tickersState = UiState.Loading, isRefreshing = true)
            }
            val result = apiClient.fetchMarketTickers()
            result.onSuccess { list ->
                val adv = list.count { it.change24hPct >= 0.0 }
                val dec = list.size - adv
                val avg = if (list.isNotEmpty()) list.map { it.change24hPct }.average() else 0.0
                val vol = list.sumOf { it.volume24hUsd }
                val breadth = MarketBreadth(
                    totalAssets = list.size,
                    advancing = adv,
                    declining = dec,
                    avgChangePct = avg,
                    totalVolume24hUsd = vol,
                    topGainer = list.maxByOrNull { it.change24hPct },
                    topLoser = list.minByOrNull { it.change24hPct }
                )
                _marketsState.update { state ->
                    val updatedFng = (state.fearGreedState as? UiState.Success)?.data?.let { base ->
                        UiState.Success(blendFearGreedWithLivePulse(base, breadth, list))
                    } ?: state.fearGreedState
                    state.copy(
                        tickersState = UiState.Success(list),
                        isRefreshing = false,
                        breadth = breadth,
                        lastUpdatedMs = System.currentTimeMillis(),
                        fearGreedState = updatedFng
                    )
                }
                if (_labsState.value.researchProjection is UiState.Loading) {
                    analyzeResearchCoin(_labsState.value.researchSymbol)
                }
                syncHomeScreenWidgets(list)
                evaluateAlertsSilently(list)
                evaluatePaperOpenOrdersSilently(list)
            }.onFailure { err ->
                _marketsState.update {
                    if (hasData) {
                        it.copy(isRefreshing = false)
                    } else {
                        it.copy(
                            tickersState = UiState.Error(err.localizedMessage ?: "Failed to load market feeds"),
                            isRefreshing = false
                        )
                    }
                }
            }
        }
    }

    fun refreshFearAndGreed() {
        viewModelScope.launch {
            val hasData = _marketsState.value.fearGreedState is UiState.Success
            _marketsState.update {
                if (hasData) it.copy(isRefreshingFearGreed = true)
                else it.copy(fearGreedState = UiState.Loading, isRefreshingFearGreed = true)
            }
            apiClient.fetchFearAndGreedIndex()
                .onSuccess { raw ->
                    val current = _marketsState.value
                    val tickers = (current.tickersState as? UiState.Success)?.data.orEmpty()
                    val blended = blendFearGreedWithLivePulse(raw, current.breadth, tickers)
                    _marketsState.update {
                        it.copy(
                            fearGreedState = UiState.Success(blended),
                            isRefreshingFearGreed = false
                        )
                    }
                }
                .onFailure { err ->
                    _marketsState.update {
                        if (hasData) {
                            it.copy(isRefreshingFearGreed = false)
                        } else {
                            it.copy(
                                fearGreedState = UiState.Error(
                                    err.localizedMessage ?: "Unable to fetch Crypto Fear & Greed API"
                                ),
                                isRefreshingFearGreed = false
                            )
                        }
                    }
                }
        }
    }

    /**
     * Combines the official external Fear & Greed API reading (75% weight) with real-time
     * market breadth, average 24h momentum, and intraday range volatility (25% weight)
     * so the index updates dynamically on every live market refresh.
     */
    private fun blendFearGreedWithLivePulse(
        base: FearGreedIndexData,
        breadth: MarketBreadth?,
        tickers: List<MarketTicker>
    ): FearGreedIndexData {
        if (breadth == null || breadth.totalAssets == 0 || tickers.isEmpty()) {
            return base
        }
        val advRatio = (breadth.advancing.toDouble() / breadth.totalAssets.toDouble()) * 100.0
        val momentumBoost = (breadth.avgChangePct * 4.5).coerceIn(-25.0, 25.0)
        val avgRangePct = tickers.mapNotNull { t ->
            if (t.low24h > 0.0) ((t.high24h - t.low24h) / t.low24h) * 100.0 else null
        }.average().takeIf { !it.isNaN() } ?: 4.0
        // Elevated volatility dampens greed slightly (uncertainty)
        val volatilityPenalty = ((avgRangePct - 6.0).coerceAtLeast(0.0) * 1.4).coerceAtMost(12.0)

        val livePulseScore = (advRatio * 0.65 + 20.0 + momentumBoost - volatilityPenalty).coerceIn(0.0, 100.0)
        val blended = (base.apiValue * 0.75 + livePulseScore * 0.25).toInt().coerceIn(0, 100)
        val delta = blended - base.apiValue
        return base.copy(
            liveValue = blended,
            liveClassification = MarketApiClient.classifyFearGreed(blended),
            liveMomentumAdjustment = delta,
            updatedAtMs = System.currentTimeMillis()
        )
    }

    fun updateMarketSearch(query: String) {
        _marketsState.update { it.copy(searchQuery = query) }
    }

    fun selectHistoryAsset(symbol: String) {
        loadAssetHistory(symbol, _marketsState.value.historyWindow)
    }

    fun selectHistoryWindow(window: HistoryWindow) {
        loadAssetHistory(_marketsState.value.selectedHistorySymbol, window)
    }

    fun refreshAssetHistory() {
        val current = _marketsState.value
        loadAssetHistory(current.selectedHistorySymbol, current.historyWindow)
    }

    private fun loadAssetHistory(symbol: String, window: HistoryWindow) {
        _marketsState.update {
            it.copy(
                selectedHistorySymbol = symbol,
                historyWindow = window,
                historyState = UiState.Loading
            )
        }
        viewModelScope.launch {
            apiClient.fetchAssetHistory(symbol, window)
                .onSuccess { pts ->
                    if (_marketsState.value.selectedHistorySymbol == symbol &&
                        _marketsState.value.historyWindow == window
                    ) {
                        _marketsState.update { it.copy(historyState = UiState.Success(pts)) }
                    }
                }
                .onFailure { err ->
                    if (_marketsState.value.selectedHistorySymbol == symbol &&
                        _marketsState.value.historyWindow == window
                    ) {
                        _marketsState.update {
                            it.copy(historyState = UiState.Error(err.localizedMessage ?: "Historical feed unavailable"))
                        }
                    }
                }
        }
    }

    fun refreshNews() {
        viewModelScope.launch {
            _marketsState.update { it.copy(newsState = UiState.Loading) }
            apiClient.fetchCoinDeskNews()
                .onSuccess { items ->
                    _marketsState.update { it.copy(newsState = UiState.Success(items)) }
                }
                .onFailure { err ->
                    _marketsState.update {
                        it.copy(newsState = UiState.Error(err.localizedMessage ?: "RSS feed unavailable"))
                    }
                }
        }
    }

    fun selectTradeSymbol(symbol: String) {
        val clean = symbol.trim().uppercase()
        val current = _tradeState.value
        loadTradeContext(clean, current.timeframe, current.strategy)
        viewModelScope.launch {
            repository.updateAccountConfig(selectedSymbol = clean)
            val existing = (_marketsState.value.tickersState as? UiState.Success)?.data.orEmpty()
            if (existing.none { it.symbol.equals(clean, ignoreCase = true) }) {
                apiClient.fetchKrakenLiveTicker(clean).onSuccess { liveTicker ->
                    if (liveTicker.priceUsd > 0.0) {
                        _marketsState.update { st ->
                            val cur = (st.tickersState as? UiState.Success)?.data.orEmpty()
                            if (cur.none { it.symbol.equals(clean, ignoreCase = true) }) {
                                st.copy(tickersState = UiState.Success(cur + liveTicker))
                            } else st
                        }
                    }
                }
            }
        }
    }

    fun selectTimeframe(tf: ChartTimeframe) {
        val current = _tradeState.value
        loadTradeContext(current.symbol, tf, current.strategy)
    }

    fun selectOverlay(overlay: ChartOverlay) {
        _tradeState.update { it.copy(overlay = overlay) }
    }

    fun selectStrategy(strategy: StrategyType) {
        _tradeState.update { it.copy(strategy = strategy) }
        viewModelScope.launch { repository.updateAccountConfig(selectedStrategyId = strategy.id) }
        recomputeSignalAndBacktest(strategy)
    }

    fun loadTradeContext(symbol: String, timeframe: ChartTimeframe, strategy: StrategyType) {
        viewModelScope.launch {
            _tradeState.update {
                it.copy(
                    symbol = symbol,
                    timeframe = timeframe,
                    strategy = strategy,
                    candlesState = UiState.Loading,
                    statusBanner = null
                )
            }
            apiClient.fetchCandles(symbol, timeframe)
                .onSuccess { candles ->
                    cachedCandles = candles
                    _tradeState.update { it.copy(candlesState = UiState.Success(candles)) }
                    recomputeSignalAndBacktest(strategy)
                }
                .onFailure { err ->
                    _tradeState.update {
                        it.copy(candlesState = UiState.Error(err.localizedMessage ?: "Failed to load candles"))
                    }
                }
        }
    }

    private fun recomputeSignalAndBacktest(strategy: StrategyType) {
        val state = _tradeState.value
        if (cachedCandles.isEmpty()) return
        val signal = TechnicalEngine.evaluateStrategy(cachedCandles, strategy)
        val backtest = TechnicalEngine.runBacktest(
            symbol = state.symbol,
            candles = cachedCandles,
            strategy = strategy,
            timeframe = state.timeframe,
            feeBps = state.feeBps,
            slippageBps = state.slippageBps
        )
        val indicatorBacktest = TechnicalEngine.simulateIndicatorBacktest(
            symbol = state.symbol,
            candles = cachedCandles,
            timeframe = state.timeframe,
            config = state.indicatorBacktestConfig
        )
        _tradeState.update {
            it.copy(
                liveSignal = signal,
                backtestResult = backtest,
                indicatorBacktestResult = indicatorBacktest
            )
        }
    }

    fun updateIndicatorBacktestConfig(config: IndicatorBacktestConfig) {
        _tradeState.update { it.copy(indicatorBacktestConfig = config) }
        val state = _tradeState.value
        if (cachedCandles.isNotEmpty()) {
            val indicatorBacktest = TechnicalEngine.simulateIndicatorBacktest(
                symbol = state.symbol,
                candles = cachedCandles,
                timeframe = state.timeframe,
                config = config
            )
            _tradeState.update { it.copy(indicatorBacktestResult = indicatorBacktest) }
        } else {
            loadTradeContext(state.symbol, state.timeframe, state.strategy)
        }
    }

    fun pullHistoricalBacktestData() {
        val state = _tradeState.value
        loadTradeContext(state.symbol, state.timeframe, state.strategy)
    }

    // Acknowledging an externally checked intent never submits, retries or resumes trading.
    fun acknowledgeKrakenIntent(token: String) {
        val state = _tradeState.value
        if (state.krakenChecking || token !in state.pendingKraken || state.executionMode != ExecutionMode.LIVE ||
            state.liveExecutionRoute != LiveExecutionRoute.KRAKEN_DIRECT) return
        viewModelScope.launch {
            if (_vaultState.value.account.autopilotRunning || com.example.core.AutopilotForegroundService.isRunning.value) {
                _tradeState.update { it.copy(krakenAudit = "Stop Autopilot before clearing an unresolved order.") }
                return@launch
            }
            val owner = "kraken_review"
            if (!AutopilotConfigStore.tryAcquireCycleLock(owner)) {
                _tradeState.update { it.copy(krakenAudit = "Cycle busy. Check orders again.") }
                return@launch
            }
            try {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { krakenJournal.resolve(token) }
                _tradeState.update { it.copy(pendingKraken = it.pendingKraken - token,
                    liveAccountSnapshot = null, krakenAudit = "Review recorded. Refresh balances and check orders.") }
            } catch (_: java.io.IOException) {
                _tradeState.update { it.copy(krakenAudit = "Journal unavailable. Check orders again.") }
            } catch (_: IllegalStateException) {
                _tradeState.update { it.copy(krakenAudit = "Order changed. Check orders again.") }
            } finally {
                AutopilotConfigStore.releaseCycleLock(owner)
            }
        }
    }

    private var auditGeneration = 0L
    fun reconcileKraken() {
        val state = _tradeState.value
        if (state.executionMode != ExecutionMode.LIVE || state.liveExecutionRoute != LiveExecutionRoute.KRAKEN_DIRECT ||
            state.krakenChecking) return
        val generation = ++auditGeneration
        _tradeState.update { it.copy(krakenChecking = true, pendingKraken = emptyMap(), krakenAudit = "Checking saved order IDs…") }
        viewModelScope.launch {
            var unresolved = emptyMap<String, String>()
            val report = try {
                unresolved = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    krakenJournal.pending().associateWith { krakenJournal.describe(it) }
                }
                val creds = credentialStore.getCredentials()
                val logs = repository.getLiveAutopilotAuditLogs()
                val ids = logs.mapNotNull { com.example.domain.engine.KrakenAudit.orderId(it.reason) }
                val ctx = getApplication<Application>().applicationContext
                val stops = com.example.domain.engine.KrakenAudit.stopIds(
                    repository.recordedStopEvents(), AutopilotConfigStore.loadNativeStopOrderIds(ctx).values
                )
                val pending = db.appDao().unconfirmedOrderEvents()
                val linked = pending.mapNotNull { com.example.domain.engine.KrakenAudit.orderId(it) }
                val audit = if (unresolved.isNotEmpty()) {
                    "P&L unavailable · verify unresolved Kraken orders and run the check again."
                } else liveTradingClient.auditKrakenOrders(creds, ids.toSet() + stops + linked,
                    logs.size - ids.size + pending.size - linked.size)
                val snapshot = liveTradingClient.fetchLiveAccountBalance(
                    route = LiveExecutionRoute.KRAKEN_DIRECT, stored = creds,
                    spotPricesUsd = buildSpotPriceMap(), usdToCadRate = apiClient.optimizerFxRate()
                ).getOrNull()
                val orders = liveTradingClient.fetchKrakenOpenOrders(creds).getOrNull()
                val coverage = if (snapshot?.isSynced == true && orders != null) {
                    com.example.domain.engine.EntryBudget.coverageReport(snapshot.holdings, orders)
                } else "Stop coverage unavailable. Check Kraken balances and open orders."
                "Checked ${java.util.Date()}\n$coverage\n\n$audit"
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                "Order verification incomplete. Check connection and retry."
            }
            if (generation == auditGeneration) _tradeState.update {
                it.copy(krakenChecking = false, krakenAudit = report, pendingKraken = unresolved)
            }
        }
    }

    fun refreshLiveAccountBalance(silent: Boolean = false) {
        viewModelScope.launch {
            val currentState = _tradeState.value
            val requestGeneration = credentialGeneration
            val route = currentState.liveExecutionRoute
            if (!silent) {
                _tradeState.update {
                    it.copy(
                        isSyncingLiveBalance = true,
                        liveBalanceError = null
                    )
                }
            }
            val creds = credentialStore.getCredentials()
            val priceMap = buildSpotPriceMap()
            val result = liveTradingClient.fetchLiveAccountBalance(
                route = route,
                stored = creds,
                spotPricesUsd = priceMap,
                usdToCadRate = apiClient.optimizerFxRate()
            )
            if (requestGeneration != credentialGeneration || route != _tradeState.value.liveExecutionRoute ||
                creds != _exchangeConfigState.value.credentials) return@launch
            result.fold(
                onSuccess = { snapshot ->
                    _tradeState.update { st ->
                        if (st.liveExecutionRoute != route) {
                            st.copy(isSyncingLiveBalance = false)
                        } else {
                            st.copy(
                                liveAccountSnapshot = snapshot,
                                liveConnectors = liveTradingClient.getConnectorStatuses(creds),
                                isSyncingLiveBalance = false,
                                liveBalanceError = if (!snapshot.isConfigured) snapshot.statusMessage else null,
                                statusBanner = if (!silent && st.executionMode == ExecutionMode.LIVE) {
                                    if (snapshot.isConfigured) {
                                        "LIVE ${route.shortBadge} synced · Equity ${Formatters.formatUsd(snapshot.totalEquityUsd)} · Available Budget ${Formatters.formatUsd(snapshot.availableCashUsd)}"
                                    } else {
                                        snapshot.statusMessage
                                    }
                                } else {
                                    st.statusBanner
                                }
                            )
                        }
                    }
                },
                onFailure = { err ->
                    val errText = err.message?.take(160) ?: "Unable to sync live ${route.shortBadge} balance"
                    _tradeState.update { st ->
                        st.copy(
                            liveAccountSnapshot = LiveAccountSnapshot(
                                route = route,
                                isConfigured = true,
                                isSynced = false,
                                statusMessage = errText
                            ),
                            isSyncingLiveBalance = false,
                            liveBalanceError = errText,
                            statusBanner = if (!silent && st.executionMode == ExecutionMode.LIVE) errText else st.statusBanner
                        )
                    }
                }
            )
        }
    }

    private fun buildSpotPriceMap(): Map<String, Double> {
        val map = mutableMapOf<String, Double>()
        (_marketsState.value.tickersState as? UiState.Success)?.data?.forEach { ticker ->
            if (ticker.priceUsd > 0.0) {
                map[ticker.symbol.uppercase()] = ticker.priceUsd
            }
        }
        _marketsState.value.priceSummaryRows.forEach { row ->
            if (row.priceUsd > 0.0) {
                map.putIfAbsent(row.symbol.uppercase(), row.priceUsd)
            }
        }
        _tradeState.value.adaptiveOpportunities.forEach { opp ->
            if (opp.priceUsd > 0.0) {
                map.putIfAbsent(opp.symbol.uppercase(), opp.priceUsd)
            }
        }
        _tradeState.value.liveAccountSnapshot?.holdings?.forEach { lh ->
            if (lh.priceUsd > 0.0) {
                map.putIfAbsent(lh.symbol.uppercase(), lh.priceUsd)
            }
        }
        // Preserve recent fill prices as valuation floor so newly purchased coins never value at $0
        AutopilotConfigStore.loadEntryPrices(getApplication<Application>().applicationContext)
            .forEach { (sym, entryPx) ->
                if (entryPx > 0.0) {
                    map.putIfAbsent(sym.uppercase(), entryPx)
                }
            }
        return map
    }

    /**
     * Computes live equity for drawdown checks, filling in any momentarily unpriced holding
     * from live/entry prices and flagging if any holding still lacks a valid USD price.
     */
    private fun effectiveLiveEquityForDrawdown(
        snap: LiveAccountSnapshot?,
        fallbackEquity: Double,
        extraPrices: Map<String, Double>,
        entryPrices: Map<String, Double>
    ): Pair<Double, Boolean> {
        if (snap == null) return fallbackEquity to false
        var addedMissingUsd = 0.0
        var hasStillUnpriced = false
        snap.holdings.forEach { lh ->
            if (lh.quantity > 1e-8 && lh.priceUsd <= 0.0) {
                val sym = lh.symbol.uppercase()
                val recoveredPx = extraPrices[sym]?.takeIf { it > 0.0 }
                    ?: entryPrices[sym]?.takeIf { it > 0.0 }
                    ?: currentPriceFor(sym)?.takeIf { it > 0.0 }
                    ?: 0.0
                if (recoveredPx > 0.0) {
                    addedMissingUsd += lh.quantity * recoveredPx
                } else {
                    hasStillUnpriced = true
                }
            }
        }
        val baseEq = snap.totalEquityUsd.takeIf { it > 0.0 } ?: fallbackEquity
        // Only add recovered holding value if TradeBalance hadn't already lifted totalEquityUsd above cash+priced
        val pricedSum = snap.availableCashUsd + snap.holdings.sumOf { it.valueUsd }
        val effectiveEq = if (addedMissingUsd > 0.0 && baseEq <= pricedSum + 1.0) {
            baseEq + addedMissingUsd
        } else {
            baseEq
        }
        return effectiveEq to hasStillUnpriced
    }

    fun setExecutionMode(mode: ExecutionMode) {
        if (mode == ExecutionMode.LIVE && !com.example.data.remote.ReviewTrading.enabled) return
        if (mode == ExecutionMode.PAPER) stopParallelSession()
        val route = _tradeState.value.liveExecutionRoute
        val creds = _exchangeConfigState.value.credentials
        if (mode == ExecutionMode.LIVE && liveTradingClient.getConnectorStatuses(creds).none { it.route == route && it.supportsLiveAutopilot }) {
            _tradeState.update { it.copy(statusBanner = "Live Autopilot requires configured ${route.shortBadge} trade-only API keys. Verify permissions first.") }
            return
        }
        val ctx = getApplication<Application>().applicationContext
        // Persist permanently so LIVE mode never reverts to PAPER when the app closes or restarts.
        AutopilotConfigStore.saveExecutionMode(ctx, mode)
        val connectors = liveTradingClient.getConnectorStatuses(creds)
        _tradeState.update { st ->
            val routeSnapshot = st.liveAccountSnapshot?.takeIf { it.route == st.liveExecutionRoute }
            st.copy(
                executionMode = mode,
                liveConnectors = connectors,
                liveAccountSnapshot = if (mode == ExecutionMode.LIVE) {
                    routeSnapshot ?: LiveAccountSnapshot(
                        route = st.liveExecutionRoute,
                        isConfigured = connectors.firstOrNull { it.route == st.liveExecutionRoute }?.isConfigured == true,
                        isSynced = false,
                        statusMessage = "Syncing ${st.liveExecutionRoute.shortBadge} live balance..."
                    )
                } else {
                    st.liveAccountSnapshot
                },
                isSyncingLiveBalance = mode == ExecutionMode.LIVE,
                liveBalanceError = if (mode == ExecutionMode.LIVE) null else st.liveBalanceError,
                statusBanner = if (mode == ExecutionMode.LIVE) {
                    "LIVE MODE LOCKED ON · Syncing ${st.liveExecutionRoute.shortBadge} portfolio & trading budget..."
                } else {
                    "Switched back to Paper Mode · Paper Equity ${Formatters.formatUsd(_vaultState.value.totalPortfolioEquityUsd)}"
                }
            )
        }
        if (mode == ExecutionMode.LIVE) {
            refreshLiveAccountBalance(silent = false)
        }
        // Keep active background Autopilot & Optimizer Scanner synced with the user's mode.
        if (com.example.core.AutopilotForegroundService.isAutopilotArmedPref(ctx) &&
            (_vaultState.value.account.autopilotRunning || com.example.core.AutopilotForegroundService.isRunning.value)) {
            val activeProf = _tradeState.value.portfolioProfiles.firstOrNull { it.id == _tradeState.value.activeProfileId }
            com.example.core.AutopilotForegroundService.start(
                context = ctx,
                executionMode = mode,
                route = _tradeState.value.liveExecutionRoute,
                profileName = activeProf?.name ?: "Balanced Core"
            )
        }
        viewModelScope.launch {
            repository.logMemory(
                eventType = if (mode == ExecutionMode.LIVE) "LIVE_MODE_ARMED" else "PAPER_MODE_RESTORED",
                symbol = _tradeState.value.symbol,
                summary = if (mode == ExecutionMode.LIVE) {
                    "Operator armed persistent LIVE execution via ${_tradeState.value.liveExecutionRoute.label}."
                } else {
                    "Operator manually switched execution desk back to PAPER mode."
                }
            )
        }
    }

    fun selectLiveExecutionRoute(route: LiveExecutionRoute) {
        if (parallelJob?.isCompleted == false) return
        if (!route.supported) return
        val creds = _exchangeConfigState.value.credentials
        if (_tradeState.value.executionMode == ExecutionMode.LIVE && liveTradingClient.getConnectorStatuses(creds).none { it.route == route && it.supportsLiveAutopilot }) {
            _tradeState.update {
                it.copy(statusBanner = "Switch to Paper Mode before changing to ${route.shortBadge}.")
            }
            return
        }
        val ctx = getApplication<Application>().applicationContext
        AutopilotConfigStore.saveLiveExecutionRoute(ctx, route)
        val connectors = liveTradingClient.getConnectorStatuses(creds)
        val isLive = _tradeState.value.executionMode == ExecutionMode.LIVE
        _tradeState.update { st ->
            st.copy(
                liveExecutionRoute = route,
                adaptiveOpportunities = emptyList(), lastExchangeScanMs = 0L,
                liveConnectors = connectors,
                liveAccountSnapshot = if (st.liveAccountSnapshot?.route == route) {
                    st.liveAccountSnapshot
                } else {
                    LiveAccountSnapshot(
                        route = route,
                        isConfigured = connectors.firstOrNull { it.route == route }?.isConfigured == true,
                        isSynced = false,
                        statusMessage = when {
                            isLive -> "Syncing ${route.shortBadge} live balance..."
                            route == LiveExecutionRoute.COINBASE_DIRECT || route == LiveExecutionRoute.NDAX_DIRECT ->
                                "Refresh to read ${route.shortBadge} account balances."
                            else -> "Ready to sync on Live switch"
                        }
                    )
                },
                isSyncingLiveBalance = isLive,
                liveBalanceError = null,
                statusBanner = if (isLive) {
                    "Live route switched to ${route.shortBadge} · Syncing live balance..."
                } else {
                    "Live route selected: ${route.label}"
                }
            )
        }
        if (isLive || liveTradingClient.isReadOnlyRoute(route, creds) || route == LiveExecutionRoute.NDAX_DIRECT) {
            refreshLiveAccountBalance(silent = false)
        }
        if (com.example.core.AutopilotForegroundService.isAutopilotArmedPref(ctx) &&
            (_vaultState.value.account.autopilotRunning || com.example.core.AutopilotForegroundService.isRunning.value)) {
            val activeProf = _tradeState.value.portfolioProfiles.firstOrNull { it.id == _tradeState.value.activeProfileId }
            com.example.core.AutopilotForegroundService.start(
                context = ctx,
                executionMode = _tradeState.value.executionMode,
                route = route,
                profileName = activeProf?.name ?: "Balanced Core"
            )
        }
    }

    fun submitPaperOrder(isBuy: Boolean, notionalUsd: Double) {
        viewModelScope.launch {
            val owner = "submitPaperOrder"
            if (!AutopilotConfigStore.tryAcquireCycleLock(owner)) {
                _tradeState.update { it.copy(statusBanner = "Order cycle busy. No order submitted.") }
                return@launch
            }
            try {
            val state = _tradeState.value
            val price = currentPriceFor(state.symbol)
                ?: (if (state.executionMode == ExecutionMode.PAPER) cachedCandles.lastOrNull()?.close else null)
                ?: 0.0

            if (state.isSubmittingLiveOrder || _labsState.value.rebalanceInProgress) {
                _tradeState.update { it.copy(statusBanner = "Another order cycle is running. No order sent.") }
                return@launch
            }
            if (state.executionMode == ExecutionMode.LIVE) {
                val acct = _vaultState.value.account
                val profile = RiskProfile.entries.firstOrNull { it.label == acct.riskProfile } ?: RiskProfile.MEDIUM
                if (!RiskProfile.isUnlimited(profile.maxOrderUsd) && notionalUsd > profile.maxOrderUsd) {
                    _tradeState.update {
                        it.copy(
                            statusBanner = "LIVE SAFETY BLOCK: Order $${"%.2f".format(notionalUsd)} exceeds ${profile.label} risk cap ($${profile.maxOrderUsd.toInt()})."
                        )
                    }
                    return@launch
                }
                _tradeState.update {
                    it.copy(
                        isSubmittingLiveOrder = true,
                        statusBanner = "Dispatching LIVE ${if (isBuy) "BUY" else "SELL"} ${state.symbol} via ${state.liveExecutionRoute.shortBadge}..."
                    )
                }
                val creds = credentialStore.getCredentials()
                val latest = _tradeState.value
                if (latest.executionMode != ExecutionMode.LIVE || latest.liveExecutionRoute != state.liveExecutionRoute ||
                    latest.symbol != state.symbol) {
                    _tradeState.update { it.copy(isSubmittingLiveOrder = false, statusBanner = "Order context changed. No order sent.") }
                    return@launch
                }
                val liveRes = liveTradingClient.executeLiveOrder(
                    route = state.liveExecutionRoute,
                    connectedExchange = state.connectedExchange,
                    symbol = state.symbol,
                    isBuy = isBuy,
                    notionalUsd = notionalUsd,
                    priceUsd = price,
                    strategyId = "manual_${state.strategy.id}",
                    stored = creds
                )
                liveRes.fold(
                    onSuccess = { receipt ->
                        val summary = "LIVE ${receipt.side} ${receipt.symbol} ($${"%.2f".format(receipt.notionalUsd)}) via ${receipt.route.shortBadge} · ID: ${receipt.exchangeOrderId} · ${receipt.statusText}"
                        repository.logMemory("LIVE_ORDER_${receipt.side}", receipt.symbol, summary)
                        _tradeState.update {
                            it.copy(
                                isSubmittingLiveOrder = false,
                                statusBanner = summary,
                                recentLiveReceipts = (listOf(receipt) + it.recentLiveReceipts).take(12)
                            )
                        }
                        refreshLiveAccountBalance(silent = true)
                    },
                    onFailure = { err ->
                        val errMsg = err.message ?: "Live order rejected"
                        repository.logMemory("LIVE_ORDER_ERROR", state.symbol, errMsg)
                        _tradeState.update {
                            it.copy(
                                isSubmittingLiveOrder = false,
                                statusBanner = errMsg
                            )
                        }
                    }
                )
                return@launch
            }

            val res = if (isBuy) {
                repository.executePaperBuy(
                    symbol = state.symbol,
                    notionalUsd = notionalUsd,
                    priceUsd = price,
                    strategyId = "manual_${state.strategy.id}",
                    reason = "Manual paper desk order"
                )
            } else {
                repository.executePaperSell(
                    symbol = state.symbol,
                    notionalUsd = notionalUsd,
                    priceUsd = price,
                    strategyId = "manual_${state.strategy.id}",
                    reason = "Manual paper desk exit"
                )
            }
            _tradeState.update {
                it.copy(statusBanner = res.fold(onSuccess = { msg -> msg }, onFailure = { err -> err.message }))
            }
            } finally {
                AutopilotConfigStore.releaseCycleLock(owner)
            }
        }
    }

    private var cycleGeneration = 0L

    private var parallelJob: kotlinx.coroutines.Job? = null
    private val _parallelResults = MutableStateFlow<Map<SpotVenue,SpotResult>>(emptyMap())
    internal val parallelResults = _parallelResults.asStateFlow()

    // Never called from persisted startup, a credential observer or the Paper Mode switch.
    // The caller must supply reviewed, short-lived permissions and product rules for each account.
    internal fun startVerifiedParallelSession(
        grants: Map<SpotVenue,SpotGrant>, portfolio: String, oms: Int, account: Int,
        products: Map<Int,String>, sessionValid: () -> Boolean
    ) {
        com.example.data.remote.ReviewTrading.requireEnabled()
        check(grants.keys == SpotVenue.values().toSet())
        val ctx = getApplication<Application>().applicationContext
        fun open() = sessionValid() && _tradeState.value.executionMode == ExecutionMode.LIVE &&
            !_vaultState.value.account.autopilotRunning &&
            !com.example.core.AutopilotForegroundService.isRunning.value &&
            !com.example.core.AutopilotForegroundService.isAutopilotArmedPref(ctx)
        check(open() && parallelJob?.isCompleted != false)
        val owner = "parallel_spot_session"
        check(AutopilotConfigStore.tryAcquireCycleLock(owner))
        _parallelResults.value = emptyMap()
        val task = viewModelScope.launch(start = kotlinx.coroutines.CoroutineStart.LAZY) {
            try {
                _tradeState.update { it.copy(statusBanner = "Live multi-exchange session. Check each venue independently.") }
                ParallelAutopilot(ctx,credentialStore,apiClient,::open).run(
                    grants.toMap(),portfolio,oms,account,products.toMap()
                ) { venue,result ->
                    _parallelResults.update { it + (venue to result) }
                    _tradeState.update { st -> st.copy(statusBanner = _parallelResults.value.entries
                        .joinToString(" · ") { it.key.name + " " + it.value.name }) }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _tradeState.update { it.copy(statusBanner = "Session stopped. Verify exchange orders before restarting.") }
            }
        }
        parallelJob = task
        task.invokeOnCompletion { AutopilotConfigStore.releaseCycleLock(owner) }
        task.start()
    }

    internal fun stopParallelSession() {
        parallelJob?.cancel()
    }

    fun toggleAutopilot(enabled: Boolean) {
        if (!enabled) stopParallelSession()
        if (enabled && parallelJob?.isCompleted == false) return
        if (!enabled) cycleGeneration++
        viewModelScope.launch {
            val ctx = getApplication<Application>().applicationContext
            val modeLabel = if (_tradeState.value.executionMode == ExecutionMode.LIVE) {
                "LIVE mode (${_tradeState.value.liveExecutionRoute.shortBadge})"
            } else {
                "paper mode"
            }
            repository.updateAccountConfig(autopilotRunning = enabled)
            com.example.core.AutopilotForegroundService.setAutopilotArmedPref(ctx, enabled)
            repository.logMemory(
                eventType = if (enabled) "AUTOPILOT_START" else "AUTOPILOT_PAUSE",
                symbol = _tradeState.value.symbol,
                summary = if (enabled) {
                    "Adaptive Autopilot & Optimizer Scanner armed in $modeLabel — background monitoring depends on Android runtime limits."
                } else {
                    "Adaptive Autopilot & Optimizer Scanner paused by operator."
                }
            )
            if (enabled) {
                // Always keep Background Autopilot & Optimizer Scanner running across app close until manually stopped.
                com.example.core.AutopilotForegroundService.setBackgroundEnabledPref(ctx, true)
                val activeProf = _tradeState.value.portfolioProfiles.firstOrNull { it.id == _tradeState.value.activeProfileId }
                com.example.core.AutopilotForegroundService.start(
                    context = ctx,
                    executionMode = _tradeState.value.executionMode,
                    route = _tradeState.value.liveExecutionRoute,
                    profileName = activeProf?.name ?: "Balanced Core"
                )
                _tradeState.update {
                    it.copy(
                        backgroundAutopilotEnabled = com.example.core.AutopilotForegroundService.isBackgroundEnabledPref(ctx),
                        statusBanner = "Adaptive Autopilot & Optimizer ARMED in $modeLabel — check background monitoring status."
                    )
                }
                // Trigger immediately instead of waiting 60s for the background ticker
                runAutopilotCycle(forceFreshScan = true, bypassArmedCheck = true)
            } else {
                com.example.core.AutopilotForegroundService.stop(ctx)
                _tradeState.update {
                    it.copy(
                        statusBanner = "Adaptive Autopilot paused manually.",
                        autopilotTelemetry = it.autopilotTelemetry.copy(
                            lastActionSummary = "Paused manually by operator — existing positions retain manual control."
                        )
                    )
                }
            }
        }
    }

    fun setBackgroundAutopilotEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val ctx = getApplication<Application>().applicationContext
            com.example.core.AutopilotForegroundService.setBackgroundEnabledPref(ctx, enabled)
            _tradeState.update { it.copy(backgroundAutopilotEnabled = enabled) }
            if (enabled) {
                if (!_vaultState.value.account.autopilotRunning) {
                    repository.updateAccountConfig(autopilotRunning = true)
                }
                val activeProf = _tradeState.value.portfolioProfiles.firstOrNull { it.id == _tradeState.value.activeProfileId }
                com.example.core.AutopilotForegroundService.start(
                    context = ctx,
                    executionMode = _tradeState.value.executionMode,
                    route = _tradeState.value.liveExecutionRoute,
                    profileName = activeProf?.name ?: "Balanced Core"
                )
                repository.logMemory(
                    "BG_AUTOPILOT_ON",
                    _tradeState.value.symbol,
                    "Requested background monitoring. Android may limit runtime."
                )
                _tradeState.update {
                    it.copy(statusBanner = "Background monitoring requested. Check service status and open orders.")
                }
            } else {
                com.example.core.AutopilotForegroundService.stop(ctx)
                repository.logMemory(
                    "BG_AUTOPILOT_OFF",
                    _tradeState.value.symbol,
                    "Disabled Background Autopilot foreground service."
                )
                _tradeState.update {
                    it.copy(statusBanner = "Background Autopilot stopped (in-app Autopilot remains available).")
                }
            }
        }
    }

    fun submitAdvancedOrder(
        isBuy: Boolean,
        orderType: com.example.domain.engine.OrderTicketType,
        notionalUsd: Double,
        limitPriceUsd: Double,
        stopPriceUsd: Double
    ) {
        if (orderType == com.example.domain.engine.OrderTicketType.MARKET) {
            submitPaperOrder(isBuy, notionalUsd)
            return
        }
        viewModelScope.launch {
            val owner = "submitAdvancedOrder"
            if (!AutopilotConfigStore.tryAcquireCycleLock(owner)) {
                _tradeState.update { it.copy(statusBanner = "Order cycle busy. No order submitted.") }
                return@launch
            }
            try {
            val state = _tradeState.value
            val sym = state.symbol.trim().uppercase()
            val marketPx = currentPriceFor(sym)
                ?: (if (state.executionMode == ExecutionMode.PAPER) cachedCandles.lastOrNull()?.close else null)
                ?: 0.0
            if (!notionalUsd.isFinite() || notionalUsd < 10.0) {
                _tradeState.update { it.copy(statusBanner = "Minimum order notional is $10.00.") }
                return@launch
            }
            if (!limitPriceUsd.isFinite() || !stopPriceUsd.isFinite() || limitPriceUsd <= 0.0) {
                _tradeState.update { it.copy(statusBanner = "Enter a valid Limit price above $0.") }
                return@launch
            }
            val effectiveStop = when (orderType) {
                com.example.domain.engine.OrderTicketType.STOP_LIMIT,
                com.example.domain.engine.OrderTicketType.TAKE_PROFIT -> if (stopPriceUsd > 0.0) stopPriceUsd else limitPriceUsd
                else -> 0.0
            }

            if (state.isSubmittingLiveOrder || _labsState.value.rebalanceInProgress) {
                _tradeState.update { it.copy(statusBanner = "Another order cycle is running. No order sent.") }
                return@launch
            }
            if (state.executionMode == ExecutionMode.LIVE) {
                val acct = _vaultState.value.account
                val profile = RiskProfile.entries.firstOrNull { it.label == acct.riskProfile } ?: RiskProfile.MEDIUM
                if (!RiskProfile.isUnlimited(profile.maxOrderUsd) && notionalUsd > profile.maxOrderUsd) {
                    _tradeState.update {
                        it.copy(statusBanner = "LIVE SAFETY BLOCK: ${orderType.label} order $${"%.2f".format(notionalUsd)} exceeds ${profile.label} cap ($${profile.maxOrderUsd.toInt()}).")
                    }
                    return@launch
                }
                if (state.liveExecutionRoute != LiveExecutionRoute.KRAKEN_DIRECT) {
                    _tradeState.update {
                        it.copy(statusBanner = "Switch Live Route to Kraken Pro for native ${orderType.label} orders.")
                    }
                    return@launch
                }
                _tradeState.update {
                    it.copy(
                        isSubmittingLiveOrder = true,
                        statusBanner = "Submitting LIVE Kraken ${orderType.label} ${if (isBuy) "BUY" else "SELL"} $sym..."
                    )
                }
                val creds = credentialStore.getCredentials()
                val latest = _tradeState.value
                if (latest.executionMode != ExecutionMode.LIVE || latest.liveExecutionRoute != state.liveExecutionRoute ||
                    latest.symbol != state.symbol) {
                    _tradeState.update { it.copy(isSubmittingLiveOrder = false, statusBanner = "Order context changed. No order sent.") }
                    return@launch
                }
                val res = liveTradingClient.executeKrakenAdvancedOrder(
                    symbol = sym,
                    isBuy = isBuy,
                    orderType = orderType,
                    notionalUsd = notionalUsd,
                    marketPriceUsd = marketPx,
                    limitPriceUsd = limitPriceUsd,
                    stopPriceUsd = effectiveStop,
                    stored = creds
                )
                res.fold(
                    onSuccess = { receipt ->
                        val summary = "LIVE ${orderType.label} ${receipt.side} ${receipt.symbol} ($${"%.2f".format(receipt.notionalUsd)}) · ID: ${receipt.exchangeOrderId} · ${receipt.statusText}"
                        repository.logMemory("LIVE_${orderType.name}_${receipt.side}", sym, summary)
                        _tradeState.update {
                            it.copy(
                                isSubmittingLiveOrder = false,
                                statusBanner = summary,
                                recentLiveReceipts = (listOf(receipt) + it.recentLiveReceipts).take(12)
                            )
                        }
                        refreshOpenOrders()
                        refreshLiveAccountBalance(silent = true)
                    },
                    onFailure = { err ->
                        val errMsg = err.message ?: "Live ${orderType.label} order rejected"
                        repository.logMemory("LIVE_ORDER_ERROR", sym, errMsg)
                        _tradeState.update { it.copy(isSubmittingLiveOrder = false, statusBanner = errMsg) }
                    }
                )
                return@launch
            }

            // Paper resting Limit / Stop-Limit / Take-Profit order
            val ctx = getApplication<Application>().applicationContext
            val qty = notionalUsd / limitPriceUsd
            val newOrder = com.example.domain.engine.OpenOrderItem(
                id = "PO-${java.util.UUID.randomUUID().toString().take(8).uppercase()}",
                symbol = sym,
                pairLabel = "$sym/USD",
                isBuy = isBuy,
                orderType = orderType,
                notionalUsd = notionalUsd,
                quantity = qty,
                limitPriceUsd = limitPriceUsd,
                stopPriceUsd = effectiveStop,
                status = "OPEN",
                isLive = false,
                exchangeName = "Paper"
            )
            val existingPaper = com.example.domain.engine.PaperOpenOrderStore.loadOrders(ctx)
            val updatedPaper = listOf(newOrder) + existingPaper
            com.example.domain.engine.PaperOpenOrderStore.saveOrders(ctx, updatedPaper)
            val liveOrders = _tradeState.value.openOrders.filter { it.isLive }
            _tradeState.update {
                it.copy(
                    openOrders = liveOrders + updatedPaper,
                    statusBanner = "Placed Paper ${orderType.label} ${if (isBuy) "BUY" else "SELL"} $sym ($${"%.2f".format(notionalUsd)}) @ ${Formatters.formatUsd(limitPriceUsd)}"
                )
            }
            repository.logMemory(
                "PAPER_${orderType.name}_OPEN",
                sym,
                "Resting Paper ${orderType.label} ${if (isBuy) "BUY" else "SELL"} $sym @ ${Formatters.formatUsd(limitPriceUsd)}"
            )
            val currentTickers = (_marketsState.value.tickersState as? UiState.Success)?.data.orEmpty()
            evaluatePaperOpenOrdersSilently(currentTickers)
            } finally {
                AutopilotConfigStore.releaseCycleLock(owner)
            }
        }
    }

    fun refreshOpenOrders() {
        viewModelScope.launch {
            val ctx = getApplication<Application>().applicationContext
            _tradeState.update { it.copy(isLoadingOpenOrders = true) }
            val paperOrders = com.example.domain.engine.PaperOpenOrderStore.loadOrders(ctx)
            val creds = credentialStore.getCredentials()
            val liveOrders = if (creds.hasKraken || _tradeState.value.executionMode == ExecutionMode.LIVE) {
                liveTradingClient.fetchKrakenOpenOrders(creds).getOrDefault(emptyList())
            } else {
                emptyList()
            }
            _tradeState.update {
                it.copy(
                    openOrders = (liveOrders + paperOrders).sortedByDescending { o -> o.createdAtMs },
                    isLoadingOpenOrders = false
                )
            }
        }
    }

    fun cancelOpenOrder(order: com.example.domain.engine.OpenOrderItem) {
        viewModelScope.launch {
            val ctx = getApplication<Application>().applicationContext
            if (order.isLive) {
                _tradeState.update { it.copy(isLoadingOpenOrders = true, statusBanner = "Cancelling Kraken order ${order.id}...") }
                val creds = credentialStore.getCredentials()
                val res = liveTradingClient.cancelKrakenOrder(order.id, creds)
                res.fold(
                    onSuccess = { msg ->
                        repository.logMemory("KRAKEN_CANCEL_ORDER", order.symbol, msg)
                        _tradeState.update { st ->
                            st.copy(
                                isLoadingOpenOrders = false,
                                openOrders = st.openOrders.filterNot { it.id == order.id },
                                statusBanner = msg
                            )
                        }
                        refreshLiveAccountBalance(silent = true)
                    },
                    onFailure = { err ->
                        _tradeState.update {
                            it.copy(
                                isLoadingOpenOrders = false,
                                statusBanner = err.message ?: "Cancel failed"
                            )
                        }
                    }
                )
            } else {
                val updatedPaper = com.example.domain.engine.PaperOpenOrderStore.loadOrders(ctx).filterNot { it.id == order.id }
                com.example.domain.engine.PaperOpenOrderStore.saveOrders(ctx, updatedPaper)
                _tradeState.update { st ->
                    st.copy(
                        openOrders = st.openOrders.filterNot { it.id == order.id },
                        statusBanner = "Cancelled Paper ${order.orderType.label} ${order.symbol} order (${order.id})."
                    )
                }
            }
        }
    }

    private fun evaluatePaperOpenOrdersSilently(tickers: List<MarketTicker>) {
        viewModelScope.launch {
            if (_tradeState.value.executionMode != ExecutionMode.PAPER) return@launch
            val owner = "paper_resting"
            if (!AutopilotConfigStore.tryAcquireCycleLock(owner)) return@launch
            try {
            val ctx = getApplication<Application>().applicationContext
            val paperOrders = com.example.domain.engine.PaperOpenOrderStore.loadOrders(ctx)
            if (paperOrders.isEmpty()) return@launch

            val priceMap = LinkedHashMap<String, Double>()
            _labsState.value.screenerTickers.filter { it.priceUsd > 0.0 }.forEach { priceMap[it.symbol.uppercase()] = it.priceUsd }
            tickers.filter { it.priceUsd > 0.0 }.forEach { priceMap[it.symbol.uppercase()] = it.priceUsd }

            val remaining = mutableListOf<com.example.domain.engine.OpenOrderItem>()
            var filledCount = 0
            var lastFilledMsg: String? = null

            var triggered = false
            for (original in paperOrders) {
                val livePx = priceMap[original.symbol.uppercase()] ?: 0.0
                val ord = com.example.domain.engine.OpenOrdersEngine.updateTrigger(original, livePx)
                if (ord != original) triggered = true
                if (livePx > 0.0 && com.example.domain.engine.OpenOrdersEngine.shouldPaperOrderTrigger(ord, livePx)) {
                    val res = if (ord.isBuy) {
                        repository.executePaperBuy(
                            symbol = ord.symbol,
                            notionalUsd = ord.notionalUsd,
                            priceUsd = livePx,
                            strategyId = "${ord.orderType.name.lowercase()}_order",
                            reason = "Filled Paper ${ord.orderType.label} BUY @ ${Formatters.formatUsd(livePx)}"
                        )
                    } else {
                        repository.executePaperSell(
                            symbol = ord.symbol,
                            notionalUsd = ord.notionalUsd,
                            priceUsd = livePx,
                            strategyId = "${ord.orderType.name.lowercase()}_order",
                            reason = "Filled Paper ${ord.orderType.label} SELL @ ${Formatters.formatUsd(livePx)}"
                        )
                    }
                    if (res.isSuccess) {
                        filledCount++
                        lastFilledMsg = "Filled ${ord.orderType.label} ${if (ord.isBuy) "BUY" else "SELL"} ${ord.symbol} @ ${Formatters.formatUsd(livePx)}"
                    } else {
                        remaining += ord
                    }
                } else {
                    remaining += ord
                }
            }

            if (triggered || filledCount > 0) {
                com.example.domain.engine.PaperOpenOrderStore.saveOrders(ctx, remaining)
                val liveOnly = _tradeState.value.openOrders.filter { it.isLive }
                _tradeState.update {
                    it.copy(
                        openOrders = (liveOnly + remaining).sortedByDescending { o -> o.createdAtMs },
                        statusBanner = lastFilledMsg ?: it.statusBanner
                    )
                }
                refreshAutopilotTelemetrySnapshot()
            }
            } finally {
                AutopilotConfigStore.releaseCycleLock(owner)
            }
        }
    }

    fun selectPortfolioProfile(profileId: String) {
        viewModelScope.launch {
            val ctx = getApplication<Application>().applicationContext
            val profile = _tradeState.value.portfolioProfiles.firstOrNull { it.id == profileId } ?: return@launch
            com.example.domain.engine.PortfolioProfileStore.saveActiveProfileId(ctx, profile.id)
            AutopilotConfigStore.saveConfig(ctx, profile.autopilotConfig)
            RebalancerTargetStore.saveTargets(ctx, profile.rebalanceTargets)

            repository.updateAccountConfig(
                riskProfile = profile.riskProfile,
                maxDrawdownPct = profile.maxDrawdownPct,
                htfConfirmation = profile.htfConfirmation
            )
            repository.logMemory(
                "PROFILE_SWITCH",
                profile.name,
                "Switched to sub-portfolio '${profile.name}' (Budget $${profile.budgetUsd.toInt()}, ${profile.riskProfile.label} risk, DD ${profile.maxDrawdownPct}%, TSL -${profile.autopilotConfig.trailingStopPct}%)."
            )
            _tradeState.update {
                it.copy(
                    activeProfileId = profile.id,
                    autopilotConfig = profile.autopilotConfig,
                    statusBanner = "Active Profile: ${profile.name} (${profile.riskProfile.label} risk · Max DD ${profile.maxDrawdownPct}% · ${profile.rebalanceTargets.size} target weights applied)"
                )
            }
            _labsState.update {
                it.copy(
                    rebalanceTargets = profile.rebalanceTargets,
                    rebalanceStatusMessage = "Loaded ${profile.name} target allocation weights."
                )
            }
            refreshAutopilotTelemetrySnapshot()
        }
    }

    fun createCustomPortfolioProfile(
        name: String,
        budgetUsd: Double,
        riskProfile: RiskProfile,
        maxDrawdownPct: Double
    ) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        val ctx = getApplication<Application>().applicationContext
        val newId = "custom_${System.currentTimeMillis()}"
        val created = com.example.domain.engine.PortfolioProfile(
            id = newId,
            name = cleanName,
            tagline = "Custom · $${budgetUsd.toInt()} · ${riskProfile.label} risk · DD ${"%.1f".format(maxDrawdownPct)}%",
            budgetUsd = budgetUsd.coerceAtLeast(100.0),
            riskProfile = riskProfile,
            maxDrawdownPct = maxDrawdownPct.coerceIn(1.0, 30.0),
            htfConfirmation = _vaultState.value.account.htfConfirmation,
            autopilotConfig = _tradeState.value.autopilotConfig,
            rebalanceTargets = _labsState.value.rebalanceTargets,
            isBuiltIn = false
        )
        val updated = _tradeState.value.portfolioProfiles + created
        com.example.domain.engine.PortfolioProfileStore.saveProfiles(ctx, updated)
        _tradeState.update { it.copy(portfolioProfiles = updated) }
        selectPortfolioProfile(newId)
    }

    fun deleteCustomPortfolioProfile(profileId: String) {
        val ctx = getApplication<Application>().applicationContext
        val target = _tradeState.value.portfolioProfiles.firstOrNull { it.id == profileId } ?: return
        if (target.isBuiltIn) return
        val remaining = _tradeState.value.portfolioProfiles.filterNot { it.id == profileId }
        com.example.domain.engine.PortfolioProfileStore.saveProfiles(ctx, remaining)
        _tradeState.update { it.copy(portfolioProfiles = remaining) }
        if (_tradeState.value.activeProfileId == profileId) {
            selectPortfolioProfile("balanced_core")
        }
    }

    fun updateAutopilotConfig(config: AutopilotAdvancedConfig) {
        val ctx = getApplication<Application>().applicationContext
        AutopilotConfigStore.saveConfig(ctx, config)
        _tradeState.update {
            it.copy(
                autopilotConfig = config,
                statusBanner = "Saved Autopilot v2 tuning: TSL -${"%.1f".format(config.trailingStopPct)}% · SL -${"%.1f".format(config.hardStopLossPct)}% · TP +${"%.0f".format(config.takeProfitPct)}% · Max ${config.maxConcurrentCoins} coins."
            )
        }
        refreshAutopilotTelemetrySnapshot()
    }

    fun triggerAutopilotCycleNow() {
        runAutopilotCycle(forceFreshScan = true, bypassArmedCheck = true)
    }

    fun executeAdaptiveOpportunityNow(opp: AdaptiveOpportunity) {
        viewModelScope.launch {
            if (opp.signalAction == SignalAction.HOLD) {
                _tradeState.update { it.copy(statusBanner = "HOLD signal. No order submitted.") }
                return@launch
            }
            val owner = "single_adaptive_order"
            if (!AutopilotConfigStore.tryAcquireCycleLock(owner)) {
                _tradeState.update { it.copy(statusBanner = "Autopilot busy. No order submitted.") }
                return@launch
            }
            try {
                val tradeSnap = _tradeState.value
                if (tradeSnap.isScanningExchange || tradeSnap.adaptiveOpportunities.none { it === opp } ||
                    !com.example.domain.engine.ExecutionChecks.currentScan(tradeSnap.lastExchangeScanMs, System.currentTimeMillis())) {
                    _tradeState.update { it.copy(statusBanner = "Run a fresh scan before placing an optimizer order.") }
                    return@launch
                }
                val acct = _vaultState.value.account
                val profile = RiskProfile.entries.firstOrNull { it.label == acct.riskProfile } ?: RiskProfile.MEDIUM
                val isLive = tradeSnap.executionMode == ExecutionMode.LIVE
                val fiat = tradeSnap.baseCurrency
                val fx = tradeSnap.usdToCadRate
                val price = opp.priceUsd.takeIf { it > 0.0 } ?: currentPriceFor(opp.symbol) ?: 0.0
                if (price <= 0.0) {
                    _tradeState.update { it.copy(statusBanner = "No live price available for ${opp.symbol}.") }
                    return@launch
                }
                val isSell = opp.signalAction == SignalAction.SELL
                val orderUsd = if (isSell) {
                    val qty = activeHeldQtyMap(tradeSnap)[opp.symbol.uppercase()] ?: 0.0
                    (qty * price).coerceAtLeast(0.0)
                } else {
                    val cash = if (isLive) tradeSnap.liveAvailableCashUsd else acct.usdBalance
                    val proposed = minOf(profile.maxOrderUsd, cash)
                    if (isLive) {
                        val book = tradeSnap.liveAccountSnapshot
                        val held = book?.holdings.orEmpty().count { it.valueUsd >= 10.0 }
                        com.example.domain.engine.EntryBudget.limit(proposed, cash, book?.totalEquityUsd ?: 0.0,
                            tradeSnap.autopilotConfig.maxConcurrentCoins, held)
                    } else proposed
                }
                if (orderUsd < 10.0) {
                    _tradeState.update {
                        it.copy(
                            statusBanner = if (isSell) {
                                "No ${opp.symbol} holding >= $10 to sell."
                            } else {
                                "Check available funds, reserve and position slots for ${opp.symbol} buy."
                            }
                        )
                    }
                    return@launch
                }
                if (isLive) {
                    if (!ExecutionChecks.venue(tradeSnap.liveExecutionRoute).shortLabel.equals(opp.exchangeName, true)) {
                        _tradeState.update { it.copy(statusBanner = "Scan the selected live exchange before sending an order.") }
                        return@launch
                    }
                    val cap = tradeSnap.autopilotConfig.maxSpreadBps
                    if (!isSell && cap > 0) {
                        // The real-time spread endpoint currently covers Kraken only.
                        val spread = if (tradeSnap.liveExecutionRoute == LiveExecutionRoute.KRAKEN_DIRECT &&
                            opp.exchangeName.equals("Kraken", true)) apiClient.fetchLiveSpreadBps(opp.symbol) else null
                        if (!ExecutionChecks.allowsSpread(cap, spread)) {
                            _tradeState.update { it.copy(statusBanner = "Buy skipped. Spread unavailable or above the configured limit.") }
                            return@launch
                        }
                    }
                    val latest = _tradeState.value
                    val now = System.currentTimeMillis()
                    if (latest.executionMode != ExecutionMode.LIVE || latest.liveExecutionRoute != tradeSnap.liveExecutionRoute ||
                        latest.liveAccountSnapshot !== tradeSnap.liveAccountSnapshot ||
                        !ExecutionChecks.currentBook(latest.liveAccountSnapshot, tradeSnap.liveExecutionRoute, now) ||
                        latest.adaptiveOpportunities.none { it === opp } ||
                        !ExecutionChecks.currentScan(latest.lastExchangeScanMs, now)) {
                        _tradeState.update { it.copy(statusBanner = "Refresh the live balance and scan again before sending an order.") }
                        return@launch
                    }
                }
                // Consume the selection before dispatch, even if the exchange response is lost.
                _tradeState.update { it.copy(lastExchangeScanMs = 0L, adaptiveOpportunities = emptyList()) }
                val msg = placeAutopilotOrder(
                    opp = opp,
                    isBuy = !isSell,
                    orderUsd = orderUsd,
                    tradeSnap = tradeSnap,
                    fiat = fiat,
                    fx = fx,
                    priceUsd = price,
                    customReason = "1-Tap Optimizer Execution (${opp.recommendedStrategy.title}, Score ${opp.profitScore.toInt()})"
                )
                val ctx = getApplication<Application>().applicationContext
                val peaks = AutopilotConfigStore.loadPeakPrices(ctx)
                val tpTrimmed = AutopilotConfigStore.loadTpTrimmedSymbols(ctx)
                if (!isSell && (msg.startsWith("Adaptive BUY") || msg.startsWith("LIVE Adaptive BUY"))) {
                    peaks[opp.symbol.uppercase()] = price
                    tpTrimmed.remove(opp.symbol.uppercase())
                    AutopilotConfigStore.savePeakPrices(ctx, peaks)
                    AutopilotConfigStore.saveTpTrimmedSymbols(ctx, tpTrimmed)
                    postAutopilotFillNotification("Autopilot BUY ${opp.symbol}", msg)
                } else if (isSell && (msg.startsWith("Adaptive SELL") || msg.startsWith("LIVE Adaptive SELL"))) {
                    peaks.remove(opp.symbol.uppercase())
                    tpTrimmed.remove(opp.symbol.uppercase())
                    AutopilotConfigStore.savePeakPrices(ctx, peaks)
                    AutopilotConfigStore.saveTpTrimmedSymbols(ctx, tpTrimmed)
                    postAutopilotFillNotification("Autopilot SELL ${opp.symbol}", msg)
                }
                if (isLive) refreshLiveAccountBalance(silent = true)
                _tradeState.update { it.copy(statusBanner = msg) }
                refreshAutopilotTelemetrySnapshot()
                syncHomeScreenWidgets((_marketsState.value.tickersState as? UiState.Success)?.data.orEmpty())
            } finally {
                AutopilotConfigStore.releaseCycleLock(owner)
            }
        }
    }

    fun closeAutopilotPositionNow(symbol: String) {
        val clean = symbol.trim().uppercase()
        viewModelScope.launch {
            val owner = "closeAutopilotPositionNow"
            if (!AutopilotConfigStore.tryAcquireCycleLock(owner)) {
                _tradeState.update { it.copy(statusBanner = "Order cycle busy. No order submitted.") }
                return@launch
            }
            try {
            val tradeSnap = _tradeState.value
            val isLive = tradeSnap.executionMode == ExecutionMode.LIVE
            val qty = activeHeldQtyMap(tradeSnap)[clean] ?: 0.0
            val price = currentPriceFor(clean)
                ?: apiClient.fetchKrakenLiveTicker(clean).getOrNull()?.priceUsd
                ?: (if (isLive) null else _vaultState.value.holdings.firstOrNull { it.symbol.equals(clean, ignoreCase = true) }?.avgEntryPrice)
                ?: 0.0
            val orderUsd = qty * price
            if (qty <= 0.0 || price <= 0.0 || orderUsd < 1.0) {
                _tradeState.update { it.copy(statusBanner = "No open $clean position to close.") }
                return@launch
            }
            val syntheticOpp = AdaptiveOpportunity(
                symbol = clean,
                exchangeName = tradeSnap.connectedExchange.shortLabel,
                pairLabel = "$clean/USD",
                priceUsd = price,
                change24hPct = 0.0,
                volume24hUsd = 0.0,
                recommendedStrategy = tradeSnap.strategy,
                signalAction = SignalAction.SELL,
                signalConfidence = 1.0,
                backtestReturnPct = 0.0,
                winRatePct = 0.0,
                maxDrawdownPct = 0.0,
                profitScore = 90.0,
                reason = "Manual 1-tap position close"
            )
            val msg = placeAutopilotOrder(
                opp = syntheticOpp,
                isBuy = false,
                orderUsd = orderUsd,
                tradeSnap = tradeSnap,
                fiat = tradeSnap.baseCurrency,
                fx = tradeSnap.usdToCadRate,
                priceUsd = price,
                customReason = "1-Tap Managed Position Close"
            )
            val ctx = getApplication<Application>().applicationContext
            if (msg.startsWith("Adaptive SELL") || msg.startsWith("LIVE Adaptive SELL")) {
                val peaks = AutopilotConfigStore.loadPeakPrices(ctx)
                val tpTrimmed = AutopilotConfigStore.loadTpTrimmedSymbols(ctx)
                val cooldowns = AutopilotConfigStore.loadCooldowns(ctx)
                peaks.remove(clean)
                tpTrimmed.remove(clean)
                cooldowns[clean] = System.currentTimeMillis()
                AutopilotConfigStore.savePeakPrices(ctx, peaks)
                AutopilotConfigStore.saveTpTrimmedSymbols(ctx, tpTrimmed)
                AutopilotConfigStore.saveCooldowns(ctx, cooldowns)
                postAutopilotFillNotification("Closed $clean Position", msg)
            }
            if (isLive) refreshLiveAccountBalance(silent = true)
            _tradeState.update { it.copy(statusBanner = msg) }
            refreshAutopilotTelemetrySnapshot()
            syncHomeScreenWidgets((_marketsState.value.tickersState as? UiState.Success)?.data.orEmpty())
            } finally {
                AutopilotConfigStore.releaseCycleLock(owner)
            }
        }
    }

    fun updateRiskConfig(profile: RiskProfile, stopSchedule: String, maxDrawdownPct: Double, htfConfirm: Boolean) {
        viewModelScope.launch {
            repository.updateAccountConfig(
                riskProfile = profile,
                stopSchedule = stopSchedule,
                maxDrawdownPct = maxDrawdownPct,
                htfConfirmation = htfConfirm
            )
            _tradeState.update { it.copy(statusBanner = "Saved risk profile ${profile.label}, guard ${"%.1f".format(maxDrawdownPct)}% DD.") }
        }
    }

    private fun activeHeldQtyMap(tradeSnap: TradeUiState): Map<String, Double> {
        val isLive = tradeSnap.executionMode == ExecutionMode.LIVE
        val liveSnap = tradeSnap.liveAccountSnapshot?.takeIf { it.isSynced && it.route == tradeSnap.liveExecutionRoute }
        return if (isLive) {
            liveSnap?.holdings.orEmpty().filter { it.quantity > 0.0 }.associate { it.symbol.uppercase() to it.quantity }
        } else {
            _vaultState.value.holdings.filter { it.quantity > 0.0 }.associate { it.symbol.uppercase() to it.quantity }
        }
    }

    private fun refreshAutopilotTelemetrySnapshot(
        extraPrices: Map<String, Double> = emptyMap(),
        lastSummaryOverride: String? = null,
        incrementCycle: Boolean = false,
        protectionExitsAdded: Int = 0,
        rotationSwapsAdded: Int = 0
    ) {
        val ctx = getApplication<Application>().applicationContext
        val tradeSnap = _tradeState.value
        val cfg = tradeSnap.autopilotConfig
        val peaks = AutopilotConfigStore.loadPeakPrices(ctx)
        val entryPrices = AutopilotConfigStore.loadEntryPrices(ctx)
        val tpTrimmed = AutopilotConfigStore.loadTpTrimmedSymbols(ctx)
        val isLive = tradeSnap.executionMode == ExecutionMode.LIVE
        val liveSnap = tradeSnap.liveAccountSnapshot?.takeIf { it.isSynced && it.route == tradeSnap.liveExecutionRoute }
        val positions = mutableListOf<AutopilotManagedPosition>()
        var peaksChanged = false
        var entriesChanged = false

        if (isLive && liveSnap != null) {
            liveSnap.holdings.filter { it.quantity > 0.0 }.forEach { lh ->
                val sym = lh.symbol.uppercase()
                val px = extraPrices[sym] ?: currentPriceFor(sym) ?: lh.priceUsd
                if (px > 0.0 && lh.quantity * px >= 5.0) {
                    val fromLog = estimateLiveAvgEntryFromMemory(sym)
                    val entryPx = entryPrices[sym]?.takeIf { it > 0.0 } ?: fromLog ?: px
                    // Only persist real fill-derived entries, never a mark-price guess.
                    if (entryPrices[sym] == null && fromLog != null) {
                        entryPrices[sym] = fromLog
                        entriesChanged = true
                    }
                    val prevPeak = peaks[sym] ?: max(entryPx, px)
                    val evaluated = AdaptiveAutopilotEngine.evaluatePositionProtection(
                        symbol = sym,
                        quantity = lh.quantity,
                        avgEntryPrice = entryPx,
                        currentPrice = px,
                        previousPeakPrice = prevPeak,
                        alreadyTpTrimmed = sym in tpTrimmed,
                        config = cfg
                    )
                    if (evaluated.peakPrice > prevPeak) {
                        peaks[sym] = evaluated.peakPrice
                        peaksChanged = true
                    }
                    positions += evaluated
                }
            }
        } else if (!isLive) {
            _vaultState.value.holdings.filter { it.quantity > 0.0 }.forEach { h ->
                val sym = h.symbol.uppercase()
                val px = extraPrices[sym] ?: currentPriceFor(sym) ?: h.avgEntryPrice
                if (px > 0.0 && h.quantity * px >= 5.0) {
                    if (h.avgEntryPrice > 0.0 && entryPrices[sym] != h.avgEntryPrice) {
                        entryPrices[sym] = h.avgEntryPrice
                        entriesChanged = true
                    }
                    val prevPeak = peaks[sym] ?: max(h.avgEntryPrice, px)
                    val evaluated = AdaptiveAutopilotEngine.evaluatePositionProtection(
                        symbol = sym,
                        quantity = h.quantity,
                        avgEntryPrice = h.avgEntryPrice,
                        currentPrice = px,
                        previousPeakPrice = prevPeak,
                        alreadyTpTrimmed = sym in tpTrimmed,
                        config = cfg
                    )
                    if (evaluated.peakPrice > prevPeak) {
                        peaks[sym] = evaluated.peakPrice
                        peaksChanged = true
                    }
                    positions += evaluated
                }
            }
        }
        if (peaksChanged) AutopilotConfigStore.savePeakPrices(ctx, peaks)
        if (entriesChanged) AutopilotConfigStore.saveEntryPrices(ctx, entryPrices)

        val autoLogs = _vaultState.value.tradeLog.filter {
            if (isLive) it.isLiveAutopilotRecord()
            else it.strategyId.startsWith("adaptive_") && !it.isLiveAutopilotRecord()
        }
        val buys = autoLogs.count { it.side.equals("BUY", ignoreCase = true) }
        val sells = autoLogs.count { it.side.equals("SELL", ignoreCase = true) }
        val realized = autoLogs.sumOf { it.pnlUsd }

        val acct = _vaultState.value.account
        val maxDdPct = acct.maxDrawdownPct.coerceAtLeast(1.0)
        var unpricedLiveHolding = false
        val currentDdPct = if (isLive) {
            val (liveEq, hasUnpriced) = effectiveLiveEquityForDrawdown(
                snap = liveSnap,
                fallbackEquity = tradeSnap.liveEquityUsd,
                extraPrices = extraPrices,
                entryPrices = entryPrices
            )
            unpricedLiveHolding = hasUnpriced
            val peak = max(AutopilotConfigStore.loadLivePeakEquityUsd(ctx), liveEq)
            if (!hasUnpriced && peak > 0.0 && liveEq > 0.0) {
                (((peak - liveEq) / peak) * 100.0).coerceAtLeast(0.0)
            } else {
                0.0
            }
        } else {
            _vaultState.value.currentDrawdownPct.coerceAtLeast(0.0)
        }
        val ddLocked = !unpricedLiveHolding && currentDdPct >= maxDdPct
        val entriesHalted = AutopilotConfigStore.isManualEntriesHalted(ctx)

        _tradeState.update { st ->
            val prev = st.autopilotTelemetry
            st.copy(
                autopilotTelemetry = prev.copy(
                    cycleCount = if (incrementCycle) prev.cycleCount + 1 else prev.cycleCount,
                    lastCycleAtMs = if (incrementCycle) System.currentTimeMillis() else prev.lastCycleAtMs,
                    lastActionSummary = lastSummaryOverride ?: prev.lastActionSummary,
                    autopilotBuyCount = buys,
                    autopilotSellCount = sells,
                    autopilotRealizedPnlUsd = realized,
                    realizedPnlAvailable = !isLive,
                    protectionExitsCount = prev.protectionExitsCount + protectionExitsAdded,
                    rotationSwapsCount = prev.rotationSwapsCount + rotationSwapsAdded,
                    managedPositions = positions.sortedByDescending { it.marketValueUsd },
                    drawdownLockActive = ddLocked,
                    manualEntriesHalted = entriesHalted,
                    currentDrawdownPct = currentDdPct,
                    maxDrawdownPct = maxDdPct
                )
            )
        }
    }

    private fun postAutopilotFillNotification(title: String, body: String) {
        val ctx = getApplication<Application>().applicationContext
        com.example.core.AlertNotificationManager.postAlertNotification(
            context = ctx,
            notificationId = ((title + System.currentTimeMillis()).hashCode() and 0x7FFFFFFF).coerceAtLeast(3000),
            title = title,
            body = body
        )
    }

    private var autopilotCycleInFlight = false
    private val autopilotCycleLockOwner = "main_viewmodel_cycle"

    private fun estimateLiveAvgEntryFromMemory(symbol: String): Double? {
        val sym = symbol.uppercase()
        val logs = _vaultState.value.tradeLog
            .filter { it.symbol.equals(sym, ignoreCase = true) && it.isLiveAutopilotRecord() }
            .sortedBy { it.timestampMs }
        if (logs.isEmpty()) return null
        var qty = 0.0
        var cost = 0.0
        logs.forEach { t ->
            if (t.side.equals("BUY", ignoreCase = true) && t.quantity > 0.0 && t.priceUsd > 0.0) {
                qty += t.quantity
                cost += t.quantity * t.priceUsd
            } else if (t.side.equals("SELL", ignoreCase = true) && t.quantity > 0.0 && qty > 0.0) {
                val sold = t.quantity.coerceAtMost(qty)
                val avg = if (qty > 0.0) cost / qty else 0.0
                qty -= sold
                cost = avg * qty
            }
        }
        return if (qty > 1e-8 && cost > 0.0) cost / qty else null
    }

    private suspend fun resolveLiveEntryUsd(
        symbol: String,
        entryPrices: MutableMap<String, Double>,
        markPx: Double
    ): Double {
        val sym = symbol.uppercase()
        entryPrices[sym]?.takeIf { it > 0.0 }?.let { return it }
        estimateLiveAvgEntryFromMemory(sym)?.takeIf { it > 0.0 }?.let { avg ->
            entryPrices[sym] = avg
            return avg
        }
        repository.estimateLiveAvgEntry(sym)?.takeIf { it > 0.0 }?.let { avg ->
            entryPrices[sym] = avg
            return avg
        }
        // Unknown live cost basis: use mark only for this evaluation so hard SL/TP stay inert
        // until a real fill is recorded. Do NOT persist mark as a fake entry.
        return markPx
    }

    private fun runAutopilotCycle(forceFreshScan: Boolean = false, bypassArmedCheck: Boolean = false) {
        viewModelScope.launch {
            if (autopilotCycleInFlight) return@launch
            val ctx = getApplication<Application>().applicationContext
            if (!AutopilotConfigStore.tryAcquireCycleLock(autopilotCycleLockOwner)) {
                return@launch
            }
            val generation = cycleGeneration
            autopilotCycleInFlight = true
            _tradeState.update {
                it.copy(autopilotTelemetry = it.autopilotTelemetry.copy(isCycleRunning = true))
            }
            try {
                val acct = _vaultState.value.account
                var tradeSnap = _tradeState.value
                val initialRoute = tradeSnap.liveExecutionRoute
                val cfg = tradeSnap.autopilotConfig
                val maxCoins = cfg.maxConcurrentCoins.coerceIn(1, 8)
                val fiat = tradeSnap.baseCurrency
                val fx = tradeSnap.usdToCadRate
                val isLive = tradeSnap.executionMode == ExecutionMode.LIVE

                if (isLive && liveTradingClient.getConnectorStatuses(credentialStore.getCredentials()).none { it.route == initialRoute && it.supportsLiveAutopilot }) {
                    val msg = "${initialRoute.shortBadge} is read-only. No live orders sent."
                    _tradeState.update { it.copy(statusBanner = msg) }
                    refreshAutopilotTelemetrySnapshot(lastSummaryOverride = msg)
                    return@launch
                }
                if (!acct.autopilotRunning && !bypassArmedCheck) {
                    refreshAutopilotTelemetrySnapshot()
                    return@launch
                }
                if (TechnicalEngine.isInsideStopSchedule(acct.stopSchedule)) {
                    repository.logMemory("STOP_SCHEDULE_GUARD", tradeSnap.symbol, "Tick blocked inside stop window (${acct.stopSchedule}).")
                    val msg = "Blocked: Inside stop-schedule (${acct.stopSchedule})."
                    _tradeState.update { it.copy(statusBanner = msg) }
                    refreshAutopilotTelemetrySnapshot(lastSummaryOverride = msg, incrementCycle = true)
                    return@launch
                }

                // Fetch quantities directly when the UI book is stale or couldn't value CAD.
                // A partial valuation stays local to this protection cycle.
                if (isLive && !ExecutionChecks.currentBook(
                        tradeSnap.liveAccountSnapshot, initialRoute, System.currentTimeMillis())) {
                    val snap = liveTradingClient.fetchLiveAccountBalance(
                        route = initialRoute,
                        stored = credentialStore.getCredentials(),
                        spotPricesUsd = buildSpotPriceMap(),
                        usdToCadRate = apiClient.optimizerFxRate(),
                        allowExitOnlyOnMissingCadFx = true
                    ).getOrNull()
                    tradeSnap = _tradeState.value.copy(liveAccountSnapshot = snap)
                }

                if (tradeSnap.executionMode != _tradeState.value.executionMode ||
                    tradeSnap.liveExecutionRoute != initialRoute || initialRoute != _tradeState.value.liveExecutionRoute ||
                    isLive != (tradeSnap.executionMode == ExecutionMode.LIVE)) return@launch
                val liveSnap = tradeSnap.liveAccountSnapshot?.takeIf {
                    it.isSynced && it.route == tradeSnap.liveExecutionRoute &&
                        System.currentTimeMillis() - it.syncedAtMs in 0L..45_000L
                }
                if (isLive && liveSnap == null) {
                    val msg = "Autopilot waiting for synced live ${tradeSnap.liveExecutionRoute.shortBadge} balance."
                    _tradeState.update { it.copy(statusBanner = msg) }
                    refreshAutopilotTelemetrySnapshot(lastSummaryOverride = msg, incrementCycle = true)
                    return@launch
                }

                // Drawdown limits pause new risk, but keep managing open positions.
                // Guard: never trigger a false drawdown lock right after a buy if a held coin lacks a live price yet.
                val savedEntriesForDd = AutopilotConfigStore.loadEntryPrices(ctx)
                var drawdownLocked = false
                if (isLive && liveSnap?.exitOnly != true) {
                    val (liveEquity, hasUnpricedHolding) = effectiveLiveEquityForDrawdown(
                        snap = liveSnap,
                        fallbackEquity = tradeSnap.liveEquityUsd,
                        extraPrices = buildSpotPriceMap(),
                        entryPrices = savedEntriesForDd
                    )
                    if (liveEquity > 0.0 && !hasUnpricedHolding) {
                        val prevPeak = AutopilotConfigStore.loadLivePeakEquityUsd(ctx)
                        val peak = max(prevPeak, liveEquity)
                        AutopilotConfigStore.saveLivePeakEquityUsd(ctx, peak)
                        val liveDd = if (peak > 0.0) ((peak - liveEquity) / peak) * 100.0 else 0.0
                        if (liveDd >= acct.maxDrawdownPct) {
                            drawdownLocked = true
                            repository.logMemory(
                                "DRAWDOWN_LOCK",
                                tradeSnap.symbol,
                                "LIVE drawdown limit reached at ${"%.2f".format(liveDd)}% DD (Equity ${Formatters.formatUsd(liveEquity)} vs Peak ${Formatters.formatUsd(peak)}); protective exits remain active and new buys are paused."
                            )
                        }
                    }
                } else if (!isLive && _vaultState.value.currentDrawdownPct >= acct.maxDrawdownPct) {
                    drawdownLocked = true
                    repository.logMemory("DRAWDOWN_LOCK", tradeSnap.symbol, "Portfolio drawdown limit reached at ${"%.2f".format(_vaultState.value.currentDrawdownPct)}% DD; protective exits remain active and new buys are paused.")
                }

                val profile = RiskProfile.entries.firstOrNull { it.label == acct.riskProfile } ?: RiskProfile.MEDIUM

                // Daily notional caps are disabled — buys are limited only by available cash.
                val dailyUsed = repository.dailyNotionalUsedToday()
                val dailyCapEnabled = !RiskProfile.isUnlimited(profile.maxDailyNotionalUsd)
                val dailyCapHit = dailyCapEnabled && dailyUsed >= profile.maxDailyNotionalUsd

                // 0. Load live prices for EVERY held coin (even outside top-24 discovery!)
                val initialHeldMap = activeHeldQtyMap(tradeSnap)
                val liveHeldPrices = mutableMapOf<String, Double>()
                if (initialHeldMap.isNotEmpty()) {
                    apiClient.fetchKrakenBulkTickers(initialHeldMap.keys.toList()).getOrNull()?.forEach { tk ->
                        if (tk.priceUsd > 0.0) liveHeldPrices[tk.symbol.uppercase()] = tk.priceUsd
                    }
                }
                initialHeldMap.keys.forEach { sym ->
                    if (!liveHeldPrices.containsKey(sym)) {
                        currentPriceFor(sym)?.takeIf { it > 0.0 }?.let { liveHeldPrices[sym] = it }
                    }
                }

                var cashRemaining = if (isLive) (liveSnap?.availableCashUsd ?: 0.0) else acct.usdBalance
                var dailyRemaining = when {
                    !dailyCapEnabled -> cashRemaining
                    dailyCapHit -> 0.0
                    else -> (profile.maxDailyNotionalUsd - dailyUsed).coerceAtLeast(0.0)
                }
                val notes = mutableListOf<String>()
                var protectionExits = 0
                var rotationSwaps = 0
                val manualEntriesHalted = AutopilotConfigStore.isManualEntriesHalted(ctx)
                val entriesBlocked = drawdownLocked || manualEntriesHalted || dailyCapHit
                if (drawdownLocked) {
                    notes += "DRAWDOWN LOCK: protective exits remain active; new buys and profit rotation are paused."
                } else if (manualEntriesHalted) {
                    notes += "EXIT-ONLY MODE: new buys and profit rotation are paused; protective exits remain active."
                }

                val peaks = AutopilotConfigStore.loadPeakPrices(ctx)
                val entryPrices = AutopilotConfigStore.loadEntryPrices(ctx)
                val cooldowns = AutopilotConfigStore.loadCooldowns(ctx)
                val tpTrimmed = AutopilotConfigStore.loadTpTrimmedSymbols(ctx)
                val nowMs = System.currentTimeMillis()
                val cooldownMs = cfg.cooldownMinutes * 60_000L
                val remainingQtyBySym = initialHeldMap.toMutableMap()

                // Prefer exchange mark prices already present on the live snapshot.
                if (isLive) {
                    liveSnap?.holdings?.forEach { lh ->
                        if (lh.priceUsd > 0.0) liveHeldPrices.putIfAbsent(lh.symbol.uppercase(), lh.priceUsd)
                    }
                }

                // 1. PROTECTIVE EXITS FIRST (Hard Stop-Loss, Dynamic Trailing Stop-Loss, Take-Profit Lock)
                val closedByProtection = mutableSetOf<String>()
                val exitAttempted = mutableSetOf<String>()
                val managedBeforeTrade = mutableListOf<AutopilotManagedPosition>()
                for ((sym, qty) in initialHeldMap) {
                    val px = liveHeldPrices[sym]
                        ?: (if (isLive) null else _vaultState.value.holdings.firstOrNull { it.symbol.equals(sym, ignoreCase = true) }?.avgEntryPrice)
                        ?: 0.0
                    if (px <= 0.0 || qty * px < 5.0) continue
                    val entryPx = if (isLive) {
                        resolveLiveEntryUsd(sym, entryPrices, px)
                    } else {
                        _vaultState.value.holdings
                            .firstOrNull { it.symbol.equals(sym, ignoreCase = true) }
                            ?.avgEntryPrice
                            ?.takeIf { it > 0.0 }
                            ?: entryPrices[sym]?.takeIf { it > 0.0 }
                            ?: px
                    }
                    val prevPeak = peaks[sym] ?: max(entryPx, px)
                    val pos = AdaptiveAutopilotEngine.evaluatePositionProtection(
                        symbol = sym,
                        quantity = qty,
                        avgEntryPrice = entryPx,
                        currentPrice = px,
                        previousPeakPrice = prevPeak,
                        alreadyTpTrimmed = sym in tpTrimmed,
                        config = cfg
                    )
                    peaks[sym] = pos.peakPrice
                    managedBeforeTrade += pos

                    val action = pos.protectionAction
                    if (action != null) {
                        val isPartial = action == "TAKE_PROFIT_PARTIAL"
                        val sellUsd = if (isPartial) (pos.marketValueUsd * 0.50) else pos.marketValueUsd
                        if (sellUsd >= 10.0) {
                            val protOpp = AdaptiveOpportunity(
                                symbol = sym,
                                exchangeName = tradeSnap.liveExecutionRoute.shortBadge.takeIf { isLive }
                                    ?: tradeSnap.connectedExchange.shortLabel,
                                pairLabel = "$sym/USD",
                                priceUsd = px,
                                change24hPct = pos.unrealizedPnlPct,
                                volume24hUsd = 0.0,
                                recommendedStrategy = tradeSnap.strategy,
                                signalAction = SignalAction.SELL,
                                signalConfidence = 0.99,
                                backtestReturnPct = 0.0,
                                winRatePct = 0.0,
                                maxDrawdownPct = 0.0,
                                profitScore = 95.0,
                                reason = pos.protectionReason ?: action
                            )
                            if (cycleGeneration != generation || _tradeState.value.executionMode != tradeSnap.executionMode ||
                                _tradeState.value.liveExecutionRoute != tradeSnap.liveExecutionRoute) return@launch
                            val resMsg = placeAutopilotOrder(
                                opp = protOpp,
                                isBuy = false,
                                orderUsd = sellUsd,
                                tradeSnap = tradeSnap,
                                fiat = fiat,
                                fx = fx,
                                priceUsd = px,
                                partialExit = isPartial,
                                customReason = pos.protectionReason ?: action
                            )
                            exitAttempted.add(sym)
                            notes += "[$action] $resMsg"
                            val filled = resMsg.startsWith("Adaptive SELL") || resMsg.startsWith("LIVE Adaptive SELL")
                            if (filled) {
                                protectionExits++
                                val soldQty = (sellUsd / px).coerceAtMost(remainingQtyBySym[sym] ?: qty)
                                remainingQtyBySym[sym] = ((remainingQtyBySym[sym] ?: qty) - soldQty).coerceAtLeast(0.0)
                                // Live proceeds must appear in a new balance snapshot.
                                if (!isLive) cashRemaining += sellUsd * 0.999
                                postAutopilotFillNotification("Autopilot $action · $sym", resMsg)
                                if (isPartial) {
                                    tpTrimmed.add(sym)
                                } else {
                                    closedByProtection.add(sym)
                                    remainingQtyBySym.remove(sym)
                                    peaks.remove(sym)
                                    entryPrices.remove(sym)
                                    tpTrimmed.remove(sym)
                                    cooldowns[sym] = nowMs
                                }
                            }
                        }
                    }
                }
                AutopilotConfigStore.savePeakPrices(ctx, peaks)
                AutopilotConfigStore.saveEntryPrices(ctx, entryPrices)
                AutopilotConfigStore.saveTpTrimmedSymbols(ctx, tpTrimmed)
                AutopilotConfigStore.saveCooldowns(ctx, cooldowns)

                if (isLive && liveSnap?.exitOnly == true) {
                    val msg = liveSnap.statusMessage + notes.takeIf { it.isNotEmpty() }
                        ?.joinToString(separator = " · ", prefix = " · ").orEmpty()
                    _tradeState.update { it.copy(statusBanner = msg) }
                    refreshAutopilotTelemetrySnapshot(
                        lastSummaryOverride = msg, incrementCycle = true, protectionExitsAdded = protectionExits
                    )
                    return@launch
                }

                val remainingHeldSymbols = remainingQtyBySym
                    .filter { (sym, qty) -> sym !in closedByProtection && qty * (liveHeldPrices[sym] ?: 0.0) >= 10.0 }
                    .keys
                    .toSet()

                // 2. Rank only quoted markets on the execution venue for live cycles.
                var evaluatedAssets = emptyList<com.example.domain.engine.AutopilotEvaluatedAsset>()
                var opps = emptyList<AdaptiveOpportunity>()
                run {
                    val venue = ExecutionChecks.venue(tradeSnap.liveExecutionRoute)
                    _tradeState.update {
                        it.copy(adaptiveOpportunities = emptyList(), lastExchangeScanMs = 0L,
                            statusBanner = "Ensemble scanning ${venue.displayName} (${fiat.code}) across all 11 strategies...")
                    }
                    val res = apiClient.scanEntireExchangeMarket(venue, apiClient.optimizerFxRate()).getOrNull()
                    val candidateList = LinkedHashMap<String, com.example.domain.models.ExchangeMarketTicker>()
                    res?.candidates?.take(14)?.forEach { candidateList[it.symbol.uppercase()] = it }
                    res?.candidates?.drop(14)?.filter { it.symbol.uppercase() in remainingHeldSymbols }
                        ?.forEach { candidateList[it.symbol.uppercase()] = it }

                    evaluatedAssets = candidateList.values.map { ticker ->
                        async {
                            val c = apiClient.fetchCandles(ticker.symbol, tradeSnap.timeframe).getOrNull()?.takeIf { it.size >= 30 }
                                ?: return@async null
                            AdaptiveAutopilotEngine.evaluateCoinEnsemble(
                                symbol = ticker.symbol,
                                exchangeName = ticker.exchangeName,
                                pairLabel = ticker.pairLabel,
                                priceUsd = ticker.priceUsd,
                                change24hPct = ticker.change24hPct,
                                volume24hUsd = ticker.volume24hUsd,
                                candles = c,
                                timeframe = tradeSnap.timeframe,
                                feeBps = tradeSnap.feeBps,
                                slippageBps = tradeSnap.slippageBps,
                                minConsensus = cfg.minConsensusStrategies,
                                spreadBps = ticker.spreadBps, asOfSec = System.currentTimeMillis() / 1000L
                            )
                        }
                    }.awaitAll().filterNotNull().sortedByDescending { it.opportunity.profitScore }

                    if (evaluatedAssets.isNotEmpty() && ExecutionChecks.currentScan(nowMs, System.currentTimeMillis())) {
                        opps = evaluatedAssets.map { it.opportunity }
                        val consensusMap = evaluatedAssets.associate { it.opportunity.symbol to (it.buyVotes to it.totalStrategies) }
                        val regimeMap = evaluatedAssets.associate { it.opportunity.symbol to it.regime }
                        _tradeState.update { st ->
                            st.copy(
                                totalExchangeMarketsScanned = res?.totalMarketsScanned ?: st.totalExchangeMarketsScanned,
                                venuesScannedLabel = res?.venuesScanned?.joinToString(" · ") ?: st.venuesScannedLabel,
                                adaptiveOpportunities = opps,
                                lastExchangeScanMs = nowMs,
                                autopilotTelemetry = st.autopilotTelemetry.copy(
                                    consensusBySymbol = consensusMap,
                                    regimeBySymbol = regimeMap
                                )
                            )
                        }
                    }
                }
                val atrBySymbol = evaluatedAssets.associate { it.opportunity.symbol.uppercase() to it.atrPct }

                // 3. ENSEMBLE STRATEGY SELL EXITS for remaining held coins
                val sellCandidates = opps
                    .filter { it.symbol.uppercase() in remainingHeldSymbols && it.symbol.uppercase() !in exitAttempted && it.signalAction == SignalAction.SELL }
                    .distinctBy { it.symbol.uppercase() }
                val confirmedSells = mutableListOf<AdaptiveOpportunity>()
                for (opp in sellCandidates) {
                    if (passesAutopilotHtf(acct.htfConfirmation, opp)) confirmedSells += opp
                }

                val soldBySignal = mutableSetOf<String>()
                for (opp in confirmedSells) {
                    val sym = opp.symbol.uppercase()
                    val price = opp.priceUsd.takeIf { it > 0.0 } ?: liveHeldPrices[sym] ?: currentPriceFor(sym) ?: continue
                    val qty = remainingQtyBySym[sym] ?: 0.0
                    val orderUsd = qty * price
                    if (orderUsd < 10.0) continue
                    if (cycleGeneration != generation || _tradeState.value.executionMode != tradeSnap.executionMode ||
                        _tradeState.value.liveExecutionRoute != tradeSnap.liveExecutionRoute) return@launch
                    val result = placeAutopilotOrder(opp, isBuy = false, orderUsd = orderUsd, tradeSnap = tradeSnap, fiat = fiat, fx = fx, priceUsd = price)
                    exitAttempted.add(sym)
                    notes += result
                    if (result.startsWith("Adaptive SELL") || result.startsWith("LIVE Adaptive SELL")) {
                        soldBySignal.add(sym)
                        remainingQtyBySym.remove(sym)
                        peaks.remove(sym)
                        entryPrices.remove(sym)
                        tpTrimmed.remove(sym)
                        cooldowns[sym] = nowMs
                        if (!isLive) cashRemaining += orderUsd * 0.999
                        postAutopilotFillNotification("Autopilot SELL $sym", result)
                    }
                }

                val stillHeld = (remainingHeldSymbols - soldBySignal).toMutableSet()

                val restrictedScopeKey = tradeSnap.liveExecutionRoute.name
                val restrictedSymbols = if (isLive) {
                    AutopilotConfigStore.loadActiveRestrictedSymbolSet(ctx, restrictedScopeKey, nowMs)
                } else {
                    mutableSetOf()
                }

                // 4. SMART PROFIT ROTATION: if slots full, rotate weakest laggard into a far stronger BUY breakout
                val krakenCreds = if (isLive && tradeSnap.liveExecutionRoute == LiveExecutionRoute.KRAKEN_DIRECT)
                    credentialStore.getCredentials() else null
                val eligibleBuyCandidates = opps
                    .filter { opp ->
                        if ((isLive && exitAttempted.isNotEmpty()) || entriesBlocked || opp.profitScore < 64.0 || !opp.profitScore.isFinite()) return@filter false
                        if (krakenCreds != null && liveTradingClient.restrictedBuy(krakenCreds, opp.symbol)) return@filter false
                        val sym = opp.symbol.uppercase()
                        val lastActionAt = cooldowns[sym] ?: 0L
                        val onCooldown = cooldownMs > 0L && (nowMs - lastActionAt) < cooldownMs
                        opp.signalAction == SignalAction.BUY && sym !in restrictedSymbols && sym !in initialHeldMap && sym !in stillHeld && sym !in closedByProtection && !onCooldown
                    }
                    .distinctBy { it.symbol.uppercase() }

                if (cfg.autoProfitRotation && !isLive && exitAttempted.isEmpty() && stillHeld.size == maxCoins && eligibleBuyCandidates.isNotEmpty()) {
                    val topBuy = eligibleBuyCandidates.first()
                    val weakestHeldSym = stillHeld.filter { sym -> opps.any { it.symbol.equals(sym, true) } }.minByOrNull { sym ->
                        opps.firstOrNull { it.symbol.equals(sym, ignoreCase = true) }?.profitScore ?: 50.0
                    }
                    if (weakestHeldSym != null) {
                        val weakestScore = opps.firstOrNull { it.symbol.equals(weakestHeldSym, ignoreCase = true) }?.profitScore ?: 50.0
                        val weakestPos = managedBeforeTrade.firstOrNull { it.symbol.equals(weakestHeldSym, ignoreCase = true) }
                        val weakestGainPct = weakestPos?.unrealizedPnlPct ?: 0.0
                        if (topBuy.profitScore >= weakestScore + 14.0 && weakestGainPct < 5.0 && passesAutopilotHtf(acct.htfConfirmation, topBuy)) {
                            val px = liveHeldPrices[weakestHeldSym] ?: currentPriceFor(weakestHeldSym) ?: 0.0
                            val qty = remainingQtyBySym[weakestHeldSym] ?: 0.0
                            val rotSellUsd = qty * px
                            if (px > 0.0 && rotSellUsd >= 10.0) {
                                val rotOpp = AdaptiveOpportunity(
                                    symbol = weakestHeldSym,
                                    exchangeName = tradeSnap.connectedExchange.shortLabel,
                                    pairLabel = "$weakestHeldSym/USD",
                                    priceUsd = px,
                                    change24hPct = weakestGainPct,
                                    volume24hUsd = 0.0,
                                    recommendedStrategy = tradeSnap.strategy,
                                    signalAction = SignalAction.SELL,
                                    signalConfidence = 0.9,
                                    backtestReturnPct = 0.0,
                                    winRatePct = 0.0,
                                    maxDrawdownPct = 0.0,
                                    profitScore = weakestScore,
                                    reason = "Profit Rotation -> ${topBuy.symbol} (Score ${topBuy.profitScore.toInt()} vs ${weakestScore.toInt()})"
                                )
                                if (cycleGeneration != generation || _tradeState.value.executionMode != tradeSnap.executionMode ||
                                    _tradeState.value.liveExecutionRoute != tradeSnap.liveExecutionRoute) return@launch
                                val rotRes = placeAutopilotOrder(
                                    opp = rotOpp,
                                    isBuy = false,
                                    orderUsd = rotSellUsd,
                                    tradeSnap = tradeSnap,
                                    fiat = fiat,
                                    fx = fx,
                                    priceUsd = px,
                                    customReason = rotOpp.reason
                                )
                                notes += "[ROTATE OUT] $rotRes"
                                if (rotRes.startsWith("Adaptive SELL") || rotRes.startsWith("LIVE Adaptive SELL")) {
                                    rotationSwaps++
                                    stillHeld.remove(weakestHeldSym)
                                    remainingQtyBySym.remove(weakestHeldSym)
                                    peaks.remove(weakestHeldSym)
                                    entryPrices.remove(weakestHeldSym)
                                    tpTrimmed.remove(weakestHeldSym)
                                    cooldowns[weakestHeldSym] = nowMs
                                    if (!isLive) cashRemaining += rotSellUsd * 0.999
                                    postAutopilotFillNotification("Profit Rotation $weakestHeldSym -> ${topBuy.symbol}", rotRes)
                                }
                            }
                        }
                    }
                }

                // 5. VOLATILITY-ADJUSTED BUY ENTRIES for open slots
                val buySlots = if (isLive) { if (rotationSwaps > 0) 0 else (maxCoins - stillHeld.size).coerceIn(0, 1) } else (maxCoins - stillHeld.size).coerceAtLeast(0)
                val confirmedBuys = mutableListOf<AdaptiveOpportunity>()
                for (opp in eligibleBuyCandidates) {
                    if (confirmedBuys.size >= buySlots) break
                    if (passesAutopilotHtf(acct.htfConfirmation, opp)) confirmedBuys += opp
                }

                val leader = confirmedSells.firstOrNull() ?: confirmedBuys.firstOrNull() ?: opps.firstOrNull()
                if (leader != null && (leader.symbol != tradeSnap.symbol || leader.recommendedStrategy != tradeSnap.strategy)) {
                    loadTradeContext(leader.symbol, tradeSnap.timeframe, leader.recommendedStrategy)
                }

                if (confirmedBuys.isNotEmpty() && minOf(cashRemaining, dailyRemaining) < 10.0) {
                    val purse = if (isLive) "live ${tradeSnap.liveExecutionRoute.shortBadge}" else fiat.code
                    notes += if (dailyCapHit) {
                        "Autopilot HOLD: daily notional cap reached, new buys resume tomorrow."
                    } else {
                        "Autopilot HOLD: Insufficient $purse buying power for another coin."
                    }
                }
                for (opp in confirmedBuys) {
                    if (cfg.maxSpreadBps > 0) {
                        val liveSpreadBps = apiClient.fetchLiveSpreadBps(opp.symbol)
                        if (!ExecutionChecks.allowsSpread(cfg.maxSpreadBps, liveSpreadBps)) {
                            val skipMsg = "Spread guard skipped BUY ${opp.symbol}: live spread ${liveSpreadBps?.toInt() ?: "unknown"} bps, ${cfg.maxSpreadBps} bps max."
                            notes += skipMsg
                            repository.logMemory("SPREAD_GUARD_SKIP", opp.symbol, skipMsg)
                            continue
                        }
                    }
                    val atrPct = atrBySymbol[opp.symbol.uppercase()] ?: 2.8
                    val proposed = AdaptiveAutopilotEngine.computeVolatilityAdjustedOrderUsd(
                        profile = profile,
                        cashRemainingUsd = cashRemaining,
                        dailyRemainingUsd = dailyRemaining,
                        atrPct = atrPct,
                        profitScore = opp.profitScore,
                        config = cfg
                    )
                    val budget = if (isLive) com.example.domain.engine.EntryBudget.limit(
                        proposed, cashRemaining, liveSnap?.totalEquityUsd ?: 0.0, maxCoins, stillHeld.size
                    ) else proposed
                    if (budget < 10.0) {
                        notes += "Entry skipped. Reserve or position limit leaves less than US$10."
                        break
                    }
                    val price = opp.priceUsd.takeIf { it > 0.0 } ?: currentPriceFor(opp.symbol) ?: continue
                    if (cycleGeneration != generation || _tradeState.value.executionMode != tradeSnap.executionMode ||
                        _tradeState.value.liveExecutionRoute != tradeSnap.liveExecutionRoute) return@launch
                    var mark = price
                    var boughtQty = budget / price
                    val result = placeAutopilotOrder(opp, isBuy = true, orderUsd = budget, tradeSnap = tradeSnap, fiat = fiat, fx = fx, priceUsd = price) { receipt ->
                        mark = receipt.fillPriceUsd ?: price
                        boughtQty = receipt.filledQuantity ?: boughtQty
                    }
                    if (isLive && AdaptiveAutopilotEngine.isExchangeSymbolRestrictionError(result)) {
                        AutopilotConfigStore.markRestrictedSymbol(ctx, restrictedScopeKey, opp.symbol.uppercase(), nowMs = nowMs)
                    }
                    notes += result
                    val filled = result.startsWith("LIVE Adaptive BUY") || result.startsWith("Adaptive BUY")
                    if (filled) {
                        val sym = opp.symbol.uppercase()
                        val priorQty = remainingQtyBySym[sym] ?: 0.0
                        val priorEntry = entryPrices[sym] ?: 0.0
                        entryPrices[sym] = if (priorQty > 0.0 && priorEntry > 0.0 && boughtQty > 0.0) {
                            ((priorQty * priorEntry) + (boughtQty * mark)) / (priorQty + boughtQty)
                        } else {
                            mark
                        }
                        remainingQtyBySym[sym] = priorQty + boughtQty
                        stillHeld.add(sym)
                        cooldowns[sym] = System.currentTimeMillis()
                        peaks[sym] = max(peaks[sym] ?: mark, mark)
                        tpTrimmed.remove(sym)
                        cashRemaining = (cashRemaining - budget).coerceAtLeast(0.0)
                        dailyRemaining = (dailyRemaining - budget).coerceAtLeast(0.0)
                        postAutopilotFillNotification("Autopilot BUY ${opp.symbol}", result)
                    }
                }

                AutopilotConfigStore.savePeakPrices(ctx, peaks)
                AutopilotConfigStore.saveEntryPrices(ctx, entryPrices)
                AutopilotConfigStore.saveTpTrimmedSymbols(ctx, tpTrimmed)
                AutopilotConfigStore.saveCooldowns(ctx, cooldowns)

                val msg = if (notes.isNotEmpty()) {
                    val acted = notes.count {
                        it.contains("LIVE Adaptive") || it.contains("Adaptive BUY") || it.contains("Adaptive SELL")
                    }
                    "Autopilot v2 executed $acted order(s) (${stillHeld.size}/$maxCoins open). " + notes.joinToString(" | ")
                } else {
                    val top = leader
                    val summary = if (top != null) {
                        "Ensemble scanned ${_tradeState.value.totalExchangeMarketsScanned} markets · Holding ${stillHeld.size}/$maxCoins · Top pick ${top.symbol} (${top.recommendedStrategy.title}, Score ${top.profitScore.toInt()}) is ${top.signalAction}."
                    } else {
                        "Ensemble scanned ${_tradeState.value.totalExchangeMarketsScanned} markets · Holding ${stillHeld.size}/$maxCoins · No confirmed setup this cycle."
                    }
                    repository.logMemory("AUTOPILOT_HOLD", top?.symbol ?: tradeSnap.symbol, summary)
                    summary
                }
                if (isLive && notes.any { it.contains("LIVE Adaptive") }) {
                    refreshLiveAccountBalance(silent = true)
                }
                _tradeState.update { it.copy(statusBanner = msg) }
                refreshAutopilotTelemetrySnapshot(
                    extraPrices = liveHeldPrices,
                    lastSummaryOverride = msg,
                    incrementCycle = true,
                    protectionExitsAdded = protectionExits,
                    rotationSwapsAdded = rotationSwaps
                )
                syncHomeScreenWidgets((_marketsState.value.tickersState as? UiState.Success)?.data.orEmpty())
            } finally {
                autopilotCycleInFlight = false
                AutopilotConfigStore.releaseCycleLock(autopilotCycleLockOwner)
                _tradeState.update {
                    it.copy(autopilotTelemetry = it.autopilotTelemetry.copy(isCycleRunning = false))
                }
            }
        }
    }

    private suspend fun passesAutopilotHtf(enabled: Boolean, opp: AdaptiveOpportunity): Boolean {
        if (!enabled || opp.signalAction == SignalAction.HOLD) return true
        val h4 = apiClient.fetchCandles(opp.symbol, ChartTimeframe.H4).getOrNull() ?: return opp.signalAction != SignalAction.BUY
        if (!AdaptiveAutopilotEngine.validHistory(h4, ChartTimeframe.H4, System.currentTimeMillis() / 1000L, 30))
            return opp.signalAction != SignalAction.BUY
        val htfSig = TechnicalEngine.evaluateStrategy(h4, StrategyType.TREND_CROSS)
        if (htfSig.action != SignalAction.HOLD && htfSig.action != opp.signalAction) {
            repository.logMemory(
                "HTF_FILTER",
                opp.symbol,
                "Skipped ${opp.signalAction} on ${opp.exchangeName} against 4h trend (${htfSig.action})."
            )
            return false
        }
        return true
    }

    private suspend fun placeAutopilotOrder(
        opp: AdaptiveOpportunity,
        isBuy: Boolean,
        orderUsd: Double,
        tradeSnap: TradeUiState,
        fiat: BaseFiatCurrency,
        fx: Double,
        priceUsd: Double,
        customReason: String? = null,
        partialExit: Boolean = false,
        onFill: (com.example.domain.models.LiveOrderReceipt) -> Unit = {}
    ): String {
        val strategyId = "adaptive_${opp.recommendedStrategy.id}"
        val reason = customReason
            ?: "[${opp.exchangeName} · ${fiat.code}] ${opp.recommendedStrategy.title} (Score ${opp.profitScore.toInt()}): ${opp.reason}"
        if (tradeSnap.executionMode == ExecutionMode.LIVE) {
            val ctx = getApplication<Application>().applicationContext
            val creds = credentialStore.getCredentials()
            val symUpper = opp.symbol.uppercase()
            val liveExchange = when (tradeSnap.liveExecutionRoute) {
                LiveExecutionRoute.KRAKEN_DIRECT -> ConnectedExchange.KRAKEN
                LiveExecutionRoute.COINBASE_DIRECT -> ConnectedExchange.COINBASE
                LiveExecutionRoute.KUCOIN_DIRECT -> ConnectedExchange.KUCOIN
                LiveExecutionRoute.BITSTAMP_DIRECT -> ConnectedExchange.BITSTAMP
                LiveExecutionRoute.BINANCE_DIRECT -> ConnectedExchange.BINANCE
                LiveExecutionRoute.GEMINI_DIRECT -> ConnectedExchange.GEMINI
                LiveExecutionRoute.NDAX_DIRECT -> ConnectedExchange.NDAX
                LiveExecutionRoute.DYDX_DIRECT -> ConnectedExchange.DYDX
            }
            if (isBuy) {
                val book = tradeSnap.liveAccountSnapshot ?: return "BUY skipped. Sync account."
                if (book.exitOnly) return "BUY skipped. CAD exchange rate unavailable."
                if (!book.isSynced || book.route != tradeSnap.liveExecutionRoute ||
                    book.holdings.any { it.symbol.equals(symUpper, true) && it.quantity > 0 }) {
                    return "BUY skipped. Verify account and existing holdings."
                }
                if (tradeSnap.liveExecutionRoute == LiveExecutionRoute.KRAKEN_DIRECT &&
                    tradeSnap.autopilotConfig.exchangeNativeStopLoss) {
                    liveTradingClient.krakenEntryBlock(creds, book)?.let { return "BUY skipped. $it" }
                }
                if (System.currentTimeMillis() - book.syncedAtMs !in 0L..45_000L) return "BUY skipped. Refresh balance."
            }
            if (!isBuy && (_tradeState.value.executionMode != ExecutionMode.LIVE ||
                    _tradeState.value.liveExecutionRoute != tradeSnap.liveExecutionRoute)) {
                return "Sell skipped. Execution mode or route changed."
            }
            var releasedStop = false
            // Cancel any tracked Kraken resting stop-loss before selling so exchange funds are unlocked.
            if (!isBuy && tradeSnap.liveExecutionRoute == LiveExecutionRoute.KRAKEN_DIRECT) {
                val stopOrders = AutopilotConfigStore.loadNativeStopOrderIds(ctx)
                val existingStopTxid = stopOrders[symUpper]
                liveTradingClient.pendingExitBlock(symUpper)?.let { return "SELL skipped. $it" }
                com.example.domain.engine.KrakenStopChecks.exitBlock(symUpper, orderUsd, priceUsd,
                    tradeSnap.liveAccountSnapshot, System.currentTimeMillis(), existingStopTxid, partialExit)
                    ?.let { return "SELL skipped. $it" }
                if (!existingStopTxid.isNullOrBlank()) {
                    if (liveTradingClient.cancelKrakenOrder(existingStopTxid, creds).isFailure) {
                        AutopilotConfigStore.setManualEntriesHalted(ctx, true)
                        return "SELL paused for $symUpper. Verify the existing Kraken stop order."
                    }
                    releasedStop = true
                    stopOrders.remove(symUpper)
                    AutopilotConfigStore.saveNativeStopOrderIds(ctx, stopOrders)
                }
            }
            if ((isBuy && AutopilotConfigStore.isManualEntriesHalted(ctx)) ||
                    _tradeState.value.executionMode != ExecutionMode.LIVE ||
                    _tradeState.value.liveExecutionRoute != tradeSnap.liveExecutionRoute) {
                if (releasedStop) AutopilotConfigStore.setManualEntriesHalted(ctx, true)
                return if (isBuy) "BUY paused because execution settings changed."
                    else "SELL skipped. Execution settings changed. Verify the Kraken stop immediately."
            }
            return liveTradingClient.executeLiveOrder(
                route = tradeSnap.liveExecutionRoute,
                connectedExchange = liveExchange,
                symbol = opp.symbol,
                isBuy = isBuy,
                notionalUsd = orderUsd,
                priceUsd = priceUsd,
                strategyId = strategyId,
                stored = creds,
                requiresUsdStop = tradeSnap.autopilotConfig.exchangeNativeStopLoss
            ).fold(
                onSuccess = { receipt ->
                    onFill(receipt)
                    val side = if (isBuy) "BUY" else "SELL"
                    var stopSuffix = ""
                    // Arm an exchange-native resting stop-loss on Kraken after a live BUY fills.
                    val cfg = tradeSnap.autopilotConfig
                    if (isBuy &&
                        tradeSnap.liveExecutionRoute == LiveExecutionRoute.KRAKEN_DIRECT &&
                        cfg.exchangeNativeStopLoss &&
                        priceUsd > 0.0
                    ) {
                        val stopPrice = (receipt.fillPriceUsd ?: priceUsd) * (1.0 - (cfg.hardStopLossPct / 100.0))
                        val protectedQty = (receipt.filledQuantity ?: (orderUsd / priceUsd)) * 0.996
                        if (stopPrice > 0.0 && protectedQty > 0.0) {
                            liveTradingClient.placeKrakenNativeStopLossOrder(
                                symbol = opp.symbol,
                                quantity = protectedQty,
                                stopPriceUsd = stopPrice,
                                stored = creds
                            ).onSuccess { stopReceipt ->
                                val stopOrders = AutopilotConfigStore.loadNativeStopOrderIds(ctx)
                                stopOrders[symUpper] = stopReceipt.exchangeOrderId
                                AutopilotConfigStore.saveNativeStopOrderIds(ctx, stopOrders)
                                stopSuffix = " · Native SL @ ${Formatters.formatUsd(stopPrice)}"
                                repository.logMemory(
                                    "NATIVE_STOP_ARMED",
                                    symUpper,
                                    "Armed Kraken resting stop-loss ${stopReceipt.exchangeOrderId} @ ${Formatters.formatUsd(stopPrice)}."
                                )
                            }.onFailure {
                                AutopilotConfigStore.setManualEntriesHalted(ctx, true)
                                stopSuffix = " · STOP UNCONFIRMED · new entries paused"
                                repository.logMemory("STOP_UNCONFIRMED", symUpper, "Verify Kraken stop. New entries paused.")
                            }
                        }
                    }
                    val txt = "LIVE Adaptive $side [${receipt.route.shortBadge}]: ${Formatters.formatFiat(orderUsd, fiat, fx)} ${opp.symbol} · ID ${receipt.exchangeOrderId}$stopSuffix"
                    repository.logMemory(if (isBuy) "LIVE_AUTOPILOT_BUY" else "LIVE_AUTOPILOT_SELL", opp.symbol, txt)
                    repository.recordLiveAutopilotFill(
                        symbol = opp.symbol,
                        isBuy = isBuy,
                        notionalUsd = receipt.notionalUsd,
                        priceUsd = receipt.fillPriceUsd ?: priceUsd,
                        strategyId = strategyId,
                        reason = reason,
                        exchangeOrderId = receipt.exchangeOrderId
                    )
                    // Daily notional cap is a buy budget — do not burn it on protective sells.
                    if (isBuy) repository.recordAutopilotNotional(receipt.notionalUsd)
                    _tradeState.update { st -> st.copy(recentLiveReceipts = (listOf(receipt) + st.recentLiveReceipts).take(12)) }
                    txt
                },
                onFailure = { err ->
                    if (err is com.example.domain.engine.UnconfirmedOrder) {
                        AutopilotConfigStore.setManualEntriesHalted(ctx, true)
                        repository.logMemory("KRAKEN_UNCONFIRMED", symUpper, "Verify order · ID ${err.id.orEmpty()}")
                        refreshLiveAccountBalance(silent = true)
                    }
                    if (releasedStop) {
                        AutopilotConfigStore.setManualEntriesHalted(ctx, true)
                        repository.logMemory("EXIT_FAILED", symUpper, "Stop canceled. Verify balance and protection immediately.")
                    }
                    val warning = if (releasedStop) " · STOP CANCELED · verify protection immediately" else ""
                    val errTxt = "LIVE Autopilot ${if (isBuy) "BUY" else "SELL"} note: ${err.message ?: "Rejected"}$warning"
                    repository.logMemory("LIVE_AUTOPILOT_ERR", opp.symbol, errTxt)
                    errTxt
                }
            )
        }
        return if (isBuy) {
            repository.executePaperBuy(opp.symbol, orderUsd, priceUsd, strategyId, reason).fold(
                { "Adaptive BUY [${opp.exchangeName} · ${fiat.code}]: ${Formatters.formatFiat(orderUsd, fiat, fx)} ${opp.symbol} via ${opp.recommendedStrategy.title}" },
                { it.message ?: "Buy blocked" }
            )
        } else {
            repository.executePaperSell(opp.symbol, orderUsd, priceUsd, strategyId, reason).fold(
                { "Adaptive SELL [${opp.exchangeName} · ${fiat.code}]: ${Formatters.formatFiat(orderUsd, fiat, fx)} ${opp.symbol} via ${opp.recommendedStrategy.title}" },
                { it.message ?: "Sell blocked" }
            )
        }
    }

    // --- Arbitrage Actions ---

    fun updateArbitrageParams(symbol: String? = null, mode: ArbitrageMode? = null, notionalUsd: Double? = null, minSpreadBps: Double? = null, onlyQualified: Boolean? = null) {
        _arbitrageState.update {
            it.copy(
                symbol = symbol ?: it.symbol,
                mode = mode ?: it.mode,
                tradeNotionalUsd = notionalUsd ?: it.tradeNotionalUsd,
                minSpreadBps = minSpreadBps ?: it.minSpreadBps,
                onlyQualified = onlyQualified ?: it.onlyQualified,
                bannerMessage = null
            )
        }
        if (symbol != null || mode != null) scanArbitrage()
    }

    fun scanArbitrage() {
        viewModelScope.launch {
            val st = _arbitrageState.value
            _arbitrageState.update { it.copy(isScanning = true, error = null) }
            try {
                val books = if (st.mode == ArbitrageMode.DEMO) {
                    val refPx = currentPriceFor(st.symbol) ?: when (st.symbol) {
                        "BTC" -> 86500.0
                        "ETH" -> 3100.0
                        "SOL" -> 195.0
                        else -> 50.0
                    }
                    ArbitrageEngine.buildSyntheticDemoBooks(st.symbol, refPx)
                } else {
                    apiClient.fetchPublicOrderBooks(st.symbol)
                }

                if (books.size < 2) {
                    _arbitrageState.update {
                        it.copy(
                            isScanning = false,
                            opportunities = emptyList(),
                            activeVenuesCount = books.size,
                            error = "Fewer than 2 exchange order books responded for ${st.symbol}/USD. Try BTC, ETH, or SOL, or switch to Demo mode."
                        )
                    }
                    return@launch
                }

                val invList = _vaultState.value.arbitrageInventory
                val usdBal = invList.filter { it.asset == "USD" }.associate { it.venue to it.balance }
                val coinBal = invList.filter { it.asset != "USD" }.associate { it.venueAssetKey to it.balance }

                val results = ArbitrageEngine.scanBooks(
                    symbol = st.symbol,
                    books = books,
                    tradeNotionalUsd = st.tradeNotionalUsd,
                    venueUsdBalances = usdBal,
                    venueCoinBalances = coinBal,
                    minSpreadBps = st.minSpreadBps
                )
                _arbitrageState.update {
                    it.copy(
                        isScanning = false,
                        opportunities = results,
                        activeVenuesCount = books.size,
                        error = null
                    )
                }
            } catch (e: Exception) {
                _arbitrageState.update {
                    it.copy(isScanning = false, error = e.localizedMessage ?: "Arbitrage scan failed")
                }
            }
        }
    }

    fun executeArbitrageOpportunity(opp: ArbitrageOpportunity) {
        viewModelScope.launch {
            val res = repository.executePaperArbitrage(opp)
            _arbitrageState.update {
                it.copy(bannerMessage = res.fold({ ok -> ok }, { err -> err.message ?: "Blocked" }))
            }
            scanArbitrage()
        }
    }

    fun resetArbitrageInventory() {
        viewModelScope.launch {
            repository.resetArbitrageInventory()
            _arbitrageState.update { it.copy(bannerMessage = "Venue paper inventories reset to starter balances.") }
            scanArbitrage()
        }
    }

    // --- Labs & Screeners ---

    fun scanBreakouts() {
        viewModelScope.launch {
            _labsState.update { it.copy(breakoutLoading = true, breakoutError = null) }
            try {
                val topSymbols = listOf("BTC", "ETH", "SOL", "XRP", "AVAX", "LINK", "ADA", "LTC")
                val pairs = topSymbols.map { sym ->
                    async {
                        val c = apiClient.fetchCandles(sym, ChartTimeframe.H1).getOrNull()
                        if (c != null) sym to c else null
                    }
                }.awaitAll().filterNotNull().toMap()
                val candidates = TechnicalEngine.findBreakouts(pairs)
                _labsState.update {
                    it.copy(breakoutCandidates = candidates, breakoutLoading = false)
                }
            } catch (e: Exception) {
                _labsState.update {
                    it.copy(breakoutLoading = false, breakoutError = e.localizedMessage ?: "Breakout scan failed")
                }
            }
        }
    }

    fun searchDexPairs(query: String) {
        viewModelScope.launch {
            _labsState.update { it.copy(dexQuery = query, dexResults = UiState.Loading) }
            apiClient.searchDexPairs(query)
                .onSuccess { pairs ->
                    _labsState.update { it.copy(dexResults = UiState.Success(pairs)) }
                }
                .onFailure { err ->
                    _labsState.update {
                        it.copy(dexResults = UiState.Error(err.localizedMessage ?: "DEX Screener query failed"))
                    }
                }
        }
    }

    fun analyzeResearchCoin(symbol: String) {
        val clean = symbol.trim().uppercase()
        viewModelScope.launch {
            _labsState.update { it.copy(researchSymbol = clean, researchProjection = UiState.Loading) }
            apiClient.fetchCandles(clean, ChartTimeframe.H1)
                .onSuccess { candles ->
                    val proj = TechnicalEngine.project24h(clean, candles)
                    _labsState.update { it.copy(researchProjection = UiState.Success(proj)) }
                }
                .onFailure { err ->
                    _labsState.update {
                        it.copy(researchProjection = UiState.Error(err.localizedMessage ?: "Could not project $clean"))
                    }
                }
        }
    }

    fun selectDcaSymbol(symbol: String) {
        val clean = symbol.trim().uppercase()
        viewModelScope.launch {
            val existing = (_marketsState.value.tickersState as? UiState.Success)?.data
                ?.firstOrNull { it.symbol.equals(clean, ignoreCase = true) && it.priceUsd > 0.0 }
            _labsState.update {
                it.copy(
                    dcaSymbol = clean,
                    dcaLiveTicker = existing ?: it.dcaLiveTicker?.takeIf { t -> t.symbol.equals(clean, ignoreCase = true) },
                    dcaLoading = true
                )
            }
            apiClient.fetchKrakenLiveTicker(clean)
                .onSuccess { liveTicker ->
                    _labsState.update {
                        if (it.dcaSymbol.equals(clean, ignoreCase = true)) {
                            it.copy(dcaLiveTicker = liveTicker, dcaLoading = false)
                        } else it
                    }
                }
                .onFailure {
                    _labsState.update {
                        if (it.dcaSymbol.equals(clean, ignoreCase = true)) {
                            it.copy(dcaLoading = false)
                        } else it
                    }
                }
        }
    }

    fun saveToWatchlist(symbol: String, projected24h: Double, regime: String, notes: String) {
        viewModelScope.launch {
            repository.saveWatchlistItem(symbol, projected24h, regime, notes)
        }
    }

    // --- Research Screener, Custom Watchlists (Cloud-Synced), Price/RSI Push Alerts & Home Widgets ---

    private fun initWatchlistsAlertsAndWidgets() {
        val ctx = getApplication<Application>().applicationContext
        val watchlists = com.example.core.WatchlistAndAlertStore.loadWatchlists(ctx)
        val alerts = com.example.core.WatchlistAndAlertStore.loadAlerts(ctx)
        val history = com.example.core.WatchlistAndAlertStore.loadTriggerHistory(ctx)
        val pinned = com.example.widget.LgWidgetDataStore.loadPinnedSymbols(ctx)
        val autopilotCfg = AutopilotConfigStore.loadConfig(ctx)
        val rebalanceTargets = RebalancerTargetStore.loadTargets(ctx)
        val rebalanceDrift = RebalancerTargetStore.loadDriftThreshold(ctx)
        val bgEnabled = com.example.core.AutopilotForegroundService.isBackgroundEnabledPref(ctx)
        val paperOrders = com.example.domain.engine.PaperOpenOrderStore.loadOrders(ctx)
        val profiles = com.example.domain.engine.PortfolioProfileStore.loadProfiles(ctx)
        val activeProfileId = com.example.domain.engine.PortfolioProfileStore.loadActiveProfileId(ctx)
        _tradeState.update {
            it.copy(
                autopilotConfig = autopilotCfg,
                backgroundAutopilotEnabled = bgEnabled,
                backgroundServiceRunning = com.example.core.AutopilotForegroundService.isRunning.value,
                backgroundServiceStatus = com.example.core.AutopilotForegroundService.statusText.value,
                openOrders = paperOrders,
                portfolioProfiles = profiles,
                activeProfileId = activeProfileId
            )
        }
        _labsState.update {
            it.copy(
                customWatchlists = watchlists,
                priceRsiAlerts = alerts,
                alertHistory = history,
                widgetPinnedSymbols = pinned,
                rebalanceTargets = rebalanceTargets,
                rebalanceDriftThresholdPct = rebalanceDrift
            )
        }
        viewModelScope.launch {
            com.example.core.AutopilotForegroundService.isRunning.collect { running ->
                _tradeState.update { it.copy(backgroundServiceRunning = running) }
            }
        }
        viewModelScope.launch {
            com.example.core.AutopilotForegroundService.statusText.collect { status ->
                _tradeState.update {
                    it.copy(
                        backgroundServiceStatus = status,
                        backgroundAutopilotEnabled = com.example.core.AutopilotForegroundService.isBackgroundEnabledPref(ctx)
                    )
                }
            }
        }
        com.example.core.AlertNotificationManager.ensureChannel(ctx)
        com.example.core.AlertNotificationManager.scheduleBackgroundAlertMonitor(ctx)
        // Auto-ensure background Autopilot & Optimizer Scanner stays running on app launch if previously armed.
        viewModelScope.launch {
            val persistedArmed = com.example.core.AutopilotForegroundService.isAutopilotArmedPref(ctx)
            val dbAcct = runCatching { db.appDao().observeAccount().first() }.getOrNull()
            val shouldRun = dbAcct?.autopilotRunning == true || persistedArmed
            if (shouldRun) {
                if (dbAcct != null && !dbAcct.autopilotRunning && persistedArmed) {
                    // DB says manually paused -> respect manual pause
                    com.example.core.AutopilotForegroundService.setAutopilotArmedPref(ctx, false)
                } else {
                    com.example.core.AutopilotForegroundService.setAutopilotArmedPref(ctx, true)
                    if (bgEnabled && !com.example.core.AutopilotForegroundService.isRunning.value) {
                        val activeProf = profiles.firstOrNull { it.id == activeProfileId }
                        com.example.core.AutopilotForegroundService.start(
                            context = ctx,
                            executionMode = _tradeState.value.executionMode,
                            route = _tradeState.value.liveExecutionRoute,
                            profileName = activeProf?.name ?: "Balanced Core"
                        )
                    }
                }
            }
        }
        refreshAutopilotTelemetrySnapshot()
    }

    private fun syncHomeScreenWidgets(tickers: List<MarketTicker>) {
        val ctx = getApplication<Application>().applicationContext
        val vault = _vaultState.value
        com.example.widget.LgWidgetDataStore.updatePortfolioAndQuotes(
            context = ctx,
            totalEquityUsd = vault.totalPortfolioEquityUsd,
            dailyPnlUsd = vault.dailyPnlUsd,
            dailyPnlPct = vault.dailyPnlPct,
            holdingsCount = vault.holdings.size,
            tickers = tickers
        )
        com.example.widget.LgPortfolioWidgetProvider.refreshAll(ctx)
        com.example.widget.LgTickerWatchWidgetProvider.refreshAll(ctx)
    }

    private fun evaluateAlertsSilently(tickers: List<MarketTicker>) {
        val ctx = getApplication<Application>().applicationContext
        val currentAlerts = _labsState.value.priceRsiAlerts
        if (currentAlerts.none { it.enabled }) return
        val map = LinkedHashMap<String, MarketTicker>()
        _labsState.value.screenerTickers.forEach { map[it.symbol.uppercase()] = it }
        tickers.forEach { map[it.symbol.uppercase()] = it }
        val outcome = com.example.core.WatchlistAndAlertStore.evaluateAlerts(
            alerts = currentAlerts,
            tickersBySymbol = map
        )
        if (outcome.triggeredEvents.isNotEmpty()) {
            com.example.core.WatchlistAndAlertStore.saveAlerts(ctx, outcome.updatedAlerts)
            com.example.core.WatchlistAndAlertStore.appendTriggerHistory(ctx, outcome.triggeredEvents)
            com.example.core.AlertNotificationManager.postAlertEvents(ctx, outcome.triggeredEvents)
            _labsState.update {
                it.copy(
                    priceRsiAlerts = outcome.updatedAlerts,
                    alertHistory = com.example.core.WatchlistAndAlertStore.loadTriggerHistory(ctx),
                    alertBannerMessage = "Triggered ${outcome.triggeredEvents.size} alert(s): ${outcome.triggeredEvents.first().title}"
                )
            }
        }
    }

    fun refreshKrakenScreener() {
        viewModelScope.launch {
            _labsState.update { it.copy(screenerLoading = true, screenerError = null) }
            val catalogSymbols = com.example.core.ExchangeCoinCatalogStore.snapshot.allKrakenEnabledSymbols()
            val existingTickers = (_marketsState.value.tickersState as? UiState.Success)?.data.orEmpty()
            val mergedSymbols = LinkedHashSet<String>().apply {
                existingTickers.forEach { add(it.symbol.uppercase()) }
                _labsState.value.customWatchlists.flatMap { it.symbols }.forEach { add(it.uppercase()) }
                catalogSymbols.take(100).forEach { add(it.uppercase()) }
            }.toList().take(100)

            apiClient.fetchKrakenBulkTickers(mergedSymbols)
                .onSuccess { fetched ->
                    val existingBySym = existingTickers.associateBy { it.symbol.uppercase() }
                    val enriched = fetched.map { t ->
                        val existing = existingBySym[t.symbol.uppercase()]
                        if (existing != null && existing.hourlyPrices.size >= 15) {
                            t.copy(hourlyPrices = existing.hourlyPrices)
                        } else {
                            t
                        }
                    }
                    val finalMap = LinkedHashMap<String, MarketTicker>()
                    existingTickers.forEach { finalMap[it.symbol.uppercase()] = it }
                    enriched.forEach { finalMap[it.symbol.uppercase()] = it }
                    val allList = finalMap.values.toList()
                    _labsState.update {
                        it.copy(
                            screenerTickers = allList,
                            screenerLoading = false,
                            screenerError = null,
                            screenerUpdatedAtMs = System.currentTimeMillis()
                        )
                    }
                    evaluateAlertsSilently(allList)
                }
                .onFailure { err ->
                    _labsState.update {
                        it.copy(
                            screenerLoading = false,
                            screenerError = err.localizedMessage ?: "Kraken Screener refresh failed"
                        )
                    }
                }
        }
    }

    fun createCustomWatchlist(name: String, initialSymbols: List<String>, firebaseUserId: String?) {
        val cleanName = name.trim().take(60)
        if (cleanName.isBlank()) return
        val ctx = getApplication<Application>().applicationContext
        val id = "wl_${cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "_").take(24)}_${System.currentTimeMillis() % 10000}"
        val wl = com.example.core.CustomWatchlist(
            id = id,
            name = cleanName,
            symbols = initialSymbols.map { it.trim().uppercase() }.filter { it.isNotBlank() }.distinct(),
            pinnedToWidget = false,
            updatedAtMs = System.currentTimeMillis()
        )
        val updated = _labsState.value.customWatchlists + wl
        com.example.core.WatchlistAndAlertStore.saveWatchlists(ctx, updated)
        _labsState.update { it.copy(customWatchlists = updated) }
        syncWatchlistToFirestore(wl, firebaseUserId)
    }

    fun deleteCustomWatchlist(watchlistId: String, firebaseUserId: String?) {
        val ctx = getApplication<Application>().applicationContext
        val updated = _labsState.value.customWatchlists.filterNot { it.id == watchlistId }
        com.example.core.WatchlistAndAlertStore.saveWatchlists(ctx, updated)
        _labsState.update { it.copy(customWatchlists = updated) }
        if (!firebaseUserId.isNullOrBlank()) {
            viewModelScope.launch {
                runCatching {
                    com.example.data.remote.CloudSyncRepository(ctx)
                        .deleteWatchlist(firebaseUserId, watchlistId)
                }
            }
        }
    }

    fun toggleCoinInWatchlist(watchlistId: String, symbol: String, firebaseUserId: String?) {
        val cleanSym = symbol.trim().uppercase()
        if (cleanSym.isBlank()) return
        val ctx = getApplication<Application>().applicationContext
        var target: com.example.core.CustomWatchlist? = null
        val updated = _labsState.value.customWatchlists.map { wl ->
            if (wl.id != watchlistId) wl
            else {
                val nextSyms = if (wl.symbols.any { it.equals(cleanSym, ignoreCase = true) }) {
                    wl.symbols.filterNot { it.equals(cleanSym, ignoreCase = true) }
                } else {
                    (wl.symbols + cleanSym).distinct()
                }
                val copy = wl.copy(symbols = nextSyms, updatedAtMs = System.currentTimeMillis())
                target = copy
                copy
            }
        }
        com.example.core.WatchlistAndAlertStore.saveWatchlists(ctx, updated)
        _labsState.update { it.copy(customWatchlists = updated) }
        target?.let { wl ->
            syncWatchlistToFirestore(wl, firebaseUserId)
            if (wl.pinnedToWidget && wl.symbols.isNotEmpty()) {
                updateWidgetPinnedSymbols(wl.symbols.take(4))
            }
        }
    }

    fun pinWatchlistToWidget(watchlistId: String, firebaseUserId: String?) {
        val ctx = getApplication<Application>().applicationContext
        var pinnedList: com.example.core.CustomWatchlist? = null
        val updated = _labsState.value.customWatchlists.map { wl ->
            val isTarget = wl.id == watchlistId
            val copy = wl.copy(pinnedToWidget = isTarget, updatedAtMs = System.currentTimeMillis())
            if (isTarget) pinnedList = copy
            copy
        }
        com.example.core.WatchlistAndAlertStore.saveWatchlists(ctx, updated)
        _labsState.update { it.copy(customWatchlists = updated) }
        pinnedList?.let { wl ->
            if (wl.symbols.isNotEmpty()) {
                updateWidgetPinnedSymbols(wl.symbols.take(4))
            }
        }
        updated.forEach { syncWatchlistToFirestore(it, firebaseUserId) }
    }

    fun syncCloudWatchlistsAndAlerts(firebaseUserId: String) {
        if (firebaseUserId.isBlank()) return
        val ctx = getApplication<Application>().applicationContext
        viewModelScope.launch {
            val cloudRepo = runCatching { com.example.data.remote.CloudSyncRepository(ctx) }.getOrNull() ?: return@launch
            // Push local watchlists & alerts up to Firestore so cross-device state is always fresh
            _labsState.value.customWatchlists.forEach { wl ->
                cloudRepo.saveWatchlist(
                    userId = firebaseUserId,
                    watchlistId = wl.id,
                    watchlist = com.example.data.remote.CloudWatchlist(
                        userId = firebaseUserId,
                        name = wl.name,
                        symbolsCsv = wl.symbols.joinToString(","),
                        pinnedToWidget = wl.pinnedToWidget
                    )
                )
            }
            _labsState.value.priceRsiAlerts.forEach { rule ->
                cloudRepo.savePriceAlert(
                    userId = firebaseUserId,
                    alertId = rule.id,
                    alert = com.example.data.remote.CloudPriceAlert(
                        userId = firebaseUserId,
                        symbol = rule.symbol,
                        direction = rule.direction.code,
                        targetPriceUsd = rule.threshold.coerceAtLeast(0.000001),
                        enabled = rule.enabled
                    )
                )
            }
            _labsState.update { it.copy(alertBannerMessage = "Synced watchlists & alerts to Firebase Cloud.") }
        }
    }

    private fun syncWatchlistToFirestore(wl: com.example.core.CustomWatchlist, firebaseUserId: String?) {
        if (firebaseUserId.isNullOrBlank()) return
        val ctx = getApplication<Application>().applicationContext
        viewModelScope.launch {
            runCatching {
                com.example.data.remote.CloudSyncRepository(ctx).saveWatchlist(
                    userId = firebaseUserId,
                    watchlistId = wl.id,
                    watchlist = com.example.data.remote.CloudWatchlist(
                        userId = firebaseUserId,
                        name = wl.name,
                        symbolsCsv = wl.symbols.joinToString(","),
                        pinnedToWidget = wl.pinnedToWidget
                    )
                )
            }
        }
    }

    fun addPriceRsiAlert(
        symbol: String,
        direction: com.example.core.AlertDirection,
        threshold: Double,
        firebaseUserId: String?
    ) {
        val cleanSym = symbol.trim().uppercase()
        if (cleanSym.isBlank() || threshold <= 0.0 || !threshold.isFinite()) return
        val ctx = getApplication<Application>().applicationContext
        val id = "${cleanSym}_${direction.code}_${System.currentTimeMillis() % 100000}"
        val rule = com.example.core.PriceRsiAlertRule(
            id = id,
            symbol = cleanSym,
            direction = direction,
            threshold = threshold,
            enabled = true,
            createdAtMs = System.currentTimeMillis()
        )
        val updated = listOf(rule) + _labsState.value.priceRsiAlerts
        com.example.core.WatchlistAndAlertStore.saveAlerts(ctx, updated)
        com.example.core.AlertNotificationManager.scheduleBackgroundAlertMonitor(ctx)
        _labsState.update {
            it.copy(
                priceRsiAlerts = updated,
                alertBannerMessage = "Alert armed: ${rule.formatRuleDescription()}"
            )
        }
        if (!firebaseUserId.isNullOrBlank()) {
            viewModelScope.launch {
                runCatching {
                    com.example.data.remote.CloudSyncRepository(ctx).savePriceAlert(
                        userId = firebaseUserId,
                        alertId = rule.id,
                        alert = com.example.data.remote.CloudPriceAlert(
                            userId = firebaseUserId,
                            symbol = rule.symbol,
                            direction = rule.direction.code,
                            targetPriceUsd = rule.threshold.coerceAtLeast(0.000001),
                            enabled = rule.enabled
                        )
                    )
                }
            }
        }
    }

    fun togglePriceRsiAlert(alertId: String, enabled: Boolean, firebaseUserId: String?) {
        val ctx = getApplication<Application>().applicationContext
        var changed: com.example.core.PriceRsiAlertRule? = null
        val updated = _labsState.value.priceRsiAlerts.map { r ->
            if (r.id == alertId) {
                val c = r.copy(enabled = enabled)
                changed = c
                c
            } else r
        }
        com.example.core.WatchlistAndAlertStore.saveAlerts(ctx, updated)
        _labsState.update { it.copy(priceRsiAlerts = updated) }
        if (!firebaseUserId.isNullOrBlank() && changed != null) {
            val c = changed!!
            viewModelScope.launch {
                runCatching {
                    com.example.data.remote.CloudSyncRepository(ctx).savePriceAlert(
                        userId = firebaseUserId,
                        alertId = c.id,
                        alert = com.example.data.remote.CloudPriceAlert(
                            userId = firebaseUserId,
                            symbol = c.symbol,
                            direction = c.direction.code,
                            targetPriceUsd = c.threshold.coerceAtLeast(0.000001),
                            enabled = c.enabled
                        )
                    )
                }
            }
        }
    }

    fun deletePriceRsiAlert(alertId: String, firebaseUserId: String?) {
        val ctx = getApplication<Application>().applicationContext
        val updated = _labsState.value.priceRsiAlerts.filterNot { it.id == alertId }
        com.example.core.WatchlistAndAlertStore.saveAlerts(ctx, updated)
        _labsState.update { it.copy(priceRsiAlerts = updated) }
        if (!firebaseUserId.isNullOrBlank()) {
            viewModelScope.launch {
                runCatching {
                    com.example.data.remote.CloudSyncRepository(ctx).deletePriceAlert(firebaseUserId, alertId)
                }
            }
        }
    }

    fun evaluateAlertsNow() {
        val ctx = getApplication<Application>().applicationContext
        val alerts = _labsState.value.priceRsiAlerts
        if (alerts.none { it.enabled }) {
            _labsState.update { it.copy(alertBannerMessage = "Add or enable at least one alert to evaluate.") }
            return
        }
        viewModelScope.launch {
            _labsState.update { it.copy(alertsEvaluating = true, alertBannerMessage = null) }
            val neededSymbols = alerts.filter { it.enabled }.map { it.symbol }.distinct()
            val fetched = apiClient.fetchKrakenBulkTickers(neededSymbols).getOrDefault(emptyList())
            val map = LinkedHashMap<String, MarketTicker>()
            (_marketsState.value.tickersState as? UiState.Success)?.data.orEmpty().forEach { map[it.symbol.uppercase()] = it }
            _labsState.value.screenerTickers.forEach { map[it.symbol.uppercase()] = it }
            fetched.forEach { live ->
                val prev = map[live.symbol.uppercase()]
                map[live.symbol.uppercase()] = if (prev != null && prev.hourlyPrices.size >= 15) {
                    live.copy(hourlyPrices = prev.hourlyPrices)
                } else live
            }
            val outcome = com.example.core.WatchlistAndAlertStore.evaluateAlerts(
                alerts = alerts,
                tickersBySymbol = map,
                ignoreCooldown = true
            )
            if (outcome.triggeredEvents.isNotEmpty()) {
                com.example.core.WatchlistAndAlertStore.saveAlerts(ctx, outcome.updatedAlerts)
                com.example.core.WatchlistAndAlertStore.appendTriggerHistory(ctx, outcome.triggeredEvents)
                com.example.core.AlertNotificationManager.postAlertEvents(ctx, outcome.triggeredEvents)
                _labsState.update {
                    it.copy(
                        priceRsiAlerts = outcome.updatedAlerts,
                        alertHistory = com.example.core.WatchlistAndAlertStore.loadTriggerHistory(ctx),
                        alertsEvaluating = false,
                        alertBannerMessage = "Fired ${outcome.triggeredEvents.size} push alert(s) against live Kraken data!"
                    )
                }
            } else {
                _labsState.update {
                    it.copy(
                        alertsEvaluating = false,
                        alertBannerMessage = "Checked ${neededSymbols.size} live Kraken coin(s) — no alert thresholds crossed yet."
                    )
                }
            }
        }
    }

    fun sendTestAlertNotification() {
        val ctx = getApplication<Application>().applicationContext
        val btc = (_marketsState.value.tickersState as? UiState.Success)?.data
            ?.firstOrNull { it.symbol.equals("BTC", ignoreCase = true) }
        val body = if (btc != null && btc.priceUsd > 0.0) {
            "Kraken Live · BTC ${com.example.core.Formatters.formatUsd(btc.priceUsd)} (${com.example.core.Formatters.formatPct(btc.change24hPct)} 24h)"
        } else {
            "LG Digital Push Alerts are active and monitoring Kraken markets."
        }
        val sent = com.example.core.AlertNotificationManager.postAlertNotification(
            context = ctx,
            notificationId = 9001,
            title = "LG Digital Alert System Ready",
            body = body
        )
        _labsState.update {
            it.copy(
                alertBannerMessage = if (sent) "Test notification sent to your Android status bar."
                else "Enable Android notification permission above to receive push alerts."
            )
        }
    }

    fun updateWidgetPinnedSymbols(symbols: List<String>) {
        val ctx = getApplication<Application>().applicationContext
        val cleaned = symbols.map { it.trim().uppercase() }.filter { it.isNotBlank() }.distinct().take(4)
        if (cleaned.isEmpty()) return
        com.example.widget.LgWidgetDataStore.savePinnedSymbols(ctx, cleaned)
        _labsState.update { it.copy(widgetPinnedSymbols = cleaned) }
        viewModelScope.launch {
            val live = apiClient.fetchKrakenBulkTickers(cleaned).getOrDefault(emptyList())
            val existing = (_marketsState.value.tickersState as? UiState.Success)?.data.orEmpty()
            syncHomeScreenWidgets(existing + live)
        }
    }

    // --- Portfolio Rebalancer & Drift Planner (#3) ---

    fun updateRebalanceTargets(targets: List<RebalanceTargetAllocation>) {
        if (targets.isEmpty()) return
        val ctx = getApplication<Application>().applicationContext
        RebalancerTargetStore.saveTargets(ctx, targets)
        _labsState.update {
            it.copy(
                rebalanceTargets = targets,
                rebalanceStatusMessage = null
            )
        }
    }

    fun updateRebalanceDriftThreshold(pct: Double) {
        val clamped = pct.coerceIn(1.0, 25.0)
        val ctx = getApplication<Application>().applicationContext
        RebalancerTargetStore.saveDriftThreshold(ctx, clamped)
        _labsState.update {
            it.copy(
                rebalanceDriftThresholdPct = clamped,
                rebalanceStatusMessage = null
            )
        }
    }

    fun executePaperRebalance() {
        viewModelScope.launch {
            val owner = "executePaperRebalance"
            if (!AutopilotConfigStore.tryAcquireCycleLock(owner)) {
                _labsState.update { it.copy(rebalanceStatusMessage = "Order cycle busy. Rebalance skipped.") }
                return@launch
            }
            try {
            if (_labsState.value.rebalanceInProgress) return@launch
            _labsState.update {
                it.copy(
                    rebalanceInProgress = true,
                    rebalanceStatusMessage = "Fetching live Kraken spot prices & executing SELL-first, BUY-second rebalance..."
                )
            }
            try {
                val targets = _labsState.value.rebalanceTargets
                require(ExecutionChecks.validTargets(targets.map { it.symbol to it.targetPct })) {
                    "Choose unique, nonnegative target weights totaling 100%."
                }
                val driftPct = _labsState.value.rebalanceDriftThresholdPct
                val allSymbols = LinkedHashSet<String>().apply {
                    targets.map { it.symbol.uppercase() }.filter { it != "USD" }.forEach { add(it) }
                    _vaultState.value.holdings.map { it.symbol.uppercase() }.forEach { add(it) }
                }.toList()

                val liveFetched = apiClient.fetchKrakenBulkTickers(allSymbols).getOrDefault(emptyList())
                val mergedMap = LinkedHashMap<String, MarketTicker>()
                (_marketsState.value.tickersState as? UiState.Success)?.data.orEmpty().forEach {
                    mergedMap[it.symbol.uppercase()] = it
                }
                _labsState.value.screenerTickers.forEach { mergedMap[it.symbol.uppercase()] = it }
                liveFetched.forEach { mergedMap[it.symbol.uppercase()] = it }

                val summary = PortfolioRebalancerEngine.computeRebalancePlan(
                    vaultState = _vaultState.value,
                    tickers = mergedMap.values.toList(),
                    targets = targets,
                    driftThresholdPct = driftPct
                )

                val sells = summary.orders.filter { it.action == RebalanceActionType.SELL && it.livePriceUsd > 0.0 }
                val buys = summary.orders.filter { it.action == RebalanceActionType.BUY && it.livePriceUsd > 0.0 }

                if (sells.isEmpty() && buys.isEmpty()) {
                    _labsState.update {
                        it.copy(
                            rebalanceInProgress = false,
                            rebalanceStatusMessage = "Portfolio is already within your ${driftPct.toInt()}% drift band."
                        )
                    }
                    return@launch
                }

                var filledCount = 0
                var failedCount = 0
                var cashAvailable = _vaultState.value.account.usdBalance

                // 1. Execute all overweight SELLs first to free USD liquidity
                for (sell in sells) {
                    val notional = kotlin.math.abs(sell.deltaUsd)
                    val res = repository.executePaperSell(
                        symbol = sell.symbol,
                        notionalUsd = notional,
                        priceUsd = sell.livePriceUsd,
                        strategyId = "rebalancer_sell",
                        reason = "Portfolio Rebalance SELL (${"%.1f".format(sell.currentWeightPct)}% -> ${"%.1f".format(sell.targetWeightPct)}%)"
                    )
                    if (res.isSuccess) {
                        filledCount++
                        cashAvailable += notional * 0.999
                    } else {
                        failedCount++
                    }
                }

                // 2. Execute all underweight BUYs second using available cash
                for (buy in buys) {
                    val requested = kotlin.math.abs(buy.deltaUsd)
                    val spend = minOf(requested, cashAvailable * 0.998)
                    if (spend < 10.0) continue
                    val res = repository.executePaperBuy(
                        symbol = buy.symbol,
                        notionalUsd = spend,
                        priceUsd = buy.livePriceUsd,
                        strategyId = "rebalancer_buy",
                        reason = "Portfolio Rebalance BUY (${"%.1f".format(buy.currentWeightPct)}% -> ${"%.1f".format(buy.targetWeightPct)}%)"
                    )
                    if (res.isSuccess) {
                        filledCount++
                        cashAvailable = (cashAvailable - spend).coerceAtLeast(0.0)
                    } else {
                        failedCount++
                    }
                }

                val statusMsg = buildString {
                    append("Rebalance complete: filled $filledCount order(s)")
                    if (failedCount > 0) append(" ($failedCount skipped)")
                    append(" across ${sells.size} SELL & ${buys.size} BUY leg(s).")
                }
                repository.logMemory("PORTFOLIO_REBALANCE", "PORTFOLIO", statusMsg)
                _labsState.update {
                    it.copy(
                        rebalanceInProgress = false,
                        rebalanceStatusMessage = statusMsg
                    )
                }
                refreshAutopilotTelemetrySnapshot()
                syncHomeScreenWidgets(mergedMap.values.toList())
            } catch (e: Exception) {
                _labsState.update {
                    it.copy(
                        rebalanceInProgress = false,
                        rebalanceStatusMessage = "Rebalance error: ${e.localizedMessage ?: "Unknown error"}"
                    )
                }
            }
            } finally {
                AutopilotConfigStore.releaseCycleLock(owner)
            }
        }
    }

    /**
     * Executes a LIVE Kraken Pro SELL-first, BUY-second portfolio rebalance using the user's real synced
     * Kraken spot balances, bounded by the active RiskProfile per-order safety cap.
     */
    fun executeLiveKrakenRebalance() {
        viewModelScope.launch {
            val owner = "executeLiveKrakenRebalance"
            if (!AutopilotConfigStore.tryAcquireCycleLock(owner)) {
                _labsState.update { it.copy(rebalanceStatusMessage = "Order cycle busy. Rebalance skipped.") }
                return@launch
            }
            try {
            if (_labsState.value.rebalanceInProgress) return@launch
            _labsState.update {
                it.copy(
                    rebalanceInProgress = true,
                    rebalanceStatusMessage = "Checking Kraken balances. Sales and purchases require separate reviews."
                )
            }
            try {
                val ctx = getApplication<Application>().applicationContext
                val rebalanceGeneration = credentialGeneration
                val targetRoute = _tradeState.value.liveExecutionRoute
                val targetExchange = when (targetRoute) {
                    LiveExecutionRoute.KRAKEN_DIRECT -> ConnectedExchange.KRAKEN
                    LiveExecutionRoute.COINBASE_DIRECT -> ConnectedExchange.COINBASE
                    LiveExecutionRoute.NDAX_DIRECT -> ConnectedExchange.NDAX
                    else -> ConnectedExchange.KRAKEN
                }
                fun canRebalance(): Boolean {
                    val current = _tradeState.value
                    return rebalanceGeneration == credentialGeneration && current.executionMode == ExecutionMode.LIVE &&
                        current.liveExecutionRoute == targetRoute &&
                        targetRoute.supported &&
                        !AutopilotConfigStore.isManualEntriesHalted(ctx) &&
                        !current.autopilotTelemetry.drawdownLockActive &&
                        !_vaultState.value.account.autopilotRunning
                }
                check(canRebalance()) { "Rebalance unavailable. Check live ${targetRoute.shortBadge} mode, Autopilot and risk locks." }
                val creds = credentialStore.getCredentials()
                val targets = _labsState.value.rebalanceTargets
                require(ExecutionChecks.validTargets(targets.map { it.symbol to it.targetPct })) {
                    "Choose unique, nonnegative target weights totaling 100%."
                }
                val driftPct = _labsState.value.rebalanceDriftThresholdPct
                val acct = _vaultState.value.account
                val risk = RiskProfile.entries.firstOrNull { it.label == acct.riskProfile } ?: RiskProfile.MEDIUM

                val preSymbols = LinkedHashSet<String>().apply {
                    targets.map { it.symbol.uppercase() }.filter { it != "USD" }.forEach { add(it) }
                    _tradeState.value.liveAccountSnapshot?.holdings?.forEach { add(it.symbol.uppercase()) }
                }.toList()

                val liveFetched = apiClient.fetchKrakenBulkTickers(preSymbols).getOrDefault(emptyList())
                val mergedMap = LinkedHashMap<String, MarketTicker>()
                (_marketsState.value.tickersState as? UiState.Success)?.data.orEmpty().forEach {
                    mergedMap[it.symbol.uppercase()] = it
                }
                _labsState.value.screenerTickers.forEach { mergedMap[it.symbol.uppercase()] = it }
                liveFetched.forEach { mergedMap[it.symbol.uppercase()] = it }

                val spotPriceMap = mergedMap.mapValues { it.value.priceUsd }
                val freshSnap = liveTradingClient.fetchLiveAccountBalance(
                    route = targetRoute,
                    stored = creds,
                    spotPricesUsd = spotPriceMap,
                    usdToCadRate = apiClient.optimizerFxRate()
                ).getOrElse { err ->
                    _labsState.update {
                        it.copy(
                            rebalanceInProgress = false,
                            rebalanceStatusMessage = "Live ${targetRoute.shortBadge} sync failed: ${err.message ?: "Check API keys in Exchange Configuration."}"
                        )
                    }
                    return@launch
                }

                if (!freshSnap.isConfigured || !freshSnap.isSynced || freshSnap.route != targetRoute) {
                    _labsState.update {
                        it.copy(
                            rebalanceInProgress = false,
                            rebalanceStatusMessage = "Connect ${targetRoute.shortBadge} API keys in Exchange Configuration to execute Live Rebalance."
                        )
                    }
                    return@launch
                }

                check(freshSnap.totalEquityUsd.isFinite() && freshSnap.totalEquityUsd > 0 &&
                    freshSnap.holdings.all { it.quantity == 0.0 || it.priceUsd.isFinite() && it.priceUsd > 0 }) {
                    "Incomplete ${targetRoute.shortBadge} valuation. No rebalance submitted."
                }
                check(canRebalance() && creds == _exchangeConfigState.value.credentials) { "Account changed. Refresh balances." }
                _tradeState.update { it.copy(liveAccountSnapshot = freshSnap) }

                val summary = PortfolioRebalancerEngine.computeLiveRebalancePlan(
                    liveSnapshot = freshSnap,
                    tickers = mergedMap.values.toList(),
                    targets = targets,
                    driftThresholdPct = driftPct
                )

                val sells = summary.orders.filter { it.action == RebalanceActionType.SELL && it.livePriceUsd > 0.0 }
                val buys = summary.orders.filter { it.action == RebalanceActionType.BUY && it.livePriceUsd > 0.0 }

                if (sells.isEmpty() && buys.isEmpty()) {
                    _labsState.update {
                        it.copy(
                            rebalanceInProgress = false,
                            rebalanceStatusMessage = "Live ${targetRoute.shortBadge} portfolio is already within your ${driftPct.toInt()}% drift threshold."
                        )
                    }
                    return@launch
                }

                var filledCount = 0
                var failedCount = 0
                var cashAvailable = freshSnap.availableCashUsd
                val receipts = mutableListOf<com.example.domain.models.LiveOrderReceipt>()

                // 1. Execute LIVE SELL legs first to unlock cash on the selected exchange
                for (sell in sells) {
                    if (failedCount > 0) break
                    val notional = if (RiskProfile.isUnlimited(risk.maxOrderUsd)) {
                        kotlin.math.abs(sell.deltaUsd)
                    } else {
                        minOf(kotlin.math.abs(sell.deltaUsd), risk.maxOrderUsd)
                    }
                    if (notional < 10.0) continue
                    if (!canRebalance() || System.currentTimeMillis() - freshSnap.syncedAtMs !in 0L..45_000L) {
                        failedCount++
                        break
                    }
                    val res = liveTradingClient.executeLiveOrder(
                        route = targetRoute,
                        connectedExchange = targetExchange,
                        symbol = sell.symbol,
                        isBuy = false,
                        notionalUsd = notional,
                        priceUsd = sell.livePriceUsd,
                        strategyId = "rebalancer_live_sell",
                        stored = creds
                    )
                    res.fold(
                        onSuccess = { receipt ->
                            filledCount++
                            receipts += receipt
                        },
                        onFailure = { failedCount++ }
                    )
                }

                // Never spend projected sale proceeds. A later review must use a fresh balance.
                val deferBuys = sells.isNotEmpty() && buys.isNotEmpty()

                // 2. Execute LIVE BUY legs second using unlocked + existing cash
                for (buy in buys) {
                    if (deferBuys || failedCount > 0) break
                    val requested = if (RiskProfile.isUnlimited(risk.maxOrderUsd)) {
                        kotlin.math.abs(buy.deltaUsd)
                    } else {
                        minOf(kotlin.math.abs(buy.deltaUsd), risk.maxOrderUsd)
                    }
                    val spend = ExecutionChecks.rebalanceSpend(requested, cashAvailable, freshSnap.totalEquityUsd)
                    if (spend < 10.0) continue
                    if (!canRebalance() || System.currentTimeMillis() - freshSnap.syncedAtMs !in 0L..45_000L) {
                        failedCount++
                        break
                    }
                    val res = liveTradingClient.executeLiveOrder(
                        route = targetRoute,
                        connectedExchange = targetExchange,
                        symbol = buy.symbol,
                        isBuy = true,
                        notionalUsd = spend,
                        priceUsd = buy.livePriceUsd,
                        strategyId = "rebalancer_live_buy",
                        stored = creds
                    )
                    res.fold(
                        onSuccess = { receipt ->
                            filledCount++
                            cashAvailable = (cashAvailable - spend * 1.01).coerceAtLeast(0.0)
                            receipts += receipt
                        },
                        onFailure = { failedCount++ }
                    )
                }

                val statusMsg = buildString {
                    append("LIVE Kraken Rebalance done: submitted $filledCount order(s)")
                    if (failedCount > 0) append(" · stopped early. Verify orders before retrying.")
                    if (deferBuys) append(" · buys deferred until a new balance and plan are reviewed.")
                    if (RiskProfile.isUnlimited(risk.maxOrderUsd)) {
                        append(" · No per-order notional cap.")
                    } else {
                        append(" · Risk cap $${risk.maxOrderUsd.toInt()}/leg.")
                    }
                }
                repository.logMemory("LIVE_KRAKEN_REBALANCE", "KRAKEN", statusMsg)
                _tradeState.update { st ->
                    st.copy(
                        recentLiveReceipts = (receipts + st.recentLiveReceipts).take(12),
                        statusBanner = statusMsg
                    )
                }
                _labsState.update {
                    it.copy(
                        rebalanceInProgress = false,
                        rebalanceStatusMessage = statusMsg
                    )
                }
                refreshLiveAccountBalance(silent = true)
            } catch (e: Exception) {
                _labsState.update {
                    it.copy(
                        rebalanceInProgress = false,
                        rebalanceStatusMessage = "Live Kraken Rebalance error: ${e.localizedMessage ?: "Unknown error"}"
                    )
                }
            }
            } finally {
                AutopilotConfigStore.releaseCycleLock(owner)
            }
        }
    }

    fun removeFromWatchlist(symbol: String) {
        viewModelScope.launch {
            repository.removeWatchlistItem(symbol)
        }
    }

    fun loadMiningQuotes() {
        viewModelScope.launch {
            _labsState.update { it.copy(miningQuotes = UiState.Loading) }
            apiClient.fetchMiningQuotes()
                .onSuccess { list ->
                    _labsState.update { it.copy(miningQuotes = UiState.Success(list)) }
                }
                .onFailure { err ->
                    _labsState.update {
                        it.copy(miningQuotes = UiState.Error(err.localizedMessage ?: "CoinSpectrum feed unreachable"))
                    }
                }
        }
    }

    fun selectNiceHashAlgorithm(algorithmCode: String) {
        val clean = algorithmCode.trim().uppercase()
        if (clean.isBlank()) return
        _labsState.update { it.copy(niceHash = it.niceHash.copy(selectedAlgorithm = clean)) }
        refreshNiceHashMarketplace(scanAllAlgorithms = false)
    }

    fun toggleNiceHashAutoPoll(enabled: Boolean) {
        niceHashPollJob?.cancel()
        niceHashPollJob = null
        _labsState.update { it.copy(niceHash = it.niceHash.copy(autoPollEnabled = enabled)) }
        if (enabled) {
            niceHashPollJob = viewModelScope.launch {
                while (isActive) {
                    refreshNiceHashMarketplace(scanAllAlgorithms = false)
                    delay(15_000L)
                }
            }
        }
    }

    fun refreshNiceHashMarketplace(scanAllAlgorithms: Boolean = false) {
        viewModelScope.launch {
            val selectedAlgo = _labsState.value.niceHash.selectedAlgorithm
            _labsState.update {
                it.copy(
                    niceHash = it.niceHash.copy(
                        isLoading = true,
                        isScanningAllAlgos = scanAllAlgorithms || it.niceHash.isScanningAllAlgos,
                        errorMessage = null
                    )
                )
            }

            val tickerList = (_marketsState.value.tickersState as? UiState.Success)?.data.orEmpty()
            val coinPrices = tickerList.associate { it.symbol.uppercase() to it.priceUsd }
            val coinChanges = tickerList.associate { it.symbol.uppercase() to it.change24hPct }
            val btcPrice = coinPrices["BTC"] ?: 95_000.0

            val ratesDeferred = async { niceHashClient.fetchGlobalAlgoRates() }
            val packagesDeferred = async { niceHashClient.fetchEasyMiningPackages(btcPrice, coinPrices) }
            val optimizerDeferred = async { niceHashClient.scanNiceHashProfitOptimizer(limit = 10) }

            val ratesMap = ratesDeferred.await().getOrElse { _labsState.value.niceHash.algoRates }
            val bookResult = niceHashClient.fetchOrderBookAnalysis(selectedAlgo, ratesMap)
            val packagesResult = packagesDeferred.await()
            val optimizerResult = optimizerDeferred.await()

            val spreads = if (scanAllAlgorithms || _labsState.value.niceHash.multiAlgoSpreads.isEmpty()) {
                niceHashClient.scanTopAlgorithmSpreads(ratesMap)
            } else {
                _labsState.value.niceHash.multiAlgoSpreads
            }
            val spikeOpps = niceHashClient.buildCoinSpikeOpportunities(
                spreads = spreads,
                spotPricesBySymbol = coinPrices,
                spotChange24hBySymbol = coinChanges
            )

            val optScan = optimizerResult.getOrNull()
            _labsState.update { prev ->
                val cur = prev.niceHash
                prev.copy(
                    niceHash = cur.copy(
                        isLoading = false,
                        isScanningAllAlgos = false,
                        isScanningOptimizer = false,
                        algoRates = ratesMap.ifEmpty { cur.algoRates },
                        orderBookAnalysis = bookResult.getOrElse { cur.orderBookAnalysis },
                        errorMessage = bookResult.exceptionOrNull()?.localizedMessage,
                        multiAlgoSpreads = spreads,
                        coinSpikeOpportunities = spikeOpps,
                        virtualPackages = packagesResult.getOrElse { cur.virtualPackages },
                        packagesError = packagesResult.exceptionOrNull()?.localizedMessage,
                        sellerOptimizerTop10 = optScan?.sellerTop10 ?: emptyList(),
                        buyerOptimizerTop10 = optScan?.buyerTop10 ?: emptyList(),
                        optimizerSellerMarketsCount = optScan?.sellerMarketsScanned ?: cur.optimizerSellerMarketsCount,
                        optimizerBuyerMarketsCount = optScan?.buyerMarketsScanned ?: cur.optimizerBuyerMarketsCount,
                        optimizerScannedAtMs = optScan?.scannedAtMs ?: 0L,
                        optimizerError = optimizerResult.exceptionOrNull()?.localizedMessage,
                        lastUpdatedMs = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    fun scanNiceHashProfitOptimizer() {
        viewModelScope.launch {
            _labsState.update {
                it.copy(niceHash = it.niceHash.copy(isScanningOptimizer = true, optimizerError = null))
            }
            val result = niceHashClient.scanNiceHashProfitOptimizer(limit = 10)
            val scan = result.getOrNull()
            _labsState.update { prev ->
                val cur = prev.niceHash
                prev.copy(
                    niceHash = cur.copy(
                        isScanningOptimizer = false,
                        sellerOptimizerTop10 = scan?.sellerTop10 ?: emptyList(),
                        buyerOptimizerTop10 = scan?.buyerTop10 ?: emptyList(),
                        optimizerSellerMarketsCount = scan?.sellerMarketsScanned ?: cur.optimizerSellerMarketsCount,
                        optimizerBuyerMarketsCount = scan?.buyerMarketsScanned ?: cur.optimizerBuyerMarketsCount,
                        optimizerScannedAtMs = scan?.scannedAtMs ?: 0L,
                        optimizerError = result.exceptionOrNull()?.localizedMessage
                    )
                )
            }
        }
    }

    fun scanMarketplaceOptimizer() {
        viewModelScope.launch {
            _labsState.update {
                it.copy(marketplaceOptimizer = it.marketplaceOptimizer.copy(scanning = true, error = null))
            }
            val res = niceHashOptimizerClient.scanTop(limit = 10)
            _labsState.update { prev ->
                prev.copy(
                    marketplaceOptimizer = prev.marketplaceOptimizer.copy(
                        scanning = false,
                        scan = res.getOrNull(),
                        error = res.exceptionOrNull()?.localizedMessage
                    )
                )
            }
        }
    }

    private var miningCompareGeneration = 0L

    fun selectMiningProfile(profileId: String) {
        val id = com.example.domain.engine.MinerHardwareCatalog.canonicalId(profileId)
        if (id == _labsState.value.miningDesk.selectedProfileId) return
        miningCompareGeneration++
        _labsState.update { it.copy(miningDesk = it.miningDesk.copy(
            selectedProfileId = id, comparing = false, compare = null, error = null)) }
    }

    fun refreshMiningDeskCompare(kwhUsd: Double) {
        viewModelScope.launch {
            val generation = ++miningCompareGeneration
            val profileId = _labsState.value.miningDesk.selectedProfileId
            val profile = com.example.domain.engine.MinerHardwareCatalog.ALL.singleOrNull { it.id == profileId }
                ?: return@launch
            val requestedAt = System.currentTimeMillis()
            _labsState.update {
                it.copy(miningDesk = it.miningDesk.copy(comparing = true, compare = null, error = null,
                    alerts = com.example.core.MiningProfitAlertStore.load(getApplication())))
            }
            val nhDeferred = async { niceHashOptimizerClient.fetchPayingQuotes() }
            val viaDeferred = async { viaBtcPublicClient.fetchCoinQuotes() }
            val fxDeferred = async { apiClient.fetchUsdToCadRate() }
            val btcDeferred = async { apiClient.fetchMarketTickers() }
            val nhQuotes = nhDeferred.await().getOrDefault(emptyMap())
            val viaQuotes = viaDeferred.await().getOrDefault(emptyList())
            val fx = fxDeferred.await().getOrNull()
            val btcUsd = btcDeferred.await().getOrNull()?.singleOrNull {
                it.symbol.equals("BTC", ignoreCase = true)
            }?.priceUsd
            if (generation != miningCompareGeneration || _labsState.value.miningDesk.selectedProfileId != profileId)
                return@launch
            val result = if (btcUsd != null && fx != null &&
                com.example.domain.engine.MiningProfitMath.isFreshQuote(requestedAt, System.currentTimeMillis())) {
                com.example.domain.engine.PoolProfitCompareEngine.compare(
                    profile = profile,
                    niceHash = nhQuotes[profile.niceHashAlgorithm.uppercase()],
                    viaBtc = viaQuotes.singleOrNull { it.coin.equals(profile.viaBtcCoin, true) },
                    btcUsd = btcUsd, kwhRateUsd = kwhUsd, usdToCad = fx, nowMs = requestedAt
                ).takeIf { it.niceHash.available || it.viaBtc != null }
            } else null
            _labsState.update {
                it.copy(miningDesk = it.miningDesk.copy(comparing = false, compare = result,
                    error = if (result == null) "Comparison unavailable. Refresh BTC, FX and compatible pool quotes." else null))
            }
        }
    }

    fun refreshMiningWorkers() {
        viewModelScope.launch {
            val creds = runCatching { niceHashVmdsStore.load() }.getOrNull()
            val workers = niceHashWorkerClient.listWorkers(creds).getOrDefault(emptyList())
            _labsState.update { it.copy(miningDesk = it.miningDesk.copy(workers = workers)) }
        }
    }

    fun addMiningProfitAlert(profileId: String, venue: String, minNetUsd: Double) {
        val updated = com.example.core.MiningProfitAlertStore.add(getApplication(), profileId, venue, minNetUsd)
        _labsState.update { it.copy(miningDesk = it.miningDesk.copy(alerts = updated)) }
    }

    fun deleteMiningProfitAlert(id: String) {
        val updated = com.example.core.MiningProfitAlertStore.delete(getApplication(), id)
        _labsState.update { it.copy(miningDesk = it.miningDesk.copy(alerts = updated)) }
    }

    private var packageGeneration = 0L

    fun selectVirtualPackageMode(mode: com.example.domain.engine.VirtualPackageScannerMath.Mode) {
        _labsState.update {
            it.copy(virtualPackageScanner = it.virtualPackageScanner.copy(mode = mode))
        }
        scanVirtualPackages()
    }

    fun scanVirtualPackages() {
        val generation = ++packageGeneration
        val mode = _labsState.value.virtualPackageScanner.mode
        val started = System.currentTimeMillis()
        _labsState.update { it.copy(virtualPackageScanner = VirtualPackageScannerUi(
            mode = mode, scanning = true, requestedAtMs = started)) }
        viewModelScope.launch {
            val result = virtualPackageClient.scan(mode, limit = 10)
            if (generation != packageGeneration || _labsState.value.virtualPackageScanner.mode != mode) return@launch
            val fresh = com.example.domain.engine.MiningProfitMath.isFreshQuote(started, System.currentTimeMillis())
            _labsState.update { prev ->
                prev.copy(virtualPackageScanner = prev.virtualPackageScanner.copy(
                    scanning = false,
                    offers = if (fresh) result.getOrNull().orEmpty().filter { it.mode == mode } else emptyList(),
                    error = if (!fresh) "Quote expired. Refresh packages." else result.exceptionOrNull()?.localizedMessage
                ))
            }
        }
    }

    fun refreshDailyPayoutMovers(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) {
                _labsState.update {
                    it.copy(dailyPayoutMovers = it.dailyPayoutMovers.copy(isLoading = true, error = null))
                }
            }
            val tickers = (_marketsState.value.tickersState as? UiState.Success)?.data.orEmpty()
            val prevHistory = _labsState.value.dailyPayoutMovers.rows.associate { it.id to it.historyUsd }
            val result = dailyPayoutMoversClient.fetchLiveMovers(tickers = tickers, previousHistoryById = prevHistory)
            _labsState.update { prev ->
                val snap = result.getOrNull()
                if (snap != null) {
                    prev.copy(
                        dailyPayoutMovers = prev.dailyPayoutMovers.copy(
                            isLoading = false,
                            rows = snap.rows,
                            btcPriceUsd = snap.btcPriceUsd,
                            fetchedAtMs = snap.fetchedAtMs,
                            liveSourcesLabel = snap.liveSourcesLabel,
                            error = null
                        )
                    )
                } else {
                    prev.copy(
                        dailyPayoutMovers = prev.dailyPayoutMovers.copy(
                            isLoading = false,
                            error = result.exceptionOrNull()?.localizedMessage ?: "Live payout feed unavailable"
                        )
                    )
                }
            }
        }
    }

    fun setDailyPayoutAutoRefresh(enabled: Boolean) {
        _labsState.update {
            it.copy(dailyPayoutMovers = it.dailyPayoutMovers.copy(autoRefreshEnabled = enabled))
        }
        payoutMoversPollJob?.cancel()
        if (enabled) {
            payoutMoversPollJob = viewModelScope.launch {
                while (true) {
                    kotlinx.coroutines.delay(30_000L)
                    if (_labsState.value.dailyPayoutMovers.autoRefreshEnabled) {
                        refreshDailyPayoutMovers(silent = true)
                    }
                }
            }
        }
    }

    // --- Home Crypto Mine (Bitmain Antminer Z15 Pro LAN & Remote Pool Fleet) ---

    private fun initHomeMineFleet() {
        val ctx = getApplication<Application>()
        val savedRigs = AsicFarmStore.loadRigs(ctx)
        val savedPools = AsicFarmStore.loadPoolAccounts(ctx)
        val savedKwh = AsicFarmStore.loadElectricityRate(ctx)
        val subnet = asicFarmClient.detectLocalSubnetPrefix()
        _labsState.update {
            it.copy(
                homeMine = it.homeMine.copy(
                    rigs = savedRigs,
                    remotePoolAccounts = savedPools,
                    electricityRateUsdPerKwh = savedKwh,
                    detectedSubnetPrefix = subnet
                )
            )
        }
        recomputeHomeMineEconomics()
    }

    fun addHomeAsicRig(
        nickname: String,
        modelName: String,
        host: String,
        port: Int = 4028,
        ratedHashrate: Double = AsicHardwarePreset.Z15_PRO.ratedHashrate,
        ratedWatts: Int = AsicHardwarePreset.Z15_PRO.ratedWatts,
        electricityUsdPerKwh: Double = _labsState.value.homeMine.electricityRateUsdPerKwh
    ) {
        val cleanHost = host.trim()
        if (cleanHost.isBlank()) {
            _labsState.update {
                it.copy(homeMine = it.homeMine.copy(statusBanner = "Enter your Z15 Pro local IP (e.g. 192.168.1.105)."))
            }
            return
        }
        val preset = AsicHardwarePreset.fromModelName(modelName)
        val existing = _labsState.value.homeMine.rigs
        val cleanName = nickname.trim().ifBlank { "Z15 Pro #${existing.size + 1}" }
        val newRig = SavedAsicRigConfig(
            nickname = cleanName,
            modelName = modelName.ifBlank { preset.modelName },
            algorithm = preset.algorithm,
            unitLabel = preset.unitLabel,
            host = cleanHost,
            port = port.coerceIn(1, 65535),
            ratedHashrate = ratedHashrate.coerceAtLeast(1.0),
            ratedWatts = ratedWatts.coerceAtLeast(100),
            electricityUsdPerKwh = electricityUsdPerKwh.coerceIn(0.0, 2.0),
            targetCoin = preset.defaultCoin
        )
        val updated = (existing.filterNot { it.host.equals(cleanHost, ignoreCase = true) && it.port == newRig.port }) + newRig
        AsicFarmStore.saveRigs(getApplication(), updated)
        _labsState.update {
            it.copy(
                homeMine = it.homeMine.copy(
                    rigs = updated,
                    statusBanner = "Saved $cleanName ($cleanHost:${newRig.port}) — polling live telemetry..."
                )
            )
        }
        refreshHomeMineFleet()
    }

    fun removeHomeAsicRig(rigId: String) {
        val updated = _labsState.value.homeMine.rigs.filterNot { it.id == rigId }
        AsicFarmStore.saveRigs(getApplication(), updated)
        _labsState.update {
            it.copy(
                homeMine = it.homeMine.copy(
                    rigs = updated,
                    telemetryByRigId = it.homeMine.telemetryByRigId - rigId,
                    statusBanner = "Removed machine from Home Mine fleet."
                )
            )
        }
        recomputeHomeMineEconomics()
    }

    fun addRemoteMiningPool(
        label: String,
        provider: RemoteMiningPoolProvider,
        walletAddress: String
    ) {
        val cleanAddr = walletAddress.trim()
        if (cleanAddr.isBlank()) {
            _labsState.update {
                it.copy(homeMine = it.homeMine.copy(statusBanner = "Paste your pool wallet or NiceHash mining address."))
            }
            return
        }
        val existing = _labsState.value.homeMine.remotePoolAccounts
        val cleanLabel = label.trim().ifBlank { "${provider.label} Farm" }
        val account = SavedRemotePoolAccount(
            label = cleanLabel,
            provider = provider,
            walletAddress = cleanAddr
        )
        val updated = existing.filterNot {
            it.provider == provider && it.walletAddress.equals(cleanAddr, ignoreCase = true)
        } + account
        AsicFarmStore.savePoolAccounts(getApplication(), updated)
        _labsState.update {
            it.copy(
                homeMine = it.homeMine.copy(
                    remotePoolAccounts = updated,
                    statusBanner = "Connected $cleanLabel — syncing live workers & payouts..."
                )
            )
        }
        refreshHomeMineFleet()
    }

    fun removeRemoteMiningPool(accountId: String) {
        val updated = _labsState.value.homeMine.remotePoolAccounts.filterNot { it.id == accountId }
        AsicFarmStore.savePoolAccounts(getApplication(), updated)
        _labsState.update {
            it.copy(
                homeMine = it.homeMine.copy(
                    remotePoolAccounts = updated,
                    remotePoolSnapshots = it.homeMine.remotePoolSnapshots - accountId,
                    statusBanner = "Removed remote pool monitor."
                )
            )
        }
        recomputeHomeMineEconomics()
    }

    fun saveNiceHashReadOnlyKeys(orgId: String, apiKey: String, apiSecret: String) {
        if (orgId.isBlank() || apiKey.isBlank() || apiSecret.isBlank()) {
            _labsState.update {
                it.copy(homeMine = it.homeMine.copy(statusBanner = "Enter Organization ID, API Key, and API Secret (View Mining Data permission)."))
            }
            return
        }
        viewModelScope.launch {
            credentialStore.saveNiceHashCredentials(orgId, apiKey, apiSecret)
            _labsState.update {
                it.copy(
                    homeMine = it.homeMine.copy(
                        hasNiceHashApiKeys = true,
                        statusBanner = "NiceHash read-only keys encrypted in Android Keystore — syncing live rigs..."
                    )
                )
            }
            refreshHomeMineFleet()
        }
    }

    fun clearNiceHashReadOnlyKeys() {
        viewModelScope.launch {
            credentialStore.clearExchange("nicehash")
            _labsState.update {
                it.copy(
                    homeMine = it.homeMine.copy(
                        hasNiceHashApiKeys = false,
                        statusBanner = "Cleared NiceHash API keys from encrypted device vault."
                    )
                )
            }
            refreshHomeMineFleet()
        }
    }

    fun updateHomeMineElectricityRate(rateUsdPerKwh: Double) {
        val safeRate = rateUsdPerKwh.coerceIn(0.0, 2.0)
        val ctx = getApplication<Application>()
        AsicFarmStore.saveElectricityRate(ctx, safeRate)
        val updatedRigs = _labsState.value.homeMine.rigs.map { it.copy(electricityUsdPerKwh = safeRate) }
        if (updatedRigs.isNotEmpty()) {
            AsicFarmStore.saveRigs(ctx, updatedRigs)
        }
        _labsState.update {
            it.copy(
                homeMine = it.homeMine.copy(
                    electricityRateUsdPerKwh = safeRate,
                    rigs = updatedRigs
                )
            )
        }
        recomputeHomeMineEconomics()
    }

    fun scanHomeLanForAsics(subnetPrefixInput: String = _labsState.value.homeMine.detectedSubnetPrefix) {
        viewModelScope.launch {
            val prefix = subnetPrefixInput.trim().ifBlank { asicFarmClient.detectLocalSubnetPrefix() }
            _labsState.update {
                it.copy(
                    homeMine = it.homeMine.copy(
                        isScanningLan = true,
                        detectedSubnetPrefix = prefix,
                        statusBanner = "Scanning $prefix.1–254 on CGMiner port 4028 for Antminer Z15 Pro units..."
                    )
                )
            }
            val found = asicFarmClient.scanLanSubnetForAsics(prefix, port = 4028)
            val msg = if (found.isNotEmpty()) {
                "Found ${found.size} running ASIC unit(s) on $prefix.x — tap Add to connect."
            } else {
                "No port 4028 ASICs answered on $prefix.x. Verify phone is on the same home Wi-Fi VLAN or add your Z15 Pro IP manually."
            }
            _labsState.update {
                it.copy(
                    homeMine = it.homeMine.copy(
                        isScanningLan = false,
                        discoveredLanAsics = found,
                        statusBanner = msg
                    )
                )
            }
        }
    }

    fun toggleHomeMineAutoPoll(enabled: Boolean) {
        homeMinePollJob?.cancel()
        homeMinePollJob = null
        _labsState.update { it.copy(homeMine = it.homeMine.copy(autoPollEnabled = enabled)) }
        if (enabled) {
            homeMinePollJob = viewModelScope.launch {
                while (isActive) {
                    refreshHomeMineFleet()
                    delay(15_000L)
                }
            }
        }
    }

    fun refreshHomeMineFleet() {
        viewModelScope.launch {
            val curHome = _labsState.value.homeMine
            _labsState.update {
                it.copy(
                    homeMine = it.homeMine.copy(
                        isRefreshing = true,
                        detectedSubnetPrefix = asicFarmClient.detectLocalSubnetPrefix()
                    )
                )
            }

            val tickerList = (_marketsState.value.tickersState as? UiState.Success)?.data.orEmpty()
            val spotPrices = tickerList.associate { it.symbol.uppercase() to it.priceUsd }

            // Ensure live NiceHash Equihash paying rate is available for Z15 Pro profitability
            val existingRates = _labsState.value.niceHash.algoRates
            val ratesMap = if (existingRates.containsKey("EQUIHASH")) {
                existingRates
            } else {
                niceHashClient.fetchGlobalAlgoRates().getOrDefault(existingRates)
            }

            val creds = credentialStore.getCredentials()
            val niceHashAuth = com.example.data.remote.NiceHashAuthCredentials(
                orgId = creds.niceHashOrgId,
                apiKey = creds.niceHashApiKey,
                apiSecret = creds.niceHashApiSecret
            )

            val rigDeferreds = curHome.rigs.map { rig ->
                async { rig.id to asicFarmClient.pollLanRig(rig) }
            }
            val poolDeferreds = curHome.remotePoolAccounts.map { acc ->
                async { acc.id to asicFarmClient.pollRemotePoolAccount(acc, spotPrices, niceHashAuth) }
            }

            val telemetryMap = rigDeferreds.awaitAll().toMap()
            val poolMap = poolDeferreds.awaitAll().toMap()

            val btcPrice = spotPrices["BTC"] ?: 95_000.0
            val zecPrice = spotPrices["ZEC"] ?: 45.0
            val equihashPaying = ratesMap["EQUIHASH"]?.payingBtcPerUnitDay
            val econ = asicFarmClient.computeFleetEconomics(
                rigs = curHome.rigs,
                telemetryByRigId = telemetryMap,
                remotePools = poolMap,
                equihashBtcPerMsolDay = equihashPaying,
                btcPriceUsd = btcPrice,
                zecPriceUsd = zecPrice,
                defaultElectricityRateUsd = curHome.electricityRateUsdPerKwh
            )

            val onlineRigs = telemetryMap.values.count { it.online }
            val onlinePools = poolMap.values.count { it.online }
            val statusMsg = when {
                curHome.rigs.isEmpty() && curHome.remotePoolAccounts.isEmpty() ->
                    "Live Equihash economics synced. Add your Z15 Pro IP or Remote Pool address below."
                else ->
                    "Synced $onlineRigs/${curHome.rigs.size} LAN rig(s) · $onlinePools/${curHome.remotePoolAccounts.size} remote pool(s)."
            }

            _labsState.update { prev ->
                prev.copy(
                    niceHash = if (ratesMap.isNotEmpty()) prev.niceHash.copy(algoRates = ratesMap) else prev.niceHash,
                    homeMine = prev.homeMine.copy(
                        isRefreshing = false,
                        telemetryByRigId = telemetryMap,
                        remotePoolSnapshots = poolMap,
                        economics = econ,
                        statusBanner = statusMsg,
                        lastUpdatedMs = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    private fun recomputeHomeMineEconomics() {
        val curHome = _labsState.value.homeMine
        val tickerList = (_marketsState.value.tickersState as? UiState.Success)?.data.orEmpty()
        val spotPrices = tickerList.associate { it.symbol.uppercase() to it.priceUsd }
        val btcPrice = spotPrices["BTC"] ?: 95_000.0
        val zecPrice = spotPrices["ZEC"] ?: 45.0
        val equihashPaying = _labsState.value.niceHash.algoRates["EQUIHASH"]?.payingBtcPerUnitDay
        val econ = asicFarmClient.computeFleetEconomics(
            rigs = curHome.rigs,
            telemetryByRigId = curHome.telemetryByRigId,
            remotePools = curHome.remotePoolSnapshots,
            equihashBtcPerMsolDay = equihashPaying,
            btcPriceUsd = btcPrice,
            zecPriceUsd = zecPrice,
            defaultElectricityRateUsd = curHome.electricityRateUsdPerKwh
        )
        _labsState.update { it.copy(homeMine = it.homeMine.copy(economics = econ)) }
    }

    // --- Watch-only Wallets & Vault ---

    fun addWatchWallet(label: String, network: String, address: String) {
        if (label.isBlank() || address.isBlank()) return
        viewModelScope.launch {
            repository.addWatchWallet(label.trim(), network.trim(), address.trim())
        }
    }

    fun removeWatchWallet(id: Long) {
        viewModelScope.launch {
            repository.removeWatchWallet(id)
        }
    }

    fun resetPaperPortfolio() {
        viewModelScope.launch {
            val ctx = getApplication<Application>().applicationContext
            if (_tradeState.value.executionMode != ExecutionMode.PAPER || _vaultState.value.account.autopilotRunning ||
                !AutopilotConfigStore.tryAcquireCycleLock("paper_reset")) {
                _tradeState.update { it.copy(statusBanner = "Paper reset requires idle paper mode.") }
                return@launch
            }
            try {
                repository.resetPaperPortfolio()
                com.example.domain.engine.PaperOpenOrderStore.saveOrders(ctx, emptyList())
                _tradeState.update { st -> st.copy(openOrders = st.openOrders.filter { it.isLive }) }
            } finally {
                AutopilotConfigStore.releaseCycleLock("paper_reset")
            }
        }
    }

    fun savePriceTrigger(symbol: String, targetPriceUsd: Double, enabled: Boolean) {
        viewModelScope.launch {
            repository.upsertPriceTrigger(symbol, targetPriceUsd, enabled)
        }
    }

    fun deletePriceTrigger(symbol: String) {
        viewModelScope.launch {
            repository.deletePriceTrigger(symbol)
        }
    }

    fun savePayoutRule(rule: PayoutRuleEntity) {
        viewModelScope.launch {
            repository.savePayoutRule(rule)
        }
    }

    // --- AI Trading Advisor (Firebase AI Logic · Gemini 3.8 Flash) ---

    private fun observeLiveAdvisorContext() {
        viewModelScope.launch {
            combine(
                _marketsState,
                _tradeState,
                _vaultState,
                _arbitrageState
            ) { markets, trade, vault, arb ->
                trade.symbol to buildDeskContextSummary(markets, trade, vault, arb)
            }.collect { (symbol, summary) ->
                _advisorState.update { st ->
                    if (st.liveContextPreview == summary && st.contextSymbol == symbol) st
                    else st.copy(
                        liveContextPreview = summary,
                        contextSymbol = symbol,
                        contextUpdatedAtMs = System.currentTimeMillis()
                    )
                }
            }
        }
    }

    fun refreshAdvisorMarketContext() {
        viewModelScope.launch {
            _advisorState.update { it.copy(isRefreshingContext = true) }
            refreshMarkets()
            refreshFearAndGreed()
            pullHistoricalBacktestData()
            delay(500L)
            val summary = buildDeskContextSummary()
            _advisorState.update {
                it.copy(
                    liveContextPreview = summary,
                    contextSymbol = _tradeState.value.symbol,
                    contextUpdatedAtMs = System.currentTimeMillis(),
                    isRefreshingContext = false
                )
            }
        }
    }

    private var advisorJob: kotlinx.coroutines.Job? = null

    fun clearAdvisorConversation() {
        advisorJob?.cancel()
        advisorJob = null
        val sym = _tradeState.value.symbol
        val summary = buildDeskContextSummary()
        _advisorState.update {
            AdvisorUiState(
                messages = listOf(
                    AdvisorMessage(
                        id = "welcome_${System.currentTimeMillis()}",
                        isUser = false,
                        text = "Fresh AI session started. The Advisor uses public market data and does not attach your portfolio or exchange account."
                    )
                ),
                liveContextPreview = summary,
                contextSymbol = sym,
                contextUpdatedAtMs = System.currentTimeMillis()
            )
        }
    }

    fun sendAdvisorMessage(prompt: String) {
        val clean = prompt.trim()
        if (clean.isBlank() || _advisorState.value.isGenerating) return

        val currentHistory = _advisorState.value.messages
        val userMsg = AdvisorMessage(id = "u_${System.currentTimeMillis()}", isUser = true, text = clean)
        val deskContext = buildDeskContextSummary()
        val marketContext = buildAdvisorPublicMarketContext()

        _advisorState.update {
            it.copy(
                messages = currentHistory + userMsg,
                streamingReply = "",
                isGenerating = true,
                errorMessage = null,
                liveContextPreview = deskContext,
                contextSymbol = _tradeState.value.symbol,
                contextUpdatedAtMs = System.currentTimeMillis()
            )
        }

        advisorJob?.cancel()
        advisorJob = viewModelScope.launch {
            var latestReply = ""
            var hadError = false
            try {
                aiRepository.streamAdvisorReply(currentHistory, clean, marketContext)
                    .catch { err ->
                        if (err is kotlinx.coroutines.CancellationException) throw err
                        hadError = true
                        val errText = err.localizedMessage?.takeIf { it.isNotBlank() } ?: "AI request failed."
                        _advisorState.update {
                            it.copy(
                                isGenerating = false,
                                streamingReply = "",
                                errorMessage = errText,
                                messages = it.messages + AdvisorMessage(
                                    id = "err_${System.currentTimeMillis()}",
                                    isUser = false,
                                    text = "Error: $errText",
                                    isError = true
                                )
                            )
                        }
                    }
                    .collect { accumulated ->
                        latestReply = accumulated
                        _advisorState.update { it.copy(streamingReply = accumulated) }
                    }

                if (!hadError && latestReply.isNotBlank()) {
                    _advisorState.update {
                        it.copy(
                            isGenerating = false,
                            streamingReply = "",
                            messages = it.messages + AdvisorMessage(
                                id = "ai_${System.currentTimeMillis()}",
                                isUser = false,
                                text = latestReply
                            )
                        )
                    }
                } else if (!hadError && _advisorState.value.isGenerating) {
                    _advisorState.update { it.copy(isGenerating = false, streamingReply = "") }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                val errText = e.localizedMessage?.takeIf { it.isNotBlank() } ?: "AI request failed."
                _advisorState.update {
                    it.copy(
                        isGenerating = false,
                        streamingReply = "",
                        errorMessage = errText,
                        messages = it.messages + AdvisorMessage(
                            id = "err_${System.currentTimeMillis()}",
                            isUser = false,
                            text = "Error: $errText",
                            isError = true
                        )
                    )
                }
            }
        }
    }

    fun retryLastAdvisorMessage() {
        val lastUserPrompt = _advisorState.value.messages.lastOrNull { it.isUser }?.text ?: return
        _advisorState.update { st ->
            st.copy(
                messages = st.messages.dropLastWhile { it.isError || (it.isUser && it.text == lastUserPrompt) },
                errorMessage = null
            )
        }
        sendAdvisorMessage(lastUserPrompt)
    }

    // This request context intentionally cannot receive vault, order, account or strategy state.
    private fun buildAdvisorPublicMarketContext(): String {
        val markets = _marketsState.value
        val tickers = (markets.tickersState as? UiState.Success)?.data.orEmpty()
        val symbol = _tradeState.value.symbol
        val activeTicker = tickers.firstOrNull { it.symbol.equals(symbol, ignoreCase = true) }
        val sentiment = (markets.fearGreedState as? UiState.Success)?.data
        return buildString {
            appendLine("Selected market: $symbol")
            if (activeTicker != null) {
                appendLine("Spot: ${Formatters.formatUsd(activeTicker.priceUsd)}; 24h: ${Formatters.formatPct(activeTicker.change24hPct)}")
            }
            if (sentiment != null) {
                appendLine("Public Fear & Greed: ${sentiment.liveValue}/100 (${sentiment.liveClassification})")
            }
        }.trim()
    }

    private fun buildDeskContextSummary(
        markets: MarketsUiState = _marketsState.value,
        trade: TradeUiState = _tradeState.value,
        vault: VaultUiState = _vaultState.value,
        arb: ArbitrageUiState = _arbitrageState.value
    ): String {
        val tickers = (markets.tickersState as? UiState.Success)?.data.orEmpty()
        val activeTicker = tickers.firstOrNull { it.symbol.equals(trade.symbol, ignoreCase = true) }
        val breadth = markets.breadth
        val fg = (markets.fearGreedState as? UiState.Success)?.data
        val news = (markets.newsState as? UiState.Success)?.data.orEmpty()
        val sig = trade.liveSignal
        val bt = trade.backtestResult
        val indBt = trade.indicatorBacktestResult
        val isLive = trade.executionMode == ExecutionMode.LIVE
        val liveSnap = trade.liveAccountSnapshot
        val holdingsLine = if (isLive) {
            val liveHoldings = liveSnap?.holdings.orEmpty()
            if (liveHoldings.isEmpty()) "None synced"
            else liveHoldings.take(8).joinToString { "${it.symbol}: ${Formatters.formatQty(it.quantity)} (${Formatters.formatUsd(it.valueUsd)})" }
        } else {
            if (vault.holdings.isEmpty()) {
                "None (100% USD)"
            } else {
                vault.holdings.joinToString { "${it.symbol}: ${Formatters.formatQty(it.quantity)} @ ${Formatters.formatUsd(it.avgEntryPrice)}" }
            }
        }
        return buildString {
            appendLine("Execution Mode: ${if (isLive) "LIVE (${trade.liveExecutionRoute.shortBadge})" else "PAPER (Simulated Local Ledger)"}")
            if (activeTicker != null) {
                appendLine(
                    "Active Asset: ${activeTicker.symbol} (${activeTicker.name}) | Spot ${Formatters.formatUsd(activeTicker.priceUsd)} | 24h ${Formatters.formatPct(activeTicker.change24hPct)} | Range ${Formatters.formatUsd(activeTicker.low24h)}–${Formatters.formatUsd(activeTicker.high24h)} | Vol ${Formatters.formatCompactUsd(activeTicker.volume24hUsd)}"
                )
            } else {
                appendLine("Active Asset: ${trade.symbol} (${trade.timeframe.label})")
            }
            appendLine("Timeframe & Strategy: ${trade.timeframe.label} · ${trade.strategy.title} · Overlay ${trade.overlay.label}")
            if (sig != null) {
                appendLine("Live Technical Signal: ${sig.action} (${(sig.confidence * 100).toInt()}% conf) @ ${Formatters.formatUsd(sig.entryPrice)} — ${sig.reason}")
            }
            if (bt != null) {
                appendLine("Strategy Backtest: Total ${Formatters.formatPct(bt.totalReturnPct)}, Val ${Formatters.formatPct(bt.validationReturnPct)}, WinRate ${"%.1f".format(bt.winRatePct)}%, MaxDD ${"%.2f".format(bt.maxDrawdownPct)}% (${bt.totalTrades} trades)")
            }
            if (indBt != null) {
                val indNames = indBt.config.selectedIndicators.joinToString("+") { it.label }
                appendLine("Indicator Studio (${indNames}, ${indBt.config.confluenceRule.name}): Return ${Formatters.formatPct(indBt.totalReturnPct)} vs Hold ${Formatters.formatPct(indBt.buyHoldReturnPct)} (Alpha ${Formatters.formatPct(indBt.alphaPct)}), WinRate ${"%.1f".format(indBt.winRatePct)}%, MaxDD ${"%.2f".format(indBt.maxDrawdownPct)}%, Trades ${indBt.totalTrades}")
            }
            if (breadth != null) {
                appendLine("Market Breadth: ${breadth.advancing}/${breadth.totalAssets} advancing, Avg 24h ${Formatters.formatPct(breadth.avgChangePct)}")
            }
            if (fg != null) {
                appendLine("Crypto Fear & Greed Index: ${fg.liveValue}/100 (${fg.liveClassification})")
            }
            if (tickers.isNotEmpty()) {
                val gainers = tickers.sortedByDescending { it.change24hPct }.take(3)
                    .joinToString { "${it.symbol} ${Formatters.formatPct(it.change24hPct)}" }
                val decliners = tickers.sortedBy { it.change24hPct }.take(3)
                    .joinToString { "${it.symbol} ${Formatters.formatPct(it.change24hPct)}" }
                appendLine("Top Movers: Gainers [$gainers] | Decliners [$decliners]")
            }
            val topArb = arb.opportunities.maxByOrNull { it.worstCaseNetBps }
            if (topArb != null) {
                appendLine("Top Arbitrage Route (${topArb.symbol}): ${topArb.buyVenue} -> ${topArb.sellVenue} | Net ${"%.1f".format(topArb.worstCaseNetBps)} bps (${Formatters.formatUsd(topArb.worstCaseNetUsd.toDouble())}) | Qualified=${topArb.qualified}")
            }
            if (news.isNotEmpty()) {
                val headlines = news.take(2).joinToString(" | ") { "${it.source}: ${it.title}" }
                appendLine("Latest Headlines: $headlines")
            }
            if (isLive) {
                appendLine("Live Exchange Account (${trade.liveExecutionRoute.shortBadge}): AvailableCash=${Formatters.formatUsd(trade.liveAvailableCashUsd)}, LiveEquity=${Formatters.formatUsd(trade.liveEquityUsd)}, Synced=${liveSnap?.isSynced == true}, Autopilot=${vault.account.autopilotRunning}, RiskProfile=${vault.account.riskProfile}")
            } else {
                appendLine("Paper Account: USD=${Formatters.formatUsd(vault.account.usdBalance)}, Equity=${Formatters.formatUsd(vault.totalPortfolioEquityUsd)}, Drawdown=${"%.2f".format(vault.currentDrawdownPct)}%, Autopilot=${vault.account.autopilotRunning}, RiskProfile=${vault.account.riskProfile}")
            }
            appendLine("Open Holdings: $holdingsLine")
        }.trim()
    }

    fun setManualEntriesHalted(halted: Boolean) {
        val ctx = getApplication<Application>().applicationContext
        AutopilotConfigStore.setManualEntriesHalted(ctx, halted)
        val banner = if (halted) {
            "Exit-Only Mode enabled: new buys & rotations paused while SL/TSL/TP exits remain active."
        } else {
            "New buys resumed: Autopilot may open entries when signals pass risk checks."
        }
        _tradeState.update { st ->
            st.copy(
                statusBanner = banner,
                autopilotTelemetry = st.autopilotTelemetry.copy(
                    manualEntriesHalted = halted,
                    lastActionSummary = banner
                )
            )
        }
        viewModelScope.launch {
            repository.logMemory(
                if (halted) "ENTRIES_PAUSED" else "ENTRIES_RESUMED",
                _tradeState.value.symbol,
                banner
            )
        }
    }

    fun resetDrawdownPeak() {
        val ctx = getApplication<Application>().applicationContext
        val tradeSnap = _tradeState.value
        val isLive = tradeSnap.executionMode == ExecutionMode.LIVE
        viewModelScope.launch {
            if (isLive) {
                val liveEq = tradeSnap.liveAccountSnapshot?.totalEquityUsd?.takeIf { it > 0.0 }
                    ?: tradeSnap.liveEquityUsd.takeIf { it > 0.0 }
                    ?: 0.0
                AutopilotConfigStore.resetLivePeakEquityUsd(ctx, liveEq)
            } else {
                val paperEq = _vaultState.value.totalPortfolioEquityUsd
                    .takeIf { it > 0.0 }
                    ?: _vaultState.value.account.usdBalance.coerceAtLeast(1.0)
                repository.updateAccountConfig(peakEquityUsd = paperEq)
            }
            val msg = "Drawdown peak reset to current equity; drawdown lock cleared and buys may resume."
            repository.logMemory("DRAWDOWN_PEAK_RESET", tradeSnap.symbol, msg)
            _tradeState.update { st ->
                st.copy(
                    statusBanner = msg,
                    autopilotTelemetry = st.autopilotTelemetry.copy(
                        drawdownLockActive = false,
                        currentDrawdownPct = 0.0,
                        lastActionSummary = msg
                    )
                )
            }
            refreshAutopilotTelemetrySnapshot(lastSummaryOverride = msg)
        }
    }

    fun deleteAllAccountAndLocalData(firebaseUserId: String?) {
        if (_accountDeletionState.value.isRunning) return
        val previous = _accountDeletionState.value
        val uid = if (previous.retryLocalCleanup) previous.userId else firebaseUserId
        _accountDeletionState.value = previous.copy(
            isRunning = true,
            userId = uid,
            message = if (previous.retryLocalCleanup) "Finishing local cleanup…" else "Deleting account data…",
            requiresReauthentication = false,
            completed = false
        )
        val ctx = getApplication<Application>().applicationContext
        viewModelScope.launch {
            com.example.core.AccountDeletionRecovery.beginAttempt()
            try {
                com.example.core.requireDeletionAccount(uid, currentFirebaseUserId(), allowSignedOut = previous.cloudAccountDeleted)
                com.example.core.AccountDeletionRecovery.disableAutomaticSignIn(ctx)
                // Stop activity, but keep credentials and the recovery session until cloud success.
                stopParallelSession()
                com.example.core.AutopilotForegroundService.setAutopilotArmedPref(ctx, false)
                com.example.core.AutopilotForegroundService.stop(ctx)
                repository.updateAccountConfig(autopilotRunning = false)
                val outcome = deleteAccountAndLocalDataInOrder(
                    userId = uid,
                    currentUserId = { currentFirebaseUserId() },
                    deleteCloudAccount = { userId ->
                        com.example.data.remote.CloudSyncRepository(ctx).deleteAllUserCloudData(userId)
                    },
                    clearLocalData = { clearLocalAccountData(ctx, uid) },
                    signOut = {
                        com.example.core.signOutAfterAccountDeletion(ctx, uid)
                        com.example.core.AccountDeletionRecovery.markComplete(ctx)
                    },
                    cloudAccountAlreadyDeleted = previous.cloudAccountDeleted,
                    onCloudAccountDeleted = {
                        _accountDeletionState.update { it.copy(userId = uid, cloudAccountDeleted = true, localCleanupPending = true) }
                        com.example.core.AccountDeletionRecovery.markLocalCleanupPending(ctx, uid)
                    }
                )
                val state = outcome.toUiState()
                _accountDeletionState.value = state
                _exchangeConfigState.update { it.copy(statusMessage = state.message) }
            } catch (e: kotlinx.coroutines.CancellationException) {
                _accountDeletionState.update {
                    it.copy(isRunning = false, message = "Deletion was interrupted. Completion was not confirmed. Reopen Account & Data Deletion to retry.")
                }
                throw e
            } catch (e: com.example.core.AccountDeletionFailure) {
                _accountDeletionState.value = com.example.core.AccountDeletionOutcome(
                    uid, previous.cloudAccountDeleted, completed = false, failure = e
                ).toUiState()
            } catch (_: Exception) {
                _accountDeletionState.update {
                    it.copy(isRunning = false, message = if (it.cloudAccountDeleted) {
                        "Your cloud account was deleted. Local cleanup could not start; retry local cleanup."
                    } else {
                        "Deletion could not start. Your account and saved credentials were kept. Retry when the app is ready."
                    })
                }
            } finally {
                com.example.core.AccountDeletionRecovery.endAttempt()
            }
        }
    }

    fun onAccountDeletionReauthenticated(result: Result<Unit>) {
        _accountDeletionState.update {
            it.copy(
                requiresReauthentication = result.isFailure,
                message = if (result.isSuccess) {
                    "Account verified. Choose Delete Account again to finish deletion."
                } else {
                    result.exceptionOrNull()?.message ?: "Account verification failed. Your sign-in and local data were kept."
                }
            )
        }
    }

    fun clearCompletedAccountDeletionStatus() {
        if (_accountDeletionState.value.completed) _accountDeletionState.value = AccountDeletionUiState()
    }

    fun onLocalCleanupAccountSignedOut(result: Result<Unit>) {
        _accountDeletionState.update {
            it.copy(message = if (result.isSuccess) {
                "Signed out. Choose Retry Local Cleanup to finish the earlier deletion."
            } else {
                "Sign-out could not be confirmed. Retry signing out of the current account. This action did not delete a cloud account."
            })
        }
    }

    private fun currentFirebaseUserId(): String? {
        val ctx = getApplication<Application>().applicationContext
        return if (com.google.firebase.FirebaseApp.getApps(ctx).isEmpty()) null
        else com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
    }

    private suspend fun clearLocalAccountData(ctx: android.content.Context, deletedUserId: String?) {
        com.example.core.AccountDeletionRecovery.markLocalCleanupPending(ctx, deletedUserId)
        _accountDeletionState.update { it.copy(localCleanupPending = true) }
        com.example.core.AutopilotForegroundService.setBackgroundEnabledPref(ctx, false)
        com.example.core.AutopilotForegroundService.setAutopilotArmedPref(ctx, false)
        ctx.stopService(android.content.Intent(ctx, com.example.core.AutopilotForegroundService::class.java))
        com.example.data.remote.SpotMonitorService.stop(ctx)
        com.example.core.AccountServiceWork.cancelAndJoin()
        com.example.core.stopAccountWorkBeforeLocalWipe(
            checkNotNull(viewModelScope.coroutineContext[kotlinx.coroutines.Job]),
            checkNotNull(kotlinx.coroutines.currentCoroutineContext()[kotlinx.coroutines.Job])
        )
        advisorJob = null
        niceHashPollJob = null
        homeMinePollJob = null
        payoutMoversPollJob = null
        credentialStore.clearAll()
        niceHashVmdsStore.clear()
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            // resetPaperPortfolio() leaves wallet/watchlist/trigger/arbitrage rows behind.
            db.clearAllTables()
            // Clear app-owned settings and account records, never Firebase/SDK preferences.
            val directory = java.io.File(ctx.applicationInfo.dataDir, "shared_prefs")
            val files = if (directory.exists()) checkNotNull(directory.listFiles()) else emptyArray()
            for (file in files) {
                val name = file.name.removeSuffix(".xml")
                if (file.extension == "xml" && (name.startsWith("lg_") || name.startsWith("mining_"))) {
                    check(ctx.getSharedPreferences(name, android.content.Context.MODE_PRIVATE).edit().clear().commit()) {
                        "Local account settings could not be cleared."
                    }
                }
            }
            krakenJournal.pending().forEach(krakenJournal::resolve)
            // Keep queued/sticky service requests disabled until the user opts in again.
            com.example.core.AutopilotForegroundService.setBackgroundEnabledPref(ctx, false)
        }
        if (com.google.firebase.FirebaseApp.getApps(ctx).isNotEmpty()) {
            val firestore = com.google.firebase.firestore.FirebaseFirestore.getInstance(
                ctx.getString(com.example.R.string.firestore_database_id)
            )
            // Both calls must finish: terminate alone leaves cached data and queued writes intact.
            firestore.terminate().await()
            firestore.clearPersistence().await()
        }
        _tradeState.value = TradeUiState(executionMode = ExecutionMode.PAPER)
        _exchangeConfigState.value = ExchangeConfigUiState()
        _marketsState.value = MarketsUiState()
        _arbitrageState.value = ArbitrageUiState()
        _labsState.value = LabsUiState()
        _vaultState.value = VaultUiState()
        _advisorState.value = AdvisorUiState()
    }

    fun logSecurityEvent(eventType: String, summary: String) {
        viewModelScope.launch {
            repository.logMemory(eventType, "SECURITY", summary)
        }
    }

    private fun currentPriceFor(symbol: String): Double? {
        val tickers = (_marketsState.value.tickersState as? UiState.Success)?.data ?: return null
        return tickers.firstOrNull { it.symbol.equals(symbol, ignoreCase = true) }?.priceUsd
    }
}
