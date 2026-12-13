package com.example.domain.engine

/** Quote validation only. Costs and pool revenue belong to the separate scenario calculator. */
internal object MarketSnapshot {
    fun validSeller(paying: Double, speed: Double) =
        paying.isFinite() && paying > 0 && speed.isFinite() && speed >= 0

    fun compatibleUnit(algorithm: String, unit: String): Boolean {
        val solutions = unit.trim().uppercase().removeSuffix("/S").endsWith("SOL")
        return when (algorithm.trim().uppercase()) {
            "EQUIHASH", "EQUIHASH125_4", "ZHASH" -> solutions
            "SHA256", "SHA256ASICBOOST", "SCRYPT", "KAWPOW", "RANDOMX", "KHEAVYHASH" -> !solutions
            else -> true // Unclassified market listings are never used as earnings estimates.
        }
    }

    fun validBuyer(minBid: Double, unit: String, maxBid: Double, maxLimit: Double) =
        minBid.isFinite() && minBid > 0 && maxBid.isFinite() && (maxBid == 0.0 || maxBid >= minBid) &&
            maxLimit.isFinite() && maxLimit >= 0 &&
            unit.trim().uppercase().removeSuffix("/S") in setOf(
                "H", "KH", "MH", "GH", "TH", "PH", "EH", "SOL", "KSOL", "MSOL", "GSOL"
            )
}
