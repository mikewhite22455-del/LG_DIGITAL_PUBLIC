package com.example.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.AlertDirection
import com.example.core.AlertNotificationManager
import com.example.core.ExchangeCoinCatalogStore
import com.example.core.Formatters
import com.example.domain.engine.KrakenScreenerEngine
import com.example.domain.models.MarketTicker
import com.example.ui.theme.LgColors
import com.example.viewmodel.LabsUiState
import com.google.firebase.auth.FirebaseUser
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ResearchAlertsHubContent(
    labsState: LabsUiState,
    tickers: List<MarketTicker>,
    initialSymbol: String = "BTC",
    firebaseUser: FirebaseUser?,
    onAddAlert: (String, AlertDirection, Double) -> Unit,
    onToggleAlert: (String, Boolean) -> Unit,
    onDeleteAlert: (String) -> Unit,
    onEvaluateAlertsNow: () -> Unit,
    onSendTestNotification: () -> Unit
) {
    val context = LocalContext.current
    var hasNotificationPermission by remember {
        mutableStateOf(AlertNotificationManager.hasNotificationPermission(context))
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted || AlertNotificationManager.hasNotificationPermission(context)
    }

    val catalog = ExchangeCoinCatalogStore.snapshot
    val allKrakenSymbols = remember(catalog.triExchangeCoins, catalog.coins, tickers) {
        catalog.allKrakenEnabledSymbols()
    }

    var selectedSymbol by remember(initialSymbol) { mutableStateOf(initialSymbol.uppercase(Locale.US)) }
    var selectedDirection by remember { mutableStateOf(AlertDirection.ABOVE) }
    var thresholdInput by remember { mutableStateOf("") }

    val tickerBySym = remember(tickers, labsState.screenerTickers) {
        val m = LinkedHashMap<String, MarketTicker>()
        labsState.screenerTickers.forEach { m[it.symbol.uppercase(Locale.US)] = it }
        tickers.forEach { m[it.symbol.uppercase(Locale.US)] = it }
        m
    }
    val selectedTicker = tickerBySym[selectedSymbol.uppercase(Locale.US)]
    val selectedRsi = remember(selectedTicker) {
        selectedTicker?.let { KrakenScreenerEngine.computeRsi14(it) }
    }

    // Smart default threshold when changing coin or direction
    LaunchedEffect(selectedSymbol, selectedDirection, selectedTicker?.priceUsd) {
        val px = selectedTicker?.priceUsd ?: 0.0
        thresholdInput = when (selectedDirection) {
            AlertDirection.ABOVE -> if (px > 0.0) "%.4f".format(Locale.US, px * 1.05).trimEnd('0').trimEnd('.') else "100000"
            AlertDirection.BELOW -> if (px > 0.0) "%.4f".format(Locale.US, px * 0.95).trimEnd('0').trimEnd('.') else "80000"
            AlertDirection.PCT_UP -> "5.0"
            AlertDirection.PCT_DOWN -> "5.0"
            AlertDirection.RSI_BELOW -> "30"
            AlertDirection.RSI_ABOVE -> "70"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("research_alerts_hub"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Android Push Notification Status & Background Monitor
        CyberFrameCard(title = "ANDROID PUSH ALERT ENGINE") {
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
                    Icon(
                        imageVector = if (hasNotificationPermission) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff,
                        contentDescription = "Notification permission status",
                        tint = if (hasNotificationPermission) LgColors.Turquoise else LgColors.AmberWarn,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = if (hasNotificationPermission) "Push Notifications Active" else "Notifications Paused",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (firebaseUser != null) "Synced to Firebase · 15m Kraken background check"
                            else "15m Kraken background monitor active",
                            style = MaterialTheme.typography.labelSmall,
                            color = LgColors.InkMuted
                        )
                    }
                }
                StatusPill(
                    text = if (hasNotificationPermission) "READY" else "GRANT",
                    color = if (hasNotificationPermission) LgColors.Turquoise else LgColors.AmberWarn
                )
            }

            if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Button(
                    onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LgColors.Gold,
                        contentColor = LgColors.ObsidianBg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("grant_notifications_button")
                ) {
                    Text("Enable Android Push Notifications", fontWeight = FontWeight.Bold)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onEvaluateAlertsNow,
                    enabled = !labsState.alertsEvaluating,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("evaluate_alerts_now_button")
                ) {
                    if (labsState.alertsEvaluating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = LgColors.ObsidianBg
                        )
                    } else {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Text("  Check Live Now")
                }
                OutlinedButton(
                    onClick = {
                        if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onSendTestNotification()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("send_test_alert_button")
                ) {
                    Text("Test Push")
                }
            }

            labsState.alertBannerMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.Turquoise
                )
            }
        }

        // 2. Create New Price / % Move / RSI Alert
        CyberFrameCard(title = "CREATE PRICE OR RSI ALERT (${allKrakenSymbols.size} KRAKEN)") {
            CoinDropdownSelector(
                selectedSymbol = selectedSymbol,
                symbols = allKrakenSymbols,
                onSelectSymbol = { selectedSymbol = it },
                label = "Alert Coin (All Kraken Coins)",
                testTag = "alert_coin_dropdown",
                showCatalogScope = true
            )

            if (selectedTicker != null && selectedTicker.priceUsd > 0.0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricTile("Live Spot", Formatters.formatUsd(selectedTicker.priceUsd), LgColors.InkPrimary, Modifier.weight(1f))
                    MetricTile(
                        "24h Move",
                        Formatters.formatPct(selectedTicker.change24hPct),
                        if (selectedTicker.change24hPct >= 0.0) LgColors.Turquoise else LgColors.Crimson,
                        Modifier.weight(1f)
                    )
                    MetricTile(
                        "RSI(14)",
                        selectedRsi?.let { "%.1f".format(Locale.US, it) } ?: "—",
                        LgColors.Gold,
                        Modifier.weight(1f)
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AlertDirection.entries) { dir ->
                    FilterChip(
                        selected = selectedDirection == dir,
                        onClick = { selectedDirection = dir },
                        label = { Text(dir.label, style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = LgColors.Turquoise.copy(alpha = 0.24f),
                            selectedLabelColor = LgColors.GoldBright,
                            containerColor = LgColors.ElevatedSlate,
                            labelColor = LgColors.InkSecondary
                        ),
                        modifier = Modifier.testTag("alert_dir_${dir.code.lowercase()}")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = thresholdInput,
                    onValueChange = { thresholdInput = it },
                    label = { Text("Threshold (${selectedDirection.unitSuffix})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LgColors.Turquoise,
                        unfocusedBorderColor = LgColors.Gold.copy(alpha = 0.45f),
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("alert_threshold_input")
                )
                Button(
                    onClick = {
                        val parsed = thresholdInput.toDoubleOrNull()
                        if (parsed != null && parsed > 0.0) {
                            onAddAlert(selectedSymbol, selectedDirection, parsed)
                        }
                    },
                    enabled = (thresholdInput.toDoubleOrNull() ?: 0.0) > 0.0,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LgColors.Gold,
                        contentColor = LgColors.ObsidianBg
                    ),
                    modifier = Modifier
                        .heightIn(min = 52.dp)
                        .testTag("create_alert_button")
                ) {
                    Icon(Icons.Filled.AddAlert, contentDescription = "Add alert", modifier = Modifier.size(18.dp))
                    Text("  Arm", fontWeight = FontWeight.Bold)
                }
            }
        }

        // 3. Armed Alerts List
        CyberFrameCard(title = "ARMED ALERTS (${labsState.priceRsiAlerts.size})") {
            if (labsState.priceRsiAlerts.isEmpty()) {
                Text(
                    text = "No alerts armed yet. Choose any Kraken coin above to set a price target, 24h move %, or RSI(14) alert.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LgColors.InkMuted
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    labsState.priceRsiAlerts.forEach { rule ->
                        val live = tickerBySym[rule.symbol.uppercase(Locale.US)]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(LgColors.ElevatedSlate.copy(alpha = 0.72f))
                                .border(
                                    1.dp,
                                    if (rule.enabled) LgColors.Turquoise.copy(alpha = 0.35f) else LgColors.InkMuted.copy(alpha = 0.25f),
                                    RoundedCornerShape(12.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 9.dp)
                                .testTag("alert_row_${rule.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CoinAvatar(rule.symbol, size = 30.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rule.formatRuleDescription(),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                val spotHint = if (live != null && live.priceUsd > 0.0) {
                                    "Spot ${Formatters.formatUsd(live.priceUsd)} · RSI ${"%.0f".format(Locale.US, KrakenScreenerEngine.computeRsi14(live))}"
                                } else {
                                    "Live Kraken polling active"
                                }
                                Text(
                                    text = if (rule.lastTriggeredSummary.isNotBlank()) "Last hit: ${rule.lastTriggeredSummary}" else spotHint,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LgColors.InkMuted
                                )
                            }
                            Switch(
                                checked = rule.enabled,
                                onCheckedChange = { onToggleAlert(rule.id, it) }
                            )
                            IconButton(
                                onClick = { onDeleteAlert(rule.id) },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "Delete alert",
                                    tint = LgColors.Crimson,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Recent Trigger Log
        if (labsState.alertHistory.isNotEmpty()) {
            CyberFrameCard(title = "TRIGGERED ALERT HISTORY") {
                val timeFmt = remember { SimpleDateFormat("MMM d · HH:mm", Locale.getDefault()) }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    labsState.alertHistory.take(8).forEach { ev ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(LgColors.ObsidianBg.copy(alpha = 0.7f))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CoinAvatar(ev.symbol, size = 24.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ev.title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = LgColors.GoldBright)
                                Text(ev.message, style = MaterialTheme.typography.labelSmall, color = LgColors.InkSecondary)
                            }
                            Text(
                                text = timeFmt.format(Date(ev.triggeredAtMs)),
                                style = MaterialTheme.typography.labelSmall,
                                color = LgColors.InkMuted
                            )
                        }
                    }
                }
            }
        }
    }
}
