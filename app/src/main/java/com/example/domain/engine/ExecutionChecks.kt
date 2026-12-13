package com.example.domain.engine

/** Validation shared by order dispatch, paper simulation and rebalance previews. */
internal class UnconfirmedOrder(val id: String?) :
    IllegalStateException("Kraken fill unconfirmed. Check balances, open orders and stops before retrying.")

internal object ExecutionChecks {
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
