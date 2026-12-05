package com.example.data.remote

import com.example.domain.engine.VirtualPackageScannerMath
import com.example.domain.engine.VirtualPackageScannerMath.EasyMiningOffer
import com.example.domain.engine.VirtualPackageScannerMath.Mode
import com.example.domain.engine.VirtualPackageScannerMath.RankedOffer
import com.example.domain.engine.VirtualPackageScannerMath.RentalOffer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Public NiceHash feeds for dual-mode virtual mining scanner.
 * Rentals: buy/info + simplemultialgo + algorithms.
 * EasyMining: solo/package + solo/shared/order.
 * Read-only — never creates orders or tickets.
 */
class NiceHashVirtualPackageClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(false)
        .build()

    private data class PoolHint(val unitHint: String, val poolRevenue: Double)

    private val poolHints = mapOf(
        "SCRYPT" to PoolHint("GH", 0.002),
        "SHA256" to PoolHint("PH", 0.000445),
        "SHA256ASICBOOST" to PoolHint("PH", 0.000445),
        "KAWPOW" to PoolHint("MH", 0.000041),
        "KHEAVYHASH" to PoolHint("TH", 0.000171),
        "EQUIHASH" to PoolHint("Sol", 0.00009),
        "RANDOMX" to PoolHint("MH", 0.000101),
        "RANDOMXMONERO" to PoolHint("MH", 0.000101),
        "DAGGERHASHIMOTO" to PoolHint("MH", 0.000055),
        "ETCHASH" to PoolHint("MH", 0.000048),
        "AUTOLYKOS" to PoolHint("MH", 0.000048),
        "OCTOPUS" to PoolHint("MH", 0.000036),
        "ZELHASH" to PoolHint("Sol", 0.000029)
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

    suspend fun scan(mode: Mode, limit: Int = 10): Result<List<RankedOffer>> = withContext(Dispatchers.IO) {
        runCatching {
            when (mode) {
                Mode.HASHPOWER_RENTALS -> VirtualPackageScannerMath.rankRentals(fetchRentals(), limit)
                Mode.EASYMINING_PACKAGES -> VirtualPackageScannerMath.rankEasyMining(fetchEasyMining(), limit)
            }
        }
    }

    private suspend fun fetchRentals(): List<RentalOffer> = coroutineScope {
        val buyD = async { fetchJson(URL_BUY) }
        val simpleD = async { fetchJson(URL_SIMPLE) }
        val algoD = async { fetchJson(URL_ALGORITHMS) }
        val buy = buyD.await()
        val simple = simpleD.await()
        val algos = algoD.await()

        val titleMeta = mutableMapOf<String, JSONObject>()
        val payingByAlgo = mutableMapOf<String, Double>()
        algos.optJSONArray("miningAlgorithms")?.let { arr ->
            for (i in 0 until arr.length()) {
                val row = arr.optJSONObject(i) ?: continue
                titleMeta[row.optString("title")] = row
            }
        }
        simple.optJSONArray("miningAlgorithms")?.let { arr ->
            for (i in 0 until arr.length()) {
                val row = arr.optJSONObject(i) ?: continue
                payingByAlgo[row.optString("algorithm").uppercase()] = num(row.opt("paying"))
            }
        }

        val out = mutableListOf<RentalOffer>()
        buy.optJSONArray("miningAlgorithms")?.let { arr ->
            for (i in 0 until arr.length()) {
                val row = arr.optJSONObject(i) ?: continue
                val title = row.optString("name")
                val meta = titleMeta[title]
                val algorithm = meta?.optString("algorithm")?.ifBlank { null }
                    ?: title.uppercase().replace(" ", "")
                val marketFactor = num(meta?.opt("marketFactor") ?: meta?.opt("priceFactor"))
                val paying = payingByAlgo[algorithm.uppercase()] ?: 0.0
                // Live marketplace price only — never the static buy/info min_price floor.
                val livePrice = liveMarketPriceBtc(paying, marketFactor)
                val unit = row.optString("speed_text").ifBlank {
                    meta?.optString("displayMarketFactor").orEmpty()
                }.ifBlank {
                    meta?.optString("displayPriceFactor").orEmpty()
                }.ifBlank { "—" }
                val hint = poolHints[algorithm.uppercase().replace(" ", "")]
                val poolRevenue = hint?.let { convertRate(it.poolRevenue, it.unitHint, unit) }
                out += RentalOffer(
                    algorithm = algorithm,
                    title = title.ifBlank { algorithm },
                    unit = unit,
                    marketPriceBtcPerUnitDay = livePrice ?: 0.0,
                    poolRevenueHintBtcPerUnitDay = poolRevenue,
                    maxLimit = num(row.opt("max_limit")),
                    minAmountBtc = num(row.opt("min_amount"))
                )
            }
        }
        out
    }

    private fun fetchEasyMining(): List<EasyMiningOffer> {
        val solo = fetchJsonArrayOrWrapped(URL_SOLO)
        val sharedRoot = fetchJson(URL_SHARED)
        val shared = sharedRoot.optJSONArray("list") ?: JSONArray()
        val out = mutableListOf<EasyMiningOffer>()
        for (i in 0 until solo.length()) {
            val row = solo.optJSONObject(i) ?: continue
            out += parseSolo(row, "solo")
        }
        for (i in 0 until shared.length()) {
            val row = shared.optJSONObject(i) ?: continue
            val ticket = row.optJSONObject("currencyAlgoTicket") ?: row
            out += parseSolo(ticket, "team")
        }
        return out
    }

    private fun parseSolo(row: JSONObject, kind: String): EasyMiningOffer {
        val ca = row.optJSONObject("currencyAlgo") ?: JSONObject()
        return EasyMiningOffer(
            id = row.optString("id").ifBlank { "${kind}-${row.optString("name")}" },
            name = row.optString("name").ifBlank { kind },
            kind = kind,
            algorithm = ca.optString("miningAlgorithm").ifBlank { "UNKNOWN" },
            currency = ca.optString("currency").ifBlank { "BTC" },
            priceBtc = num(row.opt("price")),
            probabilityDenominator = num(row.opt("probability")).takeIf { it > 0 } ?: 1.0,
            blockRewardCoin = num(ca.opt("blockRewardWithNhFee")).takeIf { it > 0 }
                ?: num(ca.opt("blockReward")),
            durationSec = row.optInt("duration", 3600),
            available = row.optBoolean("available", true) && row.optString("status") != "D"
        )
    }

    private fun fetchJson(url: String): JSONObject {
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "LG-Digital-VirtualPackageScanner/1.0")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("NiceHash HTTP ${resp.code} for $url")
            return JSONObject(resp.body?.string().orEmpty())
        }
    }

    private fun fetchJsonArrayOrWrapped(url: String): JSONArray {
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "LG-Digital-VirtualPackageScanner/1.0")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("NiceHash HTTP ${resp.code} for $url")
            val body = resp.body?.string().orEmpty().trim()
            return when {
                body.startsWith("[") -> JSONArray(body)
                else -> JSONObject(body).optJSONArray("list") ?: JSONArray()
            }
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

    companion object {
        private const val URL_BUY = "https://api2.nicehash.com/main/public/buy/info"
        private const val URL_SIMPLE = "https://api2.nicehash.com/main/public/simplemultialgo/info"
        private const val URL_ALGORITHMS = "https://api2.nicehash.com/main/public/mining/algorithms"
        private const val URL_SOLO = "https://api2.nicehash.com/main/api/v2/public/solo/package"
        private const val URL_SHARED = "https://api2.nicehash.com/main/api/v2/public/solo/shared/order"
    }
}
