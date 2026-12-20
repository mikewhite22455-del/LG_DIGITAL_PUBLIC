package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.AsicFarmStore
import com.example.core.AsicHardwarePreset
import com.example.core.Formatters
import com.example.core.HomeMineWatchdogConfig
import com.example.core.RemoteMiningPoolProvider
import com.example.core.SavedAsicRigConfig
import com.example.core.SavedRemotePoolAccount
import com.example.data.remote.AsicFarmClient
import com.example.data.remote.AsicRigTelemetry
import com.example.data.remote.RemotePoolSnapshot
import com.example.ui.theme.LgColors
import com.example.viewmodel.HomeMineUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeMineZ15Section(
    state: HomeMineUiState,
    onAddRig: (nickname: String, modelName: String, host: String, port: Int, ratedHashrate: Double, ratedWatts: Int, electricityUsdPerKwh: Double) -> Unit,
    onRemoveRig: (String) -> Unit,
    onAddRemotePool: (label: String, provider: RemoteMiningPoolProvider, walletAddress: String) -> Unit,
    onRemoveRemotePool: (String) -> Unit,
    onUpdateElectricityRate: (Double) -> Unit,
    onScanLan: (String) -> Unit,
    onRefreshFleet: () -> Unit,
    onToggleAutoPoll: (Boolean) -> Unit,
    onSaveNiceHashApiKeys: (orgId: String, apiKey: String, apiSecret: String) -> Unit = { _, _, _ -> },
    onClearNiceHashApiKeys: () -> Unit = {},
    onOpenNiceHashEquihash: () -> Unit
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current

    var selectedPreset by remember { mutableStateOf(AsicHardwarePreset.Z15_PRO) }
    var rigNickname by remember { mutableStateOf("") }
    var rigHost by remember { mutableStateOf("") }
    var rigPort by remember { mutableStateOf("4028") }
    var rigRatedHashrate by remember { mutableStateOf("840") }
    var rigRatedWatts by remember { mutableStateOf("2780") }
    var showAddRigForm by remember(state.rigs.size) { mutableStateOf(state.rigs.isEmpty()) }

    var subnetInput by remember(state.detectedSubnetPrefix) { mutableStateOf(state.detectedSubnetPrefix) }
    var kwhInput by remember(state.electricityRateUsdPerKwh) {
        mutableStateOf(String.format(Locale.US, "%.2f", state.electricityRateUsdPerKwh))
    }

    var selectedPoolProvider by remember { mutableStateOf(RemoteMiningPoolProvider.NICEHASH_EXTERNAL) }
    var poolLabel by remember { mutableStateOf("") }
    var poolAddress by remember { mutableStateOf("") }
    var showAddPoolForm by remember(state.remotePoolAccounts.size) { mutableStateOf(state.remotePoolAccounts.isEmpty()) }

    var showNiceHashKeysForm by remember { mutableStateOf(false) }
    var nhOrgIdInput by remember { mutableStateOf("") }
    var nhApiKeyInput by remember { mutableStateOf("") }
    var nhApiSecretInput by remember { mutableStateOf("") }

    val primaryNiceHashAddr = state.remotePoolAccounts
        .firstOrNull { it.provider == RemoteMiningPoolProvider.NICEHASH_EXTERNAL }
        ?.walletAddress
        ?: AsicFarmStore.DEFAULT_USER_NICEHASH_MINING_ADDRESS

    LaunchedEffect(Unit) {
        if (state.lastUpdatedMs == 0L && !state.isRefreshing) {
            onRefreshFleet()
        }
    }

    val onlineLanCount = state.rigs.count { state.telemetryByRigId[it.id]?.online == true }
    val onlinePoolWorkers = state.remotePoolSnapshots.values.filter { it.online }.sumOf { it.onlineWorkers }
    val peakTempC = state.telemetryByRigId.values.filter { it.online }.maxOfOrNull { it.maxTempC } ?: 0.0
    val econ = state.economics
    val updatedLabel = remember(state.lastUpdatedMs) {
        if (state.lastUpdatedMs <= 0L) "Not synced yet"
        else SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(state.lastUpdatedMs))
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 1. HERO FLEET COMMAND HEADER
        CyberFrameCard(title = "HOME CRYPTO MINE · ANTMINER Z15 PRO") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill("REMOTE TELEMETRY · ZERO ON-DEVICE MINING", LgColors.Turquoise)
                Text(
                    text = updatedLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.InkMuted
                )
            }

            Text(
                text = "Connect your running Bitmain Antminer Z15 Pro machines directly over your home Wi-Fi LAN (CGMiner port 4028) for live kSol/s, hashboard temperatures, fan RPMs, and pool shares — plus HTTPS pool monitoring when away from home.",
                style = MaterialTheme.typography.bodySmall,
                color = LgColors.InkSecondary
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    label = "LAN Rigs Online",
                    value = if (state.rigs.isEmpty()) "0 added" else "$onlineLanCount / ${state.rigs.size}",
                    valueColor = if (onlineLanCount > 0) LgColors.Turquoise else LgColors.Gold,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Pool Workers",
                    value = if (state.remotePoolAccounts.isEmpty()) "0 linked" else "$onlinePoolWorkers live",
                    valueColor = if (onlinePoolWorkers > 0) LgColors.Turquoise else LgColors.InkSecondary,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Peak Temp",
                    value = if (peakTempC > 0.0) "${"%.0f".format(Locale.US, peakTempC)}°C" else "--",
                    valueColor = when {
                        peakTempC >= 82.0 -> LgColors.Crimson
                        peakTempC >= 74.0 -> LgColors.AmberWarn
                        peakTempC > 0.0 -> LgColors.Turquoise
                        else -> LgColors.InkMuted
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(LgColors.ObsidianBg.copy(alpha = 0.65f))
                    .border(1.dp, LgColors.Turquoise.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Live 15s Rig Auto-Poll",
                        style = MaterialTheme.typography.titleSmall,
                        color = LgColors.InkPrimary
                    )
                    Text(
                        text = if (state.autoPollEnabled) "Streaming Z15 Pro LAN & pool telemetry" else "Manual refresh mode",
                        style = MaterialTheme.typography.labelSmall,
                        color = LgColors.InkMuted
                    )
                }
                Switch(
                    checked = state.autoPollEnabled,
                    onCheckedChange = onToggleAutoPoll,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = LgColors.ObsidianBg,
                        checkedTrackColor = LgColors.Turquoise
                    ),
                    modifier = Modifier.testTag("home_mine_autopoll_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onRefreshFleet,
                    enabled = !state.isRefreshing,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LgColors.Turquoise,
                        contentColor = LgColors.ObsidianBg
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("home_mine_refresh_button")
                ) {
                    if (state.isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = LgColors.ObsidianBg
                        )
                    } else {
                        Icon(Icons.Filled.Refresh, contentDescription = "Sync Home Mine Fleet", modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.size(6.dp))
                    Text("Sync Fleet Now", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = { showAddRigForm = !showAddRigForm },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("home_mine_toggle_add_rig")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add Z15 Pro Machine", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(if (showAddRigForm) "Hide Add Form" else "Add Machine", fontWeight = FontWeight.Bold)
                }
            }

            state.statusBanner?.let { msg ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(LgColors.PanelSlate.copy(alpha = 0.85f))
                        .border(1.dp, LgColors.Gold.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelSmall,
                        color = LgColors.Gold
                    )
                }
            }
        }

        // 2. LIVE Z15 PRO FLEET ECONOMICS & POWER PROFITABILITY
        econ?.let { summary ->
            CyberFrameCard(title = "Z15 PRO FLEET ECONOMICS & POWER") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (state.rigs.isEmpty()) "1× Z15 Pro Reference (840 kSol/s · 2780W)" else "${state.rigs.size} Machine Fleet",
                        style = MaterialTheme.typography.titleSmall,
                        color = LgColors.InkPrimary
                    )
                    StatusPill(summary.rateSourceLabel, LgColors.CyanGlow)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile(
                        label = "Active Speed",
                        value = "${"%.0f".format(Locale.US, summary.activeKsolPerSec)} kSol/s",
                        valueColor = LgColors.Turquoise,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Fleet Power",
                        value = "${"%.2f".format(Locale.US, summary.totalWatts / 1000.0)} kW",
                        valueColor = LgColors.Gold,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Gross / Day",
                        value = Formatters.formatUsd(summary.dailyGrossRevenueUsd),
                        valueColor = LgColors.Turquoise,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile(
                        label = "Power / Day",
                        value = "-${Formatters.formatUsd(summary.dailyPowerCostUsd)}",
                        valueColor = LgColors.AmberWarn,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Net / Day",
                        value = Formatters.formatUsd(summary.dailyNetProfitUsd),
                        valueColor = if (summary.dailyNetProfitUsd >= 0.0) LgColors.Turquoise else LgColors.Crimson,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Net / Month",
                        value = Formatters.formatUsd(summary.monthlyNetProfitUsd),
                        valueColor = if (summary.monthlyNetProfitUsd >= 0.0) LgColors.Turquoise else LgColors.Crimson,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = "Est. ${"%.3f".format(Locale.US, summary.dailyGrossZec)} ZEC/day · ${"%.1f".format(Locale.US, summary.dailyKwh)} kWh/day · Break-even power: $${"%.3f".format(Locale.US, summary.breakEvenUsdPerKwh)}/kWh",
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.InkSecondary
                )

                // Electricity Rate Selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Power $/kWh:", style = MaterialTheme.typography.labelSmall, color = LgColors.InkMuted)
                    listOf(0.07, 0.10, 0.12, 0.15, 0.18).forEach { presetRate ->
                        val selected = kotlin.math.abs(state.electricityRateUsdPerKwh - presetRate) < 0.005
                        FilterChip(
                            selected = selected,
                            onClick = {
                                kwhInput = String.format(Locale.US, "%.2f", presetRate)
                                onUpdateElectricityRate(presetRate)
                            },
                            label = { Text("$${String.format(Locale.US, "%.2f", presetRate)}", fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LgColors.Gold.copy(alpha = 0.22f),
                                selectedLabelColor = LgColors.Gold
                            ),
                            modifier = Modifier.testTag("home_mine_kwh_${(presetRate * 100).toInt()}")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = kwhInput,
                        onValueChange = { kwhInput = it },
                        label = { Text("Custom $/kWh") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = homeMineTextFieldColors(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_mine_kwh_input")
                    )
                    Button(
                        onClick = {
                            val parsed = kwhInput.trim().toDoubleOrNull()
                            if (parsed != null && parsed in 0.0..2.0) {
                                onUpdateElectricityRate(parsed)
                            }
                        },
                        modifier = Modifier
                            .heightIn(min = 52.dp)
                            .testTag("home_mine_apply_kwh_button")
                    ) {
                        Text("Apply")
                    }
                }

                GoldMetallicButton(
                    text = "Compare Z15 Pro vs. NiceHash Equihash Bids →",
                    onClick = onOpenNiceHashEquihash,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_mine_open_nicehash_equihash")
                )
            }
        }

        // 3. HOME WI-FI LAN AUTO-DISCOVERY (CGMINER PORT 4028)
        CyberFrameCard(title = "AUTO-DISCOVER HOME LAN MACHINES") {
            Text(
                text = "While your phone is on the same home Wi-Fi as your Antminer Z15 Pro rigs, scan your local subnet on CGMiner TCP port 4028 to find every running machine automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = LgColors.InkSecondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = subnetInput,
                    onValueChange = { subnetInput = it },
                    label = { Text("LAN Subnet (e.g. 192.168.1)") },
                    singleLine = true,
                    colors = homeMineTextFieldColors(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_mine_subnet_input")
                )
                Button(
                    onClick = { onScanLan(subnetInput) },
                    enabled = !state.isScanningLan,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LgColors.Turquoise,
                        contentColor = LgColors.ObsidianBg
                    ),
                    modifier = Modifier
                        .heightIn(min = 52.dp)
                        .testTag("home_mine_scan_lan_button")
                ) {
                    if (state.isScanningLan) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = LgColors.ObsidianBg
                        )
                    } else {
                        Icon(Icons.Filled.Search, contentDescription = "Scan Home LAN", modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.size(4.dp))
                    Text("Scan LAN", fontWeight = FontWeight.Bold)
                }
            }

            if (state.discoveredLanAsics.isNotEmpty()) {
                HorizontalDivider(color = LgColors.Turquoise.copy(alpha = 0.2f))
                Text(
                    text = "Discovered Machines (${state.discoveredLanAsics.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = LgColors.Turquoise
                )
                state.discoveredLanAsics.forEachIndexed { idx, found ->
                    val alreadySaved = state.rigs.any { it.host == found.ipAddress && it.port == found.port }
                    GlassPanelCard(highlightBorder = LgColors.Turquoise.copy(alpha = 0.4f)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${found.modelLabel} · ${found.ipAddress}:${found.port}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = LgColors.InkPrimary
                                )
                                Text(
                                    text = "${"%.1f".format(Locale.US, found.realtimeHashrate)} ${found.unitLabel} · ${found.latencyMs}ms LAN ping",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LgColors.Turquoise
                                )
                            }
                            Button(
                                onClick = {
                                    val isZ15 = found.modelLabel.contains("z15", ignoreCase = true) ||
                                        found.unitLabel.equals("kSol/s", ignoreCase = true)
                                    val preset = if (isZ15) AsicHardwarePreset.Z15_PRO else AsicHardwarePreset.S21_PRO
                                    onAddRig(
                                        "Z15 Pro #${state.rigs.size + idx + 1}",
                                        if (isZ15) AsicHardwarePreset.Z15_PRO.modelName else found.modelLabel,
                                        found.ipAddress,
                                        found.port,
                                        preset.ratedHashrate,
                                        preset.ratedWatts,
                                        state.electricityRateUsdPerKwh
                                    )
                                },
                                enabled = !alreadySaved,
                                modifier = Modifier
                                    .heightIn(min = 44.dp)
                                    .testTag("home_mine_add_discovered_$idx")
                            ) {
                                Text(if (alreadySaved) "Connected" else "Add Rig")
                            }
                        }
                    }
                }
            }
        }

        // 4. MANUAL ADD ANTMINER Z15 PRO FORM
        if (showAddRigForm) {
            CyberFrameCard(title = "CONNECT Z15 PRO BY LOCAL IP / VPN") {
                Text(
                    text = "Select hardware preset and enter your miner's local IP from your router (e.g. 192.168.1.105) or Tailscale/WireGuard IP for away-from-home LAN access.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LgColors.InkSecondary
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AsicHardwarePreset.entries.forEach { preset ->
                        val active = preset == selectedPreset
                        FilterChip(
                            selected = active,
                            onClick = {
                                selectedPreset = preset
                                rigRatedHashrate = preset.ratedHashrate.toInt().toString()
                                rigRatedWatts = preset.ratedWatts.toString()
                            },
                            label = {
                                Text(
                                    text = preset.modelName.removePrefix("Bitmain Antminer "),
                                    fontSize = 11.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LgColors.Turquoise.copy(alpha = 0.22f),
                                selectedLabelColor = LgColors.Gold
                            ),
                            modifier = Modifier.testTag("home_mine_preset_${preset.name.lowercase()}")
                        )
                    }
                }

                OutlinedTextField(
                    value = rigNickname,
                    onValueChange = { rigNickname = it },
                    label = { Text("Machine Nickname (e.g. Garage Z15 Pro #1)") },
                    singleLine = true,
                    colors = homeMineTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_mine_rig_name_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rigHost,
                        onValueChange = { rigHost = it },
                        label = { Text("Miner IP / Host") },
                        placeholder = { Text("192.168.1.105") },
                        singleLine = true,
                        colors = homeMineTextFieldColors(),
                        modifier = Modifier
                            .weight(2f)
                            .testTag("home_mine_rig_ip_input")
                    )
                    OutlinedTextField(
                        value = rigPort,
                        onValueChange = { rigPort = it },
                        label = { Text("API Port") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = homeMineTextFieldColors(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_mine_rig_port_input")
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rigRatedHashrate,
                        onValueChange = { rigRatedHashrate = it },
                        label = { Text("Rated (${selectedPreset.unitLabel})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = homeMineTextFieldColors(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_mine_rig_rate_input")
                    )
                    OutlinedTextField(
                        value = rigRatedWatts,
                        onValueChange = { rigRatedWatts = it },
                        label = { Text("Power (Watts)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = homeMineTextFieldColors(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_mine_rig_watts_input")
                    )
                }

                GoldMetallicButton(
                    text = "Connect ${selectedPreset.modelName.removePrefix("Bitmain ")} Machine",
                    onClick = {
                        val parsedPort = rigPort.trim().toIntOrNull() ?: 4028
                        val parsedRate = rigRatedHashrate.trim().toDoubleOrNull() ?: selectedPreset.ratedHashrate
                        val parsedWatts = rigRatedWatts.trim().toIntOrNull() ?: selectedPreset.ratedWatts
                        onAddRig(
                            rigNickname,
                            selectedPreset.modelName,
                            rigHost,
                            parsedPort,
                            parsedRate,
                            parsedWatts,
                            state.electricityRateUsdPerKwh
                        )
                        if (rigHost.isNotBlank()) {
                            rigNickname = ""
                            rigHost = ""
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_mine_connect_rig_button")
                )
            }
        }

        // 5. CONNECTED LAN MACHINES LIVE TELEMETRY CARDS
        if (state.rigs.isNotEmpty()) {
            CyberFrameCard(title = "CONNECTED HOME RIGS (${state.rigs.size})") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    state.rigs.forEach { rig ->
                        ConnectedAsicRigCard(
                            rig = rig,
                            telemetry = state.telemetryByRigId[rig.id],
                            onCopyHost = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("Antminer IP", "${rig.host}:${rig.port}"))
                                Toast.makeText(context, "Copied ${rig.host}:${rig.port}", Toast.LENGTH_SHORT).show()
                            },
                            onRemove = { onRemoveRig(rig.id) }
                        )
                    }
                }
            }
        }

        // 6. AWAY-FROM-HOME REMOTE POOL MONITOR (HTTPS — WORKS ON CELLULAR)
        CyberFrameCard(title = "AWAY-FROM-HOME POOL MONITOR (HTTPS)") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Track your Z15 Pro workers & unpaid ZEC/ZEN/BTC payouts from anywhere over cellular.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LgColors.InkSecondary,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = { showAddPoolForm = !showAddPoolForm },
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .testTag("home_mine_toggle_pool_form")
                ) {
                    Text(if (showAddPoolForm) "Hide" else "+ Link Pool")
                }
            }

            if (showAddPoolForm) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RemoteMiningPoolProvider.entries.forEach { provider ->
                        val active = provider == selectedPoolProvider
                        FilterChip(
                            selected = active,
                            onClick = { selectedPoolProvider = provider },
                            leadingIcon = {
                                PartnerBrandLogo(name = provider.label, size = 16.dp)
                            },
                            label = { Text(provider.label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LgColors.Turquoise.copy(alpha = 0.22f),
                                selectedLabelColor = LgColors.Gold
                            ),
                            modifier = Modifier.testTag("home_mine_pool_provider_${provider.name.lowercase()}")
                        )
                    }
                }

                OutlinedTextField(
                    value = poolLabel,
                    onValueChange = { poolLabel = it },
                    label = { Text("Pool Nickname (optional)") },
                    placeholder = { Text("Home Z15 Pro Farm") },
                    singleLine = true,
                    colors = homeMineTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_mine_pool_label_input")
                )

                OutlinedTextField(
                    value = poolAddress,
                    onValueChange = { poolAddress = it },
                    label = { Text(selectedPoolProvider.addressHint) },
                    singleLine = true,
                    colors = homeMineTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_mine_pool_address_input")
                )

                Button(
                    onClick = {
                        onAddRemotePool(poolLabel, selectedPoolProvider, poolAddress)
                        if (poolAddress.isNotBlank()) {
                            poolLabel = ""
                            poolAddress = ""
                            showAddPoolForm = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LgColors.Turquoise,
                        contentColor = LgColors.ObsidianBg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("home_mine_save_pool_button")
                ) {
                    Icon(Icons.Filled.Router, contentDescription = "Link Remote Pool", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Connect ${selectedPoolProvider.label}", fontWeight = FontWeight.Bold)
                }
            }

            if (state.remotePoolAccounts.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    state.remotePoolAccounts.forEach { account ->
                        RemotePoolAccountCard(
                            account = account,
                            snapshot = state.remotePoolSnapshots[account.id],
                            onOpenWebDashboard = {
                                runCatching {
                                    val targetUrl = if (
                                        account.provider == RemoteMiningPoolProvider.NICEHASH_EXTERNAL
                                    ) {
                                        "https://www.nicehash.com/mining"
                                    } else {
                                        account.provider.webDashboardBaseUrl + account.walletAddress
                                    }
                                    uriHandler.openUri(targetUrl)
                                }
                            },
                            onRemove = { onRemoveRemotePool(account.id) }
                        )
                    }
                }
            }

            HorizontalDivider(color = LgColors.Turquoise.copy(alpha = 0.2f))

            // NiceHash Z15 Pro Stratum Config + Optional Read-Only Private API Sync
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PartnerBrandWordmark(
                        name = "NiceHash",
                        logoSize = 20.dp,
                        fontSize = 13.5.sp,
                        customSuffix = "Z15 Pro Stratum",
                        modifier = Modifier.weight(1f)
                    )
                    StatusPill(
                        text = if (state.hasNiceHashApiKeys) "API KEY LINKED" else "STRATUM READY",
                        color = if (state.hasNiceHashApiKeys) LgColors.Turquoise else LgColors.Gold
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(LgColors.ObsidianBg.copy(alpha = 0.65f))
                        .border(1.dp, LgColors.Turquoise.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                        .padding(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Mining Address: $primaryNiceHashAddr",
                            style = MaterialTheme.typography.labelSmall,
                            color = LgColors.Turquoise
                        )
                        Text(
                            text = "Equihash Stratum: ${AsicFarmStore.NICEHASH_EQUIHASH_STRATUM_URL}",
                            style = MaterialTheme.typography.labelSmall,
                            color = LgColors.InkPrimary
                        )
                        Text(
                            text = "Z15 Pro Worker: $primaryNiceHashAddr.z15pro1  (Password: x)",
                            style = MaterialTheme.typography.labelSmall,
                            color = LgColors.InkSecondary
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val stratumBlock = "URL: ${AsicFarmStore.NICEHASH_EQUIHASH_STRATUM_URL}\nWorker: $primaryNiceHashAddr.z15pro1\nPassword: x"
                            cm?.setPrimaryClip(ClipData.newPlainText("Z15 Pro NiceHash Stratum", stratumBlock))
                            Toast.makeText(context, "Copied Z15 Pro NiceHash stratum config", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 46.dp)
                            .testTag("home_mine_copy_nh_stratum")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Stratum", modifier = Modifier.size(15.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Copy Stratum", fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = { showNiceHashKeysForm = !showNiceHashKeysForm },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 46.dp)
                            .testTag("home_mine_toggle_nh_keys")
                    ) {
                        Text(
                            text = if (state.hasNiceHashApiKeys) "Manage API Key" else "+ Sync NH API Key",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (showNiceHashKeysForm) {
                    Text(
                        text = "For NH... internal accounts, create a read-only NiceHash API Key (enable only 'View mining data and statistics') in NiceHash → Settings → API Keys. Stored AES-256-GCM encrypted in Android Keystore.",
                        style = MaterialTheme.typography.labelSmall,
                        color = LgColors.InkMuted
                    )
                    OutlinedTextField(
                        value = nhOrgIdInput,
                        onValueChange = { nhOrgIdInput = it },
                        label = { Text("NiceHash Organization ID") },
                        singleLine = true,
                        colors = homeMineTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_mine_nh_org_input")
                    )
                    OutlinedTextField(
                        value = nhApiKeyInput,
                        onValueChange = { nhApiKeyInput = it },
                        label = { Text("NiceHash API Key (Read-Only)") },
                        singleLine = true,
                        colors = homeMineTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_mine_nh_key_input")
                    )
                    OutlinedTextField(
                        value = nhApiSecretInput,
                        onValueChange = { nhApiSecretInput = it },
                        label = { Text("NiceHash API Secret") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        colors = homeMineTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_mine_nh_secret_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                onSaveNiceHashApiKeys(nhOrgIdInput, nhApiKeyInput, nhApiSecretInput)
                                if (nhOrgIdInput.isNotBlank() && nhApiKeyInput.isNotBlank() && nhApiSecretInput.isNotBlank()) {
                                    nhOrgIdInput = ""
                                    nhApiKeyInput = ""
                                    nhApiSecretInput = ""
                                    showNiceHashKeysForm = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LgColors.Turquoise,
                                contentColor = LgColors.ObsidianBg
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("home_mine_save_nh_keys_button")
                        ) {
                            Text("Encrypt & Sync Rigs", fontWeight = FontWeight.Bold)
                        }
                        if (state.hasNiceHashApiKeys) {
                            OutlinedButton(
                                onClick = {
                                    onClearNiceHashApiKeys()
                                    showNiceHashKeysForm = false
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("home_mine_clear_nh_keys_button")
                            ) {
                                Text("Clear", color = LgColors.Crimson)
                            }
                        }
                    }
                }
            }
        }

        // 6B. Z15 PRO THERMAL & OFFLINE WATCHDOG + NICEHASH PAYOUT FORECAST
        var watchdogConfig by remember { mutableStateOf(AsicFarmStore.loadWatchdogConfig(context)) }
        val nhSnapshot = state.remotePoolSnapshots.values.firstOrNull {
            it.provider == RemoteMiningPoolProvider.NICEHASH_EXTERNAL
        }
        val unpaidBtc = nhSnapshot?.unpaidBalanceCoin ?: 0.0
        val nhPayoutThresholdBtc = 0.001
        val btcRemainingForPayout = (nhPayoutThresholdBtc - unpaidBtc).coerceAtLeast(0.0)
        val estBtcPrice = if ((nhSnapshot?.unpaidBalanceCoin ?: 0.0) > 0.0 && (nhSnapshot?.unpaidBalanceUsd ?: 0.0) > 0.0) {
            nhSnapshot!!.unpaidBalanceUsd / nhSnapshot.unpaidBalanceCoin
        } else 92_000.0
        val dailyGrossUsd = (econ?.dailyGrossRevenueUsd ?: 0.0).coerceAtLeast(nhSnapshot?.dailyEstRevenueUsd ?: 0.0)
        val dailyBtcEst = if (estBtcPrice > 0.0) dailyGrossUsd / estBtcPrice else 0.0
        val estDaysToPayout = if (dailyBtcEst > 0.000001) btcRemainingForPayout / dailyBtcEst else 0.0

        CyberFrameCard(title = "Z15 PRO WATCHDOG & PAYOUT FORECAST") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    text = if (watchdogConfig.enabled) "24/7 WATCHDOG ON" else "WATCHDOG PAUSED",
                    color = if (watchdogConfig.enabled) LgColors.Turquoise else LgColors.InkMuted
                )
                Text(
                    text = "Limit: ${"%.0f".format(Locale.US, watchdogConfig.maxTempAlertC)}°C",
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.GoldBright,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "Background Thermal & Offline Alerts",
                        style = MaterialTheme.typography.bodySmall,
                        color = LgColors.InkPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Pushes an Android alert if any Z15 Pro overheats or drops offline even when LG Digital is closed.",
                        style = MaterialTheme.typography.labelSmall,
                        color = LgColors.InkMuted
                    )
                }
                Switch(
                    checked = watchdogConfig.enabled,
                    onCheckedChange = { enabled ->
                        val next = watchdogConfig.copy(enabled = enabled)
                        watchdogConfig = next
                        AsicFarmStore.saveWatchdogConfig(context, next)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = LgColors.ObsidianBg,
                        checkedTrackColor = LgColors.Turquoise
                    ),
                    modifier = Modifier.testTag("home_mine_watchdog_enabled_switch")
                )
            }

            if (watchdogConfig.enabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Alert if Rig / Pool Drops Offline",
                        style = MaterialTheme.typography.labelMedium,
                        color = LgColors.InkSecondary
                    )
                    Switch(
                        checked = watchdogConfig.alertOnOffline,
                        onCheckedChange = { on ->
                            val next = watchdogConfig.copy(alertOnOffline = on)
                            watchdogConfig = next
                            AsicFarmStore.saveWatchdogConfig(context, next)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = LgColors.ObsidianBg,
                            checkedTrackColor = LgColors.Gold
                        ),
                        modifier = Modifier.testTag("home_mine_watchdog_offline_switch")
                    )
                }

                Text(
                    text = "Hashboard Overheat Threshold",
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.InkMuted
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(78.0, 82.0, 86.0).forEach { tempC ->
                        val selected = kotlin.math.abs(watchdogConfig.maxTempAlertC - tempC) < 0.5
                        FilterChip(
                            selected = selected,
                            onClick = {
                                val next = watchdogConfig.copy(maxTempAlertC = tempC)
                                watchdogConfig = next
                                AsicFarmStore.saveWatchdogConfig(context, next)
                            },
                            label = { Text("${tempC.toInt()}°C", fontWeight = FontWeight.SemiBold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LgColors.Gold,
                                selectedLabelColor = LgColors.ObsidianBg
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("home_mine_watchdog_temp_${tempC.toInt()}")
                        )
                    }
                }
            }

            HorizontalDivider(color = LgColors.Turquoise.copy(alpha = 0.2f))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    label = "NiceHash 0.001 BTC",
                    value = when {
                        btcRemainingForPayout <= 0.0 && unpaidBtc > 0.0 -> "READY!"
                        estDaysToPayout > 0.0 -> "${"%.1f".format(Locale.US, estDaysToPayout)} d"
                        else -> "--"
                    },
                    valueColor = LgColors.GoldBright,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Est. Daily Net",
                    value = if (econ != null) Formatters.formatUsd(econ.dailyNetProfitUsd) else "--",
                    valueColor = if ((econ?.dailyNetProfitUsd ?: 0.0) >= 0.0) LgColors.Turquoise else LgColors.Crimson,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Est. 30d Net",
                    value = if (econ != null) Formatters.formatUsd(econ.monthlyNetProfitUsd) else "--",
                    valueColor = if ((econ?.monthlyNetProfitUsd ?: 0.0) >= 0.0) LgColors.Turquoise else LgColors.Crimson,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 7. SETUP TIP & PLAY COMPLIANCE DISCLOSURE
        GlassPanelCard {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Quick Z15 Pro Connection Guide",
                    style = MaterialTheme.typography.titleSmall,
                    color = LgColors.Gold
                )
                Text(
                    text = "1) Find your Z15 Pro IP in your Wi-Fi router DHCP list (or Bitmain IP Reporter) and tap Scan LAN above while on home Wi-Fi.\n2) Port 4028 (CGMiner API) is enabled out of the box on stock Antminer Z15 Pro firmware for read-only stats.\n3) Link your 2Miners ZEC/ZEN or NiceHash mining address above so you can watch live workers and payouts even on cellular away from home.",
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.InkMuted
                )
            }
        }
    }
}

