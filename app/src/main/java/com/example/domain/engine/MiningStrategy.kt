package com.example.domain.engine

data class MiningStrategyInputs(
    val hours: Double,
    val grossPerDay: Double,
    val watts: Double,
    val peakHours: Double,
    val peakRate: Double,
    val offPeakRate: Double,
    val rentalPerDay: Double,
    val setupFee: Double,
    val poolFeePercent: Double,
    val payoutThreshold: Double,
    val spendingCap: Double
)

data class MiningStrategyEstimate(
    val gross: Double,
    val power: Double,
    val rental: Double,
    val physicalNet: Double,
    val rentalNet: Double,
    val payoutDays: Double?,
    val withinCap: Boolean
)

fun compareMiningStrategy(input: MiningStrategyInputs): MiningStrategyEstimate? = with(input) {
    val values = listOf(
        hours, grossPerDay, watts, peakHours, peakRate, offPeakRate,
        rentalPerDay, setupFee, poolFeePercent, payoutThreshold, spendingCap
    )
    if (values.any { !it.isFinite() || it < 0 } ||
        hours <= 0 || hours > 240 || peakHours > 24 || poolFeePercent > 100
    ) return null

    val days = hours / 24
    val gross = grossPerDay * days
    val poolFee = gross * poolFeePercent / 100
    val power = (watts / 1000) * (peakHours * peakRate + (24 - peakHours) * offPeakRate) * days
    val rental = rentalPerDay * days * (1 + NiceHashProfitLabEngine.BUYER_FEE_RATE) + setupFee
    val physicalNet = gross - poolFee - power
    val rentalNet = gross - poolFee - rental
    val dailyPoolCredit = grossPerDay * (1 - poolFeePercent / 100)
    val payoutDays = if (dailyPoolCredit > 0) payoutThreshold / dailyPoolCredit else null
    if (listOf(gross, power, rental, physicalNet, rentalNet, dailyPoolCredit).any { !it.isFinite() } ||
        payoutDays?.isFinite() == false
    ) return null

    MiningStrategyEstimate(gross, power, rental, physicalNet, rentalNet, payoutDays, rental <= spendingCap)
}
