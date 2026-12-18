package com.example.domain.engine

/** Bound a proposed spot entry, never increase it to meet a venue minimum.
 * The reserve is based on account equity, including previously deployed capital.
 * One percent of intended spend is left as headroom for fees and rounding.
 */
internal object EntryBudget {
    fun limit(proposed: Double, cash: Double, equity: Double, slots: Int, held: Int): Double {
        if (slots !in 1..8 || held !in 0 until slots ||
            !proposed.isFinite() || !cash.isFinite() || !equity.isFinite() ||
            proposed <= 0 || cash <= 0 || equity <= 0) return 0.0
        val investable = equity * 0.95
        val afterReserve = cash - equity * 0.05
        val halfWithHeadroom = LiveBuyLimit.maximumNotional(
            java.math.BigDecimal.valueOf(cash), java.math.BigDecimal("0.01")
        ).toDouble()
        val cap = minOf(proposed, investable / slots, afterReserve / 1.01, halfWithHeadroom)
        return if (cap >= 10.0) kotlin.math.floor(cap * 100.0) / 100.0 else 0.0
    }

    fun uncovered(holdings: List<com.example.domain.models.LiveAssetHolding>,
                  orders: List<OpenOrderItem>): List<String> = holdings.filter { asset ->
        if (asset.quantity == 0.0) return@filter false
        if (!asset.quantity.isFinite() || asset.quantity < 0 ||
            !asset.priceUsd.isFinite() || asset.priceUsd <= 0) return@filter true
        if (asset.quantity * asset.priceUsd < 10.0) return@filter false
        val stop = KrakenStopChecks.openSellStops(asset.symbol, orders).singleOrNull()
        stop == null || !KrakenStopChecks.validStop(stop) ||
            stop.quantity < asset.quantity * 0.995 || stop.quantity > asset.quantity * 1.000001
    }.map { it.symbol }

    fun coverageReport(holdings: List<com.example.domain.models.LiveAssetHolding>,
                       orders: List<OpenOrderItem>): String {
        val assets = holdings.filter { it.quantity > 0.0 }.sortedByDescending { it.valueUsd }
        if (assets.isEmpty()) return "No spot holdings returned."
        return (listOf("Spot stop coverage · open sell stops only") + assets.map { asset ->
            val stops = KrakenStopChecks.openSellStops(asset.symbol, orders)
            val prefix = asset.symbol + " · "
            when {
                stops.isEmpty() -> prefix + "No open stop found"
                stops.size > 1 -> prefix + "Review ${stops.size} sell stops"
                !KrakenStopChecks.validStop(stops.single()) -> prefix + "Invalid stop details"
                else -> {
                    val stop = stops.single()
                    val pct = stop.quantity / asset.quantity * 100.0
                    val flag = if (pct < 99.5 || pct > 100.0001) " · review size" else ""
                    prefix + "%.2f%%".format(java.util.Locale.US, pct) + " · " +
                        stop.pairLabel + " trigger " + java.math.BigDecimal.valueOf(stop.stopPriceUsd).stripTrailingZeros().toPlainString() + flag
                }
            }
        }).joinToString("\n")
    }
}
