package com.example.data.remote

import com.example.data.local.EncryptedExchangeCredentials
import com.example.domain.models.ConnectedExchange
import com.example.domain.models.LiveExecutionRoute
import com.example.viewmodel.ExchangeHealthState
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.interfaces.ECPrivateKey
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.util.Base64

class CoinbaseCdpConnectionTest {
    private val name = "organizations/fixture-org/apiKeys/fixture-key"
    private val pair = newKey("secp256r1")

    @Test
    fun sec1AndPkcs8WithPasteArtifactsProduceRequestScopedTwoMinuteJwt() {
        val sec1 = pem("EC PRIVATE KEY", sec1(pair))
        val pkcs8 = pem("PRIVATE KEY", pair.private.encoded)
        val inputs = listOf(sec1, pkcs8, sec1.replace("\n", "\\n"), sec1.replace("\n", "\r\n"), "\"$sec1\"")
        val nonces = mutableSetOf<String>()
        for (input in inputs) {
            val jwt = CoinbaseCdpJwt.accountToken(name, input, 1230L)
            val (header, claims) = verifySignature(jwt)
            assertEquals("ES256", header.getString("alg"))
            assertEquals(name, header.getString("kid"))
            assertTrue(nonces.add(header.getString("nonce")))
            assertEquals("cdp", claims.getString("iss"))
            assertEquals(name, claims.getString("sub"))
            assertEquals(1230L, claims.getLong("nbf"))
            assertEquals(1350L, claims.getLong("exp"))
            assertEquals(CoinbaseCdpJwt.ACCOUNT_URI, claims.getString("uri"))
            assertFalse(jwt.contains('='))
        }
    }

    @Test
    fun rejectsMalformedOrUnsupportedPrivateKeysWithoutEchoingThem() {
        val malformed = "-----BEGIN EC PRIVATE KEY-----\nPRIVATE-MATERIAL-PLACEHOLDER\n-----END EC PRIVATE KEY-----"
        val p384 = pem("PRIVATE KEY", newKey("secp384r1").private.encoded)
        for (bad in listOf(malformed, p384, sec1(pair).decodeToString())) {
            val err = assertThrows(IllegalStateException::class.java) { CoinbaseCdpJwt.accountToken(name, bad) }
            assertFalse(err.message.orEmpty().contains("MATERIAL-PLACEHOLDER"))
            assertTrue(err.message.orEmpty().contains("ECDSA"))
        }
        assertThrows(IllegalArgumentException::class.java) {
            CoinbaseCdpJwt.accountToken("short-id", pem("EC PRIVATE KEY", sec1(pair)))
        }
    }

