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
    val cooling: String, // Air, Hydro, Immersion, Silent
    val estHardwareUsd: Double = 0.0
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
    val efficiencyScore: Double,
    val breakEvenKwhUsd: Double,
    val paybackDays: Int?, // null when unprofitable or no hardware price
    val annualRoiPct: Double?
)

/**
 * Live ASICMinerValue-style profitability ranker powered by real-time NiceHash & ViaBTC
 * algorithm payout quotes (scaled strictly from each machine's rated hashrate and power draw),
 * now covering 46 flagship ASIC miners with live ROI payback days & break-even $/kWh.
 */
object AsicMinerValueRanker {

    val CATALOG: List<AsicMachineSpec> = listOf(
        // SHA-256 (Bitcoin) — 16 models
        AsicMachineSpec("s21e-xp-hyd-3u", "Antminer S21e XP Hyd 3U", "Bitmain", "2025", "SHA256", "SHA-256", "BTC", 860.0, "TH/s", 11180, 50, "Hydro", 16900.0),
        AsicMachineSpec("s21-xp-hyd", "Antminer S21 XP Hyd", "Bitmain", "2024", "SHA256", "SHA-256", "BTC", 473.0, "TH/s", 5676, 50, "Hydro", 9800.0),
        AsicMachineSpec("m63s-plus", "WhatsMiner M63S+", "MicroBT", "2024", "SHA256", "SHA-256", "BTC", 424.0, "TH/s", 7208, 50, "Hydro", 8200.0),
        AsicMachineSpec("s21-plus-hyd", "Antminer S21+ Hyd", "Bitmain", "2025", "SHA256", "SHA-256", "BTC", 358.0, "TH/s", 5370, 50, "Hydro", 6500.0),
        AsicMachineSpec("m66s-plus", "WhatsMiner M66S+", "MicroBT", "2024", "SHA256", "SHA-256", "BTC", 318.0, "TH/s", 5406, 45, "Immersion", 6400.0),
        AsicMachineSpec("s21-xp", "Antminer S21 XP", "Bitmain", "2024", "SHA256", "SHA-256", "BTC", 270.0, "TH/s", 3645, 76, "Air", 5900.0),
        AsicMachineSpec("s21-pro", "Antminer S21 Pro", "Bitmain", "2024", "SHA256", "SHA-256", "BTC", 234.0, "TH/s", 3510, 76, "Air", 4350.0),
        AsicMachineSpec("avalon-a15pro-218", "Avalon A15Pro-218T", "Canaan", "2025", "SHA256", "SHA-256", "BTC", 218.0, "TH/s", 3662, 75, "Air", 3900.0),
        AsicMachineSpec("s21-plus-216", "Antminer S21+", "Bitmain", "2025", "SHA256", "SHA-256", "BTC", 216.0, "TH/s", 3564, 76, "Air", 3650.0),
        AsicMachineSpec("m60s-plus", "WhatsMiner M60S+", "MicroBT", "2024", "SHA256", "SHA-256", "BTC", 210.0, "TH/s", 3570, 75, "Air", 3700.0),
        AsicMachineSpec("s21-200", "Antminer S21 (200T)", "Bitmain", "2024", "SHA256", "SHA-256", "BTC", 200.0, "TH/s", 3500, 75, "Air", 3150.0),
        AsicMachineSpec("m61s", "WhatsMiner M61S", "MicroBT", "2024", "SHA256", "SHA-256", "BTC", 200.0, "TH/s", 3400, 75, "Air", 3200.0),
        AsicMachineSpec("antminer-t21", "Antminer T21 (190T)", "Bitmain", "2024", "SHA256", "SHA-256", "BTC", 190.0, "TH/s", 3610, 76, "Air", 2450.0),
        AsicMachineSpec("avalon-a1566", "Avalon A1566", "Canaan", "2024", "SHA256", "SHA-256", "BTC", 185.0, "TH/s", 3420, 75, "Air", 2550.0),
        AsicMachineSpec("s19k-pro", "Antminer S19k Pro", "Bitmain", "2023", "SHA256", "SHA-256", "BTC", 120.0, "TH/s", 2760, 75, "Air", 1150.0),
        AsicMachineSpec("avalon-q", "Avalon Q Home", "Canaan", "2025", "SHA256", "SHA-256", "BTC", 90.0, "TH/s", 1674, 45, "Silent", 1590.0),

        // Scrypt (Litecoin + Dogecoin merged) — 12 models
        AsicMachineSpec("volcminer-d1-hyd", "VolcMiner D1 Hydro", "VolcMiner", "2025", "SCRYPT", "Scrypt", "LTC", 30.4, "GH/s", 7600, 50, "Hydro", 12800.0),
        AsicMachineSpec("elphapex-dg-hyd1", "ElphaPex DG Hydro 1", "ElphaPex", "2024", "SCRYPT", "Scrypt", "LTC", 20.0, "GH/s", 6200, 50, "Hydro", 8900.0),
        AsicMachineSpec("volcminer-d1-air", "VolcMiner D1 (17Gh)", "VolcMiner", "2024", "SCRYPT", "Scrypt", "LTC", 17.0, "GH/s", 3900, 75, "Air", 6900.0),
        AsicMachineSpec("antminer-l9-17", "Antminer L9 (17Gh)", "Bitmain", "2024", "SCRYPT", "Scrypt", "LTC", 17.0, "GH/s", 3570, 75, "Air", 7400.0),
        AsicMachineSpec("antminer-l9-16", "Antminer L9 (16Gh)", "Bitmain", "2024", "SCRYPT", "Scrypt", "LTC", 16.0, "GH/s", 3360, 75, "Air", 6850.0),
        AsicMachineSpec("elphapex-dg1-plus", "ElphaPex DG1+", "ElphaPex", "2024", "SCRYPT", "Scrypt", "LTC", 14.4, "GH/s", 3950, 75, "Air", 5800.0),
        AsicMachineSpec("antminer-l7", "Antminer L7 (9.5Gh)", "Bitmain", "2021", "SCRYPT", "Scrypt", "LTC", 9.5, "GH/s", 3425, 75, "Air", 3100.0),
        AsicMachineSpec("goldshell-dg-max", "Goldshell DG Max", "Goldshell", "2024", "SCRYPT", "Scrypt", "LTC", 6.5, "GH/s", 3400, 75, "Air", 2250.0),
        AsicMachineSpec("fluminer-l1", "Fluminer L1 Home", "Fluminer", "2025", "SCRYPT", "Scrypt", "LTC", 5.3, "GH/s", 1200, 40, "Silent", 2650.0),
        AsicMachineSpec("volcminer-d1-mini", "VolcMiner D1 Mini Pre", "VolcMiner", "2025", "SCRYPT", "Scrypt", "LTC", 2.2, "GH/s", 500, 42, "Silent", 1350.0),
        AsicMachineSpec("elphapex-dg-home1", "ElphaPex DG Home 1", "ElphaPex", "2024", "SCRYPT", "Scrypt", "LTC", 2.1, "GH/s", 630, 45, "Silent", 1290.0),
        AsicMachineSpec("goldshell-mini-doge3", "Goldshell Mini-DOGE III+", "Goldshell", "2024", "SCRYPT", "Scrypt", "LTC", 0.81, "GH/s", 500, 35, "Silent", 580.0),

        // Equihash (Zcash) — 2 models
        AsicMachineSpec("antminer-z15-pro", "Antminer Z15 Pro", "Bitmain", "2023", "EQUIHASH", "Equihash", "ZEC", 840.0, "kSol/s", 2780, 75, "Air", 2400.0),
        AsicMachineSpec("antminer-z15", "Antminer Z15", "Bitmain", "2020", "EQUIHASH", "Equihash", "ZEC", 420.0, "kSol/s", 1510, 72, "Air", 980.0),

        // kHeavyHash (Kaspa) — 7 models
        AsicMachineSpec("iceriver-ks7", "IceRiver KS7 (30Th)", "IceRiver", "2025", "KHEAVYHASH", "kHeavyHash", "KAS", 30.0, "TH/s", 3500, 75, "Air", 5900.0),
        AsicMachineSpec("antminer-ks5-pro", "Antminer KS5 Pro", "Bitmain", "2024", "KHEAVYHASH", "kHeavyHash", "KAS", 21.0, "TH/s", 3150, 75, "Air", 3400.0),
        AsicMachineSpec("iceriver-ks5m", "IceRiver KS5M", "IceRiver", "2024", "KHEAVYHASH", "kHeavyHash", "KAS", 15.0, "TH/s", 3400, 75, "Air", 2200.0),
        AsicMachineSpec("iceriver-ks5l", "IceRiver KS5L", "IceRiver", "2024", "KHEAVYHASH", "kHeavyHash", "KAS", 12.0, "TH/s", 3400, 75, "Air", 1650.0),
        AsicMachineSpec("iceriver-ks3m", "IceRiver KS3M", "IceRiver", "2023", "KHEAVYHASH", "kHeavyHash", "KAS", 6.0, "TH/s", 3400, 75, "Air", 950.0),
        AsicMachineSpec("goldshell-ka-box-pro", "Goldshell KA Box Pro", "Goldshell", "2024", "KHEAVYHASH", "kHeavyHash", "KAS", 1.6, "TH/s", 600, 35, "Silent", 420.0),
        AsicMachineSpec("iceriver-ks0-ultra", "IceRiver KS0 Ultra", "IceRiver", "2024", "KHEAVYHASH", "kHeavyHash", "KAS", 0.4, "TH/s", 100, 25, "Silent", 160.0),

        // Blake3 (Alephium), Etchash (ETC), Eaglesong (CKB), Kadena (KDA), X11 (DASH) — 9 models
        AsicMachineSpec("antminer-al1-pro", "Antminer AL1 Pro", "Bitmain", "2024", "BLAKE3", "Blake3", "ALPH", 16.6, "TH/s", 3730, 75, "Air", 4200.0),
        AsicMachineSpec("iceriver-al3", "IceRiver AL3", "IceRiver", "2024", "BLAKE3", "Blake3", "ALPH", 15.0, "TH/s", 3500, 75, "Air", 3600.0),
        AsicMachineSpec("goldshell-al-box2", "Goldshell AL Box II+", "Goldshell", "2024", "BLAKE3", "Blake3", "ALPH", 1.0, "TH/s", 360, 35, "Silent", 450.0),
        AsicMachineSpec("jasminer-x16-p", "Jasminer X16-P", "Jasminer", "2023", "ETCHASH", "Etchash", "ETC", 5.8, "GH/s", 1900, 40, "Silent", 3100.0),
        AsicMachineSpec("bombax-ez100-c", "Bombax EZ100-C", "Bombax", "2024", "ETCHASH", "Etchash", "ETC", 3.8, "GH/s", 760, 40, "Silent", 1850.0),
        AsicMachineSpec("antminer-e9-pro", "Antminer E9 Pro", "Bitmain", "2023", "ETCHASH", "Etchash", "ETC", 3.68, "GH/s", 2200, 75, "Air", 1550.0),
        AsicMachineSpec("jasminer-x16-q", "Jasminer X16-Q", "Jasminer", "2023", "ETCHASH", "Etchash", "ETC", 1.95, "GH/s", 620, 40, "Silent", 1100.0),
        AsicMachineSpec("antminer-k7", "Antminer K7 (63.5T)", "Bitmain", "2023", "EAGLESONG", "Eaglesong", "CKB", 63.5, "TH/s", 3080, 75, "Air", 2250.0),
        AsicMachineSpec("antminer-ka3", "Antminer KA3 (166T)", "Bitmain", "2023", "KADENA", "Kadena", "KDA", 166.0, "TH/s", 3154, 75, "Air", 1800.0),
        AsicMachineSpec("antminer-d9", "Antminer D9 (1.77T)", "Bitmain", "2023", "X11", "X11", "DASH", 1.77, "TH/s", 2839, 75, "Air", 1950.0)
    )

