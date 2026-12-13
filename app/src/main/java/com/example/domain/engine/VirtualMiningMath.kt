package com.example.domain.engine

import com.example.domain.models.VirtualMiningScenario
import kotlin.math.min

/** Educational virtual hashrate-rent economics (buyer fee + create fee). No real orders. */
object VirtualMiningMath {
    const val BUYER_FEE_RATE = 0.03
    const val ORDER_CREATE_FEE_BTC = 0.00001

    val SAMPLE_SCENARIOS: List<VirtualMiningScenario> = listOf(
        VirtualMiningScenario("btc", "BTC", "SHA256AsicBoost", "PH/s", 0.000412, 0.000445, 820.0),
        VirtualMiningScenario("ltc", "LTC", "Scrypt", "GH/s", 0.00185, 0.00202, 340.0),
        VirtualMiningScenario("doge", "DOGE", "Scrypt", "GH/s", 0.00185, 0.00198, 310.0),
        VirtualMiningScenario("xmr", "XMR", "RandomX", "MH/s", 0.000092, 0.000101, 95.0),
        VirtualMiningScenario("rvn", "RVN", "KawPow", "MH/s", 0.000038, 0.000041, 420.0),
        VirtualMiningScenario("kas", "KAS", "kHeavyHash", "TH/s", 0.000156, 0.000171, 180.0)
    )

    data class CompareResult(
        val left: SideResult,
        val right: SideResult,
        val betterTicker: String?,
        val netDeltaBtc: Double
    )

    data class SideResult(
        val scenario: VirtualMiningScenario,
        val units: Double,
        val costBtc: Double,
        val revenueBtc: Double,
        val netBtc: Double,
        val edgePct: Double
    )

    data class OrderProjection(
        val priceBtc: Double,
        val durationHours: Double,
        val projectedSpendBtc: Double,
        val buyerFeeBtc: Double,
        val totalCostBtc: Double
    )

    data class RealizedPnl(
        val buyerFeeBtc: Double,
        val totalCostBtc: Double,
        val netReceivedBtc: Double,
        val profitBtc: Double
    )

    fun compare(leftId: String, rightId: String, unitsPerDay: Double, poolFeeRate: Double = 0.0): CompareResult {
        val left = score(scenario(leftId), unitsPerDay, poolFeeRate)
        val right = score(scenario(rightId), unitsPerDay, poolFeeRate)
        val better = when {
            left.netBtc > right.netBtc -> left.scenario.ticker
            right.netBtc > left.netBtc -> right.scenario.ticker
            else -> null
        }
        return CompareResult(left, right, better, kotlin.math.abs(left.netBtc - right.netBtc))
    }

    fun projectOrder(
        scenarioId: String,
        priceMultiplier: Double,
        limitUnits: Double,
        amountBtc: Double
    ): OrderProjection {
        val coin = scenario(scenarioId)
        val price = coin.marketPriceBtc * priceMultiplier.coerceAtLeast(0.01)
        var durationHours = 0.0
        var projectedSpend = 0.0
        var buyerFee = 0.0
        var totalCost = 0.0
        if (price > 0.0 && limitUnits > 0.0 && amountBtc > 0.0) {
            val spendPerHour = (price * limitUnits) / 24.0
            durationHours = min(amountBtc / spendPerHour, 10.0 * 24.0)
            projectedSpend = min(amountBtc, spendPerHour * durationHours)
            buyerFee = projectedSpend * BUYER_FEE_RATE
            totalCost = projectedSpend + buyerFee + ORDER_CREATE_FEE_BTC
        }
        return OrderProjection(price, durationHours, projectedSpend, buyerFee, totalCost)
    }

    fun realizedPnl(spentBtc: Double, payoutBtc: Double, poolFeeRate: Double, otherBtc: Double): RealizedPnl {
        val buyerFee = spentBtc * BUYER_FEE_RATE
        val totalCost = spentBtc + buyerFee + ORDER_CREATE_FEE_BTC
        val netReceived = payoutBtc - payoutBtc * poolFeeRate.coerceIn(0.0, 0.5) - otherBtc
        return RealizedPnl(buyerFee, totalCost, netReceived, netReceived - totalCost)
    }

    /** One new order per scenario for a single day. Inputs are examples, never a payout feed. */
    fun sampleRanking(unitsPerDay: Double, poolFeeRate: Double): List<SideResult> =
        SAMPLE_SCENARIOS.map { score(it, unitsPerDay, poolFeeRate) }.sortedByDescending { it.netBtc }

    private fun score(scenario: VirtualMiningScenario, unitsPerDay: Double, poolFeeRate: Double): SideResult {
        val capped = min(unitsPerDay, scenario.availableUnits)
        if (!unitsPerDay.isFinite() || capped <= 0 || poolFeeRate !in 0.0..0.5) {
            return SideResult(scenario, 0.0, 0.0, 0.0, 0.0, 0.0)
        }
        val cost = scenario.marketPriceBtc * capped * (1.0 + BUYER_FEE_RATE) + ORDER_CREATE_FEE_BTC
        val revenue = scenario.poolRevenueBtc * capped * (1.0 - poolFeeRate)
        val net = revenue - cost
        return SideResult(scenario, capped, cost, revenue, net, net / cost * 100.0)
    }

    private fun scenario(id: String): VirtualMiningScenario =
        SAMPLE_SCENARIOS.firstOrNull { it.id == id } ?: SAMPLE_SCENARIOS.first()
}
