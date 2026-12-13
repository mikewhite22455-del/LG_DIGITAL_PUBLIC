package com.example.domain.engine

/** Validation shared by order dispatch, paper simulation and rebalance previews. */
internal class UnconfirmedOrder(val id: String?) :
    IllegalStateException("Kraken fill unconfirmed. Check balances, open orders and stops before retrying.")

internal object ExecutionChecks {
    fun currentScan(startMs: Long, nowMs: Long) =
        startMs > 0 && nowMs >= startMs && nowMs - startMs <= 75_000L

    fun currentBook(book: com.example.domain.models.LiveAccountSnapshot?,
                    route: com.example.domain.models.LiveExecutionRoute, nowMs: Long): Boolean =
        book != null && book.isSynced && book.route == route && book.syncedAtMs > 0 &&
            nowMs >= book.syncedAtMs && nowMs - book.syncedAtMs <= 45_000L

    fun allowsSpread(maxBps: Int, observed: Double?): Boolean =
        maxBps == 0 || (observed != null && observed in 0.0..maxBps.toDouble())

    fun quoteDivisor(quote: String, cadPerUsd: Double): Double? = when (quote) {
        "CAD" -> cadPerUsd.takeIf { it in 0.8..2.5 }
        "USD", "USDC", "USDT" -> 1.0
        else -> null
    }

    fun spread(bid: Double, ask: Double): Double? {
        if (!bid.isFinite() || !ask.isFinite() || bid <= 0 || ask < bid) return null
        return ((ask - bid) / bid * 10_000).takeIf { it.isFinite() }
    }

    fun isFullFill(status: String, requested: String, filled: String, cost: String): Boolean {
        val target = requested.toBigDecimalOrNull() ?: return false
        val qty = filled.toBigDecimalOrNull() ?: return false
        val value = cost.toDoubleOrNull() ?: return false
        return status == "closed" && target.signum() > 0 && target.compareTo(qty) == 0 &&
            qty.toDouble().isFinite() && value.isFinite() && value > 0.0 &&
            (value / qty.toDouble()).let { it.isFinite() && it > 0 }
    }

    fun confirmedId(raw: String?): String {
        val id = raw.orEmpty().trim()
        check(id.isNotEmpty() && id != "0" && !id.equals("null",true) &&
            !id.endsWith("-OK") && !id.any { it.isWhitespace() }) {
            "Exchange order ID missing. Verify order history before retrying."
        }
        return id
    }

    fun validTargets(targets: List<Pair<String,Double>>): Boolean {
        val names = targets.map { it.first.trim().uppercase() }
        return targets.isNotEmpty() && names.all { it.isNotBlank() } &&
            names.distinct().size == targets.size && targets.all { it.second in 0.0..100.0 } &&
            kotlin.math.abs(targets.sumOf { it.second } - 100.0) <= 0.01
    }

    fun rebalanceSpend(request: Double, cash: Double, equity: Double): Double {
        if (!request.isFinite() || !cash.isFinite() || !equity.isFinite() || equity <= 0) return 0.0
        return minOf(request, (cash - equity * 0.05) / 1.01).takeIf { it >= 10 } ?: 0.0
    }
}
