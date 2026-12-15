package com.example.data.remote

import com.example.BuildConfig
import com.example.data.local.EncryptedExchangeCredentialStore
import com.example.data.local.EncryptedExchangeCredentials
import com.example.viewmodel.ExchangeConnectionStatus
import com.example.viewmodel.ExchangeHealthState
import com.example.viewmodel.ExchangePingLogEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

data class ExchangePingReport(
    val status: ExchangeConnectionStatus,
    val logEntry: ExchangePingLogEntry
)

data class ExchangePingBatchReport(
    val statuses: Map<String, ExchangeConnectionStatus>,
    val logEntries: List<ExchangePingLogEntry>,
    val summaryMessage: String
)

class ExchangePingService(
    private val credentialStore: EncryptedExchangeCredentialStore,
    private val liveTradingClient: LiveTradingClient
) {
    private val publicClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    private fun displayNameFor(id: String): String = when (id.lowercase(Locale.US)) {
        "kraken" -> "Kraken Pro"
        "coinbase" -> "Coinbase"
        "kucoin" -> "KuCoin"
        "bitstamp" -> "Bitstamp"
        "binance" -> "Binance Spot"
        "gemini" -> "Gemini"
        "ndax" -> "NDAX Canada"
        "dydx" -> "dYdX v4"
        else -> id.uppercase(Locale.US)
    }

    private fun publicPingUrlFor(id: String): String = when (id.lowercase(Locale.US)) {
        "kraken" -> "https://api.kraken.com/0/public/SystemStatus"
        "coinbase" -> "https://api.coinbase.com/api/v3/brokerage/time"
        "kucoin" -> "https://api.kucoin.com/api/v1/timestamp"
        "bitstamp" -> "https://www.bitstamp.net/api/v2/ticker/btcusd/"
        "binance" -> "https://api.binance.com/api/v3/ping"
        "gemini" -> "https://api.gemini.com/v1/pubticker/btcusd"
        "ndax" -> "https://api.ndax.io:8443/AP/GetInstruments?OMSId=1"
        "dydx" -> "https://indexer.dydx.trade/v4/perpetualMarkets?limit=1"
        else -> "https://api.kraken.com/0/public/SystemStatus"
    }

    private fun publicPingLabelFor(id: String): String =
        "GET " + publicPingUrlFor(id).substringAfter("://").substringAfter('/').let { "/$it" }

    private fun signedEndpointLabelFor(id: String): String = when (id.lowercase(Locale.US)) {
        "kraken" -> "POST /0/private/Balance"
        "coinbase" -> "GET /api/v3/brokerage/accounts"
        "kucoin" -> "GET /api/v1/accounts?type=trade"
        "bitstamp" -> "POST /api/v2/account_balances/"
        "binance" -> "GET /api/v3/account"
        "gemini" -> "POST /v1/balances"
        "ndax" -> "POST /AP/GetAccountPositions"
        "dydx" -> "GET /v4/addresses/{wallet}/subaccountNumber/0"
        else -> ""
    }

    private fun isRealBuildSecret(value: String): Boolean {
        val t = value.trim()
        return t.isNotBlank() && !t.endsWith("_DEFAULT_VALUE") && !t.endsWith("_PLACEHOLDER")
    }

    private fun credentialSourceLabel(id: String, creds: EncryptedExchangeCredentials): String = when (id) {
        "kraken" -> when {
            creds.hasKraken -> "Encrypted DataStore"
            isRealBuildSecret(BuildConfig.KRAKEN_API_KEY) && isRealBuildSecret(BuildConfig.KRAKEN_API_SECRET) -> "App Secrets"
            else -> "Not Stored"
        }
        "coinbase" -> when {
            creds.hasCoinbase -> "Encrypted DataStore"
            isRealBuildSecret(BuildConfig.COINBASE_API_KEY) && isRealBuildSecret(BuildConfig.COINBASE_API_SECRET) -> "App Secrets"
            else -> "Not Stored"
        }
        "kucoin" -> when {
            creds.hasKuCoin -> "Encrypted DataStore"
            isRealBuildSecret(BuildConfig.KUCOIN_API_KEY) && isRealBuildSecret(BuildConfig.KUCOIN_API_SECRET) &&
                isRealBuildSecret(BuildConfig.KUCOIN_API_PASSPHRASE) -> "App Secrets"
            else -> "Not Stored"
        }
        "bitstamp" -> when {
            creds.hasBitstamp -> "Encrypted DataStore"
            isRealBuildSecret(BuildConfig.BITSTAMP_API_KEY) && isRealBuildSecret(BuildConfig.BITSTAMP_API_SECRET) -> "App Secrets"
            else -> "Not Stored"
        }
        "binance" -> when {
            creds.hasBinance -> "Encrypted DataStore"
            isRealBuildSecret(BuildConfig.BINANCE_API_KEY) && isRealBuildSecret(BuildConfig.BINANCE_API_SECRET) -> "App Secrets"
            else -> "Not Stored"
        }
        "gemini" -> when {
            creds.hasGemini -> "Encrypted DataStore"
            isRealBuildSecret(BuildConfig.GEMINI_API_KEY) && isRealBuildSecret(BuildConfig.GEMINI_API_SECRET) -> "App Secrets"
            else -> "Not Stored"
        }
        "ndax" -> when {
            creds.hasNdax -> "Encrypted DataStore"
            isRealBuildSecret(BuildConfig.NDAX_USER_ID) && isRealBuildSecret(BuildConfig.NDAX_API_KEY) &&
                isRealBuildSecret(BuildConfig.NDAX_API_SECRET) -> "App Secrets"
            else -> "Not Stored"
        }
        "dydx" -> when {
            creds.hasDydx -> "Public Wallet (Read-Only)"
            isRealBuildSecret(BuildConfig.DYDX_WALLET_ADDRESS) -> "App Secrets (Read-Only)"
            else -> "Not Stored"
        }
        else -> "Not Stored"
    }

    suspend fun pingExchange(exchangeId: String): ExchangePingReport = withContext(Dispatchers.IO) {
        val id = exchangeId.trim().lowercase(Locale.US)
        require(id in com.example.domain.models.ConnectedExchange.supportedIds) { "Unsupported exchange" }
        val name = displayNameFor(id)
        val creds = credentialStore.getCredentials()

        val pubStart = System.currentTimeMillis()
        var pubCode: Int? = null
        val pubReachable = runCatching {
            val req = Request.Builder().url(publicPingUrlFor(id)).get().build()
            publicClient.newCall(req).execute().use { resp ->
                pubCode = resp.code
                resp.isSuccessful
            }
        }.getOrDefault(false)
        val pubLatency = (System.currentTimeMillis() - pubStart).coerceAtLeast(1L)

        val sourceLabel = credentialSourceLabel(id, creds)
        val baseStatus = liveTradingClient.verifyExchangeConnectivity(id, creds)
        val unauthenticated = baseStatus.state == ExchangeHealthState.NOT_CONFIGURED
        val resolvedDetail = if (unauthenticated) {
            when {
                id == "dydx" && pubReachable ->
                    "dYdX v4 Indexer reachable (${pubLatency}ms) · Add public dydx1... address to sync equity & perps"
                id == "dydx" ->
                    "dYdX v4 Indexer unreachable · Check network, then add public dydx1... address"
                pubReachable ->
                    "Public API reachable (${pubLatency}ms) · Add encrypted keys to authenticate"
                else ->
                    "Public API unreachable · Check network, then add encrypted keys to authenticate"
            }
        } else {
            baseStatus.detail
        }

        val enriched = baseStatus.copy(
            detail = resolvedDetail,
            endpoint = signedEndpointLabelFor(id),
            httpStatusCode = pubCode,
            publicApiReachable = pubReachable,
            publicLatencyMs = pubLatency,
            credentialSource = sourceLabel
        )
        val logEntry = ExchangePingLogEntry(
            id = UUID.randomUUID().toString().take(8),
            exchangeId = id,
            exchangeName = name,
            state = enriched.state,
            latencyMs = if (enriched.latencyMs > 0L) enriched.latencyMs else pubLatency,
            httpStatusCode = pubCode,
            endpoint = publicPingLabelFor(id),
            summary = resolvedDetail,
            timestampMs = System.currentTimeMillis()
        )
        ExchangePingReport(status = enriched, logEntry = logEntry)
    }

    suspend fun pingKrakenAndCoinbase(): ExchangePingBatchReport =
        pingBatch(listOf("kraken", "coinbase"), "Kraken & Coinbase")

    suspend fun pingAllExchanges(): ExchangePingBatchReport =
        pingBatch(com.example.domain.models.ConnectedExchange.supportedIds.toList(), "All Exchanges")

    private suspend fun pingBatch(ids: List<String>, label: String): ExchangePingBatchReport = coroutineScope {
        val reports = ids.map { id -> async { pingExchange(id) } }.awaitAll()
        val statusMap = reports.associate { it.status.exchangeId to it.status }
        val connected = reports.count { it.status.state == ExchangeHealthState.CONNECTED }
        val configured = reports.count { it.status.state != ExchangeHealthState.NOT_CONFIGURED }
        val summary = when {
            configured == 0 -> "$label ping complete: public APIs checked — store encrypted API keys to authenticate."
            connected == configured -> "$label ping passed: $connected / $configured authenticated & online."
            else -> "$label ping: $connected / $configured authenticated (${configured - connected} need attention)."
        }
        ExchangePingBatchReport(
            statuses = statusMap,
            logEntries = reports.map { it.logEntry },
            summaryMessage = summary
        )
    }
}
