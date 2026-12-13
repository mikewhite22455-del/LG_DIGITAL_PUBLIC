package com.example.data.remote

import com.example.domain.engine.PoolProfitCompareEngine
import com.example.domain.models.MarketplaceOptimizerRow
import com.example.domain.models.MarketplaceOptimizerScan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Public NiceHash developer APIs only (no credentials). Used by the in-app
 * Marketplace Profit Optimizer for educational virtual-mining rankings.
 *
 * Official public surface (https://www.nicehash.com/software-developers):
 * - GET /main/public/simplemultialgo/info
 * - GET /main/public/buy/info
 * - GET /main/public/mining/algorithms
 * - GET /main/public/stats/global/current
 *
 * Private miner endpoints (HMAC X-Auth, VMDS) are handled separately and never
 * used to place orders or switch pools from this client.
 */
class NiceHashOptimizerClient {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(false)
        .build()

    /** Live seller paying map keyed by NiceHash algorithm id (e.g. SHA256). */
    suspend fun fetchPayingQuotes(): Result<Map<String, PoolProfitCompareEngine.NiceHashPayingQuote>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val simple = fetchJson(URL_SIMPLE)
                val rows = simple.optJSONArray("miningAlgorithms")
                    ?: throw IllegalStateException("NiceHash simplemultialgo missing miningAlgorithms")
                buildMap {
                    for (i in 0 until rows.length()) {
                        val row = rows.optJSONObject(i) ?: continue
                        val algo = row.optString("algorithm").uppercase()
                        if (algo.isBlank()) continue
                        put(
                            algo,
                            PoolProfitCompareEngine.NiceHashPayingQuote(
                                algorithm = algo,
                                paying = num(row.opt("paying")),
                                title = row.optString("title").ifBlank { algo }
                            )
                        )
                    }
                }
            }
        }

    // Both screens use the same validated public feed and never mix in sample revenue.
    private val marketplace by lazy { NiceHashMarketplaceClient() }

    suspend fun scanTop(limit: Int = 10): Result<MarketplaceOptimizerScan> =
        marketplace.scanNiceHashProfitOptimizer(limit).map { scan ->
            MarketplaceOptimizerScan(
                scannedAtMs = scan.scannedAtMs,
                sellerTop = scan.sellerTop10.map {
                    MarketplaceOptimizerRow(it.rank, it.algorithm, it.title, "seller",
                        paying = it.payingBtc, speed = it.speed, ticker = it.primaryCoin)
                },
                buyerTop = scan.buyerTop10.map {
                    MarketplaceOptimizerRow(it.rank, it.algorithm, it.title, "buyer",
                        ticker = it.ticker, unit = it.unit, minBidBtc = it.minPriceBtc)
                },
                sellerAlgorithmsScanned = scan.sellerMarketsScanned,
                buyerAlgorithmsScanned = scan.buyerMarketsScanned
            )
        }

    private fun num(value: Any?): Double = when (value) {
        null, JSONObject.NULL -> 0.0
        is Number -> value.toDouble().takeIf { it.isFinite() } ?: 0.0
        else -> value.toString().toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0
    }

    private fun fetchJson(url: String): JSONObject {
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "LG-Digital-NiceHash-Optimizer/1.0")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("NiceHash public API HTTP ${resp.code}")
            }
            val body = resp.body?.string().orEmpty()
            return JSONObject(body)
        }
    }

    companion object {
        private const val URL_SIMPLE = "https://api2.nicehash.com/main/public/simplemultialgo/info"
    }
}
