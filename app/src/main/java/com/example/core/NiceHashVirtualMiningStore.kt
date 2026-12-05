package com.example.core

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Persisted record of a user's NiceHash virtual mining package (EasyMining) or
 * hashpower marketplace order so the Real-Time Virtual Dashboard can track live
 * countdown progress, live accrued value, and realized payouts across restarts.
 */
data class TrackedVirtualMiningSession(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val coinSymbol: String,
    val algorithm: String,
    val sessionType: String, // EASYMINING_SOLO, EASYMINING_TEAM, HASHPOWER_ORDER
    val buyUrl: String,
    val costUsd: Double,
    val costBtc: Double,
    val durationMinutes: Int,
    val startedAtMs: Long = System.currentTimeMillis(),
    val estimatedReturnUsd: Double = 0.0,
    val recordedPayoutUsd: Double = 0.0,
    val status: String = "ACTIVE" // ACTIVE, COMPLETED, BLOCK_CAUGHT
) {
    fun elapsedMillis(nowMs: Long = System.currentTimeMillis()): Long =
        (nowMs - startedAtMs).coerceAtLeast(0L)

    fun totalDurationMillis(): Long =
        durationMinutes.coerceAtLeast(1) * 60_000L

    fun progressFraction(nowMs: Long = System.currentTimeMillis()): Float {
        if (status == "COMPLETED" || status == "BLOCK_CAUGHT") return 1f
        return (elapsedMillis(nowMs).toDouble() / totalDurationMillis().toDouble())
            .toFloat()
            .coerceIn(0f, 1f)
    }

    fun remainingMillis(nowMs: Long = System.currentTimeMillis()): Long {
        if (status == "COMPLETED" || status == "BLOCK_CAUGHT") return 0L
        return (totalDurationMillis() - elapsedMillis(nowMs)).coerceAtLeast(0L)
    }

    fun isFinished(nowMs: Long = System.currentTimeMillis()): Boolean =
        status == "COMPLETED" || status == "BLOCK_CAUGHT" || remainingMillis(nowMs) == 0L

    /**
     * Real-time accrued value in USD:
     * - If the user has logged a realized payout (or caught a block), uses recordedPayoutUsd.
     * - Otherwise accrues smoothly along the live session progress using estimatedReturnUsd.
     */
    fun liveAccruedPayoutUsd(nowMs: Long = System.currentTimeMillis()): Double {
        if (recordedPayoutUsd > 0.0) return recordedPayoutUsd
        val baseEstimate = if (estimatedReturnUsd > 0.0) estimatedReturnUsd else costUsd * 0.94
        return baseEstimate * progressFraction(nowMs).toDouble()
    }
}

/**
 * Single real-time telemetry point for the Virtual Mining Dashboard line chart.
 */
data class VirtualMiningChartPoint(
    val timestampMs: Long,
    val label: String,
    val payoutUsd: Double,
    val costBaselineUsd: Double,
    val progressPct: Double,
    val liveRateUsdPerUnitDay: Double
)

object NiceHashVirtualMiningStore {
    private const val PREFS_NAME = "lg_nicehash_virtual_mining_v1"
    private const val KEY_SESSIONS = "tracked_sessions_json"

    fun loadSessions(context: Context): List<TrackedVirtualMiningSession> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_SESSIONS, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        TrackedVirtualMiningSession(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            name = o.optString("name", "NiceHash Virtual Package"),
                            coinSymbol = o.optString("coinSymbol", "BTC"),
                            algorithm = o.optString("algorithm", "SHA256ASICBOOST"),
                            sessionType = o.optString("sessionType", "EASYMINING_SOLO"),
                            buyUrl = o.optString("buyUrl", "https://www.nicehash.com/my/easymining"),
                            costUsd = o.optDouble("costUsd", 0.0).takeIf { it.isFinite() } ?: 0.0,
                            costBtc = o.optDouble("costBtc", 0.0).takeIf { it.isFinite() } ?: 0.0,
                            durationMinutes = o.optInt("durationMinutes", 60).coerceAtLeast(1),
                            startedAtMs = o.optLong("startedAtMs", System.currentTimeMillis()),
                            estimatedReturnUsd = o.optDouble("estimatedReturnUsd", 0.0).takeIf { it.isFinite() } ?: 0.0,
                            recordedPayoutUsd = o.optDouble("recordedPayoutUsd", 0.0).takeIf { it.isFinite() } ?: 0.0,
                            status = o.optString("status", "ACTIVE")
                        )
                    )
                }
            }.sortedByDescending { it.startedAtMs }
        }.getOrDefault(emptyList())
    }

    fun saveSessions(context: Context, sessions: List<TrackedVirtualMiningSession>) {
        val arr = JSONArray()
        sessions.take(30).forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("name", s.name)
                    put("coinSymbol", s.coinSymbol)
                    put("algorithm", s.algorithm)
                    put("sessionType", s.sessionType)
                    put("buyUrl", s.buyUrl)
                    put("costUsd", s.costUsd)
                    put("costBtc", s.costBtc)
                    put("durationMinutes", s.durationMinutes)
                    put("startedAtMs", s.startedAtMs)
                    put("estimatedReturnUsd", s.estimatedReturnUsd)
                    put("recordedPayoutUsd", s.recordedPayoutUsd)
                    put("status", s.status)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SESSIONS, arr.toString())
            .apply()
    }
}
