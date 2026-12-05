package com.example.domain.engine

/**
 * Time-of-use electricity schedule for Adaptive Miner fleet / Home Mine economics.
 * Off-peak / mid-peak / on-peak windows feed net estimates; never executes mining actions.
 */
data class TouWindow(
    val name: String,
    val startHourInclusive: Int,
    val endHourExclusive: Int,
    val rateUsdPerKwh: Double
)

data class TouDailyCost(
    val energyKwh: Double,
    val costUsd: Double,
    val blendedRateUsdPerKwh: Double,
    val hoursByWindow: Map<String, Double>
)

object ElectricityTouSchedule {
    /** Ontario-style weekday sample (educational defaults; user-editable in UI). */
    val DEFAULT_WEEKDAY: List<TouWindow> = listOf(
        TouWindow("off_peak", 19, 24, 0.087),
        TouWindow("off_peak_am", 0, 7, 0.087),
        TouWindow("mid_peak", 7, 11, 0.122),
        TouWindow("on_peak", 11, 17, 0.182),
        TouWindow("mid_peak_eve", 17, 19, 0.122)
    )

    val FLAT_010: List<TouWindow> = listOf(
        TouWindow("flat", 0, 24, 0.10)
    )

    fun hoursInWindow(window: TouWindow): Double {
        val start = window.startHourInclusive.coerceIn(0, 24)
        val end = window.endHourExclusive.coerceIn(0, 24)
        return if (end >= start) (end - start).toDouble() else 0.0
    }

    fun estimateDailyCost(
        powerWatts: Double,
        windows: List<TouWindow> = DEFAULT_WEEKDAY,
        hoursOnline: Double = 24.0
    ): TouDailyCost? {
        if (!powerWatts.isFinite() || powerWatts < 0.0) return null
        if (!hoursOnline.isFinite() || hoursOnline <= 0.0 || hoursOnline > 24.0) return null
        if (windows.isEmpty() || windows.any { !it.rateUsdPerKwh.isFinite() || it.rateUsdPerKwh < 0.0 }) return null

        val totalWindowHours = windows.sumOf { hoursInWindow(it) }.takeIf { it > 0.0 } ?: return null
        val scale = hoursOnline / 24.0
        val kw = powerWatts / 1000.0
        var energy = 0.0
        var cost = 0.0
        val byName = linkedMapOf<String, Double>()

        for (window in windows) {
            val hrs = hoursInWindow(window) * scale * (24.0 / totalWindowHours).coerceAtMost(1.0)
            // Prefer absolute hours from window definitions when they sum to 24.
            val effectiveHrs = if (totalWindowHours in 23.5..24.5) {
                hoursInWindow(window) * scale
            } else {
                hrs
            }
            val kwh = kw * effectiveHrs
            energy += kwh
            cost += kwh * window.rateUsdPerKwh
            byName[window.name] = (byName[window.name] ?: 0.0) + effectiveHrs
        }

        if (!energy.isFinite() || !cost.isFinite() || energy <= 0.0) return null
        return TouDailyCost(
            energyKwh = energy,
            costUsd = cost,
            blendedRateUsdPerKwh = cost / energy,
            hoursByWindow = byName
        )
    }

    fun applyToMiningProfit(
        grossRevenueUsd: Double,
        powerWatts: Double,
        poolFeePercent: Double,
        otherDailyCostsUsd: Double,
        windows: List<TouWindow> = DEFAULT_WEEKDAY,
        hoursOnline: Double = 24.0
    ): MiningDailyProfit? {
        val tou = estimateDailyCost(powerWatts, windows, hoursOnline) ?: return null
        if (!grossRevenueUsd.isFinite() || grossRevenueUsd < 0.0) return null
        if (!poolFeePercent.isFinite() || poolFeePercent < 0.0 || poolFeePercent > 100.0) return null
        if (!otherDailyCostsUsd.isFinite() || otherDailyCostsUsd < 0.0) return null
        val fee = grossRevenueUsd * poolFeePercent / 100.0
        val net = grossRevenueUsd - tou.costUsd - fee - otherDailyCostsUsd
        if (!net.isFinite()) return null
        return MiningDailyProfit(
            gross = grossRevenueUsd,
            electricity = tou.costUsd,
            poolFee = fee,
            otherCosts = otherDailyCostsUsd,
            net = net,
            energyKwh = tou.energyKwh,
            monthlyNet = net * 30.0
        )
    }
}
