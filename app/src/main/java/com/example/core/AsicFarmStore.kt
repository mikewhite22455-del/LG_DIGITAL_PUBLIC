package com.example.core

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class RemoteMiningPoolProvider(
    val code: String,
    val label: String,
    val coinSymbol: String,
    val addressHint: String,
    val webDashboardBaseUrl: String
) {
    TWO_MINERS_ZEC(
        code = "2MINERS_ZEC",
        label = "2Miners ZEC (PPLNS)",
        coinSymbol = "ZEC",
        addressHint = "ZEC transparent address (t1... or t3...)",
        webDashboardBaseUrl = "https://zec.2miners.com/account/"
    ),
    TWO_MINERS_ZEC_SOLO(
        code = "2MINERS_ZEC_SOLO",
        label = "2Miners ZEC (SOLO)",
        coinSymbol = "ZEC",
        addressHint = "ZEC transparent address (t1... or t3...)",
        webDashboardBaseUrl = "https://solo-zec.2miners.com/account/"
    ),
    TWO_MINERS_ZEN(
        code = "2MINERS_ZEN",
        label = "2Miners ZEN (Horizen)",
        coinSymbol = "ZEN",
        addressHint = "Horizen address (zn...)",
        webDashboardBaseUrl = "https://zen.2miners.com/account/"
    ),
    NICEHASH_EXTERNAL(
        code = "NICEHASH_EXT",
        label = "NiceHash Mining Address",
        coinSymbol = "BTC",
        addressHint = "NiceHash Mining Address (NH... or external BTC)",
        webDashboardBaseUrl = "https://www.nicehash.com/my/mining/rigs"
    );

    companion object {
        fun fromCode(code: String?): RemoteMiningPoolProvider =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: TWO_MINERS_ZEC
    }
}

enum class AsicHardwarePreset(
    val modelName: String,
    val algorithm: String,
    val unitLabel: String,
    val ratedHashrate: Double,
    val ratedWatts: Int,
    val defaultCoin: String
) {
    Z15_PRO("Bitmain Antminer Z15 Pro", "Equihash", "kSol/s", 840.0, 2780, "ZEC"),
    Z15_STANDARD("Bitmain Antminer Z15", "Equihash", "kSol/s", 420.0, 1510, "ZEC"),
    S21_PRO("Bitmain Antminer S21 Pro", "SHA-256", "TH/s", 234.0, 3510, "BTC"),
    L7_SCRYPT("Bitmain Antminer L7", "Scrypt", "GH/s", 9.5, 3425, "LTC"),
    KS5_PRO("Bitmain Antminer KS5 Pro", "kHeavyHash", "TH/s", 21.0, 3150, "KAS");

    companion object {
        fun fromModelName(name: String?): AsicHardwarePreset =
            entries.firstOrNull { it.modelName.equals(name?.trim(), ignoreCase = true) } ?: Z15_PRO
    }
}

data class SavedAsicRigConfig(
    val id: String = UUID.randomUUID().toString(),
    val nickname: String,
    val modelName: String = AsicHardwarePreset.Z15_PRO.modelName,
    val algorithm: String = AsicHardwarePreset.Z15_PRO.algorithm,
    val unitLabel: String = AsicHardwarePreset.Z15_PRO.unitLabel,
    val host: String,
    val port: Int = 4028,
    val ratedHashrate: Double = AsicHardwarePreset.Z15_PRO.ratedHashrate,
    val ratedWatts: Int = AsicHardwarePreset.Z15_PRO.ratedWatts,
    val electricityUsdPerKwh: Double = 0.12,
    val targetCoin: String = "ZEC",
    val addedAtMs: Long = System.currentTimeMillis()
)

data class SavedRemotePoolAccount(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val provider: RemoteMiningPoolProvider,
    val walletAddress: String,
    val addedAtMs: Long = System.currentTimeMillis()
)

object AsicFarmStore {

    private const val PREFS_NAME = "lg_home_asic_farm_v1"
    private const val KEY_RIGS_JSON = "saved_asic_rigs_json"
    private const val KEY_POOLS_JSON = "saved_remote_pools_json"
    private const val KEY_ELECTRICITY_RATE = "default_electricity_kwh"

