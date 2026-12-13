package com.example.domain.engine

import com.example.domain.models.MinerHardwareProfile
import com.example.domain.models.MiningProfitAlertRule
import com.example.domain.models.PoolProfitCompareResult
import com.example.domain.models.PoolSideEstimate
import kotlin.math.abs

/**
 * Educational NiceHash marketplace vs ViaBTC pool P&amp;L.
 *
 * NiceHash seller gross (BTC/day) ≈ paying × hashrate_native / 1e8
 * (matches api2 simplemultialgo paying vs ViaBTC SHA-256 unit outputs in live probes).
 *
 * Does not place orders, switch pools, or buy hashpower.
 */
object PoolProfitCompareEngine {

    const val DEFAULT_NICEHASH_MINER_FEE = 0.02
    const val DEFAULT_VIABTC_PPS_PLUS_FEE = 0.04
    const val DEFAULT_KWH_USD = 0.10
    const val DEFAULT_USD_TO_CAD = 1.38

    data class NiceHashPayingQuote(
        val algorithm: String,
        val paying: Double,
        val title: String = algorithm
    )

    data class ViaBtcCoinQuote(
        val coin: String,
        val miningAlgorithm: String,
        val hashUnit: String,
        /** Coin amount earned per 1 hash_unit per day (before pool fee). */
        val unitOutputCoin: Double,
        /** USD earned per 1 hash_unit per day (before pool fee). */
        val unitOutputUsd: Double,
        val coinPriceUsd: Double
    )

    private fun sameAlgorithm(expected: String, reported: String): Boolean {
        val key = reported.trim().uppercase().replace("-", "").replace(" ", "")
        return when (expected.uppercase()) {
            "SHA256" -> key == "SHA256" || key == "SHA256D"
            "EQUIHASH" -> key == "EQUIHASH" || key == "EQUIHASH200,9"
            else -> key.isNotBlank() && key == expected.uppercase()
        }
    }

    fun matchesInputs(result: PoolProfitCompareResult, profileId: String, kwh: Double): Boolean =
        result.profile.id == MinerHardwareCatalog.canonicalId(profileId) && kwh == result.kwhRateUsd

    fun compare(
        profile: MinerHardwareProfile,
        niceHash: NiceHashPayingQuote?,
        viaBtc: ViaBtcCoinQuote?,
        btcUsd: Double,
        kwhRateUsd: Double = DEFAULT_KWH_USD,
        usdToCad: Double = DEFAULT_USD_TO_CAD,
        niceHashFeeRate: Double = DEFAULT_NICEHASH_MINER_FEE,
        viaBtcFeeRate: Double = DEFAULT_VIABTC_PPS_PLUS_FEE,
        nowMs: Long = System.currentTimeMillis()
    ): PoolProfitCompareResult {
        val powerUsd = powerCostUsdPerDay(profile.wattage, kwhRateUsd)
        val safeBtcUsd = btcUsd.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
        val fx = usdToCad.takeIf { it.isFinite() && it > 0.0 } ?: DEFAULT_USD_TO_CAD

        val valid = safeBtcUsd > 0 && kwhRateUsd.isFinite() && kwhRateUsd >= 0 &&
            profile.wattage > 0 && usdToCad in 0.8..2.5
        val nhSide = if (valid && niceHash != null && niceHash.algorithm.equals(profile.niceHashAlgorithm, true) &&
            niceHashFeeRate in 0.0..0.5 && niceHash.paying.isFinite() && niceHash.paying > 0.0) {
            val native = hashrateToNativeUnits(profile.hashrateValue, profile.hashrateUnit)
            val grossBtc = niceHash.paying * native / 1e8
            side(
                venue = "NiceHash",
                grossBtc = grossBtc,
                feeRate = niceHashFeeRate.coerceIn(0.0, 0.5),
                powerUsd = powerUsd,
                btcUsd = safeBtcUsd,
                usdToCad = fx,
                detail = "paying=${niceHash.paying} · ${profile.hashrateValue} ${profile.hashrateUnit} → native $native"
            )
        } else {
            side(
                venue = "NiceHash",
                grossBtc = 0.0,
                feeRate = 0.0,
                powerUsd = powerUsd,
                btcUsd = safeBtcUsd,
                usdToCad = fx,
                detail = "No live paying quote for ${profile.niceHashAlgorithm}"
            )
        }

        val viaSide = if (valid && viaBtc != null && viaBtc.coin.equals(profile.viaBtcCoin, true) &&
            sameAlgorithm(profile.niceHashAlgorithm, viaBtc.miningAlgorithm) &&
            viaBtcFeeRate in 0.0..0.5 && viaBtc.unitOutputUsd.isFinite() && viaBtc.unitOutputUsd > 0) {
            val units = hashrateInPoolUnit(profile.hashrateValue, profile.hashrateUnit, viaBtc.hashUnit)
            val grossUsd = viaBtc.unitOutputUsd * units
            val grossBtc = if (safeBtcUsd > 0.0) grossUsd / safeBtcUsd else 0.0
            side(
                venue = "ViaBTC",
                grossBtc = grossBtc,
                feeRate = viaBtcFeeRate.coerceIn(0.0, 0.5),
                powerUsd = powerUsd,
                btcUsd = safeBtcUsd,
                usdToCad = fx,
                detail = "${viaBtc.coin} ${viaBtc.unitOutputUsd}/ ${viaBtc.hashUnit}/day × $units (PPS+ fee applied)"
            )
        } else {
            null
        }

        val comparable = nhSide.available && viaSide?.available == true
        val better = when {
            !comparable -> null
            nhSide.netUsdPerDay > viaSide.netUsdPerDay -> "NiceHash"
            viaSide.netUsdPerDay > nhSide.netUsdPerDay -> "ViaBTC"
            else -> null
        }
        val delta = when {
            !comparable -> 0.0
            else -> abs(nhSide.netUsdPerDay - viaSide.netUsdPerDay)
        }

        return PoolProfitCompareResult(
            profile = profile,
            niceHash = nhSide,
            viaBtc = viaSide?.takeIf { it.available },
            betterVenue = better,
            netDeltaUsdPerDay = delta,
            kwhRateUsd = kwhRateUsd,
            btcUsd = safeBtcUsd,
            usdToCad = fx,
            comparedAtMs = nowMs
        )
    }

