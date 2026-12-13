package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AlertNotificationManager
import com.example.core.AutopilotForegroundService
import com.example.core.Formatters
import com.example.domain.engine.AutopilotAdvancedConfig
import com.example.domain.engine.AutopilotTelemetrySummary
import com.example.domain.models.BaseFiatCurrency
import com.example.ui.theme.LgColors
import com.example.ui.theme.TabLabelTextStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AutopilotAdvancedControlsSection(
    config: AutopilotAdvancedConfig,
    telemetry: AutopilotTelemetrySummary,
    fiat: BaseFiatCurrency,
    fx: Double,
    isRunning: Boolean,
    onUpdateConfig: (AutopilotAdvancedConfig) -> Unit,
    onTriggerCycleNow: () -> Unit,
    onClosePositionNow: (String) -> Unit,
    onInspectCoin: (String) -> Unit,
    showKrakenAudit: Boolean = false,
    auditText: String = "",
    auditBusy: Boolean = false,
    onReconcileKraken: () -> Unit = {},
    backgroundAutopilotEnabled: Boolean = false,
    backgroundServiceRunning: Boolean = false,
    backgroundServiceStatus: String = "Standby — enable for screen-off stops & auto-trading.",
    onToggleBackgroundAutopilot: (Boolean) -> Unit = {},
    onTogglePauseNewBuys: (Boolean) -> Unit = {},
    onResetDrawdownPeak: () -> Unit = {}
) {
    val context = LocalContext.current
    var showProtectionTuning by remember { mutableStateOf(false) }
    var notifPermissionGranted by remember {
        mutableStateOf(AlertNotificationManager.hasNotificationPermission(context))
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifPermissionGranted = granted || AlertNotificationManager.hasNotificationPermission(context)
        onToggleBackgroundAutopilot(true)
    }

    val bgScannedMarkets by AutopilotForegroundService.lastScanMarketsCount.collectAsState()
    val bgTopPick by AutopilotForegroundService.lastTopPickSymbol.collectAsState()
    val bgScanAtMs by AutopilotForegroundService.lastScanAtMs.collectAsState()
    val isBatteryUnrestricted = remember(context) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        pm?.isIgnoringBatteryOptimizations(context.packageName) ?: true
    }

    fun openAppBatterySettings() {
        runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun requestToggleBackground(enable: Boolean) {
        if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !AlertNotificationManager.hasNotificationPermission(context)) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onToggleBackgroundAutopilot(enable)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 1. Live Engine Telemetry & Instant Cycle Trigger
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(LgColors.ObsidianBg.copy(alpha = 0.92f))
                .border(
                    width = 1.2.dp,
                    color = if (isRunning) LgColors.Turquoise.copy(alpha = 0.7f) else LgColors.Gold.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp)
                )
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = "Autopilot Engine Telemetry",
                        tint = LgColors.GoldBright,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "AUTOPILOT ENGINE v2 · ENSEMBLE",
                        style = MaterialTheme.typography.labelMedium,
                        color = LgColors.GoldBright
                    )
                }
                val lastTickLabel = if (telemetry.lastCycleAtMs > 0L) {
                    SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(telemetry.lastCycleAtMs))
                } else {
                    "Ready"
                }
                StatusPill(
                    text = "Cycle #${telemetry.cycleCount} · $lastTickLabel",
                    color = if (telemetry.isCycleRunning) LgColors.CyanGlow else LgColors.Turquoise
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetricTile(
                    label = "Auto Buys/Sells",
                    value = "${telemetry.autopilotBuyCount}B / ${telemetry.autopilotSellCount}S",
                    valueColor = LgColors.CyanGlow,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Realized P&L",
                    value = if (telemetry.realizedPnlAvailable) Formatters.formatFiat(telemetry.autopilotRealizedPnlUsd, fiat, fx) else "N/A",
                    valueColor = if (!telemetry.realizedPnlAvailable) LgColors.CyanGlow else if (telemetry.autopilotRealizedPnlUsd >= 0) LgColors.Turquoise else LgColors.Crimson,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Prot / Rot",
                    value = "${telemetry.protectionExitsCount} / ${telemetry.rotationSwapsCount}",
                    valueColor = LgColors.Gold,
                    modifier = Modifier.weight(1f)
                )
            }

            if (showKrakenAudit) {
                Button(onClick = onReconcileKraken, enabled = !auditBusy, modifier = Modifier.fillMaxWidth()) {
                    Text(if (auditBusy) "Checking Kraken…" else "Check Kraken orders (read only)")
                }
                if (auditText.isNotBlank()) Text(auditText, color = LgColors.CyanGlow)
            }

            if (telemetry.drawdownLockActive || telemetry.manualEntriesHalted) {
                val borderCol = if (telemetry.drawdownLockActive) LgColors.AmberWarn else LgColors.GoldBright
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(borderCol.copy(alpha = 0.12f))
                        .border(1.dp, borderCol.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                        .padding(10.dp)
                        .testTag("autopilot_exit_only_banner"),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (telemetry.drawdownLockActive) {
                            "EXIT-ONLY · DRAWDOWN LOCK (-${"%.1f".format(Locale.US, telemetry.currentDrawdownPct)}% ≥ ${"%.1f".format(Locale.US, telemetry.maxDrawdownPct)}%)"
                        } else {
                            "EXIT-ONLY · NEW BUYS PAUSED"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = borderCol,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "New buys & profit rotations are blocked, while Stop-Loss, Dynamic Trailing Stop, Take-Profit & SELL exits remain active for existing holdings.",
                        style = MaterialTheme.typography.labelSmall,
                        color = LgColors.InkPrimary
                    )
                    if (telemetry.drawdownLockActive) {
                        Button(
                            onClick = onResetDrawdownPeak,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LgColors.Gold,
                                contentColor = LgColors.ObsidianBg
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("reset_drawdown_peak_button")
                        ) {
                            Text("RESET DRAWDOWN PEAK & RESUME BUYS", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Text(
                text = telemetry.lastActionSummary,
                style = MaterialTheme.typography.labelSmall,
                color = LgColors.InkSecondary
            )

            Button(
                onClick = onTriggerCycleNow,
                enabled = !telemetry.isCycleRunning,
                colors = ButtonDefaults.buttonColors(
                    containerColor = LgColors.Turquoise,
                    contentColor = LgColors.ObsidianBg
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("run_autopilot_cycle_now_button")
            ) {
                if (telemetry.isCycleRunning) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .size(18.dp)
                            .padding(end = 6.dp),
                        strokeWidth = 2.dp,
                        color = LgColors.ObsidianBg
                    )
                    Text("Running Profit Scan & Auto-Trade...", fontWeight = FontWeight.Bold)
                } else {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "Run Autopilot Cycle Now",
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    Text("RUN PROFIT SCAN & AUTO-TRADE NOW", fontWeight = FontWeight.Bold)
                }
            }

            HorizontalDivider(color = LgColors.Turquoise.copy(alpha = 0.25f))

            // Background Foreground Service Toggle (Screen-Off Autopilot)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { requestToggleBackground(!backgroundAutopilotEnabled) }
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Background Autopilot (Screen-Off)",
                            style = MaterialTheme.typography.bodySmall,
                            color = LgColors.InkPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        StatusPill(
                            text = if (backgroundServiceRunning) "BG ACTIVE" else "STANDBY",
                            color = if (backgroundServiceRunning) LgColors.Turquoise else LgColors.InkMuted
                        )
                    }
                    Text(
                        text = if (!notifPermissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            "$backgroundServiceStatus · Enable notifications for live status bar & 1-tap Pause."
                        } else {
                            backgroundServiceStatus
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = LgColors.InkMuted
                    )
                }
                Switch(
                    checked = backgroundAutopilotEnabled,
                    onCheckedChange = { requestToggleBackground(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = LgColors.ObsidianBg,
                        checkedTrackColor = LgColors.Turquoise
                    ),
                    modifier = Modifier.testTag("background_autopilot_service_switch")
                )
            }

            if (bgScannedMarkets > 0) {
                val scanClock = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(bgScanAtMs))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(LgColors.Turquoise.copy(alpha = 0.08f))
                        .border(1.dp, LgColors.Turquoise.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "BG Scanner · $bgScannedMarkets mkts${if (bgTopPick.isNotBlank()) " · Top $bgTopPick" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = LgColors.Turquoise,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = scanClock,
                        style = MaterialTheme.typography.labelSmall,
                        color = LgColors.InkMuted
                    )
                }
            }

            // Battery Keep-Alive Helper (Play-compliant App Details link — zero restricted permissions)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (isBatteryUnrestricted) LgColors.Turquoise.copy(alpha = 0.08f)
                        else LgColors.AmberWarn.copy(alpha = 0.10f)
                    )
                    .border(
                        width = 1.dp,
                        color = if (isBatteryUnrestricted) LgColors.Turquoise.copy(alpha = 0.35f)
                        else LgColors.AmberWarn.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(8.dp)
                    )
                    .clickable { openAppBatterySettings() }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("battery_keep_alive_row"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = if (isBatteryUnrestricted) {
                            "Battery Keep-Alive: UNRESTRICTED"
                        } else {
                            "Battery Keep-Alive: Tap to set Unrestricted"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isBatteryUnrestricted) LgColors.Turquoise else LgColors.AmberWarn,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isBatteryUnrestricted) {
                            "Android can still stop background scans. Check open orders regularly."
                        } else {
                            "Opens App Info → Battery → Unrestricted. Background time limits still apply."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = LgColors.InkMuted
                    )
                }
                StatusPill(
                    text = if (isBatteryUnrestricted) "UNRESTRICTED" else "SETTINGS",
                    color = if (isBatteryUnrestricted) LgColors.Turquoise else LgColors.GoldBright
                )
            }

            HorizontalDivider(color = LgColors.Turquoise.copy(alpha = 0.25f))

            // Separate Control: Stop opening new positions (Exit-Only) without stopping protective exits
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onTogglePauseNewBuys(!telemetry.manualEntriesHalted) }
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Pause New Buys (Exit-Only)",
                            style = MaterialTheme.typography.bodySmall,
                            color = LgColors.InkPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        StatusPill(
                            text = if (telemetry.manualEntriesHalted || telemetry.drawdownLockActive) "BUYS OFF" else "BUYS ON",
                            color = if (telemetry.manualEntriesHalted || telemetry.drawdownLockActive) LgColors.AmberWarn else LgColors.Turquoise
                        )
                    }
                    Text(
                        text = "Blocks new entries & rotations while keeping Stop-Loss, Trailing Stop & Take-Profit active.",
                        style = MaterialTheme.typography.labelSmall,
                        color = LgColors.InkMuted
                    )
                }
                Switch(
                    checked = telemetry.manualEntriesHalted,
                    onCheckedChange = onTogglePauseNewBuys,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = LgColors.ObsidianBg,
                        checkedTrackColor = LgColors.AmberWarn
                    ),
                    modifier = Modifier.testTag("autopilot_pause_new_buys_switch")
                )
            }
        }

        // 2. Live Managed Positions with Trailing Stop / Hard Stop / Take-Profit & 1-Tap Close
        if (telemetry.managedPositions.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(LgColors.ObsidianBg.copy(alpha = 0.90f))
                    .border(1.dp, LgColors.Gold.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "POSITIONS ${telemetry.managedPositions.size} · SLOTS ${telemetry.managedPositions.count { it.marketValueUsd >= 10.0 }}/${config.maxConcurrentCoins} (US$10+)",
                        style = MaterialTheme.typography.labelMedium,
                        color = LgColors.GoldBright
                    )
                    StatusPill(
                        text = "TSL -${"%.1f".format(Locale.US, config.trailingStopPct)}% · TP +${"%.0f".format(Locale.US, config.takeProfitPct)}%",
                        color = LgColors.CyanGlow
                    )
                }

                telemetry.managedPositions.forEach { pos ->
                    val pnlColor = if (pos.unrealizedPnlUsd >= 0.0) LgColors.Turquoise else LgColors.Crimson
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(LgColors.PanelSlate.copy(alpha = 0.85f))
                            .border(1.dp, pnlColor.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                            .clickable { onInspectCoin(pos.symbol) }
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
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
                                CoinAvatar(pos.symbol, size = 26.dp)
                                Column {
                                    Text(
                                        text = "${pos.symbol} · ${Formatters.formatFiat(pos.marketValueUsd, fiat, fx)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = LgColors.InkPrimary
                                    )
                                    Text(
                                        text = "Entry ${Formatters.formatUsd(pos.avgEntryPrice)} -> Live ${Formatters.formatUsd(pos.currentPrice)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LgColors.InkSecondary
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatusPill(
                                    text = Formatters.formatPct(pos.unrealizedPnlPct),
                                    color = pnlColor
                                )
                                Text(
                                    text = "SELL",
                                    style = TabLabelTextStyle,
                                    color = LgColors.ObsidianBg,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(LgColors.Crimson)
                                        .clickable { onClosePositionNow(pos.symbol) }
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                        .testTag("autopilot_close_${pos.symbol}")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Peak ${Formatters.formatUsd(pos.peakPrice)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = LgColors.Gold
                            )
                            Text(
                                text = "Trail ${Formatters.formatUsd(pos.trailingStopPrice)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = LgColors.AmberWarn
                            )
                            Text(
                                text = "TP ${Formatters.formatUsd(pos.takeProfitPrice)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = LgColors.Turquoise
                            )
                        }
                    }
                }
            }
        }

        // 3. Collapsible Advanced Protection & Profit-Optimization Controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(LgColors.ObsidianBg.copy(alpha = 0.85f))
                .border(1.dp, LgColors.Turquoise.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { showProtectionTuning = !showProtectionTuning }
                    .testTag("toggle_autopilot_protection_tuning"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Shield, contentDescription = null, tint = LgColors.Turquoise, modifier = Modifier.size(18.dp))
                    Column {
                        Text(
                            text = "PROFIT PROTECTION & ENSEMBLE TUNING",
                            style = MaterialTheme.typography.labelMedium,
                            color = LgColors.GoldBright
                        )
                        Text(
                            text = "TSL -${"%.1f".format(Locale.US, config.trailingStopPct)}% · SL -${"%.1f".format(Locale.US, config.hardStopLossPct)}% · TP +${"%.0f".format(Locale.US, config.takeProfitPct)}% · ${config.minConsensusStrategies}/11 Vote",
                            style = MaterialTheme.typography.labelSmall,
                            color = LgColors.InkMuted
                        )
                    }
                }
                Icon(
                    imageVector = if (showProtectionTuning) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (showProtectionTuning) "Collapse tuning" else "Expand tuning",
                    tint = LgColors.Gold
                )
            }

            if (showProtectionTuning) {
                HorizontalDivider(color = LgColors.Gold.copy(alpha = 0.25f))

                AutopilotStepperRow(
                    label = "Dynamic Trailing Stop",
                    valueText = "-${"%.1f".format(Locale.US, config.trailingStopPct)}%",
                    onMinus = { onUpdateConfig(config.copy(trailingStopPct = (config.trailingStopPct - 0.5).coerceAtLeast(1.5))) },
                    onPlus = { onUpdateConfig(config.copy(trailingStopPct = (config.trailingStopPct + 0.5).coerceAtMost(25.0))) },
                    tagPrefix = "autopilot_tsl"
                )
                AutopilotStepperRow(
                    label = "Hard Stop-Loss Floor",
                    valueText = "-${"%.1f".format(Locale.US, config.hardStopLossPct)}%",
                    onMinus = { onUpdateConfig(config.copy(hardStopLossPct = (config.hardStopLossPct - 0.5).coerceAtLeast(1.5))) },
                    onPlus = { onUpdateConfig(config.copy(hardStopLossPct = (config.hardStopLossPct + 0.5).coerceAtMost(25.0))) },
                    tagPrefix = "autopilot_hsl"
                )
                AutopilotStepperRow(
                    label = "Take-Profit Target",
                    valueText = "+${"%.1f".format(Locale.US, config.takeProfitPct)}%",
                    onMinus = { onUpdateConfig(config.copy(takeProfitPct = (config.takeProfitPct - 1.0).coerceAtLeast(3.0))) },
                    onPlus = { onUpdateConfig(config.copy(takeProfitPct = (config.takeProfitPct + 1.0).coerceAtMost(100.0))) },
                    tagPrefix = "autopilot_tp"
                )
                AutopilotStepperRow(
                    label = "Max Concurrent Coins",
                    valueText = "${config.maxConcurrentCoins} coins",
                    onMinus = { onUpdateConfig(config.copy(maxConcurrentCoins = (config.maxConcurrentCoins - 1).coerceAtLeast(1))) },
                    onPlus = { onUpdateConfig(config.copy(maxConcurrentCoins = (config.maxConcurrentCoins + 1).coerceAtMost(8))) },
                    tagPrefix = "autopilot_max_coins"
                )
                AutopilotStepperRow(
                    label = "Min Ensemble Consensus",
                    valueText = "${config.minConsensusStrategies}/11",
                    onMinus = { onUpdateConfig(config.copy(minConsensusStrategies = (config.minConsensusStrategies - 1).coerceAtLeast(1))) },
                    onPlus = { onUpdateConfig(config.copy(minConsensusStrategies = (config.minConsensusStrategies + 1).coerceAtMost(8))) },
                    tagPrefix = "autopilot_consensus"
                )
                AutopilotStepperRow(
                    label = "Anti-Whipsaw Cooldown",
                    valueText = "${config.cooldownMinutes}m",
                    onMinus = { onUpdateConfig(config.copy(cooldownMinutes = (config.cooldownMinutes - 5).coerceAtLeast(0))) },
                    onPlus = { onUpdateConfig(config.copy(cooldownMinutes = (config.cooldownMinutes + 5).coerceAtMost(120))) },
                    tagPrefix = "autopilot_cooldown"
                )

                AutopilotStepperRow(
                    label = "Max Entry Spread Guard",
                    valueText = if (config.maxSpreadBps <= 0) {
                        "OFF"
                    } else {
                        "${config.maxSpreadBps} bps (${"%.2f".format(Locale.US, config.maxSpreadBps / 100.0)}%)"
                    },
                    onMinus = { onUpdateConfig(config.copy(maxSpreadBps = (config.maxSpreadBps - 25).coerceAtLeast(0))) },
                    onPlus = { onUpdateConfig(config.copy(maxSpreadBps = (config.maxSpreadBps + 25).coerceAtMost(300))) },
                    tagPrefix = "autopilot_spread_guard"
                )

                AutopilotSwitchRow(
                    title = "Exchange-Native Stop-Loss (Live Kraken)",
                    subtitle = "Arms resting stop-loss on Kraken after fills so positions stay protected offline",
                    checked = config.exchangeNativeStopLoss,
                    onCheckedChange = { onUpdateConfig(config.copy(exchangeNativeStopLoss = it)) },
                    testTag = "autopilot_native_sl_switch"
                )
                AutopilotSwitchRow(
                    title = "50% Partial Take-Profit + Runner Trail",
                    subtitle = "Lock half at TP target and tighten trailing stop on the runner",
                    checked = config.partialTakeProfit,
                    onCheckedChange = { onUpdateConfig(config.copy(partialTakeProfit = it)) },
                    testTag = "autopilot_partial_tp_switch"
                )
                AutopilotSwitchRow(
                    title = "ATR-14 Volatility Position Sizing",
                    subtitle = "Scale order size by coin volatility & conviction score",
                    checked = config.volatilitySizing,
                    onCheckedChange = { onUpdateConfig(config.copy(volatilitySizing = it)) },
                    testTag = "autopilot_vol_sizing_switch"
                )
                AutopilotSwitchRow(
                    title = "Smart Profit Rotation",
                    subtitle = "Auto-rotate out weak laggard when a stronger breakout scores +14 higher",
                    checked = config.autoProfitRotation,
                    onCheckedChange = { onUpdateConfig(config.copy(autoProfitRotation = it)) },
                    testTag = "autopilot_rotation_switch"
                )
            }
        }
    }
}

@Composable
private fun AutopilotStepperRow(
    label: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    tagPrefix: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = LgColors.InkPrimary, modifier = Modifier.weight(1f))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = onMinus,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(LgColors.ElevatedSlate)
                    .testTag("${tagPrefix}_minus")
            ) {
                Icon(Icons.Filled.Remove, contentDescription = "Decrease $label", tint = LgColors.CyanGlow)
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge,
                color = LgColors.GoldBright,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
            IconButton(
                onClick = onPlus,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(LgColors.ElevatedSlate)
                    .testTag("${tagPrefix}_plus")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Increase $label", tint = LgColors.CyanGlow)
            }
        }
    }
}

@Composable
private fun AutopilotSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodySmall, color = LgColors.InkPrimary)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = LgColors.InkMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = LgColors.ObsidianBg,
                checkedTrackColor = LgColors.Turquoise
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
