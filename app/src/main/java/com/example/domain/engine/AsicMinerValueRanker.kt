package com.example.domain.engine

import com.example.data.remote.MiningPayoutMoverRow
import java.util.Locale

data class AsicMachineSpec(
    val id: String,
    val model: String,
    val brand: String,
    val releaseYear: String,
    val algorithm: String,
    val algoDisplay: String,
    val coinSymbol: String,
    val hashrateValue: Double,
    val hashrateUnit: String,
    val watts: Int,
    val noiseDb: Int,
    val cooling: String // Air, Hydro, Silent
) {
    val hashrateLabel: String
        get() {
            val fmt = if (hashrateValue >= 100.0 || hashrateValue % 1.0 == 0.0) {
                "%.0f".format(Locale.US, hashrateValue)
            } else {
                "%.2f".format(Locale.US, hashrateValue)
            }
            return "$fmt $hashrateUnit"
        }

    val efficiencyLabel: String
        get() {
            if (hashrateValue <= 0.0) return "—"
            val perUnit = watts.toDouble() / hashrateValue
            val shortUnit = hashrateUnit.replace("/s", "")
            return if (perUnit >= 100.0) {
                "${"%.0f".format(Locale.US, perUnit)} J/$shortUnit"
            } else {
                "${"%.1f".format(Locale.US, perUnit)} J/$shortUnit"
            }
        }
}

data class RankedAsicMachineRow(
    val spec: AsicMachineSpec,
    val bestPoolName: String,
    val bestPoolUrl: String,
    val dailyGrossUsd: Double,
    val dailyNetBeforePowerUsd: Double,
    val dailyPowerCostUsd: Double,
    val dailyNetProfitUsd: Double,
    val change24hPct: Double,
    val efficiencyScore: Double
)

/**
 * Live ASICMinerValue-style profitability ranker powered by real-time NiceHash & ViaBTC
 * algorithm payout quotes (scaled strictly from each machine's rated hashrate and power draw).
 */
object AsicMinerValueRanker {

