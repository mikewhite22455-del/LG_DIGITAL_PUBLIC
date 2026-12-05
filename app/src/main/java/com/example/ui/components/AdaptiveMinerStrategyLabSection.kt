package com.example.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import com.example.domain.engine.MiningStrategyInputs
import com.example.domain.engine.NiceHashProfitLabEngine
import com.example.domain.engine.compareMiningStrategy
import com.example.domain.models.BaseFiatCurrency
import com.example.ui.theme.LgColors
import java.util.Locale

@Composable
fun AdaptiveMinerStrategyLabSection(
    fiat: BaseFiatCurrency,
    usdToCad: Double,
    onOpenFleet: () -> Unit,
    onOpenPoolCompare: () -> Unit
) {
    NiceHashBrandedCard(highlightBorder = true) {
        Text("Physical vs. rental strategy lab", style = MaterialTheme.typography.titleMedium, color = LgColors.GoldBright)
        Text("Enter quotes for equivalent hashrate on the same algorithm. Inputs start with examples and use USD.")
        Button(onClick = onOpenFleet) { Text("Physical miner monitor") }
        Button(onClick = onOpenPoolCompare) { Text("Pool comparisons and alerts") }
        val hours = StrategyInput("Run hours (up to 240)", "24")
        val gross = StrategyInput("Gross pool estimate (USD/day)", "20")
        val watts = StrategyInput("Physical power draw (W)", "2000")
        val peakHours = StrategyInput("Peak hours each day", "8")
        val peakRate = StrategyInput("Peak electricity (USD/kWh)", "0.20")
        val offPeakRate = StrategyInput("Off-peak electricity (USD/kWh)", "0.10")
        val rental = StrategyInput("Equivalent rental (USD/day)", "10")
        val setupFee = StrategyInput("Rental setup fee (USD)", "1")
        val fee = StrategyInput("Pool fee (%)", "2")
        val threshold = StrategyInput("Payout threshold (USD equivalent)", "100")
        val cap = StrategyInput("Simulation spending cap (USD)", "25")

        val estimate = compareMiningStrategy(MiningStrategyInputs(
            hours, gross, watts, peakHours, peakRate, offPeakRate, rental, setupFee, fee, threshold, cap
        ))
        if (estimate == null) {
            Text("Enter valid values for all fields.", color = MaterialTheme.colorScheme.error)
        } else {
            fun amount(usd: Double): String {
                val value = if (fiat == BaseFiatCurrency.CAD) usd * usdToCad else usd
                return NiceHashProfitLabEngine.formatFiatAmount(value, fiat)
            }
            val payoutTime = estimate.payoutDays?.let { "%.1f days".format(Locale.US, it) } ?: "Unavailable"
            val capStatus = if (estimate.withinCap) "within cap" else "above cap"
            Column {
                Text("Estimated gross: ${amount(estimate.gross)}")
                Text("Physical net: ${amount(estimate.physicalNet)} · Power: ${amount(estimate.power)}")
                Text("Rental net: ${amount(estimate.rentalNet)} · Cost: ${amount(estimate.rental)} ($capStatus)")
                Text("Estimated time to payout threshold: $payoutTime")
            }
        }
        Text("Daily average tariff. Threshold assumes a zero starting balance. Live checkout opens official NiceHash after quote + spend-cap checks; recurring private API orders stay off.")
    }
}

@Composable
private fun StrategyInput(label: String, initial: String): Double {
    var text by rememberSaveable { mutableStateOf(initial) }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    )
    return text.trim().replace(',', '.').toDoubleOrNull() ?: Double.NaN
}