    fun evaluateAlert(
        rule: MiningProfitAlertRule,
        compare: PoolProfitCompareResult,
        nowMs: Long = System.currentTimeMillis(),
        cooldownMs: Long = 30L * 60L * 1000L
    ): Pair<Boolean, String> {
        if (!rule.enabled) return false to ""
        if (MinerHardwareCatalog.canonicalId(rule.profileId) != compare.profile.id) return false to ""
        if (!MiningProfitMath.isFreshQuote(compare.comparedAtMs, nowMs)) return false to ""
        if (!rule.minNetUsdPerDay.isFinite()) return false to ""
        val nh = compare.niceHash.takeIf { it.available }?.netUsdPerDay
        val net = when (rule.venue.uppercase()) {
            "VIABTC" -> compare.viaBtc?.netUsdPerDay
            "BEST" -> if (nh != null && compare.viaBtc != null) maxOf(nh, compare.viaBtc.netUsdPerDay) else null
            "NICEHASH" -> nh
            else -> null
        } ?: return false to ""
        if (net >= rule.minNetUsdPerDay) return false to ""
        if (rule.lastTriggeredAtMs > 0L && nowMs - rule.lastTriggeredAtMs < cooldownMs) {
            return false to ""
        }
        val summary =
            "${compare.profile.name} ${rule.venue} net \$${FormatUsd.format(net)}/d below floor \$${FormatUsd.format(rule.minNetUsdPerDay)}"
        return true to summary
    }

    fun powerCostUsdPerDay(wattage: Int, kwhRateUsd: Double): Double {
        val rate = kwhRateUsd.takeIf { it.isFinite() && it >= 0.0 } ?: DEFAULT_KWH_USD
        return (wattage.coerceAtLeast(0) / 1000.0) * 24.0 * rate
    }

    /**
     * Convert display hashrate to NiceHash native units (H/s or Sol/s).
     * kSol/s → Sol/s × 1000.
     */
    fun hashrateToNativeUnits(value: Double, unit: String): Double {
        val v = value.takeIf { it.isFinite() && it > 0.0 } ?: return 0.0
        return when (normalizeUnit(unit)) {
            "H" -> v
            "KH" -> v * 1e3
            "MH" -> v * 1e6
            "GH" -> v * 1e9
            "TH" -> v * 1e12
            "PH" -> v * 1e15
            "SOL" -> v
            "KSOL" -> v * 1e3
            "MSOL" -> v * 1e6
            else -> 0.0
        }
    }

    fun hashrateInPoolUnit(value: Double, deviceUnit: String, poolUnit: String): Double {
        if (normalizeUnit(deviceUnit).endsWith("SOL") != normalizeUnit(poolUnit).endsWith("SOL")) return 0.0
        val native = hashrateToNativeUnits(value, deviceUnit)
        if (native <= 0.0) return 0.0
        return when (normalizeUnit(poolUnit)) {
            "H" -> native
            "KH" -> native / 1e3
            "MH" -> native / 1e6
            "GH" -> native / 1e9
            "TH" -> native / 1e12
            "PH" -> native / 1e15
            "SOL" -> native
            "KSOL" -> native / 1e3
            "MSOL" -> native / 1e6
            else -> 0.0
        }
    }

    private fun side(
        venue: String,
        grossBtc: Double,
        feeRate: Double,
        powerUsd: Double,
        btcUsd: Double,
        usdToCad: Double,
        detail: String
    ): PoolSideEstimate {
        val safeGross = grossBtc.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
        val fee = safeGross * feeRate
        val netBtc = safeGross - fee
        val netUsd = netBtc * btcUsd - powerUsd
        return PoolSideEstimate(
            venue = venue,
            grossBtcPerDay = safeGross,
            feeRate = feeRate,
            feeBtcPerDay = fee,
            netBtcPerDay = netBtc,
            powerCostUsdPerDay = powerUsd,
            netUsdPerDay = netUsd,
            netCadPerDay = netUsd * usdToCad,
            detail = detail
        )
    }

    private fun normalizeUnit(unit: String): String =
        unit.trim().uppercase()
            .replace(" ", "")
            .let { if (it.endsWith("/S")) it.dropLast(2) else it.removeSuffix("PERSECOND") }

    private object FormatUsd {
        fun format(v: Double): String = "%.2f".format(v)
    }
}
