package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.EncryptedExchangeCredentialStore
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
    var token by remember { mutableStateOf("") }
    var readings by remember { mutableStateOf<List<MiningTelemetryReading>>(emptyList()) }
    var status by remember { mutableStateOf("Pair with your signed-in LG DIGITAL Mining Monitor.") }
    var busy by remember { mutableStateOf(false) }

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

    }
    val online = readings.filter { it.status == "online" }
    val now = java.time.Instant.now()
    val measuredPower = online.takeIf { miners -> miners.isNotEmpty() && miners.all { miner ->
        miner.powerWatts?.let { it.isFinite() && it > 0.0 } == true &&
            runCatching {
                val age = java.time.Duration.between(java.time.Instant.parse(miner.observedAt), now).seconds
                age in 0..900
            }.getOrDefault(false)
    } }?.sumOf { it.powerWatts!! }
    MiningOptimizerCard(measuredPower, token)
}
