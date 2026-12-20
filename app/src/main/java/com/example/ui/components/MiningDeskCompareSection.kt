package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.engine.MinerHardwareCatalog
import com.example.domain.models.MiningProfitAlertRule
import com.example.domain.models.MiningWorkerSnapshot
import com.example.domain.models.PoolProfitCompareResult
import com.example.domain.models.PoolSideEstimate
import com.example.ui.theme.LgColors
import com.example.viewmodel.MiningDeskUi
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MiningDeskCompareSection(
    desk: MiningDeskUi,
    onSelectProfile: (String) -> Unit,
    onRefreshCompare: (kwhUsd: Double) -> Unit,
    onRefreshWorkers: () -> Unit,
    onAddAlert: (profileId: String, venue: String, minNetUsd: Double) -> Unit,
    onDeleteAlert: (String) -> Unit
) {
    var kwh by remember { mutableFloatStateOf(0.10f) }
    var alertFloor by remember { mutableFloatStateOf(1.0f) }
    var alertVenue by remember { mutableStateOf("BEST") }

    CyberFrameCard(title = "NICEHASH × VIABTC MINER DESK") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PartnerBrandWordmark(name = "NiceHash", logoSize = 22.dp, fontSize = 14.sp)
            Text("×", color = LgColors.GoldBright, fontWeight = FontWeight.Bold)
            PartnerBrandWordmark(name = "ViaBTC", logoSize = 22.dp, fontSize = 14.sp)
        }
        Text(
            text = "Estimated daily returns based on rated speed, public quotes, assumed fees and electricity. Actual payouts require account records. Read-only worker demo unless optional VMDS keys are saved on-device. Never buys hashpower or switches pools.",
            style = MaterialTheme.typography.bodyMedium,
            color = LgColors.InkSecondary
        )

        Text(
            "Hardware profile",
            style = MaterialTheme.typography.labelSmall,
            color = LgColors.Turquoise,
            fontWeight = FontWeight.Bold
        )
        MinerHardwareCatalog.asicFirst().chunked(2).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEach { profile ->
                    val selected = desk.selectedProfileId == profile.id
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectProfile(profile.id) },
                        label = {
                            Text(
                                "${profile.name}\n${profile.hardwareClass.label}",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("miner_profile_${profile.id}"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = LgColors.Gold.copy(alpha = 0.22f),
                            selectedLabelColor = LgColors.GoldBright,
                            containerColor = LgColors.ElevatedSlate,
                            labelColor = LgColors.InkSecondary
                        )
                    )
                }
                if (row.size == 1) {
                    androidx.compose.foundation.layout.Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        Text(
            "Electricity ${"%.2f".format(kwh)} USD/kWh",
            style = MaterialTheme.typography.labelSmall,
            color = LgColors.InkMuted
        )
        Slider(
            value = kwh,
            onValueChange = { kwh = it },
            valueRange = 0.02f..0.35f,
            modifier = Modifier.testTag("mining_kwh_slider")
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { onRefreshCompare(kwh.toDouble()) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("mining_compare_refresh")
            ) { Text(if (desk.comparing) "Scanning…" else "Compare live rates") }
            OutlinedButton(
                onClick = onRefreshWorkers,
                modifier = Modifier
                    .weight(1f)
                    .testTag("mining_workers_refresh")
            ) { Text("Workers") }
        }

        desk.error?.let { err ->
            Text(err, color = LgColors.AmberWarn, style = MaterialTheme.typography.labelSmall)
        }

        desk.compare?.let { result ->
            if (marketQuotesFresh(result.comparedAtMs) &&
                com.example.domain.engine.PoolProfitCompareEngine.matchesInputs(result, desk.selectedProfileId, kwh.toDouble())) {
                CompareResultCard(result)
            } else {
                Text("Quotes expired or inputs changed. Refresh the comparison.", color = LgColors.AmberWarn)
            }
        }

        WorkersCard(desk.workers)

        Text(
            "Profitability alert (net USD/day floor)",
            style = MaterialTheme.typography.labelSmall,
            color = LgColors.GoldBright,
            fontWeight = FontWeight.Bold
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("BEST", "NiceHash", "ViaBTC").forEach { venue ->
                val isBrand = PartnerBrand.resolve(venue) != null
                FilterChip(
                    selected = alertVenue == venue,
                    onClick = { alertVenue = venue },
                    leadingIcon = if (isBrand) {
                        { PartnerBrandLogo(name = venue, size = 16.dp) }
                    } else null,
                    label = {
                        if (isBrand) {
                            Text(text = officialBrandLettering(venue, fontSize = 12.sp))
                        } else {
                            Text(venue)
                        }
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = LgColors.Turquoise.copy(alpha = 0.22f),
                        selectedLabelColor = LgColors.CyanGlow
                    )
                )
            }
        }
        Text(
            "Alert when net < \$${"%.2f".format(alertFloor)} / day",
            style = MaterialTheme.typography.labelSmall,
            color = LgColors.InkMuted
        )
        Slider(
            value = alertFloor,
            onValueChange = { alertFloor = it },
            valueRange = 0f..50f,
            modifier = Modifier.testTag("mining_alert_floor_slider")
        )
        Button(
            onClick = {
                onAddAlert(desk.selectedProfileId, alertVenue, alertFloor.toDouble())
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("mining_alert_add")
        ) { Text("Save profitability alert") }

        desk.alerts.forEach { rule ->
            AlertRuleRow(rule, onDelete = { onDeleteAlert(rule.id) })
        }
    }
}

