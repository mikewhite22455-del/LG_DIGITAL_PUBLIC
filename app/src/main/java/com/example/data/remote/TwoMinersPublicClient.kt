package com.example.data.remote

import android.content.Context
import com.example.domain.models.MarketTicker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

data class TwoMinersCoinMeta(
    val code: String,          // e.g. "ZEC"
    val apiSubdomain: String,  // e.g. "zec" -> https://zec.2miners.com/api/...
    val name: String,
    val algorithm: String,
    val algoCode: String,
    val blockRewardCoin: Double,
    val blockTimeSec: Double,
    val rewardDivisor: Double, // satoshi/atomic unit divisor returned by /api/accounts
    val minPayoutCoin: Double,
    val benchmarkHashrate: Double,
    val benchmarkUnit: String,
    val benchmarkLabel: String,
    val benchmarkWatts: Int
)

data class TwoMinersPoolLiveStat(
    val meta: TwoMinersCoinMeta,
    val poolHashrateRaw: Double,
    val poolHashrateLabel: String,
    val minersTotal: Int,
    val networkDifficulty: Double,
    val blockHeight: Long,
    val luckPct: Double,
    val estDailyCoinForBenchmark: Double,
    val estDailyUsdForBenchmark: Double,
    val coinPriceUsd: Double,
    val change24hPct: Double,
    val poolUrl: String,
    val fetchedAtMs: Long
)

data class TwoMinersWorkerInfo(
    val name: String,
    val currentHashrate: Double,
    val avgHashrate: Double,
    val lastBeatSec: Long,
    val offline: Boolean
)

data class TwoMinersAccountSnapshot(
    val coinCode: String,
    val address: String,
    val currentHashrate: Double,
    val avgHashrate24h: Double,
    val currentHashrateLabel: String,
    val avgHashrateLabel: String,
    val unpaidBalanceCoin: Double,
    val totalPaidCoin: Double,
    val reward24hCoin: Double,
    val workersOnline: Int,
    val workersOffline: Int,
    val workers: List<TwoMinersWorkerInfo>,
    val minPayoutCoin: Double,
    val fetchedAtMs: Long
)

data class SavedTwoMinersWallet(
    val coinCode: String,
    val address: String
)

/**
 * Direct read-only public REST client for 2Miners (https://<coin>.2miners.com/api/stats
 * and https://<coin>.2miners.com/api/accounts/<address>) — requires zero API keys.
 */
class TwoMinersPublicClient {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(14, TimeUnit.SECONDS)
        .callTimeout(18, TimeUnit.SECONDS)
        .build()

    suspend fun fetchAllPoolStats(
        tickers: List<MarketTicker>
    ): Result<List<TwoMinersPoolLiveStat>> = withContext(Dispatchers.IO) {
        runCatching {
            val tickerBySym = tickers.associateBy { it.symbol.uppercase(Locale.US) }
            coroutineScope {
                SUPPORTED_COINS.map { meta ->
                    async {
                        runCatching {
                            val json = fetchJson("https://${meta.apiSubdomain}.2miners.com/api/stats")
                            val nodes = json.optJSONArray("nodes")
                            val node0 = nodes?.optJSONObject(0)
                            val difficulty = num(node0?.opt("difficulty"))
                            val height = node0?.optLong("height", 0L) ?: 0L
                            val poolHash = num(json.opt("hashrate"))
                            val miners = json.optInt("minersTotal", 0)
                            val luckObj = json.optJSONObject("luck")
                            val luckPct = num(luckObj?.optJSONObject("64")?.opt("luck"))
                                .takeIf { it > 0.0 }
                                ?: num(luckObj?.optJSONObject("16")?.opt("luck"))
                                    .takeIf { it > 0.0 }
                                ?: 100.0

                            val ticker = tickerBySym[meta.code]
                            val coinPriceUsd = ticker?.priceUsd?.takeIf { it > 0.0 }
                                ?: fallbackPriceUsd(meta.code)
                            val change24h = ticker?.change24hPct ?: 0.0

                            // Estimate network hashrate from live difficulty & target block time
                            // Standard PoW formula: dailyCoin = (rigHash / netHash) * (86400 / blockTime) * blockReward * (1 - 0.01)
                            val benchNative = com.example.domain.engine.PoolProfitCompareEngine.hashrateToNativeUnits(
                                meta.benchmarkHashrate,
                                meta.benchmarkUnit
                            )
                            val netHash = estimateNetworkHashrate(meta, difficulty, poolHash)
                            val dailyBlocks = 86_400.0 / meta.blockTimeSec.coerceAtLeast(1.0)
                            val estDailyCoin = if (netHash > 0.0 && benchNative > 0.0) {
                                (benchNative / netHash) * dailyBlocks * meta.blockRewardCoin * 0.99
                            } else 0.0
                            val estDailyUsd = (estDailyCoin * coinPriceUsd).takeIf { it.isFinite() && it >= 0.0 } ?: 0.0

                            TwoMinersPoolLiveStat(
                                meta = meta,
                                poolHashrateRaw = poolHash,
                                poolHashrateLabel = formatHashrate(poolHash, meta.benchmarkUnit.contains("Sol", ignoreCase = true)),
                                minersTotal = miners,
                                networkDifficulty = difficulty,
                                blockHeight = height,
                                luckPct = luckPct * if (luckPct in 0.01..5.0) 100.0 else 1.0,
                                estDailyCoinForBenchmark = estDailyCoin,
                                estDailyUsdForBenchmark = estDailyUsd,
                                coinPriceUsd = coinPriceUsd,
                                change24hPct = change24h,
                                poolUrl = "https://2miners.com/${meta.apiSubdomain}-mining-pool",
                                fetchedAtMs = System.currentTimeMillis()
                            )
                        }.getOrNull()
                    }
                }.awaitAll().filterNotNull()
            }
        }
    }

