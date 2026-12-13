package com.example.domain.engine

import java.math.BigDecimal
import java.math.RoundingMode

internal data class AuditOrder(val id: String, val pair: String, val side: String, val status: String,
    val time: Long, val volume: BigDecimal, val cost: BigDecimal, val fee: BigDecimal, val restingStop: Boolean = false)

internal object KrakenAudit {
    private val idPattern = Regex("O[A-Z0-9]{5}-[A-Z0-9]{5}-[A-Z0-9]{6}")
    fun orderId(reason: String) = reason.substringAfterLast(" · ID ", "").trim().takeIf(idPattern::matches)
    fun stopIds(events: List<String>, active: Collection<String>): Set<String> {
        val prefix = "Armed Kraken resting stop-loss "
        return (active + events.filter { it.startsWith(prefix) }
            .map { it.removePrefix(prefix).substringBefore(' ') }).filter(idPattern::matches).toSet()
    }

    private fun BigDecimal.money() = setScale(2, RoundingMode.HALF_UP).toPlainString()

    fun summarize(expected: Set<String>, rows: List<AuditOrder>, skipped: Int): String {
        val matched = rows.filter { it.id in expected }
        if (matched.groupBy { it.id }.values.any { it.distinct().size > 1 })
            return "P&L unavailable · conflicting records for the same Kraken order"
        val orders = matched.distinctBy { it.id }.sortedBy { it.time }
        if (orders.any {
            it.side !in setOf("buy","sell") || it.pair.isBlank() || it.volume.signum() < 0 ||
                it.cost.signum() != it.volume.signum() || it.fee.signum() < 0 ||
                (it.volume.signum() == 0 && (it.fee.signum() != 0 || it.status == "closed"))
        }) return "P&L unavailable · invalid execution data"
        val missing = expected.size - orders.size
        val waitingStops = orders.count { it.restingStop && it.status == "open" && it.volume.signum() == 0 }
        val pending = orders.count { it.status !in setOf("closed","canceled","expired") } - waitingStops
        val fills = orders.filter { it.volume.signum() > 0 }
        val lines = mutableListOf("Matched ${orders.size}/${expected.size} orders · $pending pending · $waitingStops resting stops · $skipped unlinked records")
        var complete = missing == 0 && skipped == 0 && pending == 0
        val totals = mutableMapOf<String, BigDecimal>()
        val feeTotals = mutableMapOf<String, BigDecimal>()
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
            var valid = group.all { it.time > 0 } && group.groupBy { it.time }.values.none { sameTime ->
                sameTime.map { it.side }.distinct().size > 1
            }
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
            feeTotals[currency] = (feeTotals[currency] ?: BigDecimal.ZERO) + fees
            lines += "$pair ($currency) · bought ${buys.money()} · sold ${sells.money()} · fees ${fees.money()}" +
                if (!valid) " · missing entry cost or ambiguous fill order"
                else if (missing == 0 && skipped == 0 && pending == 0 && sells.signum() > 0) " · matched realized ${pnl.money()}" else ""
            if (!valid) complete = false
            if (sells.signum() > 0) totals[currency] = (totals[currency] ?: BigDecimal.ZERO) + pnl
        }
        if (feeTotals.isNotEmpty()) lines.add(1, "Matched fees · " +
            feeTotals.entries.joinToString(" / ") { "${it.key} ${it.value.money()}" })
        lines.add(1, when {
            !complete -> "P&L unavailable · incomplete order history"
            totals.isEmpty() -> "No matched sales with executed volume"
            else -> "Estimated realized P&L after fees · " + totals.entries.joinToString(" / ") { "${it.key} ${it.value.money()}" }
        })
        lines += "Local Autopilot order IDs only. Average cost by pair. Manual trades and older unrecorded stops may be absent. Fees on unsold units remain in their cost basis."
        return lines.joinToString("\n")
    }
}
