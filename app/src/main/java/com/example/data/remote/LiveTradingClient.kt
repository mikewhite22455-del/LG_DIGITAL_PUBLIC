package com.example.data.remote

import android.util.Base64
import com.example.BuildConfig
import com.example.data.local.EncryptedExchangeCredentials
import com.example.domain.models.ConnectedExchange
import com.example.domain.models.LiveAccountSnapshot
import com.example.domain.engine.ExecutionChecks
import com.example.domain.engine.KrakenMarketJournal
import com.example.domain.engine.KrakenMarketReply
import com.example.domain.engine.KrakenStopChecks
import com.example.domain.models.LiveAssetHolding
import com.example.domain.models.LiveConnectorStatus
import com.example.domain.models.LiveExecutionRoute
import com.example.domain.models.LiveOrderReceipt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.WebSocket
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import com.example.core.CoinAssets
import com.example.core.KrakenPairRegistry
import com.example.core.KrakenBuyGuard

/**
 * Direct signed spot trading API client for Android Command:
 *  - Kraken Pro, Coinbase Advanced Trade, KuCoin, and Bitstamp
 *
 * Credential resolution:
 *  1) Local AndroidKeyStore AES-256-GCM Encrypted DataStore vault (Exchange Configuration screen)
 *  2) Debug builds only: optional BuildConfig placeholders for local engineering
 *  Release/Play builds never use baked-in exchange API secrets.
 *
 * Security notes:
 *  - Secrets, signatures, and Authorization headers are never logged or leaked into error strings.
 *  - Exchange requests use TLS and finite positive input validation.
 */
