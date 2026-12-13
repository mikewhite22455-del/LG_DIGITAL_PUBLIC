package com.example.core

internal object KrakenBuyGuard {
    private val blocked = java.util.concurrent.ConcurrentHashMap<Pair<String, String>, Long>()

    fun quote(pair: String) = listOf("USDT", "USDC", "USD", "CAD", "EUR")
        .firstOrNull { pair.uppercase().endsWith(it) }

    fun requireUsdPricePair(pair: String) {
        require(quote(pair) == "USD") {
            "USD trigger or limit cannot be submitted on $pair. Verify the quote currency."
        }
    }

    fun funded(balance: Double, held: Double, quantity: Double, ask: Double): Boolean =
        balance.isFinite() && held.isFinite() && held >= 0 &&
            quantity.isFinite() && quantity > 0 && ask.isFinite() && ask > 0 &&
            quantity * ask <= (balance - held) * 0.95

    fun record(account: String, symbol: String, error: String, now: Long) {
        if (error.contains("trading restricted for", ignoreCase = true)) {
            blocked[account to symbol.uppercase()] = now + 86_400_000L
        }
    }

    fun restricted(account: String, symbol: String, now: Long) =
        now < (blocked[account to symbol.uppercase()] ?: 0L)
}