@Composable
private fun CompareResultCard(result: PoolProfitCompareResult) {
    val whenLabel = remember(result.comparedAtMs) {
        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(result.comparedAtMs))
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(LgColors.ElevatedSlate.copy(alpha = 0.75f))
            .border(1.dp, LgColors.Gold.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
            .padding(12.dp)
            .testTag("mining_compare_result"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            "${result.profile.name} · ${result.profile.algorithmLabel}",
            style = MaterialTheme.typography.titleMedium,
            color = LgColors.GoldBright
        )
        Text(
            "${result.profile.hashrateValue} ${result.profile.hashrateUnit} · ${result.profile.wattage} W · kWh \$${("%.2f").format(result.kwhRateUsd)} · BTC \$${("%.0f").format(result.btcUsd)} · FX ${("%.2f").format(result.usdToCad)} · $whenLabel",
            style = MaterialTheme.typography.labelSmall,
            color = LgColors.InkMuted
        )
        if (result.niceHash.available) SideBlock(result.niceHash, result.usdToCad)
        else Text("NiceHash estimate unavailable", color = LgColors.InkMuted)
        result.viaBtc?.let { SideBlock(it, result.usdToCad) }
            ?: Text(
                "ViaBTC estimate unavailable",
                style = MaterialTheme.typography.labelSmall,
                color = LgColors.InkMuted
            )
        result.betterVenue?.let {
            Text(
                "Higher estimated daily net for these inputs · $it (Δ \$${("%.2f").format(result.netDeltaUsdPerDay)} USD/day)",
                color = LgColors.Turquoise,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun SideBlock(side: PoolSideEstimate, usdToCad: Double) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(LgColors.PanelSlate)
            .border(1.dp, LgColors.Turquoise.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        PartnerBrandWordmark(
            name = side.venue,
            logoSize = 22.dp,
            fontSize = 14.sp
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile("Gross BTC", "%.8f".format(side.grossBtcPerDay), modifier = Modifier.weight(1f))
            MetricTile("Fee ${(side.feeRate * 100).toInt()}%", "%.8f".format(side.feeBtcPerDay), modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile("Power USD", "$%.2f".format(side.powerCostUsdPerDay), modifier = Modifier.weight(1f))
            MetricTile("Net USD", "$%.2f".format(side.netUsdPerDay), modifier = Modifier.weight(1f))
            MetricTile("Net CAD", "CA$%.2f".format(side.netCadPerDay), modifier = Modifier.weight(1f))
        }
        Text(side.detail, style = MaterialTheme.typography.labelSmall, color = LgColors.InkMuted)
    }
}

@Composable
private fun WorkersCard(workers: List<MiningWorkerSnapshot>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(LgColors.PanelSlate.copy(alpha = 0.9f))
            .border(1.dp, LgColors.Turquoise.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(12.dp)
            .testTag("mining_workers_card"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            "Worker monitor (read-only)",
            style = MaterialTheme.typography.titleMedium,
            color = LgColors.Turquoise
        )
        Text(
            "Demo workers shown until optional NiceHash VMDS credentials are stored in the on-device vault. No order or pool-switch calls.",
            style = MaterialTheme.typography.labelSmall,
            color = LgColors.InkMuted
        )
        workers.forEach { w ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(w.name, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "${w.algorithm} · ${w.speedAcceptedLabel} · ${w.source}",
                        style = MaterialTheme.typography.labelSmall,
                        color = LgColors.InkMuted
                    )
                }
                StatusPill(w.status, if (w.status == "ACTIVE") LgColors.Turquoise else LgColors.Gold)
            }
        }
    }
}

@Composable
private fun AlertRuleRow(rule: MiningProfitAlertRule, onDelete: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(LgColors.ElevatedSlate)
            .padding(10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "${rule.profileId} · ${rule.venue} < \$${("%.2f").format(rule.minNetUsdPerDay)}",
                style = MaterialTheme.typography.bodyMedium,
                color = LgColors.GoldBright
            )
            if (rule.lastTriggeredSummary.isNotBlank()) {
                Text(
                    rule.lastTriggeredSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.AmberWarn
                )
            }
        }
        OutlinedButton(onClick = onDelete) { Text("Remove") }
    }
}
