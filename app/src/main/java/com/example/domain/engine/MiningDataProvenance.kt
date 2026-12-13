package com.example.domain.engine

/**
 * Shared provenance tags for Adaptive Miner surfaces.
 * Distinguishes recorded payouts / live workers from educational estimates and expired quotes.
 */
enum class MiningDataQuality {
    ACTUAL,
    ESTIMATE,
    STALE
}

data class ProvenancedValue(
    val quality: MiningDataQuality,
    val label: String,
    val fetchedAtMs: Long = 0L,
    val ttlMs: Long = DEFAULT_TTL_MS,
    val note: String = ""
) {
    fun isStale(nowMs: Long = System.currentTimeMillis()): Boolean =
        quality == MiningDataQuality.STALE ||
            fetchedAtMs <= 0 || nowMs < fetchedAtMs || ttlMs <= 0 || nowMs - fetchedAtMs > ttlMs

    companion object {
        const val DEFAULT_TTL_MS = 120_000L

        fun actual(fetchedAtMs: Long, note: String = "Recorded payout or live worker"): ProvenancedValue =
            ProvenancedValue(MiningDataQuality.ACTUAL, "ACTUAL", fetchedAtMs, DEFAULT_TTL_MS, note)

        fun estimate(fetchedAtMs: Long, note: String = "Public market estimate"): ProvenancedValue =
            ProvenancedValue(MiningDataQuality.ESTIMATE, "ESTIMATE", fetchedAtMs, DEFAULT_TTL_MS, note)

        fun stale(fetchedAtMs: Long, note: String = "Quote expired — refresh required"): ProvenancedValue =
            ProvenancedValue(MiningDataQuality.STALE, "STALE", fetchedAtMs, 0L, note)

        fun classify(
            fetchedAtMs: Long,
            nowMs: Long = System.currentTimeMillis(),
            ttlMs: Long = DEFAULT_TTL_MS,
            isRecordedPayoutOrLiveWorker: Boolean = false
        ): ProvenancedValue {
            if (fetchedAtMs <= 0L) {
                return estimate(0L, "No fetch timestamp — treat as estimate")
            }
            if (nowMs < fetchedAtMs || ttlMs <= 0 || nowMs - fetchedAtMs > ttlMs) {
                return stale(fetchedAtMs)
            }
            return if (isRecordedPayoutOrLiveWorker) {
                actual(fetchedAtMs)
            } else {
                estimate(fetchedAtMs)
            }
        }
    }
}
