package com.example.data.remote

import okhttp3.Request
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class NdaxReadOnlyGatewayTest {
    @Test
    fun signsAndReadsPositionsOverOneSocketIgnoringUnrelatedFrames() {
        val server = FixtureSocket { method, payload ->
            when (method) {
                "AuthenticateUser" -> {
                    assertEquals("96", payload.getString("UserId"))
                    assertEquals("123456", payload.getString("Nonce"))
                    assertEquals("FixtureKey", payload.getString("APIKey"))
                    assertEquals("7f91f2c06b2a3812f170361908d3ad6ee2d49d9d52fb356946cd252fcfd6f251",
                        payload.getString("Signature"))
                    assertFalse(payload.has("secret"))
                    JSONObject("""{"authenticated":true,"user":{"userId":96,"accountId":111,"omsId":3}}""")
                }

                "GetAccountPositions" -> {
                    assertEquals(3, payload.getInt("OMSId"))
                    assertEquals(111, payload.getInt("AccountId"))
                    JSONArray("""[{"omsId":3,"accountId":111,"productSymbol":"CAD","amount":22.5,"hold":7.0}]""")
                }

                else -> error("Unexpected operation")
            }
        }
        val balances = gateway(server).readPositions("96", "FixtureKey", "TestSecret")
        val position = balances.single()
        assertEquals("CAD", position.symbol)
        assertEquals(22.5, position.amount, 0.0)
        assertEquals(7.0, position.hold, 0.0)
        assertEquals(listOf("AuthenticateUser", "GetAccountPositions"), server.calls)
        assertEquals(1, server.connects)
        assertTrue(server.closed)
    }

    @Test
    fun canResolveOneAccountAndAcceptARealEmptyBalanceList() {
        val server = FixtureSocket { method, payload ->
            when (method) {
                "AuthenticateUser" -> JSONObject("""{"Authenticated":true,"User":{"UserId":96,"OMSId":1}}""")
                "GetUserAccounts" -> {
                    assertEquals(96, payload.getInt("UserId"))
                    JSONArray("[111]")
                }
                "GetAccountPositions" -> JSONArray()
                else -> error("Unexpected operation")
            }
        }
        assertEquals(emptyList<NdaxReadOnlyGateway.Position>(), gateway(server).readPositions("96", "FixtureKey", "TestSecret"))
        assertEquals(listOf("AuthenticateUser", "GetUserAccounts", "GetAccountPositions"), server.calls)
    }

    @Test
    fun canResolveOneAccountObjectAndRejectMultipleAccountObjects() {
        val single = FixtureSocket { method, payload ->
            when (method) {
                "AuthenticateUser" -> JSONObject("""{"Authenticated":true,"User":{"UserId":96,"OMSId":1}}""")
                "GetUserAccounts" -> {
                    assertEquals(96, payload.getInt("UserId"))
                    JSONArray("""[{"AccountId":111,"OMSId":1}]""")
                }
                "GetAccountPositions" -> {
                    assertEquals(111, payload.getInt("AccountId"))
                    JSONArray("""[{"omsId":1,"accountId":111,"productSymbol":"CAD","amount":10.0,"hold":0.0}]""")
                }
                else -> error("Unexpected operation")
            }
        }
        val position = gateway(single).readPositions("96", "FixtureKey", "TestSecret").single()
        assertEquals("CAD", position.symbol)
        assertEquals(10.0, position.amount, 0.0)
        assertEquals(0.0, position.hold, 0.0)
        assertEquals(listOf("AuthenticateUser", "GetUserAccounts", "GetAccountPositions"), single.calls)

        val multiple = FixtureSocket { method, _ ->
            if (method == "AuthenticateUser") JSONObject("""{"authenticated":true,"user":{"userId":96}}""")
            else JSONArray("""[{"accountId":111},{"accountId":222}]""")
        }
        val failure = assertThrows(IllegalStateException::class.java) {
            gateway(multiple).readPositions("96", "FixtureKey", "TestSecret")
        }
        assertTrue(failure.message.orEmpty().contains("single default account"))
        assertEquals(listOf("AuthenticateUser", "GetUserAccounts"), multiple.calls)
    }

    @Test
    fun rejectsInvalidFallbackBeforePositions() {
        for (row in listOf("""{"AccountId":0}""", """{"AccountId":1.5}""",
            """{"accountId":42,"OMSId":2}""", """{"AccountId":42,"UserId":97}""",
            """{"AccountId":42},42""", "null", "{}")) {
            val server = FixtureSocket { method, _ ->
                if (method == "AuthenticateUser") JSONObject("""{"authenticated":true,"user":{"userId":96}}""")
                else JSONArray("[$row]")
            }
            assertThrows(IllegalStateException::class.java) {
                gateway(server).readPositions("96", "FixtureKey", "TestSecret")
            }
            assertEquals(listOf("AuthenticateUser", "GetUserAccounts"), server.calls)
        }
    }

    @Test
    fun rejectsAuthWithoutReadingBalancesAndDoesNotExposeServerText() {
        val server = FixtureSocket { _, _ ->
            JSONObject("""{"authenticated":false,"errormsg":"TestSecret"}""")
        }
        val failure = assertThrows(IllegalStateException::class.java) {
            gateway(server).readPositions("96", "FixtureKey", "TestSecret")
        }
        assertTrue(failure.message.orEmpty().contains("rejected authentication"))
        assertFalse(failure.message.orEmpty().contains("TestSecret"))
        assertEquals(listOf("AuthenticateUser"), server.calls)
        assertTrue(server.closed)
    }

    @Test
    fun doesNotCallASecondAccountWhenDefaultIsAmbiguous() {
        val server = FixtureSocket { method, _ ->
            if (method == "AuthenticateUser") JSONObject("""{"authenticated":true,"user":{"userId":96}}""")
            else JSONArray("[111,222]")
        }
        val failure = assertThrows(IllegalStateException::class.java) {
            gateway(server).readPositions("96", "FixtureKey", "TestSecret")
        }
        assertTrue(failure.message.orEmpty().contains("single default account"))
        assertEquals(listOf("AuthenticateUser", "GetUserAccounts"), server.calls)
    }

    @Test
    fun doesNotReportErrorObjectsOrMismatchedHoldingsAsVerified() {
        for (wrongPayload in listOf(
            JSONObject("""{"result":false,"errorcode":20,"errormsg":"TestSecret"}"""),
            JSONObject("""{"result":true}"""),
            JSONArray("""[{"accountId":999,"productSymbol":"CAD","amount":0,"hold":0}]"""),
            JSONArray("""[{"accountId":111,"productSymbol":"CAD","amount":22.5}]""")
        )) {
            val server = FixtureSocket { method, _ ->
                if (method == "AuthenticateUser") JSONObject("""{"authenticated":true,"user":{"userId":96,"accountId":111,"omsId":1}}""")
                else wrongPayload
            }
            val failure = assertThrows(IllegalStateException::class.java) {
                gateway(server).readPositions("96", "FixtureKey", "TestSecret")
            }
            assertFalse(failure.message.orEmpty().contains("TestSecret"))
            assertTrue(server.closed)
        }
    }

    @Test
    fun rejectsInvalidUserIdBeforeNetworkAndTimesOutWithoutRetrying() {
        val server = FixtureSocket { _, _ -> null }
        val gateway = gateway(server, 10)
        assertThrows(IllegalArgumentException::class.java) {
            gateway.readPositions("a@example.test", "FixtureKey", "TestSecret")
        }
        assertEquals(0, server.connects)

        val failure = assertThrows(IllegalStateException::class.java) {
            gateway.readPositions("96", "FixtureKey", "TestSecret")
        }
        assertTrue(failure.message.orEmpty().contains("did not respond in time"))
        assertEquals(listOf("AuthenticateUser"), server.calls)
        assertTrue(server.closed)
    }

    @Test
    fun keepsExactSpendableBalanceFromTheWire() {
        val server = FixtureSocket { method, _ -> when (method) {
            "AuthenticateUser" -> JSONObject("""{"authenticated":true,"user":{"userId":96,"accountId":111,"omsId":3}}""")
            "GetAccountPositions" -> """[{"accountId":111,"productSymbol":"CAD","amount":9007199254740992.11,"hold":9007199254740992.10}]"""
            else -> error("Unexpected operation")
        } }
        val position = gateway(server).readPositions("96", "FixtureKey", "TestSecret").single()
        assertEquals(java.math.BigDecimal("0.01"), position.available)
    }

    private fun gateway(server: FixtureSocket, timeoutMs: Long = 1_000) =
        NdaxReadOnlyGateway(server, "LGDigital-Test", timeoutMs) { "123456" }

    internal class FixtureSocket(
        private val userAgent: String = "LGDigital-Test",
        val resolve: (String, JSONObject) -> Any?
    ) : WebSocket.Factory {
        val calls = mutableListOf<String>()
        var connects = 0
        var closed = false

        override fun newWebSocket(request: Request, listener: WebSocketListener): WebSocket {
            // OkHttp canonicalizes wss:// to https:// for its upgrade request.
            assertEquals("https://api.ndax.io/WSGateway/", request.url.toString())
            assertEquals(userAgent, request.header("User-Agent"))
            connects++
            return object : WebSocket {
                private var sessionCalls = 0
                override fun request() = request
                override fun queueSize() = 0L
                override fun send(bytes: ByteString) = false
                override fun close(code: Int, reason: String?) = true
                override fun cancel() { closed = true }
                override fun send(text: String): Boolean {
                    val incoming = JSONObject(text)
                    val method = incoming.getString("n")
                    val sequence = incoming.getInt("i")
                    assertEquals(0, incoming.getInt("m"))
                    calls += method
                    assertEquals(++sessionCalls * 2, sequence)
                    listener.onMessage(this, """{"m":3,"i":$sequence,"n":"unrelated","o":"{}"}""")
                    listener.onMessage(this, """{"m":1,"i":${sequence + 10},"n":"$method","o":"{}"}""")
                    val payload = resolve(method, JSONObject(incoming.getString("o"))) ?: return true
                    listener.onMessage(this, JSONObject()
                        .put("m", 1).put("i", sequence).put("n", method).put("o", payload.toString()).toString())
                    return true
                }
            }
        }
    }
}