    val CATALOG: List<AsicMachineSpec> = listOf(
        // SHA-256 (Bitcoin)
        AsicMachineSpec("s21e-xp-hyd-3u", "Antminer S21e XP Hyd 3U", "Bitmain", "2025", "SHA256", "SHA-256", "BTC", 860.0, "TH/s", 11180, 50, "Hydro"),
        AsicMachineSpec("s21-xp-hyd", "Antminer S21 XP Hyd", "Bitmain", "2024", "SHA256", "SHA-256", "BTC", 473.0, "TH/s", 5676, 50, "Hydro"),
        AsicMachineSpec("m63s-plus", "WhatsMiner M63S+", "MicroBT", "2024", "SHA256", "SHA-256", "BTC", 424.0, "TH/s", 7208, 50, "Hydro"),
        AsicMachineSpec("s21-xp", "Antminer S21 XP", "Bitmain", "2024", "SHA256", "SHA-256", "BTC", 270.0, "TH/s", 3645, 76, "Air"),
        AsicMachineSpec("s21-pro", "Antminer S21 Pro", "Bitmain", "2024", "SHA256", "SHA-256", "BTC", 234.0, "TH/s", 3510, 76, "Air"),
        AsicMachineSpec("m60s-plus", "WhatsMiner M60S+", "MicroBT", "2024", "SHA256", "SHA-256", "BTC", 210.0, "TH/s", 3570, 75, "Air"),
        AsicMachineSpec("avalon-a1566", "Avalon A1566", "Canaan", "2024", "SHA256", "SHA-256", "BTC", 185.0, "TH/s", 3420, 75, "Air"),
        AsicMachineSpec("s19k-pro", "Antminer S19k Pro", "Bitmain", "2023", "SHA256", "SHA-256", "BTC", 120.0, "TH/s", 2760, 75, "Air"),
        AsicMachineSpec("avalon-q", "Avalon Q Home", "Canaan", "2025", "SHA256", "SHA-256", "BTC", 90.0, "TH/s", 1674, 45, "Silent"),

        // Scrypt (Litecoin + Dogecoin)
        AsicMachineSpec("volcminer-d1-hyd", "VolcMiner D1 Hydro", "VolcMiner", "2025", "SCRYPT", "Scrypt", "LTC", 30.4, "GH/s", 7600, 50, "Hydro"),
        AsicMachineSpec("elphapex-dg-hyd1", "ElphaPex DG Hydro 1", "ElphaPex", "2024", "SCRYPT", "Scrypt", "LTC", 20.0, "GH/s", 6200, 50, "Hydro"),
        AsicMachineSpec("antminer-l9-17", "Antminer L9 (17Gh)", "Bitmain", "2024", "SCRYPT", "Scrypt", "LTC", 17.0, "GH/s", 3570, 75, "Air"),
        AsicMachineSpec("elphapex-dg1-plus", "ElphaPex DG1+", "ElphaPex", "2024", "SCRYPT", "Scrypt", "LTC", 14.4, "GH/s", 3950, 75, "Air"),
        AsicMachineSpec("antminer-l7", "Antminer L7 (9.5Gh)", "Bitmain", "2021", "SCRYPT", "Scrypt", "LTC", 9.5, "GH/s", 3425, 75, "Air"),
        AsicMachineSpec("goldshell-dg-max", "Goldshell DG Max", "Goldshell", "2024", "SCRYPT", "Scrypt", "LTC", 6.5, "GH/s", 3400, 75, "Air"),
        AsicMachineSpec("elphapex-dg-home1", "ElphaPex DG Home 1", "ElphaPex", "2024", "SCRYPT", "Scrypt", "LTC", 2.1, "GH/s", 630, 45, "Silent"),

        // Equihash (Zcash)
        AsicMachineSpec("antminer-z15-pro", "Antminer Z15 Pro", "Bitmain", "2023", "EQUIHASH", "Equihash", "ZEC", 840.0, "kSol/s", 2780, 75, "Air"),
        AsicMachineSpec("antminer-z15", "Antminer Z15", "Bitmain", "2020", "EQUIHASH", "Equihash", "ZEC", 420.0, "kSol/s", 1510, 72, "Air"),

        // kHeavyHash (Kaspa)
        AsicMachineSpec("antminer-ks5-pro", "Antminer KS5 Pro", "Bitmain", "2024", "KHEAVYHASH", "kHeavyHash", "KAS", 21.0, "TH/s", 3150, 75, "Air"),
        AsicMachineSpec("iceriver-ks5m", "IceRiver KS5M", "IceRiver", "2024", "KHEAVYHASH", "kHeavyHash", "KAS", 15.0, "TH/s", 3400, 75, "Air"),
        AsicMachineSpec("iceriver-ks5l", "IceRiver KS5L", "IceRiver", "2024", "KHEAVYHASH", "kHeavyHash", "KAS", 12.0, "TH/s", 3400, 75, "Air"),
        AsicMachineSpec("goldshell-ka-box-pro", "Goldshell KA Box Pro", "Goldshell", "2024", "KHEAVYHASH", "kHeavyHash", "KAS", 1.6, "TH/s", 600, 35, "Silent"),

        // Blake3 (Alephium), Etchash (ETC), Eaglesong (CKB), X11 (DASH)
        AsicMachineSpec("antminer-al1-pro", "Antminer AL1 Pro", "Bitmain", "2024", "BLAKE3", "Blake3", "ALPH", 16.6, "TH/s", 3730, 75, "Air"),
        AsicMachineSpec("iceriver-al3", "IceRiver AL3", "IceRiver", "2024", "BLAKE3", "Blake3", "ALPH", 15.0, "TH/s", 3500, 75, "Air"),
        AsicMachineSpec("antminer-e9-pro", "Antminer E9 Pro", "Bitmain", "2023", "ETCHASH", "Etchash", "ETC", 3.68, "GH/s", 2200, 75, "Air"),
        AsicMachineSpec("jasminer-x16-q", "Jasminer X16-Q", "Jasminer", "2023", "ETCHASH", "Etchash", "ETC", 1.95, "GH/s", 620, 40, "Silent"),
        AsicMachineSpec("antminer-k7", "Antminer K7", "Bitmain", "2023", "EAGLESONG", "Eaglesong", "CKB", 63.5, "TH/s", 3080, 75, "Air"),
        AsicMachineSpec("antminer-d9", "Antminer D9", "Bitmain", "2023", "X11", "X11", "DASH", 1.77, "TH/s", 2839, 75, "Air")
    )

