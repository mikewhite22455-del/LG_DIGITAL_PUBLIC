package com.example.domain.engine

import com.example.domain.models.BaseFiatCurrency
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Native Kotlin implementation of the LG Digital / NiceHash Hashrate Buyer Lab &
 * Profit Optimizer calculation suite — supporting seamless CAD & USD fiat translation
 * across every calculator (with exact 3% NiceHash buyer fee + 0.00001 BTC order create fee).
 */
data class NiceHashLabCoin(
    val id: String,
    val name: String,
    val ticker: String,
    val algorithm: String,
    val unit: String,
    val marketPriceBtc: Double,
    val poolRevenueBtc: Double,
    val availableUnits: Double
)

data class NiceHashAlgoEdgeRow(
    val coin: NiceHashLabCoin,
    val edgePct: Double,
    val worthIt: Boolean
)

data class NiceHashCompareResult(
    val cappedUnits: Double,
    val costBtc: Double,
    val revenueBtc: Double,
    val netDayBtc: Double,
    val edgePct: Double
)

data class NiceHashOrderEconomicsResult(
    val durationHours: Double,
    val projectedSpendBtc: Double,
    val buyerFeeBtc: Double,
    val totalCostBtc: Double
)

data class NiceHashProfitCalcResult(
    val buyerFeeBtc: Double,
    val totalCostBtc: Double,
    val netReceivedBtc: Double,
    val profitBtc: Double
)

data class NiceHashEarningsCurvePoint(
    val hashrate: Double,
    val earningsBtc: Double,
    val costBtc: Double,
    val netBtc: Double
)

data class NiceHashRivalOrder(
    val id: String,
    val priceBtc: Double,
    val limitUnits: Double,
    val ageHours: Int,
    val kind: String
)

data class NiceHashTimelinePoint(
    val hourLabel: String,
    val earningsBtc: Double,
    val costBtc: Double,
    val difficultyIndex: Double
)

object NiceHashProfitLabEngine {
    const val BUYER_FEE_RATE = 0.03
    const val ORDER_CREATE_FEE_BTC = 0.00001
    const val MAX_ORDER_DAYS = 10.0

    val BUYING_STEPS: List<Pair<String, String>> = listOf(
        "Deposit BTC" to "Fund your NiceHash wallet with Bitcoin. Hashrate is paid in BTC only; unused balance can be withdrawn anytime.",
        "Pick coin & algorithm" to "Match the coin you want to mine to its Proof-of-Work algorithm. Price per unit varies by market demand.",
        "Wire a mining pool" to "Register a worker on your pool, save stratum settings in My pools, then verify the connection before bidding.",
        "Place the order" to "Set price (priority), limit (max speed), and amount (BTC budget). Duration is derived from those three.",
        "Monitor & adjust" to "Watch accepted shares, rejects, and delta. Raise price to climb the book, refill amount, or cancel with unused BTC returned.",
        "Check real P&L" to "Profit is pool payout minus spent hashrate, NiceHash’s 3% buyer fee, pool fees, and withdrawal costs — not a calculator estimate."
    )

    val CLOUD_VS_NICEHASH: List<Triple<String, String, String>> = listOf(
        Triple("Type", "Long-term prepaid contracts", "Short-term marketplace bids"),
        Triple("Duration", "Months, years, or “lifetime”", "Minutes up to 10 days"),
        Triple("Payment", "Upfront lock-in", "Pay only for delivered hashrate"),
        Triple("Price", "Set by the farm", "Supply & demand on the open book"),
        Triple("Control", "Provider picks pool & payout", "You pick pool; rewards hit your wallet"),
        Triple("Risk", "Stuck if mining goes red", "Cancel anytime; unused BTC returns")
    )

    val MARKETPLACE_RULES: List<Pair<String, String>> = listOf(
        "Price sets priority" to "On each algorithm × region book, higher BTC/unit/day climbs above lower bids. Equal prices keep older orders first.",
        "EasyMining & fixed first" to "EasyMining / Business / Fixed-style orders outrank standard bids before price sorting applies within each class.",
        "You pay accepted shares" to "Rejected or dead pool connections do not spend your balance the same way. Red orders usually mean the pool link failed."
    )

    val LAB_COINS: List<NiceHashLabCoin> = listOf(
        NiceHashLabCoin("btc", "Bitcoin", "BTC", "SHA256AsicBoost", "PH/s", 0.000412, 0.000445, 820.0),
        NiceHashLabCoin("zec", "Zcash (Z15 Pro)", "ZEC", "Equihash", "MSol/s", 0.000285, 0.000309, 145.0),
        NiceHashLabCoin("ltc", "Litecoin", "LTC", "Scrypt", "GH/s", 0.00185, 0.00202, 340.0),
        NiceHashLabCoin("doge", "Dogecoin", "DOGE", "Scrypt", "GH/s", 0.00185, 0.00198, 310.0),
        NiceHashLabCoin("kas", "Kaspa", "KAS", "kHeavyHash", "TH/s", 0.000156, 0.000171, 180.0),
        NiceHashLabCoin("xmr", "Monero", "XMR", "RandomX", "MH/s", 0.000092, 0.000101, 95.0),
        NiceHashLabCoin("rvn", "Ravencoin", "RVN", "KawPow", "MH/s", 0.000038, 0.000041, 420.0)
    )

