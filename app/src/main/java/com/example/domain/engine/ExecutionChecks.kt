package com.example.domain.engine

import com.example.domain.models.ConnectedExchange
import com.example.domain.models.LiveExecutionRoute
import com.example.domain.models.ExchangeMarketTicker

/** Validation shared by order dispatch, paper simulation and rebalance previews. */
internal class UnconfirmedOrder(val id: String?) :
    IllegalStateException("Kraken fill unconfirmed. Check balances, open orders and stops before retrying.")

internal object ExecutionChecks {
    fun venue(route: LiveExecutionRoute) =
        ConnectedExchange.valueOf(route.name.removeSuffix("_DIRECT"))

    fun eligibleTicker(exchange: ConnectedExchange, t: ExchangeMarketTicker): Boolean {
        val minVolumeUsd = when {
            t.exchangeName.equals("NDAX", ignoreCase = true) -> 5_000.0
            t.quoteCurrency.equals("CAD", ignoreCase = true) -> 10_000.0
            else -> 100_000.0
        }
        return (exchange == ConnectedExchange.ALL_CONNECTED || exchange.shortLabel.equals(t.exchangeName, true)) &&
            t.symbol.isNotBlank() && t.volume24hUsd.isFinite() && t.volume24hUsd >= minVolumeUsd &&
            t.priceUsd.isFinite() && t.priceUsd > 0 && t.change24hPct.isFinite() &&
            t.low24h.isFinite() && t.low24h > 0 && t.high24h.isFinite() && t.high24h >= t.low24h &&
            t.spreadBps.isFinite() && t.spreadBps >= 0
    }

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

    /** A ticker must use the same currency for its mark, range, turnover and history. */
    fun krakenTickerUsd(raw: com.example.domain.models.MarketTicker, pair: String,
                        cadPerUsd: Double): com.example.domain.models.MarketTicker? {
        val quote = com.example.core.KrakenBuyGuard.quote(pair) ?: return null
        val divisor = quoteDivisor(quote, cadPerUsd) ?: return null
        val converted = raw.copy(priceUsd = raw.priceUsd / divisor,
            high24h = raw.high24h / divisor, low24h = raw.low24h / divisor,
            volume24hUsd = raw.volume24hUsd / divisor,
            hourlyPrices = raw.hourlyPrices.map { it / divisor })
        return converted.takeIf { t ->
            t.change24hPct.isFinite() && t.volume24hUsd.isFinite() && t.volume24hUsd >= 0 &&
                t.low24h <= t.high24h && (t.hourlyPrices + listOf(t.priceUsd, t.high24h, t.low24h))
                    .all { it.isFinite() && it > 0 }
        }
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
