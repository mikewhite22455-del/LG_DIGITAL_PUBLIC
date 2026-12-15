package com.example.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.core.AutopilotForegroundService
import com.example.data.local.EncryptedExchangeCredentialStore
import com.example.data.local.EncryptedExchangeCredentials
import com.example.data.remote.*
import com.example.domain.engine.AutopilotConfigStore
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.util.concurrent.atomic.AtomicBoolean

@Composable
internal fun SpotSessionPanel(
    store:EncryptedExchangeCredentialStore,
    openRequest: Int = 0,
    preselect: SpotVenue? = null
) {
    var show by remember { mutableStateOf(false) }
    val liveBuild = BuildConfig.PARALLEL_DEVICE_SESSION && !BuildConfig.DEBUG
    LaunchedEffect(openRequest) { if (openRequest > 0) show = true }
    OutlinedButton(onClick={show=true},modifier=Modifier.fillMaxWidth()) {
        Text(if (liveBuild) "START LIVE AUTOPILOT" else "REVIEW LIVE AUTOPILOT")
    }
    if (show) AccountSession(store, preselect) { show=false }
}

@Composable
private fun AccountSession(store:EncryptedExchangeCredentialStore, preselect: SpotVenue?, close:()->Unit) {
    val context = LocalContext.current.applicationContext
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val active by SpotMonitorService.active.collectAsState()
    val monitor by SpotMonitorService.status.collectAsState()
    var cadOnly by remember { mutableStateOf(true) }
    var allMarkets by remember { mutableStateOf(true) }
    var checking by remember { mutableStateOf(false) }
    var task by remember { mutableStateOf<Job?>(null) }
    var typed by remember { mutableStateOf("") }
    var acknowledged by remember { mutableStateOf(false) }
    var symbols by remember { mutableStateOf("BTC, ETH, SOL") }
    var checked by remember { mutableStateOf<EncryptedExchangeCredentials?>(null) }
    val plans = remember { mutableStateMapOf<SpotVenue,SpotPlan>() }
    val messages = remember { mutableStateMapOf<SpotVenue,String>() }
    val selected = remember {
        mutableStateMapOf<SpotVenue,Boolean>().apply { if (preselect != null) put(preselect, true) }
    }
    var notice by remember { mutableStateOf("") }
    val liveBuild = BuildConfig.PARALLEL_DEVICE_SESSION && !BuildConfig.DEBUG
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
    val venues = SpotVenue.values().filter { selected[it]==true }
    val ready = venues.isNotEmpty() && venues.all { plans.containsKey(it) } && !active && !checking
    val canStart = liveBuild && ready && acknowledged && typed=="START LIVE"
    AlertDialog(onDismissRequest={ if (!active) { stop(); close() } },
        title={Text(if(active) "LIVE · Real orders" else "Spot Autopilot")},
        text={
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("100% of free ${if(cadOnly) "CAD" else "CAD and USD"} eligible per exchange. No order or daily spending caps. Fees and market minimums apply. A single trade can use all available cash.")
                if(!active) {
                    Row {
                        Checkbox(checked=cadOnly,enabled=!checking,onCheckedChange={stop(); cadOnly=it})
                        Text("CAD only · leave USD untouched")
                    }
                    Row {
                        Checkbox(checked=allMarkets,enabled=!checking,onCheckedChange={stop(); allMarkets=it})
                        Text("Every listed market on the selected exchanges")
                    }
                    if (!allMarkets) OutlinedTextField(value=symbols,onValueChange={stop(); symbols=it.uppercase()},
                        enabled=!checking,label={Text("Assets, separated by commas")})
                }
                for(v in SpotVenue.values()) {
                    if (!active) Row {
                        Checkbox(checked=selected[v]==true,enabled=!checking,onCheckedChange={value ->
                            stop()
                            selected[v]=value
                        })
                        Text(v.name,Modifier.padding(top=12.dp))
                    }
                    plans[v]?.let { Text(it.summary()) }
                    messages[v]?.let { Text(it) }
                }
                if (!active) {
                    Button(enabled=!checking && venues.isNotEmpty(),onClick={
                        stop()
                        notice=""
                        val assets=if (allMarkets) null else symbols.split(',').map { it.trim() }.filter { it.isNotBlank() }.toSet()
                        if (assets != null && assets.isEmpty()) { notice="Enter at least one asset, or turn every listed market back on."; return@Button }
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
                                        catch (e:NdaxCheckFailure) { messages[v] = e.stage.guidance }
                                        catch (_:Exception) { messages[v]="$v unavailable. Check trading permissions, supported pairs and fee access." }
                                    }
                                }
                            } catch(e:CancellationException) { throw e }
                            catch(_:Exception) { notice="Could not read exchange settings." }
                            finally { if (isActive) checking=false }
                        }
                    }) { Text(if(checking) "Checking…" else "Check selected accounts") }
                    if (!liveBuild) Text("Review build. Live orders are locked.")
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
}
