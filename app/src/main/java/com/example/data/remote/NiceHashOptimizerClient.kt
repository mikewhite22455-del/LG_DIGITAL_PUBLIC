package com.example.data.remote

import com.example.domain.engine.PoolProfitCompareEngine
import com.example.domain.models.MarketplaceOptimizerRow
import com.example.domain.models.MarketplaceOptimizerScan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.math.log10
import kotlin.math.max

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

    private val buyerHints = mapOf(
        "SCRYPT" to Hint("LTC/DOGE", "GH", 0.002),
        "SHA256" to Hint("BTC", "PH", 0.000445),
        "SHA256ASICBOOST" to Hint("BTC", "PH", 0.000445),
        "KAWPOW" to Hint("RVN", "MH", 0.000041),
        "RANDOMX" to Hint("XMR", "MH", 0.000101),
        "KHEAVYHASH" to Hint("KAS", "TH", 0.000171),
        "DAGGERHASHIMOTO" to Hint("ETC", "MH", 0.000055),
        "AUTOLYKOS" to Hint("ERG", "MH", 0.000048),
        "OCTOPUS" to Hint("CFX", "MH", 0.000036),
        "ZELHASH" to Hint("FLUX", "Sol", 0.000029)
    )

    private val unitScale = mapOf(
        "H" to 1.0,
        "KH" to 1e3,
        "MH" to 1e6,
        "GH" to 1e9,
        "TH" to 1e12,
        "PH" to 1e15,
        "EH" to 1e18,
        "SOL" to 1.0
    )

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

    suspend fun scanTop(limit: Int = 10): Result<MarketplaceOptimizerScan> = withContext(Dispatchers.IO) {
        runCatching {
            coroutineScope {
                val simpleDeferred = async { fetchJson(URL_SIMPLE) }
                val buyDeferred = async { fetchJson(URL_BUY) }
                val algorithmsDeferred = async { fetchJson(URL_ALGORITHMS) }
                val simple = simpleDeferred.await()
                val buy = buyDeferred.await()
                val algorithms = algorithmsDeferred.await()

                val simpleRows = simple.optJSONArray("miningAlgorithms")
                val buyRows = buy.optJSONArray("miningAlgorithms")
                val algoRows = algorithms.optJSONArray("miningAlgorithms")

                val titleMeta = mutableMapOf<String, JSONObject>()
                val simpleByAlgo = mutableMapOf<String, JSONObject>()
                if (algoRows != null) {
                    for (i in 0 until algoRows.length()) {
                        val row = algoRows.optJSONObject(i) ?: continue
                        val title = row.optString("title")
                        if (title.isNotBlank()) titleMeta[title] = row
                    }
                }
                if (simpleRows != null) {
                    for (i in 0 until simpleRows.length()) {
                        val row = simpleRows.optJSONObject(i) ?: continue
                        val algo = row.optString("algorithm")
                        if (algo.isNotBlank()) simpleByAlgo[algo] = row
                    }
                }

                val sellers = mutableListOf<MarketplaceOptimizerRow>()
                if (simpleRows != null) {
                    for (i in 0 until simpleRows.length()) {
                        val row = simpleRows.optJSONObject(i) ?: continue
                        sellers += scoreSeller(row)
                    }
                }

                val buyers = mutableListOf<MarketplaceOptimizerRow>()
                if (buyRows != null) {
                    for (i in 0 until buyRows.length()) {
                        val row = buyRows.optJSONObject(i) ?: continue
                        val meta = titleMeta[row.optString("name")]
                        val algorithm = meta?.optString("algorithm")
                            ?.takeIf { it.isNotBlank() }
                            ?: row.optString("name").uppercase()
                        val simpleRow = simpleByAlgo[algorithm]
                        val marketFactor = num(meta?.opt("marketFactor") ?: meta?.opt("priceFactor"))
                        val paying = num(simpleRow?.opt("paying"))
                        val marketPrice = liveMarketPriceBtc(paying, marketFactor)
                        val marketUnit = row.optString("speed_text")
                            .ifBlank { meta?.optString("displayMarketFactor").orEmpty() }
                            .ifBlank { meta?.optString("displayPriceFactor").orEmpty() }
                        buyers += scoreBuyer(row, algorithm, marketPrice, marketUnit)
                    }
                }

                MarketplaceOptimizerScan(
                    scannedAtMs = System.currentTimeMillis(),
                    sellerTop = rankTop(sellers, limit),
                    buyerTop = rankTop(buyers, limit),
                    sellerAlgorithmsScanned = simpleRows?.length() ?: 0,
                    buyerAlgorithmsScanned = buyRows?.length() ?: 0
                )
            }
        }
    }

    private fun scoreSeller(row: JSONObject): MarketplaceOptimizerRow {
        val paying = num(row.opt("paying"))
        val speed = num(row.opt("speed"))
        val logSpeed = log10(max(speed, 1.0))
        val score = paying * 1e12 * (1.0 + logSpeed / 10.0)
        return MarketplaceOptimizerRow(
            rank = 0,
            algorithm = row.optString("algorithm"),
            title = row.optString("title").ifBlank { row.optString("algorithm") },
            side = "seller",
            profitScore = score,
            paying = paying,
            speed = speed
        )
    }

    private fun scoreBuyer(
        row: JSONObject,
        algorithm: String,
        marketPrice: Double?,
        marketUnit: String
    ): MarketplaceOptimizerRow {
        val title = row.optString("name")
        val algoKey = algorithm.uppercase().replace(" ", "")
        val hint = buyerHints[algoKey]
        val unit = marketUnit.ifBlank { hint?.unitHint.orEmpty() }.ifBlank { "—" }
        val livePrice = marketPrice?.takeIf { it.isFinite() && it > 0.0 }
        val poolRevenue = hint?.let { convertRate(it.poolRevenue, it.unitHint, unit) }
        val edgePct = if (poolRevenue != null && livePrice != null && livePrice > 0.0) {
            ((poolRevenue - livePrice) / livePrice) * 100.0
        } else {
            null
        }
        val availability = num(row.opt("max_limit"))
        val edgeScore = if (edgePct == null) 0.0 else max(edgePct, -50.0) + 50.0
        val liqBoost = log10(max(availability, 1.0)) * 2.0
        return MarketplaceOptimizerRow(
            rank = 0,
            algorithm = algorithm,
            title = title.ifBlank { algorithm },
            side = "buyer",
            profitScore = edgeScore * 10.0 + liqBoost,
            ticker = hint?.ticker ?: "—",
            unit = unit,
            marketPrice = livePrice,
            poolRevenue = poolRevenue,
            edgePct = edgePct,
            worthIt = edgePct != null && edgePct > 3.0,
            maxLimit = availability
        )
    }

    private fun rankTop(items: List<MarketplaceOptimizerRow>, limit: Int): List<MarketplaceOptimizerRow> {
        val cleaned = items.mapNotNull { row ->
            val score = row.profitScore
            if (!score.isFinite()) null else row.copy(profitScore = score)
        }.sortedByDescending { it.profitScore }.take(limit)
        return cleaned.mapIndexed { index, row ->
            row.copy(rank = index + 1, profitScore = (row.profitScore * 100.0).toLong() / 100.0)
        }
    }

    private fun liveMarketPriceBtc(paying: Double, marketFactor: Double): Double? {
        if (paying <= 0.0 || marketFactor <= 0.0) return null
        val price = paying * marketFactor / 1e8
        return price.takeIf { it.isFinite() && it > 0.0 }
    }

    private fun convertRate(rate: Double, fromUnit: String, toUnit: String): Double? {
        val src = normalizeUnit(fromUnit)
        val dst = normalizeUnit(toUnit)
        if (src.isBlank() || dst.isBlank()) return null
        if (src == dst) return rate
        val srcScale = unitScale[src] ?: return null
        val dstScale = unitScale[dst] ?: return null
        if ((src == "SOL") != (dst == "SOL")) return null
        return rate * (dstScale / srcScale)
    }

    private fun normalizeUnit(unit: String): String =
        unit.trim().uppercase().replace("/S", "")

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

    private data class Hint(val ticker: String, val unitHint: String, val poolRevenue: Double)

    companion object {
        private const val URL_SIMPLE = "https://api2.nicehash.com/main/public/simplemultialgo/info"
        private const val URL_BUY = "https://api2.nicehash.com/main/public/buy/info"
        private const val URL_ALGORITHMS = "https://api2.nicehash.com/main/public/mining/algorithms"
    }
}
