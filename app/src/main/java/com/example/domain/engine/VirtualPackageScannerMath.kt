package com.example.domain.engine

import kotlin.math.max
import kotlin.math.min

/**
 * Educational ranking for NiceHash virtual-mining offers.
 * Modes: HASHPOWER_RENTALS (marketplace buy) and EASYMINING_PACKAGES (solo/team tickets).
 * Never places orders or buys hashpower.
 */
object VirtualPackageScannerMath {

    enum class Mode(val id: String, val label: String) {
        HASHPOWER_RENTALS("rentals", "Hashpower Rentals"),
        EASYMINING_PACKAGES("easymining", "EasyMining Packages")
    }

    data class RentalOffer(
        val algorithm: String,
        val title: String,
        val unit: String,
        val marketPriceBtcPerUnitDay: Double,
        val poolRevenueHintBtcPerUnitDay: Double?,
        val maxLimit: Double,
        val minAmountBtc: Double
    )

    data class EasyMiningOffer(
        val id: String,
        val name: String,
        val kind: String,
        val algorithm: String,
        val currency: String,
        val priceBtc: Double,
        val probabilityDenominator: Double,
        val blockRewardCoin: Double,
        val durationSec: Int,
        val available: Boolean
    )

    data class RankedOffer(
        val mode: Mode,
        val rank: Int,
        val title: String,
        val algorithm: String,
        val detail: String,
        val costBtc: Double,
        val expectedRevenueBtc: Double?,
        val expectedEdgePct: Double?,
        val profitScore: Double,
        val worthIt: Boolean,
        val disclaimer: String
    )

    const val BUYER_FEE_RATE = 0.03
    const val CREATE_FEE_BTC = 0.00001

    fun rankRentals(offers: List<RentalOffer>, limit: Int = 10): List<RankedOffer> {
        val scored = offers.mapNotNull { offer ->
            val price = offer.marketPriceBtcPerUnitDay
            if (!price.isFinite() || price <= 0.0) return@mapNotNull null
            val revenue = offer.poolRevenueHintBtcPerUnitDay
            val edge = if (revenue != null && revenue.isFinite() && revenue > 0.0) {
                ((revenue - price) / price) * 100.0
            } else {
                null
            }
            val liq = kotlin.math.log10(max(offer.maxLimit, 1.0))
            val score = if (edge != null) max(edge, -50.0) + 50.0 + liq else liq
            RankedOffer(
                mode = Mode.HASHPOWER_RENTALS,
                rank = 0,
                title = offer.title,
                algorithm = offer.algorithm,
                detail = "Market ${"%.8f".format(price)} BTC/${offer.unit}/day · max ${offer.maxLimit} · min order ${offer.minAmountBtc} BTC",
                costBtc = price,
                expectedRevenueBtc = revenue,
                expectedEdgePct = edge,
                profitScore = score,
                worthIt = edge != null && edge > 3.0,
                disclaimer = "Educational buyer-edge estimate using public paying/buy info. Not an order."
            )
        }
        return rank(scored, limit)
    }

    fun rankEasyMining(offers: List<EasyMiningOffer>, limit: Int = 10): List<RankedOffer> {
        val scored = offers.mapNotNull { offer ->
            if (!offer.available) return@mapNotNull null
            if (!offer.priceBtc.isFinite() || offer.priceBtc <= 0.0) return@mapNotNull null
            val denom = max(offer.probabilityDenominator, 1e-9)
            val winChance = min(1.0, 1.0 / denom)
            val expectedCoin = winChance * max(offer.blockRewardCoin, 0.0)
            // BTC-settled packages: treat expected coin reward as BTC EV when currency is BTC.
            val expectedBtc = if (offer.currency.equals("BTC", true)) expectedCoin else null
            val edge = if (expectedBtc != null && offer.priceBtc > 0.0) {
                ((expectedBtc - offer.priceBtc) / offer.priceBtc) * 100.0
            } else {
                null
            }
            val durationH = offer.durationSec / 3600.0
            val score = when {
                edge != null -> max(edge, -80.0) + 50.0
                else -> expectedCoin / offer.priceBtc
            }
            RankedOffer(
                mode = Mode.EASYMINING_PACKAGES,
                rank = 0,
                title = "${offer.name} · ${offer.kind}",
                algorithm = offer.algorithm,
                detail = "${offer.currency} · 1 in ${"%.0f".format(denom)} · ${durationH}h · reward ${"%.6f".format(offer.blockRewardCoin)}",
                costBtc = offer.priceBtc,
                expectedRevenueBtc = expectedBtc,
                expectedEdgePct = edge,
                profitScore = score,
                worthIt = edge != null && edge > 0.0,
                disclaimer = "Chance-based EasyMining EV uses 1/probability × block reward. Lottery outcomes vary; LG Digital never buys tickets."
            )
        }
        return rank(scored, limit)
    }

    /** Project rental spend for a virtual package (amount BTC, limit units, price/unit/day). */
    fun projectRentalPackage(
        priceBtcPerUnitDay: Double,
        limitUnits: Double,
        amountBtc: Double
    ): Triple<Double, Double, Double> {
        // returns durationHours, spendBtc, totalCostBtc
        if (priceBtcPerUnitDay <= 0.0 || limitUnits <= 0.0 || amountBtc <= 0.0) {
            return Triple(0.0, 0.0, 0.0)
        }
        val spendPerHour = (priceBtcPerUnitDay * limitUnits) / 24.0
        val durationHours = min(amountBtc / spendPerHour, 10.0 * 24.0)
        val spend = min(amountBtc, spendPerHour * durationHours)
        val total = spend + spend * BUYER_FEE_RATE + CREATE_FEE_BTC
        return Triple(durationHours, spend, total)
    }

    private fun rank(items: List<RankedOffer>, limit: Int): List<RankedOffer> =
        items.filter { it.profitScore.isFinite() }
            .sortedByDescending { it.profitScore }
            .take(limit)
            .mapIndexed { i, row -> row.copy(rank = i + 1, profitScore = (row.profitScore * 100.0).toLong() / 100.0) }
}