    /**
     * Scales live algorithm+pool payout quotes from [DailyPayoutMoversClient] onto every
     * machine in [CATALOG] using exact native hashrate ratios and the user's [kwhUsd] power rate.
     */
    fun rankMachines(
        moverRows: List<MiningPayoutMoverRow>,
        kwhUsd: Double
    ): List<RankedAsicMachineRow> {
        if (moverRows.isEmpty()) return emptyList()

        // Group live quotes by normalized algorithm family
        val rowsByAlgo = moverRows.groupBy { canonicalAlgo(it.algorithm) }

        return CATALOG.mapNotNull { spec ->
            val family = canonicalAlgo(spec.algorithm)
            val candidates = rowsByAlgo[family].orEmpty()
                .filter { it.dailyNetAfterFeeUsd > 0.0 }
            if (candidates.isEmpty()) return@mapNotNull null

            val machineNative = PoolProfitCompareEngine.hashrateToNativeUnits(
                spec.hashrateValue,
                spec.hashrateUnit
            )
            if (machineNative <= 0.0) return@mapNotNull null

            // Compute scaled payout on each live pool candidate and pick the highest-paying venue
            var bestRow: MiningPayoutMoverRow? = null
            var bestGrossUsd = 0.0
            var bestNetBeforePowerUsd = -1.0

            candidates.forEach { quote ->
                val benchNative = benchmarkNativeForRow(quote)
                if (benchNative <= 0.0) return@forEach
                val ratio = machineNative / benchNative
                val scaledNet = quote.dailyNetAfterFeeUsd * ratio
                val scaledGross = quote.dailyGrossUsd * ratio
                if (scaledNet.isFinite() && scaledNet > bestNetBeforePowerUsd) {
                    bestNetBeforePowerUsd = scaledNet
                    bestGrossUsd = scaledGross
                    bestRow = quote
                }
            }

            val winner = bestRow ?: return@mapNotNull null
            val powerUsd = PoolProfitCompareEngine.powerCostUsdPerDay(spec.watts, kwhUsd)
            val netProfitUsd = bestNetBeforePowerUsd - powerUsd
            val effScore = if (spec.watts > 0) bestNetBeforePowerUsd / (spec.watts / 1000.0) else 0.0

            RankedAsicMachineRow(
                spec = spec,
                bestPoolName = winner.poolName,
                bestPoolUrl = winner.poolUrl,
                dailyGrossUsd = bestGrossUsd,
                dailyNetBeforePowerUsd = bestNetBeforePowerUsd,
                dailyPowerCostUsd = powerUsd,
                dailyNetProfitUsd = netProfitUsd,
                change24hPct = winner.change24hPct,
                efficiencyScore = effScore
            )
        }.sortedByDescending { it.dailyNetProfitUsd }
    }

    private fun canonicalAlgo(algo: String): String {
        val up = algo.trim().uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "")
        return when {
            up.startsWith("SHA256") -> "SHA256"
            up.contains("SCRYPT") -> "SCRYPT"
            up.contains("EQUIHASH") -> "EQUIHASH"
            up.contains("KHEAVY") -> "KHEAVYHASH"
            up.contains("ETCHASH") || up.contains("DAGGER") -> "ETCHASH"
            up.contains("BLAKE3") -> "BLAKE3"
            up.contains("EAGLESONG") -> "EAGLESONG"
            up.contains("X11") -> "X11"
            up.contains("KAWPOW") -> "KAWPOW"
            up.contains("RANDOMX") -> "RANDOMX"
            else -> up
        }
    }

    private fun benchmarkNativeForRow(row: MiningPayoutMoverRow): Double {
        // Parse the leading "<value> <unit>" prefix from row.benchmarkLabel (e.g. "200 TH/s · S21")
        val prefix = row.benchmarkLabel.substringBefore("·").trim()
        val parts = prefix.split(Regex("\\s+"))
        val v = parts.getOrNull(0)?.toDoubleOrNull() ?: return 0.0
        val u = parts.getOrNull(1) ?: return 0.0
        return PoolProfitCompareEngine.hashrateToNativeUnits(v, u)
    }
}
