package com.example.data.remote

import com.example.domain.engine.VirtualPackageScannerMath
import com.example.domain.engine.VirtualPackageScannerMath.EasyMiningOffer
import com.example.domain.engine.VirtualPackageScannerMath.Mode
import com.example.domain.engine.VirtualPackageScannerMath.RankedOffer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** Read-only solo package estimates. Shared ticket payout fractions are unverified. */
class NiceHashVirtualPackageClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(false)
        .build()

    suspend fun scan(mode: Mode, limit: Int = 10): Result<List<RankedOffer>> = withContext(Dispatchers.IO) {
        runCatching {
            when (mode) {
                Mode.HASHPOWER_RENTALS -> emptyList() // No independently verified pool quotes are connected yet.
                Mode.EASYMINING_PACKAGES -> VirtualPackageScannerMath.rankEasyMining(fetchEasyMining(), limit)
            }
        }
    }

    private fun fetchEasyMining() = parseSoloOffers(fetchJsonArrayOrWrapped(URL_SOLO))

    internal fun parseSoloOffers(solo: JSONArray): List<EasyMiningOffer> = buildList {
        for (i in 0 until solo.length()) {
            val row = solo.optJSONObject(i) ?: continue
            val ca = row.optJSONObject("currencyAlgo") ?: continue
            val algorithm = (ca.opt("miningAlgorithm") as? String)?.trim() ?: continue
            val currency = (ca.opt("currency") as? String)?.trim() ?: continue
            if (row.opt("available") != true || row.optString("status") != "A") continue
            val duration = row.optDouble("duration", Double.NaN)
            if (duration !in 1.0..Int.MAX_VALUE.toDouble() || duration % 1 != 0.0) continue
            add(EasyMiningOffer(
                id = row.optString("id"), name = row.optString("name").ifBlank { algorithm },
                kind = "solo", algorithm = algorithm, currency = currency,
                priceBtc = row.optDouble("price", Double.NaN),
                probabilityDenominator = row.optDouble("probability", Double.NaN),
                blockRewardCoin = ca.optDouble("blockRewardWithNhFee", Double.NaN),
                durationSec = duration.toInt(), available = true
            ))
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
                else -> JSONObject(body).getJSONArray("list")
            }
        }
    }

    companion object {
        private const val URL_SOLO = "https://api2.nicehash.com/main/api/v2/public/solo/package"
    }
}
