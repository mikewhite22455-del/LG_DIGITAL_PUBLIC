package com.example.domain.engine

import com.example.domain.models.LiveAccountSnapshot
import com.example.domain.models.LiveExecutionRoute
import org.json.JSONObject

/** Checks to run before releasing any protection or counting a resting order. */
internal object KrakenStopChecks {
    const val PARTIAL_STOP_DEFER_NOTICE =
        "Partial sale deferred to preserve the tracked Kraken stop. Verify coverage."

    fun openSellStops(symbol: String, orders: List<OpenOrderItem>) = orders.filter {
        it.isLive && !it.isBuy && it.orderType == OrderTicketType.STOP_LIMIT &&
            it.status.equals("open", true) && it.symbol.equals(symbol, true)
    }

    fun validStop(stop: OpenOrderItem) = stop.id.isNotBlank() &&
        stop.quantity.isFinite() && stop.quantity > 0 &&
        stop.stopPriceUsd.isFinite() && stop.stopPriceUsd > 0

    fun exitBlock(symbol: String, orderUsd: Double, priceUsd: Double, book: LiveAccountSnapshot?,
                  nowMs: Long, trackedId: String?, partial: Boolean): String? {
        if (!symbol.matches(Regex("[A-Z0-9]{2,10}")) || !orderUsd.isFinite() || orderUsd < 10 ||
            !priceUsd.isFinite() || priceUsd <= 0) return "Check sell size and price."
        if (!ExecutionChecks.currentBook(book, LiveExecutionRoute.KRAKEN_DIRECT, nowMs))
            return "Refresh the Kraken balance."
        val held = book?.holdings?.singleOrNull { it.symbol.equals(symbol, true) }?.quantity
            ?: return "Verify the Kraken holding."
        val qty = orderUsd / priceUsd
        if (!held.isFinite() || held <= 0 || !qty.isFinite() || qty <= 0 || qty > held * 1.00000001)
            return "Verify the Kraken quantity."
        if (!trackedId.isNullOrBlank() && (partial || qty < held * 0.99999999))
            return PARTIAL_STOP_DEFER_NOTICE
        return null
    }

    fun remainingVolume(order: JSONObject): Double {
        val vol = order.getString("vol").toBigDecimal()
        val filled = order.getString("vol_exec").toBigDecimal()
        check(vol.signum() > 0 && filled.signum() >= 0 && filled <= vol)
        val remaining = (vol - filled).toDouble()
        check(remaining.isFinite())
        return remaining
    }

    fun cancellationConfirmed(reply: JSONObject?): Boolean {
        val errors = reply?.optJSONArray("error") ?: return false
        val result = reply.optJSONObject("result") ?: return false
        return errors.length() == 0 && result.opt("count")?.toString() == "1" &&
            (!result.has("pending") || result.opt("pending") == false)
    }
}
