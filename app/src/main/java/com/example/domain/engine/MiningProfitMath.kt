package com.example.domain.engine

data class MiningDailyProfit(
    val gross: Double, val electricity: Double, val poolFee: Double,
    val otherCosts: Double, val net: Double, val energyKwh: Double, val monthlyNet: Double
)

object MiningProfitMath {
    fun estimateDaily(
        grossRevenue: Double, powerWatts: Double, electricityRate: Double,
        poolFeePercent: Double, otherDailyCosts: Double, hours: Double = 24.0
    ): MiningDailyProfit? {
        val values = listOf(grossRevenue, powerWatts, electricityRate, poolFeePercent, otherDailyCosts, hours)
        if (values.any { !it.isFinite() || it < 0.0 } || poolFeePercent > 100.0 || hours > 24.0) return null
        val energy = powerWatts / 1000.0 * hours
        val electricity = energy * electricityRate
        val fee = grossRevenue * poolFeePercent / 100.0
        val net = grossRevenue - electricity - fee - otherDailyCosts
        val monthly = net * 30.0
        if (listOf(energy, electricity, fee, net, monthly).any { !it.isFinite() }) return null
        return MiningDailyProfit(grossRevenue, electricity, fee, otherDailyCosts, net, energy, monthly)
    }

    fun isFreshQuote(fetchedAtMs: Long, nowMs: Long): Boolean =
        fetchedAtMs > 0 && nowMs >= fetchedAtMs && nowMs - fetchedAtMs <= 120_000L

    fun mayApplyAccountResult(accountAtRequest: String?, currentAccount: String?, requestGeneration: Long = 0, currentGeneration: Long = 0): Boolean =
        accountAtRequest == currentAccount && requestGeneration == currentGeneration

    fun niceHashDailyBtc(rateBtcGhDay: Double, hashrate: Double, unit: String): Double? {
        val factor = mapOf("H/s" to 1.0, "kH/s" to 1e3, "MH/s" to 1e6, "GH/s" to 1e9, "TH/s" to 1e12,
            "Sol/s" to 1.0, "kSol/s" to 1e3, "MSol/s" to 1e6)[unit] ?: return null
        if (!rateBtcGhDay.isFinite() || rateBtcGhDay < 0.0 || !hashrate.isFinite() || hashrate <= 0.0) return null
        return (rateBtcGhDay * hashrate * factor * 1e-9).takeIf { it.isFinite() }
    }

    // Canonical scenario amounts are USD. FX is CAD per USD and affects display only.
    fun displayAmount(usd: Double, currency: String, cadPerUsd: Double): Double? {
        if (!usd.isFinite() || !cadPerUsd.isFinite() || cadPerUsd <= 0.0) return null
        val converted = when (currency) { "USD" -> usd; "CAD" -> usd * cadPerUsd; else -> return null }
        return converted.takeIf { it.isFinite() }
    }

    fun payoutDays(thresholdCoins: Double, balanceCoins: Double, dailyCoins: Double): Double? {
        if (listOf(thresholdCoins, balanceCoins, dailyCoins).any { !it.isFinite() || it < 0.0 } || thresholdCoins == 0.0) return null
        if (balanceCoins >= thresholdCoins) return 0.0
        if (dailyCoins == 0.0) return null
        return ((thresholdCoins - balanceCoins) / dailyCoins).takeIf { it.isFinite() }
    }

    // A loss-making or zero baseline has no meaningful percentage improvement.
    fun improvementPercent(baseline: Double, alternative: Double): Double? {
        if (!baseline.isFinite() || !alternative.isFinite() || baseline <= 0.0) return null
        return ((alternative - baseline) / baseline * 100.0).takeIf { it.isFinite() }
    }

    fun reachesImprovement(baseline: Double, alternative: Double, thresholdPercent: Double): Boolean {
        if (!thresholdPercent.isFinite() || thresholdPercent < 0.0 || alternative <= 0.0 || alternative <= baseline) return false
        return improvementPercent(baseline, alternative)?.let { it >= thresholdPercent } ?: false
    }
}
