package com.example.data.remote

import com.example.domain.engine.PoolProfitCompareEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * ViaBTC **public** pool-state feed only (no API key).
 * Source: https://www.viabtc.com/res/pool/state/new
 *
 * Private worker/hashrate OpenAPI (X-API-KEY + IP allowlist) is intentionally
 * not called here — keep account credentials out of default scans.
 */
class ViaBtcPublicClient {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(false)
        .build()

    suspend fun fetchCoinQuotes(): Result<List<PoolProfitCompareEngine.ViaBtcCoinQuote>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val root = fetchJson(URL_POOL_STATE)
                if (root.optInt("code", -1) != 0) {
                    throw IllegalStateException(root.optString("message").ifBlank { "ViaBTC pool state error" })
                }
                val data = root.optJSONArray("data")
                    ?: throw IllegalStateException("ViaBTC pool state missing data")
                buildList {
                    for (i in 0 until data.length()) {
                        val row = data.optJSONObject(i) ?: continue
                        val coin = row.optString("coin").uppercase()
                        if (coin.isBlank()) continue
                        add(
                            PoolProfitCompareEngine.ViaBtcCoinQuote(
                                coin = coin,
                                miningAlgorithm = row.optString("mining_algorithm"),
                                hashUnit = row.optString("hash_unit").ifBlank { "TH/s" },
                                unitOutputCoin = num(row.opt("unit_output")),
                                unitOutputUsd = num(row.opt("unit_output_currency")),
                                coinPriceUsd = num(row.opt("coin_price"))
                            )
                        )
                    }
                }
            }
        }

    suspend fun quoteForCoin(coin: String): Result<PoolProfitCompareEngine.ViaBtcCoinQuote?> =
        fetchCoinQuotes().map { list ->
            list.firstOrNull { it.coin.equals(coin, ignoreCase = true) }
        }

    private fun fetchJson(url: String): JSONObject {
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "LG-Digital-ViaBTC-Compare/1.0")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("ViaBTC public API HTTP ${resp.code}")
            }
            return JSONObject(resp.body?.string().orEmpty())
        }
    }

    private fun num(value: Any?): Double = when (value) {
        null, JSONObject.NULL -> 0.0
        is Number -> value.toDouble().takeIf { it.isFinite() } ?: 0.0
        else -> value.toString().toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0
    }

    companion object {
        const val URL_POOL_STATE = "https://www.viabtc.com/res/pool/state/new"
    }
}
