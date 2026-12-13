package com.example.domain.models

/**
 * Hardware profiles for educational NiceHash vs pool profitability.
 * Specs are public manufacturer ratings — not a claim of live fleet telemetry.
 */
enum class MinerHardwareClass(val label: String) {
    ASIC("ASIC"),
    GPU("GPU"),
    CPU("CPU")
}

data class MinerHardwareProfile(
    val id: String,
    val name: String,
    val brand: String,
    val hardwareClass: MinerHardwareClass,
    val algorithmLabel: String,
    /** NiceHash simplemultialgo algorithm id (e.g. SHA256, EQUIHASH, SCRYPT). */
    val niceHashAlgorithm: String,
    /** ViaBTC public pool-state coin ticker when comparable (BTC, ZEC, LTC, KAS, …). */
    val viaBtcCoin: String?,
    val hashrateValue: Double,
    val hashrateUnit: String,
    val wattage: Int,
    val notes: String = ""
)

data class PoolSideEstimate(
    val venue: String,
    val grossBtcPerDay: Double,
    val feeRate: Double,
    val feeBtcPerDay: Double,
    val netBtcPerDay: Double,
    val powerCostUsdPerDay: Double,
    val netUsdPerDay: Double,
    val netCadPerDay: Double,
    val detail: String
) {
    val available: Boolean get() = grossBtcPerDay.isFinite() && grossBtcPerDay > 0 &&
        netUsdPerDay.isFinite() && netCadPerDay.isFinite()
}

data class PoolProfitCompareResult(
    val profile: MinerHardwareProfile,
    val niceHash: PoolSideEstimate,
    val viaBtc: PoolSideEstimate?,
    val betterVenue: String?,
    val netDeltaUsdPerDay: Double,
    val kwhRateUsd: Double,
    val btcUsd: Double,
    val usdToCad: Double,
    val comparedAtMs: Long
)

data class MiningProfitAlertRule(
    val id: String,
    val profileId: String,
    val venue: String,
    /** Fire when estimated net USD/day falls below this floor. */
    val minNetUsdPerDay: Double,
    val enabled: Boolean = true,
    val lastTriggeredAtMs: Long = 0L,
    val lastTriggeredSummary: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

data class MiningWorkerSnapshot(
    val workerId: String,
    val name: String,
    val algorithm: String,
    val status: String,
    val speedAcceptedLabel: String,
    val profitabilityBtc: Double?,
    val source: String
)