    @Test
    fun cachedBearerExpiresAtTheSecondAndCannotCarryOrderUri() {
        val token = CoinbaseCdpJwt.accountToken(name, pem("EC PRIVATE KEY", sec1(pair)), 1230L)
        assertEquals(token, CoinbaseCdpJwt.readExistingBearer(token, 1349L))
        assertThrows(IllegalStateException::class.java) { CoinbaseCdpJwt.readExistingBearer(token, 1350L) }
        assertThrows(IllegalStateException::class.java) { CoinbaseCdpJwt.readExistingBearer(token, 1229L) }
        val orderJwt = "eyJhbGciOiJFUzI1NiJ9.${url64("""{"exp":1350,"uri":"POST api.coinbase.com/api/v3/brokerage/orders"}""".toByteArray())}.AQ"
        assertThrows(IllegalStateException::class.java) { CoinbaseCdpJwt.readExistingBearer(orderJwt, 1230L) }
    }

    @Test
    fun actualExchangeConfigurationVerificationPreservesVaultPemAndUsesBearerGet() = runBlocking {
        val requests = mutableListOf<Request>()
        val client = httpClient(requests) { 200 to """{"accounts":[]}""" }
        val stored = stored(pem("EC PRIVATE KEY", sec1(pair)).replace("\n", "\\n"))
        val status = client.verifyExchangeConnectivity("coinbase", stored)
        assertEquals(ExchangeHealthState.CONNECTED, status.state)
        assertTrue(status.detail.contains("balance access verified"))
        val sent = requests.single()
        assertEquals("GET", sent.method)
        assertEquals("https://api.coinbase.com/api/v3/brokerage/accounts?limit=25", sent.url.toString())
        assertNull(sent.header("CB-ACCESS-SIGN"))
        assertEquals(CoinbaseCdpJwt.ACCOUNT_URI, verifySignature(bearer(sent)).second.getString("uri"))
    }

    @Test
    fun actualBalanceReadsAllCursorPagesWithFreshTokensAndCountsHeldCash() = runBlocking {
        val requests = mutableListOf<Request>()
        val client = httpClient(requests) {
            val last = it.url.queryParameter("cursor") != null
            if (!last) 200 to """{"has_next":true,"cursor":"next + /","accounts":[{"uuid":"1","currency":"USD","available_balance":{"value":"12"},"hold":{"value":"8"}}]}"""
            else 200 to """{"has_next":false,"accounts":[{"uuid":"2","currency":"USD","available_balance":{"value":"4"},"hold":{"value":"1"}}]}"""
        }
        val snap = balance(client).getOrThrow()
        assertTrue(snap.isSynced)
        assertEquals(16.0, snap.availableCashUsd, 0.0)
        assertEquals(25.0, snap.totalEquityUsd, 0.0)
        assertEquals("next + /", requests[1].url.queryParameter("cursor"))
        val nonces = requests.map { req ->
            assertEquals("GET", req.method)
            val (header, claims) = verifySignature(bearer(req))
            assertEquals(CoinbaseCdpJwt.ACCOUNT_URI, claims.getString("uri"))
            header.getString("nonce")
        }
        assertEquals(2, nonces.distinct().size)
    }

    @Test
    fun httpAuthErrorsAreRedactedAndNeverReportedConnected() = runBlocking {
        val requests = mutableListOf<Request>()
        val client = httpClient(requests) { 401 to """{"message":"PRIVATE FIXTURE PROVIDER TEXT"}""" }
        val state = client.verifyExchangeConnectivity("coinbase", stored())
        assertEquals(ExchangeHealthState.ERROR, state.state)
        assertFalse(state.detail.contains("PRIVATE FIXTURE"))
        assertTrue(state.detail.contains("View permission"))
        assertEquals(1, requests.size)
    }

    @Test
    fun repeatedCursorDoesNotPublishPartialSnapshot() = runBlocking {
        val requests = mutableListOf<Request>()
        val client = httpClient(requests) { 200 to """{"has_next":true,"cursor":"same","accounts":[]}""" }
        assertTrue(balance(client).exceptionOrNull()?.message.orEmpty().contains("no partial"))
        assertEquals(2, requests.size)
    }

    @Test
    fun cdpEcdsaKeysSignLiveMarketOrdersAndStaticBearerStaysReadOnly() = runBlocking {
        val requests = mutableListOf<Request>()
        val client = httpClient(requests) { req ->
            when {
                req.method == "POST" && req.url.encodedPath == "/api/v3/brokerage/orders" ->
                    200 to """{"success":true,"success_response":{"order_id":"cb-ord-9001"}}"""
                req.method == "GET" && req.url.encodedPath == "/api/v3/brokerage/orders/historical/cb-ord-9001" ->
                    200 to """{"order":{"order_id":"cb-ord-9001","filled_size":"0.0005","filled_value":"42.50","average_filled_price":"85000.0"}}"""
                else -> error("Unexpected Coinbase request: ${req.method} ${req.url}")
            }
        }
        assertFalse(client.isReadOnlyRoute(LiveExecutionRoute.COINBASE_DIRECT, stored()))
        val staticBearer = EncryptedExchangeCredentials(coinbaseApiKey = name, coinbaseApiSecret = "eyJ.static.token")
        assertTrue(client.isReadOnlyRoute(LiveExecutionRoute.COINBASE_DIRECT, staticBearer))

        val cdpStatus = client.getConnectorStatuses(stored())
            .first { it.route == LiveExecutionRoute.COINBASE_DIRECT }
        assertTrue(cdpStatus.isConfigured)
        assertFalse(cdpStatus.isReadOnly)
        assertTrue(cdpStatus.supportsLiveAutopilot)

        if (!ReviewTrading.enabled) {
            val blocked = client.executeLiveOrder(
                LiveExecutionRoute.COINBASE_DIRECT, ConnectedExchange.COINBASE, "BTC", true, 42.50, 85000.0,
                "autopilot_test", stored()
            )
            assertTrue(blocked.exceptionOrNull()?.message.orEmpty().contains("Live trading disabled"))
            assertTrue(requests.isEmpty())
            return@runBlocking
        }

        val liveReceipt = client.executeLiveOrder(
            LiveExecutionRoute.COINBASE_DIRECT, ConnectedExchange.COINBASE, "BTC", true, 42.50, 85000.0,
            "autopilot_test", stored()
        ).getOrThrow()
        assertEquals("cb-ord-9001", liveReceipt.exchangeOrderId)
        assertEquals(0.0005, liveReceipt.filledQuantity ?: 0.0, 1e-8)
        assertEquals(85000.0, liveReceipt.fillPriceUsd ?: 0.0, 0.01)
        assertEquals(2, requests.size)
        assertEquals("POST api.coinbase.com/api/v3/brokerage/orders", verifySignature(bearer(requests[0])).second.getString("uri"))
        assertEquals("GET api.coinbase.com/api/v3/brokerage/orders/historical/cb-ord-9001", verifySignature(bearer(requests[1])).second.getString("uri"))

        val staticResult = client.executeLiveOrder(
            LiveExecutionRoute.COINBASE_DIRECT, ConnectedExchange.COINBASE, "BTC", true, 25.0, 85000.0,
            "fixture", staticBearer
        )
        assertTrue(staticResult.exceptionOrNull()?.message.orEmpty().contains("balance reads only"))
    }

    private fun newKey(name: String) = KeyPairGenerator.getInstance("EC").run {
        initialize(ECGenParameterSpec(name))
        generateKeyPair()
    }

    private fun stored(secret: String = pem("EC PRIVATE KEY", sec1(pair))) =
        EncryptedExchangeCredentials(coinbaseApiKey = name, coinbaseApiSecret = secret)

    private suspend fun balance(client: LiveTradingClient) = client.fetchLiveAccountBalance(
        LiveExecutionRoute.COINBASE_DIRECT, stored(), emptyMap(), 1.4
    )

    private fun httpClient(requests: MutableList<Request>, reply: (Request) -> Pair<Int, String>): LiveTradingClient {
        val mocked = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            requests += request
            val (code, body) = reply(request)
            Response.Builder().request(request).code(code).protocol(Protocol.HTTP_1_1)
                .message("Fixture").body(body.toResponseBody("application/json".toMediaType())).build()
        }.build()
        return LiveTradingClient(coinbaseCalls = mocked)
    }

    private fun bearer(request: Request) = checkNotNull(request.header("Authorization")).removePrefix("Bearer ")

    private fun verifySignature(token: String): Pair<JSONObject, JSONObject> {
        val parts = token.split('.')
        assertEquals(3, parts.size)
        val signature = Base64.getUrlDecoder().decode(parts[2])
        assertEquals(64, signature.size)
        assertTrue(Signature.getInstance("SHA256withECDSAinP1363Format").run {
            initVerify(pair.public)
            update((parts[0] + "." + parts[1]).toByteArray(Charsets.US_ASCII))
            verify(signature)
        })
        return JSONObject(String(Base64.getUrlDecoder().decode(parts[0]), Charsets.UTF_8)) to
            JSONObject(String(Base64.getUrlDecoder().decode(parts[1]), Charsets.UTF_8))
    }

    private fun pem(label: String, der: ByteArray) =
        "-----BEGIN $label-----\n" + Base64.getEncoder().encodeToString(der).chunked(64).joinToString("\n") +
            "\n-----END $label-----"

    private fun url64(bytes: ByteArray) = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

    private fun sec1(pair: KeyPair): ByteArray {
        fun fixed(bytes: ByteArray) = ByteArray((32 - bytes.size).coerceAtLeast(0)) + bytes.takeLast(32).toByteArray()
        fun der(tag: Int, bytes: ByteArray) = byteArrayOf(tag.toByte(), bytes.size.toByte()) + bytes
        val pub = pair.public as ECPublicKey
        val point = byteArrayOf(0, 4) + fixed(pub.w.affineX.toByteArray()) + fixed(pub.w.affineY.toByteArray())
        val namedCurve = byteArrayOf(6, 8, 42, -122, 72, -50, 61, 3, 1, 7)
        return der(0x30, byteArrayOf(2, 1, 1) +
            der(4, fixed((pair.private as ECPrivateKey).s.toByteArray())) +
            der(0xa0, namedCurve) + der(0xa1, der(3, point)))
    }

    @Test fun reviewKeepsCashInItsOriginalCurrency() = runBlocking {
        val req = mutableListOf<Request>()
        val client = httpClient(req) { 200 to """{"accounts":[
            {"currency":"CAD","ready":true,"active":true,"retail_portfolio_id":"one","available_balance":{"currency":"CAD","value":"14.12"}},
            {"currency":"USD","ready":true,"active":true,"retail_portfolio_id":"one","available_balance":{"currency":"USD","value":"5.76"}},
            {"currency":"USDC","available_balance":{"currency":"USDC","value":"40"}}
        ]}""" }
        val actual = client.reviewCash(SpotVenue.COINBASE,stored())
        assertEquals(mapOf("CAD" to "14.12".toBigDecimal(),"USD" to "5.76".toBigDecimal()),actual)
        assertEquals("GET",req.single().method)
    }

    @Test fun reviewRejectsCrossPortfolioCash() = runBlocking {
        val client = httpClient(mutableListOf()) { 200 to """{"accounts":[
            {"currency":"CAD","ready":true,"active":true,"retail_portfolio_id":"one","available_balance":{"currency":"CAD","value":"14.12"}},
            {"currency":"USD","ready":true,"active":true,"retail_portfolio_id":"two","available_balance":{"currency":"USD","value":"5.76"}}
        ]}""" }
        assertTrue(runCatching { client.reviewCash(SpotVenue.COINBASE,stored()) }.isFailure)
    }
}
