package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.core.CoinAssets
import com.example.core.ExchangeCoinCatalogStore
import com.example.core.ExchangeListedCoin
import com.example.ui.theme.LgColors
import com.example.ui.theme.RussoOneFontFamily

/**
 * Trade-tab coin selector. Anchor and dialog follow the 2.2.3 layout (label-only header, simple
 * searchable list with a Close action) while still listing every coin in the live exchange catalog.
 */
@Composable
fun TradeCoinDropdownSelector(
    selectedSymbol: String,
    symbols: List<String>,
    onSelectSymbol: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Active Trading Coin",
    testTag: String = "trade_coin_dropdown"
) {
    var expanded by remember { mutableStateOf(false) }
    val labelFor: (String) -> String = { sym ->
        val entry = CoinAssets.find(sym)
        if (entry != null) "${entry.symbol} · ${entry.name}" else sym
    }

    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            LgColors.PanelSlate.copy(alpha = 0.96f),
                            LgColors.ElevatedSlate.copy(alpha = 0.92f)
                        )
                    )
                )
                .border(
                    width = 1.4.dp,
                    color = if (expanded) LgColors.Turquoise else LgColors.Gold.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(12.dp)
                )
                .clickable { expanded = true }
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag(testTag),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                CoinAvatar(symbol = selectedSymbol, size = 30.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = LgColors.Turquoise,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = labelFor(selectedSymbol),
                        fontFamily = RussoOneFontFamily,
                        fontSize = 14.sp,
                        letterSpacing = 0.5.sp,
                        color = LgColors.GoldBright,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = "Open coin dropdown",
                tint = LgColors.GoldBright,
                modifier = Modifier.size(24.dp)
            )
        }

        if (expanded) {
            TradeCoinPickerDialog(
                title = label,
                selectedSymbol = selectedSymbol,
                extraSymbols = symbols,
                labelFor = labelFor,
                testTag = testTag,
                onSelectSymbol = {
                    onSelectSymbol(it)
                    expanded = false
                },
                onDismiss = { expanded = false }
            )
        }
    }
}

@Composable
internal fun TradeCoinPickerDialog(
    title: String,
    selectedSymbol: String,
    extraSymbols: List<String>,
    labelFor: (String) -> String,
    testTag: String,
    onSelectSymbol: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val catalog = ExchangeCoinCatalogStore.snapshot
    var query by remember { mutableStateOf("") }

    val allCoins by remember(catalog.coins, catalog.triExchangeCoins, extraSymbols, selectedSymbol) {
        derivedStateOf {
            val bySymbol = LinkedHashMap<String, ExchangeListedCoin>()
            catalog.coins.forEach { bySymbol[it.symbol.uppercase()] = it }
            catalog.triExchangeCoins.forEach { coin ->
                val sym = coin.symbol.uppercase()
                if (!bySymbol.containsKey(sym)) {
                    bySymbol[sym] = coin
                }
            }
            (extraSymbols + selectedSymbol).forEach { raw ->
                val sym = raw.trim().uppercase()
                if (sym.isNotBlank() && !bySymbol.containsKey(sym)) {
                    bySymbol[sym] = ExchangeListedCoin(
                        symbol = sym,
                        name = CoinAssets.find(sym)?.name ?: sym,
                        exchanges = listOf(catalog.activeScopeLabel),
                        primaryPair = "$sym/USD"
                    )
                }
            }
            bySymbol.values.toList()
        }
    }
    val filtered by remember(allCoins, query) {
        derivedStateOf {
            val q = query.trim().lowercase()
            if (q.isEmpty()) {
                allCoins
            } else {
                allCoins
                    .filter { it.symbol.lowercase().contains(q) || it.name.lowercase().contains(q) }
                    .sortedWith(
                        compareBy<ExchangeListedCoin>(
                            { !it.symbol.equals(q, ignoreCase = true) },
                            { !it.symbol.lowercase().startsWith(q) },
                            { !it.name.lowercase().startsWith(q) },
                            { it.symbol }
                        )
                    )
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = LgColors.PanelSlate
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = LgColors.GoldBright
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search ticker or name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LgColors.Turquoise,
                        unfocusedBorderColor = LgColors.Turquoise.copy(alpha = 0.7f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("${testTag}_search")
                )
                Text(
                    text = "USD markets only; exchange and regional availability may vary.",
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.InkSecondary
                )
                if (filtered.isEmpty()) {
                    Text(
                        text = "No matching coins",
                        color = LgColors.InkSecondary,
                        modifier = Modifier.padding(12.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 80.dp, max = 360.dp)
                    ) {
                        items(filtered, key = { it.symbol }) { coin ->
                            val selected = coin.symbol.equals(selectedSymbol, ignoreCase = true)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectSymbol(coin.symbol) }
                                    .padding(horizontal = 4.dp, vertical = 10.dp)
                                    .testTag("${testTag}_option_${coin.symbol}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CoinAvatar(symbol = coin.symbol, size = 26.dp)
                                Text(
                                    text = if (CoinAssets.find(coin.symbol) != null) {
                                        labelFor(coin.symbol)
                                    } else {
                                        "${coin.symbol} · ${coin.name}"
                                    },
                                    color = if (selected) LgColors.GoldBright else LgColors.InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = "Selected coin",
                                        tint = LgColors.Turquoise,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Close", color = LgColors.Turquoise)
                }
            }
        }
    }
}
