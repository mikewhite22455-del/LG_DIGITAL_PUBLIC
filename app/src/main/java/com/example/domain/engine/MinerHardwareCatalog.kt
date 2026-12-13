package com.example.domain.engine

import com.example.domain.models.MinerHardwareClass
import com.example.domain.models.MinerHardwareProfile

/** Public manufacturer-rated profiles used by the Miner desk compare tool. */
object MinerHardwareCatalog {

    const val DEFAULT_ID = "antminer-z15-pro"

    fun canonicalId(id: String) = if (id == "antminer_z15_pro") DEFAULT_ID else id

    val ALL: List<MinerHardwareProfile> = listOf(
        MinerHardwareProfile(
            id = DEFAULT_ID,
            name = "Antminer Z15 Pro",
            brand = "Bitmain",
            hardwareClass = MinerHardwareClass.ASIC,
            algorithmLabel = "Equihash (ZEC)",
            niceHashAlgorithm = "EQUIHASH",
            viaBtcCoin = "ZEC",
            hashrateValue = 840.0,
            hashrateUnit = "kSol/s",
            wattage = 2780,
            notes = "Zcash-oriented ASIC. NiceHash EQUIHASH paying used for educational marketplace compare."
        ),
        MinerHardwareProfile(
            id = "antminer-s21-pro",
            name = "Antminer S21 Pro",
            brand = "Bitmain",
            hardwareClass = MinerHardwareClass.ASIC,
            algorithmLabel = "SHA-256",
            niceHashAlgorithm = "SHA256",
            viaBtcCoin = "BTC",
            hashrateValue = 234.0,
            hashrateUnit = "TH/s",
            wattage = 3510
        ),
        MinerHardwareProfile(
            id = "antminer-l9",
            name = "Antminer L9",
            brand = "Bitmain",
            hardwareClass = MinerHardwareClass.ASIC,
            algorithmLabel = "Scrypt",
            niceHashAlgorithm = "SCRYPT",
            viaBtcCoin = "LTC",
            hashrateValue = 16.0,
            hashrateUnit = "GH/s",
            wattage = 3360
        ),
        MinerHardwareProfile(
            id = "iceriver-ks5l",
            name = "IceRiver KS5L",
            brand = "IceRiver",
            hardwareClass = MinerHardwareClass.ASIC,
            algorithmLabel = "kHeavyHash",
            niceHashAlgorithm = "KHEAVYHASH",
            viaBtcCoin = "KAS",
            hashrateValue = 12.0,
            hashrateUnit = "TH/s",
            wattage = 3400
        ),
        MinerHardwareProfile(
            id = "gpu-rtx-4090",
            name = "NVIDIA GeForce RTX 4090",
            brand = "NVIDIA",
            hardwareClass = MinerHardwareClass.GPU,
            algorithmLabel = "KawPoW / dual-use GPU",
            niceHashAlgorithm = "KAWPOW",
            viaBtcCoin = null,
            hashrateValue = 46.0,
            hashrateUnit = "MH/s",
            wattage = 320,
            notes = "ViaBTC has no public KawPoW unit output — NiceHash-only educational estimate."
        ),
        MinerHardwareProfile(
            id = "cpu-ryzen-9-7950x",
            name = "AMD Ryzen 9 7950X",
            brand = "AMD",
            hardwareClass = MinerHardwareClass.CPU,
            algorithmLabel = "RandomX",
            niceHashAlgorithm = "RANDOMX",
            viaBtcCoin = null,
            hashrateValue = 16.5,
            hashrateUnit = "KH/s",
            wattage = 170,
            notes = "CPU RandomX estimate for NiceHash seller paying when available."
        )
    )

    fun byId(id: String): MinerHardwareProfile =
        ALL.firstOrNull { it.id == canonicalId(id) } ?: ALL.first()

    fun asicFirst(): List<MinerHardwareProfile> =
        ALL.sortedBy { if (it.hardwareClass == MinerHardwareClass.ASIC) 0 else 1 }
}
