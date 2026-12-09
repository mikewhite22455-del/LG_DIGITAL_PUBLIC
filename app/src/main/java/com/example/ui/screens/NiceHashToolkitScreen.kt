package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.platform.LocalContext
import com.example.core.NiceHashVirtualMiningStore
import com.example.core.TrackedVirtualMiningSession
import com.example.domain.engine.NiceHashProfitLabEngine
import com.example.domain.models.BaseFiatCurrency
import com.example.domain.models.MarketTicker
import com.example.ui.components.NICEHASH_EASYMINING_URL
import com.example.ui.components.NICEHASH_MY_MARKETPLACE_URL
import com.example.ui.components.AdaptiveMinerStrategyLabSection
import com.example.ui.components.DailyPayoutMoversSection
import com.example.ui.components.NiceHashAiSupportSection
import com.example.ui.components.NiceHashArbitrageSection
import com.example.ui.components.NiceHashBrandedCard
import com.example.ui.components.NiceHashBrandedLinkButton
import com.example.ui.components.NiceHashBuyerLabSection
import com.example.ui.components.NiceHashCalculatorsLabSection
import com.example.ui.components.NiceHashCoinLogoBadge
import com.example.ui.components.NiceHashLinksHubSection
import com.example.ui.components.NiceHashMarkLogo
import com.example.ui.components.NiceHashVirtualDashboardSection
import com.example.ui.components.NiceHashVirtualMiningStudio
import com.example.ui.components.NiceHashWebPortalSection
import com.example.ui.components.NiceHashWordmark
import com.example.ui.components.PayoutBoardView
import com.example.ui.components.SetupSupportSection
import com.example.ui.components.niceHashMarketplaceUrlForAlgo
import com.example.ui.components.normalizeNiceHashWebUrl
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.theme.NiceHashColors
import com.example.ui.theme.NiceHashFontFamily
import com.example.viewmodel.DailyPayoutMoversUiState
import com.example.viewmodel.HomeMineUiState
import com.example.viewmodel.NiceHashArbitrageUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class NiceHashToolkitTab(val label: String) {
    WEB_PORTAL("Web Portal"),
    LINKS_HUB("Links & Ping"),
    SETUP_VIDEOS("Setup & Videos"),
    AI_SUPPORT("AI Support"),
    STRATEGY("Strategy Lab"),
    STUDIO("Virtual Studio"),
    PAYOUT_MOVERS("Payout Movers"),
    TOP_ASICS("Top ASICs"),
    LIVE_DASHBOARD("Live Dashboard"),
    OPTIMIZER("Top-10 Optimizer"),
    LAB("CAD/USD Lab"),
    BUYER_LAB("Buyer Lab"),
    ARBITRAGE("Packages & Book")
}

/**
 * Adaptive Miner flagship shell — NiceHash-powered mining intelligence.
 * Expands the existing toolkit (virtual studio, optimizer, ASIC/fleet, CAD/USD lab)
 * with strategy advisory, TOU economics, provenance badges, and a disabled order-quote gate.
 */
