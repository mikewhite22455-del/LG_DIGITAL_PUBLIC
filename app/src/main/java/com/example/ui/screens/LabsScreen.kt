package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CoinAssets
import com.example.core.ExchangeAffiliateCatalog
import com.example.core.Formatters
import com.example.domain.models.ArbitrageMode
import com.example.domain.models.ArbitrageOpportunity
import com.example.domain.models.UiState
import com.example.ui.components.CoinAvatar
import com.example.ui.components.CoinDropdownSelector
import com.example.ui.components.CyberFrameCard
import com.example.ui.components.ExchangeLogo
import com.example.ui.components.GlassPanelCard
import com.example.ui.components.GoldMetallicButton
import com.example.ui.components.MarketplaceProfitOptimizerSection
import com.example.ui.components.MiningDeskCompareSection
import com.example.ui.components.VirtualPackageScannerSection
import com.example.domain.engine.VirtualPackageScannerMath
import com.example.ui.components.MetricTile
import com.example.ui.components.StatusPill
import com.example.ui.components.circuitTextFieldBackdrop
import com.example.ui.theme.LgColors
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.TabLabelTextStyle
import com.example.viewmodel.ArbitrageUiState
import com.example.viewmodel.LabsUiState
import com.example.viewmodel.VaultUiState

enum class LabsTool(val label: String) {
    ANALYSIS("Analysis"),
    SCREENER("Screener"),
    ALERTS("Alerts"),
    DCA_SIM("DCA Sim"),
    REBALANCER("Rebalance"),
    TAX_LOTS("Tax Lots"),
    BREAKOUT("Breakouts"),
    ARBITRAGE("Arbitrage"),
    DEX_RESEARCH("DEX & Coin"),
    WIDGETS("Widgets"),
    MINING("Miner"),
    HOME_MINE("Z15 Pro"),
    EARN_RISK("Earn & Risk"),
    SPORTS("Sports")
}

