package com.example.domain.engine

import android.content.Context
import com.example.domain.models.RiskProfile
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class PortfolioProfile(
    val id: String,
    val name: String,
    val tagline: String,
    val budgetUsd: Double,
    val riskProfile: RiskProfile,
    val maxDrawdownPct: Double,
    val htfConfirmation: Boolean,
    val autopilotConfig: AutopilotAdvancedConfig,
    val rebalanceTargets: List<RebalanceTargetAllocation>,
    val isBuiltIn: Boolean = false
)

object PortfolioProfileStore {
    private const val PREFS_NAME = "lg_portfolio_profiles_v1"
    private const val KEY_PROFILES = "profiles_json"
    private const val KEY_ACTIVE_ID = "active_profile_id"

    val DEFAULT_PROFILES: List<PortfolioProfile> = listOf(
        PortfolioProfile(
            id = "safe_long_term",
            name = "Safe Long-Term",
            tagline = "Low drawdown · Blue-chip weight · Wide trail",
            budgetUsd = 2500.0,
            riskProfile = RiskProfile.LOW,
            maxDrawdownPct = 4.0,
            htfConfirmation = true,
            autopilotConfig = AutopilotAdvancedConfig(
                trailingStopPct = 8.0,
                takeProfitPct = 22.0,
                hardStopLossPct = 4.0,
                partialTakeProfit = true,
                maxConcurrentCoins = 3,
                volatilitySizing = true,
                autoProfitRotation = false,
                minConsensusStrategies = 4,
                cooldownMinutes = 30
            ),
            rebalanceTargets = listOf(
                RebalanceTargetAllocation("BTC", 50.0),
                RebalanceTargetAllocation("ETH", 30.0),
                RebalanceTargetAllocation("USD", 20.0)
            ),
            isBuiltIn = true
        ),
        PortfolioProfile(
            id = "balanced_core",
            name = "Balanced Core",
            tagline = "Ensemble growth · Partial TP · 5-coin rotation",
            budgetUsd = 5000.0,
            riskProfile = RiskProfile.MEDIUM,
            maxDrawdownPct = 7.0,
            htfConfirmation = true,
            autopilotConfig = AutopilotAdvancedConfig(
                trailingStopPct = 6.0,
                takeProfitPct = 15.0,
                hardStopLossPct = 5.0,
                partialTakeProfit = true,
                maxConcurrentCoins = 5,
                volatilitySizing = true,
                autoProfitRotation = true,
                minConsensusStrategies = 3,
                cooldownMinutes = 15
            ),
            rebalanceTargets = listOf(
                RebalanceTargetAllocation("BTC", 45.0),
                RebalanceTargetAllocation("ETH", 30.0),
                RebalanceTargetAllocation("SOL", 15.0),
                RebalanceTargetAllocation("USD", 10.0)
            ),
            isBuiltIn = true
        ),
        PortfolioProfile(
            id = "aggressive_autopilot",
            name = "Aggressive Autopilot",
            tagline = "High velocity · Fast rotation · Up to 6 coins",
            budgetUsd = 10000.0,
            riskProfile = RiskProfile.HIGH,
            maxDrawdownPct = 12.0,
            htfConfirmation = false,
            autopilotConfig = AutopilotAdvancedConfig(
                trailingStopPct = 4.5,
                takeProfitPct = 12.0,
                hardStopLossPct = 6.0,
                partialTakeProfit = true,
                maxConcurrentCoins = 6,
                volatilitySizing = true,
                autoProfitRotation = true,
                minConsensusStrategies = 2,
                cooldownMinutes = 10
            ),
            rebalanceTargets = listOf(
                RebalanceTargetAllocation("BTC", 30.0),
                RebalanceTargetAllocation("ETH", 25.0),
                RebalanceTargetAllocation("SOL", 25.0),
                RebalanceTargetAllocation("XRP", 20.0)
            ),
            isBuiltIn = true
        )
    )

