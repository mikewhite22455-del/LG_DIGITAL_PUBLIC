package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.EncryptedExchangeCredentialStore
import com.example.domain.engine.MiningProfitMath
import com.example.data.remote.MiningTelemetryClient
import com.example.data.remote.MiningTelemetryReading
import com.example.ui.theme.LgColors
import kotlinx.coroutines.launch

@Composable
fun MiningPairingCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val vault = remember(context) { EncryptedExchangeCredentialStore(context) }
    val api = remember { MiningTelemetryClient() }
    val uriHandler = LocalUriHandler.current
    var niceHashAlgorithms by remember { mutableStateOf<List<String>>(emptyList()) }
    var niceHashStatus by remember { mutableStateOf("Checking NiceHash public algorithm feed…") }
    var viaGross by remember { mutableStateOf("") }
    var viaFee by remember { mutableStateOf("2") }
    var niceGross by remember { mutableStateOf("") }
    var niceFee by remember { mutableStateOf("") }
    var electricityRate by remember { mutableStateOf("0.10") }
    var otherCosts by remember { mutableStateOf("0") }
    var viaPayoutThreshold by remember { mutableStateOf("") }
    var nicePayoutThreshold by remember { mutableStateOf("") }
    var alertFloor by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf("CAD") }
    val history = remember { mutableStateListOf<Pair<Double?, Double?>>() }
    var token by remember { mutableStateOf("") }
    var readings by remember { mutableStateOf<List<MiningTelemetryReading>>(emptyList()) }
    var status by remember { mutableStateOf("Pair with your signed-in LG DIGITAL Mining Monitor.") }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        api.fetchNiceHashAlgorithms().onSuccess { algorithms ->
            niceHashAlgorithms = algorithms.map { it.title }.take(8)
            niceHashStatus = "Live NiceHash algorithm catalogue · " + algorithms.size + " enabled"
        }.onFailure { niceHashStatus = "NiceHash algorithm feed unavailable · no stale catalogue used." }
    }

    LaunchedEffect(Unit) {
        token = runCatching { vault.getCredentials().miningTelemetryPairingToken }.getOrDefault("")
        if (token.isNotBlank()) {
            busy = true
            api.fetch(token).onSuccess {
                readings = it
                status = if (it.isEmpty()) "Paired · no miners are reporting yet." else "Paired · read-only telemetry."
            }.onFailure { status = it.message ?: "Mining telemetry is unavailable." }
            busy = false
        }
    }

    CyberFrameCard(title = "ACCOUNT-LINKED MINING TELEMETRY") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.Security, contentDescription = null, tint = LgColors.Turquoise)
            Text(
                "Read-only access. The token is encrypted on this device and cannot upload data or change pools.",
                style = MaterialTheme.typography.bodySmall,
                color = LgColors.InkSecondary
            )
        }
        OutlinedTextField(
            value = token,
            onValueChange = { token = it.trim() },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("One-time pairing token") },
            placeholder = { Text("lg_mr_…") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation()
        )
        Text(status, style = MaterialTheme.typography.bodySmall, color = LgColors.InkMuted)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    scope.launch {
                        busy = true
                        runCatching { vault.saveMiningTelemetryPairingToken(token) }
                            .onSuccess {
                                api.fetch(token).onSuccess {
                                    readings = it
                                    status = if (it.isEmpty()) "Paired · no miners are reporting yet." else "Paired · read-only telemetry."
                                }.onFailure { err -> status = err.message ?: "Pairing could not be verified." }
                            }
                            .onFailure { status = it.message ?: "Enter a valid pairing token." }
                        busy = false
                    }
                },
                enabled = !busy,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(" Pair device")
            }
            OutlinedButton(
                onClick = {
                    scope.launch {
                        busy = true
                        api.fetch(token).onSuccess {
                            readings = it
                            status = "Updated · read-only telemetry."
                        }.onFailure { status = it.message ?: "Mining telemetry is unavailable." }
                        busy = false
                    }
                },
                enabled = !busy && token.isNotBlank()
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh mining telemetry")
            }
        }
        OutlinedButton(
            onClick = {
                scope.launch {
                    busy = true
                    runCatching { vault.saveMiningTelemetryPairingToken("") }
                        .onSuccess {
                            token = ""
                            readings = emptyList()
                            status = "Device disconnected. Revoke its pairing from Mining Monitor too."
                        }
                        .onFailure { status = it.message ?: "Could not clear the local pairing." }
                    busy = false
                }
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Remove pairing from this device") }
        readings.forEach { miner ->
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(miner.name + " · " + miner.model, style = MaterialTheme.typography.titleSmall, color = LgColors.Gold)
                val hash = miner.hashrate?.let { "%.3f %s".format(it, miner.hashrateUnit) } ?: "Hashrate unavailable"
                val power = miner.powerWatts?.let { "%.0f W".format(it) } ?: "Power unavailable"
                Text(miner.status.uppercase() + " · " + hash + " · " + power, style = MaterialTheme.typography.bodySmall, color = LgColors.InkSecondary)
                Text("Observed " + miner.observedAt.ifBlank { "time unavailable" }, style = MaterialTheme.typography.labelSmall, color = LgColors.InkMuted)
            }
        }

        val measuredWatts = readings.filter { it.status == "online" }.sumOf { it.powerWatts ?: 0.0 }
        val electricity = electricityRate.toDoubleOrNull()
        val other = otherCosts.toDoubleOrNull()
        val via = MiningProfitMath.estimateDaily(
            grossRevenue = viaGross.toDoubleOrNull() ?: Double.NaN,
            powerWatts = measuredWatts,
            electricityRate = electricity ?: Double.NaN,
            poolFeePercent = viaFee.toDoubleOrNull() ?: Double.NaN,
            otherDailyCosts = other ?: Double.NaN
        )
        val nice = MiningProfitMath.estimateDaily(
            grossRevenue = niceGross.toDoubleOrNull() ?: Double.NaN,
            powerWatts = measuredWatts,
            electricityRate = electricity ?: Double.NaN,
            poolFeePercent = niceFee.toDoubleOrNull() ?: Double.NaN,
            otherDailyCosts = other ?: Double.NaN
        )
        CyberFrameCard(title = "POOL PROFIT OPTIMIZER") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("CAD", "USD").forEach { code ->
                    OutlinedButton(onClick = { currency = code }) { Text(if (currency == code) "✓ " + code else code) }
                }
            }
            Text("Observed power from online paired miners: " + if (measuredWatts > 0) "%.0f W".format(measuredWatts) else "unavailable", color = LgColors.InkSecondary)
            Text(niceHashStatus, color = LgColors.Turquoise, style = MaterialTheme.typography.bodySmall)
            if (niceHashAlgorithms.isNotEmpty()) {
                Text("Enabled algorithms: " + niceHashAlgorithms.joinToString(" · "), color = LgColors.InkMuted, style = MaterialTheme.typography.labelSmall)
            }
            Text("NiceHash’s live public endpoint verifies supported algorithms. Enter a current gross/day quote for the same algorithm and hashrate below; this endpoint does not report your actual payout.", color = LgColors.InkMuted, style = MaterialTheme.typography.bodySmall)
            Text("ViaBTC pool account data requires a user API key and IP allowlist. Gross revenue here is an estimate you provide; no account credentials are sent or stored.", color = LgColors.InkMuted, style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(viaGross, { viaGross = it }, modifier = Modifier.fillMaxWidth(), label = { Text("ViaBTC gross revenue / day (" + currency + ")") }, singleLine = true)
            OutlinedTextField(viaFee, { viaFee = it }, modifier = Modifier.fillMaxWidth(), label = { Text("ViaBTC pool fee (%)") }, singleLine = true)
            OutlinedTextField(niceGross, { niceGross = it }, modifier = Modifier.fillMaxWidth(), label = { Text("NiceHash gross revenue / day (" + currency + ")") }, singleLine = true)
            OutlinedTextField(niceFee, { niceFee = it }, modifier = Modifier.fillMaxWidth(), label = { Text("NiceHash fee (%)") }, singleLine = true)
            OutlinedTextField(electricityRate, { electricityRate = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Electricity rate (" + currency + " / kWh)") }, singleLine = true)
            OutlinedTextField(otherCosts, { otherCosts = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Other daily costs (" + currency + ")") }, singleLine = true)
            OutlinedTextField(alertFloor, { alertFloor = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Alert if estimated net is below (" + currency + " / day)") }, singleLine = true)
            OutlinedTextField(viaPayoutThreshold, { viaPayoutThreshold = it }, modifier = Modifier.fillMaxWidth(), label = { Text("ViaBTC payout threshold (" + currency + ")") }, singleLine = true)
            OutlinedTextField(nicePayoutThreshold, { nicePayoutThreshold = it }, modifier = Modifier.fillMaxWidth(), label = { Text("NiceHash payout threshold (" + currency + ")") }, singleLine = true)
            val viaDays = viaPayoutThreshold.toDoubleOrNull()?.takeIf { it > 0.0 }?.let { threshold ->
                val dailyAfterFee = (viaGross.toDoubleOrNull() ?: 0.0) * (1.0 - (viaFee.toDoubleOrNull() ?: 0.0) / 100.0)
                if (dailyAfterFee > 0.0) threshold / dailyAfterFee else null
            }
            val niceDays = nicePayoutThreshold.toDoubleOrNull()?.takeIf { it > 0.0 }?.let { threshold ->
                val dailyAfterFee = (niceGross.toDoubleOrNull() ?: 0.0) * (1.0 - (niceFee.toDoubleOrNull() ?: 0.0) / 100.0)
                if (dailyAfterFee > 0.0) threshold / dailyAfterFee else null
            }
            Text("Estimated time to ViaBTC threshold: " + (viaDays?.let { "%.1f days".format(it) } ?: "unknown"), color = LgColors.InkSecondary, style = MaterialTheme.typography.bodySmall)
            Text("Estimated time to NiceHash threshold: " + (niceDays?.let { "%.1f days".format(it) } ?: "unknown"), color = LgColors.InkSecondary, style = MaterialTheme.typography.bodySmall)
            val floor = alertFloor.toDoubleOrNull()
            if (floor != null && (via?.net ?: Double.POSITIVE_INFINITY) < floor) {
                Text("ViaBTC estimate is below your alert threshold.", color = LgColors.AmberWarn)
            }
            if (floor != null && (nice?.net ?: Double.POSITIVE_INFINITY) < floor) {
                Text("NiceHash estimate is below your alert threshold.", color = LgColors.AmberWarn)
            }
            Text("ViaBTC · " + (via?.let { "net " + currency + " " + "%.2f".format(it.net) + " / day · 30-day scenario " + currency + " " + "%.2f".format(it.monthlyNet) } ?: "Enter valid assumptions to calculate."), color = LgColors.Gold)
            Text("NiceHash · " + (nice?.let { "net " + currency + " " + "%.2f".format(it.net) + " / day · 30-day scenario " + currency + " " + "%.2f".format(it.monthlyNet) } ?: "Enter valid assumptions to calculate."), color = LgColors.Gold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { runCatching { uriHandler.openUri(MiningTelemetryClient.VIABTC_PRICING_URL) } },
                    modifier = Modifier.weight(1f)
                ) { Text("ViaBTC fee source") }
                OutlinedButton(
                    onClick = { runCatching { uriHandler.openUri(MiningTelemetryClient.NICEHASH_ALGORITHMS_URL) } },
                    modifier = Modifier.weight(1f)
                ) { Text("NiceHash live source") }
            }
            OutlinedButton(
                onClick = {
                    val v = via?.net
                    val n = nice?.net
                    if (v != null || n != null) {
                        history.add(v to n)
                        while (history.size > 30) history.removeAt(0)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Save comparison snapshot") }
            if (history.size > 1) {
                Canvas(modifier = Modifier.fillMaxWidth().height(90.dp)) {
                    val samples = history.takeLast(30)
                    val values = samples.flatMap { listOfNotNull(it.first, it.second) }
                    val low = values.minOrNull() ?: 0.0
                    val high = values.maxOrNull() ?: 1.0
                    val span = (high - low).takeIf { it > 0.0 } ?: 1.0
                    fun plot(selector: (Pair<Double?, Double?>) -> Double?, color: androidx.compose.ui.graphics.Color) {
                        val path = Path()
                        var started = false
                        samples.forEachIndexed { index, point ->
                            val value = selector(point) ?: return@forEachIndexed
                            val x = if (samples.size <= 1) 0f else size.width * index / (samples.size - 1)
                            val y = size.height - ((value - low) / span * size.height).toFloat()
                            if (!started) { path.moveTo(x, y); started = true } else path.lineTo(x, y)
                        }
                        if (started) drawPath(path, color, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
                    }
                    plot({ it.first }, LgColors.Gold)
                    plot({ it.second }, LgColors.Turquoise)
                }
            }
            Text("Saved comparison history: " + history.size + " snapshots (current app session)", color = LgColors.InkMuted, style = MaterialTheme.typography.labelSmall)
            Text("Pool selection is never changed automatically. Estimates use the supplied gross/day values, measured online watts, configured fees, electricity and other daily costs. History is local to this app session.", color = LgColors.InkMuted, style = MaterialTheme.typography.labelSmall)
        }
    }
}
