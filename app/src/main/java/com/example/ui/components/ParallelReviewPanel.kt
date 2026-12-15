package com.example.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.local.EncryptedExchangeCredentials
import com.example.data.local.EncryptedExchangeCredentialStore
import com.example.data.remote.LiveTradingClient
import com.example.data.remote.MarketApiClient
import com.example.data.remote.SpotVenue
import com.example.domain.models.ConnectedExchange
import com.example.ui.theme.LgColors
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.onEach
import java.math.RoundingMode

/** Deliberately read-only. The user initiates each check, and keys stay in the encrypted store. */
@Composable
internal fun ParallelReviewPanel() {
    val context = LocalContext.current.applicationContext
    val store = remember(context) { EncryptedExchangeCredentialStore(context) }
    SpotSessionPanel(store)
    ReviewAccountRows(store.credentialsFlow,::readAccount)
}

private suspend fun readAccount(v:SpotVenue,creds:EncryptedExchangeCredentials):String {
    val cash = LiveTradingClient().reviewCash(v,creds)
    currentCoroutineContext().ensureActive()
    fun amount(q:String) = cash[q]?.setScale(2,RoundingMode.DOWN)?.toPlainString() ?: "—"
    val summary = "CAD ${amount("CAD")}   ·   USD ${amount("USD")}"

    val client = MarketApiClient()
    val scan = client.scanEntireExchangeMarket(ConnectedExchange.valueOf(v.name),
        client.optimizerFxRate(),retainQuotes=true).getOrNull()
    currentCoroutineContext().ensureActive()
    val tickers = scan?.candidates
    return summary + "\n" + if (tickers==null) "Market check unavailable" else
        "Qualifying markets   ${tickers.count { it.quoteCurrency=="CAD" }} CAD   ·   ${tickers.count { it.quoteCurrency=="USD" }} USD"
}

@Composable
internal fun ReviewAccountRows(
    credentials:kotlinx.coroutines.flow.Flow<EncryptedExchangeCredentials>,
    checkAccount:suspend (SpotVenue,EncryptedExchangeCredentials)->String
) {
    var request by remember { mutableIntStateOf(0) }
    val rows = remember { mutableStateMapOf<SpotVenue,String>() }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(request) {
        if (request==0) return@LaunchedEffect
        var first = true
        credentials.onEach { rows.clear() }.collectLatest { creds ->
            if (!first) {
                busy = false
                return@collectLatest
            }
            first = false
            busy = true
            try {
                supervisorScope {
                    for (v in SpotVenue.values()) launch {
                        val configured = when (v) {
                            SpotVenue.KRAKEN -> creds.hasKraken
                            SpotVenue.COINBASE -> creds.hasCoinbase
                            SpotVenue.NDAX -> creds.hasNdax
                        }
                        if (!configured) {
                            rows[v] = "Add keys in Exchange Configuration"
                            return@launch
                        }
                        rows[v] = "Checking balances…"
                        try {
                            val summary = checkAccount(v,creds)
                            ensureActive()
                            rows[v] = summary
                        } catch (e:CancellationException) { throw e }
                        catch (_:Exception) { rows[v] = "Check unavailable. Verify account access." }
                    }
                }
            } finally { busy = false }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("AUTOPILOT · THREE EXCHANGES",color=LgColors.GoldBright,style=MaterialTheme.typography.labelLarge)
        Text("Read-only check. Each balance stays on its exchange. A dash means no balance was reported.",
            color=LgColors.InkSecondary,style=MaterialTheme.typography.bodySmall)
        val catalog = com.example.core.ExchangeCoinCatalogStore.snapshot
        for (v in SpotVenue.values()) {
            val catalogCount = when (v) {
                SpotVenue.KRAKEN -> catalog.krakenCount
                SpotVenue.COINBASE -> catalog.coinbaseCount
                SpotVenue.NDAX -> catalog.ndaxCount
            }
            val header = if (catalogCount > 0) {
                "${ConnectedExchange.valueOf(v.name).displayName} · $catalogCount coins"
            } else {
                ConnectedExchange.valueOf(v.name).displayName
            }
            Text(header, color = LgColors.Gold, style = MaterialTheme.typography.labelMedium)
            Text(rows[v] ?: "Not checked", color = LgColors.InkSecondary, style = MaterialTheme.typography.bodySmall)
        }
        OutlinedButton(enabled=!busy,modifier=Modifier.fillMaxWidth(),onClick={request++}) {
            Text(if(busy) "CHECKING…" else "CHECK ALL THREE BALANCES")
        }
        Text("Market counts use public prices. They do not confirm account trading permissions.",
            color=LgColors.InkSecondary,style=MaterialTheme.typography.bodySmall)
    }
}