@Composable
private fun ConnectedAsicRigCard(
    rig: SavedAsicRigConfig,
    telemetry: AsicRigTelemetry?,
    onCopyHost: () -> Unit,
    onRemove: () -> Unit
) {
    val isOnline = telemetry?.online == true
    val borderTint = when {
        !isOnline -> LgColors.AmberWarn.copy(alpha = 0.45f)
        telemetry.thermalStatus == "HOT" -> LgColors.Crimson.copy(alpha = 0.65f)
        else -> LgColors.Turquoise.copy(alpha = 0.5f)
    }

    GlassPanelCard(highlightBorder = borderTint) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    Icon(
                        imageVector = Icons.Filled.Memory,
                        contentDescription = rig.modelName,
                        tint = if (isOnline) LgColors.Turquoise else LgColors.AmberWarn,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = rig.nickname,
                            style = MaterialTheme.typography.titleMedium,
                            color = LgColors.InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${telemetry?.firmwareType?.ifBlank { rig.modelName } ?: rig.modelName} · ${rig.host}:${rig.port}",
                            style = MaterialTheme.typography.labelSmall,
                            color = LgColors.InkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(
                        text = if (isOnline) "ONLINE" else "OFFLINE",
                        color = if (isOnline) LgColors.Turquoise else LgColors.AmberWarn
                    )
                    IconButton(
                        onClick = onCopyHost,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "Copy rig IP",
                            tint = LgColors.InkSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("home_mine_remove_rig_${rig.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Remove machine",
                            tint = LgColors.Crimson,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (isOnline && telemetry != null) {
                val efficiencyPct = if (rig.ratedHashrate > 0.0) {
                    (telemetry.realtimeHashrate / rig.ratedHashrate) * 100.0
                } else 0.0
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile(
                        label = "Live Speed",
                        value = "${"%.1f".format(Locale.US, telemetry.realtimeHashrate)} ${telemetry.unitLabel}",
                        valueColor = LgColors.Turquoise,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Avg Speed",
                        value = "${"%.1f".format(Locale.US, telemetry.averageHashrate)} ${telemetry.unitLabel}",
                        valueColor = LgColors.Gold,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Uptime",
                        value = AsicFarmClient.formatUptime(telemetry.uptimeSeconds),
                        valueColor = LgColors.CyanGlow,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile(
                        label = "Peak Temp",
                        value = if (telemetry.maxTempC > 0.0) "${"%.0f".format(Locale.US, telemetry.maxTempC)}°C (${telemetry.thermalStatus})" else "--",
                        valueColor = when (telemetry.thermalStatus) {
                            "HOT" -> LgColors.Crimson
                            "WARM" -> LgColors.AmberWarn
                            else -> LgColors.Turquoise
                        },
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Shares (A/R)",
                        value = "${telemetry.acceptedShares} / ${telemetry.rejectedShares}",
                        valueColor = LgColors.InkPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Reject / HW",
                        value = "${"%.2f".format(Locale.US, telemetry.rejectRatePct)}% · ${telemetry.hardwareErrors}",
                        valueColor = if (telemetry.rejectRatePct > 2.0) LgColors.AmberWarn else LgColors.Turquoise,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = "Rated output: ${"%.0f".format(Locale.US, efficiencyPct)}% of ${rig.ratedHashrate.toInt()} ${rig.unitLabel} · ${rig.ratedWatts}W · ${telemetry.latencyMs}ms LAN",
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.InkSecondary
                )

                if (telemetry.hashboards.isNotEmpty()) {
                    HorizontalDivider(color = LgColors.Turquoise.copy(alpha = 0.16f))
                    Text(
                        text = "Hashboard Health (${telemetry.hashboards.size} Boards)",
                        style = MaterialTheme.typography.labelMedium,
                        color = LgColors.Gold
                    )
                    telemetry.hashboards.forEach { board ->
                        val tempColor = when {
                            board.chipTempC >= 82.0 -> LgColors.Crimson
                            board.chipTempC >= 74.0 -> LgColors.AmberWarn
                            else -> LgColors.Turquoise
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(LgColors.ObsidianBg.copy(alpha = 0.55f))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Board #${board.index} · ${board.activeChips} chips",
                                style = MaterialTheme.typography.labelSmall,
                                color = LgColors.InkPrimary
                            )
                            Text(
                                text = "${"%.1f".format(Locale.US, board.hashrate)} ${telemetry.unitLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = LgColors.Turquoise
                            )
                            Text(
                                text = "${"%.0f".format(Locale.US, board.chipTempC)}°C",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = tempColor
                            )
                        }
                    }
                }

                if (telemetry.fanRpms.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        telemetry.fanRpms.forEachIndexed { idx, rpm ->
                            StatusPill("Fan ${idx + 1}: $rpm RPM", LgColors.CyanGlow)
                        }
                    }
                }

                if (telemetry.primaryPoolUrl.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(LgColors.ObsidianBg.copy(alpha = 0.6f))
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = "Stratum: ${telemetry.primaryPoolUrl}\nWorker: ${telemetry.primaryWorker.ifBlank { "--" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = LgColors.InkSecondary
                        )
                    }
                }
            } else {
                Text(
                    text = telemetry?.errorMessage
                        ?: "Waiting for LAN sync on ${rig.host}:${rig.port}. Connect phone to home Wi-Fi (or Tailscale VPN) and tap Sync Fleet Now.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LgColors.AmberWarn
                )
            }
        }
    }
}

