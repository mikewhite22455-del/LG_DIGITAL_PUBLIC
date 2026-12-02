package com.example.ui.components

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.ExchangeCoinCatalogStore
import com.example.core.Formatters
import com.example.domain.models.MarketTicker
import com.example.ui.theme.LgColors
import com.example.viewmodel.LabsUiState
import com.example.viewmodel.VaultUiState
import com.example.widget.LgPortfolioWidgetProvider
import com.example.widget.LgTickerWatchWidgetProvider
import java.util.Locale

@Composable
fun ResearchWidgetsHubContent(
    labsState: LabsUiState,
    vaultState: VaultUiState,
    tickers: List<MarketTicker>,
    onUpdatePinnedSymbols: (List<String>) -> Unit
) {
    val context = LocalContext.current
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val catalog = ExchangeCoinCatalogStore.snapshot
    val allKrakenSymbols = remember(catalog.triExchangeCoins, catalog.coins, tickers) {
        catalog.allKrakenEnabledSymbols()
    }

    val pinned = labsState.widgetPinnedSymbols.let { list ->
        val padded = list.toMutableList()
        val defaults = listOf("BTC", "ETH", "SOL", "XRP")
        defaults.forEach { d -> if (padded.size < 4 && d !in padded) padded.add(d) }
        padded.take(4)
    }

    val tickerBySym = remember(tickers, labsState.screenerTickers) {
        val m = LinkedHashMap<String, MarketTicker>()
        labsState.screenerTickers.forEach { m[it.symbol.uppercase(Locale.US)] = it }
        tickers.forEach { m[it.symbol.uppercase(Locale.US)] = it }
        m
    }

    fun requestPin(providerClass: Class<*>, label: String) {
        val manager = AppWidgetManager.getInstance(context)
        val provider = ComponentName(context, providerClass)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager.isRequestPinAppWidgetSupported) {
            val ok = manager.requestPinAppWidget(provider, null, null)
            statusMessage = if (ok) "Requested Android launcher to pin \"$label\" to your home screen."
            else "Long-press your Android home screen → Widgets → LG Digital to add \"$label\"."
        } else {
            statusMessage = "Long-press your Android home screen → Widgets → LG Digital to add \"$label\"."
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("research_widgets_hub"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Live Interactive Preview of the Android Portfolio Home Widget
        CyberFrameCard(title = "ANDROID HOME SCREEN WIDGETS") {
            Text(
                text = "Pin live portfolio equity, 24h P&L, and your favorite Kraken coins directly onto your Android home screen.",
                style = MaterialTheme.typography.bodySmall,
                color = LgColors.InkSecondary
            )

            // Preview Mock of LG Portfolio Widget
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(LgColors.ObsidianBg, LgColors.ElevatedSlate)
                        )
                    )
                    .border(1.dp, LgColors.Turquoise.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "LG DIGITAL · PORTFOLIO WIDGET",
                        style = MaterialTheme.typography.labelSmall,
                        color = LgColors.GoldBright,
                        fontWeight = FontWeight.Bold
                    )
                    StatusPill("LIVE PREVIEW", LgColors.Turquoise)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = Formatters.formatUsd(vaultState.totalPortfolioEquityUsd),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    val pos = vaultState.dailyPnlUsd >= 0.0
                    StatusPill(
                        text = "${if (pos) "+" else ""}${Formatters.formatUsd(vaultState.dailyPnlUsd)} (${Formatters.formatPct(vaultState.dailyPnlPct)})",
                        color = if (pos) LgColors.Turquoise else LgColors.Crimson
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pinned.take(3).forEach { sym ->
                        val t = tickerBySym[sym.uppercase(Locale.US)]
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(LgColors.PanelSlate.copy(alpha = 0.78f))
                                .border(0.8.dp, LgColors.Gold.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                CoinAvatar(sym, size = 16.dp)
                                Text(sym, style = MaterialTheme.typography.labelMedium, color = LgColors.GoldBright, fontWeight = FontWeight.Bold)
                            }
                            Text(
                                text = t?.let { Formatters.formatUsd(it.priceUsd) } ?: "—",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = t?.let { Formatters.formatPct(it.change24hPct) } ?: "—",
                                style = MaterialTheme.typography.labelSmall,
                                color = if ((t?.change24hPct ?: 0.0) >= 0.0) LgColors.Turquoise else LgColors.Crimson
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { requestPin(LgPortfolioWidgetProvider::class.java, "LG Digital Portfolio") },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LgColors.Gold,
                        contentColor = LgColors.ObsidianBg
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("pin_portfolio_widget_button")
                ) {
                    Icon(Icons.Filled.AddToHomeScreen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("  Pin Portfolio", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { requestPin(LgTickerWatchWidgetProvider::class.java, "LG Kraken Ticker Strip") },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("pin_ticker_widget_button")
                ) {
                    Icon(Icons.Filled.Widgets, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("  Pin 4-Coin Bar")
                }
            }

            statusMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.Turquoise
                )
            }
        }

        // 2. Customize the 4 Pinned Kraken Coins shown on Home Screen Widgets
        CyberFrameCard(title = "CUSTOMIZE 4 PINNED WIDGET COINS") {
            Text(
                text = "Pick any 4 active Kraken coins to appear on both your Portfolio and Ticker Strip home widgets.",
                style = MaterialTheme.typography.bodySmall,
                color = LgColors.InkMuted
            )

            pinned.forEachIndexed { idx, sym ->
                Box(modifier = Modifier.fillMaxWidth()) {
                    CoinDropdownSelector(
                        selectedSymbol = sym,
                        symbols = allKrakenSymbols,
                        onSelectSymbol = { chosen ->
                            val updated = pinned.toMutableList()
                            updated[idx] = chosen.uppercase(Locale.US)
                            onUpdatePinnedSymbols(updated)
                            statusMessage = "Updated widget slot #${idx + 1} to ${chosen.uppercase(Locale.US)} and pushed live Kraken quote."
                        },
                        label = "Widget Slot #${idx + 1} (Kraken Live)",
                        testTag = "widget_slot_dropdown_${idx + 1}",
                        showCatalogScope = false
                    )
                }
            }
        }
    }
}
