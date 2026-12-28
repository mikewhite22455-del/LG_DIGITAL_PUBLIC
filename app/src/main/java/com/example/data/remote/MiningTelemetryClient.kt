package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class NiceHashAlgorithm(val id: String, val title: String)

data class MiningTelemetryReading(
    val name: String,
    val model: String,
    val status: String,
    val hashrate: Double?,
    val hashrateUnit: String,
    val powerWatts: Double?,
    val observedAt: String
)

class MiningTelemetryClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun fetchNiceHashAlgorithms(): Result<List<NiceHashAlgorithm>> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(NICEHASH_ALGORITHMS_URL)
                .header("Accept", "application/json")
                .get().build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IllegalStateException("NiceHash algorithm feed is unavailable.")
                val root = JSONObject(response.body?.string().orEmpty())
                val values = root.optJSONArray("miningAlgorithms")
                    ?: throw IllegalStateException("NiceHash response did not contain its algorithm catalogue.")
                buildList {
                    for (index in 0 until values.length()) {
                        val row = values.optJSONObject(index) ?: continue
                        if (row.optBoolean("enabled", false)) {
                            val id = row.optString("algorithm").trim().take(40)
                            val title = row.optString("title", id).trim().take(60)
                            if (id.isNotBlank()) add(NiceHashAlgorithm(id, title))
                        }
                    }
                }.takeIf { it.isNotEmpty() } ?: throw IllegalStateException("NiceHash returned no enabled algorithms.")
            }
        }
    }

    // Legacy lg_mr_ pairing had no implementation on the unified account backend.
    // Fail closed: never send an encrypted token to a guessed or retired host.
    suspend fun fetch(pairingToken: String): Result<List<MiningTelemetryReading>> {
        return Result.failure(IllegalStateException(
            "Legacy device pairing is unavailable. Sign in to LG Digital Mining Monitor."
        ))
    }

    companion object {
        const val NICEHASH_ALGORITHMS_URL = "https://api2.nicehash.com/main/api/v2/mining/algorithms/"
        const val VIABTC_PRICING_URL = "https://www.viabtc.com/en/pricing"
        fun isValidPairingToken(value: String): Boolean = Regex("^lg_mr_[A-Za-z0-9_-]{43}$").matches(value)
    }
}