@Composable
private fun RemotePoolAccountCard(
    account: SavedRemotePoolAccount,
    snapshot: RemotePoolSnapshot?,
    onOpenWebDashboard: () -> Unit,
    onRemove: () -> Unit
) {
    val isOnline = snapshot?.online == true
    val shortAddr = if (account.walletAddress.length > 18) {
        "${account.walletAddress.take(8)}…${account.walletAddress.takeLast(6)}"
    } else account.walletAddress

    GlassPanelCard(
        highlightBorder = if (isOnline) LgColors.Turquoise.copy(alpha = 0.5f) else LgColors.AmberWarn.copy(alpha = 0.4f)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PartnerBrandLogo(name = account.provider.label, size = 28.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = account.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = LgColors.InkPrimary
                        )
                        Text(
                            text = "${account.provider.label} · $shortAddr",
                            style = MaterialTheme.typography.labelSmall,
                            color = LgColors.InkMuted
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onOpenWebDashboard, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Open Pool Web Dashboard",
                            tint = LgColors.Turquoise,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("home_mine_remove_pool_${account.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Remove remote pool",
                            tint = LgColors.Crimson,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (isOnline && snapshot != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile(
                        label = "Pool Speed",
                        value = snapshot.totalHashrateFormatted,
                        valueColor = LgColors.Turquoise,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Workers",
                        value = "${snapshot.onlineWorkers} on / ${snapshot.offlineWorkers} off",
                        valueColor = if (snapshot.offlineWorkers == 0 && snapshot.onlineWorkers > 0) LgColors.Turquoise else LgColors.AmberWarn,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Unpaid (${snapshot.coinSymbol})",
                        value = "${"%.4f".format(Locale.US, snapshot.unpaidBalanceCoin)}",
                        valueColor = LgColors.Gold,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = "Unpaid value: ${Formatters.formatUsd(snapshot.unpaidBalanceUsd)} · Immature: ${"%.4f".format(Locale.US, snapshot.immatureBalanceCoin)} ${snapshot.coinSymbol} · Total Paid: ${"%.4f".format(Locale.US, snapshot.totalPaidCoin)} ${snapshot.coinSymbol}",
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.InkSecondary
                )

                if (snapshot.workers.isNotEmpty()) {
                    HorizontalDivider(color = LgColors.Turquoise.copy(alpha = 0.16f))
                    snapshot.workers.take(8).forEach { w ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(LgColors.ObsidianBg.copy(alpha = 0.55f))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = w.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (w.offline) LgColors.Crimson else LgColors.InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = w.formattedHashrate,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (w.offline) LgColors.InkMuted else LgColors.Turquoise
                            )
                            Spacer(Modifier.size(8.dp))
                            StatusPill(
                                text = if (w.offline) "OFF" else "LIVE",
                                color = if (w.offline) LgColors.Crimson else LgColors.Turquoise
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = snapshot?.errorMessage ?: "Tap Sync Fleet Now to pull live pool worker stats.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LgColors.AmberWarn
                )
            }
        }
    }
}

@Composable
private fun homeMineTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = LgColors.Turquoise,
    unfocusedBorderColor = LgColors.Turquoise.copy(alpha = 0.35f),
    focusedLabelColor = LgColors.Gold,
    unfocusedLabelColor = LgColors.InkMuted,
    focusedTextColor = LgColors.InkPrimary,
    unfocusedTextColor = LgColors.InkPrimary,
    cursorColor = LgColors.Turquoise
)