    fun coinEdgePct(coin: NiceHashLabCoin): Double {
        if (coin.marketPriceBtc <= 0.0) return 0.0
        return ((coin.poolRevenueBtc - coin.marketPriceBtc) / coin.marketPriceBtc) * 100.0
    }

    fun buildAlgoCompare(coins: List<NiceHashLabCoin> = LAB_COINS): List<NiceHashAlgoEdgeRow> =
        coins.map { coin ->
            val edge = coinEdgePct(coin)
            NiceHashAlgoEdgeRow(coin = coin, edgePct = edge, worthIt = edge > 3.0)
        }.sortedByDescending { it.edgePct }

    fun compareHashBudget(coin: NiceHashLabCoin, units: Double): NiceHashCompareResult {
        val capped = min(max(units, 0.0), coin.availableUnits)
        val costBtc = coin.marketPriceBtc * capped * (1.0 + BUYER_FEE_RATE)
        val revenueBtc = coin.poolRevenueBtc * capped
        return NiceHashCompareResult(
            cappedUnits = capped,
            costBtc = costBtc,
            revenueBtc = revenueBtc,
            netDayBtc = revenueBtc - costBtc,
            edgePct = coinEdgePct(coin)
        )
    }

    fun calcOrderEconomics(
        amountBtc: Double,
        priceBtcPerUnitDay: Double,
        limitUnits: Double
    ): NiceHashOrderEconomicsResult {
        if (priceBtcPerUnitDay <= 0.0 || limitUnits <= 0.0 || amountBtc <= 0.0) {
            return NiceHashOrderEconomicsResult(0.0, 0.0, 0.0, 0.0)
        }
        val spendPerHour = (priceBtcPerUnitDay * limitUnits) / 24.0
        val durationHours = min(amountBtc / spendPerHour, 10.0 * 24.0)
        val projectedSpend = min(amountBtc, spendPerHour * durationHours)
        val buyerFee = projectedSpend * BUYER_FEE_RATE
        return NiceHashOrderEconomicsResult(
            durationHours = durationHours,
            projectedSpendBtc = projectedSpend,
            buyerFeeBtc = buyerFee,
            totalCostBtc = projectedSpend + buyerFee + ORDER_CREATE_FEE_BTC
        )
    }

    fun calcProfit(
        orderSpentBtc: Double,
        poolPayoutBtc: Double,
        poolFeeRate: Double = 0.01,
        otherFeesBtc: Double = 0.0
    ): NiceHashProfitCalcResult {
        val buyerFee = orderSpentBtc * BUYER_FEE_RATE
        val totalCost = orderSpentBtc + buyerFee + ORDER_CREATE_FEE_BTC
        val poolFee = poolPayoutBtc * poolFeeRate
        val netReceived = poolPayoutBtc - poolFee - otherFeesBtc
        return NiceHashProfitCalcResult(
            buyerFeeBtc = buyerFee,
            totalCostBtc = totalCost,
            netReceivedBtc = netReceived,
            profitBtc = netReceived - totalCost
        )
    }

    fun buildHashrateCurve(coin: NiceHashLabCoin, points: Int = 8): List<NiceHashEarningsCurvePoint> {
        val count = points.coerceAtLeast(2)
        return (1..count).map { i ->
            val hr = (i.toDouble() / count.toDouble()) * coin.availableUnits
            val earnings = coin.poolRevenueBtc * hr
            val cost = coin.marketPriceBtc * hr * (1.0 + BUYER_FEE_RATE)
            NiceHashEarningsCurvePoint(
                hashrate = hr,
                earningsBtc = earnings,
                costBtc = cost,
                netBtc = earnings - cost
            )
        }
    }

    /** Sample rival order book for buyer-rank education (not a live NiceHash feed). */
    fun buildRivalBook(coin: NiceHashLabCoin, yourPriceBtc: Double): List<NiceHashRivalOrder> {
        val base = coin.marketPriceBtc
        val seeds = listOf(
            RivalSeed(1.08, 42.0, 14, "fixed"),
            RivalSeed(1.04, 18.0, 3, "standard"),
            RivalSeed(1.01, 55.0, 9, "standard"),
            RivalSeed(0.99, 27.0, 21, "standard"),
            RivalSeed(0.96, 12.0, 2, "standard"),
            RivalSeed(0.93, 33.0, 6, "standard")
        )
        val rivals = seeds.mapIndexed { i, s ->
            NiceHashRivalOrder(
                id = "r$i",
                priceBtc = (base * s.mul),
                limitUnits = s.limit,
                ageHours = s.ageHours,
                kind = s.kind
            )
        }
        return if (yourPriceBtc > 0.0) {
            rivals + NiceHashRivalOrder(
                id = "you",
                priceBtc = yourPriceBtc,
                limitUnits = 0.0,
                ageHours = 0,
                kind = "standard"
            )
        } else {
            rivals
        }
    }

