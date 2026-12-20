package com.example.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.core.AutopilotForegroundService
import com.example.core.ExchangeCoinCatalogStore
import com.example.data.local.EncryptedExchangeCredentialStore
import com.example.data.local.EncryptedExchangeCredentials
import com.example.data.remote.*
import com.example.domain.engine.AutopilotConfigStore
import com.example.ui.theme.LgColors
import kotlinx.coroutines.*

private const val DEFAULT_AUTOPILOT_COINS =
    "BTC, ETH, SOL, XRP, ADA, DOGE, LTC, LINK, AVAX, DOT, XLM, HBAR, SUI, UNI, AAVE, SHIB"

@Composable
internal fun SpotSessionPanel(store:EncryptedExchangeCredentialStore) {
    var show by remember { mutableStateOf(false) }
    OutlinedButton(
        onClick={show=true},
        modifier=Modifier.fillMaxWidth().testTag("open_spot_autopilot_button")
    ) {
        Text("SPOT AUTOPILOT · MARKETS & COINS")
    }
    if (show) AccountSession(store) { show=false }
}

@Composable
private fun AccountSession(store:EncryptedExchangeCredentialStore, close:()->Unit) {
    val context = LocalContext.current.applicationContext
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val active by SpotMonitorService.active.collectAsState()
    val monitor by SpotMonitorService.status.collectAsState()
    val catalog = ExchangeCoinCatalogStore.snapshot
    var cadOnly by remember { mutableStateOf(true) }
    var checking by remember { mutableStateOf(false) }
    var task by remember { mutableStateOf<Job?>(null) }
    var typed by remember { mutableStateOf("") }
    var acknowledged by remember { mutableStateOf(false) }
    var symbols by remember { mutableStateOf(DEFAULT_AUTOPILOT_COINS) }
    var showCoinPicker by remember { mutableStateOf(false) }
    var checked by remember { mutableStateOf<EncryptedExchangeCredentials?>(null) }
    val plans = remember { mutableStateMapOf<SpotVenue,SpotPlan>() }
    val messages = remember { mutableStateMapOf<SpotVenue,String>() }
    val selected = remember { mutableStateMapOf<SpotVenue,Boolean>() }
    var notice by remember { mutableStateOf("") }
    val reviewerLocked = ReviewTrading.isReviewerNonTradingSession
    val liveBuild = ReviewTrading.enabled

    LaunchedEffect(Unit) {
        if (catalog.triExchangeUpdatedMs == 0L && !catalog.isLoadingTriExchange) {
            ExchangeCoinCatalogStore.requestTriExchangeRefresh()
        }
        val initialCreds = runCatching { store.getCredentials() }.getOrNull()
        if (initialCreds != null && selected.isEmpty()) {
            if (initialCreds.hasKraken) selected[SpotVenue.KRAKEN] = true
            if (initialCreds.hasCoinbase) selected[SpotVenue.COINBASE] = true
            if (initialCreds.hasNdax) selected[SpotVenue.NDAX] = true
        }
    }

    fun coinsForVenue(venueName: String, limit: Int): List<String> {
        val fromCatalog = (catalog.triExchangeCoins + catalog.coins)
            .filter { coin -> coin.exchanges.any { it.equals(venueName, ignoreCase = true) } }
            .map { it.symbol.uppercase() }
            .filter { it !in setOf("USD", "CAD", "USDC", "USDT", "EUR", "GBP", "DAI") }
            .distinct()
            .take(limit)
        return fromCatalog.ifEmpty {
            DEFAULT_AUTOPILOT_COINS.split(',').map { it.trim() }.filter { it.isNotBlank() }
        }
    }

    fun countForVenue(v: SpotVenue): Int = when (v) {
        SpotVenue.KRAKEN -> catalog.krakenCount.takeIf { it > 0 }
            ?: catalog.triExchangeCoins.count { c -> c.exchanges.any { it.equals("Kraken", true) } }
        SpotVenue.COINBASE -> catalog.coinbaseCount.takeIf { it > 0 }
            ?: catalog.triExchangeCoins.count { c -> c.exchanges.any { it.equals("Coinbase", true) } }
        SpotVenue.NDAX -> catalog.ndaxCount.takeIf { it > 0 }
            ?: catalog.triExchangeCoins.count { c -> c.exchanges.any { it.equals("NDAX", true) } }
    }

    fun stop() {
        task?.cancel()
        task=null
        checking=false
        checked=null
        plans.clear()
        messages.clear()
        typed=""
        acknowledged=false
    }
    DisposableEffect(owner,active) {
        val observer=LifecycleEventObserver { _, event ->
            if (!active && event==Lifecycle.Event.ON_PAUSE) stop()
        }
        owner.lifecycle.addObserver(observer)
        onDispose { task?.cancel(); owner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(store) {
        store.credentialsFlow.collect { c ->
            if (checked != null && checked != c) {
                stop()
                notice="Credentials changed. Check accounts again."
            }
        }
    }
    val parsedAssets = remember(symbols) {
        symbols.split(',', ' ', '\n').map { it.trim().uppercase() }.filter { it.isNotBlank() }.distinct()
    }
    val venues = SpotVenue.values().filter { selected[it]==true }
    val ready = venues.isNotEmpty() && venues.all { plans.containsKey(it) } && !active && !checking
    val canStart = liveBuild && ready && acknowledged && typed=="START LIVE"
    AlertDialog(onDismissRequest={ if (!active) { stop(); close() } },
        title={Text(if(active) "LIVE · Real orders" else "Spot Autopilot · 3 Exchanges")},
        text={
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("Each buy uses at most 50% of free ${if (cadOnly) "CAD" else "cash in its CAD or USD quote"} per exchange, including estimated fees. No daily spending cap. Protective exits are not subject to the buy limit.")
                if(!active) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked=cadOnly,enabled=!checking,onCheckedChange={stop(); cadOnly=it})
                        Text("CAD only · leave USD untouched")
                    }
                    OutlinedTextField(
                        value=symbols,
                        onValueChange={stop(); symbols=it.uppercase()},
                        enabled=!checking,
                        label={Text("Autopilot Markets / Coins (${parsedAssets.size} loaded)")},
                        modifier=Modifier.fillMaxWidth().testTag("spot_autopilot_symbols_input")
                    )
                    val presets = listOf(
                        "TOP 16" to { DEFAULT_AUTOPILOT_COINS },
                        "KRAKEN TOP 25" to { coinsForVenue("Kraken", 25).joinToString(", ") },
                        "COINBASE TOP 25" to { coinsForVenue("Coinbase", 25).joinToString(", ") },
                        "ALL NDAX" to { coinsForVenue("NDAX", 60).joinToString(", ") }
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(presets, key = { it.first }) { (label, buildList) ->
                            val presetBrand = PartnerBrand.resolve(label)
                            AssistChip(
                                onClick = {
                                    stop()
                                    symbols = buildList()
                                },
                                enabled = !checking,
                                leadingIcon = presetBrand?.let { b ->
                                    { PartnerBrandLogo(brand = b, size = 16.dp) }
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("spot_preset_${label.lowercase().replace(' ', '_')}")
                            )
                        }
                        item(key = "add_coin_picker") {
                            AssistChip(
                                onClick = { showCoinPicker = true },
                                enabled = !checking,
                                label = { Text("+ PICK COIN", style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("spot_autopilot_add_coin_button")
                            )
                        }
                    }
                }
                for(v in SpotVenue.values()) {
                    val venueLabel = when (v) {
                        SpotVenue.KRAKEN -> "Kraken Pro"
                        SpotVenue.COINBASE -> "Coinbase"
                        SpotVenue.NDAX -> "NDAX Canada"
                    }
                    val listedCount = countForVenue(v)
                    if (!active) Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked=selected[v]==true,enabled=!checking,onCheckedChange={value ->
                            stop()
                            selected[v]=value
                        })
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            PartnerBrandWordmark(
                                name = venueLabel,
                                logoSize = 20.dp,
                                fontSize = 13.5.sp
                            )
                            if (listedCount > 0) {
                                Text(
                                    text = "$listedCount live markets loaded",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LgColors.Turquoise
                                )
                            }
                        }
                    }
                    plans[v]?.let { Text(it.summary()) }
                    messages[v]?.let { Text(it) }
                }
                if (!active) {
                    Button(enabled=!checking && venues.isNotEmpty() && parsedAssets.isNotEmpty(),onClick={
                        stop()
                        notice=""
                        val assets=parsedAssets.toSet()
                        checking=true
                        task=scope.launch {
                            try {
                                val c=store.getCredentials()
                                checked=c
                                supervisorScope {
                                    for (v in venues) launch {
                                        try {
                                            val plan=SpotPreflight.inspect(v,c,assets).let { if(cadOnly) it.cadSession() else it }
                                            ensureActive()
                                            plans[v]=plan
                                        } catch (e:CancellationException) { throw e }
                                        catch (_:Exception) { messages[v]="$v unavailable. Check trading permissions, supported pairs and fee access." }
                                    }
                                }
                            } catch(e:CancellationException) { throw e }
                            catch(_:Exception) { notice="Could not read exchange settings." }
                            finally { if (isActive) checking=false }
                        }
                    }) { Text(if(checking) "Checking ${parsedAssets.size} coins…" else "Check selected accounts") }
                    if (reviewerLocked) {
                        Text(
                            text = "Google Play Reviewer Non-Trading Mode: inspect exchanges, markets, coin presets, and risk disclosures safely here. Live order submission is permanently locked OFF in reviewer sessions.",
                            color = LgColors.Turquoise,
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedButton(
                            onClick = {
                                val intent = android.content.Intent(context, com.example.demo.ReviewTradingActivity::class.java)
                                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(intent)
                            },
                            modifier = Modifier.fillMaxWidth().testTag("spot_reviewer_open_sample_demo")
                        ) {
                            Text("OPEN OFFLINE SAMPLE TRADING DEMO")
                        }
                    } else if (!liveBuild) {
                        Text("Review build. Live orders are locked.")
                    }
                    if (ready && liveBuild) {
                        Text("Only listed pairs participate. Signals use Kraken candle history. Background checks run up to 5 hours. Android, connectivity loss or expiry can interrupt exits. Only confirmed app positions in selected pairs are monitored. No exchange-hosted stops. Stopping does not close positions or cancel submitted orders.")
                        Row {
                            Checkbox(checked=acknowledged,onCheckedChange={acknowledged=it})
                            Text("I verified trade permissions and disabled withdrawals and transfers. I accept software-only exits and the risk of losing all eligible funds.")
                        }
                        OutlinedTextField(value=typed,onValueChange={typed=it},singleLine=true,
                            label={Text("Type START LIVE")})
                    }
                } else Text("Background monitoring requested. Check the notification and exchange fills. ERROR or CHECK_ORDER needs immediate review.")
                if(monitor.isNotBlank()) Text(monitor)
                if(notice.isNotBlank()) Text(notice)
            }
        },
        confirmButton={
            if(active) Button(onClick={
                SpotMonitorService.stop(context)
                stop()
                notice="Stopped. Check each exchange for pending orders and positions."
            }) { Text("STOP ALL") }
            else Button(enabled=canStart,onClick={
                val c=checked ?: return@Button
                val now=System.currentTimeMillis()
                val list=venues.map { plans.getValue(it) }
                if (list.any { now-it.funds.timestamp !in 0..120000L }) {
                    stop()
                    notice="Account check expired. Check again."
                    return@Button
                }
                if (owner.lifecycle.currentState!=Lifecycle.State.RESUMED ||
                    AutopilotForegroundService.isAutopilotArmedPref(context) ||
                    AutopilotForegroundService.isRunning.value || AutopilotConfigStore.isManualEntriesHalted(context)) {
                    notice="Pause other sessions and review risk locks first."
                    return@Button
                }
                if (SpotMonitorService.begin(context,list,c)) {
                    stop()
                    notice=""
                } else notice="Enable Android notifications and check other sessions."
            }) { Text("Start live") }
        },
        dismissButton={TextButton(onClick={stop(); close()}) { Text(if(active) "Minimize" else "Close") }}
    )

    if (showCoinPicker) {
        ExchangeCoinPickerDialog(
            selectedSymbol = parsedAssets.firstOrNull() ?: "BTC",
            extraSymbols = parsedAssets,
            title = "Add Autopilot Coin",
            displayLabelFor = { it },
            onSelectSymbol = { picked ->
                val clean = picked.trim().uppercase()
                if (clean.isNotBlank() && clean !in parsedAssets) {
                    stop()
                    symbols = (parsedAssets + clean).joinToString(", ")
                }
                showCoinPicker = false
            },
            onDismiss = { showCoinPicker = false }
        )
    }
}
