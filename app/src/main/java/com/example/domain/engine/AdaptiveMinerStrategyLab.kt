package com.example.domain.engine

import kotlin.math.abs
import kotlin.math.max

/**
 * Advisory-only Adaptive Miner strategy lab.
 * Compares owned hardware net economics vs NiceHash rental / EasyMining estimates.
 * Never places orders, switches pools, or withdraws funds.
 */
enum class AdaptiveMinerStrategyKind {
    RUN_OWNED_HARDWARE,
    RENT_HASHPOWER,
    EASYMINING_PACKAGE,
    HYBRID_ADVISORY
}

data class PhysicalMinerInputs(
    val profileId: String,
    val name: String,
    val algorithm: String,
    val hashrate: Double,
    val hashrateUnit: String,
    val powerWatts: Double,
    val grossRevenueUsdPerDay: Double,
    val poolFeePercent: Double = 2.0,
    val otherDailyCostsUsd: Double = 0.0
)

data class RentalMinerInputs(
    val label: String,
    val algorithm: String,
    val units: Double,
    val unitLabel: String,
    val marketPriceBtcPerUnitDay: Double,
    val poolRevenueBtcPerUnitDay: Double,
    val durationHours: Double = 24.0,
    val isEasyMining: Boolean = false
)

data class StrategySideResult(
    val kind: AdaptiveMinerStrategyKind,
    val title: String,
    val dailyNetUsd: Double,
    val dailyGrossUsd: Double,
    val dailyCostUsd: Double,
    val edgePct: Double,
    val provenance: ProvenancedValue,
    val notes: String
)

data class AdaptiveMinerStrategyPlan(
    val ranked: List<StrategySideResult>,
    val recommended: StrategySideResult?,
    val physicalVsRentalDeltaUsd: Double,
    val advisoryOnly: Boolean = true,
    val livePurchasesEnabled: Boolean = false,
    val disclaimer: String = DISCLAIMER
) {
    companion object {
        const val DISCLAIMER =
            "Advisory estimates only. Adaptive Miner authorizes checkout via official NiceHash links " +
                "after quote + spend-cap checks — LG never calls NiceHash private order, pool-switch, or withdrawal APIs."
    }
}

object AdaptiveMinerStrategyLab {
    const val BUYER_FEE_RATE = NiceHashProfitLabEngine.BUYER_FEE_RATE
    const val ORDER_CREATE_FEE_BTC = NiceHashProfitLabEngine.ORDER_CREATE_FEE_BTC

    fun comparePhysicalVsRental(
        physical: PhysicalMinerInputs,
        rental: RentalMinerInputs,
        btcUsd: Double,
        touWindows: List<TouWindow> = ElectricityTouSchedule.DEFAULT_WEEKDAY,
        nowMs: Long = System.currentTimeMillis(),
        quoteFetchedAtMs: Long = nowMs
    ): AdaptiveMinerStrategyPlan {
        val safeBtc = btcUsd.takeIf { it.isFinite() && it > 1_000.0 } ?: 95_000.0
        val physicalSide = scorePhysical(physical, touWindows, nowMs)
        val rentalSide = scoreRental(rental, safeBtc, nowMs, quoteFetchedAtMs)
        val ranked = listOfNotNull(physicalSide, rentalSide).sortedByDescending { it.dailyNetUsd }
        val delta = (physicalSide?.dailyNetUsd ?: 0.0) - (rentalSide?.dailyNetUsd ?: 0.0)
        val hybrid = if (physicalSide != null && rentalSide != null) {
            StrategySideResult(
                kind = AdaptiveMinerStrategyKind.HYBRID_ADVISORY,
                title = "Hybrid advisory",
                dailyNetUsd = max(physicalSide.dailyNetUsd, rentalSide.dailyNetUsd),
                dailyGrossUsd = max(physicalSide.dailyGrossUsd, rentalSide.dailyGrossUsd),
                dailyCostUsd = if (physicalSide.dailyNetUsd >= rentalSide.dailyNetUsd) {
                    physicalSide.dailyCostUsd
                } else {
                    rentalSide.dailyCostUsd
                },
                edgePct = if (abs(delta) < 0.01) 0.0 else (delta / max(abs(rentalSide.dailyNetUsd), 0.01)) * 100.0,
                provenance = ProvenancedValue.estimate(nowMs, "Advisory blend — not an executable order"),
                notes = if (physicalSide.dailyNetUsd >= rentalSide.dailyNetUsd) {
                    "Prefer owned hardware on this TOU schedule; rent only for burst capacity."
                } else {
                    "Rental / EasyMining estimate beats owned hardware today — still advisory only."
                }
            )
        } else null

        val all = (ranked + listOfNotNull(hybrid)).sortedByDescending { it.dailyNetUsd }
        return AdaptiveMinerStrategyPlan(
            ranked = all,
            recommended = all.firstOrNull(),
            physicalVsRentalDeltaUsd = delta,
            advisoryOnly = true,
            livePurchasesEnabled = MiningOrderQuoteService.LIVE_PURCHASES_ENABLED
        )
    }