    fun loadActiveProfileId(context: Context): String {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ACTIVE_ID, "balanced_core")
            ?.ifBlank { "balanced_core" }
            ?: "balanced_core"
    }

    fun saveActiveProfileId(context: Context, profileId: String) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACTIVE_ID, profileId)
            .apply()
    }

    fun loadProfiles(context: Context): List<PortfolioProfile> {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PROFILES, null) ?: return DEFAULT_PROFILES
        return runCatching {
            val arr = JSONArray(raw)
            val parsed = (0 until arr.length()).mapNotNull { idx ->
                val o = arr.optJSONObject(idx) ?: return@mapNotNull null
                val id = o.optString("id").trim()
                val name = o.optString("name").trim()
                if (id.isBlank() || name.isBlank()) return@mapNotNull null
                val riskLabel = o.optString("riskProfile", RiskProfile.MEDIUM.label)
                val risk = RiskProfile.entries.firstOrNull { it.label == riskLabel } ?: RiskProfile.MEDIUM
                val cfgObj = o.optJSONObject("autopilotConfig")
                val cfg = if (cfgObj != null) {
                    AutopilotAdvancedConfig(
                        trailingStopPct = cfgObj.optDouble("trailingStopPct", 6.0).coerceIn(1.5, 25.0),
                        takeProfitPct = cfgObj.optDouble("takeProfitPct", 15.0).coerceIn(3.0, 100.0),
                        hardStopLossPct = cfgObj.optDouble("hardStopLossPct", 5.0).coerceIn(1.5, 25.0),
                        partialTakeProfit = cfgObj.optBoolean("partialTakeProfit", true),
                        maxConcurrentCoins = cfgObj.optInt("maxConcurrentCoins", 5).coerceIn(1, 8),
                        volatilitySizing = cfgObj.optBoolean("volatilitySizing", true),
                        autoProfitRotation = cfgObj.optBoolean("autoProfitRotation", true),
                        minConsensusStrategies = cfgObj.optInt("minConsensusStrategies", 3).coerceIn(1, 8),
                        cooldownMinutes = cfgObj.optInt("cooldownMinutes", 15).coerceIn(0, 120)
                    )
                } else AutopilotAdvancedConfig()
                val targetsArr = o.optJSONArray("rebalanceTargets")
                val targets = if (targetsArr != null) {
                    (0 until targetsArr.length()).mapNotNull { ti ->
                        val to = targetsArr.optJSONObject(ti) ?: return@mapNotNull null
                        val sym = to.optString("symbol").trim().uppercase(Locale.US)
                        if (sym.isBlank()) return@mapNotNull null
                        RebalanceTargetAllocation(sym, to.optDouble("targetPct", 0.0).coerceIn(0.0, 100.0))
                    }.ifEmpty { RebalancerTargetStore.DEFAULT_TARGETS }
                } else RebalancerTargetStore.DEFAULT_TARGETS

                PortfolioProfile(
                    id = id,
                    name = name,
                    tagline = o.optString("tagline", "Custom sub-portfolio"),
                    budgetUsd = o.optDouble("budgetUsd", 5000.0).coerceAtLeast(100.0),
                    riskProfile = risk,
                    maxDrawdownPct = o.optDouble("maxDrawdownPct", 7.0).coerceIn(1.0, 30.0),
                    htfConfirmation = o.optBoolean("htfConfirmation", true),
                    autopilotConfig = cfg,
                    rebalanceTargets = targets,
                    isBuiltIn = o.optBoolean("isBuiltIn", false)
                )
            }
            parsed.ifEmpty { DEFAULT_PROFILES }
        }.getOrDefault(DEFAULT_PROFILES)
    }

    fun saveProfiles(context: Context, profiles: List<PortfolioProfile>) {
        val arr = JSONArray()
        profiles.forEach { p ->
            val cfgObj = JSONObject().apply {
                put("trailingStopPct", p.autopilotConfig.trailingStopPct)
                put("takeProfitPct", p.autopilotConfig.takeProfitPct)
                put("hardStopLossPct", p.autopilotConfig.hardStopLossPct)
                put("partialTakeProfit", p.autopilotConfig.partialTakeProfit)
                put("maxConcurrentCoins", p.autopilotConfig.maxConcurrentCoins)
                put("volatilitySizing", p.autopilotConfig.volatilitySizing)
                put("autoProfitRotation", p.autopilotConfig.autoProfitRotation)
                put("minConsensusStrategies", p.autopilotConfig.minConsensusStrategies)
                put("cooldownMinutes", p.autopilotConfig.cooldownMinutes)
            }
            val targetsArr = JSONArray()
            p.rebalanceTargets.forEach { t ->
                targetsArr.put(JSONObject().apply {
                    put("symbol", t.symbol)
                    put("targetPct", t.targetPct)
                })
            }
            arr.put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("tagline", p.tagline)
                put("budgetUsd", p.budgetUsd)
                put("riskProfile", p.riskProfile.label)
                put("maxDrawdownPct", p.maxDrawdownPct)
                put("htfConfirmation", p.htfConfirmation)
                put("autopilotConfig", cfgObj)
                put("rebalanceTargets", targetsArr)
                put("isBuiltIn", p.isBuiltIn)
            })
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PROFILES, arr.toString())
            .apply()
    }
}