    fun loadRigs(context: Context): List<SavedAsicRigConfig> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_RIGS_JSON, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val host = obj.optString("host").trim()
                if (host.isBlank()) return@mapNotNull null
                SavedAsicRigConfig(
                    id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                    nickname = obj.optString("nickname").ifBlank { "Z15 Pro #${i + 1}" },
                    modelName = obj.optString("modelName").ifBlank { AsicHardwarePreset.Z15_PRO.modelName },
                    algorithm = obj.optString("algorithm").ifBlank { AsicHardwarePreset.Z15_PRO.algorithm },
                    unitLabel = obj.optString("unitLabel").ifBlank { AsicHardwarePreset.Z15_PRO.unitLabel },
                    host = host,
                    port = obj.optInt("port", 4028).coerceIn(1, 65535),
                    ratedHashrate = obj.optDouble("ratedHashrate", 840.0).coerceAtLeast(1.0),
                    ratedWatts = obj.optInt("ratedWatts", 2780).coerceAtLeast(100),
                    electricityUsdPerKwh = obj.optDouble("electricityUsdPerKwh", 0.12).coerceIn(0.0, 2.0),
                    targetCoin = obj.optString("targetCoin").ifBlank { "ZEC" },
                    addedAtMs = obj.optLong("addedAtMs", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveRigs(context: Context, rigs: List<SavedAsicRigConfig>) {
        val arr = JSONArray()
        rigs.forEach { rig ->
            arr.put(
                JSONObject().apply {
                    put("id", rig.id)
                    put("nickname", rig.nickname)
                    put("modelName", rig.modelName)
                    put("algorithm", rig.algorithm)
                    put("unitLabel", rig.unitLabel)
                    put("host", rig.host)
                    put("port", rig.port)
                    put("ratedHashrate", rig.ratedHashrate)
                    put("ratedWatts", rig.ratedWatts)
                    put("electricityUsdPerKwh", rig.electricityUsdPerKwh)
                    put("targetCoin", rig.targetCoin)
                    put("addedAtMs", rig.addedAtMs)
                }
            )
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_RIGS_JSON, arr.toString())
            .apply()
    }

    const val DEFAULT_USER_NICEHASH_MINING_ADDRESS = "NHbM8PoNz7ir8GaLFLZHRzCEadmzyqPW6DZP"
    const val NICEHASH_EQUIHASH_STRATUM_URL = "stratum+tcp://equihash.auto.nicehash.com:9200"

    fun loadPoolAccounts(context: Context): List<SavedRemotePoolAccount> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_POOLS_JSON, null)
        if (raw == null) {
            val defaultNiceHash = listOf(
                SavedRemotePoolAccount(
                    id = "nh_primary_z15pro",
                    label = "My NiceHash Z15 Pro Farm",
                    provider = RemoteMiningPoolProvider.NICEHASH_EXTERNAL,
                    walletAddress = DEFAULT_USER_NICEHASH_MINING_ADDRESS
                )
            )
            savePoolAccounts(context, defaultNiceHash)
            return defaultNiceHash
        }
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val address = obj.optString("walletAddress").trim()
                if (address.isBlank()) return@mapNotNull null
                SavedRemotePoolAccount(
                    id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                    label = obj.optString("label").ifBlank { "Home Z15 Pro Pool" },
                    provider = RemoteMiningPoolProvider.fromCode(obj.optString("provider")),
                    walletAddress = address,
                    addedAtMs = obj.optLong("addedAtMs", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }

    fun savePoolAccounts(context: Context, accounts: List<SavedRemotePoolAccount>) {
        val arr = JSONArray()
        accounts.forEach { acc ->
            arr.put(
                JSONObject().apply {
                    put("id", acc.id)
                    put("label", acc.label)
                    put("provider", acc.provider.code)
                    put("walletAddress", acc.walletAddress)
                    put("addedAtMs", acc.addedAtMs)
                }
            )
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_POOLS_JSON, arr.toString())
            .apply()
    }

    fun loadElectricityRate(context: Context): Double {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getFloat(KEY_ELECTRICITY_RATE, 0.12f).toDouble().coerceIn(0.0, 2.0)
    }

    fun saveElectricityRate(context: Context, rateUsdPerKwh: Double) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putFloat(KEY_ELECTRICITY_RATE, rateUsdPerKwh.coerceIn(0.0, 2.0).toFloat())
            .apply()
    }

    private const val KEY_WATCHDOG_ENABLED = "mine_watchdog_enabled"
    private const val KEY_WATCHDOG_MAX_TEMP_C = "mine_watchdog_max_temp_c"
    private const val KEY_WATCHDOG_OFFLINE_ALERT = "mine_watchdog_offline_alert"
    private const val KEY_WATCHDOG_COOLDOWNS_PREFIX = "mine_watchdog_cd_"
    private const val KEY_WATCHDOG_ONLINE_PREFIX = "mine_watchdog_online_"

    fun loadWatchdogConfig(context: Context): HomeMineWatchdogConfig {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return HomeMineWatchdogConfig(
            enabled = prefs.getBoolean(KEY_WATCHDOG_ENABLED, true),
            maxTempAlertC = prefs.getFloat(KEY_WATCHDOG_MAX_TEMP_C, 82.0f).toDouble().coerceIn(65.0, 95.0),
            alertOnOffline = prefs.getBoolean(KEY_WATCHDOG_OFFLINE_ALERT, true)
        )
    }

    fun saveWatchdogConfig(context: Context, config: HomeMineWatchdogConfig) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_WATCHDOG_ENABLED, config.enabled)
            .putFloat(KEY_WATCHDOG_MAX_TEMP_C, config.maxTempAlertC.coerceIn(65.0, 95.0).toFloat())
            .putBoolean(KEY_WATCHDOG_OFFLINE_ALERT, config.alertOnOffline)
            .commit()
    }

    fun canNotifyWatchdogEvent(context: Context, key: String, cooldownMs: Long = 30L * 60_000L): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastMs = prefs.getLong(KEY_WATCHDOG_COOLDOWNS_PREFIX + key, 0L)
        return (System.currentTimeMillis() - lastMs) >= cooldownMs
    }

    fun markWatchdogEventNotified(context: Context, key: String) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_WATCHDOG_COOLDOWNS_PREFIX + key, System.currentTimeMillis())
            .apply()
    }

    fun wasTargetPreviouslyOnline(context: Context, targetId: String): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_WATCHDOG_ONLINE_PREFIX + targetId, false)
    }

    fun setTargetOnlineState(context: Context, targetId: String, online: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_WATCHDOG_ONLINE_PREFIX + targetId, online)
            .apply()
    }
}

data class HomeMineWatchdogConfig(
    val enabled: Boolean = true,
    val maxTempAlertC: Double = 82.0,
    val alertOnOffline: Boolean = true
)

