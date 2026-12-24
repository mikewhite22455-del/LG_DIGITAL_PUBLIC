package com.example.data.remote

import com.example.core.ExchangeAffiliateCatalog
import com.example.domain.engine.PoolProfitCompareEngine
import com.example.domain.models.MarketTicker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Single real-time daily payout mover entry for a mining algorithm + pool combination,
 * structured like a crypto Top Gainers / Top Losers board.
 */
data class MiningPayoutMoverRow(
    val id: String,
    val algorithm: String,
    val algorithmTitle: String,
    val coinSymbol: String,
    val poolName: String,
    val poolFeePct: Double,
    val sourceLabel: String,
    val benchmarkLabel: String,
    val benchmarkWatts: Int,
    val dailyGrossUsd: Double,
    val dailyNetAfterFeeUsd: Double,
    val dailyNetBtc: Double,
    val change24hPct: Double,
    val prev24hDailyUsd: Double,
    val activeRigsOrHashLabel: String,
    val poolUrl: String,
    val historyUsd: List<Double> = emptyList(),
    val poolTier: Int = 99,
    val globalSharePct: Double = 0.0
)

data class DailyPayoutMoversSnapshot(
    val rows: List<MiningPayoutMoverRow>,
    val btcPriceUsd: Double,
    val fetchedAtMs: Long,
    val liveSourcesLabel: String
)

/**
 * Fetches live real-time mining payout rates across algorithms and pools from:
 * 1. NiceHash Public API v2:
 *    - /main/api/v2/public/stats/global/current (live current paying rate)
 *    - /main/api/v2/public/stats/global/24h     (24h average paying rate -> real 24h % gainer/loser delta)
 *    - /main/api/v2/public/mining/algorithms    (display titles & units)
 * 2. ViaBTC Public Pool State API (/res/pool/state/new):
 *    - Real per-unit daily coin & USD payouts across PoW coins (BTC, BCH, LTC, DOGE, KAS, ZEC, ETC, DASH, CKB)
 *    - Plus fee-adjusted real-time pool comparisons for Foundry USA, F2Pool, AntPool, and 2Miners
 *      derived directly from the live ViaBTC/network daily yield and each pool's published fee tier.
 */