    fun scorePhysical(
        physical: PhysicalMinerInputs,
        touWindows: List<TouWindow>,
        nowMs: Long
    ): StrategySideResult? {
        val profit = ElectricityTouSchedule.applyToMiningProfit(
            grossRevenueUsd = physical.grossRevenueUsdPerDay,
            powerWatts = physical.powerWatts,
            poolFeePercent = physical.poolFeePercent,
            otherDailyCostsUsd = physical.otherDailyCostsUsd,
            windows = touWindows
        ) ?: return null
        val cost = profit.electricity + profit.poolFee + profit.otherCosts
        val edge = if (cost > 0.0) ((profit.net / cost) * 100.0) else 0.0
        return StrategySideResult(
            kind = AdaptiveMinerStrategyKind.RUN_OWNED_HARDWARE,
            title = physical.name,
            dailyNetUsd = profit.net,
            dailyGrossUsd = profit.gross,
            dailyCostUsd = cost,
            edgePct = edge,
            provenance = ProvenancedValue.estimate(nowMs, "Owned hardware + TOU electricity estimate"),
            notes = "${physical.algorithm} · ${physical.hashrate} ${physical.hashrateUnit} · ${physical.powerWatts.toInt()}W"
        )
    }

    fun scoreRental(
        rental: RentalMinerInputs,
        btcUsd: Double,
        nowMs: Long,
        quoteFetchedAtMs: Long
    ): StrategySideResult? {
        if (rental.units <= 0.0 || rental.marketPriceBtcPerUnitDay < 0.0) return null
        val hours = rental.durationHours.coerceIn(0.25, 24.0 * 10.0)
        val dayFraction = hours / 24.0
        val spendBtc = rental.marketPriceBtcPerUnitDay * rental.units * dayFraction
        val feeBtc = spendBtc * BUYER_FEE_RATE
        val totalCostBtc = spendBtc + feeBtc + ORDER_CREATE_FEE_BTC
        val revenueBtc = rental.poolRevenueBtcPerUnitDay * rental.units * dayFraction
        val netBtc = revenueBtc - totalCostBtc
        val costUsd = totalCostBtc * btcUsd
        val grossUsd = revenueBtc * btcUsd
        val netUsd = netBtc * btcUsd
        val edge = if (rental.marketPriceBtcPerUnitDay > 0.0) {
            ((rental.poolRevenueBtcPerUnitDay - rental.marketPriceBtcPerUnitDay) /
                rental.marketPriceBtcPerUnitDay) * 100.0
        } else 0.0
        val kind = if (rental.isEasyMining) {
            AdaptiveMinerStrategyKind.EASYMINING_PACKAGE
        } else {
            AdaptiveMinerStrategyKind.RENT_HASHPOWER
        }
        val provenance = ProvenancedValue.classify(
            fetchedAtMs = quoteFetchedAtMs,
            nowMs = nowMs,
            isRecordedPayoutOrLiveWorker = false
        )
        return StrategySideResult(
            kind = kind,
            title = rental.label,
            dailyNetUsd = netUsd,
            dailyGrossUsd = grossUsd,
            dailyCostUsd = costUsd,
            edgePct = edge,
            provenance = provenance,
            notes = "${rental.algorithm} · ${rental.units} ${rental.unitLabel} · ${"%.1f".format(hours)}h · fees included"
        )
    }
}