@Composable
fun LabsScreen(
    activeTool: LabsTool,
    onSelectTool: (LabsTool) -> Unit,
    state: LabsUiState,
    arbitrageState: ArbitrageUiState,
    vaultState: VaultUiState,
    onUpdateArbParams: (String?, ArbitrageMode?, Double?, Double?, Boolean?) -> Unit,
    onScanArbitrage: () -> Unit,
    onExecuteOpportunity: (ArbitrageOpportunity) -> Unit,
    onResetInventory: () -> Unit,
    onScanBreakouts: () -> Unit,
    onSearchDex: (String) -> Unit,
    onAnalyzeResearch: (String) -> Unit,
    onSaveWatchlist: (String, Double, String, String) -> Unit,
    onRefreshMining: () -> Unit,
    membershipTier: MembershipTier = MembershipTier.STARTER,
    onOpenMembershipBilling: () -> Unit = {},
    onScanMarketplaceOptimizer: () -> Unit = {},
    onSelectMiningProfile: (String) -> Unit = {},
    onRefreshMiningDeskCompare: (Double) -> Unit = {},
    onRefreshMiningWorkers: () -> Unit = {},
    onAddMiningProfitAlert: (String, String, Double) -> Unit = { _, _, _ -> },
    onDeleteMiningProfitAlert: (String) -> Unit = {},
    onSelectVirtualPackageMode: (VirtualPackageScannerMath.Mode) -> Unit = {},
    onScanVirtualPackages: () -> Unit = {},
    onOpenCoinInTrade: (String) -> Unit,
    tickers: List<com.example.domain.models.MarketTicker> = emptyList(),
    onSelectDcaSymbol: (String) -> Unit = {},
    firebaseUser: com.google.firebase.auth.FirebaseUser? = null,
    onSignedInUser: (com.google.firebase.auth.FirebaseUser) -> Unit = {},
    onSignedOut: () -> Unit = {},
    onSaveCloudStrategy: ((symbol: String, dcaUsd: Double, cadenceDays: Int, trailPct: Double, tpPct: Double) -> Unit)? = null,
    onRefreshScreener: () -> Unit = {},
    onCreateWatchlist: (String, List<String>) -> Unit = { _, _ -> },
    onDeleteWatchlist: (String) -> Unit = {},
    onToggleCoinInWatchlist: (String, String) -> Unit = { _, _ -> },
    onPinWatchlistToWidget: (String) -> Unit = {},
    onSyncCloudNow: () -> Unit = {},
    onAddAlert: (String, com.example.core.AlertDirection, Double) -> Unit = { _, _, _ -> },
    onToggleAlert: (String, Boolean) -> Unit = { _, _ -> },
    onDeleteAlert: (String) -> Unit = {},
    onEvaluateAlertsNow: () -> Unit = {},
    onSendTestNotification: () -> Unit = {},
    onUpdateWidgetPinnedSymbols: (List<String>) -> Unit = {},
    onUpdateRebalanceTargets: (List<com.example.domain.engine.RebalanceTargetAllocation>) -> Unit = {},
    onUpdateRebalanceDriftThreshold: (Double) -> Unit = {},
    onExecutePaperRebalance: () -> Unit = {},
    tradeState: com.example.viewmodel.TradeUiState = com.example.viewmodel.TradeUiState(),
    onExecuteLiveRebalance: () -> Unit = {},
    onRefreshLiveBalance: () -> Unit = {},
    onSelectNiceHashAlgorithm: (String) -> Unit = {},
    onRefreshNiceHash: (Boolean) -> Unit = {},
    onToggleNiceHashAutoPoll: (Boolean) -> Unit = {},
    onAddHomeAsicRig: (String, String, String, Int, Double, Int, Double) -> Unit = { _, _, _, _, _, _, _ -> },
    onRemoveHomeAsicRig: (String) -> Unit = {},
    onAddRemoteMiningPool: (String, com.example.core.RemoteMiningPoolProvider, String) -> Unit = { _, _, _ -> },
    onRemoveRemoteMiningPool: (String) -> Unit = {},
    onUpdateHomeMineElectricityRate: (Double) -> Unit = {},
    onScanHomeLanForAsics: (String) -> Unit = {},
    onRefreshHomeMineFleet: () -> Unit = {},
    onToggleHomeMineAutoPoll: (Boolean) -> Unit = {},
    onSaveNiceHashApiKeys: (String, String, String) -> Unit = { _, _, _ -> },
    onClearNiceHashApiKeys: () -> Unit = {},
    onOpenNiceHashToolkit: () -> Unit = {},
    onRefreshDailyPayoutMovers: () -> Unit = {},
    onToggleDailyPayoutAutoRefresh: (Boolean) -> Unit = {}
) {
    val labsContext = androidx.compose.ui.platform.LocalContext.current
    var dexQueryInput by remember(state.dexQuery) { mutableStateOf(state.dexQuery) }
    var showDexSub by remember { mutableStateOf(false) }
    var quickAlertSymbol by remember { mutableStateOf("BTC") }
    var minerSubTab by remember { mutableStateOf("MOVERS") } // MOVERS, TOP_ASICS, TOP_POOLS, MY_FLEET, COMPARE, HUB
    var minerFiat by remember(tradeState.baseCurrency) { mutableStateOf(tradeState.baseCurrency) }
    var myFleetQuantities by remember { mutableStateOf(com.example.ui.components.MyAsicFleetStore.load(labsContext)) }
    val uriHandler = LocalUriHandler.current

    fun updateFleetQty(machineId: String, newQty: Int) {
        val next = myFleetQuantities.toMutableMap()
        if (newQty <= 0) next.remove(machineId) else next[machineId] = newQty
        myFleetQuantities = next
        com.example.ui.components.MyAsicFleetStore.save(labsContext, next)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        // 4x2 Research Hub Selector Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val rows = LabsTool.entries.chunked(4)
            rows.forEach { rowTools ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowTools.forEach { tool ->
                        val selected = tool == activeTool
                        FilterChip(
                            selected = selected,
                            onClick = {
                                onSelectTool(tool)
                                if (tool == LabsTool.BREAKOUT && state.breakoutCandidates.isEmpty()) {
                                    onScanBreakouts()
                                }
                            },
                            label = {
                                Text(
                                    text = tool.label.uppercase(),
                                    style = TabLabelTextStyle,
                                    maxLines = 1
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LgColors.Turquoise.copy(alpha = 0.22f),
                                selectedLabelColor = LgColors.Gold,
                                containerColor = LgColors.PanelSlate.copy(alpha = 0.8f),
                                labelColor = LgColors.InkSecondary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("labs_tool_${tool.name.lowercase()}")
                        )
                    }
                    repeat((4 - rowTools.size).coerceAtLeast(0)) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        if (activeTool == LabsTool.ARBITRAGE) {
            ArbitrageScreen(
                state = arbitrageState,
                vaultState = vaultState,
                onUpdateParams = onUpdateArbParams,
                onScanNow = onScanArbitrage,
                onExecuteOpportunity = onExecuteOpportunity,
                onResetInventory = onResetInventory
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (activeTool) {
                    LabsTool.ANALYSIS -> {
                        item {
                            com.example.ui.components.ResearchAnalysisHubContent(
                                labsState = state,
                                vaultState = vaultState,
                                tickers = tickers,
                                firebaseUser = firebaseUser,
                                onSignedInUser = onSignedInUser,
                                onSignedOut = onSignedOut,
                                onAnalyzeResearch = onAnalyzeResearch,
                                onSaveWatchlist = onSaveWatchlist,
                                onOpenCoinInTrade = onOpenCoinInTrade,
                                tradeState = tradeState
                            )
                        }
                    }

                    LabsTool.SCREENER -> {
                        item {
                            com.example.ui.components.ResearchScreenerWatchlistContent(
                                labsState = state,
                                tickers = tickers,
                                firebaseUser = firebaseUser,
                                onRefreshScreener = onRefreshScreener,
                                onCreateWatchlist = onCreateWatchlist,
                                onDeleteWatchlist = onDeleteWatchlist,
                                onToggleCoinInWatchlist = onToggleCoinInWatchlist,
                                onPinWatchlistToWidget = onPinWatchlistToWidget,
                                onSyncCloudNow = onSyncCloudNow,
                                onOpenCoinInTrade = onOpenCoinInTrade,
                                onQuickAlertCoin = { sym ->
                                    quickAlertSymbol = sym
                                    onSelectTool(LabsTool.ALERTS)
                                }
                            )
                        }
                    }

                    LabsTool.ALERTS -> {
                        item {
                            com.example.ui.components.ResearchAlertsHubContent(
                                labsState = state,
                                tickers = tickers,
                                initialSymbol = quickAlertSymbol,
                                firebaseUser = firebaseUser,
                                onAddAlert = onAddAlert,
                                onToggleAlert = onToggleAlert,
                                onDeleteAlert = onDeleteAlert,
                                onEvaluateAlertsNow = onEvaluateAlertsNow,
                                onSendTestNotification = onSendTestNotification
                            )
                        }
                    }

                    LabsTool.DCA_SIM -> {
                        item {
                            com.example.ui.components.ResearchDcaHubContent(
                                labsState = state,
                                tickers = tickers,
                                onSelectDcaSymbol = onSelectDcaSymbol,
                                onSaveCloudStrategy = onSaveCloudStrategy,
                                onOpenCoinInTrade = onOpenCoinInTrade
                            )
                        }
                    }

                    LabsTool.REBALANCER -> {
                        item {
                            com.example.ui.components.ResearchRebalancerContent(
                                labsState = state,
                                vaultState = vaultState,
                                tickers = tickers,
                                onUpdateTargets = onUpdateRebalanceTargets,
                                onUpdateDriftThreshold = onUpdateRebalanceDriftThreshold,
                                onExecutePaperRebalance = onExecutePaperRebalance,
                                onOpenCoinInTrade = onOpenCoinInTrade,
                                tradeState = tradeState,
                                onExecuteLiveRebalance = onExecuteLiveRebalance,
                                onRefreshLiveBalance = onRefreshLiveBalance
                            )
                        }
                    }

                    LabsTool.TAX_LOTS -> {
                        item {
                            com.example.ui.components.ResearchTaxLotHubContent(
                                vaultState = vaultState,
                                tickers = tickers
                            )
                        }
                    }

                    LabsTool.WIDGETS -> {
                        item {
                            com.example.ui.components.ResearchWidgetsHubContent(
                                labsState = state,
                                vaultState = vaultState,
                                tickers = tickers,
                                onUpdatePinnedSymbols = onUpdateWidgetPinnedSymbols
                            )
                        }
                    }

                    LabsTool.SPORTS -> {
                        item { SportsCalculatorsSection() }
                    }

                    LabsTool.EARN_RISK -> {
                        item { EarnAndRiskCalculatorsSection() }
                    }

                    LabsTool.MINING -> {
                        // Top Sub-Tabs + CAD/USD Toggle right inside Research -> Miner
                        item {
                            GlassPanelCard(highlightBorder = LgColors.Gold.copy(alpha = 0.55f)) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "MINER PROFIT & PAYOUT DESK",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = LgColors.GoldBright
                                            )
                                            Text(
                                                text = "Real-time algo/pool gainers & ASICMinerValue daily earners",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = LgColors.InkSecondary
                                            )
                                        }
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(LgColors.ElevatedSlate)
                                                .border(1.dp, LgColors.Gold.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
                                                .padding(2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            listOf(
                                                com.example.domain.models.BaseFiatCurrency.CAD,
                                                com.example.domain.models.BaseFiatCurrency.USD
                                            ).forEach { cur ->
                                                val sel = minerFiat == cur
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(999.dp))
                                                        .background(if (sel) LgColors.GoldBright else Color.Transparent)
                                                        .clickable { minerFiat = cur }
                                                        .padding(horizontal = 9.dp, vertical = 4.dp)
                                                        .testTag("research_miner_fiat_${cur.code.lowercase()}")
                                                ) {
                                                    Text(
                                                        text = cur.code,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = if (sel) LgColors.ObsidianBg else LgColors.InkSecondary
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        val fleetTotalUnits = myFleetQuantities.values.sum()
                                        val minerTabs = listOf(
                                            "MOVERS" to "Payout Movers",
                                            "TOP_POOLS" to "Top Pools · ViaBTC",
                                            "TOP_ASICS" to "Top ASICs",
                                            "MY_FLEET" to "My Fleet ($fleetTotalUnits)",
                                            "COMPARE" to "Pool Compare",
                                            "HUB" to "PoW & Partners"
                                        )
                                        items(minerTabs) { (key, label) ->
                                            val sel = minerSubTab == key
                                            FilterChip(
                                                selected = sel,
                                                onClick = { minerSubTab = key },
                                                label = {
                                                    Text(
                                                        text = label,
                                                        fontWeight = if (sel) FontWeight.ExtraBold else FontWeight.SemiBold
                                                    )
                                                },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = LgColors.Gold.copy(alpha = 0.25f),
                                                    selectedLabelColor = LgColors.GoldBright,
                                                    containerColor = LgColors.ElevatedSlate,
                                                    labelColor = LgColors.InkSecondary
                                                ),
                                                modifier = Modifier.testTag("research_miner_subtab_${key.lowercase()}")
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        when (minerSubTab) {
                            "MOVERS" -> {
                                item {
                                    com.example.ui.components.DailyPayoutMoversSection(
                                        state = state.dailyPayoutMovers,
                                        selectedFiat = minerFiat,
                                        usdToCadRate = tradeState.usdToCadRate,
                                        onRefresh = onRefreshDailyPayoutMovers,
                                        onToggleAutoRefresh = onToggleDailyPayoutAutoRefresh,
                                        initialView = com.example.ui.components.PayoutBoardView.MOVERS,
                                        onAddAsicToFleet = { id ->
                                            updateFleetQty(id, (myFleetQuantities[id] ?: 0) + 1)
                                            minerSubTab = "MY_FLEET"
                                        }
                                    )
                                }
                            }

                            "TOP_ASICS" -> {
                                item {
                                    com.example.ui.components.DailyPayoutMoversSection(
                                        state = state.dailyPayoutMovers,
                                        selectedFiat = minerFiat,
                                        usdToCadRate = tradeState.usdToCadRate,
                                        onRefresh = onRefreshDailyPayoutMovers,
                                        onToggleAutoRefresh = onToggleDailyPayoutAutoRefresh,
                                        initialView = com.example.ui.components.PayoutBoardView.TOP_ASICS,
                                        onAddAsicToFleet = { id ->
                                            updateFleetQty(id, (myFleetQuantities[id] ?: 0) + 1)
                                            minerSubTab = "MY_FLEET"
                                        }
                                    )
                                }
                            }

                            "TOP_POOLS" -> {
                                item {
                                    com.example.ui.components.TopGlobalPoolsHubSection(
                                        tickers = tickers,
                                        selectedFiat = minerFiat,
                                        usdToCadRate = tradeState.usdToCadRate
                                    )
                                }
                            }

                            "MY_FLEET" -> {
                                item {
                                    val fleetFx = if (minerFiat == com.example.domain.models.BaseFiatCurrency.CAD) {
                                        tradeState.usdToCadRate.takeIf { it in 0.8..2.5 } ?: 1.38
                                    } else 1.0
                                    val fleetKwh = state.homeMine.electricityRateUsdPerKwh.takeIf { it in 0.0..1.0 } ?: 0.08
                                    val rankedForFleet = remember(state.dailyPayoutMovers.rows, fleetKwh) {
                                        com.example.domain.engine.AsicMinerValueRanker.rankMachines(
                                            state.dailyPayoutMovers.rows,
                                            kwhUsd = fleetKwh
                                        )
                                    }
                                    androidx.compose.runtime.LaunchedEffect(Unit) {
                                        if (state.dailyPayoutMovers.rows.isEmpty() && !state.dailyPayoutMovers.isLoading) {
                                            onRefreshDailyPayoutMovers()
                                        }
                                    }
                                    com.example.ui.components.MyFleetRoiBuilderCard(
                                        fleetQuantities = myFleetQuantities,
                                        rankedMachines = rankedForFleet,
                                        selectedFiat = minerFiat,
                                        fx = fleetFx,
                                        kwhUsd = fleetKwh,
                                        onUpdateQuantity = ::updateFleetQty
                                    )
                                }
                            }

                            "COMPARE" -> {
                                item {
                                    MiningDeskCompareSection(
                                        desk = state.miningDesk,
                                        onSelectProfile = onSelectMiningProfile,
                                        onRefreshCompare = onRefreshMiningDeskCompare,
                                        onRefreshWorkers = onRefreshMiningWorkers,
                                        onAddAlert = onAddMiningProfitAlert,
                                        onDeleteAlert = onDeleteMiningProfitAlert
                                    )
                                }

                                item {
                                    MarketplaceProfitOptimizerSection(
                                        membershipTier = membershipTier,
                                        optimizer = state.marketplaceOptimizer,
                                        onScan = onScanMarketplaceOptimizer,
                                        onOpenMembership = onOpenMembershipBilling
                                    )
                                }

                                item {
                                    val btcPrice = tickers.firstOrNull { it.symbol.equals("BTC", ignoreCase = true) }?.priceUsd
                                        ?.takeIf { it > 1_000.0 } ?: 95_000.0
                                    VirtualPackageScannerSection(
                                        state = state.virtualPackageScanner,
                                        onSelectMode = onSelectVirtualPackageMode,
                                        onScan = onScanVirtualPackages,
                                        selectedFiat = minerFiat,
                                        btcPriceUsd = btcPrice,
                                        usdToCadRate = tradeState.usdToCadRate
                                    )
                                }
                            }

                            else -> {
                                // Universal Multi-Coin / Multi-Rig Miner Status Card
                                item {
                                    CyberFrameCard(title = "UNIVERSAL MINER HUB") {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(16f / 9f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(LgColors.ObsidianBg)
                                                .border(1.dp, LgColors.Turquoise.copy(alpha = 0.55f), RoundedCornerShape(12.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Image(
                                                painter = painterResource(id = R.drawable.img_miner_rig),
                                                contentDescription = "Universal Crypto Miner Hardware Rig",
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            MetricTile("Hardware", "Z15 Pro · ASIC/GPU/CPU", LgColors.Gold, Modifier.weight(1f))
                                            MetricTile("Compare", "NiceHash × ViaBTC", LgColors.Turquoise, Modifier.weight(1f))
                                            MetricTile("Fiat", "USD · CAD net", LgColors.CyanGlow, Modifier.weight(1f))
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("Multi-Coin PoW Live Quotes", style = MaterialTheme.typography.titleMedium)
                                                Text("Universal miner profitability & network difficulty across all supported PoW coins", style = MaterialTheme.typography.labelSmall, color = LgColors.InkMuted)
                                            }
                                            Button(
                                                onClick = onRefreshMining,
                                                modifier = Modifier.testTag("refresh_mining_button")
                                            ) { Text("Refresh") }
                                        }
                                        GoldMetallicButton(
                                            text = "Connect Z15 Pro Home Mine Fleet →",
                                            onClick = { onSelectTool(LabsTool.HOME_MINE) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("open_home_mine_from_miner_button")
                                        )
                                        com.example.ui.components.NiceHashBrandedLinkButton(
                                            text = "NiceHash Profit Optimizing Toolkit",
                                            url = com.example.ui.components.NICEHASH_MY_MARKETPLACE_URL,
                                            filled = false,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("open_nicehash_from_miner_button")
                                        )
                                        OutlinedButton(
                                            onClick = onOpenNiceHashToolkit,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("open_nicehash_tab_from_miner_button")
                                        ) {
                                            com.example.ui.components.NiceHashMarkLogo(size = 18.dp)
                                            Spacer(Modifier.size(8.dp))
                                            Text("Open NiceHash Toolkit Tab →", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                when (val ms = state.miningQuotes) {
                                    is UiState.Loading -> item {
                                        Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                            CircularProgressIndicator(color = LgColors.Turquoise)
                                        }
                                    }
                                    is UiState.Error -> item {
                                        GlassPanelCard(highlightBorder = LgColors.AmberWarn.copy(alpha = 0.45f)) {
                                            Text(
                                                text = "Mining feed note: ${ms.message}",
                                                color = LgColors.AmberWarn,
                                                modifier = Modifier.padding(14.dp)
                                            )
                                        }
                                    }
                                    is UiState.Success -> {
                                        items(ms.data) { q ->
                                            GlassPanelCard {
                                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                        ) {
                                                            CoinAvatar(q.symbol, size = 30.dp)
                                                            Text("${q.symbol} · ${q.name}", style = MaterialTheme.typography.titleMedium)
                                                        }
                                                        StatusPill(q.algorithm, LgColors.Gold)
                                                    }
                                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        MetricTile("Price", Formatters.formatUsd(q.priceUsd), modifier = Modifier.weight(1f))
                                                        MetricTile("Reward", "${"%.3f".format(q.blockReward)}", modifier = Modifier.weight(1f))
                                                        MetricTile("Hashrate", q.networkHashrateLabel, modifier = Modifier.weight(1f))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // Mining Pools & ASIC Colocation Hosting Partners
                                item {
                                    CyberFrameCard(title = "MINING POOLS & ASIC HOSTING PARTNERS") {
                                Text(
                                    text = "Point your BTC, Kaspa, or Litecoin/DOGE ASICs to a proven Proof-of-Work pool, or colocate hardware in managed North American facilities at industrial power rates.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = LgColors.InkSecondary
                                )

                                Text(
                                    text = "TOP MULTI-COIN MINING POOLS",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = LgColors.Turquoise
                                )
                                ExchangeAffiliateCatalog.miningPoolPartners.forEach { partner ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(LgColors.ElevatedSlate.copy(alpha = 0.72f))
                                            .border(
                                                width = 1.dp,
                                                color = LgColors.Turquoise.copy(alpha = 0.3f),
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = partner.displayName,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = LgColors.InkPrimary,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            StatusPill(partner.badge, LgColors.Turquoise)
                                        }
                                        Text(
                                            text = partner.tagline,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = LgColors.InkMuted
                                        )
                                        OutlinedButton(
                                            onClick = { runCatching { uriHandler.openUri(partner.targetUrl) } },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("partner_pool_${partner.id}")
                                        ) {
                                            Text(
                                                text = "Join ${partner.displayName}",
                                                color = LgColors.Turquoise,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Spacer(Modifier.size(6.dp))
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                                contentDescription = "Open ${partner.displayName} in browser",
                                                tint = LgColors.Turquoise,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "TURNKEY ASIC COLOCATION HOSTING",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = LgColors.GoldBright
                                )
                                ExchangeAffiliateCatalog.asicHostingPartners.forEach { partner ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(LgColors.ElevatedSlate.copy(alpha = 0.72f))
                                            .border(
                                                width = 1.dp,
                                                color = LgColors.Gold.copy(alpha = 0.38f),
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = partner.displayName,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = LgColors.GoldBright,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            StatusPill(partner.badge, LgColors.GoldBright)
                                        }
                                        Text(
                                            text = partner.tagline,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = LgColors.InkMuted
                                        )
                                        OutlinedButton(
                                            onClick = { runCatching { uriHandler.openUri(partner.targetUrl) } },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("partner_hosting_${partner.id}")
                                        ) {
                                            Text(
                                                text = "Explore ${partner.displayName}",
                                                color = LgColors.GoldBright,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Spacer(Modifier.size(6.dp))
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                                contentDescription = "Open ${partner.displayName} hosting portal",
                                                tint = LgColors.GoldBright,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = ExchangeAffiliateCatalog.MINING_DISCLOSURE_TEXT,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LgColors.InkMuted
                                )
                            }
                        }
                            }
                        }
                    }

                    LabsTool.HOME_MINE -> {
                        item {
                            com.example.ui.components.HomeMineZ15Section(
                                state = state.homeMine,
                                onAddRig = onAddHomeAsicRig,
                                onRemoveRig = onRemoveHomeAsicRig,
                                onAddRemotePool = onAddRemoteMiningPool,
                                onRemoveRemotePool = onRemoveRemoteMiningPool,
                                onUpdateElectricityRate = onUpdateHomeMineElectricityRate,
                                onScanLan = onScanHomeLanForAsics,
                                onRefreshFleet = onRefreshHomeMineFleet,
                                onToggleAutoPoll = onToggleHomeMineAutoPoll,
                                onSaveNiceHashApiKeys = onSaveNiceHashApiKeys,
                                onClearNiceHashApiKeys = onClearNiceHashApiKeys,
                                onOpenNiceHashEquihash = {
                                    onSelectNiceHashAlgorithm("EQUIHASH")
                                    onOpenNiceHashToolkit()
                                }
                            )
                        }
                    }

                    LabsTool.BREAKOUT -> {
                        item {
                            CyberFrameCard(title = "BREAKOUT WATCH") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ExchangeLogo("Kraken", size = 22.dp)
                                    Text(
                                        text = "Kraken Live 1h Order Books",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = LgColors.Turquoise
                                    )
                                }
                                GoldMetallicButton(
                                    text = if (state.breakoutLoading) "Scanning Kraken 1h Books..." else "Run 20-Bar Breakout Scan",
                                    onClick = onScanBreakouts,
                                    enabled = !state.breakoutLoading,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("scan_breakouts_button")
                                )
                            }
                        }
                        if (state.breakoutLoading) {
                            item {
                                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = LgColors.Turquoise)
                                }
                            }
                        }
                        state.breakoutError?.let { err ->
                            item { Text(err, color = LgColors.Crimson) }
                        }
                        items(state.breakoutCandidates, key = { it.symbol }) { item ->
                            GlassPanelCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenCoinInTrade(item.symbol) }
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            CoinAvatar(item.symbol, size = 30.dp)
                                            Text("${item.symbol} / USD", style = MaterialTheme.typography.titleMedium)
                                        }
                                        StatusPill("Score ${item.strengthScore.toInt()}", LgColors.Gold)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        MetricTile("Spot", Formatters.formatUsd(item.priceUsd), modifier = Modifier.weight(1f))
                                        MetricTile("20-Bar Hi", Formatters.formatUsd(item.breakoutLevel), modifier = Modifier.weight(1f))
                                        MetricTile("Vol Mult", "${"%.2f".format(item.volumeRatio)}x", if (item.volumeRatio >= 1.5) LgColors.Turquoise else LgColors.InkSecondary, Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }

                    LabsTool.DEX_RESEARCH -> {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { showDexSub = false },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (!showDexSub) LgColors.Turquoise else LgColors.PanelSlate,
                                        contentColor = if (!showDexSub) LgColors.ObsidianBg else LgColors.InkSecondary
                                    ),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) { Text("24h Coin Research", fontWeight = FontWeight.Bold) }
                                Button(
                                    onClick = { showDexSub = true },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (showDexSub) LgColors.Gold else LgColors.PanelSlate,
                                        contentColor = if (showDexSub) LgColors.ObsidianBg else LgColors.InkSecondary
                                    ),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) { Text("DEX Screener", fontWeight = FontWeight.Bold) }
                            }
                        }

                        if (!showDexSub) {
                            item {
                                val allKrakenSymbols = com.example.core.ExchangeCoinCatalogStore.snapshot.allKrakenEnabledSymbols()
                                CoinDropdownSelector(
                                    selectedSymbol = state.researchSymbol,
                                    symbols = allKrakenSymbols,
                                    onSelectSymbol = onAnalyzeResearch,
                                    label = "24h Quant Research Coin (${allKrakenSymbols.size} Kraken)",
                                    testTag = "research_coin_dropdown",
                                    showCatalogScope = true
                                )
                            }
                            when (val rs = state.researchProjection) {
                                is UiState.Loading -> item {
                                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(color = LgColors.Turquoise)
                                    }
                                }
                                is UiState.Error -> item { Text(rs.message, color = LgColors.Crimson) }
                                is UiState.Success -> {
                                    val proj = rs.data
                                    item {
                                        CyberFrameCard(title = "${proj.symbol} 24H QUANT PROJECTION") {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    CoinAvatar(proj.symbol, size = 34.dp)
                                                    Text("${proj.symbol} / USD", style = MaterialTheme.typography.titleLarge)
                                                }
                                                StatusPill(proj.regimeLabel, LgColors.CyanGlow)
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                MetricTile("Spot", Formatters.formatUsd(proj.currentPrice), modifier = Modifier.weight(1f))
                                                MetricTile(
                                                    "24h Model",
                                                    Formatters.formatUsd(proj.projected24hPrice),
                                                    if (proj.projectedChangePct >= 0) LgColors.Turquoise else LgColors.Crimson,
                                                    Modifier.weight(1f)
                                                )
                                                MetricTile("Drift", Formatters.formatPct(proj.projectedChangePct), modifier = Modifier.weight(1f))
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                MetricTile("Support 20", Formatters.formatUsd(proj.support20), modifier = Modifier.weight(1f))
                                                MetricTile("Resist 20", Formatters.formatUsd(proj.resistance20), modifier = Modifier.weight(1f))
                                                MetricTile("RSI(14)", "${"%.1f".format(proj.rsi14)}", modifier = Modifier.weight(1f))
                                            }
                                            Button(
                                                onClick = {
                                                    onSaveWatchlist(
                                                        proj.symbol,
                                                        proj.projected24hPrice,
                                                        proj.regimeLabel,
                                                        "RSI ${"%.1f".format(proj.rsi14)} · ATR ${Formatters.formatUsd(proj.atr14)}"
                                                    )
                                                },
                                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                            ) {
                                                Icon(Icons.Filled.BookmarkAdd, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                                                Text("Save to Room Watchlist")
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = dexQueryInput,
                                        onValueChange = { dexQueryInput = it },
                                        label = { Text("Token or pair (e.g. SOL, PEPE, HYPE)") },
                                        singleLine = true,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = LgColors.Turquoise,
                                            unfocusedBorderColor = LgColors.Gold.copy(alpha = 0.55f),
                                            focusedContainerColor = Color.Transparent,
                                            unfocusedContainerColor = Color.Transparent
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .circuitTextFieldBackdrop(drawBorder = false)
                                    )
                                    Button(
                                        onClick = { onSearchDex(dexQueryInput) },
                                        modifier = Modifier.heightIn(min = 52.dp)
                                    ) {
                                        Icon(Icons.Filled.Search, contentDescription = "Search DEX pairs")
                                    }
                                }
                            }
                            when (val ds = state.dexResults) {
                                is UiState.Loading -> item {
                                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(color = LgColors.Turquoise)
                                    }
                                }
                                is UiState.Error -> item { Text(ds.message, color = LgColors.Crimson) }
                                is UiState.Success -> {
                                    items(ds.data.take(15)) { p ->
                                        GlassPanelCard(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    if (p.pairUrl.startsWith("http")) {
                                                        runCatching { uriHandler.openUri(p.pairUrl) }
                                                    }
                                                }
                                        ) {
                                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        CoinAvatar(p.baseSymbol, size = 26.dp)
                                                        Text("${p.baseSymbol} / ${p.quoteSymbol}", style = MaterialTheme.typography.titleMedium)
                                                    }
                                                    StatusPill("${p.chainId} · ${p.dexId}", LgColors.CyanGlow)
                                                }
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    MetricTile("Price", Formatters.formatUsd(p.priceUsd), modifier = Modifier.weight(1f))
                                                    MetricTile("Liq", Formatters.formatCompactUsd(p.liquidityUsd), modifier = Modifier.weight(1f))
                                                    MetricTile(
                                                        "24h",
                                                        Formatters.formatPct(p.priceChange24h),
                                                        if (p.priceChange24h >= 0) LgColors.Turquoise else LgColors.Crimson,
                                                        Modifier.weight(1f)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    LabsTool.ARBITRAGE -> Unit
                }
            }
        }
    }
}
