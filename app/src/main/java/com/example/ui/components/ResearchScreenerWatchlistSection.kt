package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.example.core.CustomWatchlist
import com.example.core.ExchangeCoinCatalogStore
import com.example.core.Formatters
import com.example.domain.engine.KrakenScreenerEngine
import com.example.domain.engine.ScreenerFilterMode
import com.example.domain.models.MarketTicker
import com.example.ui.theme.LgColors
import com.example.viewmodel.LabsUiState
import com.google.firebase.auth.FirebaseUser
import java.util.Locale

@Composable
fun ResearchScreenerWatchlistContent(
    labsState: LabsUiState,
    tickers: List<MarketTicker>,
    firebaseUser: FirebaseUser?,
    onRefreshScreener: () -> Unit,
    onCreateWatchlist: (String, List<String>) -> Unit,
    onDeleteWatchlist: (String) -> Unit,
    onToggleCoinInWatchlist: (String, String) -> Unit,
    onPinWatchlistToWidget: (String) -> Unit,
    onSyncCloudNow: () -> Unit,
    onOpenCoinInTrade: (String) -> Unit,
    onQuickAlertCoin: (String) -> Unit
) {
    var filterMode by remember { mutableStateOf(ScreenerFilterMode.ALL_KRAKEN) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedWatchlistId by remember(labsState.customWatchlists) {
        mutableStateOf(labsState.customWatchlists.firstOrNull()?.id ?: "")
    }
    var newListName by remember { mutableStateOf("") }
    var addCoinPickerSymbol by remember { mutableStateOf("BTC") }

    val catalog = ExchangeCoinCatalogStore.snapshot
    val allKrakenSymbols = remember(catalog.triExchangeCoins, catalog.coins, tickers) {
        catalog.allKrakenEnabledSymbols()
    }

    LaunchedEffect(Unit) {
        if (labsState.screenerTickers.isEmpty() && !labsState.screenerLoading) {
            onRefreshScreener()
        }
    }

    val combinedTickers = remember(labsState.screenerTickers, tickers) {
        val map = LinkedHashMap<String, MarketTicker>()
        tickers.forEach { map[it.symbol.uppercase(Locale.US)] = it }
        labsState.screenerTickers.forEach { live ->
            val prev = map[live.symbol.uppercase(Locale.US)]
            map[live.symbol.uppercase(Locale.US)] = if (prev != null && prev.hourlyPrices.size >= 15) {
                live.copy(hourlyPrices = prev.hourlyPrices)
            } else live
        }
        map.values.toList()
    }

    val activeWatchlist: CustomWatchlist? = labsState.customWatchlists
        .firstOrNull { it.id == selectedWatchlistId }
        ?: labsState.customWatchlists.firstOrNull()

    val screenedRows = remember(combinedTickers, filterMode, searchQuery) {
        KrakenScreenerEngine.screen(combinedTickers, filterMode, searchQuery).take(40)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("research_screener_hub"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Custom Watchlists (Cloud Synced)
        CyberFrameCard(title = "CUSTOM WATCHLISTS · CLOUD SYNC") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    text = if (firebaseUser != null) "FIREBASE SYNCED" else "LOCAL · SIGN IN TO SYNC",
                    color = if (firebaseUser != null) LgColors.Turquoise else LgColors.Gold
                )
                if (firebaseUser != null) {
                    OutlinedButton(
                        onClick = onSyncCloudNow,
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .testTag("watchlist_sync_cloud_button")
                    ) {
                        Icon(
                            Icons.Filled.CloudUpload,
                            contentDescription = "Sync watchlists to Firebase",
                            modifier = Modifier.size(16.dp)
                        )
                        Text("  Sync", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            // Watchlist Tabs
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(labsState.customWatchlists, key = { it.id }) { wl ->
                    val selected = wl.id == activeWatchlist?.id
                    FilterChip(
                        selected = selected,
                        onClick = { selectedWatchlistId = wl.id },
                        label = {
                            Text(
                                text = "${wl.name} (${wl.symbols.size})${if (wl.pinnedToWidget) " ★" else ""}",
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = LgColors.Turquoise.copy(alpha = 0.24f),
                            selectedLabelColor = LgColors.GoldBright,
                            containerColor = LgColors.ElevatedSlate,
                            labelColor = LgColors.InkSecondary
                        ),
                        modifier = Modifier.testTag("watchlist_chip_${wl.id}")
                    )
                }
            }

            // Active Watchlist coins + Widget Pin + Delete
            if (activeWatchlist != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { onPinWatchlistToWidget(activeWatchlist.id) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .testTag("pin_watchlist_widget_button")
                    ) {
                        Icon(
                            Icons.Filled.PushPin,
                            contentDescription = "Pin watchlist to home widget",
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (activeWatchlist.pinnedToWidget) " Pinned to Home Widget" else " Pin Top 4 to Widget",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (labsState.customWatchlists.size > 1) {
                        IconButton(
                            onClick = { onDeleteWatchlist(activeWatchlist.id) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("delete_watchlist_button")
                        ) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "Delete watchlist",
                                tint = LgColors.Crimson
                            )
                        }
                    }
                }

                val tickerMap = remember(combinedTickers) {
                    combinedTickers.associateBy { it.symbol.uppercase(Locale.US) }
                }

                if (activeWatchlist.symbols.isEmpty()) {
                    Text(
                        text = "Tap the bookmark icon on any coin below or pick any Kraken coin to add it to ${activeWatchlist.name}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LgColors.InkMuted
                    )
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(activeWatchlist.symbols, key = { "${activeWatchlist.id}_$it" }) { sym ->
                            val t = tickerMap[sym.uppercase(Locale.US)]
                            val chg = t?.change24hPct ?: 0.0
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(LgColors.ElevatedSlate.copy(alpha = 0.85f))
                                    .border(1.dp, LgColors.Turquoise.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                    .clickable { onOpenCoinInTrade(sym) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CoinAvatar(sym, size = 22.dp)
                                Column {
                                    Text(sym, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = if (t != null && t.priceUsd > 0.0) {
                                            "${Formatters.formatUsd(t.priceUsd)} · ${Formatters.formatPct(chg)}"
                                        } else "Kraken",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (chg >= 0.0) LgColors.Turquoise else LgColors.Crimson
                                    )
                                }
                                IconButton(
                                    onClick = { onToggleCoinInWatchlist(activeWatchlist.id, sym) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = "Remove $sym from watchlist",
                                        tint = LgColors.InkMuted,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Add any Kraken coin to active watchlist
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        CoinDropdownSelector(
                            selectedSymbol = addCoinPickerSymbol,
                            symbols = allKrakenSymbols,
                            onSelectSymbol = { addCoinPickerSymbol = it },
                            label = "Add Any Kraken Coin (${allKrakenSymbols.size})",
                            testTag = "watchlist_add_coin_dropdown",
                            showCatalogScope = false
                        )
                    }
                    Button(
                        onClick = { onToggleCoinInWatchlist(activeWatchlist.id, addCoinPickerSymbol) },
                        modifier = Modifier
                            .heightIn(min = 52.dp)
                            .testTag("watchlist_add_coin_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Add coin to watchlist")
                    }
                }
            }

            // Create new custom watchlist row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newListName,
                    onValueChange = { newListName = it },
                    label = { Text("New Watchlist Name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LgColors.Turquoise,
                        unfocusedBorderColor = LgColors.Gold.copy(alpha = 0.45f),
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("new_watchlist_name_input")
                )
                Button(
                    onClick = {
                        if (newListName.isNotBlank()) {
                            onCreateWatchlist(newListName, listOf("BTC", "ETH", "SOL"))
                            newListName = ""
                        }
                    },
                    enabled = newListName.isNotBlank(),
                    modifier = Modifier
                        .heightIn(min = 52.dp)
                        .testTag("create_watchlist_button")
                ) {
                    Text("Create")
                }
            }
        }

        // 2. Kraken Market Screener
        CyberFrameCard(title = "KRAKEN MARKET SCREENER (${combinedTickers.size} LIVE)") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Filter coins") },
                    label = { Text("Filter Kraken symbol or name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LgColors.Turquoise,
                        unfocusedBorderColor = LgColors.Gold.copy(alpha = 0.45f),
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("screener_search_input")
                )
                Button(
                    onClick = onRefreshScreener,
                    enabled = !labsState.screenerLoading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LgColors.Turquoise,
                        contentColor = LgColors.ObsidianBg
                    ),
                    modifier = Modifier
                        .heightIn(min = 52.dp)
                        .testTag("screener_refresh_button")
                ) {
                    if (labsState.screenerLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = LgColors.ObsidianBg
                        )
                    } else {
                        Icon(Icons.Filled.Refresh, contentDescription = "Scan Kraken coins")
                    }
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ScreenerFilterMode.entries) { mode ->
                    FilterChip(
                        selected = filterMode == mode,
                        onClick = { filterMode = mode },
                        label = { Text(mode.label, style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = LgColors.Gold.copy(alpha = 0.25f),
                            selectedLabelColor = LgColors.GoldBright,
                            containerColor = LgColors.ElevatedSlate,
                            labelColor = LgColors.InkSecondary
                        ),
                        modifier = Modifier.testTag("screener_filter_${mode.name.lowercase()}")
                    )
                }
            }

            labsState.screenerError?.let { err ->
                Text(text = err, color = LgColors.AmberWarn, style = MaterialTheme.typography.labelSmall)
            }

            if (screenedRows.isEmpty()) {
                Text(
                    text = if (labsState.screenerLoading) "Scanning live Kraken USD markets..."
                    else "No Kraken coins match this filter.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LgColors.InkMuted,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    screenedRows.forEach { row ->
                        val isSaved = activeWatchlist?.symbols?.any {
                            it.equals(row.symbol, ignoreCase = true)
                        } == true
                        val chgColor = if (row.change24hPct >= 0.0) LgColors.Turquoise else LgColors.Crimson
                        val rsiColor = when {
                            row.rsi14 <= 34.0 -> LgColors.Turquoise
                            row.rsi14 >= 68.0 -> LgColors.Crimson
                            else -> LgColors.Gold
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(LgColors.ElevatedSlate.copy(alpha = 0.72f))
                                .border(1.dp, LgColors.Turquoise.copy(alpha = 0.24f), RoundedCornerShape(12.dp))
                                .clickable { onOpenCoinInTrade(row.symbol) }
                                .padding(horizontal = 10.dp, vertical = 9.dp)
                                .testTag("screener_row_${row.symbol.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CoinAvatar(row.symbol, size = 32.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = row.symbol,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    StatusPill(row.signalTag, rsiColor)
                                }
                                Text(
                                    text = "Vol ${Formatters.formatCompactUsd(row.volume24hUsd)} · RSI ${"%.0f".format(Locale.US, row.rsi14)} · ${"%.1f".format(Locale.US, row.volumeSpikeRatio)}x",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LgColors.InkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = Formatters.formatUsd(row.priceUsd),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = Formatters.formatPct(row.change24hPct),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = chgColor,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            if (activeWatchlist != null) {
                                IconButton(
                                    onClick = { onToggleCoinInWatchlist(activeWatchlist.id, row.symbol) },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                        contentDescription = "Toggle ${row.symbol} in watchlist",
                                        tint = if (isSaved) LgColors.GoldBright else LgColors.InkMuted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onQuickAlertCoin(row.symbol) },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.NotificationsActive,
                                    contentDescription = "Create alert for ${row.symbol}",
                                    tint = LgColors.Turquoise,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(
                                onClick = { onOpenCoinInTrade(row.symbol) },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CandlestickChart,
                                    contentDescription = "Trade ${row.symbol}",
                                    tint = LgColors.CyanGlow,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
