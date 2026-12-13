package com.example.core

import android.content.Context
import com.example.domain.models.MiningProfitAlertRule
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Local configurable mining profitability floor alerts (no auto pool switching). */
object MiningProfitAlertStore {

    private const val PREFS = "lg_mining_profit_alerts_v1"
    private const val KEY_RULES = "rules_json"

    fun load(context: Context): List<MiningProfitAlertRule> {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_RULES, null)
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                MiningProfitAlertRule(
                    id = o.optString("id").ifBlank { "mpa_$i" },
                    profileId = com.example.domain.engine.MinerHardwareCatalog.canonicalId(o.optString("profileId")),
                    venue = o.optString("venue").ifBlank { "BEST" },
                    minNetUsdPerDay = o.optDouble("minNetUsdPerDay", 0.0),
                    enabled = o.optBoolean("enabled", true),
                    lastTriggeredAtMs = o.optLong("lastTriggeredAtMs", 0L),
                    lastTriggeredSummary = o.optString("lastTriggeredSummary"),
                    createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis())
                ).takeIf { it.profileId.isNotBlank() }
            }
        }.getOrDefault(emptyList())
    }

    fun save(context: Context, rules: List<MiningProfitAlertRule>) {
        val arr = JSONArray()
        rules.forEach { rule ->
            arr.put(
                JSONObject()
                    .put("id", rule.id)
                    .put("profileId", rule.profileId)
                    .put("venue", rule.venue)
                    .put("minNetUsdPerDay", rule.minNetUsdPerDay)
                    .put("enabled", rule.enabled)
                    .put("lastTriggeredAtMs", rule.lastTriggeredAtMs)
                    .put("lastTriggeredSummary", rule.lastTriggeredSummary)
                    .put("createdAtMs", rule.createdAtMs)
            )
        }
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_RULES, arr.toString())
            .apply()
    }

    fun add(
        context: Context,
        profileId: String,
        venue: String,
        minNetUsdPerDay: Double
    ): List<MiningProfitAlertRule> {
        val next = load(context) + MiningProfitAlertRule(
            id = "mpa_${UUID.randomUUID().toString().take(8)}",
            profileId = profileId,
            venue = venue.ifBlank { "BEST" },
            minNetUsdPerDay = minNetUsdPerDay
        )
        save(context, next)
        return next
    }

    fun delete(context: Context, id: String): List<MiningProfitAlertRule> {
        val next = load(context).filterNot { it.id == id }
        save(context, next)
        return next
    }

    fun toggle(context: Context, id: String, enabled: Boolean): List<MiningProfitAlertRule> {
        val next = load(context).map {
            if (it.id == id) it.copy(enabled = enabled) else it
        }
        save(context, next)
        return next
    }

    fun markTriggered(context: Context, id: String, summary: String, atMs: Long): List<MiningProfitAlertRule> {
        val next = load(context).map {
            if (it.id == id) {
                it.copy(lastTriggeredAtMs = atMs, lastTriggeredSummary = summary)
            } else {
                it
            }
        }
        save(context, next)
        return next
    }
}
