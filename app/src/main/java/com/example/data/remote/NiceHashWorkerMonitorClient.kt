package com.example.data.remote

import com.example.data.local.NiceHashReadOnlyCredentials
import com.example.domain.models.MiningWorkerSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Optional NiceHash **read-only** worker / algo stats.
 *
 * Auth: HMAC-SHA256 per https://www.nicehash.com/docs/ (X-Time, X-Nonce,
 * X-Organization-Id, X-Request-Id, X-Auth). Requires VMDS permission only.
 *
 * Explicitly does **not** call order-book, order create, or pool-switch APIs.
 * Without credentials, returns educational demo snapshots so the UI stays usable.
 */
class NiceHashWorkerMonitorClient {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(false)
        .build()

    suspend fun listWorkers(credentials: NiceHashReadOnlyCredentials?): Result<List<MiningWorkerSnapshot>> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (credentials == null || !credentials.isComplete) {
                    return@runCatching demoWorkers()
                }
                val path = "/main/api/v2/mining/algo/stats"
                val body = signedGet(path, "", credentials)
                parseAlgoStats(body)
            }
        }

    private fun parseAlgoStats(root: JSONObject): List<MiningWorkerSnapshot> {
        val algorithms = root.optJSONObject("algorithms") ?: return demoWorkers()
        val keys = algorithms.keys()
        val out = mutableListOf<MiningWorkerSnapshot>()
        var idx = 0
        while (keys.hasNext()) {
            val algo = keys.next()
            val row = algorithms.optJSONObject(algo) ?: continue
            val active = row.optBoolean("isActive", false)
            val accepted = row.optDouble("speedAccepted", 0.0)
            val suffix = row.optString("displaySuffix").ifBlank { "H/s" }
            out += MiningWorkerSnapshot(
                workerId = "algo-$algo",
                name = "Org · $algo",
                algorithm = algo,
                status = if (active) "ACTIVE" else "IDLE",
                speedAcceptedLabel = "${"%.2f".format(accepted)} $suffix",
                profitabilityBtc = row.optDouble("profitability", Double.NaN)
                    .takeIf { it.isFinite() },
                source = "nicehash-private-vmds"
            )
            idx++
            if (idx >= 24) break
        }
        return out.ifEmpty { demoWorkers() }
    }

    private fun signedGet(
        path: String,
        query: String,
        credentials: NiceHashReadOnlyCredentials
    ): JSONObject {
        val time = System.currentTimeMillis().toString()
        val nonce = UUID.randomUUID().toString()
        val requestId = UUID.randomUUID().toString()
        val input = buildString {
            append(credentials.apiKey)
            append(0.toChar())
            append(time)
            append(0.toChar())
            append(nonce)
            append(0.toChar())
            append(0.toChar()) // empty x-organization field separator slot per docs
            append(credentials.organizationId)
            append(0.toChar())
            append(0.toChar())
            append("GET")
            append(0.toChar())
            append(path)
            append(0.toChar())
            append(query)
        }
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(credentials.apiSecret.toByteArray(StandardCharsets.ISO_8859_1), "HmacSHA256"))
        val signature = mac.doFinal(input.toByteArray(StandardCharsets.ISO_8859_1))
            .joinToString("") { "%02x".format(it) }
        val url = if (query.isBlank()) "$BASE$path" else "$BASE$path?$query"
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("X-Time", time)
            .header("X-Nonce", nonce)
            .header("X-Organization-Id", credentials.organizationId)
            .header("X-Request-Id", requestId)
            .header("X-Auth", "${credentials.apiKey}:$signature")
            .header("User-Agent", "LG-Digital-NiceHash-Monitor/1.0")
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("NiceHash mining stats HTTP ${resp.code}")
            }
            return JSONObject(body)
        }
    }

    companion object {
        private const val BASE = "https://api2.nicehash.com"

        fun demoWorkers(): List<MiningWorkerSnapshot> = listOf(
            MiningWorkerSnapshot(
                workerId = "demo-z15-pro-01",
                name = "Z15-Pro-Rack-A1 (demo)",
                algorithm = "EQUIHASH",
                status = "DEMO",
                speedAcceptedLabel = "838.4 kSol/s",
                profitabilityBtc = null,
                source = "local-demo"
            ),
            MiningWorkerSnapshot(
                workerId = "demo-s21-pro-01",
                name = "S21-Pro-Hydro-B2 (demo)",
                algorithm = "SHA256",
                status = "DEMO",
                speedAcceptedLabel = "233.1 TH/s",
                profitabilityBtc = null,
                source = "local-demo"
            ),
            MiningWorkerSnapshot(
                workerId = "demo-gpu-01",
                name = "RTX-4090-Desk (demo)",
                algorithm = "KAWPOW",
                status = "DEMO",
                speedAcceptedLabel = "45.2 MH/s",
                profitabilityBtc = null,
                source = "local-demo"
            )
        )
    }
}
