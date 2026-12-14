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
internal fun SpotSessionPanel(store:EncryptedExchangeCredentialStore) {
    var show by remember { mutableStateOf(false) }
    OutlinedButton(onClick={show=true},modifier=Modifier.fillMaxWidth()) {
        Text("REVIEW LIVE AUTOPILOT")
    }
    if (show) AccountSession(store) { show=false }
}

@Composable
private fun AccountSession(store:EncryptedExchangeCredentialStore, close:()->Unit) {
    val context = LocalContext.current.applicationContext
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val allowed = remember { AtomicBoolean(false) }
    var active by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var task by remember { mutableStateOf<Job?>(null) }
    var typed by remember { mutableStateOf("") }
    var acknowledged by remember { mutableStateOf(false) }
    var symbols by remember { mutableStateOf("BTC, ETH, SOL") }
    var checked by remember { mutableStateOf<EncryptedExchangeCredentials?>(null) }
    val plans = remember { mutableStateMapOf<SpotVenue,SpotPlan>() }
    val messages = remember { mutableStateMapOf<SpotVenue,String>() }
    val selected = remember { mutableStateMapOf<SpotVenue,Boolean>() }
    var notice by remember { mutableStateOf("") }
    val liveBuild = BuildConfig.PARALLEL_DEVICE_SESSION && !BuildConfig.DEBUG
    fun stop() {
        allowed.set(false)
        task?.cancel()
        task=null
        active=false
        checking=false
        checked=null
        plans.clear()
        messages.clear()
        typed=""
        acknowledged=false
    }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event==Lifecycle.Event.ON_PAUSE) {
                stop()
                notice="Session stopped. Check positions and open orders at each exchange."
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            allowed.set(false)
            task?.cancel()
            owner.lifecycle.removeObserver(observer)
        }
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
                Text("100% of free CAD and USD eligible per exchange. No order or daily spending caps. Fees and market minimums apply. A single trade can use all available cash.")
                if(!active) {
                    OutlinedTextField(value=symbols,onValueChange={stop(); symbols=it.uppercase()},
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
                        val assets=symbols.split(',').map { it.trim() }.filter { it.isNotBlank() }.toSet()
                        checking=true
                        task=scope.launch {
                            try {
                                val c=store.getCredentials()
                                checked=c
                                supervisorScope {
                                    for (v in venues) launch {
                                        try {
                                            val plan=SpotPreflight.inspect(v,c,assets)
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
                    }) { Text(if(checking) "Checking…" else "Check selected accounts") }
                    if (!liveBuild) Text("Review build. Live orders are locked.")
                    if (ready && liveBuild) {
                        Text("Only listed pairs participate. Signals use Kraken candle history. Local exits work only while this screen stays open. No exchange-hosted stops. Stopping does not close positions or cancel submitted orders.")
                        Row {
                            Checkbox(checked=acknowledged,onCheckedChange={acknowledged=it})
                            Text("I verified trade permissions and disabled withdrawals and transfers. I accept software-only exits and the risk of losing all eligible funds.")
                        }
                        OutlinedTextField(value=typed,onValueChange={typed=it},singleLine=true,
                            label={Text("Type START LIVE")})
                    }
                } else Text("Keep this screen open. Leaving stops monitoring and new submissions. Check fills on the exchanges.")
                if(notice.isNotBlank()) Text(notice)
            }
        },
        confirmButton={
            if(active) Button(onClick={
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
                    AutopilotForegroundService.isRunning.value || AutopilotConfigStore.isManualEntriesHalted(context) ||
                    !AutopilotConfigStore.tryAcquireCycleLock("spot_screen")) {
                    notice="Pause other Autopilot sessions and review risk locks first."
                    return@Button
                }
                allowed.set(true)
                active=true
                typed=""
                acknowledged=false
                val grants=list.associate { p -> p.venue to SpotGrant(p.binding,now+86_400_000L,p.limits,p.markets,
                    { allowed.get() && !AutopilotConfigStore.isManualEntriesHalted(context) },{allowed.get()}) }
                val n=list.find { it.venue==SpotVenue.NDAX }
                val portfolio=list.find { it.venue==SpotVenue.COINBASE }?.portfolio.orEmpty()
                notice="Monitoring for up to 24 hours. Checks repeat about once per minute."
                val runner = scope.launch(start=CoroutineStart.LAZY) {
                    try {
                        ParallelAutopilot(context,store,MarketApiClient()) { allowed.get() &&
                            !AutopilotForegroundService.isAutopilotArmedPref(context) }.run(
                            grants,portfolio,n?.oms ?: 0,n?.account ?: 0,n?.products.orEmpty(),expected=c
                        ) { venue,status ->
                            scope.launch { if(allowed.get()) messages[venue]="$venue · "+when(status) {
                                SpotResult.CHECK_ORDER,SpotResult.ERROR -> "Check orders and balance on the exchange."
                                SpotResult.SKIPPED -> "No eligible order this cycle."
                                else -> status.name
                            } }
                        }
                    } catch(e:CancellationException) { throw e }
                    catch(_:Exception) { notice="Account check failed. Verify order status." }
                    finally {
                        if (allowed.getAndSet(false)) {
                            active=false
                            plans.clear()
                            checked=null
                            notice="Session ended. Check exchange orders before restarting."
                        }
                    }
                }
                task=runner
                runner.invokeOnCompletion { AutopilotConfigStore.releaseCycleLock("spot_screen") }
                runner.start()
            }) { Text("Start live") }
        },
        dismissButton={if (!active) TextButton(onClick={stop(); close()}) { Text("Close") }}
    )
}
