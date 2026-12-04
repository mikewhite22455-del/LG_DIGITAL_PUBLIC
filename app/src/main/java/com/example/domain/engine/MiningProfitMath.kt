package com.example.domain.engine

data class MiningDailyProfit(
    val gross: Double,
    val electricity: Double,
    val poolFee: Double,
    val otherCosts: Double,
    val net: Double,
    val energyKwh: Double,
    val monthlyNet: Double
)

object MiningProfitMath {
    fun estimateDaily(
        grossRevenue: Double,
        powerWatts: Double,
        electricityRate: Double,
        poolFeePercent: Double,
        otherDailyCosts: Double,
        hours: Double = 24.0
    ): MiningDailyProfit? {
        val values = listOf(grossRevenue, powerWatts, electricityRate, poolFeePercent, otherDailyCosts, hours)
        if (values.any { !it.isFinite() || it < 0.0 } || poolFeePercent > 100.0 || hours > 24.0) return null
        val energy = powerWatts / 1000.0 * hours
        val electricity = energy * electricityRate
        val poolFee = grossRevenue * poolFeePercent / 100.0
        val net = grossRevenue - electricity - poolFee - otherDailyCosts
        if (!net.isFinite() || !energy.isFinite()) return null
        return MiningDailyProfit(grossRevenue, electricity, poolFee, otherDailyCosts, net, energy, net * 30.0)
    }
}
