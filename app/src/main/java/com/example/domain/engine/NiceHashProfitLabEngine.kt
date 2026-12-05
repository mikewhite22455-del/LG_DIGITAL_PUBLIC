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

object NiceHashProfitLabEngine {
    const val BUYER_FEE_RATE = 0.03
    const val ORDER_CREATE_FEE_BTC = 0.00001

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