    fun sortOrderBook(orders: List<NiceHashRivalOrder>): List<NiceHashRivalOrder> =
        orders.sortedWith(
            compareBy<NiceHashRivalOrder> { if (it.kind == "fixed") 0 else 1 }
                .thenByDescending { it.priceBtc }
                .thenByDescending { it.ageHours }
        )

    /** Synthetic 24h earnings vs cost timeline with mild difficulty drift. */
    fun buildDayTimeline(coin: NiceHashLabCoin, hashrate: Double): List<NiceHashTimelinePoint> =
        (0 until 24).map { hour ->
            val wave = 1.0 + kotlin.math.sin((hour / 24.0) * Math.PI * 2.0) * 0.08
            val difficultyIndex = 1.0 + kotlin.math.cos((hour / 12.0) * Math.PI) * 0.06
            val earnings = (coin.poolRevenueBtc * hashrate * wave) / 24.0 / difficultyIndex
            val cost = (coin.marketPriceBtc * hashrate) / 24.0
            NiceHashTimelinePoint(
                hourLabel = String.format(Locale.US, "%02d:00", hour),
                earningsBtc = earnings,
                costBtc = cost,
                difficultyIndex = difficultyIndex
            )
        }

    /** Deterministic variance samples — short orders swing harder than long ones. */
    fun sampleVarianceOutcomes(expectedNet: Double, hours: Double, samples: Int = 40): List<Double> {
        val volatility = max(0.15, 2.2 / kotlin.math.sqrt(max(hours, 0.5)))
        val n = samples.coerceAtLeast(4)
        return (1..n).map { i ->
            val t = i.toDouble() / (n + 1).toDouble()
            val shock = kotlin.math.sin(t * 12.7) * 0.55 + kotlin.math.cos(t * 5.3) * 0.35
            expectedNet * (1.0 + shock * volatility)
        }
    }

    private data class RivalSeed(
        val mul: Double,
        val limit: Double,
        val ageHours: Int,
        val kind: String
    )

    /** Convert BTC into display fiat currency (CAD or USD). */
    fun btcToFiat(btc: Double, btcPriceUsd: Double, fiat: BaseFiatCurrency, usdToCad: Double): Double {
        val fx = if (fiat == BaseFiatCurrency.CAD) usdToCad else 1.0
        return btc * btcPriceUsd * fx
    }

    /** Convert display fiat currency (CAD or USD) back into BTC for exact fee math. */
    fun fiatToBtc(fiatAmount: Double, btcPriceUsd: Double, fiat: BaseFiatCurrency, usdToCad: Double): Double {
        val fx = if (fiat == BaseFiatCurrency.CAD) usdToCad else 1.0
        val denom = btcPriceUsd * fx
        return if (denom > 0.0) fiatAmount / denom else 0.0
    }

    fun formatFiatAmount(amount: Double, fiat: BaseFiatCurrency, signed: Boolean = false): String {
        val prefix = if (fiat == BaseFiatCurrency.CAD) "CA$" else "$"
        val sign = when {
            amount < 0 -> "-"
            signed && amount > 0 -> "+"
            else -> ""
        }
        val a = abs(amount)
        return when {
            a >= 1_000.0 -> "$sign$prefix${String.format(Locale.US, "%,.0f", a)}"
            a >= 10.0 -> "$sign$prefix${String.format(Locale.US, "%.2f", a)}"
            a >= 0.01 -> "$sign$prefix${String.format(Locale.US, "%.2f", a)}"
            a == 0.0 -> "${prefix}0.00"
            else -> "$sign$prefix${String.format(Locale.US, "%.4f", a)}"
        }
    }

    fun formatBtcSub(btc: Double): String {
        val a = abs(btc)
        val sign = if (btc < 0) "-" else ""
        return when {
            a == 0.0 -> "0 BTC"
            a < 0.0001 -> "$sign${String.format(Locale.US, "%.6f", a)} BTC"
            a < 0.1 -> "$sign${String.format(Locale.US, "%.5f", a)} BTC"
            else -> "$sign${String.format(Locale.US, "%.4f", a)} BTC"
        }
    }

    fun inferCoinTickerForAlgorithm(algorithm: String): String {
        val up = algorithm.trim().uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "")
        return when {
            up.contains("SHA256") -> "BTC"
            up.contains("SCRYPT") -> "LTC"
            up.contains("KHEAVYHASH") -> "KAS"
            up.contains("EQUIHASH") || up.contains("ZHASH") || up.contains("BEAM") -> "ZEC"
            up.contains("RANDOMX") -> "XMR"
            up.contains("KAWPOW") -> "RVN"
            up.contains("DAGGER") || up.contains("ETCHASH") -> "ETC"
            up.contains("AUTOLYKOS") -> "ERG"
            up.contains("OCTOPUS") -> "CFX"
            up.contains("ZELHASH") -> "FLUX"
            up.contains("BLAKE") || up.contains("DECRED") -> "DCR"
            up.contains("KADENA") -> "KDA"
            up.contains("DASH") || up.contains("X11") -> "DASH"
            else -> "BTC"
        }
    }
}