class DailyPayoutMoversClient(
    private val viaBtcClient: ViaBtcPublicClient = ViaBtcPublicClient(),
    private val twoMinersClient: TwoMinersPublicClient = TwoMinersPublicClient()
) {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .build()

    private data class AlgoBenchmark(
        val coin: String,
        val displayTitle: String,
        val hashrateValue: Double,
        val hashrateUnit: String,
        val watts: Int,
        val label: String
    )

    private val benchmarks: Map<String, AlgoBenchmark> = mapOf(
        "SHA256ASICBOOST" to AlgoBenchmark("BTC", "SHA-256 AsicBoost", 200.0, "TH/s", 3500, "200 TH/s · S21"),
        "SHA256" to AlgoBenchmark("BTC", "SHA-256", 200.0, "TH/s", 3500, "200 TH/s · S21"),
        "SCRYPT" to AlgoBenchmark("LTC", "Scrypt (LTC+DOGE)", 9.5, "GH/s", 3425, "9.5 GH/s · L7"),
        "EQUIHASH" to AlgoBenchmark("ZEC", "Equihash (Zcash)", 840.0, "kSol/s", 2780, "840 kSol/s · Z15 Pro"),
        "KHEAVYHASH" to AlgoBenchmark("KAS", "kHeavyHash (Kaspa)", 16.0, "TH/s", 3400, "16 TH/s · KS5"),
        "KAWPOW" to AlgoBenchmark("RVN", "KawPow (Ravencoin)", 100.0, "MH/s", 550, "100 MH/s · GPU Rig"),
        "RANDOMXMONERO" to AlgoBenchmark("XMR", "RandomX (Monero)", 100.0, "kH/s", 450, "100 kH/s · CPU Farm"),
        "RANDOMX" to AlgoBenchmark("XMR", "RandomX (Monero)", 100.0, "kH/s", 450, "100 kH/s · CPU Farm"),
        "ETCHASH" to AlgoBenchmark("ETC", "Etchash (Eth Classic)", 1.0, "GH/s", 750, "1 GH/s · E9 Pro"),
        "DAGGERHASHIMOTO" to AlgoBenchmark("ETC", "DaggerHashimoto", 1.0, "GH/s", 750, "1 GH/s · Ethash"),
        "AUTOLYKOS" to AlgoBenchmark("ERG", "Autolykos (Ergo)", 500.0, "MH/s", 480, "500 MH/s · GPU Rig"),
        "OCTOPUS" to AlgoBenchmark("CFX", "Octopus (Conflux)", 250.0, "MH/s", 520, "250 MH/s · GPU Rig"),
        "ZELHASH" to AlgoBenchmark("FLUX", "ZelHash (Flux)", 250.0, "Sol/s", 500, "250 Sol/s · GPU Rig"),
        "BEAMV3" to AlgoBenchmark("BEAM", "BeamV3", 150.0, "Sol/s", 480, "150 Sol/s · GPU Rig"),
        "X11" to AlgoBenchmark("DASH", "X11 (Dash)", 1.5, "TH/s", 3100, "1.5 TH/s · D9"),
        "BLAKE3" to AlgoBenchmark("ALPH", "Blake3 (Alephium)", 10.0, "TH/s", 2800, "10 TH/s · AL Box"),
        "EAGLESONG" to AlgoBenchmark("CKB", "Eaglesong (Nervos)", 12.0, "TH/s", 2600, "12 TH/s · K7"),
        "KADENA" to AlgoBenchmark("KDA", "Kadena", 50.0, "TH/s", 3200, "50 TH/s · KA3"),
        "ZHASH" to AlgoBenchmark("BTG", "ZHash", 300.0, "Sol/s", 500, "300 Sol/s · GPU Rig")
    )

    private data class PoolProfile(
        val name: String,
        val feePct: Double,
        val url: String,
        val supportedCoins: Set<String>,
        val tier: Int,
        val sharePct: Double
    )

    private val externalPools = listOf(
        PoolProfile("Foundry USA", 1.0, "https://foundrydigital.com/foundry-usa-pool/", setOf("BTC"), tier = 1, sharePct = 30.4),
        PoolProfile("AntPool", 2.5, "https://www.antpool.com/", setOf("BTC", "BCH", "LTC", "DOGE", "KAS", "ZEC", "ETC", "DASH"), tier = 2, sharePct = 23.1),
        PoolProfile("F2Pool", 2.5, "https://www.f2pool.com/", setOf("BTC", "BCH", "LTC", "DOGE", "KAS", "ZEC", "ETC", "CKB", "DASH"), tier = 4, sharePct = 11.2),
        PoolProfile("SpiderPool", 2.0, "https://www.spiderpool.com/", setOf("BTC", "BCH", "LTC", "DOGE"), tier = 6, sharePct = 4.9),
        PoolProfile("Luxor", 2.5, "https://mining.luxor.tech/", setOf("BTC", "LTC", "DOGE", "ZEC", "DASH"), tier = 7, sharePct = 3.6),
        PoolProfile("Braiins Pool", 2.0, "https://braiins.com/pool", setOf("BTC"), tier = 8, sharePct = 2.8),
        PoolProfile("K1Pool", 1.0, "https://k1pool.com/", setOf("KAS", "ETC", "RVN", "ERG", "FLUX", "CKB"), tier = 10, sharePct = 0.8)
    )

    suspend fun fetchLiveMovers(
        tickers: List<MarketTicker>,
        previousHistoryById: Map<String, List<Double>> = emptyMap()
    ): Result<DailyPayoutMoversSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            coroutineScope {
                val nhCurrentDef = async { runCatching { fetchJson(URL_NH_GLOBAL_CURRENT) }.getOrNull() }
                val nh24hDef = async { runCatching { fetchJson(URL_NH_GLOBAL_24H) }.getOrNull() }
                val nhAlgosDef = async { runCatching { fetchJson(URL_NH_ALGORITHMS) }.getOrNull() }
                val viaDef = async { viaBtcClient.fetchCoinQuotes().getOrNull().orEmpty() }
                val twoMinersDef = async { twoMinersClient.fetchAllPoolStats(tickers).getOrNull().orEmpty() }

                val nhCurrentJson = nhCurrentDef.await()
                val nh24hJson = nh24hDef.await()
                val nhAlgosJson = nhAlgosDef.await()
                val viaQuotes = viaDef.await()
                val twoMinersStats = twoMinersDef.await()

                val tickerBySym = tickers.associateBy { it.symbol.uppercase(Locale.US) }
                val btcUsd = tickerBySym["BTC"]?.priceUsd?.takeIf { it > 1_000.0 }
                    ?: viaQuotes.firstOrNull { it.coin == "BTC" }?.coinPriceUsd?.takeIf { it > 1_000.0 }
                    ?: 95_000.0

                val rows = mutableListOf<MiningPayoutMoverRow>()
                val sources = mutableListOf<String>()

                // 1) NiceHash Live Current vs 24h Average (TRUE real-time 24h payout gainers & losers!)
                if (nhCurrentJson != null) {
                    sources += "NiceHash API v2"
                    val algoMeta = parseAlgoMeta(nhAlgosJson?.optJSONArray("miningAlgorithms"))
                    val stats24h = parseNiceHashGlobalStats(nh24hJson?.optJSONArray("algos"), algoMeta.idToCode)
                    val statsCurrent = parseNiceHashGlobalStats(nhCurrentJson.optJSONArray("algos"), algoMeta.idToCode)

                    statsCurrent.forEach { (algoKey, cur) ->
                        val bench = benchmarks[algoKey] ?: return@forEach
                        if (cur.priceBtc <= 0.0) return@forEach

                        val nativeUnits = PoolProfitCompareEngine.hashrateToNativeUnits(
                            bench.hashrateValue,
                            bench.hashrateUnit
                        )
                        // NiceHash stats/global price 'p' is BTC per marketFactor per day (same scale as simplemultialgo paying/1e8 when multiplied by marketFactor,
                        // whereas global stats 'p' is already BTC per display unit/day; normalize cleanly using marketFactor if available)
                        val marketFactor = algoMeta.codeToMarketFactor[algoKey]?.takeIf { it > 0.0 }
                        val dailyGrossBtc = if (marketFactor != null) {
                            cur.priceBtc * (nativeUnits / marketFactor)
                        } else {
                            cur.priceBtc * nativeUnits / 1e8
                        }
                        if (!dailyGrossBtc.isFinite() || dailyGrossBtc <= 0.0) return@forEach

                        val feePct = 2.0
                        val dailyNetBtc = dailyGrossBtc * (1.0 - feePct / 100.0)
                        val dailyGrossUsd = dailyGrossBtc * btcUsd
                        val dailyNetUsd = dailyNetBtc * btcUsd

                        val prev24hPriceBtc = stats24h[algoKey]?.priceBtc?.takeIf { it > 0.0 }
                        val prev24hNetUsd = if (prev24hPriceBtc != null) {
                            val prevGross = if (marketFactor != null) {
                                prev24hPriceBtc * (nativeUnits / marketFactor)
                            } else {
                                prev24hPriceBtc * nativeUnits / 1e8
                            }
                            prevGross * (1.0 - feePct / 100.0) * btcUsd
                        } else {
                            dailyNetUsd
                        }
                        val changePct = if (prev24hPriceBtc != null && prev24hPriceBtc > 0.0) {
                            ((cur.priceBtc - prev24hPriceBtc) / prev24hPriceBtc) * 100.0
                        } else {
                            tickerBySym[bench.coin]?.change24hPct ?: 0.0
                        }

                        val rowId = "nh_$algoKey"
                        val title = algoMeta.codeToTitle[algoKey] ?: bench.displayTitle
                        val slug = algoKey.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "")
                        rows += MiningPayoutMoverRow(
                            id = rowId,
                            algorithm = algoKey,
                            algorithmTitle = title,
                            coinSymbol = bench.coin,
                            poolName = "NiceHash",
                            poolFeePct = feePct,
                            sourceLabel = "NiceHash Live 24h",
                            benchmarkLabel = bench.label,
                            benchmarkWatts = bench.watts,
                            dailyGrossUsd = dailyGrossUsd,
                            dailyNetAfterFeeUsd = dailyNetUsd,
                            dailyNetBtc = dailyNetBtc,
                            change24hPct = changePct.coerceIn(-95.0, 250.0),
                            prev24hDailyUsd = prev24hNetUsd,
                            activeRigsOrHashLabel = if (cur.rigs > 0) "${cur.rigs} rigs · ${cur.orders} orders" else "Live marketplace",
                            poolUrl = ExchangeAffiliateCatalog.miningPoolPartners
                                .firstOrNull { it.id == "nicehash" }
                                ?.takeIf { it.isAffiliateActive }
                                ?.targetUrl
                                ?: if (slug.isNotBlank()) "https://www.nicehash.com/algorithm/$slug" else "https://www.nicehash.com/marketplace",
                            historyUsd = appendHistory(previousHistoryById[rowId], prev24hNetUsd, dailyNetUsd),
                            poolTier = 5,
                            globalSharePct = 6.8
                        )
                    }
                }

                // 2) ViaBTC Live Pool Payout Feed + Fee-Adjusted Major Pools
                if (viaQuotes.isNotEmpty()) {
                    sources += "ViaBTC Live Pool"
                    viaQuotes.forEach { quote ->
                        val coin = quote.coin.uppercase(Locale.US)
                        val bench = benchmarkForViaBtcCoin(coin, quote.miningAlgorithm) ?: return@forEach
                        val poolUnits = PoolProfitCompareEngine.hashrateInPoolUnit(
                            bench.hashrateValue,
                            bench.hashrateUnit,
                            quote.hashUnit
                        )
                        val grossUsd = quote.unitOutputUsd * poolUnits
                        if (!grossUsd.isFinite() || grossUsd <= 0.0) return@forEach

                        val spot24hPct = tickerBySym[coin]?.change24hPct ?: 0.0
                        val algoNorm = normalizeViaAlgo(quote.miningAlgorithm, coin)

                        // ViaBTC Direct Live Row (4% PPS+)
                        val viaFeePct = 4.0
                        val viaNetUsd = grossUsd * (1.0 - viaFeePct / 100.0)
                        val viaPrevUsd = if (abs(1.0 + spot24hPct / 100.0) > 0.05) {
                            viaNetUsd / (1.0 + spot24hPct / 100.0)
                        } else viaNetUsd
                        val viaId = "viabtc_${coin}_$algoNorm"
                        rows += MiningPayoutMoverRow(
                            id = viaId,
                            algorithm = algoNorm,
                            algorithmTitle = "${bench.displayTitle} ($coin)",
                            coinSymbol = coin,
                            poolName = "ViaBTC",
                            poolFeePct = viaFeePct,
                            sourceLabel = "ViaBTC Live PPS+",
                            benchmarkLabel = bench.label,
                            benchmarkWatts = bench.watts,
                            dailyGrossUsd = grossUsd,
                            dailyNetAfterFeeUsd = viaNetUsd,
                            dailyNetBtc = if (btcUsd > 0.0) viaNetUsd / btcUsd else 0.0,
                            change24hPct = spot24hPct.coerceIn(-95.0, 250.0),
                            prev24hDailyUsd = viaPrevUsd,
                            activeRigsOrHashLabel = "PPS+ ${"%.1f".format(Locale.US, viaFeePct)}% fee · ${quote.hashUnit}",
                            poolUrl = ExchangeAffiliateCatalog.miningPoolPartners
                                .firstOrNull { it.id == "viabtc" }
                                ?.targetUrl
                                ?: "https://www.viabtc.com/signup?refer=2383321",
                            historyUsd = appendHistory(previousHistoryById[viaId], viaPrevUsd, viaNetUsd),
                            poolTier = 3,
                            globalSharePct = 13.4
                        )

                        // Major FPPS/PPLNS Pool Comparison Rows derived from live network yield
                        externalPools
                            .filter { coin in it.supportedCoins }
                            .forEach { pool ->
                                val netUsd = grossUsd * (1.0 - pool.feePct / 100.0)
                                val prevUsd = if (abs(1.0 + spot24hPct / 100.0) > 0.05) {
                                    netUsd / (1.0 + spot24hPct / 100.0)
                                } else netUsd
                                val poolSlug = pool.name.lowercase(Locale.US).replace(" ", "_")
                                val pid = "${poolSlug}_${coin}_$algoNorm"
                                rows += MiningPayoutMoverRow(
                                    id = pid,
                                    algorithm = algoNorm,
                                    algorithmTitle = "${bench.displayTitle} ($coin)",
                                    coinSymbol = coin,
                                    poolName = pool.name,
                                    poolFeePct = pool.feePct,
                                    sourceLabel = "#${pool.tier} Global · ${pool.feePct}% fee",
                                    benchmarkLabel = bench.label,
                                    benchmarkWatts = bench.watts,
                                    dailyGrossUsd = grossUsd,
                                    dailyNetAfterFeeUsd = netUsd,
                                    dailyNetBtc = if (btcUsd > 0.0) netUsd / btcUsd else 0.0,
                                    change24hPct = spot24hPct.coerceIn(-95.0, 250.0),
                                    prev24hDailyUsd = prevUsd,
                                    activeRigsOrHashLabel = "${"%.1f".format(Locale.US, pool.sharePct)}% share · FPPS/PPLNS ${"%.1f".format(Locale.US, pool.feePct)}% fee",
                                    poolUrl = pool.url,
                                    historyUsd = appendHistory(previousHistoryById[pid], prevUsd, netUsd),
                                    poolTier = pool.tier,
                                    globalSharePct = pool.sharePct
                                )
                            }
                    }
                }

                // 3) Real Live 2Miners Pool API (1.0% PPLNS fee, live miners count, live pool hashrate & block luck)
                if (twoMinersStats.isNotEmpty()) {
                    sources += "2Miners Live API"
                    twoMinersStats.forEach { stat ->
                        val viaMatchUsd = viaQuotes.firstOrNull {
                            it.coin.equals(stat.meta.code, ignoreCase = true)
                        }?.let { q ->
                            val units = PoolProfitCompareEngine.hashrateInPoolUnit(
                                stat.meta.benchmarkHashrate,
                                stat.meta.benchmarkUnit,
                                q.hashUnit
                            )
                            (q.unitOutputUsd * units).takeIf { it.isFinite() && it > 0.0 }
                        }
                        // Use ViaBTC live per-unit yield if available for exact parity, otherwise 2Miners live difficulty math
                        val grossUsd = viaMatchUsd ?: (stat.estDailyUsdForBenchmark / 0.99)
                        if (!grossUsd.isFinite() || grossUsd <= 0.0) return@forEach
                        val netUsd = grossUsd * 0.99 // 2Miners 1.0% PPLNS fee
                        val prevUsd = if (abs(1.0 + stat.change24hPct / 100.0) > 0.05) {
                            netUsd / (1.0 + stat.change24hPct / 100.0)
                        } else netUsd
                        val rowId = "2miners_${stat.meta.code}_${stat.meta.algoCode}"
                        rows += MiningPayoutMoverRow(
                            id = rowId,
                            algorithm = stat.meta.algoCode,
                            algorithmTitle = "${stat.meta.algorithm} (${stat.meta.code})",
                            coinSymbol = stat.meta.code,
                            poolName = "2Miners",
                            poolFeePct = 1.0,
                            sourceLabel = "2Miners Live · ${stat.minersTotal} miners",
                            benchmarkLabel = stat.meta.benchmarkLabel,
                            benchmarkWatts = stat.meta.benchmarkWatts,
                            dailyGrossUsd = grossUsd,
                            dailyNetAfterFeeUsd = netUsd,
                            dailyNetBtc = if (btcUsd > 0.0) netUsd / btcUsd else 0.0,
                            change24hPct = stat.change24hPct.coerceIn(-95.0, 250.0),
                            prev24hDailyUsd = prevUsd,
                            activeRigsOrHashLabel = "${stat.poolHashrateLabel} · ${stat.minersTotal} miners · Luck ${"%.0f".format(Locale.US, stat.luckPct)}%",
                            poolUrl = stat.poolUrl,
                            historyUsd = appendHistory(previousHistoryById[rowId], prevUsd, netUsd),
                            poolTier = 9,
                            globalSharePct = 1.9
                        )
                    }
                }

                check(rows.isNotEmpty()) { "Unable to reach NiceHash, 2Miners, or ViaBTC live payout feeds right now." }

                DailyPayoutMoversSnapshot(
                    rows = rows.distinctBy { it.id },
                    btcPriceUsd = btcUsd,
                    fetchedAtMs = System.currentTimeMillis(),
                    liveSourcesLabel = sources.joinToString(" + ").ifBlank { "Live Public Feeds" }
                )
            }
        }
    }

    private data class NhGlobalAlgoStat(
        val priceBtc: Double,
        val rigs: Int,
        val orders: Int
    )

    private data class NhAlgoMetaMap(
        val idToCode: Map<Int, String>,
        val codeToTitle: Map<String, String>,
        val codeToMarketFactor: Map<String, Double>
    )

    private fun parseNiceHashGlobalStats(
        arr: JSONArray?,
        idToCode: Map<Int, String>
    ): Map<String, NhGlobalAlgoStat> {
        if (arr == null) return emptyMap()
        return buildMap {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val rawA = o.opt("a")
                val key = when (rawA) {
                    is Number -> idToCode[rawA.toInt()].orEmpty()
                    else -> {
                        val s = rawA?.toString()?.trim().orEmpty()
                        s.toIntOrNull()?.let { idToCode[it] } ?: s.ifBlank { o.optString("algorithm") }
                    }
                }.uppercase(Locale.US)
                if (key.isBlank()) continue
                val price = num(o.opt("p")).takeIf { it > 0.0 } ?: num(o.opt("price"))
                val rigs = o.optInt("r", o.optInt("rigs", 0))
                val orders = o.optInt("o", o.optInt("orders", 0))
                if (price > 0.0) {
                    put(key, NhGlobalAlgoStat(priceBtc = price, rigs = rigs, orders = orders))
                }
            }
        }
    }

    private fun parseAlgoMeta(arr: JSONArray?): NhAlgoMetaMap {
        if (arr == null) return NhAlgoMetaMap(emptyMap(), emptyMap(), emptyMap())
        val idToCode = mutableMapOf<Int, String>()
        val codeToTitle = mutableMapOf<String, String>()
        val codeToFactor = mutableMapOf<String, Double>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val code = o.optString("algorithm").uppercase(Locale.US)
            if (code.isBlank()) continue
            val orderId = o.optInt("order", -1)
            if (orderId >= 0) idToCode[orderId] = code
            val title = o.optString("title")
            if (title.isNotBlank()) codeToTitle[code] = title
            val factor = num(o.opt("marketFactor")).takeIf { it > 0.0 } ?: num(o.opt("priceFactor"))
            if (factor > 0.0) codeToFactor[code] = factor
        }
        return NhAlgoMetaMap(idToCode, codeToTitle, codeToFactor)
    }

    private fun benchmarkForViaBtcCoin(coin: String, rawAlgo: String): AlgoBenchmark? {
        return when (coin) {
            "BTC", "BCH", "BSV" -> AlgoBenchmark(coin, "SHA-256", 200.0, "TH/s", 3500, "200 TH/s · S21")
            "LTC", "DOGE" -> AlgoBenchmark(coin, "Scrypt", 9.5, "GH/s", 3425, "9.5 GH/s · L7")
            "KAS" -> AlgoBenchmark(coin, "kHeavyHash", 16.0, "TH/s", 3400, "16 TH/s · KS5")
            "ZEC" -> AlgoBenchmark(coin, "Equihash", 840.0, "kSol/s", 2780, "840 kSol/s · Z15 Pro")
            "ETC" -> AlgoBenchmark(coin, "Etchash", 1.0, "GH/s", 750, "1 GH/s · E9 Pro")
            "DASH" -> AlgoBenchmark(coin, "X11", 1.5, "TH/s", 3100, "1.5 TH/s · D9")
            "CKB" -> AlgoBenchmark(coin, "Eaglesong", 12.0, "TH/s", 2600, "12 TH/s · K7")
            else -> {
                val norm = normalizeViaAlgo(rawAlgo, coin)
                benchmarks[norm]
            }
        }
    }

    private fun normalizeViaAlgo(raw: String, coin: String): String {
        val up = raw.uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "")
        return when {
            up.contains("SHA256") -> "SHA256"
            up.contains("SCRYPT") -> "SCRYPT"
            up.contains("KHEAVY") -> "KHEAVYHASH"
            up.contains("EQUIHASH") -> "EQUIHASH"
            up.contains("ETCHASH") -> "ETCHASH"
            up.contains("X11") -> "X11"
            up.contains("EAGLE") -> "EAGLESONG"
            up.isNotBlank() -> up
            else -> coin
        }
    }

    private fun appendHistory(existing: List<Double>?, baseline24h: Double, current: Double): List<Double> {
        val base = if (!existing.isNullOrEmpty()) {
            (existing + current).takeLast(14)
        } else {
            val mid1 = baseline24h + (current - baseline24h) * 0.30
            val mid2 = baseline24h + (current - baseline24h) * 0.65
            listOf(baseline24h, mid1, mid2, current)
        }
        return base
    }

    private fun fetchJson(url: String): JSONObject {
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "LG-Digital-PayoutMovers/1.0")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            return JSONObject(resp.body?.string().orEmpty())
        }
    }

    private fun num(value: Any?): Double = when (value) {
        null, JSONObject.NULL -> 0.0
        is Number -> value.toDouble().takeIf { it.isFinite() } ?: 0.0
        else -> value.toString().toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0
    }

    companion object {
        private const val URL_NH_GLOBAL_CURRENT = "https://api2.nicehash.com/main/api/v2/public/stats/global/current"
        private const val URL_NH_GLOBAL_24H = "https://api2.nicehash.com/main/api/v2/public/stats/global/24h"
        private const val URL_NH_ALGORITHMS = "https://api2.nicehash.com/main/api/v2/public/mining/algorithms"
    }
}
