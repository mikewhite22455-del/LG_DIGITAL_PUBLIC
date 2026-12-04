package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.Formatters
import com.example.core.ShareHoldingSlice
import com.example.domain.models.ExecutionMode
import com.example.domain.models.MarketTicker
import com.example.ui.theme.LgColors
import com.example.viewmodel.TradeUiState
import com.example.viewmodel.VaultUiState
import kotlin.math.roundToInt

@Composable
fun PortfolioSummaryWidget(
    vaultState: VaultUiState,
    tickers: List<MarketTicker>,
    isRefreshing: Boolean,
    isWide: Boolean,
    onRefresh: () -> Unit,
    onOpenTrade: () -> Unit,
    onSelectHolding: (String) -> Unit,
    tradeState: TradeUiState? = null,
    onOpenExchangeConfig: () -> Unit = {},
    onOpenResearchHub: () -> Unit = {},
    firebaseUser: com.google.firebase.auth.FirebaseUser? = null,
    onSignedInUser: (com.google.firebase.auth.FirebaseUser) -> Unit = {},
    onSignedOut: () -> Unit = {},
    onSaveCloudStrategy: ((symbol: String, dcaUsd: Double, cadenceDays: Int, trailPct: Double, tpPct: Double) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isLiveMode = tradeState?.executionMode == ExecutionMode.LIVE
    val liveSnap = tradeState?.liveAccountSnapshot
    val activeEquityUsd = if (isLiveMode) (liveSnap?.totalEquityUsd ?: 0.0) else vaultState.totalPortfolioEquityUsd
    val activeCashUsd = if (isLiveMode) (liveSnap?.availableCashUsd ?: 0.0) else vaultState.account.usdBalance
    val activeHoldingsValueUsd = if (isLiveMode) (liveSnap?.holdingsValueUsd ?: 0.0) else vaultState.holdingsValueUsd
    val activeHoldingsCount = if (isLiveMode) (liveSnap?.holdings?.size ?: 0) else vaultState.holdings.size

    val dailyPositive = vaultState.dailyPnlUsd >= 0.0
    val dailyColor = if (dailyPositive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    val totalReturnPositive = vaultState.totalReturnUsd >= 0.0
    val unrealizedPositive = vaultState.unrealizedPnlUsd >= 0.0
    val realizedPositive = vaultState.realizedTodayPnlUsd >= 0.0

    val totalEquity = activeEquityUsd.coerceAtLeast(0.0)
    val investedRatio = if (totalEquity > 0.0) {
        (activeHoldingsValueUsd / totalEquity).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }
    val investedPctInt = (investedRatio * 100f).roundToInt().coerceIn(0, 100)
    val cashPctInt = if (totalEquity > 0.0) (100 - investedPctInt).coerceIn(0, 100) else 0

    val priceMap = remember(tickers) { tickers.associateBy { it.symbol } }
    var showSharePnlSheet by remember { mutableStateOf(false) }
    var showInviteTraderSheet by remember { mutableStateOf(false) }

    if (showInviteTraderSheet) {
        InviteTraderSheet(onDismiss = { showInviteTraderSheet = false })
    }

    if (showSharePnlSheet) {
        val shareHoldings = remember(isLiveMode, liveSnap, vaultState.holdings, priceMap, totalEquity) {
            if (isLiveMode) {
                liveSnap?.holdings.orEmpty()
                    .sortedByDescending { it.valueUsd }
                    .take(3)
                    .map { h ->
                        val wt = if (totalEquity > 0.0) ((h.valueUsd / totalEquity) * 100.0).roundToInt().coerceIn(1, 100) else 0
                        val chg = priceMap[h.symbol]?.change24hPct ?: 0.0
                        ShareHoldingSlice(symbol = h.symbol, weightPct = wt, changePct = chg)
                    }
            } else {
                vaultState.holdings
                    .map { h ->
                        val livePx = priceMap[h.symbol]?.priceUsd ?: h.avgEntryPrice
                        val valueUsd = h.quantity * livePx
                        val pnlPct = if (h.avgEntryPrice > 0.0) ((livePx - h.avgEntryPrice) / h.avgEntryPrice) * 100.0 else 0.0
                        Triple(h.symbol, valueUsd, pnlPct)
                    }
                    .sortedByDescending { it.second }
                    .take(3)
                    .map { (sym, valueUsd, pnlPct) ->
                        val wt = if (totalEquity > 0.0) ((valueUsd / totalEquity) * 100.0).roundToInt().coerceIn(1, 100) else 0
                        ShareHoldingSlice(symbol = sym, weightPct = wt, changePct = pnlPct)
                    }
            }
        }
        val startingBaseline = (activeEquityUsd - vaultState.totalReturnUsd).coerceAtLeast(1.0)
        val allTimePct = if (isLiveMode) 0.0 else (vaultState.totalReturnUsd / startingBaseline) * 100.0

        SharePnlCardSheet(
            isLiveMode = isLiveMode,
            venueLabel = tradeState?.liveExecutionRoute?.shortBadge ?: "EXCHANGE",
            totalEquityUsd = activeEquityUsd,
            cashUsd = activeCashUsd,
            holdingsValueUsd = activeHoldingsValueUsd,
            allTimeReturnUsd = if (isLiveMode) 0.0 else vaultState.totalReturnUsd,
            allTimeReturnPct = allTimePct,
            dailyPnlUsd = if (isLiveMode) 0.0 else vaultState.dailyPnlUsd,
            dailyPnlPct = if (isLiveMode) 0.0 else vaultState.dailyPnlPct,
            topHoldings = shareHoldings,
            onDismiss = { showSharePnlSheet = false }
        )
    }

    CyberFrameCard(
        title = if (isLiveMode) {
            "LIVE PORTFOLIO · ${tradeState?.liveExecutionRoute?.shortBadge ?: "EXCHANGE"}"
        } else {
            "PAPER PORTFOLIO · SIMULATED"
        },
        modifier = modifier
            .fillMaxWidth()
            .testTag("portfolio_summary_widget")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Status & Refresh Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = LgColors.ElevatedSlate,
                        border = BorderStroke(1.dp, if (isLiveMode) LgColors.Turquoise else LgColors.Gold.copy(alpha = 0.55f))
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AccountBalanceWallet,
                            contentDescription = "Portfolio Summary",
                            tint = if (isLiveMode) LgColors.Turquoise else LgColors.Gold,
                            modifier = Modifier
                                .padding(7.dp)
                                .size(18.dp)
                        )
                    }
                    Text(
                        text = when {
                            isLiveMode && tradeState?.isSyncingLiveBalance == true ->
                                "Syncing live ${tradeState.liveExecutionRoute.shortBadge} balances..."
                            isLiveMode && liveSnap?.isConfigured == false ->
                                liveSnap.statusMessage.ifBlank { "Connect exchange API keys to sync live balance" }
                            isLiveMode && tradeState?.liveBalanceError != null ->
                                tradeState.liveBalanceError
                            isLiveMode ->
                                "Live synced · ${tradeState?.liveExecutionRoute?.shortBadge}"
                            else ->
                                "Paper holdings · market-price estimates"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isLiveMode) LgColors.Turquoise else LgColors.InkSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalIconButton(
                        onClick = { showInviteTraderSheet = true },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = LgColors.ElevatedSlate,
                            contentColor = LgColors.Turquoise
                        ),
                        modifier = Modifier.testTag("portfolio_invite_trader_button")
                    ) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = "Invite a trader to LG Digital")
                    }

                    FilledTonalIconButton(
                        onClick = { showSharePnlSheet = true },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = LgColors.ElevatedSlate,
                            contentColor = LgColors.GoldBright
                        ),
                        modifier = Modifier.testTag("portfolio_share_pnl_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "Share branded PnL card")
                    }

                    FilledTonalIconButton(
                        onClick = onRefresh,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = LgColors.ElevatedSlate,
                            contentColor = LgColors.Turquoise
                        ),
                        modifier = Modifier.testTag("portfolio_summary_refresh_button")
                    ) {
                        if (isRefreshing || (isLiveMode && tradeState?.isSyncingLiveBalance == true)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = LgColors.Turquoise)
                        } else {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh portfolio valuation")
                        }
                    }
                }
            }

            // Primary KPI Row: Total Portfolio Value + Mode / Daily P&L Highlight Card
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (isLiveMode) "LIVE EXCHANGE EQUITY" else "TOTAL PORTFOLIO VALUE",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isLiveMode) LgColors.Turquoise else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = Formatters.formatUsd(activeEquityUsd),
                        style = MaterialTheme.typography.headlineLarge,
                        color = if (isLiveMode) LgColors.CyanGlow else MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("portfolio_total_value_text")
                    )
                    if (isLiveMode) {
                        Text(
                            text = "Live Trading Budget: ${Formatters.formatUsd(activeCashUsd)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = LgColors.GoldBright,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        val returnPrefix = if (vaultState.totalReturnUsd > 0) "+" else ""
                        Text(
                            text = "All-time: $returnPrefix${Formatters.formatUsd(vaultState.totalReturnUsd)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (totalReturnPositive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.size(10.dp))

                if (isLiveMode) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = LgColors.Turquoise.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, LgColors.Turquoise.copy(alpha = 0.65f)),
                        modifier = Modifier.testTag("portfolio_live_mode_badge")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "LIVE ARMED",
                                style = MaterialTheme.typography.labelSmall,
                                color = LgColors.Turquoise,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = tradeState?.liveExecutionRoute?.shortBadge ?: "DIRECT",
                                style = MaterialTheme.typography.titleSmall,
                                color = LgColors.GoldBright,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (liveSnap?.isSynced == true) "$activeHoldingsCount live assets" else "Tap refresh",
                                style = MaterialTheme.typography.labelSmall,
                                color = LgColors.InkSecondary
                            )
                        }
                    }
                } else {
                    // Daily P&L Badge Card (Paper Mode)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = dailyColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, dailyColor.copy(alpha = 0.48f)),
                        modifier = Modifier.testTag("portfolio_daily_pnl_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (dailyPositive) Icons.Filled.TrendingUp else Icons.Filled.TrendingDown,
                                    contentDescription = if (dailyPositive) "Daily gain" else "Daily loss",
                                    tint = dailyColor,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "DAILY P&L",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = dailyColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            val signedPnl = (if (vaultState.dailyPnlUsd > 0) "+" else "") + Formatters.formatUsd(vaultState.dailyPnlUsd)
                            Text(
                                text = signedPnl,
                                style = MaterialTheme.typography.titleMedium,
                                color = dailyColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("portfolio_daily_pnl_usd")
                            )
                            Text(
                                text = Formatters.formatPct(vaultState.dailyPnlPct),
                                style = MaterialTheme.typography.labelMedium,
                                color = dailyColor,
                                modifier = Modifier.testTag("portfolio_daily_pnl_pct")
                            )
                        }
                    }
                }
            }

            // Capital Allocation Progress (Invested vs Cash)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${if (isLiveMode) "Spot Assets" else "Invested"} $investedPctInt% (${Formatters.formatUsd(activeHoldingsValueUsd)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Cash $cashPctInt% (${Formatters.formatUsd(activeCashUsd)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                LinearProgressIndicator(
                    progress = { investedRatio },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f)
                )
            }

            // Keep paper chart analytics; live mode still gets the same Research Hub entry as paper HOME.
            if (!isLiveMode) {
                PortfolioValueLineChart(
                    vaultState = vaultState,
                    tickers = tickers,
                    showExtendedAnalytics = false,
                    onSaveCloudStrategy = onSaveCloudStrategy
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = LgColors.ElevatedSlate.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, LgColors.Turquoise.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenResearchHub)
                    .testTag("home_open_research_hub_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Analytics,
                            contentDescription = "Open Research Hub",
                            tint = LgColors.Turquoise,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "RESEARCH HUB · ANALYSIS & DCA",
                                style = MaterialTheme.typography.labelMedium,
                                color = LgColors.GoldBright,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Drawdown, Sharpe, Correlation, DCA Sim, Cloud Sync & CSV",
                                style = MaterialTheme.typography.labelSmall,
                                color = LgColors.InkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        text = "OPEN →",
                        style = MaterialTheme.typography.labelMedium,
                        color = LgColors.Turquoise,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // 4-Metric Breakdown
            val unrealizedStr = (if (vaultState.unrealizedPnlUsd > 0) "+" else "") + Formatters.formatUsd(vaultState.unrealizedPnlUsd)
            val realizedStr = (if (vaultState.realizedTodayPnlUsd > 0) "+" else "") + Formatters.formatUsd(vaultState.realizedTodayPnlUsd)

            if (isLiveMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricTile(
                        label = "Live Cash Budget",
                        value = Formatters.formatUsd(activeCashUsd),
                        valueColor = LgColors.GoldBright,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Live Spot ($activeHoldingsCount)",
                        value = Formatters.formatUsd(activeHoldingsValueUsd),
                        valueColor = LgColors.Turquoise,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricTile(
                        label = "Available Cash",
                        value = Formatters.formatUsd(vaultState.account.usdBalance),
                        valueColor = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Positions (${vaultState.holdings.size})",
                        value = Formatters.formatUsd(vaultState.holdingsValueUsd),
                        valueColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Unrealized P&L",
                        value = unrealizedStr,
                        valueColor = if (unrealizedPositive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Realized 24h",
                        value = realizedStr,
                        valueColor = if (realizedPositive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricTile(
                            label = "Available Cash",
                            value = Formatters.formatUsd(vaultState.account.usdBalance),
                            valueColor = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "Positions (${vaultState.holdings.size})",
                            value = Formatters.formatUsd(vaultState.holdingsValueUsd),
                            valueColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricTile(
                            label = "Unrealized P&L",
                            value = unrealizedStr,
                            valueColor = if (unrealizedPositive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "Realized 24h",
                            value = realizedStr,
                            valueColor = if (realizedPositive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Active Holdings Chips
            if (isLiveMode) {
                val liveHoldings = liveSnap?.holdings.orEmpty()
                if (liveHoldings.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(liveHoldings, key = { it.symbol }) { holding ->
                            AssistChip(
                                onClick = { onSelectHolding(holding.symbol) },
                                leadingIcon = { CoinAvatar(symbol = holding.symbol, size = 20.dp) },
                                label = {
                                    Text(
                                        text = "${holding.symbol} ${Formatters.formatQty(holding.quantity)} (${Formatters.formatUsd(holding.valueUsd)})",
                                        color = LgColors.Turquoise,
                                        maxLines = 1
                                    )
                                },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                ),
                                modifier = Modifier.testTag("portfolio_live_holding_chip_${holding.symbol}")
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                            .border(1.dp, LgColors.Turquoise.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            .clickable {
                                if (liveSnap?.isConfigured == false) onOpenExchangeConfig() else onOpenTrade()
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (liveSnap?.isConfigured == false) {
                                "Connect your ${tradeState?.liveExecutionRoute?.shortBadge ?: "exchange"} API keys to display live portfolio balances."
                            } else {
                                "No open live spot crypto balances synced on ${tradeState?.liveExecutionRoute?.shortBadge ?: "exchange"}."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        TextButton(
                            onClick = {
                                if (liveSnap?.isConfigured == false) onOpenExchangeConfig() else onOpenTrade()
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("portfolio_live_action_button")
                        ) {
                            Text(if (liveSnap?.isConfigured == false) "API Keys" else "Trade", color = LgColors.GoldBright)
                        }
                    }
                }
            } else if (vaultState.holdings.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(vaultState.holdings, key = { it.symbol }) { holding ->
                        val livePx = priceMap[holding.symbol]?.priceUsd ?: holding.avgEntryPrice
                        val posValue = holding.quantity * livePx
                        val posPnlPct = if (holding.avgEntryPrice > 0.0) {
                            ((livePx - holding.avgEntryPrice) / holding.avgEntryPrice) * 100.0
                        } else 0.0
                        val up = posPnlPct >= 0.0

                        AssistChip(
                            onClick = { onSelectHolding(holding.symbol) },
                            leadingIcon = { CoinAvatar(symbol = holding.symbol, size = 20.dp) },
                            label = {
                                Text(
                                    text = "${holding.symbol} ${Formatters.formatUsd(posValue)} (${Formatters.formatPct(posPnlPct)})",
                                    color = if (up) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                    maxLines = 1
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier.testTag("portfolio_holding_chip_${holding.symbol}")
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenTrade)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "100% cash allocation — open a paper trade to track live P&L",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    TextButton(
                        onClick = onOpenTrade,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("portfolio_open_trade_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CandlestickChart,
                            contentDescription = null,
                            modifier = Modifier.padding(end = 4.dp).size(16.dp)
                        )
                        Text("Trade")
                    }
                }
            }
        }
    }
}
