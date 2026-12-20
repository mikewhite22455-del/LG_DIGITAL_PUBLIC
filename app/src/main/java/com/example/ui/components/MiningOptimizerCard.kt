package com.example.ui.components

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.remote.MiningPublicMarketClient
import com.example.domain.engine.*
import com.example.ui.theme.LgColors
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.data.local.MiningOptimizerAccountStore
import java.text.DateFormat
import java.util.Date
import java.util.Locale

private val miningDefaults = mapOf(
    "class" to "ASIC", "algorithm" to "EQUIHASH", "unit" to "kSol/s", "hashrate" to "",
    "pool" to "ViaBTC", "power" to "", "hours" to "24", "electricity" to "0.10",
    "other" to "0", "viaGross" to "", "viaFee" to "", "niceGross" to "", "niceFee" to "",
    "viaIncluded" to "false", "niceIncluded" to "false", "currency" to "USD", "fx" to "",
    "floor" to "", "improvement" to "5", "viaThreshold" to "", "viaBalance" to "0",
    "viaCoinUsd" to "", "niceThreshold" to "", "niceBalance" to "0", "btcUsd" to ""
)
private val miningAlgorithms = mapOf(
    "ASIC" to listOf("EQUIHASH", "SHA256ASICBOOST", "SCRYPT"),
    "GPU" to listOf("KAWPOW", "ETCHASH", "AUTOLYKOS"),
    "CPU" to listOf("RANDOMXMONERO")
)
@Composable
fun MiningOptimizerCard(measuredPowerWatts: Double?, pairingScope: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val firebase = remember { runCatching { FirebaseAuth.getInstance() }.getOrNull() }
    var accountId by remember { mutableStateOf(firebase?.currentUser?.uid) }
    DisposableEffect(firebase) {
        MiningOptimizerAccountStore.startTracking(context, firebase)
        val listener = FirebaseAuth.AuthStateListener { accountId = it.currentUser?.uid }
        firebase?.addAuthStateListener(listener)
        onDispose { firebase?.removeAuthStateListener(listener) }
    }
    val preferences = remember(accountId, pairingScope) {
        accountId?.let { context.getSharedPreferences(MiningOptimizerAccountStore.preferenceName(it), Context.MODE_PRIVATE) }
    }
    var state by remember(accountId, pairingScope) {
        mutableStateOf(MiningOptimizerHistory.read(preferences?.getString("state", null)))
    }
    fun input(key: String) = state.inputs[key] ?: miningDefaults[key].orEmpty()
    fun save(next: MiningOptimizerState) {
        if (accountId != firebase?.currentUser?.uid) return
        state = next
        preferences?.edit()?.putString("state", MiningOptimizerHistory.write(next))?.apply()
    }
    fun setInput(key: String, value: String) = save(state.copy(inputs = state.inputs + (key to value)))
    fun number(key: String) = input(key).toDoubleOrNull()?.takeIf { it.isFinite() }
    val market = remember { MiningPublicMarketClient() }
    var loading by remember { mutableStateOf(false) }
    var marketStatus by remember { mutableStateOf("Refresh a public NiceHash market estimate or enter a comparable quote.") }
    var quoteAt by remember(accountId, pairingScope) { mutableStateOf(state.inputs["niceQuoteAt"]?.toLongOrNull()) }
    var clock by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); clock = System.currentTimeMillis() } }
    LaunchedEffect(quoteAt) {
        quoteAt?.let {
            val remaining = 120_001L - (System.currentTimeMillis() - it)
            if (remaining > 0) delay(remaining)
            clock = System.currentTimeMillis()
        }
    }
    val quoteExpired = quoteAt?.let { !MiningProfitMath.isFreshQuote(it, maxOf(clock, System.currentTimeMillis())) } ?: false
    val hours = number("hours")
    val power = number("power")
    fun result(prefix: String): MiningDailyProfit? {
        if (power == null || power <= 0.0 || hours == null) return null
        val gross = number(prefix + "Gross") ?: return null
        val fee = if (input(prefix + "Included") == "true") 0.0 else number(prefix + "Fee") ?: return null
        return MiningProfitMath.estimateDaily(gross * hours / 24.0, power,
            number("electricity") ?: return null, fee, number("other") ?: return null, hours)
    }
    val via = result("via")
    val nice = if (quoteExpired) null else result("nice")
    val currency = input("currency")
    val fx = number("fx") ?: Double.NaN
    fun money(usd: Double): String = MiningProfitMath.displayAmount(usd, currency, fx.takeIf { it > 0 } ?: if (currency == "USD") 1.0 else Double.NaN)
        ?.let { currency + " " + String.format(Locale.US, "%.2f", it) } ?: "Set a valid CAD/USD rate"
    fun payout(prefix: String, profit: MiningDailyProfit?): Double? {
        if (profit == null) return null
        val price = number(if (prefix == "nice") "btcUsd" else "viaCoinUsd")?.takeIf { it > 0.0 } ?: return null
        return MiningProfitMath.payoutDays(number(prefix + "Threshold") ?: return null,
            number(prefix + "Balance") ?: return null, (profit.gross - profit.poolFee) / price)
    }
    @Composable
    fun field(key: String, label: String) {
        OutlinedTextField(input(key), {
            setInput(key, it.take(100))
            if (key in listOf("niceGross", "hashrate", "algorithm", "unit", "class")) {
                quoteAt = null
                setInput("niceQuoteAt", "")
                marketStatus = "Manual scenario. Refresh the market estimate after changing hardware or hashrate."
                if (key != "niceGross") setInput("niceGross", "")
            }
        }, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true)
    }
    CyberFrameCard(title = "MINING POOL OPTIMIZER") {
        Text("ASIC, GPU and CPU scenarios. All inputs use USD; CAD display converts the same amounts. Quotes are estimates, and pool selection stays manual.",
            style = MaterialTheme.typography.bodySmall, color = LgColors.InkSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("ASIC", "GPU", "CPU").forEach { kind ->
                OutlinedButton(onClick = {
                    save(state.copy(inputs = state.inputs + mapOf("class" to kind,
                        "algorithm" to miningAlgorithms.getValue(kind).first(),
                        "unit" to if (kind == "ASIC") "kSol/s" else if (kind == "GPU") "MH/s" else "H/s",
                        "niceGross" to "", "niceQuoteAt" to "")))
                    quoteAt = null
                }) { Text(if (input("class") == kind) "✓ " + kind else kind) }
            }
        }
        field("algorithm", "Algorithm code")
        Text("Matching NiceHash algorithms: " + miningAlgorithms[input("class")].orEmpty().joinToString(", "),
            style = MaterialTheme.typography.labelSmall, color = LgColors.InkMuted)
        field("hashrate", "Total fleet hashrate")
        field("unit", "Hashrate unit: H/s, kH/s, MH/s, GH/s, TH/s, Sol/s, kSol/s, MSol/s")
        field("power", "Total fleet power (watts, required)")
        if (measuredPowerWatts != null) {
            OutlinedButton(onClick = { setInput("power", measuredPowerWatts.toString()) }) {
                Text("Use fresh paired power: " + String.format(Locale.US, "%.0f W", measuredPowerWatts))
            }
        } else Text("Paired power unavailable or stale. Enter measured fleet watts; missing readings never count as zero.",
            style = MaterialTheme.typography.labelSmall, color = LgColors.AmberWarn)
        field("hours", "Operating hours per day (0–24)")
        field("electricity", "Electricity (USD/kWh)")
        field("other", "Withdrawal, conversion and other daily costs (USD)")
        field("pool", "Baseline pool or rental service name")
        Text("ViaBTC, F2Pool, 2Miners, Kryptex or rentals: confirm algorithm support and the current fee and payout terms with the provider. Rental quotes must reflect paid occupancy.",
            style = MaterialTheme.typography.labelSmall, color = LgColors.InkMuted)
        field("viaGross", "Baseline gross USD/day at 24h uptime")
        field("viaFee", "Baseline pool fee (%)")
        Row {
            Checkbox(input("viaIncluded") == "true", { setInput("viaIncluded", it.toString()) })
            Text("Baseline quote already includes the pool fee", modifier = Modifier.padding(top = 12.dp))
        }
        field("niceGross", "NiceHash gross USD/day at 24h uptime")
        field("niceFee", "NiceHash seller fee (%)")
        Row {
            Checkbox(input("niceIncluded") == "true", { setInput("niceIncluded", it.toString()) })
            Text("Manual NiceHash quote already includes the fee", modifier = Modifier.padding(top = 12.dp))
        }
        val compatible = miningAlgorithms[input("class")]?.contains(input("algorithm").uppercase(Locale.US)) == true
        Button(enabled = !loading && compatible && number("hashrate")?.let { it > 0.0 } == true, onClick = {
            val algorithm = input("algorithm").uppercase(Locale.US)
            val hashrate = number("hashrate") ?: return@Button
            val unit = input("unit")
            val requestAccount = accountId
            val requestGeneration = MiningOptimizerAccountStore.sessionGeneration
            scope.launch {
                loading = true
                market.fetch(algorithm).onSuccess { quote ->
                    if (!MiningProfitMath.mayApplyAccountResult(requestAccount, firebase?.currentUser?.uid, requestGeneration, MiningOptimizerAccountStore.sessionGeneration)) return@onSuccess
                    if (input("algorithm").uppercase(Locale.US) != algorithm || number("hashrate") != hashrate || input("unit") != unit) {
                        marketStatus = "Hardware inputs changed during refresh. Refresh again."
                        return@onSuccess
                    }
                    val dailyBtc = MiningProfitMath.niceHashDailyBtc(quote.rateBtcGhDay, hashrate, unit)
                    val dailyUsd = dailyBtc?.times(quote.btcUsd)?.takeIf { it.isFinite() }
                    if (dailyUsd != null) {
                        save(state.copy(inputs = state.inputs + mapOf("niceGross" to dailyUsd.toString(),
                            "niceIncluded" to "false", "btcUsd" to quote.btcUsd.toString(),
                            "niceQuoteAt" to quote.fetchedAtMs.toString()) +
                            (quote.cadPerUsd?.let { mapOf("fx" to it.toString()) } ?: emptyMap())))
                        quoteAt = quote.fetchedAtMs
                        clock = quote.fetchedAtMs
                        marketStatus = "NiceHash instantaneous market estimate · fetched " +
                            DateFormat.getDateTimeInstance().format(Date(quote.fetchedAtMs)) +
                            ". BTC/USD: Coinbase; CAD/USD: " + (quote.fxDate ?: "enter manually") +
                            ". Seller fee excluded. Not actual account earnings or a sustained advantage."
                    } else marketStatus = "Unsupported hashrate unit. Enter a listed unit and refresh."
                }.onFailure { marketStatus = it.message ?: "Market feed unavailable; enter a quote manually." }
                loading = false
            }
        }) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PartnerBrandLogo(brand = PartnerBrand.NICEHASH, size = 18.dp)
                Text(if (loading) "Refreshing…" else "Refresh NiceHash market estimate")
            }
        }
        Text(marketStatus, style = MaterialTheme.typography.bodySmall, color = LgColors.Turquoise)
        if (quoteExpired) Text("Market estimate expired. Refresh before comparing or saving.", color = LgColors.AmberWarn)
        Text("ViaBTC account earnings need a server-side, read-only API integration and allowlisted IP. No API secrets are requested here.",
            style = MaterialTheme.typography.labelSmall, color = LgColors.InkMuted)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("USD", "CAD").forEach { code ->
                OutlinedButton(onClick = { setInput("currency", code) }) { Text(if (currency == code) "✓ " + code else code) }
            }
        }
        field("fx", "CAD per USD (reference rate, excludes conversion spread)")
        field("improvement", "In-app improvement alert (%)")
        field("floor", "In-app alert when net below USD/day (optional)")
        listOf(input("pool") to via, "NiceHash" to nice).forEach { (name, profit) ->
            PartnerBrandWordmark(
                name = name,
                logoSize = 18.dp,
                fontSize = 12.5.sp
            )
            Text(
                text = profit?.let {
                    "gross " + money(it.gross) + " · energy " + money(it.electricity) +
                        " · fee " + money(it.poolFee) + " · net " + money(it.net) + "/day · 30-day " + money(it.monthlyNet)
                } ?: "Enter valid revenue, fees, power and costs.",
                color = LgColors.Gold,
                style = MaterialTheme.typography.bodySmall
            )
            if (profit != null && number("floor")?.let { profit.net < it } == true)
                Text(name + " is below your net earnings alert.", color = LgColors.AmberWarn)
        }
        val improvement = if (via != null && nice != null) MiningProfitMath.improvementPercent(via.net, nice.net) else null
        if (via != null && nice != null && number("improvement")?.let { MiningProfitMath.reachesImprovement(via.net, nice.net, it) } == true)
            Text("NiceHash scenario exceeds the configured improvement threshold. Confirm synchronized realized earnings before making a manual change.", color = LgColors.Turquoise)
        Text("Estimated net improvement: " + (improvement?.let { String.format(Locale.US, "%.1f%%", it) }
            ?: "Unavailable for missing, zero or loss-making baseline"), style = MaterialTheme.typography.bodySmall)
        field("viaCoinUsd", "Baseline payout coin price (USD/coin)")
        field("viaThreshold", "Baseline payout threshold (coins)")
        field("viaBalance", "Baseline unpaid balance (coins)")
        field("btcUsd", "BTC price (USD/BTC)")
        field("niceThreshold", "NiceHash internal payout threshold (BTC)")
        field("niceBalance", "NiceHash unpaid balance (BTC)")
        Text("Threshold estimates: baseline " + (payout("via", via)?.let { String.format(Locale.US, "%.1f days", it) } ?: "unknown") +
            " · NiceHash " + (payout("nice", nice)?.let { String.format(Locale.US, "%.1f days", it) } ?: "unknown") +
            ". Uses coin balances and after-fee mining revenue before electricity. Internal payout and external withdrawal rules differ.",
            style = MaterialTheme.typography.bodySmall, color = LgColors.InkSecondary)
        OutlinedButton(enabled = accountId != null && (via != null || nice != null), onClick = {
            val snapshot = MiningComparisonSnapshot(System.currentTimeMillis(), via?.net, nice?.net,
                miningDefaults + state.inputs + mapOf("quoteKind" to if (quoteAt != null) "instantaneous_market_estimate" else "manual",
                    "quoteFetchedAtMs" to (quoteAt?.toString() ?: "")))
            save(state.copy(history = (state.history + snapshot).takeLast(180)))
        }) { Text("Save comparison snapshot") }
        if (accountId == null) Text("Sign in to save settings and history. Guest scenarios stay in memory.", style = MaterialTheme.typography.labelSmall)
        val history = state.history
        if (history.size > 1) {
            Canvas(Modifier.fillMaxWidth().height(120.dp)) {
                val values = history.flatMap { listOfNotNull(it.baselineNetUsd, it.alternativeNetUsd) }
                val low = values.minOrNull() ?: 0.0
                val high = values.maxOrNull() ?: 1.0
                val span = (high - low).takeIf { it > 0 } ?: 1.0
                fun plot(selector: (MiningComparisonSnapshot) -> Double?, color: androidx.compose.ui.graphics.Color) {
                    val path = Path()
                    var started = false
                    history.forEachIndexed { index, point ->
                        val value = selector(point)
                        if (value == null) { started = false; return@forEachIndexed }
                        val x = size.width * index / (history.size - 1)
                        val y = size.height - ((value - low) / span * (size.height - 8.dp.toPx())).toFloat() - 4.dp.toPx()
                        if (started) path.lineTo(x, y) else { path.moveTo(x, y); started = true }
                    }
                    drawPath(path, color, style = Stroke(width = 2.dp.toPx()))
                }
                plot({ it.baselineNetUsd }, LgColors.Gold)
                plot({ it.alternativeNetUsd }, LgColors.Turquoise)
            }
            val lo = history.flatMap { listOfNotNull(it.baselineNetUsd, it.alternativeNetUsd) }.minOrNull() ?: 0.0
            val hi = history.flatMap { listOfNotNull(it.baselineNetUsd, it.alternativeNetUsd) }.maxOrNull() ?: 0.0
            Text("Net/day range " + money(lo) + " to " + money(hi) +
                ". Gold: baseline; turquoise: NiceHash. Horizontal axis: saved sample order, not elapsed time.",
                style = MaterialTheme.typography.labelSmall, color = LgColors.InkMuted)
        }
        history.takeLast(5).forEach {
            Text(DateFormat.getDateTimeInstance().format(Date(it.savedAtMs)) + " · " +
                it.inputs["pool"].orEmpty() + " " + (it.baselineNetUsd?.let(::money) ?: "—") +
                " · NiceHash " + (it.alternativeNetUsd?.let(::money) ?: "—"),
                style = MaterialTheme.typography.labelSmall, color = LgColors.InkMuted)
        }
        Text("Saved estimates: " + history.size + "/180. USD values and input assumptions persist for this signed-in account. CAD history uses the selected reference rate. Signing out clears this account's local history. Alerts appear here while the screen is open.",
            style = MaterialTheme.typography.labelSmall, color = LgColors.InkMuted)
        OutlinedButton(onClick = { save(state.copy(history = emptyList())) }) { Text("Clear saved comparison history") }
    }
}
