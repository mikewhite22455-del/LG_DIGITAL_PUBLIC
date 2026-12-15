package com.example.data.remote

import com.example.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.util.Locale
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

private val ndaxAccountSocketClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .retryOnConnectionFailure(false)
        .followRedirects(false)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()
}

internal fun ndaxAccountGateway(sockets: WebSocket.Factory = ndaxAccountSocketClient): NdaxReadOnlyGateway =
    NdaxReadOnlyGateway(sockets, "LGDigital-Android/${BuildConfig.VERSION_NAME}")

/** The Canadian Ndax AlphaPoint gateway: auth and balance reads on the same authenticated socket. */
internal class NdaxReadOnlyGateway(
    private val sockets: WebSocket.Factory,
    private val userAgent: String,
    private val timeoutMs: Long = 15_000L,
    private val nonce: () -> String = { nextNonce() }
) {
    internal data class Position(val symbol: String, val amount: Double, val hold: Double)

    fun readPositions(userId: String, apiKey: String, secret: String): List<Position> =
        authenticated(userId,apiKey,secret) { _, _, positions, _ -> positions }

    internal fun <T> authenticated(userId:String, apiKey:String, secret:String,
        block:(Int,Int,List<Position>,(String,JSONObject)->Any)->T):T {
        val numericUserId = userId.toIntOrNull()
        require(userId.matches(Regex("[0-9]+")) && numericUserId != null && numericUserId > 0) {
            "Enter your numeric Ndax User ID, not your email, account number or API key."
        }
        require(apiKey.isNotBlank() && secret.isNotBlank()) { "Enter the Ndax API key and secret." }
        val queue = LinkedBlockingQueue<Incoming>(32)
        val request = Request.Builder()
            .url("wss://api.ndax.io/WSGateway/")
            .header("User-Agent", userAgent)
            .build()
        val socket = sockets.newWebSocket(request, object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                if (!queue.offer(Incoming.Message(text))) webSocket.cancel()
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                queue.offer(Incoming.Closed)
                response?.body?.close()
            }
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                queue.offer(Incoming.Closed)
                webSocket.close(1000, null)
            }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                queue.offer(Incoming.Closed)
            }
        })

        try {
            val session = Session(socket, queue, timeoutMs)
            val stamp = nonce()
            val signed = signature(stamp + userId + apiKey, secret)
            val auth = session.call("AuthenticateUser", JSONObject()
                .put("APIKey", apiKey)
                .put("Signature", signed)
                .put("UserId", userId)
                .put("Nonce", stamp)) as? JSONObject
                ?: error("Ndax returned an invalid authentication response.")
            check(!auth.bool("locked")) { "Ndax reports the account is locked. Contact Ndax before retrying." }
            check(!auth.bool("requires2FA")) { "Ndax requested an additional sign-in step. Check API access in Ndax." }
            check(auth.bool("authenticated")) {
                "Ndax rejected authentication. Check your numeric User ID and case-sensitive key and secret."
            }

            val user = auth.field("user") as? JSONObject
            val returnedUserId = user?.int("userId")
            check(returnedUserId == null || returnedUserId == numericUserId) {
                "The authenticated Ndax user did not match the supplied User ID."
            }
            val oms = user?.int("omsId") ?: 1
            val account = user?.int("accountId") ?: run {
                val accounts = session.call("GetUserAccounts", JSONObject()
                    .put("OMSId", oms)
                    .put("UserId", numericUserId)) as? JSONArray
                    ?: error("Ndax returned an invalid account list.")
                val ids = (0 until accounts.length()).mapNotNull { index ->
                    when (val entry = accounts.opt(index)) {
                        is JSONObject -> {
                            check(entry.field("omsId") == null || entry.int("omsId") == oms)
                            check(entry.field("userId") == null || entry.int("userId") == numericUserId)
                            entry.int("accountId")
                        }
                        else -> entry?.toString()?.toIntOrNull()?.takeIf { it > 0 }
                    }
                }.distinct()
                check(ids.size == 1 && accounts.length() == 1) {
                    "Ndax did not identify a single default account. Check account access in Ndax."
                }
                ids.single()
            }
            val positions = session.call("GetAccountPositions", JSONObject()
                .put("OMSId", oms)
                .put("AccountId", account)) as? JSONArray
                ?: error("Ndax did not return an account balance list. Check account-read permission.")
            val rows = List(positions.length()) { i ->
                val row = positions.optJSONObject(i) ?: error("Ndax returned a malformed account balance.")
                val symbol = row.field("productSymbol")?.toString()?.trim()?.uppercase(Locale.US).orEmpty()
                val amount = row.field("amount")?.toString()?.toDoubleOrNull()
                val hold = row.field("hold")?.toString()?.toDoubleOrNull()
                check(row.int("accountId").let { it == null || it == account } &&
                    row.int("omsId").let { it == null || it == oms } &&
                    symbol.isNotBlank() && amount != null && amount.isFinite() && amount >= 0 &&
                    hold != null && hold.isFinite() && hold >= 0) {
                    "Ndax returned a malformed or mismatched account balance."
                }
                Position(symbol, amount, hold)
            }
            return block(oms, account, rows, session::call)
        } finally {
            // Never reuse or expose an authenticated socket, session token, or raw response.
            socket.cancel()
        }
    }

    private sealed interface Incoming {
        data class Message(val text: String) : Incoming
        data object Closed : Incoming
    }

    private class Session(
        private val socket: WebSocket,
        private val queue: LinkedBlockingQueue<Incoming>,
        private val timeoutMs: Long
    ) {
        private var sequence = 0
        fun call(method: String, payload: JSONObject): Any {
            sequence += 2
            val frame = JSONObject()
                .put("m", 0).put("i", sequence).put("n", method).put("o", payload.toString())
            check(socket.send(frame.toString())) { "Ndax connection closed before the request was sent." }
            val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs)
            while (true) {
                val remaining = deadline - System.nanoTime()
                check(remaining > 0) { "Ndax did not respond in time. Try again shortly." }
                val message = when (val item = queue.poll(remaining, TimeUnit.NANOSECONDS)) {
                    null -> error("Ndax did not respond in time. Try again shortly.")
                    Incoming.Closed -> error("Could not reach Ndax over its secure WebSocket. Check the connection and try again.")
                    is Incoming.Message -> item.text
                }
                val envelope = runCatching { JSONObject(message) }.getOrNull()
                    ?: error("Ndax returned an invalid WebSocket response.")
                val kind = envelope.optInt("m", -1)
                if (envelope.optInt("i", -1) != sequence || (kind != 1 && kind != 5)) continue
                if (kind == 5) error("Ndax rejected ${if (method == "AuthenticateUser") "authentication" else "the account read"}. Check key permissions and account access.")
                check(envelope.optString("n").equals(method, ignoreCase = true)) {
                    "Ndax replied to an unexpected request."
                }
                val value = when (val raw = envelope.opt("o")) {
                    is String -> runCatching {
                        val body = JSONTokener(raw)
                        body.nextValue().also { check(body.nextClean() == '\u0000') }
                    }.getOrNull()
                    is JSONObject, is JSONArray -> raw
                    else -> null
                } ?: error("Ndax returned an invalid response body.")
                if (value is JSONObject && (value.field("result") == false ||
                        (value.field("errorcode")?.toString()?.toIntOrNull() ?: 0) != 0)) {
                    error("Ndax did not authorize the request. Check your API credentials and account-read permission.")
                }
                return value
            }
        }
    }

    private companion object {
        private val lastNonce = AtomicLong()

        private fun nextNonce(): String = lastNonce.updateAndGet {
            maxOf(System.currentTimeMillis(), it + 1L)
        }.toString()

        private fun signature(message: String, secret: String): String = Mac.getInstance("HmacSHA256").run {
            init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
            doFinal(message.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it.toInt() and 0xff) }
        }

        private fun JSONObject.field(name: String): Any? =
            keys().asSequence().firstOrNull { it.equals(name, ignoreCase = true) }
                ?.let(::opt)?.takeUnless { it == JSONObject.NULL }

        private fun JSONObject.int(name: String): Int? =
            field(name)?.toString()?.toIntOrNull()?.takeIf { it > 0 }

        private fun JSONObject.bool(name: String): Boolean = field(name) == true
    }
}