class LiveTradingClient(
    private val marketJournal: KrakenMarketJournal? = null,
    private val ndaxSocketFactory: WebSocket.Factory? = null,
    private val coinbaseCalls: Call.Factory? = null
) {
    private fun journal() = checkNotNull(marketJournal) { "Kraken market journal unavailable." }

    suspend fun pendingExitBlock(symbol: String): String? = withContext(Dispatchers.IO) {
        runCatching { journal().checkClear(symbol, false) }.exceptionOrNull()?.let {
            it.message ?: "Check unresolved Kraken orders first."
        }
    }


    private val client: OkHttpClient = OkHttpClient.Builder()
        .retryOnConnectionFailure(false)
        .followRedirects(false)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val formMediaType = "application/x-www-form-urlencoded; charset=utf-8".toMediaType()

    companion object {
        private val lastKrakenNonce = AtomicLong(0L)

        /**
         * Strictly monotonic microsecond-scaled Kraken nonce so rapid sequential
         * private API calls (e.g. balance sync + protective exits) never collide with EAPI:Invalid nonce.
         */
        fun nextKrakenNonce(): String {
            while (true) {
                val prev = lastKrakenNonce.get()
                val candidate = maxOf(System.currentTimeMillis() * 1000L, prev + 1L)
                if (lastKrakenNonce.compareAndSet(prev, candidate)) {
                    return candidate.toString()
                }
            }
        }
    }

    private fun isRealSecret(value: String): Boolean {
        val trimmed = value.trim()
        return trimmed.isNotBlank() && !trimmed.endsWith("_DEFAULT_VALUE") && !trimmed.endsWith("_PLACEHOLDER")
    }

    /**
     * Release/Play builds use the on-device vault only.
     * Debug builds may fall back to BuildConfig placeholders for local engineering.
     */
    private fun resolveSecret(stored: String, fallback: String, allowPemNewlines: Boolean = false): String {
        val s = com.example.data.local.EncryptedExchangeCredentialStore.sanitizeHeaderCredential(stored, allowPemNewlines)
        if (s.isNotBlank()) return s
        if (!BuildConfig.DEBUG) return ""
        val f = com.example.data.local.EncryptedExchangeCredentialStore.sanitizeHeaderCredential(fallback, allowPemNewlines)
        return if (isRealSecret(f)) f else ""
    }

    internal fun isReadOnlyRoute(route: LiveExecutionRoute, stored: EncryptedExchangeCredentials): Boolean {
        if (route.isReadOnly) return true
        if (route != LiveExecutionRoute.COINBASE_DIRECT) return false
        val secret = resolveSecret(stored.coinbaseApiSecret, BuildConfig.COINBASE_API_SECRET, allowPemNewlines = true)
        return secret.startsWith("eyJ")
    }

    private fun redactCredentialError(err: Throwable): String {
        val raw = err.message.orEmpty()
        if (raw.contains("Unexpected char", ignoreCase = true) ||
            raw.contains("API-Key", ignoreCase = true) ||
            raw.contains("API-Sign", ignoreCase = true) ||
            raw.contains("Authorization", ignoreCase = true) ||
            raw.contains("CB-ACCESS", ignoreCase = true) ||
            raw.contains("KC-API", ignoreCase = true) ||
            raw.contains("X-Auth", ignoreCase = true)
        ) {
            return "Invalid character in stored API key/secret — tap SAVE & VERIFY or re-scan QR code."
        }
        return raw.take(140).ifBlank { "API verification failed" }
    }

    fun getConnectorStatuses(stored: EncryptedExchangeCredentials = EncryptedExchangeCredentials()): List<LiveConnectorStatus> {
        val krakenReady = resolveSecret(stored.krakenApiKey, BuildConfig.KRAKEN_API_KEY).isNotBlank() &&
            resolveSecret(stored.krakenApiSecret, BuildConfig.KRAKEN_API_SECRET).isNotBlank()
        val coinbaseReady = resolveSecret(stored.coinbaseApiKey, BuildConfig.COINBASE_API_KEY).isNotBlank() &&
            resolveSecret(stored.coinbaseApiSecret, BuildConfig.COINBASE_API_SECRET, allowPemNewlines = true).isNotBlank()
        val coinbaseReadOnly = isReadOnlyRoute(LiveExecutionRoute.COINBASE_DIRECT, stored)
        val ndaxReady = resolveSecret(stored.ndaxUserId, BuildConfig.NDAX_USER_ID).isNotBlank() &&
            resolveSecret(stored.ndaxApiKey, BuildConfig.NDAX_API_KEY).isNotBlank() &&
            resolveSecret(stored.ndaxApiSecret, BuildConfig.NDAX_API_SECRET).isNotBlank()
        return listOf(
            LiveConnectorStatus(
                route = LiveExecutionRoute.KRAKEN_DIRECT,
                isConfigured = krakenReady,
                detail = if (krakenReady) {
                    if (stored.hasKraken) "Kraken Pro API active (Encrypted DataStore)" else "Kraken Pro API active (Secrets)"
                } else {
                    "Configure Kraken Pro keys in Exchange Configuration"
                }
            ),
            LiveConnectorStatus(
                route = LiveExecutionRoute.COINBASE_DIRECT,
                isConfigured = coinbaseReady,
                detail = if (coinbaseReady) {
                    when {
                        coinbaseReadOnly -> "Coinbase read-only bearer token configured (save CDP ECDSA key for live trading)."
                        stored.hasCoinbase -> "Coinbase Advanced API active (Encrypted DataStore)"
                        else -> "Coinbase Advanced API active (Secrets)"
                    }
                } else {
                    "Configure Coinbase keys in Exchange Configuration"
                },
                isReadOnly = coinbaseReadOnly
            ),
            LiveConnectorStatus(
                route = LiveExecutionRoute.NDAX_DIRECT,
                isConfigured = ndaxReady,
                detail = if (ndaxReady) {
                    if (stored.hasNdax) "NDAX Canada API active (Encrypted DataStore)" else "NDAX Canada API active (Secrets)"
                } else {
                    "Configure NDAX User ID, API Key & Secret in Exchange Configuration"
                },
                isReadOnly = false
            ),

        )
    }

    /**
     * Performs a real read-only signed balance/account check against Kraken Pro, Coinbase, KuCoin,
     * Bitstamp, Binance Spot, Gemini, NDAX Canada, or dYdX v4 Indexer without placing any order.
     */
    suspend fun testExchangeConnection(
        exchangeId: String,
        stored: EncryptedExchangeCredentials
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(exchangeId.lowercase(Locale.US) in setOf("kraken", "ndax", "coinbase"))
            when (exchangeId.lowercase(Locale.US)) {
                "kraken" -> testKrakenConnection(stored)
                "coinbase" -> testCoinbaseConnection(stored)
                "kucoin" -> testKuCoinConnection(stored)
                "bitstamp" -> testBitstampConnection(stored)
                "binance" -> testBinanceConnection(stored)
                "gemini" -> testGeminiConnection(stored)
                "ndax" -> testNdaxConnection(stored)
                "dydx" -> testDydxConnection(stored)
                else -> throw IllegalArgumentException("Unsupported exchange: $exchangeId")
            }
        }
    }

    /**
     * Verifies real-time connectivity for an exchange using stored encrypted keys (or BuildConfig fallback),
     * measuring round-trip latency and distinguishing NOT_CONFIGURED, CONNECTED, and ERROR states.
     */
    suspend fun verifyExchangeConnectivity(
        exchangeId: String,
        stored: EncryptedExchangeCredentials
    ): com.example.viewmodel.ExchangeConnectionStatus = withContext(Dispatchers.IO) {
        val id = exchangeId.lowercase(Locale.US)
        val hasKeys = id in setOf("kraken", "ndax", "coinbase") && when (id) {
            "kraken" -> resolveSecret(stored.krakenApiKey, BuildConfig.KRAKEN_API_KEY).isNotBlank() &&
                resolveSecret(stored.krakenApiSecret, BuildConfig.KRAKEN_API_SECRET).isNotBlank()
            "coinbase" -> resolveSecret(stored.coinbaseApiKey, BuildConfig.COINBASE_API_KEY).isNotBlank() &&
                resolveSecret(stored.coinbaseApiSecret, BuildConfig.COINBASE_API_SECRET, allowPemNewlines = true).isNotBlank()
            "kucoin" -> resolveSecret(stored.kucoinApiKey, BuildConfig.KUCOIN_API_KEY).isNotBlank() &&
                resolveSecret(stored.kucoinApiSecret, BuildConfig.KUCOIN_API_SECRET).isNotBlank() &&
                resolveSecret(stored.kucoinPassphrase, BuildConfig.KUCOIN_API_PASSPHRASE).isNotBlank()
            "bitstamp" -> resolveSecret(stored.bitstampApiKey, BuildConfig.BITSTAMP_API_KEY).isNotBlank() &&
                resolveSecret(stored.bitstampApiSecret, BuildConfig.BITSTAMP_API_SECRET).isNotBlank()
            "binance" -> resolveSecret(stored.binanceApiKey, BuildConfig.BINANCE_API_KEY).isNotBlank() &&
                resolveSecret(stored.binanceApiSecret, BuildConfig.BINANCE_API_SECRET).isNotBlank()
            "gemini" -> resolveSecret(stored.geminiApiKey, BuildConfig.GEMINI_API_KEY).isNotBlank() &&
                resolveSecret(stored.geminiApiSecret, BuildConfig.GEMINI_API_SECRET).isNotBlank()
            "ndax" -> resolveSecret(stored.ndaxUserId, BuildConfig.NDAX_USER_ID).isNotBlank() &&
                resolveSecret(stored.ndaxApiKey, BuildConfig.NDAX_API_KEY).isNotBlank() &&
                resolveSecret(stored.ndaxApiSecret, BuildConfig.NDAX_API_SECRET).isNotBlank()
            "dydx" -> {
                val addr = resolveSecret(stored.dydxWalletAddress, BuildConfig.DYDX_WALLET_ADDRESS)
                addr.startsWith("dydx1", ignoreCase = true) && addr.length >= 30
            }
            else -> false
        }

        if (!hasKeys) {
            return@withContext com.example.viewmodel.ExchangeConnectionStatus(
                exchangeId = id,
                state = com.example.viewmodel.ExchangeHealthState.NOT_CONFIGURED,
                latencyMs = 0L,
                detail = if (id == "dydx") "Awaiting public dydx1... wallet address" else "Awaiting encrypted API keys",
                lastCheckedMs = System.currentTimeMillis()
            )
        }

        val started = System.currentTimeMillis()
        val result = testExchangeConnection(id, stored)
        val elapsed = (System.currentTimeMillis() - started).coerceAtLeast(1L)

        result.fold(
            onSuccess = { msg ->
                com.example.viewmodel.ExchangeConnectionStatus(
                    exchangeId = id,
                    state = com.example.viewmodel.ExchangeHealthState.CONNECTED,
                    latencyMs = elapsed,
                    detail = msg,
                    lastCheckedMs = System.currentTimeMillis()
                )
            },
            onFailure = { err ->
                com.example.viewmodel.ExchangeConnectionStatus(
                    exchangeId = id,
                    state = com.example.viewmodel.ExchangeHealthState.ERROR,
                    latencyMs = elapsed,
                    detail = redactCredentialError(err),
                    lastCheckedMs = System.currentTimeMillis()
                )
            }
        )
    }

    private fun testKrakenConnection(stored: EncryptedExchangeCredentials): String {
        val apiKey = resolveSecret(stored.krakenApiKey, BuildConfig.KRAKEN_API_KEY)
        val apiSecret = resolveSecret(stored.krakenApiSecret, BuildConfig.KRAKEN_API_SECRET)
        require(apiKey.isNotBlank() && apiSecret.isNotBlank()) { "Enter Kraken API Key & Secret first." }

        val path = "/0/private/Balance"
        val nonce = nextKrakenNonce()
        val postData = "nonce=$nonce"
        val signature = signKrakenRequest(path, nonce, postData, apiSecret)

        val request = Request.Builder()
            .url("https://api.kraken.com$path")
            .header("API-Key", apiKey)
            .header("API-Sign", signature)
            .header("User-Agent", "LGDigital-Android/${BuildConfig.VERSION_NAME}")
            .post(postData.toRequestBody(formMediaType))
            .build()

        client.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            val json = runCatching { JSONObject(raw) }.getOrNull()
            val errors = json?.optJSONArray("error")
            if (errors != null && errors.length() > 0) {
                throw IllegalStateException("Kraken Pro: ${errors.optString(0)}")
            }
            if (!resp.isSuccessful) {
                throw IllegalStateException("Kraken Pro returned HTTP ${resp.code}")
            }
            val result = json?.optJSONObject("result")
            check(errors != null && result != null) { "Kraken did not return a valid balance response." }
            val assetCount = result.length()
            return "Kraken Pro Verified · $assetCount spot asset balances synced"
        }
    }

    /** Review balances remain in the original quote currency. Never infer buying power from equity. */
    internal suspend fun reviewCash(venue: SpotVenue, c: EncryptedExchangeCredentials): Map<String,java.math.BigDecimal> =
        withContext(Dispatchers.IO) {
            val result = mutableMapOf<String,java.math.BigDecimal>()
            fun add(asset:String, free:java.math.BigDecimal) {
                if (asset !in setOf("CAD","USD")) return
                require(free.signum() >= 0 && result.put(asset,free)==null)
            }
            when (venue) {
                SpotVenue.KRAKEN -> {
                    require(c.hasKraken)
                    val port = SpotConnections { v,_ -> v == SpotVenue.KRAKEN }
                        .kraken(c.krakenApiKey,c.krakenApiSecret) { nextKrakenNonce() }
                    port.funds().available.forEach { (asset,free) -> add(asset,free) }
                }
                SpotVenue.NDAX -> {
                    require(c.hasNdax)
                    for (row in readNdaxPositions(c.ndaxUserId,c.ndaxApiKey,c.ndaxApiSecret)) {
                        add(row.symbol,row.amount.toBigDecimal()-row.hold.toBigDecimal())
                    }
                }
                SpotVenue.COINBASE -> {
                    require(c.hasCoinbase)
                    val seen = mutableSetOf<String>()
                    var cursor:String? = null
                    var portfolio:String? = null
                    do {
                        val page = coinbaseAccountPage(c.coinbaseApiKey,c.coinbaseApiSecret,250,cursor)
                        for (row in page.accounts.rows()) {
                            val currency = row.getString("currency")
                            if (currency !in setOf("CAD","USD") || !row.optBoolean("active",false) ||
                                !row.optBoolean("ready",false)) continue
                            val id = row.getString("retail_portfolio_id")
                            require(id.isNotBlank() && (portfolio == null || portfolio==id))
                            portfolio = id
                            val balance = row.getJSONObject("available_balance")
                            require(balance.getString("currency")==currency)
                            add(currency,balance.money("value"))
                        }
                        cursor = page.nextCursor
                        if (cursor != null) check(seen.size<19 && seen.add(cursor))
                    } while (cursor!=null)
                }
            }
            result.toMap()
        }

    private fun testCoinbaseConnection(stored: EncryptedExchangeCredentials): String {
        val apiKey = resolveSecret(stored.coinbaseApiKey, BuildConfig.COINBASE_API_KEY)
        val apiSecret = resolveSecret(stored.coinbaseApiSecret, BuildConfig.COINBASE_API_SECRET, allowPemNewlines = true)
        require(apiKey.isNotBlank() && apiSecret.isNotBlank()) {
            "Enter the Coinbase API Key Name and ECDSA private key first."
        }
        coinbaseAccountPage(apiKey, apiSecret, limit = 25)
        return "Coinbase balance access verified · no order placed"
    }

    private data class CoinbaseAccountPage(val accounts: JSONArray, val nextCursor: String?)

    private fun coinbaseAccountPage(
        apiKey: String,
        secret: String,
        limit: Int,
        cursor: String? = null
    ): CoinbaseAccountPage {
        val path = CoinbaseCdpJwt.ACCOUNT_PATH
        val url = "https://api.coinbase.com$path".toHttpUrl().newBuilder()
            .addQueryParameter("limit", limit.toString())
            .apply { cursor?.let { addQueryParameter("cursor", it) } }
            .build()
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "LGDigital-Android/${BuildConfig.VERSION_NAME}")
            .header("Accept", "application/json")
            .get()

        when {
            secret.startsWith("eyJ") -> request.header("Authorization", "Bearer ${CoinbaseCdpJwt.readExistingBearer(secret)}")
            CoinbaseCdpJwt.needsCdpEcdsa(apiKey, secret) ->
                request.header("Authorization", "Bearer ${CoinbaseCdpJwt.accountToken(apiKey, secret)}")
            else -> {
                // Preserve older imports; modern Coinbase App keys use the request-bound JWT above.
                val ts = (System.currentTimeMillis() / 1000L).toString()
                request.header("CB-ACCESS-KEY", apiKey)
                    .header("CB-ACCESS-SIGN", hmacSha256Hex(ts + "GET" + path, secret))
                    .header("CB-ACCESS-TIMESTAMP", ts)
            }
        }

        try {
            (coinbaseCalls ?: client).newCall(request.build()).execute().use { resp ->
                when (resp.code) {
                    401, 403 -> error("Coinbase denied account access. Check ECDSA key, View permission, portfolio and IP allowlist.")
                    429 -> error("Coinbase is rate-limiting account reads. Wait before retrying.")
                }
                check(resp.isSuccessful) { "Coinbase account read returned HTTP ${resp.code}." }
                val json = runCatching { JSONObject(resp.body?.string().orEmpty()) }.getOrNull()
                    ?: error("Coinbase did not return a valid brokerage response.")
                val accounts = json.optJSONArray("accounts") ?: error("Coinbase did not return a brokerage account list.")
                val next = if (json.optBoolean("has_next", false)) {
                    json.optString("cursor").takeIf { it.isNotBlank() && it.length <= 8192 }
                        ?: error("Coinbase did not identify the next account page.")
                } else null
                return CoinbaseAccountPage(accounts, next)
            }
        } catch (_: java.io.IOException) {
            error("Could not reach Coinbase to read brokerage accounts. Check your connection.")
        }
    }

    private fun testKuCoinConnection(stored: EncryptedExchangeCredentials): String {
        val apiKey = resolveSecret(stored.kucoinApiKey, BuildConfig.KUCOIN_API_KEY)
        val apiSecret = resolveSecret(stored.kucoinApiSecret, BuildConfig.KUCOIN_API_SECRET)
        val passphrase = resolveSecret(stored.kucoinPassphrase, BuildConfig.KUCOIN_API_PASSPHRASE)
        require(apiKey.isNotBlank() && apiSecret.isNotBlank() && passphrase.isNotBlank()) {
            "Enter KuCoin API Key, Secret & Passphrase first."
        }

        val path = "/api/v1/accounts?type=trade"
        val ts = System.currentTimeMillis().toString()
        val sign = hmacSha256Base64(ts + "GET" + path, apiSecret)
        val passSign = hmacSha256Base64(passphrase, apiSecret)

        val request = Request.Builder()
            .url("https://api.kucoin.com$path")
            .header("KC-API-KEY", apiKey)
            .header("KC-API-SIGN", sign)
            .header("KC-API-TIMESTAMP", ts)
            .header("KC-API-PASSPHRASE", passSign)
            .header("KC-API-KEY-VERSION", "2")
            .get()
            .build()

        client.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            val json = runCatching { JSONObject(raw) }.getOrNull()
            val code = json?.optString("code").orEmpty()
            if (!resp.isSuccessful || code != "200000") {
                throw IllegalStateException("KuCoin auth failed: ${json?.optString("msg") ?: "HTTP ${resp.code}"}")
            }
            val dataArr = json?.optJSONArray("data")
                ?: error("KuCoin did not return a trade account list.")
            val count = dataArr.length()
            return "KuCoin Verified · $count trade accounts active"
        }
    }

    private fun testBitstampConnection(stored: EncryptedExchangeCredentials): String {
        val apiKey = resolveSecret(stored.bitstampApiKey, BuildConfig.BITSTAMP_API_KEY)
        val apiSecret = resolveSecret(stored.bitstampApiSecret, BuildConfig.BITSTAMP_API_SECRET)
        require(apiKey.isNotBlank() && apiSecret.isNotBlank()) { "Enter Bitstamp API Key & Secret first." }

        val path = "/api/v2/account_balances/"
        val xAuth = "BITSTAMP $apiKey"
        val nonce = UUID.randomUUID().toString()
        val ts = System.currentTimeMillis().toString()
        val version = "v2"
        val sigPayload = xAuth + "POST" + "www.bitstamp.net" + path + "" + "" + nonce + ts + version + ""
        val signature = hmacSha256Hex(sigPayload, apiSecret).uppercase(Locale.US)

        val request = Request.Builder()
            .url("https://www.bitstamp.net$path")
            .header("X-Auth", xAuth)
            .header("X-Auth-Signature", signature)
            .header("X-Auth-Nonce", nonce)
            .header("X-Auth-Timestamp", ts)
            .header("X-Auth-Version", version)
            .post("".toRequestBody(null))
            .build()

        client.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val msg = runCatching { JSONObject(raw).optString("reason") }.getOrNull() ?: "HTTP ${resp.code}"
                throw IllegalStateException("Bitstamp auth failed: $msg")
            }
            val arr = runCatching { JSONArray(raw) }.getOrNull()
                ?: error("Bitstamp did not return a balance list.")
            return "Bitstamp Verified · ${arr.length()} currency balances active"
        }
    }

    private fun testBinanceConnection(stored: EncryptedExchangeCredentials): String {
        val apiKey = resolveSecret(stored.binanceApiKey, BuildConfig.BINANCE_API_KEY)
        val apiSecret = resolveSecret(stored.binanceApiSecret, BuildConfig.BINANCE_API_SECRET)
        require(apiKey.isNotBlank() && apiSecret.isNotBlank()) { "Enter Binance API Key & Secret first." }

        val query = "timestamp=${System.currentTimeMillis()}&recvWindow=10000"
        val signature = hmacSha256Hex(query, apiSecret)
        val request = Request.Builder()
            .url("https://api.binance.com/api/v3/account?$query&signature=$signature")
            .header("X-MBX-APIKEY", apiKey)
            .header("User-Agent", "LGDigital-Android/${BuildConfig.VERSION_NAME}")
            .get()
            .build()

        client.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            val json = runCatching { JSONObject(raw) }.getOrNull()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Binance auth failed: ${json?.optString("msg") ?: "HTTP ${resp.code}"}")
            }
            val balances = json?.optJSONArray("balances")
                ?: error("Binance did not return a balance list for this account.")
            var nonZero = 0
            for (i in 0 until balances.length()) {
                val b = balances.optJSONObject(i) ?: continue
                val free = b.optString("free").toDoubleOrNull() ?: 0.0
                val locked = b.optString("locked").toDoubleOrNull() ?: 0.0
                if (free + locked > 0.0) nonZero++
            }
            return "Binance Spot Verified · $nonZero active balances"
        }
    }

    private fun testGeminiConnection(stored: EncryptedExchangeCredentials): String {
        val apiKey = resolveSecret(stored.geminiApiKey, BuildConfig.GEMINI_API_KEY)
        val apiSecret = resolveSecret(stored.geminiApiSecret, BuildConfig.GEMINI_API_SECRET)
        require(apiKey.isNotBlank() && apiSecret.isNotBlank()) { "Enter Gemini API Key & Secret first." }

        val payloadJson = JSONObject()
            .put("request", "/v1/balances")
            .put("nonce", nextKrakenNonce())
            .toString()
        val payloadB64 = Base64.encodeToString(payloadJson.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val signature = hmacSha384Hex(payloadB64, apiSecret)

        val request = Request.Builder()
            .url("https://api.gemini.com/v1/balances")
            .header("Content-Type", "text/plain")
            .header("X-GEMINI-APIKEY", apiKey)
            .header("X-GEMINI-PAYLOAD", payloadB64)
            .header("X-GEMINI-SIGNATURE", signature)
            .header("Cache-Control", "no-cache")
            .post("".toRequestBody(null))
            .build()

        client.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val msg = runCatching { JSONObject(raw).optString("message") }.getOrNull() ?: "HTTP ${resp.code}"
                throw IllegalStateException("Gemini auth failed: $msg")
            }
            val arr = runCatching { JSONArray(raw) }.getOrNull()
                ?: error("Gemini did not return a balance list.")
            return "Gemini Verified · ${arr.length()} currency balances active"
        }
    }

    private fun readNdaxPositions(
        userId: String,
        apiKey: String,
        apiSecret: String
    ): List<NdaxReadOnlyGateway.Position> =
        NdaxReadOnlyGateway(ndaxSocketFactory ?: client, "LGDigital-Android/${BuildConfig.VERSION_NAME}")
            .readPositions(userId, apiKey, apiSecret)

    private fun testNdaxConnection(stored: EncryptedExchangeCredentials): String {
        val positions = readNdaxPositions(
            resolveSecret(stored.ndaxUserId, BuildConfig.NDAX_USER_ID),
            resolveSecret(stored.ndaxApiKey, BuildConfig.NDAX_API_KEY),
            resolveSecret(stored.ndaxApiSecret, BuildConfig.NDAX_API_SECRET)
        )
        return "NDAX Verified · ${positions.size} currency balances active"
    }

    private fun testDydxConnection(stored: EncryptedExchangeCredentials): String {
        val address = resolveSecret(stored.dydxWalletAddress, BuildConfig.DYDX_WALLET_ADDRESS).lowercase(Locale.US)
        val sub = stored.dydxSubaccountNumber.filter { it.isDigit() }.ifBlank { "0" }
        require(address.startsWith("dydx1") && address.length >= 30) {
            "Enter a valid public dYdX v4 address (dydx1...) first."
        }
        val request = Request.Builder()
            .url("https://indexer.dydx.trade/v4/addresses/$address/subaccountNumber/$sub")
            .header("User-Agent", "LGDigital-Android/${BuildConfig.VERSION_NAME}")
            .header("Accept", "application/json")
            .get()
            .build()
        client.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (resp.code == 404) {
                return "dYdX v4 Wallet Linked (Subaccount #$sub) · No on-chain deposits detected yet"
            }
            if (!resp.isSuccessful) {
                throw IllegalStateException("dYdX v4 Indexer HTTP ${resp.code}")
            }
            val subObj = runCatching { JSONObject(raw).optJSONObject("subaccount") }.getOrNull()
                ?: throw IllegalStateException("dYdX v4 returned empty subaccount payload")
            val equity = subObj.optString("equity", "0").toDoubleOrNull() ?: 0.0
            val freeCollat = subObj.optString("freeCollateral", "0").toDoubleOrNull() ?: 0.0
            val openPerps = subObj.optJSONObject("openPerpetualPositions")?.length() ?: 0
            return String.format(
                Locale.US,
                "dYdX v4 Verified · Equity $%.2f · Free $%.2f · %d open perps",
                equity,
                freeCollat,
                openPerps
            )
        }
    }

    /**
     * Fetches real live spot balances & total USD valuation from the selected exchange API.
     * Never returns synthetic or paper balances: when credentials are absent, returns an
     * unconfigured $0.00 snapshot prompting the user to add exchange API keys.
     */
    suspend fun fetchLiveAccountBalance(
        route: LiveExecutionRoute,
        stored: EncryptedExchangeCredentials,
        spotPricesUsd: Map<String, Double>,
        usdToCadRate: Double,
        allowExitOnlyOnMissingCadFx: Boolean = false
    ): Result<LiveAccountSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            require(route.supported)
            when (route) {
                LiveExecutionRoute.KRAKEN_DIRECT -> fetchKrakenLiveBalance(stored, spotPricesUsd, usdToCadRate, allowExitOnlyOnMissingCadFx)
                LiveExecutionRoute.COINBASE_DIRECT -> fetchCoinbaseLiveBalance(stored, spotPricesUsd, usdToCadRate)
                LiveExecutionRoute.KUCOIN_DIRECT -> fetchKuCoinLiveBalance(stored, spotPricesUsd, usdToCadRate)
                LiveExecutionRoute.BITSTAMP_DIRECT -> fetchBitstampLiveBalance(stored, spotPricesUsd, usdToCadRate)
                LiveExecutionRoute.BINANCE_DIRECT -> fetchBinanceLiveBalance(stored, spotPricesUsd, usdToCadRate)
                LiveExecutionRoute.GEMINI_DIRECT -> fetchGeminiLiveBalance(stored, spotPricesUsd, usdToCadRate)
                LiveExecutionRoute.NDAX_DIRECT -> fetchNdaxLiveBalance(stored, spotPricesUsd, usdToCadRate)
                LiveExecutionRoute.DYDX_DIRECT -> fetchDydxLiveBalance(stored, spotPricesUsd)
            }
        }
    }

    private fun normalizeExchangeAsset(rawAsset: String): String {
        val base = rawAsset.trim().uppercase(Locale.US)
            .substringBefore('.')
        return when (base) {
            "ZUSD", "USD" -> "USD"
            "ZCAD", "CAD" -> "CAD"
            "ZEUR", "EUR" -> "EUR"
            "ZGBP", "GBP" -> "GBP"
            "ZJPY", "JPY" -> "JPY"
            "ZAUD", "AUD" -> "AUD"
            "XXBT", "XBT" -> "BTC"
            "XETH" -> "ETH"
            "XXDG", "XDG" -> "DOGE"
            "XXRP" -> "XRP"
            "XLTC" -> "LTC"
            "XXLM" -> "XLM"
            "XREP" -> "REP"
            "XXMR" -> "XMR"
            "XZEC" -> "ZEC"
            "XETC" -> "ETC"
            "XMLN" -> "MLN"
            else -> base
        }
    }

    private fun fetchFallbackSpotPriceUsd(symbol: String): Double {
        val sym = symbol.trim().uppercase(Locale.US)
        if (sym.isBlank()) return 0.0

        // 1. Try Kraken public ticker (handles USD and USDT pairs)
        val krakenPairs = listOf("${sym}USD", "X${sym}ZUSD", "${sym}USDT")
        for (pair in krakenPairs) {
            val krakenPx = runCatching {
                val req = Request.Builder()
                    .url("https://api.kraken.com/0/public/Ticker?pair=$pair")
                    .header("User-Agent", "LGDigital-Android/${BuildConfig.VERSION_NAME}")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use 0.0
                    val root = JSONObject(resp.body?.string().orEmpty())
                    val result = root.optJSONObject("result") ?: return@use 0.0
                    val firstKey = result.keys().takeIf { it.hasNext() }?.next() ?: return@use 0.0
                    val tickerObj = result.optJSONObject(firstKey) ?: return@use 0.0
                    tickerObj.optJSONArray("c")?.optString(0)?.toDoubleOrNull() ?: 0.0
                }
            }.getOrDefault(0.0)
            if (krakenPx > 0.0) return krakenPx
        }

        // 2. Fallback to Coinbase public spot price
        val cbPx = runCatching {
            val req = Request.Builder()
                .url("https://api.coinbase.com/v2/prices/$sym-USD/spot")
                .header("User-Agent", "LGDigital-Android/${BuildConfig.VERSION_NAME}")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use 0.0
                val root = JSONObject(resp.body?.string().orEmpty())
                root.optJSONObject("data")?.optString("amount")?.toDoubleOrNull() ?: 0.0
            }
        }.getOrDefault(0.0)
        if (cbPx > 0.0) return cbPx

        // 3. Fallback to Binance public ticker
        return runCatching {
            val req = Request.Builder()
                .url("https://api.binance.com/api/v3/ticker/price?symbol=${sym}USDT")
                .header("User-Agent", "LGDigital-Android/${BuildConfig.VERSION_NAME}")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use 0.0
                val root = JSONObject(resp.body?.string().orEmpty())
                root.optString("price").toDoubleOrNull() ?: 0.0
            }
        }.getOrDefault(0.0)
    }

    internal fun buildLiveSnapshotFromBalances(
        route: LiveExecutionRoute,
        availableByAsset: Map<String, Double>,
        totalByAsset: Map<String, Double>,
        spotPricesUsd: Map<String, Double>,
        usdToCadRate: Double,
        authoritativeEquityUsd: Double? = null,
        allowExitOnlyOnMissingCadFx: Boolean = false
    ): LiveAccountSnapshot {
        val stableSymbols = setOf("USD", "USDT", "USDC", "PYUSD", "DAI", "TUSD", "USDG", "USDD", "RLUSD")
        val fiatFxToUsd = mapOf(
            "USD" to 1.0,
            "CAD" to ExecutionChecks.quoteDivisor("CAD", usdToCadRate)?.let { 1.0 / it },
            "EUR" to 1.08,
            "GBP" to 1.27,
            "AUD" to 0.65,
            "JPY" to 0.0065
        )

        val resolvedPrices = spotPricesUsd.entries
            .filter { it.value > 0.0 }
            .associate { it.key.uppercase(Locale.US) to it.value }
            .toMutableMap()

        val allAssets = (availableByAsset.keys + totalByAsset.keys).toSet()
        // Auto-fetch real-time USD prices for ANY held crypto coin missing from spotPricesUsd
        // so buying a newly scanned coin never causes a fake $0 holding valuation / Drawdown Lock.
        val missingCryptoAssets = allAssets.filter { asset ->
            val availQty = availableByAsset[asset] ?: 0.0
            val totalQty = (totalByAsset[asset] ?: availQty).coerceAtLeast(availQty)
            totalQty > 1e-9 &&
                asset !in stableSymbols &&
                asset !in fiatFxToUsd &&
                (resolvedPrices[asset.uppercase(Locale.US)] ?: 0.0) <= 0.0
        }
        missingCryptoAssets.take(15).forEach { sym ->
            val fetchedPx = fetchFallbackSpotPriceUsd(sym)
            if (fetchedPx > 0.0) {
                resolvedPrices[sym.uppercase(Locale.US)] = fetchedPx
            }
        }

        var availableCashUsd = 0.0
        var totalCashUsd = 0.0
        val holdings = mutableListOf<LiveAssetHolding>()
        var hasUnpricedHolding = false
        var exitOnly = false

        for (asset in allAssets) {
            val availQty = availableByAsset[asset] ?: 0.0
            val totalQty = (totalByAsset[asset] ?: availQty).coerceAtLeast(availQty)
            if (totalQty <= 1e-9 && availQty <= 1e-9) continue

            when {
                asset in stableSymbols -> {
                    availableCashUsd += availQty
                    totalCashUsd += totalQty
                }
                asset in fiatFxToUsd -> {
                    val rate = fiatFxToUsd[asset]
                    if (rate == null && asset == "CAD" &&
                        route == LiveExecutionRoute.KRAKEN_DIRECT && allowExitOnlyOnMissingCadFx) {
                        // Preserve confirmed asset quantities, not an invented CAD conversion.
                        exitOnly = true
                        continue
                    }
                    checkNotNull(rate) { "Refresh FX before valuing the $asset balance." }
                    availableCashUsd += availQty * rate
                    totalCashUsd += totalQty * rate
                }
                else -> {
                    val px = resolvedPrices[asset] ?: resolvedPrices[asset.uppercase(Locale.US)] ?: 0.0
                    if (px <= 0.0) hasUnpricedHolding = true
                    val valueUsd = totalQty * px
                    holdings.add(
                        LiveAssetHolding(
                            symbol = asset,
                            quantity = totalQty,
                            priceUsd = px,
                            valueUsd = valueUsd
                        )
                    )
                }
            }
        }

        val sortedHoldings = holdings.sortedByDescending { it.valueUsd }
        val computedHoldingsValueUsd = sortedHoldings.sumOf { it.valueUsd }
        val computedEquityUsd = totalCashUsd + computedHoldingsValueUsd
        val safeAuthEq = authoritativeEquityUsd?.takeIf { it.isFinite() && it > 0.0 }
        val totalEquityUsd = when {
            safeAuthEq != null && (hasUnpricedHolding || safeAuthEq > computedEquityUsd * 1.01) -> safeAuthEq
            else -> computedEquityUsd
        }
        val effectiveHoldingsValueUsd = (totalEquityUsd - totalCashUsd).coerceAtLeast(computedHoldingsValueUsd)

        return LiveAccountSnapshot(
            route = route,
            totalEquityUsd = if (exitOnly) 0.0 else totalEquityUsd,
            availableCashUsd = if (exitOnly) 0.0 else availableCashUsd,
            holdingsValueUsd = if (exitOnly) computedHoldingsValueUsd else effectiveHoldingsValueUsd,
            holdings = sortedHoldings,
            syncedAtMs = System.currentTimeMillis(),
            isConfigured = true,
            isSynced = true,
            statusMessage = if (exitOnly) "Exit-only: CAD exchange rate unavailable. New buys paused."
                else "Synced live from ${route.shortBadge} (${sortedHoldings.size} spot assets)",
            exitOnly = exitOnly
        )
    }

    private fun fetchKrakenLiveBalance(
        stored: EncryptedExchangeCredentials,
        spotPricesUsd: Map<String, Double>,
        usdToCadRate: Double,
        allowExitOnlyOnMissingCadFx: Boolean
    ): LiveAccountSnapshot {
        val apiKey = resolveSecret(stored.krakenApiKey, BuildConfig.KRAKEN_API_KEY)
        val apiSecret = resolveSecret(stored.krakenApiSecret, BuildConfig.KRAKEN_API_SECRET)
        if (apiKey.isBlank() || apiSecret.isBlank()) {
            return LiveAccountSnapshot(
                route = LiveExecutionRoute.KRAKEN_DIRECT,
                isConfigured = false,
                isSynced = false,
                statusMessage = "Connect Kraken Pro API keys to load live balance"
            )
        }

        val path = "/0/private/Balance"
        val nonce = nextKrakenNonce()
        val postData = "nonce=$nonce"
        val signature = signKrakenRequest(path, nonce, postData, apiSecret)

        val request = Request.Builder()
            .url("https://api.kraken.com$path")
            .header("API-Key", apiKey)
            .header("API-Sign", signature)
            .header("User-Agent", "LGDigital-Android/${BuildConfig.VERSION_NAME}")
            .post(postData.toRequestBody(formMediaType))
            .build()

        client.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            val json = runCatching { JSONObject(raw) }.getOrNull()
            val errors = json?.optJSONArray("error")
            if (errors != null && errors.length() > 0) {
                throw IllegalStateException("Kraken Pro: ${errors.optString(0)}")
            }
            if (!resp.isSuccessful) {
                throw IllegalStateException("Kraken Pro balance HTTP ${resp.code}")
            }
            val result = json?.optJSONObject("result") ?: JSONObject()
            val balances = mutableMapOf<String, Double>()
            val keys = result.keys()
            while (keys.hasNext()) {
                val rawKey = keys.next()
                val qty = result.optString(rawKey).toDoubleOrNull() ?: 0.0
                if (qty > 0.0) {
                    val norm = normalizeExchangeAsset(rawKey)
                    balances[norm] = (balances[norm] ?: 0.0) + qty
                }
            }
            // Query Kraken's official TradeBalance (eb = combined equivalent USD equity)
            // so newly purchased or obscure coins can never under-report total account equity.
            val krakenEquivalentUsd = runCatching {
                val tbPath = "/0/private/TradeBalance"
                val tbNonce = nextKrakenNonce()
                val tbPost = "nonce=$tbNonce&asset=ZUSD"
                val tbSig = signKrakenRequest(tbPath, tbNonce, tbPost, apiSecret)
                val tbReq = Request.Builder()
                    .url("https://api.kraken.com$tbPath")
                    .header("API-Key", apiKey)
                    .header("API-Sign", tbSig)
                    .header("User-Agent", "LGDigital-Android/${BuildConfig.VERSION_NAME}")
                    .post(tbPost.toRequestBody(formMediaType))
                    .build()
                client.newCall(tbReq).execute().use { tbResp ->
                    if (!tbResp.isSuccessful) return@use null
                    val tbJson = JSONObject(tbResp.body?.string().orEmpty())
                    tbJson.optJSONObject("result")?.optString("eb")?.toDoubleOrNull()?.takeIf { it > 0.0 }
                }
            }.getOrNull()

            return buildLiveSnapshotFromBalances(
                route = LiveExecutionRoute.KRAKEN_DIRECT,
                availableByAsset = balances,
                totalByAsset = balances,
                spotPricesUsd = spotPricesUsd,
                usdToCadRate = usdToCadRate,
                authoritativeEquityUsd = krakenEquivalentUsd,
                allowExitOnlyOnMissingCadFx = allowExitOnlyOnMissingCadFx
            )
        }
    }

    private fun fetchCoinbaseLiveBalance(
        stored: EncryptedExchangeCredentials,
        spotPricesUsd: Map<String, Double>,
        usdToCadRate: Double
    ): LiveAccountSnapshot {
        val apiKey = resolveSecret(stored.coinbaseApiKey, BuildConfig.COINBASE_API_KEY)
        val apiSecret = resolveSecret(stored.coinbaseApiSecret, BuildConfig.COINBASE_API_SECRET, allowPemNewlines = true)
        if (apiKey.isBlank() || apiSecret.isBlank()) {
            return LiveAccountSnapshot(
                route = LiveExecutionRoute.COINBASE_DIRECT,
                isConfigured = false,
                isSynced = false,
                statusMessage = "Connect Coinbase API keys to load live balance"
            )
        }

        val availMap = mutableMapOf<String, Double>()
        val totalMap = mutableMapOf<String, Double>()
        val seenCursors = mutableSetOf<String>()
        val seenAccounts = mutableSetOf<String>()
        var cursor: String? = null
        do {
            val page = coinbaseAccountPage(apiKey, apiSecret, limit = 250, cursor = cursor)
            for (i in 0 until page.accounts.length()) {
                val account = page.accounts.optJSONObject(i) ?: error("Coinbase returned an invalid account row.")
                account.optString("uuid").takeIf(String::isNotBlank)?.let {
                    check(seenAccounts.add(it)) { "Coinbase returned a duplicate account row." }
                }
                val currency = normalizeExchangeAsset(account.optString("currency"))
                val available = account.optJSONObject("available_balance")?.optString("value")?.toDoubleOrNull()
                val hold = if (account.isNull("hold")) 0.0
                    else account.optJSONObject("hold")?.optString("value")?.toDoubleOrNull()
                check(currency.isNotBlank() && available != null && available.isFinite() && available >= 0 &&
                    hold != null && hold.isFinite() && hold >= 0) { "Coinbase returned an invalid brokerage balance." }
                if (available > 0.0 || hold > 0.0) {
                    availMap[currency] = (availMap[currency] ?: 0.0) + available
                    totalMap[currency] = (totalMap[currency] ?: 0.0) + available + hold
                }
            }
            cursor = page.nextCursor
            if (cursor != null) {
                check(seenCursors.size < 19 && seenCursors.add(cursor)) {
                    "Could not read all Coinbase account pages; no partial balance was published."
                }
            }
        } while (cursor != null)
        return buildLiveSnapshotFromBalances(
            route = LiveExecutionRoute.COINBASE_DIRECT,
            availableByAsset = availMap,
            totalByAsset = totalMap,
            spotPricesUsd = spotPricesUsd,
            usdToCadRate = usdToCadRate
        )
    }

    private fun fetchKuCoinLiveBalance(
        stored: EncryptedExchangeCredentials,
        spotPricesUsd: Map<String, Double>,
        usdToCadRate: Double
    ): LiveAccountSnapshot {
        val apiKey = resolveSecret(stored.kucoinApiKey, BuildConfig.KUCOIN_API_KEY)
        val apiSecret = resolveSecret(stored.kucoinApiSecret, BuildConfig.KUCOIN_API_SECRET)
        val passphrase = resolveSecret(stored.kucoinPassphrase, BuildConfig.KUCOIN_API_PASSPHRASE)
        if (apiKey.isBlank() || apiSecret.isBlank() || passphrase.isBlank()) {
            return LiveAccountSnapshot(
                route = LiveExecutionRoute.KUCOIN_DIRECT,
                isConfigured = false,
                isSynced = false,
                statusMessage = "Connect KuCoin API keys to load live balance"
            )
        }

        val path = "/api/v1/accounts?type=trade"
        val ts = System.currentTimeMillis().toString()
        val sign = hmacSha256Base64(ts + "GET" + path, apiSecret)
        val passSign = hmacSha256Base64(passphrase, apiSecret)

        val request = Request.Builder()
            .url("https://api.kucoin.com$path")
            .header("KC-API-KEY", apiKey)
            .header("KC-API-SIGN", sign)
            .header("KC-API-TIMESTAMP", ts)
            .header("KC-API-PASSPHRASE", passSign)
            .header("KC-API-KEY-VERSION", "2")
            .get()
            .build()

        client.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            val json = runCatching { JSONObject(raw) }.getOrNull()
            val code = json?.optString("code").orEmpty()
            if (!resp.isSuccessful || (code.isNotBlank() && code != "200000")) {
                throw IllegalStateException("KuCoin balance error: ${json?.optString("msg") ?: "HTTP ${resp.code}"}")
            }
            val dataArr = json?.optJSONArray("data") ?: JSONArray()
            val availMap = mutableMapOf<String, Double>()
            val totalMap = mutableMapOf<String, Double>()
            for (i in 0 until dataArr.length()) {
                val item = dataArr.optJSONObject(i) ?: continue
                val currency = normalizeExchangeAsset(item.optString("currency"))
                if (currency.isBlank()) continue
                val avail = item.optString("available").toDoubleOrNull() ?: 0.0
                val total = item.optString("balance").toDoubleOrNull() ?: avail
                if (avail > 0.0 || total > 0.0) {
                    availMap[currency] = (availMap[currency] ?: 0.0) + avail
                    totalMap[currency] = (totalMap[currency] ?: 0.0) + total
                }
            }
            return buildLiveSnapshotFromBalances(
                route = LiveExecutionRoute.KUCOIN_DIRECT,
                availableByAsset = availMap,
                totalByAsset = totalMap,
                spotPricesUsd = spotPricesUsd,
                usdToCadRate = usdToCadRate
            )
        }
    }

    private fun fetchBitstampLiveBalance(
        stored: EncryptedExchangeCredentials,
        spotPricesUsd: Map<String, Double>,
        usdToCadRate: Double
    ): LiveAccountSnapshot {
        val apiKey = resolveSecret(stored.bitstampApiKey, BuildConfig.BITSTAMP_API_KEY)
        val apiSecret = resolveSecret(stored.bitstampApiSecret, BuildConfig.BITSTAMP_API_SECRET)
        if (apiKey.isBlank() || apiSecret.isBlank()) {
            return LiveAccountSnapshot(
                route = LiveExecutionRoute.BITSTAMP_DIRECT,
                isConfigured = false,
                isSynced = false,
                statusMessage = "Connect Bitstamp API keys to load live balance"
            )
        }

        val path = "/api/v2/account_balances/"
        val xAuth = "BITSTAMP $apiKey"
        val nonce = UUID.randomUUID().toString()
        val ts = System.currentTimeMillis().toString()
        val version = "v2"
        val sigPayload = xAuth + "POST" + "www.bitstamp.net" + path + "" + "" + nonce + ts + version + ""
        val signature = hmacSha256Hex(sigPayload, apiSecret).uppercase(Locale.US)

        val request = Request.Builder()
            .url("https://www.bitstamp.net$path")
            .header("X-Auth", xAuth)
            .header("X-Auth-Signature", signature)
            .header("X-Auth-Nonce", nonce)
            .header("X-Auth-Timestamp", ts)
            .header("X-Auth-Version", version)
            .post("".toRequestBody(null))
            .build()

        client.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val msg = runCatching { JSONObject(raw).optString("reason") }.getOrNull() ?: "HTTP ${resp.code}"
                throw IllegalStateException("Bitstamp balance error: $msg")
            }
            val arr = runCatching { JSONArray(raw) }.getOrNull() ?: JSONArray()
            val availMap = mutableMapOf<String, Double>()
            val totalMap = mutableMapOf<String, Double>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val currency = normalizeExchangeAsset(item.optString("currency"))
                if (currency.isBlank()) continue
                val avail = item.optString("available").toDoubleOrNull() ?: 0.0
                val total = item.optString("total").toDoubleOrNull() ?: avail
                if (avail > 0.0 || total > 0.0) {
                    availMap[currency] = (availMap[currency] ?: 0.0) + avail
                    totalMap[currency] = (totalMap[currency] ?: 0.0) + total
                }
            }
            return buildLiveSnapshotFromBalances(
                route = LiveExecutionRoute.BITSTAMP_DIRECT,
                availableByAsset = availMap,
                totalByAsset = totalMap,
                spotPricesUsd = spotPricesUsd,
                usdToCadRate = usdToCadRate
            )
        }
    }

    private fun fetchBinanceLiveBalance(
        stored: EncryptedExchangeCredentials,
        spotPricesUsd: Map<String, Double>,
        usdToCadRate: Double
    ): LiveAccountSnapshot {
        val apiKey = resolveSecret(stored.binanceApiKey, BuildConfig.BINANCE_API_KEY)
        val apiSecret = resolveSecret(stored.binanceApiSecret, BuildConfig.BINANCE_API_SECRET)
        if (apiKey.isBlank() || apiSecret.isBlank()) {
            return LiveAccountSnapshot(
                route = LiveExecutionRoute.BINANCE_DIRECT,
                isConfigured = false,
                statusMessage = "Connect Binance Spot API keys to sync live balance."
            )
        }
        val query = "timestamp=${System.currentTimeMillis()}&recvWindow=10000"
        val signature = hmacSha256Hex(query, apiSecret)
        val request = Request.Builder()
            .url("https://api.binance.com/api/v3/account?$query&signature=$signature")
            .header("X-MBX-APIKEY", apiKey)
            .header("User-Agent", "LGDigital-Android/${BuildConfig.VERSION_NAME}")
            .get()
            .build()

        client.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            val json = runCatching { JSONObject(raw) }.getOrNull()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Binance balance error: ${json?.optString("msg") ?: "HTTP ${resp.code}"}")
            }
            val arr = json?.optJSONArray("balances") ?: JSONArray()
            val availMap = mutableMapOf<String, Double>()
            val totalMap = mutableMapOf<String, Double>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val asset = normalizeExchangeAsset(item.optString("asset"))
                if (asset.isBlank()) continue
                val free = item.optString("free").toDoubleOrNull() ?: 0.0
                val locked = item.optString("locked").toDoubleOrNull() ?: 0.0
                val total = free + locked
                if (total > 0.0) {
                    availMap[asset] = (availMap[asset] ?: 0.0) + free
                    totalMap[asset] = (totalMap[asset] ?: 0.0) + total
                }
            }
            return buildLiveSnapshotFromBalances(
                route = LiveExecutionRoute.BINANCE_DIRECT,
                availableByAsset = availMap,
                totalByAsset = totalMap,
                spotPricesUsd = spotPricesUsd,
                usdToCadRate = usdToCadRate
            )
        }
    }

    private fun fetchGeminiLiveBalance(
        stored: EncryptedExchangeCredentials,
        spotPricesUsd: Map<String, Double>,
        usdToCadRate: Double
    ): LiveAccountSnapshot {
        val apiKey = resolveSecret(stored.geminiApiKey, BuildConfig.GEMINI_API_KEY)
        val apiSecret = resolveSecret(stored.geminiApiSecret, BuildConfig.GEMINI_API_SECRET)
        if (apiKey.isBlank() || apiSecret.isBlank()) {
            return LiveAccountSnapshot(
                route = LiveExecutionRoute.GEMINI_DIRECT,
                isConfigured = false,
                statusMessage = "Connect Gemini API keys to sync live balance."
            )
        }
        val payloadJson = JSONObject()
            .put("request", "/v1/balances")
            .put("nonce", nextKrakenNonce())
            .toString()
        val payloadB64 = Base64.encodeToString(payloadJson.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val signature = hmacSha384Hex(payloadB64, apiSecret)

        val request = Request.Builder()
            .url("https://api.gemini.com/v1/balances")
            .header("Content-Type", "text/plain")
            .header("X-GEMINI-APIKEY", apiKey)
            .header("X-GEMINI-PAYLOAD", payloadB64)
            .header("X-GEMINI-SIGNATURE", signature)
            .header("Cache-Control", "no-cache")
            .post("".toRequestBody(null))
            .build()

        client.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val msg = runCatching { JSONObject(raw).optString("message") }.getOrNull() ?: "HTTP ${resp.code}"
                throw IllegalStateException("Gemini balance error: $msg")
            }
            val arr = runCatching { JSONArray(raw) }.getOrNull() ?: JSONArray()
            val availMap = mutableMapOf<String, Double>()
            val totalMap = mutableMapOf<String, Double>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val asset = normalizeExchangeAsset(item.optString("currency"))
                if (asset.isBlank()) continue
                val avail = item.optString("available").toDoubleOrNull() ?: 0.0
                val total = item.optString("amount").toDoubleOrNull() ?: avail
                if (avail > 0.0 || total > 0.0) {
                    availMap[asset] = (availMap[asset] ?: 0.0) + avail
                    totalMap[asset] = (totalMap[asset] ?: 0.0) + total
                }
            }
            return buildLiveSnapshotFromBalances(
                route = LiveExecutionRoute.GEMINI_DIRECT,
                availableByAsset = availMap,
                totalByAsset = totalMap,
                spotPricesUsd = spotPricesUsd,
                usdToCadRate = usdToCadRate
            )
        }
    }

    private fun fetchNdaxLiveBalance(
        stored: EncryptedExchangeCredentials,
        spotPricesUsd: Map<String, Double>,
        usdToCadRate: Double
    ): LiveAccountSnapshot {
        val userId = resolveSecret(stored.ndaxUserId, BuildConfig.NDAX_USER_ID)
        val apiKey = resolveSecret(stored.ndaxApiKey, BuildConfig.NDAX_API_KEY)
        val apiSecret = resolveSecret(stored.ndaxApiSecret, BuildConfig.NDAX_API_SECRET)
        if (userId.isBlank() || apiKey.isBlank() || apiSecret.isBlank()) {
            return LiveAccountSnapshot(
                route = LiveExecutionRoute.NDAX_DIRECT,
                isConfigured = false,
                statusMessage = "Connect NDAX User ID, API Key & Secret to sync live CAD/crypto balance."
            )
        }
        val positions = readNdaxPositions(userId, apiKey, apiSecret)
        val availMap = mutableMapOf<String, Double>()
        val totalMap = mutableMapOf<String, Double>()
        for ((symbol, amount, hold) in positions) {
            val asset = normalizeExchangeAsset(symbol)
            if (asset.isBlank() || amount <= 0.0) continue
            val avail = (amount - hold).coerceAtLeast(0.0)
            availMap[asset] = (availMap[asset] ?: 0.0) + avail
            totalMap[asset] = (totalMap[asset] ?: 0.0) + amount
        }
        return buildLiveSnapshotFromBalances(
            route = LiveExecutionRoute.NDAX_DIRECT,
            availableByAsset = availMap,
            totalByAsset = totalMap,
            spotPricesUsd = spotPricesUsd,
            usdToCadRate = usdToCadRate
        )
    }

    private fun fetchDydxLiveBalance(
        stored: EncryptedExchangeCredentials,
        spotPricesUsd: Map<String, Double>
    ): LiveAccountSnapshot {
        val address = resolveSecret(stored.dydxWalletAddress, BuildConfig.DYDX_WALLET_ADDRESS).lowercase(Locale.US)
        val sub = stored.dydxSubaccountNumber.filter { it.isDigit() }.ifBlank { "0" }
        if (!address.startsWith("dydx1") || address.length < 30) {
            return LiveAccountSnapshot(
                route = LiveExecutionRoute.DYDX_DIRECT,
                isConfigured = false,
                statusMessage = "Add your public dydx1... address in Exchange Configuration to sync on-chain equity."
            )
        }
        val request = Request.Builder()
            .url("https://indexer.dydx.trade/v4/addresses/$address/subaccountNumber/$sub")
            .header("User-Agent", "LGDigital-Android/${BuildConfig.VERSION_NAME}")
            .header("Accept", "application/json")
            .get()
            .build()

        client.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (resp.code == 404) {
                return LiveAccountSnapshot(
                    route = LiveExecutionRoute.DYDX_DIRECT,
                    totalEquityUsd = 0.0,
                    availableCashUsd = 0.0,
                    holdingsValueUsd = 0.0,
                    holdings = emptyList(),
                    syncedAtMs = System.currentTimeMillis(),
                    isConfigured = true,
                    isSynced = true,
                    statusMessage = "dYdX v4 Subaccount #$sub linked · $0.00 collateral on-chain"
                )
            }
            if (!resp.isSuccessful) {
                throw IllegalStateException("dYdX v4 Indexer HTTP ${resp.code}")
            }
            val subObj = JSONObject(raw).optJSONObject("subaccount")
                ?: throw IllegalStateException("dYdX v4 returned empty subaccount data")
            val equityUsd = subObj.optString("equity", "0").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val freeCollatUsd = subObj.optString("freeCollateral", "0").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val openPerps = subObj.optJSONObject("openPerpetualPositions")
            val holdings = mutableListOf<LiveAssetHolding>()
            if (openPerps != null) {
                val keys = openPerps.keys()
                while (keys.hasNext()) {
                    val marketKey = keys.next()
                    val pos = openPerps.optJSONObject(marketKey) ?: continue
                    val size = kotlin.math.abs(pos.optString("size", "0").toDoubleOrNull() ?: 0.0)
                    if (size <= 0.0) continue
                    val base = pos.optString("market", marketKey).substringBefore("-").uppercase(Locale.US)
                    val entryPx = pos.optString("entryPrice", "0").toDoubleOrNull() ?: 0.0
                    val markPx = spotPricesUsd[base]?.takeIf { it > 0.0 } ?: entryPx
                    holdings.add(
                        LiveAssetHolding(
                            symbol = base,
                            quantity = size,
                            priceUsd = markPx,
                            valueUsd = size * markPx
                        )
                    )
                }
            }
            val sortedHoldings = holdings.sortedByDescending { it.valueUsd }
            val perpNotional = sortedHoldings.sumOf { it.valueUsd }
            return LiveAccountSnapshot(
                route = LiveExecutionRoute.DYDX_DIRECT,
                totalEquityUsd = equityUsd,
                availableCashUsd = freeCollatUsd,
                holdingsValueUsd = perpNotional,
                holdings = sortedHoldings,
                syncedAtMs = System.currentTimeMillis(),
                isConfigured = true,
                isSynced = true,
                statusMessage = "Synced on-chain from dYdX v4 (Subaccount #$sub · ${sortedHoldings.size} open perps · Read-Only)"
            )
        }
    }

    /**
     * Executes a REAL live spot order directly against the selected exchange API.
     * Never fabricates fills — returns genuine order ID or exact API error.
     */
    suspend fun executeLiveOrder(
        route: LiveExecutionRoute,
        connectedExchange: ConnectedExchange,
        symbol: String,
        isBuy: Boolean,
        notionalUsd: Double,
        priceUsd: Double,
        strategyId: String,
        stored: EncryptedExchangeCredentials = EncryptedExchangeCredentials(),
        exactBaseQuantity: Double? = null,
        requiresUsdStop: Boolean = false
    ): Result<LiveOrderReceipt> = withContext(Dispatchers.IO) {
        runCatching {
            ReviewTrading.requireEnabled()
            require(route.supported)
            check(route.supported) {
                "Unsupported exchange route. Direct live execution supports Kraken Pro, Coinbase Advanced, and NDAX Canada."
            }
            val cleanSymbol = symbol.trim().uppercase(Locale.US)
            require(cleanSymbol.matches(Regex("[A-Z0-9]{2,10}"))) { "Invalid asset symbol." }
            require(notionalUsd.isFinite() && notionalUsd >= 10.0) { "Minimum live order size is $10.00." }
            require(priceUsd.isFinite() && priceUsd > 0.0) { "Live market price unavailable for $cleanSymbol." }

            when (route) {
                LiveExecutionRoute.KRAKEN_DIRECT -> placeKrakenSpotOrder(
                    requiresUsdStop = requiresUsdStop,
                    symbol = cleanSymbol,
                    isBuy = isBuy,
                    notionalUsd = notionalUsd,
                    priceUsd = priceUsd,
                    stored = stored,
                    exactBaseQuantity = exactBaseQuantity
                )
                LiveExecutionRoute.COINBASE_DIRECT -> placeCoinbaseMarketOrder(
                    symbol = cleanSymbol,
                    isBuy = isBuy,
                    notionalUsd = notionalUsd,
                    priceUsd = priceUsd,
                    stored = stored,
                    exactBaseQuantity = exactBaseQuantity
                )
                LiveExecutionRoute.KUCOIN_DIRECT -> placeKuCoinMarketOrder(
                    symbol = cleanSymbol,
                    isBuy = isBuy,
                    notionalUsd = notionalUsd,
                    priceUsd = priceUsd,
                    stored = stored,
                    exactBaseQuantity = exactBaseQuantity
                )
                LiveExecutionRoute.BITSTAMP_DIRECT -> placeBitstampMarketOrder(
                    symbol = cleanSymbol,
                    isBuy = isBuy,
                    notionalUsd = notionalUsd,
                    priceUsd = priceUsd,
                    stored = stored,
                    exactBaseQuantity = exactBaseQuantity
                )
                LiveExecutionRoute.BINANCE_DIRECT -> placeBinanceMarketOrder(
                    symbol = cleanSymbol,
                    isBuy = isBuy,
                    notionalUsd = notionalUsd,
                    priceUsd = priceUsd,
                    stored = stored,
                    exactBaseQuantity = exactBaseQuantity
                )
                LiveExecutionRoute.GEMINI_DIRECT -> placeGeminiSpotOrder(
                    symbol = cleanSymbol,
                    isBuy = isBuy,
                    notionalUsd = notionalUsd,
                    priceUsd = priceUsd,
                    stored = stored,
                    exactBaseQuantity = exactBaseQuantity
                )
                LiveExecutionRoute.NDAX_DIRECT -> placeNdaxSpotOrder(
                    symbol = cleanSymbol,
                    isBuy = isBuy,
                    notionalUsd = notionalUsd,
                    priceUsd = priceUsd,
                    stored = stored,
                    exactBaseQuantity = exactBaseQuantity
                )
                LiveExecutionRoute.DYDX_DIRECT -> {
                    throw IllegalStateException(
                        "dYdX v4 is 100% non-custodial: LG Digital never requests seed phrases. Sign & submit $cleanSymbol-USD perpetual orders directly in your wallet at https://dydx.trade/trade/$cleanSymbol-USD (Paper Mode & live portfolio sync run natively in-app)."
                    )
                }
            }
        }
    }

    private fun adaptiveVolumeScale(priceUsd: Double, maxScale: Int): Int = when {
        priceUsd < 0.05 -> minOf(2, maxScale)
        priceUsd < 1.0 -> minOf(4, maxScale)
        priceUsd < 100.0 -> minOf(6, maxScale)
        else -> maxScale
    }

    private fun baseVolume(
        notionalUsd: Double,
        priceUsd: Double,
        scale: Int,
        exactBaseQuantity: Double? = null
    ): String {
        val rawQty = if (exactBaseQuantity != null && exactBaseQuantity.isFinite() && exactBaseQuantity > 0.0) {
            exactBaseQuantity
        } else {
            notionalUsd / priceUsd
        }
        val effectiveScale = adaptiveVolumeScale(priceUsd, scale)
        val formatted = java.math.BigDecimal.valueOf(rawQty)
            .setScale(effectiveScale, java.math.RoundingMode.DOWN)
            .stripTrailingZeros()
            .toPlainString()
        require(formatted.toDoubleOrNull()?.let { it > 0.0 } == true) {
            "Computed order volume is zero for $notionalUsd USD @ $priceUsd."
        }
        return formatted
    }

    private fun accountTag(key: String) = java.security.MessageDigest.getInstance("SHA-256")
        .digest(key.toByteArray()).joinToString("") { "%02x".format(it) }

    fun restrictedBuy(stored: EncryptedExchangeCredentials, symbol: String) =
        KrakenBuyGuard.restricted(accountTag(resolveSecret(stored.krakenApiKey, BuildConfig.KRAKEN_API_KEY)),
            symbol, System.currentTimeMillis())

    suspend fun auditKrakenOrders(stored: EncryptedExchangeCredentials, ids: Set<String>, skipped: Int): String =
        withContext(Dispatchers.IO) {
            val key = resolveSecret(stored.krakenApiKey, BuildConfig.KRAKEN_API_KEY)
            val secret = resolveSecret(stored.krakenApiSecret, BuildConfig.KRAKEN_API_SECRET)
            if (key.isBlank() || secret.isBlank()) return@withContext "Connect Kraken to check orders."
            if (ids.isEmpty()) return@withContext "No saved Kraken Autopilot order IDs. P&L unavailable."
            val rows = mutableListOf<com.example.domain.engine.AuditOrder>()
            val path = "/0/private/QueryOrders"
            for ((index, batch) in ids.chunked(50).withIndex()) {
                if (index > 0) kotlinx.coroutines.delay(3500L)
                val nonce = nextKrakenNonce()
                val body = "nonce=$nonce&txid=" + urlEnc(batch.joinToString(","))
                val request = Request.Builder().url("https://api.kraken.com$path")
                    .header("API-Key", key)
                    .header("API-Sign", signKrakenRequest(path, nonce, body, secret))
                    .post(body.toRequestBody(formMediaType)).build()
                client.newCall(request).execute().use { response ->
                    check(response.isSuccessful)
                    val json = JSONObject(response.body?.string().orEmpty())
                    val errors = json.getJSONArray("error")
                    if (errors.length() > 0) {
                        return@withContext if (errors.toString().contains("Permission", true))
                            "Kraken denied order history access. Check open and closed order query permissions."
                        else "Kraken could not verify order history. P&L unavailable."
                    }
                    val orders = json.getJSONObject("result")
                    for (id in batch) {
                        val order = orders.optJSONObject(id) ?: continue
                        val desc = order.getJSONObject("descr")
                        val side = desc.getString("type")
                        val pair = desc.getString("pair")
                        require(side in setOf("buy","sell") && pair.isNotBlank())
                        val qty = order.getString("vol_exec").toBigDecimal()
                        val cost = order.getString("cost").toBigDecimal()
                        val fee = order.getString("fee").toBigDecimal()
                        require(qty.signum() >= 0 && fee.signum() >= 0 && cost.signum() == qty.signum())
                        val time = order.optDouble("closetm", 0.0).takeIf { it > 0 } ?: order.getDouble("opentm")
                        rows += com.example.domain.engine.AuditOrder(id, pair, side, order.getString("status"),
                            (time * 1000000).toLong(), qty, cost, fee,
                            restingStop = side == "sell" && desc.optString("ordertype") in setOf("stop-loss", "stop-loss-limit"))
                    }
                }
            }
            com.example.domain.engine.KrakenAudit.summarize(ids, rows, skipped)
        }

    private fun checkKrakenBuy(pair: String, volume: String, key: String, secret: String) {
        val quote = requireNotNull(KrakenBuyGuard.quote(pair)) { "Unsupported quote for $pair. Buy skipped." }
        fun resultOf(request: Request): JSONObject = client.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "Could not verify $pair buying power." }
            val json = JSONObject(response.body?.string().orEmpty())
            check(json.getJSONArray("error").length() == 0) { "Kraken could not verify $pair buying power." }
            json.getJSONObject("result")
        }
        val ticker = resultOf(Request.Builder()
            .url("https://api.kraken.com/0/public/Ticker?pair=" + urlEnc(pair)).build())
        check(ticker.length() == 1)
        val ask = ticker.getJSONObject(ticker.keys().next()).getJSONArray("a").getDouble(0)
        val path = "/0/private/BalanceEx"
        val nonce = nextKrakenNonce()
        val body = "nonce=$nonce"
        val balances = resultOf(Request.Builder().url("https://api.kraken.com$path")
            .header("API-Key", key).header("API-Sign", signKrakenRequest(path, nonce, body, secret))
            .post(body.toRequestBody(formMediaType)).build())
        val row = balances.optJSONObject("Z$quote") ?: balances.optJSONObject(quote)
        check(row != null && KrakenBuyGuard.funded(row.getDouble("balance"), row.getDouble("hold_trade"),
            volume.toDouble(), ask)) { "Buy skipped for $pair. Check free $quote after holds and 5% reserve." }
    }

    private suspend fun verifiedKrakenFill(
        receipt: LiveOrderReceipt, volume: String, key: String, secret: String
    ): LiveOrderReceipt {
        val path = "/0/private/QueryOrders"
        repeat(3) { attempt ->
            if (attempt > 0) kotlinx.coroutines.delay(1200L)
            val nonce = nextKrakenNonce()
            val body = "nonce=$nonce&txid=" + urlEnc(receipt.exchangeOrderId)
            val req = Request.Builder().url("https://api.kraken.com$path")
                .header("API-Key", key).header("API-Sign", signKrakenRequest(path, nonce, body, secret))
                .post(body.toRequestBody(formMediaType)).build()
            val row = client.newCall(req).execute().use { response ->
                check(response.isSuccessful)
                val json = JSONObject(response.body?.string().orEmpty())
                check(json.getJSONArray("error").length() == 0)
                json.getJSONObject("result").optJSONObject(receipt.exchangeOrderId)
            } ?: return@repeat
            val desc = row.getJSONObject("descr")
            check(desc.getString("type").equals(receipt.side, true))
            check(row.getString("vol").toBigDecimal().compareTo(volume.toBigDecimal()) == 0)
            val qty = row.getString("vol_exec")
            val cost = row.getString("cost")
            if (ExecutionChecks.isFullFill(row.getString("status"), volume, qty, cost)) {
                val usd = com.example.core.KrakenBuyGuard.quote(desc.getString("pair")) == "USD"
                return receipt.copy(filledQuantity = qty.toDouble(),
                    fillPriceUsd = if (usd) cost.toDouble() / qty.toDouble() else null,
                    notionalUsd = if (usd) cost.toDouble() else receipt.notionalUsd,
                    statusText = "Kraken confirmed full execution")
            }
        }
        throw com.example.domain.engine.UnconfirmedOrder(receipt.exchangeOrderId)
    }

    private suspend fun placeKrakenSpotOrder(
        requiresUsdStop: Boolean,
        symbol: String,
        isBuy: Boolean,
        notionalUsd: Double,
        priceUsd: Double,
        stored: EncryptedExchangeCredentials,
        exactBaseQuantity: Double? = null
    ): LiveOrderReceipt {
        val apiKey = resolveSecret(stored.krakenApiKey, BuildConfig.KRAKEN_API_KEY)
        val apiSecret = resolveSecret(stored.krakenApiSecret, BuildConfig.KRAKEN_API_SECRET)
        require(apiKey.isNotBlank() && apiSecret.isNotBlank()) {
            "Kraken Pro API keys not set. Open Exchange Configuration to save them securely."
        }

        val path = "/0/private/AddOrder"
        val pair = KrakenPairRegistry.resolvePair(symbol)
        if (isBuy && requiresUsdStop) KrakenBuyGuard.requireUsdPricePair(pair)
        val side = if (isBuy) "buy" else "sell"
        val volume = baseVolume(notionalUsd, priceUsd, scale = 8, exactBaseQuantity = if (!isBuy) exactBaseQuantity else null)
        if (isBuy) {
            check(!restrictedBuy(stored, symbol)) { "Kraken restricted $symbol. Buy skipped." }
            checkKrakenBuy(pair, volume, apiKey, apiSecret)
        }
        val nonce = nextKrakenNonce()
        val userRefParam = com.example.core.ExchangeBrokerConfig.krakenNumericUserRef
            ?.let { "&userref=$it" }
            .orEmpty()
        val postData = "nonce=$nonce&ordertype=market&type=$side&volume=${urlEnc(volume)}&pair=${urlEnc(pair)}$userRefParam"
        val signature = signKrakenRequest(path, nonce, postData, apiSecret)

        val request = Request.Builder()
            .url("https://api.kraken.com$path")
            .header("API-Key", apiKey)
            .header("API-Sign", signature)
            .header("User-Agent", com.example.core.ExchangeBrokerConfig.userAgent(com.example.core.ExchangeBrokerConfig.krakenBrokerId))
            .post(postData.toRequestBody(formMediaType))
            .build()

        val journal = journal()
        val token = journal.reserve(symbol, isBuy)
        val receipt = try {
            client.newCall(request).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            val json = runCatching { JSONObject(body) }.getOrNull()
            val rejection = KrakenMarketReply.rejection(resp.isSuccessful, json)
            if (rejection != null) {
                journal.resolve(token)
                if (isBuy) KrakenBuyGuard.record(accountTag(apiKey), symbol, rejection, System.currentTimeMillis())
                throw IllegalStateException("Kraken Pro error: $rejection")
            }
            val txid = KrakenMarketReply.id(resp.isSuccessful, json)
            journal.recordId(token, txid)
            val result = json?.optJSONObject("result")
            val descr = result?.optJSONObject("descr")?.optString("order").orEmpty().ifBlank { "Kraken Pro market $side submitted" }
            LiveOrderReceipt(
                route = LiveExecutionRoute.KRAKEN_DIRECT,
                exchangeOrderId = txid,
                symbol = symbol,
                side = side.uppercase(Locale.US),
                notionalUsd = notionalUsd,
                statusText = descr
            )
        }
        } catch (_: java.io.IOException) {
            throw com.example.domain.engine.UnconfirmedOrder(null)
        }
        return try {
            verifiedKrakenFill(receipt, volume, apiKey, apiSecret).also { journal.resolve(token) }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            throw com.example.domain.engine.UnconfirmedOrder(receipt.exchangeOrderId)
        }
    }

    private fun placeCoinbaseMarketOrder(
        symbol: String,
        isBuy: Boolean,
        notionalUsd: Double,
        priceUsd: Double,
        stored: EncryptedExchangeCredentials,
        exactBaseQuantity: Double? = null
    ): LiveOrderReceipt {
        val apiKey = resolveSecret(stored.coinbaseApiKey, BuildConfig.COINBASE_API_KEY)
        val apiSecret = resolveSecret(stored.coinbaseApiSecret, BuildConfig.COINBASE_API_SECRET, allowPemNewlines = true)
        require(apiKey.isNotBlank() && apiSecret.isNotBlank()) {
            "Coinbase API keys not set. Open Exchange Configuration to save them securely."
        }
        check(!isReadOnlyRoute(LiveExecutionRoute.COINBASE_DIRECT, stored)) {
            "Static Coinbase bearer tokens support balance reads only. Save a Coinbase CDP ECDSA key for live trading."
        }

        val path = "/api/v3/brokerage/orders"
        val productId = "$symbol-USD"
        val side = if (isBuy) "BUY" else "SELL"
        val marketConfig = JSONObject().apply {
            if (isBuy) {
                put("quote_size", String.format(Locale.US, "%.2f", notionalUsd))
            } else {
                put("base_size", baseVolume(notionalUsd, priceUsd, scale = 8, exactBaseQuantity = exactBaseQuantity))
            }
        }
        val bodyJson = JSONObject().apply {
            put("client_order_id", com.example.core.ExchangeBrokerConfig.coinbaseClientOrderId())
            put("product_id", productId)
            put("side", side)
            put("order_configuration", JSONObject().put("market_market_ioc", marketConfig))
        }.toString()

        val reqBuilder = Request.Builder()
            .url("https://api.coinbase.com$path")
            .header("User-Agent", com.example.core.ExchangeBrokerConfig.userAgent(com.example.core.ExchangeBrokerConfig.coinbaseBrokerId))
            .header("Accept", "application/json")
            .post(bodyJson.toRequestBody(jsonMediaType))

        val usesCdpJwt = CoinbaseCdpJwt.needsCdpEcdsa(apiKey, apiSecret)
        if (usesCdpJwt) {
            val jwt = CoinbaseCdpJwt.requestToken(apiKey, apiSecret, "POST api.coinbase.com$path")
            reqBuilder.header("Authorization", "Bearer $jwt")
        } else {
            val ts = (System.currentTimeMillis() / 1000L).toString()
            val sig = hmacSha256Hex(ts + "POST" + path + bodyJson, apiSecret)
            reqBuilder
                .header("CB-ACCESS-KEY", apiKey)
                .header("CB-ACCESS-SIGN", sig)
                .header("CB-ACCESS-TIMESTAMP", ts)
        }

        val httpClient = coinbaseCalls ?: client
        httpClient.newCall(reqBuilder.build()).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            val json = runCatching { JSONObject(raw) }.getOrNull()
            if (!resp.isSuccessful || json?.optBoolean("success", true) == false) {
                val err = json?.optJSONObject("error_response")?.optString("message")
                    ?: json?.optString("message")
                    ?: "Coinbase HTTP ${resp.code}"
                throw IllegalStateException("Coinbase rejected order: $err")
            }
            val orderId = ExecutionChecks.confirmedId(json?.optJSONObject("success_response")
                ?.optString("order_id")?.takeIf { it.isNotBlank() } ?: json?.optString("order_id"))

            var filledQty: Double? = null
            var fillPrice: Double? = null
            var effectiveNotional = notionalUsd
            runCatching {
                val detailPath = "/api/v3/brokerage/orders/historical/$orderId"
                val detailReq = Request.Builder()
                    .url("https://api.coinbase.com$detailPath")
                    .header("User-Agent", "LGDigital-Android/${BuildConfig.VERSION_NAME}")
                    .header("Accept", "application/json")
                    .get()
                if (usesCdpJwt) {
                    val detailJwt = CoinbaseCdpJwt.requestToken(apiKey, apiSecret, "GET api.coinbase.com$detailPath")
                    detailReq.header("Authorization", "Bearer $detailJwt")
                } else {
                    val ts = (System.currentTimeMillis() / 1000L).toString()
                    detailReq
                        .header("CB-ACCESS-KEY", apiKey)
                        .header("CB-ACCESS-SIGN", hmacSha256Hex(ts + "GET" + detailPath, apiSecret))
                        .header("CB-ACCESS-TIMESTAMP", ts)
                }
                httpClient.newCall(detailReq.build()).execute().use { dResp ->
                    if (dResp.isSuccessful) {
                        val orderObj = JSONObject(dResp.body?.string().orEmpty()).optJSONObject("order")
                        val qty = orderObj?.optString("filled_size")?.toDoubleOrNull()?.takeIf { it > 0.0 }
                        val value = orderObj?.optString("filled_value")?.toDoubleOrNull()?.takeIf { it > 0.0 }
                        val avgPx = orderObj?.optString("average_filled_price")?.toDoubleOrNull()?.takeIf { it > 0.0 }
                        if (qty != null) filledQty = qty
                        if (avgPx != null) fillPrice = avgPx else if (qty != null && value != null) fillPrice = value / qty
                        if (value != null) effectiveNotional = value
                    }
                }
            }

            return LiveOrderReceipt(
                route = LiveExecutionRoute.COINBASE_DIRECT,
                exchangeOrderId = orderId,
                symbol = symbol,
                side = side,
                notionalUsd = effectiveNotional,
                statusText = "Coinbase Advanced market $side accepted ($productId)",
                filledQuantity = filledQty,
                fillPriceUsd = fillPrice
            )
        }
    }

    private fun placeKuCoinMarketOrder(
        symbol: String,
        isBuy: Boolean,
        notionalUsd: Double,
        priceUsd: Double,
        stored: EncryptedExchangeCredentials,
        exactBaseQuantity: Double? = null
    ): LiveOrderReceipt {
        val apiKey = resolveSecret(stored.kucoinApiKey, BuildConfig.KUCOIN_API_KEY)
        val apiSecret = resolveSecret(stored.kucoinApiSecret, BuildConfig.KUCOIN_API_SECRET)
        val passphrase = resolveSecret(stored.kucoinPassphrase, BuildConfig.KUCOIN_API_PASSPHRASE)
        require(apiKey.isNotBlank() && apiSecret.isNotBlank() && passphrase.isNotBlank()) {
            "KuCoin API credentials not set. Open Exchange Configuration to save them securely."
        }

        val path = "/api/v1/orders"
        val side = if (isBuy) "buy" else "sell"
        val bodyJson = JSONObject().apply {
            put("clientOid", com.example.core.ExchangeBrokerConfig.kucoinClientOid())
            put("side", side)
            put("symbol", "$symbol-USDT")
            put("type", "market")
            if (isBuy) {
                put("funds", String.format(Locale.US, "%.2f", notionalUsd))
            } else {
                put("size", baseVolume(notionalUsd, priceUsd, scale = 6, exactBaseQuantity = exactBaseQuantity))
            }
        }.toString()

        val ts = System.currentTimeMillis().toString()
        val sign = hmacSha256Base64(ts + "POST" + path + bodyJson, apiSecret)
        val passSign = hmacSha256Base64(passphrase, apiSecret)
        val kucoinPartner = com.example.core.ExchangeBrokerConfig.kucoinBrokerPartner
        val kucoinPartnerKey = com.example.core.ExchangeBrokerConfig.kucoinBrokerKey

        val reqBuilder = Request.Builder()
            .url("https://api.kucoin.com$path")
            .header("KC-API-KEY", apiKey)
            .header("KC-API-SIGN", sign)
            .header("KC-API-TIMESTAMP", ts)
            .header("KC-API-PASSPHRASE", passSign)
            .header("KC-API-KEY-VERSION", "2")
            .header("User-Agent", com.example.core.ExchangeBrokerConfig.userAgent(kucoinPartner))
            .post(bodyJson.toRequestBody(jsonMediaType))
        if (kucoinPartner != null && kucoinPartnerKey != null) {
            val partnerSign = hmacSha256Base64(ts + kucoinPartner + apiKey, kucoinPartnerKey)
            reqBuilder
                .header("KC-API-PARTNER", kucoinPartner)
                .header("KC-API-PARTNER-SIGN", partnerSign)
                .header("KC-API-PARTNER-VERIFY", "true")
        }
        val request = reqBuilder.build()

        client.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            val json = runCatching { JSONObject(raw) }.getOrNull()
            val code = json?.optString("code").orEmpty()
            if (!resp.isSuccessful || (code.isNotBlank() && code != "200000")) {
                throw IllegalStateException("KuCoin rejected order: ${json?.optString("msg") ?: "HTTP ${resp.code}"}")
            }
            val orderId = ExecutionChecks.confirmedId(json?.optJSONObject("data")?.optString("orderId"))
            return LiveOrderReceipt(
                route = LiveExecutionRoute.KUCOIN_DIRECT,
                exchangeOrderId = orderId,
                symbol = symbol,
                side = side.uppercase(Locale.US),
                notionalUsd = notionalUsd,
                statusText = "KuCoin Spot market $side accepted ($symbol-USDT)"
            )
        }
    }

    private fun placeBitstampMarketOrder(
        symbol: String,
        isBuy: Boolean,
        notionalUsd: Double,
        priceUsd: Double,
        stored: EncryptedExchangeCredentials,
        exactBaseQuantity: Double? = null
    ): LiveOrderReceipt {
        val apiKey = resolveSecret(stored.bitstampApiKey, BuildConfig.BITSTAMP_API_KEY)
        val apiSecret = resolveSecret(stored.bitstampApiSecret, BuildConfig.BITSTAMP_API_SECRET)
        require(apiKey.isNotBlank() && apiSecret.isNotBlank()) {
            "Bitstamp API keys not set. Open Exchange Configuration to save them securely."
        }

        val side = if (isBuy) "buy" else "sell"
        val pair = "${symbol.lowercase(Locale.US)}usd"
        val path = "/api/v2/$side/market/$pair/"
        val amount = if (isBuy) {
            String.format(Locale.US, "%.2f", notionalUsd)
        } else {
            baseVolume(notionalUsd, priceUsd, scale = 8, exactBaseQuantity = exactBaseQuantity)
        }
        val bodyStr = "amount=${urlEnc(amount)}"
        val contentType = "application/x-www-form-urlencoded"
        val xAuth = "BITSTAMP $apiKey"
        val nonce = UUID.randomUUID().toString()
        val ts = System.currentTimeMillis().toString()
        val version = "v2"
        val sigPayload = xAuth + "POST" + "www.bitstamp.net" + path + "" + contentType + nonce + ts + version + bodyStr
        val signature = hmacSha256Hex(sigPayload, apiSecret).uppercase(Locale.US)

        val request = Request.Builder()
            .url("https://www.bitstamp.net$path")
            .header("X-Auth", xAuth)
            .header("X-Auth-Signature", signature)
            .header("X-Auth-Nonce", nonce)
            .header("X-Auth-Timestamp", ts)
            .header("X-Auth-Version", version)
            .post(bodyStr.toRequestBody(formMediaType))
            .build()

        client.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            val json = runCatching { JSONObject(raw) }.getOrNull()
            if (!resp.isSuccessful || json?.optString("status") == "error") {
                throw IllegalStateException("Bitstamp rejected order: ${json?.optString("reason") ?: "HTTP ${resp.code}"}")
            }
            val orderId = ExecutionChecks.confirmedId(json?.optString("id"))
            return LiveOrderReceipt(
                route = LiveExecutionRoute.BITSTAMP_DIRECT,
                exchangeOrderId = orderId,
                symbol = symbol,
                side = side.uppercase(Locale.US),
                notionalUsd = notionalUsd,
                statusText = "Bitstamp market $side accepted (${pair.uppercase(Locale.US)})"
            )
        }
    }

    private fun placeBinanceMarketOrder(
        symbol: String,
        isBuy: Boolean,
        notionalUsd: Double,
        priceUsd: Double,
        stored: EncryptedExchangeCredentials,
        exactBaseQuantity: Double? = null
    ): LiveOrderReceipt {
        val apiKey = resolveSecret(stored.binanceApiKey, BuildConfig.BINANCE_API_KEY)
        val apiSecret = resolveSecret(stored.binanceApiSecret, BuildConfig.BINANCE_API_SECRET)
        require(apiKey.isNotBlank() && apiSecret.isNotBlank()) {
            "Binance Spot API keys not set. Open Exchange Configuration to save them securely."
        }
        val pair = "${symbol.uppercase(Locale.US)}USDT"
        val side = if (isBuy) "BUY" else "SELL"
        val sizeParam = if (isBuy) {
            "quoteOrderQty=${String.format(Locale.US, "%.2f", notionalUsd)}"
        } else {
            val scale = adaptiveVolumeScale(priceUsd, maxScale = 6)
            val qty = exactBaseQuantity?.takeIf { it.isFinite() && it > 0.0 }
                ?.let { formatExactVolume(it, scale) }
                ?: baseVolume(notionalUsd, priceUsd, scale = scale)
            "quantity=$qty"
        }
        val linkClientOrderIdParam = com.example.core.ExchangeBrokerConfig.binanceLinkClientOrderId()
            ?.let { "&newClientOrderId=${urlEnc(it)}" }
            .orEmpty()
        val query = "symbol=$pair&side=$side&type=MARKET&$sizeParam$linkClientOrderIdParam&timestamp=${System.currentTimeMillis()}&recvWindow=10000"
        val signature = hmacSha256Hex(query, apiSecret)

        val request = Request.Builder()
            .url("https://api.binance.com/api/v3/order")
            .header("X-MBX-APIKEY", apiKey)
            .header("User-Agent", com.example.core.ExchangeBrokerConfig.userAgent(com.example.core.ExchangeBrokerConfig.binanceBrokerId))
            .post("$query&signature=$signature".toRequestBody(formMediaType))
            .build()

        client.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            val json = runCatching { JSONObject(raw) }.getOrNull()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Binance rejected order: ${json?.optString("msg") ?: "HTTP ${resp.code}"}")
            }
            val orderId = ExecutionChecks.confirmedId(json?.optString("orderId"))
            return LiveOrderReceipt(
                route = LiveExecutionRoute.BINANCE_DIRECT,
                exchangeOrderId = orderId,
                symbol = symbol,
                side = side,
                notionalUsd = notionalUsd,
                statusText = "Binance Spot market $side accepted ($pair)"
            )
        }
    }

    private fun placeGeminiSpotOrder(
        symbol: String,
        isBuy: Boolean,
        notionalUsd: Double,
        priceUsd: Double,
        stored: EncryptedExchangeCredentials,
        exactBaseQuantity: Double? = null
    ): LiveOrderReceipt {
        val apiKey = resolveSecret(stored.geminiApiKey, BuildConfig.GEMINI_API_KEY)
        val apiSecret = resolveSecret(stored.geminiApiSecret, BuildConfig.GEMINI_API_SECRET)
        require(apiKey.isNotBlank() && apiSecret.isNotBlank()) {
            "Gemini API keys not set. Open Exchange Configuration to save them securely."
        }
        val pair = "${symbol.lowercase(Locale.US)}usd"
        val side = if (isBuy) "buy" else "sell"
        val scale = adaptiveVolumeScale(priceUsd, maxScale = 6)
        val qty = if (!isBuy && exactBaseQuantity != null && exactBaseQuantity.isFinite() && exactBaseQuantity > 0.0) {
            formatExactVolume(exactBaseQuantity, scale)
        } else {
            baseVolume(notionalUsd, priceUsd, scale = scale)
        }
        // Gemini requires exchange limit orders with immediate-or-cancel collar for market-like fills.
        val collaredPrice = if (isBuy) priceUsd * 1.015 else priceUsd * 0.985
        val payloadJson = JSONObject()
            .put("request", "/v1/order/new")
            .put("nonce", nextKrakenNonce())
            .put("client_order_id", com.example.core.ExchangeBrokerConfig.geminiClientOrderId())
            .put("symbol", pair)
            .put("amount", qty)
            .put("price", formatOrderPrice(collaredPrice))
            .put("side", side)
            .put("type", "exchange limit")
            .put("options", JSONArray().put("immediate-or-cancel"))
            .toString()

        val payloadB64 = Base64.encodeToString(payloadJson.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val signature = hmacSha384Hex(payloadB64, apiSecret)

        val request = Request.Builder()
            .url("https://api.gemini.com/v1/order/new")
            .header("Content-Type", "text/plain")
            .header("X-GEMINI-APIKEY", apiKey)
            .header("X-GEMINI-PAYLOAD", payloadB64)
            .header("X-GEMINI-SIGNATURE", signature)
            .header("Cache-Control", "no-cache")
            .post("".toRequestBody(null))
            .build()

        client.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            val json = runCatching { JSONObject(raw) }.getOrNull()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Gemini rejected order: ${json?.optString("message") ?: "HTTP ${resp.code}"}")
            }
            val orderId = ExecutionChecks.confirmedId(json?.optString("order_id"))
            return LiveOrderReceipt(
                route = LiveExecutionRoute.GEMINI_DIRECT,
                exchangeOrderId = orderId,
                symbol = symbol,
                side = side.uppercase(Locale.US),
                notionalUsd = notionalUsd,
                statusText = "Gemini IOC $side accepted (${pair.uppercase(Locale.US)})"
            )
        }
    }

    private fun placeNdaxSpotOrder(
        symbol: String,
        isBuy: Boolean,
        notionalUsd: Double,
        priceUsd: Double,
        stored: EncryptedExchangeCredentials,
        exactBaseQuantity: Double? = null
    ): LiveOrderReceipt {
        val userId = resolveSecret(stored.ndaxUserId, BuildConfig.NDAX_USER_ID)
        val apiKey = resolveSecret(stored.ndaxApiKey, BuildConfig.NDAX_API_KEY)
        val apiSecret = resolveSecret(stored.ndaxApiSecret, BuildConfig.NDAX_API_SECRET)
        require(userId.isNotBlank() && apiKey.isNotBlank() && apiSecret.isNotBlank()) {
            "NDAX User ID, API Key, and API Secret are not configured."
        }
        val sideLabel = if (isBuy) "BUY" else "SELL"
        val gateway = NdaxReadOnlyGateway(
            ndaxSocketFactory ?: client,
            "LGDigital-Android/${BuildConfig.VERSION_NAME}"
        )
        return gateway.authenticated(userId, apiKey, apiSecret) { oms, account, _, call ->
            val instruments = call("GetInstruments", JSONObject().put("OMSId", oms)) as? JSONArray
                ?: error("NDAX did not return its instrument directory.")
            var chosen: JSONObject? = null
            var chosenQuote = ""
            for (i in 0 until instruments.length()) {
                val raw = instruments.optJSONObject(i)?.withNdaxMarketKeys() ?: continue
                val base = raw.optString("product1symbol").trim().uppercase(Locale.US)
                val quote = raw.optString("product2symbol").trim().uppercase(Locale.US)
                val status = raw.optString("sessionstatus")
                if (base != symbol || (quote != "CAD" && quote != "USD")) continue
                if (!status.equals("Running", ignoreCase = true) && status != "1") continue
                if (chosen == null || (chosenQuote != "CAD" && quote == "CAD")) {
                    chosen = raw
                    chosenQuote = quote
                }
            }
            val inst = chosen ?: throw IllegalStateException("NDAX does not list an active $symbol/CAD or $symbol/USD spot market.")
            val instId = inst.getInt("instrumentid")
            val tick = inst.money("priceincrement")
            val step = inst.money("quantityincrement")
            val minQty = inst.money("minimumquantity")
            require(instId > 0 && tick > java.math.BigDecimal.ZERO && step > java.math.BigDecimal.ZERO) {
                "NDAX returned invalid market increments for $symbol/$chosenQuote."
            }
            val level = (call("GetLevel1", JSONObject().put("OMSId", oms).put("InstrumentId", instId)) as? JSONObject)
                ?.withNdaxMarketKeys()
                ?: error("NDAX live quote unavailable for $symbol/$chosenQuote.")
            val topPrice = if (isBuy) level.money("bestoffer") else level.money("bestbid")
            require(topPrice > java.math.BigDecimal.ZERO) {
                "NDAX top-of-book liquidity unavailable for $symbol/$chosenQuote."
            }
            val rawQty = if (!isBuy && exactBaseQuantity != null && exactBaseQuantity.isFinite() && exactBaseQuantity > 0.0) {
                java.math.BigDecimal.valueOf(exactBaseQuantity)
            } else {
                java.math.BigDecimal.valueOf(notionalUsd / priceUsd)
            }
            val qty = rawQty.divide(step, 0, java.math.RoundingMode.DOWN).multiply(step)
            require(qty >= minQty && qty > java.math.BigDecimal.ZERO) {
                "Order quantity $qty is below NDAX minimum ($minQty) for $symbol/$chosenQuote."
            }
            val limitRaw = if (isBuy) {
                topPrice.multiply(java.math.BigDecimal("1.003"))
            } else {
                topPrice.multiply(java.math.BigDecimal("0.997"))
            }
            val limitPrice = limitRaw.divide(
                tick,
                0,
                if (isBuy) java.math.RoundingMode.UP else java.math.RoundingMode.DOWN
            ).multiply(tick)
            val clientOrderId = (UUID.randomUUID().leastSignificantBits and 0x1fffffffffffffL).coerceAtLeast(1L)
            val sent = (call(
                "SendOrder",
                JSONObject()
                    .put("OMSId", oms)
                    .put("AccountId", account)
                    .put("InstrumentId", instId)
                    .put("TimeInForce", 3)
                    .put("ClientOrderId", clientOrderId)
                    .put("OrderIdOCO", 0)
                    .put("UseDisplayQuantity", false)
                    .put("Side", if (isBuy) 0 else 1)
                    .put("Quantity", qty)
                    .put("OrderType", 2)
                    .put("PegPriceType", 3)
                    .put("LimitPrice", limitPrice)
            ) as? JSONObject)?.withNdaxMarketKeys() ?: error("NDAX returned an invalid order reply.")
            check(sent.optString("status").equals("Accepted", ignoreCase = true)) {
                val errDetail = sent.optString("errormsg").ifBlank { sent.optString("status") }
                "NDAX rejected the $sideLabel order for $symbol/$chosenQuote${if (errDetail.isNotBlank()) ": $errDetail" else "."}"
            }
            val orderId = ExecutionChecks.confirmedId(sent.opt("orderid")?.toString())
            val statusObj = runCatching {
                call(
                    "GetOrderStatus",
                    JSONObject().put("OMSId", oms).put("AccountId", account).put("OrderId", orderId.toLong())
                ) as? JSONObject
            }.getOrNull()?.withNdaxMarketKeys()
            val executedQty = statusObj?.optString("quantityexecuted")?.toDoubleOrNull()?.takeIf { it > 0.0 }
            val orderState = statusObj?.optString("orderstate").orEmpty().ifBlank { "Accepted" }
            LiveOrderReceipt(
                route = LiveExecutionRoute.NDAX_DIRECT,
                exchangeOrderId = orderId,
                symbol = symbol,
                side = sideLabel,
                notionalUsd = notionalUsd,
                statusText = "NDAX IOC $sideLabel $orderState ($symbol/$chosenQuote)",
                filledQuantity = executedQty,
                fillPriceUsd = priceUsd
            )
        }
    }

    /**
     * Executes a Kraken Pro Market, Limit, Stop-Limit (`stop-loss-limit`), or Take-Profit (`take-profit-limit`)
     * spot order via `POST /0/private/AddOrder`.
     */
    suspend fun executeKrakenAdvancedOrder(
        symbol: String,
        isBuy: Boolean,
        orderType: com.example.domain.engine.OrderTicketType,
        notionalUsd: Double,
        marketPriceUsd: Double,
        limitPriceUsd: Double,
        stopPriceUsd: Double,
        stored: EncryptedExchangeCredentials = EncryptedExchangeCredentials()
    ): Result<LiveOrderReceipt> = withContext(Dispatchers.IO) {
        runCatching {
            ReviewTrading.requireEnabled()
            val cleanSymbol = symbol.trim().uppercase(Locale.US)
            require(cleanSymbol.matches(Regex("[A-Z0-9]{2,10}"))) { "Invalid asset symbol." }
            require(notionalUsd.isFinite() && notionalUsd >= 10.0) { "Minimum live order size is $10.00." }
            if (orderType == com.example.domain.engine.OrderTicketType.MARKET) {
                return@runCatching placeKrakenSpotOrder(false, cleanSymbol, isBuy, notionalUsd, marketPriceUsd, stored)
            }
            journal().checkClear(cleanSymbol, isBuy)
            val refPrice = when (orderType) {
                com.example.domain.engine.OrderTicketType.MARKET -> marketPriceUsd
                else -> if (limitPriceUsd > 0.0) limitPriceUsd else marketPriceUsd
            }
            require(refPrice.isFinite() && refPrice > 0.0) { "Valid price required for $cleanSymbol." }

            val apiKey = resolveSecret(stored.krakenApiKey, BuildConfig.KRAKEN_API_KEY)
            val apiSecret = resolveSecret(stored.krakenApiSecret, BuildConfig.KRAKEN_API_SECRET)
            require(apiKey.isNotBlank() && apiSecret.isNotBlank()) {
                "Kraken Pro API keys not set. Open Exchange Configuration to save them securely."
            }

            val path = "/0/private/AddOrder"
            val pair = KrakenPairRegistry.resolvePair(cleanSymbol)
            if (orderType != com.example.domain.engine.OrderTicketType.MARKET) KrakenBuyGuard.requireUsdPricePair(pair)
            val side = if (isBuy) "buy" else "sell"
            val volume = baseVolume(notionalUsd, refPrice, scale = 8)
            val nonce = nextKrakenNonce()

            val postData = buildString {
                append("nonce=").append(nonce)
                append("&ordertype=").append(urlEnc(orderType.krakenOrderType))
                append("&type=").append(side)
                append("&volume=").append(urlEnc(volume))
                append("&pair=").append(urlEnc(pair))
                when (orderType) {
                    com.example.domain.engine.OrderTicketType.MARKET -> Unit
                    com.example.domain.engine.OrderTicketType.LIMIT -> {
                        require(limitPriceUsd.isFinite() && limitPriceUsd > 0.0) { "Enter a valid Limit price." }
                        append("&price=").append(urlEnc(formatOrderPrice(limitPriceUsd)))
                    }
                    com.example.domain.engine.OrderTicketType.STOP_LIMIT,
                    com.example.domain.engine.OrderTicketType.TAKE_PROFIT -> {
                        val triggerPx = if (stopPriceUsd.isFinite() && stopPriceUsd > 0.0) stopPriceUsd else limitPriceUsd
                        val limitPx = if (limitPriceUsd.isFinite() && limitPriceUsd > 0.0) limitPriceUsd else triggerPx
                        require(triggerPx > 0.0 && limitPx > 0.0) { "Enter valid trigger and limit prices." }
                        append("&price=").append(urlEnc(formatOrderPrice(triggerPx)))
                        append("&price2=").append(urlEnc(formatOrderPrice(limitPx)))
                    }
                }
                com.example.core.ExchangeBrokerConfig.krakenNumericUserRef?.let { ref ->
                    append("&userref=").append(ref)
                }
            }

            val signature = signKrakenRequest(path, nonce, postData, apiSecret)
            val request = Request.Builder()
                .url("https://api.kraken.com$path")
                .header("API-Key", apiKey)
                .header("API-Sign", signature)
                .header("User-Agent", com.example.core.ExchangeBrokerConfig.userAgent(com.example.core.ExchangeBrokerConfig.krakenBrokerId))
                .post(postData.toRequestBody(formMediaType))
                .build()

            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val json = runCatching { JSONObject(body) }.getOrNull()
                val errors = json?.optJSONArray("error")
                if (errors != null && errors.length() > 0) {
                    throw IllegalStateException("Kraken Pro error: ${errors.optString(0)}")
                }
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Kraken Pro HTTP ${resp.code}")
                }
                val result = json?.optJSONObject("result")
                val txid = ExecutionChecks.confirmedId(result?.optJSONArray("txid")?.optString(0))
                check(txid.isNotBlank() && txid != "null") { "Kraken order ID unconfirmed. Verify open orders." }
                val descr = result?.optJSONObject("descr")?.optString("order").orEmpty()
                    .ifBlank { "Kraken ${orderType.label} $side submitted" }
                LiveOrderReceipt(
                    route = LiveExecutionRoute.KRAKEN_DIRECT,
                    exchangeOrderId = txid,
                    symbol = cleanSymbol,
                    side = side.uppercase(Locale.US),
                    notionalUsd = notionalUsd,
                    statusText = descr
                )
            }
        }
    }

    /**
     * Places an exchange-native resting `stop-loss` SELL order directly on Kraken Pro so
     * live Autopilot positions remain protected even if the phone loses battery or internet.
     */
    suspend fun placeKrakenNativeStopLossOrder(
        symbol: String,
        quantity: Double,
        stopPriceUsd: Double,
        stored: EncryptedExchangeCredentials = EncryptedExchangeCredentials()
    ): Result<LiveOrderReceipt> = withContext(Dispatchers.IO) {
        runCatching {
            ReviewTrading.requireEnabled()
            val cleanSymbol = symbol.trim().uppercase(Locale.US)
            require(cleanSymbol.matches(Regex("[A-Z0-9]{2,10}"))) { "Invalid asset symbol." }
            require(quantity.isFinite() && quantity > 0.0) { "Stop-loss quantity must be positive." }
            require(stopPriceUsd.isFinite() && stopPriceUsd > 0.0) { "Stop-loss trigger price must be positive." }

            val apiKey = resolveSecret(stored.krakenApiKey, BuildConfig.KRAKEN_API_KEY)
            val apiSecret = resolveSecret(stored.krakenApiSecret, BuildConfig.KRAKEN_API_SECRET)
            require(apiKey.isNotBlank() && apiSecret.isNotBlank()) {
                "Kraken Pro API keys not set."
            }

            val path = "/0/private/AddOrder"
            val pair = KrakenPairRegistry.resolvePair(cleanSymbol)
            KrakenBuyGuard.requireUsdPricePair(pair)
            val notionalUsd = quantity * stopPriceUsd
            val volume = baseVolume(notionalUsd, stopPriceUsd, scale = 8, exactBaseQuantity = quantity)
            val nonce = nextKrakenNonce()
            val userRefParam = com.example.core.ExchangeBrokerConfig.krakenNumericUserRef
                ?.let { "&userref=$it" }
                .orEmpty()
            val postData = "nonce=$nonce&ordertype=stop-loss&type=sell&volume=${urlEnc(volume)}&pair=${urlEnc(pair)}&price=${urlEnc(formatOrderPrice(stopPriceUsd))}$userRefParam"
            val signature = signKrakenRequest(path, nonce, postData, apiSecret)

            val request = Request.Builder()
                .url("https://api.kraken.com$path")
                .header("API-Key", apiKey)
                .header("API-Sign", signature)
                .header("User-Agent", com.example.core.ExchangeBrokerConfig.userAgent(com.example.core.ExchangeBrokerConfig.krakenBrokerId))
                .post(postData.toRequestBody(formMediaType))
                .build()

            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val json = runCatching { JSONObject(body) }.getOrNull()
                val errors = json?.optJSONArray("error")
                if (errors != null && errors.length() > 0) {
                    throw IllegalStateException("Kraken Stop-Loss error: ${errors.optString(0)}")
                }
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Kraken Stop-Loss HTTP ${resp.code}")
                }
                val result = json?.optJSONObject("result")
                val txid = ExecutionChecks.confirmedId(result?.optJSONArray("txid")?.optString(0))
                check(txid.isNotBlank() && txid != "null") { "Kraken order ID unconfirmed. Verify open orders." }
                val descr = result?.optJSONObject("descr")?.optString("order").orEmpty()
                    .ifBlank { "Kraken native stop-loss @ ${formatOrderPrice(stopPriceUsd)}" }
                LiveOrderReceipt(
                    route = LiveExecutionRoute.KRAKEN_DIRECT,
                    exchangeOrderId = txid,
                    symbol = cleanSymbol,
                    side = "STOP-LOSS",
                    notionalUsd = notionalUsd,
                    statusText = descr
                )
            }
        }
    }

    /**
     * Read-only entry check. Never submits, modifies or cancels orders.
     */
    suspend fun krakenEntryBlock(stored: EncryptedExchangeCredentials, snap: LiveAccountSnapshot): String? {
        val orders = fetchKrakenOpenOrders(stored).getOrNull() ?: return "Unable to verify Kraken stops"
        if (orders.any { it.isBuy }) return "An open Kraken buy order already exists"
        val gaps = com.example.domain.engine.EntryBudget.uncovered(snap.holdings, orders)
        return if (gaps.isEmpty()) null else "Verify stop coverage or prices for " + gaps.joinToString()
    }

    suspend fun fetchKrakenOpenOrders(
        stored: EncryptedExchangeCredentials
    ): Result<List<com.example.domain.engine.OpenOrderItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val apiKey = resolveSecret(stored.krakenApiKey, BuildConfig.KRAKEN_API_KEY)
            val apiSecret = resolveSecret(stored.krakenApiSecret, BuildConfig.KRAKEN_API_SECRET)
            require(apiKey.isNotBlank() && apiSecret.isNotBlank()) { "Kraken order verification unavailable." }

            val path = "/0/private/OpenOrders"
            val nonce = nextKrakenNonce()
            val postData = "nonce=$nonce"
            val signature = signKrakenRequest(path, nonce, postData, apiSecret)

            val request = Request.Builder()
                .url("https://api.kraken.com$path")
                .header("API-Key", apiKey)
                .header("API-Sign", signature)
                .header("User-Agent", "LGDigital-Android/${BuildConfig.VERSION_NAME}")
                .post(postData.toRequestBody(formMediaType))
                .build()

            client.newCall(request).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrNull()
                val errors = json?.optJSONArray("error")
                if (errors != null && errors.length() > 0) {
                    throw IllegalStateException("Kraken OpenOrders: ${errors.optString(0)}")
                }
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Kraken OpenOrders HTTP ${resp.code}")
                }
                check(errors != null && errors.length() == 0) { "Kraken order verification incomplete." }
                val openObj = requireNotNull(json).getJSONObject("result").getJSONObject("open")
                val out = mutableListOf<com.example.domain.engine.OpenOrderItem>()
                val keys = openObj.keys()
                while (keys.hasNext()) {
                    val txid = keys.next()
                    val item = openObj.getJSONObject(txid)
                    val descr = item.getJSONObject("descr")
                    val pair = descr.getString("pair").uppercase(Locale.US)
                    val sym = normalizeKrakenPairToSymbol(pair)
                    val side = descr.getString("type").lowercase(Locale.US)
                    check(side == "buy" || side == "sell")
                    val isBuy = side == "buy"
                    val rawOrdType = descr.optString("ordertype", "limit").lowercase(Locale.US)
                    val ordType = when {
                        rawOrdType == "stop-loss" || rawOrdType == "stop-loss-limit" -> com.example.domain.engine.OrderTicketType.STOP_LIMIT
                        rawOrdType.contains("take-profit") -> com.example.domain.engine.OrderTicketType.TAKE_PROFIT
                        rawOrdType == "market" -> com.example.domain.engine.OrderTicketType.MARKET
                        else -> com.example.domain.engine.OrderTicketType.LIMIT
                    }
                    val remainingVol = KrakenStopChecks.remainingVolume(item)
                    val p1 = descr.optString("price", "0").toDoubleOrNull() ?: 0.0
                    val p2 = descr.optString("price2", "0").toDoubleOrNull() ?: 0.0
                    val (limitPx, stopPx) = when (ordType) {
                        com.example.domain.engine.OrderTicketType.STOP_LIMIT,
                        com.example.domain.engine.OrderTicketType.TAKE_PROFIT -> (if (p2 > 0.0) p2 else p1) to p1
                        else -> p1 to 0.0
                    }
                    val notional = remainingVol * (if (limitPx > 0.0) limitPx else stopPx)
                    val openTmSec = item.optDouble("opentm", 0.0)
                    out.add(
                        com.example.domain.engine.OpenOrderItem(
                            id = txid,
                            symbol = sym,
                            pairLabel = pair,
                            status = item.optString("status", "unknown").uppercase(Locale.US),
                            isBuy = isBuy,
                            orderType = ordType,
                            notionalUsd = notional,
                            quantity = remainingVol,
                            limitPriceUsd = limitPx,
                            stopPriceUsd = stopPx,
                            isLive = true,
                            exchangeName = "Kraken",
                            createdAtMs = if (openTmSec > 0.0) (openTmSec * 1000.0).toLong() else System.currentTimeMillis()
                        )
                    )
                }
                out.sortedByDescending { it.createdAtMs }
            }
        }
    }

    /**
     * Cancels an open Kraken Pro spot order via `POST /0/private/CancelOrder`.
     */
    suspend fun cancelKrakenOrder(
        txid: String,
        stored: EncryptedExchangeCredentials
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            ReviewTrading.requireEnabled()
            val cleanId = txid.trim()
            require(cleanId.isNotBlank()) { "Order ID is required." }
            val apiKey = resolveSecret(stored.krakenApiKey, BuildConfig.KRAKEN_API_KEY)
            val apiSecret = resolveSecret(stored.krakenApiSecret, BuildConfig.KRAKEN_API_SECRET)
            require(apiKey.isNotBlank() && apiSecret.isNotBlank()) {
                "Kraken Pro API keys not set."
            }

            val path = "/0/private/CancelOrder"
            val nonce = nextKrakenNonce()
            val postData = "nonce=$nonce&txid=${urlEnc(cleanId)}"
            val signature = signKrakenRequest(path, nonce, postData, apiSecret)

            val request = Request.Builder()
                .url("https://api.kraken.com$path")
                .header("API-Key", apiKey)
                .header("API-Sign", signature)
                .header("User-Agent", "LGDigital-Android/${BuildConfig.VERSION_NAME}")
                .post(postData.toRequestBody(formMediaType))
                .build()

            client.newCall(request).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrNull()
                val errors = json?.optJSONArray("error")
                if (errors != null && errors.length() > 0) {
                    throw IllegalStateException("Kraken Cancel: ${errors.optString(0)}")
                }
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Kraken Cancel HTTP ${resp.code}")
                }
                check(KrakenStopChecks.cancellationConfirmed(json)) { "Kraken cancellation unconfirmed." }
                "Cancelled Kraken order $cleanId"
            }
        }
    }

    private fun normalizeKrakenPairToSymbol(pair: String): String {
        val clean = pair.uppercase(Locale.US)
            .removeSuffix("ZUSD")
            .removeSuffix("USDT")
            .removeSuffix("USD")
            .removeSuffix("ZCAD")
            .removeSuffix("CAD")
        return normalizeExchangeAsset(clean).ifBlank { pair.take(4) }
    }

    private fun formatExactVolume(qty: Double, scale: Int): String {
        val safe = qty.coerceAtLeast(0.0)
        return java.math.BigDecimal.valueOf(safe)
            .setScale(scale.coerceIn(0, 8), java.math.RoundingMode.DOWN)
            .stripTrailingZeros()
            .toPlainString()
    }

    private fun formatOrderPrice(price: Double): String {
        return when {
            price >= 1000.0 -> String.format(Locale.US, "%.1f", price)
            price >= 1.0 -> String.format(Locale.US, "%.4f", price)
            price >= 0.001 -> String.format(Locale.US, "%.6f", price)
            else -> String.format(Locale.US, "%.8f", price)
        }
    }

    private fun signKrakenRequest(path: String, nonce: String, postData: String, base64Secret: String): String {
        val sha256 = MessageDigest.getInstance("SHA-256").digest((nonce + postData).toByteArray(Charsets.UTF_8))
        val pathBytes = path.toByteArray(Charsets.UTF_8)
        val message = ByteArray(pathBytes.size + sha256.size).apply {
            System.arraycopy(pathBytes, 0, this, 0, pathBytes.size)
            System.arraycopy(sha256, 0, this, pathBytes.size, sha256.size)
        }
        val decodedSecret = try {
            Base64.decode(base64Secret, Base64.DEFAULT)
        } catch (_: IllegalArgumentException) {
            throw IllegalArgumentException("Kraken API Secret must be valid Base64.")
        }
        val mac = Mac.getInstance("HmacSHA512").apply {
            init(SecretKeySpec(decodedSecret, "HmacSHA512"))
        }
        return Base64.encodeToString(mac.doFinal(message), Base64.NO_WRAP)
    }

    private fun hmacSha256Hex(data: String, secret: String): String {
        val mac = Mac.getInstance("HmacSHA256").apply {
            init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        }
        return mac.doFinal(data.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }

    private fun hmacSha384Hex(data: String, secret: String): String {
        val mac = Mac.getInstance("HmacSHA384").apply {
            init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA384"))
        }
        return mac.doFinal(data.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }

    private fun hmacSha256Base64(data: String, secret: String): String {
        val mac = Mac.getInstance("HmacSHA256").apply {
            init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        }
        return Base64.encodeToString(mac.doFinal(data.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
    }

    private fun urlEnc(value: String): String = URLEncoder.encode(value, "UTF-8")
}