@Composable
fun NiceHashToolkitScreen(
    state: NiceHashArbitrageUiState,
    tickers: List<MarketTicker>,
    defaultFiat: BaseFiatCurrency,
    usdToCadRate: Double,
    onSelectAlgorithm: (String) -> Unit,
    onRefreshMarketplace: (Boolean) -> Unit,
    onScanOptimizer: () -> Unit,
    onToggleAutoPoll: (Boolean) -> Unit,
    accountId: String? = null,
    onOpenFleet: () -> Unit = {},
    onOpenPoolCompare: () -> Unit = {},
    homeMineState: HomeMineUiState? = null,
    dailyPayoutMoversState: DailyPayoutMoversUiState = DailyPayoutMoversUiState(),
    onRefreshDailyPayoutMovers: () -> Unit = {},
    onToggleDailyPayoutAutoRefresh: (Boolean) -> Unit = {},
    onOpenExchangeConfig: () -> Unit = {},
    onOpenWelcome: () -> Unit = {},
    openSetupVideosNonce: Int = 0
) {
    val context = LocalContext.current
    var activeTab by remember {
        mutableStateOf(
            if (openSetupVideosNonce > 0) NiceHashToolkitTab.SETUP_VIDEOS else NiceHashToolkitTab.WEB_PORTAL
        )
    }
    LaunchedEffect(openSetupVideosNonce) {
        if (openSetupVideosNonce > 0) {
            activeTab = NiceHashToolkitTab.SETUP_VIDEOS
        }
    }
    var portalUrl by remember { mutableStateOf(NICEHASH_MY_MARKETPLACE_URL) }
    var portalUrlNonce by remember { mutableIntStateOf(0) }
    var pendingAiSupportPrompt by remember { mutableStateOf<String?>(null) }
    var optimizerSide by remember { mutableStateOf("BUYER") } // BUYER or SELLER
    var selectedFiat by remember(defaultFiat) { mutableStateOf(defaultFiat) }
    var trackedSessions by remember(accountId) {
        mutableStateOf(
            if (!accountId.isNullOrBlank()) {
                NiceHashVirtualMiningStore.loadSessions(context, accountId)
            } else {
                emptyList()
            }
        )
    }

    fun openInWebPortal(rawUrl: String) {
        portalUrl = if (rawUrl.startsWith("https://www.nicehash.com/")) {
            normalizeNiceHashWebUrl(rawUrl)
        } else {
            rawUrl
        }
        portalUrlNonce += 1
        activeTab = NiceHashToolkitTab.WEB_PORTAL
    }

    fun launchGuidedAiSetup(prompt: String) {
        pendingAiSupportPrompt = prompt
        activeTab = NiceHashToolkitTab.AI_SUPPORT
    }

    fun persistSessions(next: List<TrackedVirtualMiningSession>) {
        trackedSessions = next
        if (!accountId.isNullOrBlank()) {
            NiceHashVirtualMiningStore.saveSessions(context, accountId, next)
        }
    }

    val btcPriceUsd = remember(tickers) {
        tickers.firstOrNull { it.symbol.equals("BTC", ignoreCase = true) }?.priceUsd
            ?.takeIf { it > 1_000.0 } ?: 95_000.0
    }
    val fx = usdToCadRate.takeIf { it in 0.8..2.5 } ?: 1.38

    LaunchedEffect(Unit) {
        if (state.buyerOptimizerTop10.isEmpty() && state.sellerOptimizerTop10.isEmpty() && !state.isScanningOptimizer) {
            onScanOptimizer()
        }
        if (state.orderBookAnalysis == null && !state.isLoading) {
            onRefreshMarketplace(false)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .testTag("adaptive_miner_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. ADAPTIVE MINER HERO + CAD/USD CURRENCY TOGGLE
        item {
            NiceHashBrandedCard(highlightBorder = true) {
                Text(
                    text = "ADAPTIVE MINER",
                    fontFamily = NiceHashFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                    letterSpacing = 1.2.sp,
                    color = NiceHashColors.Yellow,
                    modifier = Modifier.testTag("adaptive_miner_flagship_title")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NiceHashWordmark(
                        markSize = 38.dp,
                        fontSize = 22.sp,
                        subtitle = "NICEHASH-POWERED MINING INTELLIGENCE"
                    )
                    // CAD / USD Instant Toggle for all calculators & tables
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(NiceHashColors.CardElevated)
                            .border(1.dp, NiceHashColors.Yellow.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
                            .padding(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(BaseFiatCurrency.CAD, BaseFiatCurrency.USD).forEach { cur ->
                            val isSel = selectedFiat == cur
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (isSel) NiceHashColors.Yellow else Color.Transparent)
                                    .clickable { selectedFiat = cur }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                                    .testTag("nicehash_fiat_toggle_${cur.code.lowercase(Locale.US)}")
                            ) {
                                Text(
                                    text = cur.code,
                                    fontFamily = NiceHashFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 11.sp,
                                    color = if (isSel) NiceHashColors.Charcoal else NiceHashColors.InkSecondary
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "Physical ASIC/GPU/CPU monitoring, virtual mining, NiceHash marketplace scans, pool compares, TOU electricity, fees, payout thresholds, charts and alerts — advisory only. Live hashpower purchases stay disabled.",
                    fontFamily = NiceHashFontFamily,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    color = NiceHashColors.InkSecondary
                )

                Text(
                    text = "Live BTC Reference: ${NiceHashProfitLabEngine.formatFiatAmount(NiceHashProfitLabEngine.btcToFiat(1.0, btcPriceUsd, selectedFiat, fx), selectedFiat)} (${selectedFiat.code}) · ESTIMATE/ACTUAL/STALE tags · no auto pool switch",
                    fontFamily = DmMonoFontFamily,
                    fontSize = 10.5.sp,
                    color = NiceHashColors.YellowBright
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NiceHashBrandedLinkButton(
                        text = "Buy on NiceHash",
                        url = NICEHASH_MY_MARKETPLACE_URL,
                        filled = true,
                        modifier = Modifier.weight(1f),
                        testTagName = "nh_hero_buy_link"
                    )
                    NiceHashBrandedLinkButton(
                        text = "EasyMining",
                        url = NICEHASH_EASYMINING_URL,
                        filled = false,
                        compact = true,
                        testTagName = "nh_hero_easymining_link"
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { activeTab = NiceHashToolkitTab.SETUP_VIDEOS },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("adaptive_miner_open_setup_videos_button"),
                        border = BorderStroke(1.dp, NiceHashColors.ProfitTeal.copy(alpha = 0.65f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = NiceHashColors.ProfitTeal),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Setup & Videos",
                            fontFamily = NiceHashFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = { activeTab = NiceHashToolkitTab.AI_SUPPORT },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("adaptive_miner_open_ai_support_button"),
                        border = BorderStroke(1.dp, NiceHashColors.Yellow.copy(alpha = 0.65f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = NiceHashColors.Yellow),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "AI Support Bot",
                            fontFamily = NiceHashFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenFleet,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("adaptive_miner_open_fleet_button"),
                        border = BorderStroke(1.dp, NiceHashColors.Yellow.copy(alpha = 0.55f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = NiceHashColors.YellowBright),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Physical Monitor",
                            fontFamily = NiceHashFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenPoolCompare,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("adaptive_miner_open_pool_compare_button"),
                        border = BorderStroke(1.dp, NiceHashColors.Yellow.copy(alpha = 0.55f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = NiceHashColors.YellowBright),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Pool Compare",
                            fontFamily = NiceHashFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Sub-tabs inside NiceHash Toolkit (horizontal scrollable for crisp readability)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NiceHashToolkitTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        val chipText = if (tab == NiceHashToolkitTab.LIVE_DASHBOARD && trackedSessions.isNotEmpty()) {
                            "${tab.label} (${trackedSessions.size})"
                        } else {
                            tab.label
                        }
                        FilterChip(
                            selected = selected,
                            onClick = { activeTab = tab },
                            label = {
                                Text(
                                    text = chipText,
                                    fontFamily = NiceHashFontFamily,
                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NiceHashColors.Yellow,
                                selectedLabelColor = NiceHashColors.Charcoal,
                                containerColor = NiceHashColors.CardElevated,
                                labelColor = NiceHashColors.InkWhite
                            ),
                            modifier = Modifier.testTag("nicehash_subtab_${tab.name.lowercase(Locale.US)}")
                        )
                    }
                }
            }
        }

        when (activeTab) {
            NiceHashToolkitTab.WEB_PORTAL -> {
                item {
                    NiceHashWebPortalSection(
                        targetUrl = portalUrl,
                        urlRequestNonce = portalUrlNonce,
                        onUrlChanged = { updated -> portalUrl = updated }
                    )
                }
            }

            NiceHashToolkitTab.LINKS_HUB -> {
                item {
                    NiceHashLinksHubSection(
                        onOpenInPortal = { url -> openInWebPortal(url) }
                    )
                }
            }

            NiceHashToolkitTab.SETUP_VIDEOS -> {
                item {
                    SetupSupportSection(
                        onOpenInPortal = { url -> openInWebPortal(url) },
                        onLaunchGuidedAiSetup = { prompt -> launchGuidedAiSetup(prompt) },
                        onOpenExchangeApi = onOpenExchangeConfig,
                        onOpenSignIn = onOpenWelcome
                    )
                }
            }

            NiceHashToolkitTab.AI_SUPPORT -> {
                item {
                    NiceHashAiSupportSection(
                        onOpenInPortal = { url -> openInWebPortal(url) },
                        pendingPrompt = pendingAiSupportPrompt,
                        onConsumePendingPrompt = { pendingAiSupportPrompt = null }
                    )
                }
            }

            NiceHashToolkitTab.STRATEGY -> {
                item {
                    AdaptiveMinerStrategyLabSection(
                        btcPriceUsd = btcPriceUsd,
                        selectedFiat = selectedFiat,
                        usdToCadRate = fx
                    )
                }
            }

            NiceHashToolkitTab.STUDIO -> {
                item {
                    NiceHashVirtualMiningStudio(
                        state = state,
                        selectedFiat = selectedFiat,
                        btcPriceUsd = btcPriceUsd,
                        usdToCadRate = fx,
                        onLaunchAndTrack = { newSession ->
                            persistSessions(listOf(newSession) + trackedSessions)
                            activeTab = NiceHashToolkitTab.LIVE_DASHBOARD
                        },
                        onRefreshLive = {
                            onRefreshMarketplace(false)
                            onScanOptimizer()
                        }
                    )
                }
            }

            NiceHashToolkitTab.PAYOUT_MOVERS -> {
                item {
                    DailyPayoutMoversSection(
                        state = dailyPayoutMoversState,
                        selectedFiat = selectedFiat,
                        usdToCadRate = fx,
                        onRefresh = onRefreshDailyPayoutMovers,
                        onToggleAutoRefresh = onToggleDailyPayoutAutoRefresh,
                        initialView = PayoutBoardView.MOVERS
                    )
                }
            }

            NiceHashToolkitTab.TOP_ASICS -> {
                item {
                    DailyPayoutMoversSection(
                        state = dailyPayoutMoversState,
                        selectedFiat = selectedFiat,
                        usdToCadRate = fx,
                        onRefresh = onRefreshDailyPayoutMovers,
                        onToggleAutoRefresh = onToggleDailyPayoutAutoRefresh,
                        initialView = PayoutBoardView.TOP_ASICS
                    )
                }
            }

            NiceHashToolkitTab.LIVE_DASHBOARD -> {
                item {
                    NiceHashVirtualDashboardSection(
                        state = state,
                        homeMineState = homeMineState,
                        sessions = trackedSessions,
                        selectedFiat = selectedFiat,
                        btcPriceUsd = btcPriceUsd,
                        usdToCadRate = fx,
                        onAddSession = { newSession ->
                            persistSessions(listOf(newSession) + trackedSessions)
                        },
                        onUpdateSessionPayout = { id, payoutUsd, status ->
                            persistSessions(
                                trackedSessions.map { s ->
                                    if (s.id == id) s.copy(recordedPayoutUsd = payoutUsd, status = status) else s
                                }
                            )
                        },
                        onRemoveSession = { id ->
                            persistSessions(trackedSessions.filterNot { it.id == id })
                        },
                        onRefreshLive = {
                            onRefreshMarketplace(false)
                            onScanOptimizer()
                        }
                    )
                }
            }

            NiceHashToolkitTab.OPTIMIZER -> {
                item {
                    NiceHashBrandedCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "00 · LIVE TOP-10 PROFIT OPTIMIZER",
                                    fontFamily = DmMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = NiceHashColors.Yellow
                                )
                                val scannedLabel = if (state.optimizerScannedAtMs > 0L) {
                                    val t = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(state.optimizerScannedAtMs))
                                    "${state.optimizerSellerMarketsCount} seller · ${state.optimizerBuyerMarketsCount} buyer mkts · $t"
                                } else {
                                    "Public NiceHash API v2 live market scan"
                                }
                                Text(
                                    text = scannedLabel,
                                    fontFamily = DmMonoFontFamily,
                                    fontSize = 10.5.sp,
                                    color = NiceHashColors.InkMuted
                                )
                            }
                            Button(
                                onClick = onScanOptimizer,
                                enabled = !state.isScanningOptimizer,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NiceHashColors.Yellow,
                                    contentColor = NiceHashColors.Charcoal
                                ),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .heightIn(min = 44.dp)
                                    .testTag("nh_optimizer_scan_all_button")
                            ) {
                                if (state.isScanningOptimizer) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(15.dp),
                                        strokeWidth = 2.dp,
                                        color = NiceHashColors.Charcoal
                                    )
                                } else {
                                    Icon(Icons.Filled.Refresh, contentDescription = "Scan All", modifier = Modifier.size(15.dp))
                                }
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = if (state.isScanningOptimizer) "Scanning..." else "Scan All",
                                    fontFamily = NiceHashFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        // Buyer vs Seller leaderboard toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("BUYER" to "Buyer Top 10 (Edge)", "SELLER" to "Seller Top 10 (Paying)").forEach { (key, title) ->
                                val isSel = optimizerSide == key
                                FilterChip(
                                    selected = isSel,
                                    onClick = { optimizerSide = key },
                                    label = {
                                        Text(
                                            text = title,
                                            fontFamily = NiceHashFontFamily,
                                            fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.SemiBold,
                                            fontSize = 12.sp
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = NiceHashColors.Yellow,
                                        selectedLabelColor = NiceHashColors.Charcoal,
                                        containerColor = NiceHashColors.CardElevated,
                                        labelColor = NiceHashColors.InkWhite
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("nh_opt_side_${key.lowercase(Locale.US)}")
                                )
                            }
                        }

                        state.optimizerError?.let { err ->
                            Text(
                                text = err,
                                fontFamily = DmMonoFontFamily,
                                fontSize = 11.sp,
                                color = NiceHashColors.LossRed
                            )
                        }

                        if (optimizerSide == "BUYER") {
                            if (state.buyerOptimizerTop10.isEmpty()) {
                                Text(
                                    text = "Tap Scan All to load live NiceHash Buyer Top-10 edge rankings.",
                                    fontFamily = NiceHashFontFamily,
                                    fontSize = 12.sp,
                                    color = NiceHashColors.InkMuted
                                )
                            }
                            state.buyerOptimizerTop10.forEach { row ->
                                val isTop = row.rank == 1
                                val minBidFiat = NiceHashProfitLabEngine.formatFiatAmount(
                                    NiceHashProfitLabEngine.btcToFiat(row.minPriceBtc, btcPriceUsd, selectedFiat, fx),
                                    selectedFiat
                                )
                                val edgeLabel = row.edgePct?.let {
                                    "${if (it >= 0) "+" else ""}${"%.1f".format(Locale.US, it)}% edge"
                                } ?: "Live bid"
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isTop) NiceHashColors.Yellow.copy(alpha = 0.10f) else NiceHashColors.CardElevated)
                                        .border(
                                            1.dp,
                                            if (isTop) NiceHashColors.Yellow.copy(alpha = 0.7f) else NiceHashColors.BorderHairline,
                                            RoundedCornerShape(12.dp)
                                        )
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "#${row.rank}",
                                        fontFamily = DmMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = NiceHashColors.Yellow
                                    )
                                    NiceHashCoinLogoBadge(symbol = row.ticker, size = 30.dp)
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "${row.title} · ${row.ticker}",
                                            fontFamily = NiceHashFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = NiceHashColors.InkWhite,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Min $minBidFiat/${row.unit}/d · $edgeLabel",
                                            fontFamily = DmMonoFontFamily,
                                            fontSize = 10.5.sp,
                                            color = if ((row.edgePct ?: 0.0) >= 0.0) NiceHashColors.ProfitTeal else NiceHashColors.InkSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    NiceHashBrandedLinkButton(
                                        text = "Buy now",
                                        url = niceHashMarketplaceUrlForAlgo(row.algorithm),
                                        filled = isTop || row.worthIt,
                                        compact = true,
                                        testTagName = "nh_opt_buyer_buy_${row.rank}"
                                    )
                                }
                            }
                        } else {
                            if (state.sellerOptimizerTop10.isEmpty()) {
                                Text(
                                    text = "Tap Scan All to load live NiceHash Seller Top-10 paying algorithms.",
                                    fontFamily = NiceHashFontFamily,
                                    fontSize = 12.sp,
                                    color = NiceHashColors.InkMuted
                                )
                            }
                            state.sellerOptimizerTop10.forEach { row ->
                                val isTop = row.rank == 1
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isTop) NiceHashColors.Yellow.copy(alpha = 0.10f) else NiceHashColors.CardElevated)
                                        .border(
                                            1.dp,
                                            if (isTop) NiceHashColors.Yellow.copy(alpha = 0.7f) else NiceHashColors.BorderHairline,
                                            RoundedCornerShape(12.dp)
                                        )
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "#${row.rank}",
                                        fontFamily = DmMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = NiceHashColors.Yellow
                                    )
                                    NiceHashCoinLogoBadge(symbol = row.primaryCoin, size = 30.dp)
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "${row.title} (${row.primaryCoin})",
                                            fontFamily = NiceHashFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = NiceHashColors.InkWhite,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val rigText = buildString {
                                            append("Score ${"%.1f".format(Locale.US, row.profitScore)}")
                                            row.rigs?.let { append(" · $it rigs") }
                                            row.orders?.let { append(" · $it orders") }
                                        }
                                        Text(
                                            text = rigText,
                                            fontFamily = DmMonoFontFamily,
                                            fontSize = 10.5.sp,
                                            color = NiceHashColors.InkSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    NiceHashBrandedLinkButton(
                                        text = "Market",
                                        url = niceHashMarketplaceUrlForAlgo(row.algorithm),
                                        filled = isTop,
                                        compact = true,
                                        testTagName = "nh_opt_seller_open_${row.rank}"
                                    )
                                }
                            }
                        }
                    }
                }
            }

            NiceHashToolkitTab.LAB -> {
                item {
                    NiceHashCalculatorsLabSection(
                        fiat = selectedFiat,
                        btcPriceUsd = btcPriceUsd,
                        usdToCadRate = fx
                    )
                }
            }

            NiceHashToolkitTab.BUYER_LAB -> {
                item {
                    NiceHashBuyerLabSection(
                        fiat = selectedFiat,
                        btcPriceUsd = btcPriceUsd,
                        usdToCadRate = fx
                    )
                }
            }

            NiceHashToolkitTab.ARBITRAGE -> {
                item {
                    NiceHashArbitrageSection(
                        state = state,
                        tickers = tickers,
                        onSelectAlgorithm = onSelectAlgorithm,
                        onRefresh = onRefreshMarketplace,
                        onToggleAutoPoll = onToggleAutoPoll,
                        selectedFiat = selectedFiat,
                        usdToCadRate = fx,
                        onTrackVirtualSession = { newSession ->
                            persistSessions(listOf(newSession) + trackedSessions)
                            activeTab = NiceHashToolkitTab.LIVE_DASHBOARD
                        }
                    )
                }
            }
        }

        // Play-compliant independence note with NiceHash logo lockup
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(NiceHashColors.Charcoal.copy(alpha = 0.85f))
                    .border(1.dp, NiceHashColors.BorderHairline, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NiceHashMarkLogo(size = 24.dp)
                Text(
                    text = "LG Digital's NiceHash Mining Profit Optimizing Toolkit uses NiceHash public API v2 for live remote analytics and fee calculators. Orders are placed directly on NiceHash.com; zero on-device mining occurs.",
                    fontFamily = NiceHashFontFamily,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = NiceHashColors.InkMuted
                )
            }
        }
    }
}
