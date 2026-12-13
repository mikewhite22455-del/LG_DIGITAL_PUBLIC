package com.example.domain.engine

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

    /** Independently sourced, normalized quotes. Revenue is gross before pool fees. */
    data class PoolQuote(
        val coin: String, val pool: String, val algorithm: String, val unit: String,
        val product: String, val priceBtcPerUnitDay: Double,
        val revenueBtcPerUnitDay: Double, val maxUnits: Double,
        val minSpendBtc: Double, val poolFeeRate: Double,
        val serviceFeeRate: Double, val fixedFeesBtc: Double,
        val otherFeesBtc: Double, val quotedAtMs: Long, val compatible: Boolean
    )
    data class PoolProfit(val quote: PoolQuote, val units: Double,
        val costBtc: Double, val revenueBtc: Double, val netBtc: Double)

    fun rankPools(quotes: List<PoolQuote>, budgetBtc: Double, hours: Double,
                  nowMs: Long, maxAgeMs: Long = 300000L): List<PoolProfit> {
        if (!budgetBtc.isFinite() || budgetBtc <= 0 || !hours.isFinite() ||
            hours <= 0 || hours > 240 || maxAgeMs <= 0) return emptyList()
        return quotes.mapNotNull { q ->
            val values = listOf(q.priceBtcPerUnitDay, q.revenueBtcPerUnitDay,
                q.maxUnits, q.minSpendBtc, q.poolFeeRate, q.serviceFeeRate,
                q.fixedFeesBtc, q.otherFeesBtc)
            if (q.coin.isBlank() || q.pool.isBlank() || q.algorithm.isBlank() ||
                !MarketSnapshot.validBuyer(q.priceBtcPerUnitDay, q.unit, 0.0, q.maxUnits) ||
                !MarketSnapshot.compatibleUnit(q.algorithm, q.unit) ||
                !q.compatible || q.quotedAtMs <= 0 || q.quotedAtMs > nowMs ||
                nowMs - q.quotedAtMs > maxAgeMs || values.any { !it.isFinite() || it < 0 } ||
                q.priceBtcPerUnitDay <= 0 || q.maxUnits <= 0 ||
                q.poolFeeRate >= 1 || q.serviceFeeRate >= 1 || q.product !in setOf("marketplace", "vmm")) return@mapNotNull null
            val fixed = q.fixedFeesBtc + q.otherFeesBtc
            val unitCost = q.priceBtcPerUnitDay * (hours / 24)
            if (!unitCost.isFinite() || unitCost <= 0) return@mapNotNull null
            val spend = min((budgetBtc - fixed) / (1 + q.serviceFeeRate), q.maxUnits * unitCost)
            val units = spend / unitCost
            if (spend <= 0 || spend < q.minSpendBtc || !units.isFinite() || units <= 0) return@mapNotNull null
            val cost = spend * (1 + q.serviceFeeRate) + fixed
            val revenue = units * (hours / 24) * q.revenueBtcPerUnitDay * (1 - q.poolFeeRate)
            if (!revenue.isFinite() || !cost.isFinite()) return@mapNotNull null
            PoolProfit(q, units, cost, revenue, revenue - cost)
        }.sortedByDescending { it.netBtc }
            .distinctBy { it.quote.coin.trim().uppercase() }.take(10)
    }

    // Bare order prices and unverified revenue hints cannot enter the net ranking.
    fun rankRentals(offers: List<RentalOffer>, limit: Int = 10): List<RankedOffer> =
        offers.filter { it.algorithm.isNotBlank() &&
            MarketSnapshot.validBuyer(it.marketPriceBtcPerUnitDay, it.unit, 0.0, it.maxLimit) &&
            MarketSnapshot.compatibleUnit(it.algorithm, it.unit) }
            .sortedBy { it.algorithm }.take(limit.coerceAtLeast(0))
            .mapIndexed { i, o -> RankedOffer(Mode.HASHPOWER_RENTALS, i + 1, o.title, o.algorithm,
                "Rate in BTC per ${o.unit} per day", o.marketPriceBtcPerUnitDay,
                null, null, 0.0, false, "Quote only. No verified pool estimate.") }

    fun rankEasyMining(offers: List<EasyMiningOffer>, limit: Int = 10): List<RankedOffer> {
        val scored = offers.mapNotNull { offer ->
            // Team rewards need a verified per-ticket share. A full block is not that share.
            if (!offer.available || offer.kind != "solo" || !offer.currency.equals("BTC", true) ||
                offer.algorithm.isBlank() || offer.durationSec <= 0 ||
                !offer.priceBtc.isFinite() || offer.priceBtc <= 0 ||
                !offer.probabilityDenominator.isFinite() || offer.probabilityDenominator < 1 ||
                !offer.blockRewardCoin.isFinite() || offer.blockRewardCoin <= 0) return@mapNotNull null
            val denom = offer.probabilityDenominator
            val expectedBtc = offer.blockRewardCoin / denom
            val edge = (expectedBtc / offer.priceBtc - 1) * 100
            if (!edge.isFinite()) return@mapNotNull null
            val durationH = offer.durationSec / 3600.0
            RankedOffer(
                mode = Mode.EASYMINING_PACKAGES,
                rank = 0,
                title = "${offer.name} · ${offer.kind}",
                algorithm = offer.algorithm,
                detail = "${offer.currency} · 1 in ${denom} · ${durationH}h · reward ${"%.6f".format(offer.blockRewardCoin)}",
                costBtc = offer.priceBtc,
                expectedRevenueBtc = expectedBtc,
                expectedEdgePct = edge,
                profitScore = edge,
                worthIt = false,
                disclaimer = "Expected value uses the stated odds and fee-adjusted reward. Actual payouts vary."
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
        if (listOf(priceBtcPerUnitDay, limitUnits, amountBtc).any { !it.isFinite() || it <= 0.0 }) {
            return Triple(0.0, 0.0, 0.0)
        }
        val spendPerHour = (priceBtcPerUnitDay * limitUnits) / 24.0
        if (!spendPerHour.isFinite() || spendPerHour <= 0) return Triple(0.0, 0.0, 0.0)
        val durationHours = min(amountBtc / spendPerHour, 10.0 * 24.0)
        val spend = min(amountBtc, spendPerHour * durationHours)
        val total = spend + spend * BUYER_FEE_RATE + CREATE_FEE_BTC
        return if (total.isFinite() && spend > 0) Triple(durationHours, spend, total) else Triple(0.0, 0.0, 0.0)
    }

    private fun rank(items: List<RankedOffer>, limit: Int): List<RankedOffer> =
        items.filter { it.profitScore.isFinite() }
            .sortedByDescending { it.profitScore }
            .take(limit.coerceAtLeast(0))
            .mapIndexed { i, row -> row.copy(rank = i + 1) }
}
