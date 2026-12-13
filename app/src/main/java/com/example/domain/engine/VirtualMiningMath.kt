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
        require(listOf(priceMultiplier, limitUnits, amountBtc).all { it.isFinite() && it > 0 })
        require(limitUnits <= coin.availableUnits)
        val price = coin.marketPriceBtc * priceMultiplier
        val spendPerHour = price * limitUnits / 24.0
        require(spendPerHour.isFinite() && spendPerHour > 0)
        val hours = min(amountBtc / spendPerHour, 240.0)
        val spend = min(amountBtc, spendPerHour * hours)
        val fee = spend * BUYER_FEE_RATE
        val total = spend + fee + ORDER_CREATE_FEE_BTC
        require(total.isFinite() && spend > 0)
        return OrderProjection(price, hours, spend, fee, total)
    }

    /** Scenario only. The payout input is gross, before pool fees. */
    fun realizedPnl(spentBtc: Double, payoutBtc: Double, poolFeeRate: Double, otherBtc: Double): RealizedPnl {
        require(listOf(spentBtc, payoutBtc, otherBtc).all { it.isFinite() && it >= 0 })
        require(spentBtc > 0 && poolFeeRate in 0.0..0.5)
        val buyerFee = spentBtc * BUYER_FEE_RATE
        val totalCost = spentBtc + buyerFee + ORDER_CREATE_FEE_BTC
        val netReceived = payoutBtc * (1 - poolFeeRate) - otherBtc
        require((netReceived - totalCost).isFinite())
        return RealizedPnl(buyerFee, totalCost, netReceived, netReceived - totalCost)
    }

    /** One new order per scenario for a single day. Inputs are examples, never a payout feed. */
    fun sampleRanking(unitsPerDay: Double, poolFeeRate: Double): List<SideResult> =
        if (!unitsPerDay.isFinite() || unitsPerDay <= 0 || poolFeeRate !in 0.0..0.5) emptyList()
        else SAMPLE_SCENARIOS.map { score(it, unitsPerDay, poolFeeRate) }.sortedByDescending { it.netBtc }

    private fun score(scenario: VirtualMiningScenario, unitsPerDay: Double, poolFeeRate: Double): SideResult {
        val capped = min(unitsPerDay, scenario.availableUnits)
        require(unitsPerDay.isFinite() && capped > 0 && poolFeeRate in 0.0..0.5)
        val cost = scenario.marketPriceBtc * capped * (1.0 + BUYER_FEE_RATE) + ORDER_CREATE_FEE_BTC
        val revenue = scenario.poolRevenueBtc * capped * (1.0 - poolFeeRate)
        val net = revenue - cost
        return SideResult(scenario, capped, cost, revenue, net, net / cost * 100.0)
    }

    private fun scenario(id: String): VirtualMiningScenario =
        requireNotNull(SAMPLE_SCENARIOS.singleOrNull { it.id == id }) { "Unknown mining scenario" }
}