    fun byId(id: String): AsicMachineSpec? = CATALOG.firstOrNull { it.id == id }

    /**
     * Scales live algorithm+pool payout quotes from [DailyPayoutMoversClient] onto every
     * machine in [CATALOG] using exact native hashrate ratios and the user's [kwhUsd] power rate.
     */
    fun rankMachines(
        moverRows: List<MiningPayoutMoverRow>,
        kwhUsd: Double
    ): List<RankedAsicMachineRow> {
        if (moverRows.isEmpty()) return emptyList()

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
            val dailyKwh = (spec.watts.coerceAtLeast(1) / 1000.0) * 24.0
            val breakEvenKwh = (bestNetBeforePowerUsd / dailyKwh).coerceAtLeast(0.0)
            val effScore = if (spec.watts > 0) bestNetBeforePowerUsd / (spec.watts / 1000.0) else 0.0
            val paybackDays = if (spec.estHardwareUsd > 0.0 && netProfitUsd > 0.05) {
                (spec.estHardwareUsd / netProfitUsd).toInt().coerceIn(1, 9999)
            } else {
                null
            }
            val annualRoiPct = if (spec.estHardwareUsd > 0.0) {
                ((netProfitUsd * 365.0) / spec.estHardwareUsd) * 100.0
            } else {
                null
            }

            RankedAsicMachineRow(
                spec = spec,
                bestPoolName = winner.poolName,
                bestPoolUrl = winner.poolUrl,
                dailyGrossUsd = bestGrossUsd,
                dailyNetBeforePowerUsd = bestNetBeforePowerUsd,
                dailyPowerCostUsd = powerUsd,
                dailyNetProfitUsd = netProfitUsd,
                change24hPct = winner.change24hPct,
                efficiencyScore = effScore,
                breakEvenKwhUsd = breakEvenKwh,
                paybackDays = paybackDays,
                annualRoiPct = annualRoiPct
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
            up.contains("KADENA") -> "KADENA"
            up.contains("X11") -> "X11"
            up.contains("KAWPOW") -> "KAWPOW"
            up.contains("RANDOMX") -> "RANDOMX"
            else -> up
        }
    }

    private fun benchmarkNativeForRow(row: MiningPayoutMoverRow): Double {
        val prefix = row.benchmarkLabel.substringBefore("·").trim()
        val parts = prefix.split(Regex("\\s+"))
        val v = parts.getOrNull(0)?.toDoubleOrNull() ?: return 0.0
        val u = parts.getOrNull(1) ?: return 0.0
        return PoolProfitCompareEngine.hashrateToNativeUnits(v, u)
    }
}
