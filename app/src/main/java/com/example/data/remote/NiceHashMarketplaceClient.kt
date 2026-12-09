package com.example.data.remote

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Supported NiceHash hashpower marketplace algorithms for live bid & virtual-package arbitrage.
 */
data class NiceHashAlgoMeta(
    val code: String,
    val title: String,
    val primaryCoin: String,
    val defaultUnit: String
)

data class NiceHashAlgoRate(
    val algorithm: String,
    val title: String,
    val primaryCoin: String,
    val payingBtcPerUnitDay: Double,
    val networkSpeed: Double,
    val unitLabel: String,
    val minSpeedLimit: Double,
    val minimalOrderBtc: Double
)

data class NiceHashOrderBid(
    val id: String,
    val market: String,
    val priceBtcPerUnitDay: Double,
    val acceptedSpeed: Double,
    val speedLimit: Double,
    val rigsCount: Int,
    val orderType: String,
    val alive: Boolean
)

data class NiceHashMarketSummary(
    val market: String,
    val activeOrdersCount: Int,
    val totalAcceptedSpeed: Double,
    val clearingFloorBtc: Double,
    val weightedAvgBtc: Double,
    val topBidBtc: Double,
    val fixedAvgBtc: Double,
    val standardFloorBtc: Double
)

data class NiceHashOrderBookAnalysis(
    val algorithm: String,
    val title: String,
    val unitLabel: String,
    val globalPayingBtcPerUnitDay: Double,
    val markets: List<NiceHashMarketSummary>,
    val bids: List<NiceHashOrderBid>,
    val cheapestMarket: String,
    val expensiveMarket: String,
    val crossMarketSpreadPct: Double,
    val optimalEntryBidBtc: Double,
    val floorVsWallSavingsPct: Double,
    val discountVsGlobalPct: Double,
    val preferredOrderType: String,
    val arbitrageSignalTitle: String,
    val arbitrageSignalDetail: String,
    val fetchedAtMs: Long
)

data class NiceHashAlgoSpreadSummary(
    val algorithm: String,
    val title: String,
    val primaryCoin: String,
    val unitLabel: String,
    val cheapestMarket: String,
    val cheapestFloorBtc: Double,
    val globalPayingBtc: Double,
    val crossMarketSpreadPct: Double,
    val discountVsGlobalPct: Double,
    val activeRigs: Int
)

data class NiceHashCoinSpikeOpportunity(
    val algorithm: String,
    val algoTitle: String,
    val coinSymbol: String,
    val coinPriceUsd: Double,
    val coinChange24hPct: Double,
    val cheapestMarket: String,
    val cheapestFloorBtc: Double,
    val unitLabel: String,
    val crossMarketSpreadPct: Double,
    val discountVsGlobalPct: Double,
    val estimatedSpikeEdgePct: Double,
    val recommendedPool: String,
    val signalBadge: String,
    val summaryNote: String
)

data class NiceHashVirtualPackage(
    val id: String,
    val name: String,
    val coinSymbol: String,
    val algorithm: String,
    val isTeamPackage: Boolean,
    val priceBtc: Double,
    val priceUsd: Double,
    val durationMinutes: Int,
    val speedLabel: String,
    val winProbabilityPct: Double,
    val oddsLabel: String,
    val estimatedBlockRewardCoin: Double,
    val estimatedRewardUsd: Double,
    val expectedValueUsd: Double,
    val evRatioPct: Double,
    val ratingTag: String,
    val buyUrl: String = NiceHashMarketplaceClient.NICEHASH_EASYMINING_URL
)

data class CustomHashpowerOrderPlan(
    val budgetUsd: Double,
    val budgetBtc: Double,
    val targetMarket: String,
    val strategyLabel: String,
    val bidPriceBtcPerUnitDay: Double,
    val bidPriceUsdPerUnitDay: Double,
    val niceHashFeeBtc: Double,
    val niceHashFeeUsd: Double,
    val effectiveBtcDeployed: Double,
    val unitDaysPurchased: Double,
    val suggestedSpeedLimit: Double,
    val estimatedDurationHours: Double,
    val projectedGrossRevenueUsd: Double,
    val projectedNetProfitUsd: Double,
    val projectedRoiPct: Double,
    val breakEvenBidBtcPerUnitDay: Double,
    val unitLabel: String
)

data class NiceHashOptimizerSellerRow(
    val rank: Int,
    val algorithm: String,
    val title: String,
    val primaryCoin: String,
    val payingBtc: Double,
    val speed: Double,
    val profitScore: Double,
    val rigs: Int? = null,
    val orders: Int? = null
)

data class NiceHashOptimizerBuyerRow(
    val rank: Int,
    val algorithm: String,
    val title: String,
    val ticker: String,
    val unit: String,
    val minPriceBtc: Double,
    val maxPriceBtc: Double,
    val maxLimit: Double,
    val poolRevenueBtc: Double?,
    val edgePct: Double?,
    val profitScore: Double,
    val worthIt: Boolean
)

data class NiceHashProfitOptimizerScan(
    val sellerMarketsScanned: Int,
    val buyerMarketsScanned: Int,
    val sellerTop10: List<NiceHashOptimizerSellerRow>,
    val buyerTop10: List<NiceHashOptimizerBuyerRow>,
    val scannedAtMs: Long = System.currentTimeMillis()
)

/**
 * Direct public NiceHash API v2 client for live hashpower orderbook bids,
 * multi-algorithm paying rates, and EasyMining virtual mining packages.
 *
 * Strictly non-custodial, read-only remote marketplace analytics — performs zero on-device mining.
 */
class NiceHashMarketplaceClient {

