package com.example.domain.engine

import java.math.BigDecimal
import java.math.RoundingMode

internal data class AuditOrder(val id: String, val pair: String, val side: String, val status: String,
    val time: Long, val volume: BigDecimal, val cost: BigDecimal, val fee: BigDecimal)

internal object KrakenAudit {
    private val idPattern = Regex("O[A-Z0-9]{5}-[A-Z0-9]{5}-[A-Z0-9]{6}")
    fun orderId(reason: String) = reason.substringAfterLast(" · ID ", "").trim().takeIf(idPattern::matches)
    private fun BigDecimal.money() = setScale(2, RoundingMode.HALF_UP).toPlainString()

    fun summarize(expected: Set<String>, rows: List<AuditOrder>, skipped: Int): String {
        val orders = rows.filter { it.id in expected }.distinctBy { it.id }.sortedBy { it.time }
        val missing = expected.size - orders.size
        val pending = orders.count { it.status !in setOf("closed","canceled","expired") }
        val fills = orders.filter { it.volume.signum() > 0 }
        val lines = mutableListOf("Matched ${orders.size}/${expected.size} orders · $pending pending · $skipped unlinked records")
        var complete = missing == 0 && skipped == 0 && pending == 0
        val totals = mutableMapOf<String, BigDecimal>()
        for ((pair, group) in fills.groupBy { it.pair }) {
            val currency = com.example.core.KrakenBuyGuard.quote(pair)
            if (currency == null) {
                complete = false
                lines += "$pair · quote currency unknown"
                continue
            }
            var qty = BigDecimal.ZERO
            var basis = BigDecimal.ZERO
            var pnl = BigDecimal.ZERO
            var buys = BigDecimal.ZERO
            var sells = BigDecimal.ZERO
            var fees = BigDecimal.ZERO
            var valid = true
            for (o in group) {
                fees += o.fee
                if (o.side == "buy") {
                    buys += o.cost
                    qty += o.volume
                    basis += o.cost + o.fee
                } else {
                    sells += o.cost
                    if (qty < o.volume) { valid = false; continue }
                    val sold = if (qty.compareTo(o.volume) == 0) basis
                        else basis.multiply(o.volume).divide(qty, 24, RoundingMode.HALF_EVEN)
                    pnl += o.cost - o.fee - sold
                    qty -= o.volume
                    basis -= sold
                }
            }
            lines += "$pair ($currency) · bought ${buys.money()} · sold ${sells.money()} · fees ${fees.money()}" +
                if (valid) "" else " · missing entry cost"
            if (!valid) complete = false
            if (sells.signum() > 0) totals[currency] = (totals[currency] ?: BigDecimal.ZERO) + pnl
        }
        lines.add(1, when {
            !complete -> "P&L unavailable · incomplete order history"
            totals.isEmpty() -> "No matched sales with executed volume"
            else -> "Estimated realized P&L after fees · " + totals.entries.joinToString(" / ") { "${it.key} ${it.value.money()}" }
        })
        lines += "Local Autopilot order IDs only. Average cost by pair. Manual trades and separate stop orders may be absent."
        return lines.joinToString("\n")
    }
}