    suspend fun fetchAccount(
        coinCode: String,
        rawAddress: String
    ): Result<TwoMinersAccountSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanAddr = rawAddress.trim().replace(Regex("\\s+"), "")
            require(cleanAddr.length >= 12) { "Enter a valid 2Miners wallet address." }
            val meta = SUPPORTED_COINS.firstOrNull { it.code.equals(coinCode, ignoreCase = true) }
                ?: SUPPORTED_COINS.first()
            val url = "https://${meta.apiSubdomain}.2miners.com/api/accounts/$cleanAddr"
            val json = fetchJson(url)
            val stats = json.optJSONObject("stats")
            val isSol = meta.benchmarkUnit.contains("Sol", ignoreCase = true)

            val curHash = num(json.opt("currentHashrate"))
            val avgHash = num(json.opt("hashrate"))
            val unpaidRaw = num(stats?.opt("balance"))
            val paidRaw = num(stats?.opt("paid"))
            val reward24hRaw = num(json.opt("24hreward"))
            val workersOnline = json.optInt("workersOnline", 0)
            val workersOffline = json.optInt("workersOffline", 0)

            val workersObj = json.optJSONObject("workers")
            val workersList = buildList {
                if (workersObj != null) {
                    val keys = workersObj.keys()
                    while (keys.hasNext()) {
                        val name = keys.next()
                        val w = workersObj.optJSONObject(name) ?: continue
                        add(
                            TwoMinersWorkerInfo(
                                name = name,
                                currentHashrate = num(w.opt("hr")),
                                avgHashrate = num(w.opt("hr2")),
                                lastBeatSec = w.optLong("lastBeat", 0L),
                                offline = w.optBoolean("offline", false)
                            )
                        )
                    }
                }
            }.sortedByDescending { it.currentHashrate }

