package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.ExchangeCoinCatalogStore
import com.example.core.Formatters
import com.example.domain.engine.PortfolioAnalyticsEngine
import com.example.domain.models.MarketTicker
import com.example.domain.models.UiState
import com.example.ui.theme.LgColors
import com.example.viewmodel.LabsUiState
import com.example.viewmodel.VaultUiState
import com.google.firebase.auth.FirebaseUser
import java.util.Locale

/**
 * Dedicated Research -> Analysis Hub housing all moved portfolio risk & quant analysis tools
 * (Drawdown & Sharpe/Sortino ratios, 30D Volatility Heatmap, Asset Correlation Matrix with logos,
 * Volume by Asset, Cloud Sync, CSV/P&L exports, plus full-Kraken 24h OHLC Quant Projection).
 */
@Composable
fun ResearchAnalysisHubContent(
    labsState: LabsUiState,
    vaultState: VaultUiState,
    tickers: List<MarketTicker>,
    firebaseUser: FirebaseUser? = null,
    onSignedInUser: (FirebaseUser) -> Unit = {},
    onSignedOut: () -> Unit = {},
    onAnalyzeResearch: (String) -> Unit,
    onSaveWatchlist: (String, Double, String, String) -> Unit,
    onOpenCoinInTrade: (String) -> Unit,
    tradeState: com.example.viewmodel.TradeUiState? = null
) {
    val context = LocalContext.current
    val effectiveVaultState = remember(vaultState, tradeState, tickers) {
        projectLiveVaultStateForAnalytics(vaultState, tradeState, tickers)
    }
    val catalog = ExchangeCoinCatalogStore.snapshot
    val allKrakenSymbols = remember(catalog.triExchangeCoins, catalog.coins, tickers) {
        val merged = LinkedHashSet<String>()
        tickers.filter { it.priceUsd > 0.0 }.forEach { merged.add(it.symbol.uppercase()) }
        catalog.allKrakenEnabledSymbols().forEach { merged.add(it) }
        merged.toList()
    }

    val (points, _) = remember(
        effectiveVaultState.account.usdBalance,
        effectiveVaultState.totalPortfolioEquityUsd,
        effectiveVaultState.dailyPnlUsd,
        effectiveVaultState.holdings,
        effectiveVaultState.tradeLog,
        tickers
    ) {
        attachPortfolioRsi(buildPortfolioValueSeries(effectiveVaultState, tickers, 30), period = 14)
    }

    val volatility = remember(points) { computePortfolioVolatility(points) }
    val drawdownSummary = remember(points) { PortfolioAnalyticsEngine.computeDrawdownAndRatios(points) }
    val heldSymbols = remember(effectiveVaultState.holdings) {
        effectiveVaultState.holdings.map { it.symbol.uppercase(Locale.US) }.toSet()
    }
    val correlationMatrix = remember(tickers, heldSymbols) {
        PortfolioAnalyticsEngine.computeCorrelationMatrix(tickers, heldSymbols, maxAssets = 6)
    }
    val volatilityHeatmap = remember(points) {
        buildPortfolioVolatilityHeatmap(points, rollingWindow = 5)
    }
    val assetVolume = remember(effectiveVaultState.tradeLog) {
        buildAssetVolumeSeries(effectiveVaultState, 30)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("research_analysis_hub"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Live Kraken Coin Quant Analysis (All Kraken Coins Enabled)
        CyberFrameCard(title = "LIVE KRAKEN COIN ANALYSIS (${allKrakenSymbols.size} COINS)") {
            CoinDropdownSelector(
                selectedSymbol = labsState.researchSymbol,
                symbols = allKrakenSymbols,
                onSelectSymbol = onAnalyzeResearch,
                label = "Analyze Any Kraken Coin",
                testTag = "research_analysis_coin_dropdown",
                showCatalogScope = true
            )

            when (val rs = labsState.researchProjection) {
                is UiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = LgColors.Turquoise)
                    }
                }
                is UiState.Error -> {
                    Text(
                        text = rs.message,
                        color = LgColors.Crimson,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                is UiState.Success -> {
                    val proj = rs.data
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                onSaveWatchlist(
                                    proj.symbol,
                                    proj.projected24hPrice,
                                    proj.regimeLabel,
                                    "RSI ${"%.1f".format(proj.rsi14)} · ATR ${Formatters.formatUsd(proj.atr14)}"
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("research_save_watchlist_button")
                        ) {
                            Icon(Icons.Filled.BookmarkAdd, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                            Text("Watchlist")
                        }
                        OutlinedButton(
                            onClick = { onOpenCoinInTrade(proj.symbol) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("research_open_trade_button")
                        ) {
                            Icon(Icons.Filled.CandlestickChart, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                            Text("Trade ${proj.symbol}")
                        }
                    }
                }
            }
        }

        // 2. Max Drawdown & Risk Ratios (Sharpe / Sortino)
        CyberFrameCard(title = "PORTFOLIO RISK & DRAWDOWN SUITE") {
            DrawdownAndRatiosCard(summary = drawdownSummary)
            VolatilityHeatmapCard(summary = volatilityHeatmap)
            AssetCorrelationHeatmapCard(result = correlationMatrix)
            VolumeByAssetBarChart(items = assetVolume, windowDays = 30)
            PortfolioExportActionBar(
                onExportCsv = {
                    val csv = PortfolioAnalyticsEngine.buildTradeLedgerCsv(vaultState, volatility, drawdownSummary)
                    PortfolioAnalyticsEngine.launchShareText(
                        context = context,
                        subject = "LG Digital Trade Ledger (CSV)",
                        mimeType = "text/csv",
                        body = csv
                    )
                },
                onExportReport = {
                    val report = PortfolioAnalyticsEngine.buildPerformanceReportText(vaultState, volatility, drawdownSummary)
                    PortfolioAnalyticsEngine.launchShareText(
                        context = context,
                        subject = "LG Digital Portfolio Performance & Risk Report",
                        mimeType = "text/plain",
                        body = report
                    )
                }
            )
        }

        // 3. Cloud Sync Panel (Google Sign-In · App & Web)
        CyberFrameCard(title = "CLOUD SYNC · MOBILE & WEB") {
            CloudSyncPanel(
                currentUser = firebaseUser,
                vaultState = vaultState,
                onSignedInUser = onSignedInUser,
                onSignedOut = onSignedOut
            )
        }
    }
}

/**
 * Dedicated Research -> DCA Hub housing the DCA & Trailing Stop Simulator with
 * full Kraken coin coverage, recurring cadence controls, multi-year projections, and cloud rule saving.
 */
@Composable
fun ResearchDcaHubContent(
    labsState: LabsUiState,
    tickers: List<MarketTicker>,
    onSelectDcaSymbol: (String) -> Unit,
    onSaveCloudStrategy: ((symbol: String, dcaUsd: Double, cadenceDays: Int, trailPct: Double, tpPct: Double) -> Unit)? = null,
    onOpenCoinInTrade: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("research_dca_hub"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        CyberFrameCard(title = "KRAKEN DCA & TRAILING STOP PLANNER") {
            DcaTrailingStopSimulatorCard(
                tickers = tickers,
                initialSymbol = labsState.dcaSymbol,
                overrideTicker = labsState.dcaLiveTicker,
                isLoadingCoinHistory = labsState.dcaLoading,
                onSelectDcaSymbol = onSelectDcaSymbol,
                onSaveCloudStrategy = onSaveCloudStrategy
            )
            OutlinedButton(
                onClick = { onOpenCoinInTrade(labsState.dcaSymbol) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("dca_open_in_trade_button")
            ) {
                Icon(Icons.Filled.CandlestickChart, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                Text("Open ${labsState.dcaSymbol} in Live / Paper Trade Desk")
            }
        }
    }
}
