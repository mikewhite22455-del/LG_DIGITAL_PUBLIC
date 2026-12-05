package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class MiningPublicMarket(
    val rateBtcGhDay: Double,
    val btcUsd: Double,
    val cadPerUsd: Double?,
    val fxDate: String?,
    val fetchedAtMs: Long
)

class MiningPublicMarketClient {
    private val client = OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS).callTimeout(20, TimeUnit.SECONDS).build()

    private fun get(url: String): JSONObject {
        val request = Request.Builder().url(url).header("Accept", "application/json").get().build()
        return client.newCall(request).execute().use {
            check(it.isSuccessful) { "Public market feed unavailable. Enter a current quote manually." }
            JSONObject(it.body?.string().orEmpty())
        }
    }

    suspend fun fetch(algorithm: String): Result<MiningPublicMarket> = withContext(Dispatchers.IO) {
        runCatching {
            val rows = get(SMA_URL).getJSONArray("miningAlgorithms")
            val rate = (0 until rows.length()).mapNotNull { rows.optJSONObject(it) }
                .firstOrNull { it.optString("algorithm").equals(algorithm, ignoreCase = true) }
                ?.optDouble("paying")
            require(rate != null && rate.isFinite() && rate >= 0.0) { "No NiceHash market rate for this algorithm." }
            val spot = get(BTC_USD_URL).getJSONObject("data")
            check(spot.getString("currency") == "USD") { "BTC price currency mismatch." }
            val btcUsd = spot.getString("amount").toDouble()
            require(btcUsd.isFinite() && btcUsd > 0.0) { "BTC/USD price unavailable." }
            val fx = runCatching {
                val observations = get(FX_URL).getJSONArray("observations")
                val row = observations.getJSONObject(observations.length() - 1)
                val value = row.getJSONObject("FXUSDCAD").getString("v").toDouble()
                require(value.isFinite() && value > 0.0)
                value to row.getString("d")
            }.getOrNull()
            MiningPublicMarket(rate, btcUsd, fx?.first, fx?.second, System.currentTimeMillis())
        }
    }

    companion object {
        const val SMA_URL = "https://api2.nicehash.com/main/api/v2/public/simplemultialgo/info/"
        const val BTC_USD_URL = "https://api.coinbase.com/v2/prices/BTC-USD/spot"
        const val FX_URL = "https://www.bankofcanada.ca/valet/observations/FXUSDCAD/json?recent=1"
    }
}