            TwoMinersAccountSnapshot(
                coinCode = meta.code,
                address = cleanAddr,
                currentHashrate = curHash,
                avgHashrate24h = avgHash,
                currentHashrateLabel = formatHashrate(curHash, isSol),
                avgHashrateLabel = formatHashrate(avgHash, isSol),
                unpaidBalanceCoin = unpaidRaw / meta.rewardDivisor,
                totalPaidCoin = paidRaw / meta.rewardDivisor,
                reward24hCoin = reward24hRaw / meta.rewardDivisor,
                workersOnline = workersOnline,
                workersOffline = workersOffline,
                workers = workersList,
                minPayoutCoin = meta.minPayoutCoin,
                fetchedAtMs = System.currentTimeMillis()
            )
        }
    }

    private fun estimateNetworkHashrate(meta: TwoMinersCoinMeta, difficulty: Double, poolHash: Double): Double {
        if (difficulty <= 0.0) return poolHash * 4.0
        val computed = when (meta.code) {
            "ZEC" -> (difficulty * 8192.0) / meta.blockTimeSec
            "FLUX" -> (difficulty * 8192.0) / meta.blockTimeSec
            "ETC" -> difficulty / meta.blockTimeSec
            "ERG" -> difficulty / meta.blockTimeSec
            "RVN" -> (difficulty * 4_294_967_296.0) / meta.blockTimeSec
            "KAS" -> (difficulty * 2.0) / meta.blockTimeSec
            "CKB" -> difficulty / meta.blockTimeSec
            else -> difficulty / meta.blockTimeSec
        }
        return maxOf(computed, poolHash)
    }

    private fun fetchJson(url: String): JSONObject {
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "LG-Digital-2Miners/1.0")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("2Miners returned HTTP ${resp.code}")
            }
            return JSONObject(resp.body?.string().orEmpty())
        }
    }

    private fun num(value: Any?): Double = when (value) {
        null, JSONObject.NULL -> 0.0
        is Number -> value.toDouble().takeIf { it.isFinite() } ?: 0.0
        else -> value.toString().toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0
    }

    private fun fallbackPriceUsd(code: String): Double = when (code) {
        "ZEC" -> 42.0
        "KAS" -> 0.12
        "ETC" -> 24.0
        "RVN" -> 0.022
        "ERG" -> 1.25
        "FLUX" -> 0.55
        "CKB" -> 0.011
        else -> 1.0
    }

    companion object {
        private const val PREFS_NAME = "lg_2miners_wallets_v1"
        private const val KEY_WALLET_COIN = "wallet_coin"
        private const val KEY_WALLET_ADDR = "wallet_addr"

        val SUPPORTED_COINS: List<TwoMinersCoinMeta> = listOf(
            TwoMinersCoinMeta("ZEC", "zec", "Zcash", "Equihash", "EQUIHASH", 1.5625, 75.0, 1e8, 0.01, 840.0, "kSol/s", "840 kSol/s · Z15 Pro", 2780),
            TwoMinersCoinMeta("KAS", "kas", "Kaspa", "kHeavyHash", "KHEAVYHASH", 75.0, 1.0, 1e8, 100.0, 16.0, "TH/s", "16 TH/s · KS5", 3400),
            TwoMinersCoinMeta("ETC", "etc", "Ethereum Classic", "Etchash", "ETCHASH", 2.048, 13.0, 1e9, 0.1, 1.0, "GH/s", "1 GH/s · E9 Pro", 750),
            TwoMinersCoinMeta("RVN", "rvn", "Ravencoin", "KawPow", "KAWPOW", 2500.0, 60.0, 1e8, 10.0, 100.0, "MH/s", "100 MH/s · GPU Rig", 550),
            TwoMinersCoinMeta("ERG", "erg", "Ergo", "Autolykos", "AUTOLYKOS", 18.0, 120.0, 1e9, 0.5, 500.0, "MH/s", "500 MH/s · GPU Rig", 480),
            TwoMinersCoinMeta("FLUX", "flux", "Flux", "ZelHash", "ZELHASH", 37.5, 120.0, 1e8, 1.0, 250.0, "Sol/s", "250 Sol/s · GPU Rig", 500),
            TwoMinersCoinMeta("CKB", "ckb", "Nervos CKB", "Eaglesong", "EAGLESONG", 448.0, 10.0, 1e8, 100.0, 12.0, "TH/s", "12 TH/s · K7", 2600)
        )

        fun formatHashrate(raw: Double, isSol: Boolean): String {
            if (!raw.isFinite() || raw <= 0.0) return if (isSol) "0 Sol/s" else "0 H/s"
            val base = if (isSol) "Sol/s" else "H/s"
            return when {
                raw >= 1e15 -> "${"%.2f".format(Locale.US, raw / 1e15)} P$base"
                raw >= 1e12 -> "${"%.2f".format(Locale.US, raw / 1e12)} T$base"
                raw >= 1e9 -> "${"%.2f".format(Locale.US, raw / 1e9)} G$base"
                raw >= 1e6 -> "${"%.2f".format(Locale.US, raw / 1e6)} M$base"
                raw >= 1e3 -> "${"%.2f".format(Locale.US, raw / 1e3)} k$base"
                else -> "${"%.1f".format(Locale.US, raw)} $base"
            }
        }

        fun loadSavedWallet(context: Context): SavedTwoMinersWallet? {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val coin = prefs.getString(KEY_WALLET_COIN, null) ?: return null
            val addr = prefs.getString(KEY_WALLET_ADDR, null)?.takeIf { it.isNotBlank() } ?: return null
            return SavedTwoMinersWallet(coin, addr)
        }

        fun saveWallet(context: Context, coinCode: String, address: String) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_WALLET_COIN, coinCode)
                .putString(KEY_WALLET_ADDR, address.trim())
                .apply()
        }

        fun clearWallet(context: Context) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_WALLET_COIN)
                .remove(KEY_WALLET_ADDR)
                .apply()
        }
    }
}