    companion object {
        private const val BASE_URL = "https://api2.nicehash.com/main/api/v2"
        const val NICEHASH_BUYER_FEE_PCT = 3.0
        const val NICEHASH_ORDER_CREATION_FEE_BTC = 0.00001
        const val NICEHASH_MARKETPLACE_URL = "https://www.nicehash.com/marketplace"
        const val NICEHASH_EASYMINING_URL = "https://www.nicehash.com/easymining"

        val SUPPORTED_ALGORITHMS: List<NiceHashAlgoMeta> = listOf(
            NiceHashAlgoMeta("SHA256ASICBOOST", "SHA256AsicBoost", "BTC", "TH"),
            NiceHashAlgoMeta("SCRYPT", "Scrypt", "LTC/DOGE", "TH"),
            NiceHashAlgoMeta("KHEAVYHASH", "kHeavyHash", "KAS", "TH"),
            NiceHashAlgoMeta("KAWPOW", "KawPow", "RVN", "GH"),
            NiceHashAlgoMeta("RANDOMXMONERO", "RandomX", "XMR", "MH"),
            NiceHashAlgoMeta("EQUIHASH", "Equihash", "ZEC", "MSol")
        )
    }

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private fun fetchJson(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "LGDigital-Android/${BuildConfig.VERSION_NAME}")
            .header("Accept", "application/json")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("NiceHash API HTTP ${resp.code}")
            }
            return resp.body?.string() ?: throw IllegalStateException("Empty NiceHash API response")
        }
    }

    suspend fun fetchGlobalAlgoRates(): Result<Map<String, NiceHashAlgoRate>> = withContext(Dispatchers.IO) {
        runCatching {
            val (algoInfoRaw, multiAlgoRaw) = coroutineScope {
                val infoDeferred = async {
                    runCatching { fetchJson("$BASE_URL/mining/algorithms") }.getOrNull()
                }
                val simpleDeferred = async {
                    fetchJson("$BASE_URL/public/simplemultialgo/info")
                }
                infoDeferred.await() to simpleDeferred.await()
            }

            val unitByAlgo = mutableMapOf<String, String>()
            val titleByAlgo = mutableMapOf<String, String>()
            val minSpeedByAlgo = mutableMapOf<String, Double>()
            val minOrderByAlgo = mutableMapOf<String, Double>()

            if (!algoInfoRaw.isNullOrBlank()) {
                val root = JSONObject(algoInfoRaw)
                val arr = root.optJSONArray("miningAlgorithms") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val code = obj.optString("algorithm", "").uppercase(Locale.US)
                    if (code.isBlank()) continue
                    titleByAlgo[code] = obj.optString("title", code)
                    unitByAlgo[code] = obj.optString("displayMarketFactor", "")
                        .ifBlank { obj.optString("displayMiningFactor", "TH") }
                    minSpeedByAlgo[code] = obj.optDouble("minSpeedLimit", 0.01).takeIf { it.isFinite() && it > 0.0 } ?: 0.01
                    minOrderByAlgo[code] = obj.optDouble("minimalOrderAmount", 0.001).takeIf { it.isFinite() && it > 0.0 } ?: 0.001
                }
            }

            val simpleRoot = JSONObject(multiAlgoRaw)
            val simpleArr = simpleRoot.optJSONArray("miningAlgorithms") ?: JSONArray()
            val metaByCode = SUPPORTED_ALGORITHMS.associateBy { it.code }
            val result = mutableMapOf<String, NiceHashAlgoRate>()

            for (i in 0 until simpleArr.length()) {
                val obj = simpleArr.optJSONObject(i) ?: continue
                val code = obj.optString("algorithm", "").uppercase(Locale.US)
                if (code.isBlank()) continue
                val meta = metaByCode[code]
                val paying = parseFlexibleDouble(obj, "paying")
                val speed = parseFlexibleDouble(obj, "speed")
                val unit = unitByAlgo[code]?.ifBlank { null } ?: meta?.defaultUnit ?: "TH"
                val title = titleByAlgo[code]?.ifBlank { null } ?: meta?.title ?: obj.optString("title", code)
                result[code] = NiceHashAlgoRate(
                    algorithm = code,
                    title = title,
                    primaryCoin = meta?.primaryCoin ?: code,
                    payingBtcPerUnitDay = paying,
                    networkSpeed = speed,
                    unitLabel = unit,
                    minSpeedLimit = minSpeedByAlgo[code] ?: 0.01,
                    minimalOrderBtc = minOrderByAlgo[code] ?: 0.001
                )
            }
            result
        }
    }

    suspend fun fetchOrderBookAnalysis(
        algorithmCode: String,
        ratesByAlgo: Map<String, NiceHashAlgoRate> = emptyMap()
    ): Result<NiceHashOrderBookAnalysis> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanAlgo = algorithmCode.trim().uppercase(Locale.US)
            val encoded = URLEncoder.encode(cleanAlgo, "UTF-8")
            val raw = fetchJson("$BASE_URL/hashpower/orderBook?algorithm=$encoded&size=60")
            val root = JSONObject(raw)
            val statsObj = root.optJSONObject("stats")
                ?: throw IllegalStateException("NiceHash orderBook missing stats block for $cleanAlgo")

            val allBids = mutableListOf<NiceHashOrderBid>()
            val marketSummaries = mutableListOf<NiceHashMarketSummary>()

            val marketKeys = statsObj.keys()
            while (marketKeys.hasNext()) {
                val marketName = marketKeys.next()
                val marketObj = statsObj.optJSONObject(marketName) ?: continue
                val ordersArr = marketObj.optJSONArray("orders") ?: JSONArray()
                val marketBids = mutableListOf<NiceHashOrderBid>()

                for (i in 0 until ordersArr.length()) {
                    val o = ordersArr.optJSONObject(i) ?: continue
                    val price = parseFlexibleDouble(o, "price")
                    if (price <= 0.0) continue
                    val accepted = parseFlexibleDouble(o, "acceptedSpeed")
                    val limit = parseFlexibleDouble(o, "limit")
                    val rigs = o.optInt("rigsCount", 0).coerceAtLeast(0)
                    val alive = o.optBoolean("alive", accepted > 0.0 || rigs > 0)
                    val typeObj = o.optJSONObject("type")
                    val typeCode = (typeObj?.optString("code")
                        ?: o.optString("type", "STANDARD"))
                        .uppercase(Locale.US)
                        .let { if (it.contains("FIX")) "FIXED" else "STANDARD" }

                    val bid = NiceHashOrderBid(
                        id = o.optString("id", "$marketName-$i"),
                        market = marketName.uppercase(Locale.US),
                        priceBtcPerUnitDay = price,
                        acceptedSpeed = accepted,
                        speedLimit = limit,
                        rigsCount = rigs,
                        orderType = typeCode,
                        alive = alive
                    )
                    marketBids += bid
                }

                allBids += marketBids

                val active = marketBids.filter { it.acceptedSpeed > 0.0 || it.rigsCount > 0 }
                val refList = active.ifEmpty { marketBids.filter { it.alive } }.ifEmpty { marketBids }
                val totalSpeed = active.sumOf { it.acceptedSpeed }
                val weightedAvg = if (totalSpeed > 0.0) {
                    active.sumOf { it.priceBtcPerUnitDay * it.acceptedSpeed } / totalSpeed
                } else {
                    refList.map { it.priceBtcPerUnitDay }.average().takeIf { it.isFinite() } ?: 0.0
                }
                val clearingFloor = refList.minOfOrNull { it.priceBtcPerUnitDay } ?: 0.0
                val topBid = refList.maxOfOrNull { it.priceBtcPerUnitDay } ?: 0.0
                val fixedPrices = refList.filter { it.orderType == "FIXED" }.map { it.priceBtcPerUnitDay }
                val stdFloor = refList.filter { it.orderType == "STANDARD" }.minOfOrNull { it.priceBtcPerUnitDay } ?: clearingFloor
                val fixedAvg = fixedPrices.average().takeIf { it.isFinite() } ?: 0.0

                marketSummaries += NiceHashMarketSummary(
                    market = marketName.uppercase(Locale.US),
                    activeOrdersCount = active.size,
                    totalAcceptedSpeed = totalSpeed,
                    clearingFloorBtc = clearingFloor,
                    weightedAvgBtc = weightedAvg,
                    topBidBtc = topBid,
                    fixedAvgBtc = fixedAvg,
                    standardFloorBtc = stdFloor
                )
            }

            val validMarkets = marketSummaries.filter { it.clearingFloorBtc > 0.0 }
            val cheapest = validMarkets.minByOrNull { it.clearingFloorBtc }
            val expensive = validMarkets.maxByOrNull { it.clearingFloorBtc }

            val cheapestMarket = cheapest?.market ?: "EU"
            val expensiveMarket = expensive?.market ?: cheapestMarket
            val cheapestFloor = cheapest?.clearingFloorBtc ?: 0.0
            val expensiveFloor = expensive?.clearingFloorBtc ?: cheapestFloor

            val crossSpreadPct = if (cheapestFloor > 0.0 && expensiveFloor > cheapestFloor) {
                ((expensiveFloor - cheapestFloor) / expensiveFloor) * 100.0
            } else 0.0

            val topWall = cheapest?.topBidBtc ?: cheapestFloor
            val floorVsWallSavingsPct = if (topWall > cheapestFloor && topWall > 0.0) {
                ((topWall - cheapestFloor) / topWall) * 100.0
            } else 0.0

            // Recommend bidding 0.5% above the active clearing floor so miners route immediately without overpaying
            val optimalEntryBid = if (cheapestFloor > 0.0) cheapestFloor * 1.005 else 0.0

            val meta = SUPPORTED_ALGORITHMS.firstOrNull { it.code == cleanAlgo }
            val rateInfo = ratesByAlgo[cleanAlgo]
            val globalPaying = rateInfo?.payingBtcPerUnitDay ?: (cheapest?.weightedAvgBtc ?: 0.0)
            val discountVsGlobalPct = if (globalPaying > 0.0 && optimalEntryBid > 0.0) {
                ((globalPaying - optimalEntryBid) / globalPaying) * 100.0
            } else 0.0

            val cheapestFixed = cheapest?.fixedAvgBtc ?: 0.0
            val preferredType = when {
                cheapestFixed > 0.0 && cheapestFloor > 0.0 && cheapestFixed <= cheapestFloor * 1.03 -> "FIXED"
                else -> "STANDARD"
            }

            val (signalTitle, signalDetail) = when {
                crossSpreadPct >= 2.5 -> {
                    "ARBITRAGE EDGE · BID $cheapestMarket (${"%.1f".format(crossSpreadPct)}% CHEAPER)" to
                        "$cheapestMarket clearing floor is ${"%.1f".format(crossSpreadPct)}% below $expensiveMarket. Place a $preferredType bid near ${formatBtcRate(optimalEntryBid)} to capture lower-cost hashpower before the wall."
                }
                discountVsGlobalPct >= 2.0 -> {
                    "UNDER-PAYING FLOOR · ${"%.1f".format(discountVsGlobalPct)}% BELOW GLOBAL AVG" to
                        "Active $cheapestMarket bids are clearing ${"%.1f".format(discountVsGlobalPct)}% below the global simplemultialgo rate. Good window for a disciplined $preferredType order."
                }
                floorVsWallSavingsPct >= 8.0 -> {
                    "WIDE ORDERBOOK SPREAD · SAVE ${"%.1f".format(floorVsWallSavingsPct)}% VS TOP BID" to
                        "Avoid market-chasing the top wall on $cheapestMarket. Bidding just above the active floor saves ${"%.1f".format(floorVsWallSavingsPct)}% per unit/day."
                }
                else -> {
                    "TIGHT MARKET · COMPARE $cheapestMarket STANDARD VS FIXED" to
                        "EU and USA books are closely aligned (${"%.1f".format(crossSpreadPct)}% spread). Keep bids tight to the clearing floor and factor in NiceHash's 3% buyer fee."
                }
            }

            val sortedBids = allBids
                .sortedWith(compareByDescending<NiceHashOrderBid> { it.acceptedSpeed > 0.0 }.thenByDescending { it.priceBtcPerUnitDay })
                .take(48)

            NiceHashOrderBookAnalysis(
                algorithm = cleanAlgo,
                title = rateInfo?.title ?: meta?.title ?: cleanAlgo,
                unitLabel = rateInfo?.unitLabel ?: meta?.defaultUnit ?: "TH",
                globalPayingBtcPerUnitDay = globalPaying,
                markets = marketSummaries.sortedBy { it.clearingFloorBtc.takeIf { v -> v > 0.0 } ?: Double.MAX_VALUE },
                bids = sortedBids,
                cheapestMarket = cheapestMarket,
                expensiveMarket = expensiveMarket,
                crossMarketSpreadPct = crossSpreadPct,
                optimalEntryBidBtc = optimalEntryBid,
                floorVsWallSavingsPct = floorVsWallSavingsPct,
                discountVsGlobalPct = discountVsGlobalPct,
                preferredOrderType = preferredType,
                arbitrageSignalTitle = signalTitle,
                arbitrageSignalDetail = signalDetail,
                fetchedAtMs = System.currentTimeMillis()
            )
        }
    }

    suspend fun scanTopAlgorithmSpreads(
        ratesByAlgo: Map<String, NiceHashAlgoRate>
    ): List<NiceHashAlgoSpreadSummary> = coroutineScope {
        SUPPORTED_ALGORITHMS.take(5).map { meta ->
            async {
                fetchOrderBookAnalysis(meta.code, ratesByAlgo).getOrNull()?.let { book ->
                    val cheapestSummary = book.markets.firstOrNull { it.market == book.cheapestMarket }
                    val activeRigs = book.bids.sumOf { it.rigsCount }
                    NiceHashAlgoSpreadSummary(
                        algorithm = meta.code,
                        title = book.title,
                        primaryCoin = meta.primaryCoin,
                        unitLabel = book.unitLabel,
                        cheapestMarket = book.cheapestMarket,
                        cheapestFloorBtc = cheapestSummary?.clearingFloorBtc ?: 0.0,
                        globalPayingBtc = book.globalPayingBtcPerUnitDay,
                        crossMarketSpreadPct = book.crossMarketSpreadPct,
                        discountVsGlobalPct = book.discountVsGlobalPct,
                        activeRigs = activeRigs
                    )
                }
            }
        }.awaitAll()
            .filterNotNull()
            .sortedByDescending { max(it.crossMarketSpreadPct, it.discountVsGlobalPct) }
    }

    /**
     * Combines live PoW coin 24h spot price spikes with live NiceHash EU/USA orderbook spreads
     * and discounts vs. global paying rate to spot hashpower bid-lag arbitrage windows.
     */
    fun buildCoinSpikeOpportunities(
        spreads: List<NiceHashAlgoSpreadSummary>,
        spotPricesBySymbol: Map<String, Double>,
        spotChange24hBySymbol: Map<String, Double>
    ): List<NiceHashCoinSpikeOpportunity> {
        return spreads.map { row ->
            val candidateCoins = when (row.algorithm) {
                "SHA256ASICBOOST" -> listOf("BTC")
                "SCRYPT" -> listOf("DOGE", "LTC")
                "KHEAVYHASH" -> listOf("KAS")
                "KAWPOW" -> listOf("RVN")
                "RANDOMXMONERO" -> listOf("XMR")
                "EQUIHASH" -> listOf("ZEC")
                else -> listOf(row.primaryCoin)
            }
            val bestCoin = candidateCoins.maxByOrNull { sym ->
                spotChange24hBySymbol[sym] ?: Double.NEGATIVE_INFINITY
            } ?: row.primaryCoin

            val coinPrice = spotPricesBySymbol[bestCoin] ?: 0.0
            val coinChange = spotChange24hBySymbol[bestCoin] ?: 0.0

            // Positive coin momentum + EU/USA floor discount minus NiceHash 3% buyer fee
            val positiveSpikeBoost = coinChange.coerceAtLeast(0.0) * 0.55
            val orderbookDiscount = max(row.discountVsGlobalPct.coerceAtLeast(0.0), row.crossMarketSpreadPct * 0.5)
            val estEdgePct = (positiveSpikeBoost + orderbookDiscount) - NICEHASH_BUYER_FEE_PCT

            val recommendedPool = when (row.algorithm) {
                "SHA256ASICBOOST" -> "Braiins / Luxor FPPS"
                "SCRYPT" -> "ViaBTC / F2Pool Merged"
                "KHEAVYHASH" -> "F2Pool / Luxor KAS"
                "KAWPOW" -> "2Miners / F2Pool RVN"
                "RANDOMXMONERO" -> "SupportXMR / P2Pool"
                "EQUIHASH" -> "ViaBTC / Luxor ZEC"
                else -> "Top Low-Fee FPPS Pool"
            }

            val badge = when {
                coinChange >= 3.0 && estEdgePct > 0.5 -> "HOT SPIKE ARB"
                estEdgePct > 0.0 -> "LAG WINDOW"
                coinChange >= 2.0 -> "SPIKE WATCH"
                else -> "TIGHT / FEE-BOUND"
            }

            val note = when {
                coinChange >= 3.0 && estEdgePct > 0.5 ->
                    "$bestCoin spiked +${"%.1f".format(Locale.US, coinChange)}% while ${row.cheapestMarket} floor lags — prime window to bid ${row.cheapestMarket} & route to $recommendedPool."
                estEdgePct > 0.0 ->
                    "${row.cheapestMarket} floor sits ${"%.1f".format(Locale.US, orderbookDiscount)}% below benchmark; net est. +${"%.1f".format(Locale.US, estEdgePct)}% after 3% NiceHash buyer fee."
                else ->
                    "Orderbook already priced near spot ($bestCoin ${if (coinChange >= 0) "+" else ""}${"%.1f".format(Locale.US, coinChange)}%). Wait for a >3% coin spike or wider EU/USA dip."
            }

            NiceHashCoinSpikeOpportunity(
                algorithm = row.algorithm,
                algoTitle = row.title,
                coinSymbol = bestCoin,
                coinPriceUsd = coinPrice,
                coinChange24hPct = coinChange,
                cheapestMarket = row.cheapestMarket,
                cheapestFloorBtc = row.cheapestFloorBtc,
                unitLabel = row.unitLabel,
                crossMarketSpreadPct = row.crossMarketSpreadPct,
                discountVsGlobalPct = row.discountVsGlobalPct,
                estimatedSpikeEdgePct = estEdgePct,
                recommendedPool = recommendedPool,
                signalBadge = badge,
                summaryNote = note
            )
        }.sortedByDescending { it.estimatedSpikeEdgePct }
    }

    suspend fun fetchEasyMiningPackages(
        btcPriceUsd: Double,
        coinPricesUsd: Map<String, Double>
    ): Result<List<NiceHashVirtualPackage>> = withContext(Dispatchers.IO) {
        runCatching {
            val (soloRaw, sharedRaw) = coroutineScope {
                val soloDeferred = async {
                    runCatching { fetchJson("$BASE_URL/public/solo/package") }.getOrNull()
                }
                val sharedDeferred = async {
                    runCatching { fetchJson("$BASE_URL/public/solo/shared/order") }.getOrNull()
                }
                soloDeferred.await() to sharedDeferred.await()
            }

            if (soloRaw.isNullOrBlank() && sharedRaw.isNullOrBlank()) {
                throw IllegalStateException("NiceHash EasyMining package catalog temporarily unreachable")
            }

            val safeBtcUsd = if (btcPriceUsd > 1000.0) btcPriceUsd else 95_000.0
            val results = mutableListOf<NiceHashVirtualPackage>()

            fun parsePackageRow(rawRow: JSONObject, isTeam: Boolean, idx: Int) {
                val obj = if (isTeam) rawRow.optJSONObject("currencyAlgoTicket") ?: rawRow else rawRow
                val available = obj.optBoolean("available", true) &&
                    !obj.optString("status", "").equals("D", ignoreCase = true)
                if (!available) return

                val ca = obj.optJSONObject("currencyAlgo") ?: JSONObject()
                val id = obj.optString("id", "")
                    .ifBlank { rawRow.optString("id", "") }
                    .ifBlank { obj.optString("packageId", "") }
                    .ifBlank { "${if (isTeam) "team" else "solo"}-$idx" }

                val rawName = obj.optString("name", "")
                    .ifBlank { obj.optString("title", "") }
                    .ifBlank { obj.optString("displayName", "") }
                    .ifBlank { if (isTeam) "Team Package ${idx + 1}" else "Solo Package ${idx + 1}" }

                val coinSymbol = ca.optString("currency", "")
                    .ifBlank { extractCoinSymbol(obj, rawName) }
                    .uppercase(Locale.US)
                    .ifBlank { "BTC" }

                val algo = ca.optString("miningAlgorithm", "")
                    .ifBlank { obj.optString("algorithm", "") }
                    .ifBlank { inferAlgorithmForCoin(coinSymbol) }
                    .uppercase(Locale.US)

                val priceRaw = firstPositiveDouble(
                    obj,
                    listOf("price", "amount", "cost", "packagePrice", "priceBtc", "btcPrice")
                )
                val priceCurrency = obj.optString("currency", obj.optString("priceCurrency", "BTC"))
                    .uppercase(Locale.US)

                val (priceBtc, priceUsd) = when {
                    priceRaw <= 0.0 -> 0.0 to 0.0
                    priceCurrency == "USD" || priceCurrency == "USDT" || priceCurrency == "EUR" || priceRaw > 1.5 -> {
                        (priceRaw / safeBtcUsd) to priceRaw
                    }
                    else -> {
                        priceRaw to (priceRaw * safeBtcUsd)
                    }
                }

                val durationRaw = firstPositiveDouble(obj, listOf("duration", "durationMinutes", "time", "durationSeconds", "length"))
                val durationMinutes = when {
                    durationRaw <= 0.0 -> 60
                    durationRaw >= 300.0 -> (durationRaw / 60.0).roundToInt().coerceAtLeast(1)
                    else -> durationRaw.roundToInt().coerceAtLeast(1)
                }

                val probDenom = obj.optDouble("probability", 0.0).takeIf { it.isFinite() && it > 0.0 }
                val (probPct, oddsLabel) = if (probDenom != null && probDenom >= 1.0) {
                    val pct = (100.0 / probDenom).coerceIn(0.0001, 100.0)
                    pct to "1 in ${probDenom.roundToInt()}"
                } else {
                    parseProbabilityAndOdds(obj)
                }

                val rewardCoin = firstPositiveDouble(
                    ca,
                    listOf("blockRewardWithNhFee", "blockReward", "reward", "estimatedReward")
                ).let {
                    if (it > 0.0) it else firstPositiveDouble(obj, listOf("reward", "estimatedReward", "blockReward", "coinReward"))
                }.let { if (it > 0.0) it else defaultBlockReward(coinSymbol) }

                val coinSpot = coinPricesUsd[coinSymbol]
                    ?: if (coinSymbol == "BTC") safeBtcUsd else defaultCoinFallbackUsd(coinSymbol)
                val rewardUsd = rewardCoin * coinSpot

                val evUsd = if (probPct > 0.0 && rewardUsd > 0.0) {
                    (probPct / 100.0) * rewardUsd
                } else 0.0
                val evRatioPct = if (priceUsd > 0.0 && evUsd > 0.0) {
                    (evUsd / priceUsd) * 100.0
                } else 0.0

                val speedVal = obj.optString("speed", obj.optString("miningSpeed", obj.optString("hashrate", "")))
                val speedLabel = speedVal.ifBlank { if (isTeam) "Shared Team Hash" else "Solo Block Burst" }

                val ratingTag = when {
                    evRatioPct >= 88.0 -> "TOP VALUE"
                    evRatioPct >= 75.0 -> "SOLID EV"
                    evRatioPct > 0.0 -> "JACKPOT HUNT"
                    else -> "LIVE CATALOG"
                }

                val resolvedBuyUrl = buildString {
                    append(NICEHASH_EASYMINING_URL)
                    append("?coin=").append(URLEncoder.encode(coinSymbol, "UTF-8"))
                    append("&package=").append(URLEncoder.encode(id, "UTF-8"))
                    if (isTeam) append("&type=TEAM") else append("&type=SOLO")
                }

                if (priceUsd > 0.0 || rawName.isNotBlank()) {
                    results += NiceHashVirtualPackage(
                        id = id,
                        name = rawName,
                        coinSymbol = coinSymbol,
                        algorithm = algo,
                        isTeamPackage = isTeam,
                        priceBtc = priceBtc,
                        priceUsd = priceUsd,
                        durationMinutes = durationMinutes,
                        speedLabel = speedLabel,
                        winProbabilityPct = probPct,
                        oddsLabel = oddsLabel,
                        estimatedBlockRewardCoin = rewardCoin,
                        estimatedRewardUsd = rewardUsd,
                        expectedValueUsd = evUsd,
                        evRatioPct = evRatioPct,
                        ratingTag = ratingTag,
                        buyUrl = resolvedBuyUrl
                    )
                }
            }

            if (!soloRaw.isNullOrBlank()) {
                val trimmed = soloRaw.trim()
                val arr = if (trimmed.startsWith("[")) JSONArray(trimmed)
                else JSONObject(trimmed).optJSONArray("list") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { parsePackageRow(it, isTeam = false, idx = i) }
                }
            }

            if (!sharedRaw.isNullOrBlank()) {
                val trimmed = sharedRaw.trim()
                val arr = if (trimmed.startsWith("[")) JSONArray(trimmed)
                else JSONObject(trimmed).optJSONArray("list") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { parsePackageRow(it, isTeam = true, idx = i) }
                }
            }

            results
                .distinctBy { "${it.id}-${it.name}-${it.coinSymbol}-${it.isTeamPackage}" }
                .sortedWith(compareByDescending<NiceHashVirtualPackage> { it.evRatioPct }.thenBy { it.priceUsd })
        }
    }

    /**
     * Computes an arbitrage-optimized custom hashpower package / orderbook bid plan
     * factoring in NiceHash's 3% buyer fee and 0.00001 BTC order creation fee.
     */
    fun computeCustomPackagePlan(
        budgetUsd: Double,
        btcPriceUsd: Double,
        analysis: NiceHashOrderBookAnalysis,
        strategyMode: String,
        targetPoolRevenueUsdPerUnitDay: Double
    ): CustomHashpowerOrderPlan {
        val safeBtcUsd = if (btcPriceUsd > 1000.0) btcPriceUsd else 95_000.0
        val safeBudgetUsd = budgetUsd.coerceAtLeast(10.0)
        val budgetBtc = safeBudgetUsd / safeBtcUsd

        val cheapestSummary = analysis.markets.firstOrNull { it.market == analysis.cheapestMarket }
            ?: analysis.markets.firstOrNull()

        val selectedBidBtc = when (strategyMode) {
            "FIXED" -> {
                val fixed = cheapestSummary?.fixedAvgBtc ?: 0.0
                if (fixed > 0.0) fixed else analysis.optimalEntryBidBtc * 1.04
            }
            "AGGRESSIVE" -> {
                val weighted = cheapestSummary?.weightedAvgBtc ?: 0.0
                if (weighted > 0.0) weighted else analysis.optimalEntryBidBtc * 1.02
            }
            else -> {
                analysis.optimalEntryBidBtc.takeIf { it > 0.0 }
                    ?: analysis.globalPayingBtcPerUnitDay
            }
        }.coerceAtLeast(0.00000001)

        val bidUsdPerUnitDay = selectedBidBtc * safeBtcUsd
        val percentFeeBtc = budgetBtc * (NICEHASH_BUYER_FEE_PCT / 100.0)
        val totalFeeBtc = percentFeeBtc + NICEHASH_ORDER_CREATION_FEE_BTC
        val effectiveBtc = (budgetBtc - totalFeeBtc).coerceAtLeast(0.0)
        val totalFeeUsd = totalFeeBtc * safeBtcUsd

        val unitDaysPurchased = if (selectedBidBtc > 0.0) effectiveBtc / selectedBidBtc else 0.0

        // Target a sensible 2-hour to 12-hour execution window depending on budget size
        val targetHours = when {
            safeBudgetUsd <= 50.0 -> 2.0
            safeBudgetUsd <= 250.0 -> 4.0
            else -> 8.0
        }
        val suggestedSpeed = if (targetHours > 0.0) unitDaysPurchased * (24.0 / targetHours) else unitDaysPurchased

        val effectiveTargetRevUsd = if (targetPoolRevenueUsdPerUnitDay > 0.0) {
            targetPoolRevenueUsdPerUnitDay
        } else {
            (analysis.globalPayingBtcPerUnitDay * safeBtcUsd).coerceAtLeast(bidUsdPerUnitDay)
        }

        val grossRevenueUsd = unitDaysPurchased * effectiveTargetRevUsd
        val netProfitUsd = grossRevenueUsd - safeBudgetUsd
        val roiPct = if (safeBudgetUsd > 0.0) (netProfitUsd / safeBudgetUsd) * 100.0 else 0.0

        // Max bid price (BTC/unit/day) where gross pool revenue exactly covers bid + NiceHash fees
        val feeMultiplier = 1.0 + (NICEHASH_BUYER_FEE_PCT / 100.0)
        val breakEvenBidBtc = if (safeBtcUsd > 0.0) {
            (effectiveTargetRevUsd / safeBtcUsd) / feeMultiplier
        } else 0.0

        return CustomHashpowerOrderPlan(
            budgetUsd = safeBudgetUsd,
            budgetBtc = budgetBtc,
            targetMarket = analysis.cheapestMarket,
            strategyLabel = when (strategyMode) {
                "FIXED" -> "Direct Fixed Order (Locked Speed)"
                "AGGRESSIVE" -> "Fast-Fill Weighted Bid"
                else -> "Arbitrage Floor Bid (${analysis.cheapestMarket})"
            },
            bidPriceBtcPerUnitDay = selectedBidBtc,
            bidPriceUsdPerUnitDay = bidUsdPerUnitDay,
            niceHashFeeBtc = totalFeeBtc,
            niceHashFeeUsd = totalFeeUsd,
            effectiveBtcDeployed = effectiveBtc,
            unitDaysPurchased = unitDaysPurchased,
            suggestedSpeedLimit = suggestedSpeed,
            estimatedDurationHours = targetHours,
            projectedGrossRevenueUsd = grossRevenueUsd,
            projectedNetProfitUsd = netProfitUsd,
            projectedRoiPct = roiPct,
            breakEvenBidBtcPerUnitDay = breakEvenBidBtc,
            unitLabel = analysis.unitLabel
        )
    }

    private fun collectPackageObjects(raw: String, out: MutableList<JSONObject>) {
        val trimmed = raw.trim()
        if (trimmed.startsWith("[")) {
            val arr = JSONArray(trimmed)
            extractFromArray(arr, out)
        } else if (trimmed.startsWith("{")) {
            val root = JSONObject(trimmed)
            extractFromObject(root, out)
        }
    }

    private fun extractFromArray(arr: JSONArray, out: MutableList<JSONObject>) {
        for (i in 0 until arr.length()) {
            val item = arr.opt(i)
            when (item) {
                is JSONObject -> extractFromObject(item, out)
                is JSONArray -> extractFromArray(item, out)
            }
        }
    }

    private fun extractFromObject(obj: JSONObject, out: MutableList<JSONObject>) {
        val looksLikePackage = obj.has("price") || obj.has("amount") || obj.has("probability") || obj.has("duration") || obj.has("packagePrice")
        val nestedArrays = listOf("packages", "list", "items", "groups", "data", "soloPackages", "teamPackages")
        var hadNested = false
        for (key in nestedArrays) {
            val childArr = obj.optJSONArray(key)
            if (childArr != null && childArr.length() > 0) {
                hadNested = true
                extractFromArray(childArr, out)
            }
        }
        if (looksLikePackage && !hadNested) {
            out += obj
        } else if (!hadNested) {
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.opt(k)
                if (v is JSONArray) extractFromArray(v, out)
                else if (v is JSONObject && (v.has("packages") || v.has("price") || v.has("amount"))) {
                    extractFromObject(v, out)
                }
            }
        }
    }

    private fun parseFlexibleDouble(obj: JSONObject, key: String): Double {
        if (!obj.has(key) || obj.isNull(key)) return 0.0
        val raw = obj.opt(key)
        return when (raw) {
            is Number -> raw.toDouble().takeIf { it.isFinite() } ?: 0.0
            is String -> raw.trim().replace(",", "").toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0
            else -> 0.0
        }
    }

    private fun firstPositiveDouble(obj: JSONObject, keys: List<String>): Double {
        for (k in keys) {
            val v = parseFlexibleDouble(obj, k)
            if (v > 0.0) return v
        }
        return 0.0
    }

    private fun parseProbabilityAndOdds(obj: JSONObject): Pair<Double, String> {
        val rawStr = obj.optString("probability", obj.optString("chance", "")).trim()
        if (rawStr.contains(":")) {
            val parts = rawStr.split(":")
            val num = parts.getOrNull(0)?.trim()?.toDoubleOrNull() ?: 1.0
            val den = parts.getOrNull(1)?.trim()?.replace(",", "")?.toDoubleOrNull() ?: 0.0
            if (den > 0.0) {
                val pct = ((num / den) * 100.0).coerceIn(0.0, 100.0)
                return pct to rawStr
            }
        }
        val numVal = firstPositiveDouble(obj, listOf("probability", "chance", "winProbability"))
        return when {
            numVal <= 0.0 -> 0.0 to "--"
            numVal <= 1.0 -> {
                val pct = numVal * 100.0
                val odds = if (numVal > 0.0) "1:${(1.0 / numVal).roundToInt()}" else "--"
                pct to odds
            }
            else -> {
                val pct = numVal.coerceAtMost(100.0)
                val odds = "1:${(100.0 / pct).roundToInt().coerceAtLeast(1)}"
                pct to odds
            }
        }
    }

    private fun extractCoinSymbol(obj: JSONObject, name: String): String {
        val direct = obj.optString("coin", "")
            .ifBlank { obj.optString("coinSymbol", "") }
            .ifBlank { obj.optString("rewardCurrency", "") }
            .ifBlank { obj.optJSONObject("coin")?.optString("symbol", "") ?: "" }
            .uppercase(Locale.US)
        if (direct.isNotBlank()) return direct
        val upper = name.uppercase(Locale.US)
        return when {
            upper.contains("DOGE") -> "DOGE"
            upper.contains("LTC") || upper.contains("LITECOIN") -> "LTC"
            upper.contains("BCH") || upper.contains("CASH") -> "BCH"
            upper.contains("RVN") || upper.contains("RAVEN") -> "RVN"
            upper.contains("KAS") || upper.contains("KASPA") -> "KAS"
            upper.contains("ZEC") || upper.contains("ZCASH") -> "ZEC"
            else -> "BTC"
        }
    }

    private fun inferAlgorithmForCoin(symbol: String): String = when (symbol.uppercase(Locale.US)) {
        "BTC", "BCH" -> "SHA256ASICBOOST"
        "LTC", "DOGE" -> "SCRYPT"
        "KAS" -> "KHEAVYHASH"
        "RVN" -> "KAWPOW"
        "XMR" -> "RANDOMXMONERO"
        "ZEC" -> "EQUIHASH"
        else -> "SHA256ASICBOOST"
    }

    private fun defaultBlockReward(symbol: String): Double = when (symbol.uppercase(Locale.US)) {
        "BTC" -> 3.125
        "BCH" -> 3.125
        "LTC" -> 6.25
        "DOGE" -> 10_000.0
        "RVN" -> 2_500.0
        "ZEC" -> 1.5625
        "KAS" -> 50.0
        else -> 3.125
    }

    private fun defaultCoinFallbackUsd(symbol: String): Double = when (symbol.uppercase(Locale.US)) {
        "BCH" -> 420.0
        "LTC" -> 95.0
        "DOGE" -> 0.28
        "RVN" -> 0.025
        "ZEC" -> 45.0
        "KAS" -> 0.14
        else -> 95_000.0
    }

    /**
     * Live Top-10 Seller & Buyer Profit Optimizer matching web/nicehash-public.mjs
     * across NiceHash's public endpoints (zero API keys required, zero on-device mining).
     */
    suspend fun scanNiceHashProfitOptimizer(limit: Int = 10): Result<NiceHashProfitOptimizerScan> =
        withContext(Dispatchers.IO) {
            runCatching {
                val buyerHints = mapOf(
                    "SHA256ASICBOOST" to Triple("BTC", "PH", 0.000445),
                    "SHA256" to Triple("BTC", "PH", 0.000445),
                    "SCRYPT" to Triple("LTC", "GH", 0.00200),
                    "EQUIHASH" to Triple("ZEC", "MSol", 0.000309),
                    "KAWPOW" to Triple("RVN", "MH", 0.000041),
                    "RANDOMXMONERO" to Triple("XMR", "MH", 0.000101),
                    "RANDOMX" to Triple("XMR", "MH", 0.000101),
                    "KHEAVYHASH" to Triple("KAS", "TH", 0.000171),
                    "DAGGERHASHIMOTO" to Triple("ETC", "MH", 0.000055),
                    "ETCHASH" to Triple("ETC", "MH", 0.000055),
                    "AUTOLYKOS" to Triple("ERG", "MH", 0.000048),
                    "OCTOPUS" to Triple("CFX", "MH", 0.000036),
                    "ZELHASH" to Triple("FLUX", "Sol", 0.000029)
                )

                val simpleBody = fetchJson("https://api2.nicehash.com/main/public/simplemultialgo/info")
                val buyBody = fetchJson("https://api2.nicehash.com/main/public/buy/info")
                val algosBody = runCatching {
                    fetchJson("https://api2.nicehash.com/main/public/mining/algorithms")
                }.getOrNull()
                val statsBody = runCatching {
                    fetchJson("https://api2.nicehash.com/main/public/stats/global/current")
                }.getOrNull()

                val algoMetaByTitle = mutableMapOf<String, Pair<String, Int>>()
                val algoOrderByCode = mutableMapOf<String, Int>()
                if (algosBody != null) {
                    val arr = JSONObject(algosBody).optJSONArray("miningAlgorithms") ?: JSONArray()
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val code = obj.optString("algorithm", "").uppercase(Locale.US)
                        val title = obj.optString("title", code)
                        val order = obj.optInt("order", -1)
                        if (code.isNotBlank()) {
                            algoMetaByTitle[title] = code to order
                            if (order >= 0) algoOrderByCode[code] = order
                        }
                    }
                }

                val statsByAlgoOrder = mutableMapOf<Int, Pair<Int?, Int?>>()
                if (statsBody != null) {
                    val arr = JSONObject(statsBody).optJSONArray("algos") ?: JSONArray()
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val a = obj.optInt("a", -1)
                        if (a >= 0) {
                            val rigs = if (obj.has("r")) obj.optInt("r") else null
                            val orders = if (obj.has("o")) obj.optInt("o") else null
                            statsByAlgoOrder[a] = rigs to orders
                        }
                    }
                }

                val simpleArr = JSONObject(simpleBody).optJSONArray("miningAlgorithms") ?: JSONArray()
                val rawSellers = mutableListOf<NiceHashOptimizerSellerRow>()
                for (i in 0 until simpleArr.length()) {
                    val obj = simpleArr.optJSONObject(i) ?: continue
                    val code = obj.optString("algorithm", "").uppercase(Locale.US)
                    if (code.isBlank()) continue
                    val title = obj.optString("title", code).ifBlank { code }
                    val paying = obj.optString("paying", "0").toDoubleOrNull() ?: obj.optDouble("paying", 0.0)
                    val speed = obj.optString("speed", "0").toDoubleOrNull() ?: obj.optDouble("speed", 0.0)
                    val logSpeed = kotlin.math.log10(max(speed, 1.0))
                    val score = paying * 1e12 * (1.0 + logSpeed / 10.0)
                    val orderId = algoOrderByCode[code]
                    val st = orderId?.let { statsByAlgoOrder[it] }
                    rawSellers += NiceHashOptimizerSellerRow(
                        rank = 0,
                        algorithm = code,
                        title = title,
                        primaryCoin = com.example.domain.engine.NiceHashProfitLabEngine.inferCoinTickerForAlgorithm(code),
                        payingBtc = paying,
                        speed = speed,
                        profitScore = score,
                        rigs = st?.first,
                        orders = st?.second
                    )
                }
                val sellerTop = rawSellers
                    .filter { it.profitScore.isFinite() && it.payingBtc > 0.0 }
                    .sortedByDescending { it.profitScore }
                    .take(limit)
                    .mapIndexed { idx, row -> row.copy(rank = idx + 1) }

                val buyArr = JSONObject(buyBody).optJSONArray("miningAlgorithms") ?: JSONArray()
                val rawBuyers = mutableListOf<NiceHashOptimizerBuyerRow>()
                for (i in 0 until buyArr.length()) {
                    val obj = buyArr.optJSONObject(i) ?: continue
                    val name = obj.optString("name", "").trim()
                    if (name.isBlank()) continue
                    val metaCode = algoMetaByTitle[name]?.first
                        ?: name.uppercase(Locale.US).replace(Regex("\\s+"), "")
                    val minPrice = obj.optString("min_price", "0").toDoubleOrNull() ?: obj.optDouble("min_price", 0.0)
                    val maxPrice = obj.optString("max_price", "0").toDoubleOrNull() ?: obj.optDouble("max_price", 0.0)
                    val maxLimit = obj.optString("max_limit", "0").toDoubleOrNull() ?: obj.optDouble("max_limit", 0.0)
                    val speedText = obj.optString("speed_text", "").trim()
                    val cleanKey = name.uppercase(Locale.US).replace(Regex("\\s+"), "")
                    val hint = buyerHints[cleanKey] ?: buyerHints[metaCode]
                    val poolRev = hint?.third
                    val edgePct = if (poolRev != null && minPrice > 0.0) {
                        ((poolRev - minPrice) / minPrice) * 100.0
                    } else null
                    val edgeScore = if (edgePct == null) 0.0 else max(edgePct, -50.0) + 50.0
                    val liqBoost = kotlin.math.log10(max(maxLimit, 1.0)) * 2.0
                    val score = edgeScore * 10.0 + liqBoost
                    rawBuyers += NiceHashOptimizerBuyerRow(
                        rank = 0,
                        algorithm = metaCode,
                        title = name,
                        ticker = hint?.first ?: com.example.domain.engine.NiceHashProfitLabEngine.inferCoinTickerForAlgorithm(metaCode),
                        unit = speedText.ifBlank { hint?.second ?: "unit" },
                        minPriceBtc = minPrice,
                        maxPriceBtc = maxPrice,
                        maxLimit = maxLimit,
                        poolRevenueBtc = poolRev,
                        edgePct = edgePct,
                        profitScore = score,
                        worthIt = edgePct != null && edgePct > 3.0
                    )
                }
                val buyerTop = rawBuyers
                    .filter { it.profitScore.isFinite() }
                    .sortedByDescending { it.profitScore }
                    .take(limit)
                    .mapIndexed { idx, row -> row.copy(rank = idx + 1) }

                NiceHashProfitOptimizerScan(
                    sellerMarketsScanned = simpleArr.length(),
                    buyerMarketsScanned = buyArr.length(),
                    sellerTop10 = sellerTop,
                    buyerTop10 = buyerTop,
                    scannedAtMs = System.currentTimeMillis()
                )
            }
        }

    fun formatBtcRate(btc: Double): String {
        val v = abs(btc)
        return when {
            v == 0.0 -> "0.0000"
            v < 0.0001 -> "%.7f BTC".format(Locale.US, btc)
            v < 0.01 -> "%.5f BTC".format(Locale.US, btc)
            else -> "%.4f BTC".format(Locale.US, btc)
        }
    }
}
