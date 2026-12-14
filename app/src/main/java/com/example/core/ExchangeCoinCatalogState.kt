package com.example.core

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.domain.models.ConnectedExchange
import java.util.concurrent.ConcurrentHashMap

/**
 * Thread-safe registry of exact Kraken public API pair keys (populated from
 * https://api.kraken.com/0/public/AssetPairs) so every Kraken-listed coin resolves
 * its authentic OHLC, Ticker, and Depth pair key across Trade, Research, Backtest, and DCA.
 */
object KrakenPairRegistry {
    @Volatile private var explicitFiatMarkets = AutopilotQuoteCatalog()
    private val apiKeyBySymbol = ConcurrentHashMap<String, String>()
    private val pairPriorityBySymbol = ConcurrentHashMap<String, Int>()

    fun register(symbol: String, krakenApiPairKey: String, quote: String) {
        val cleanSym = normalize(symbol)
        val cleanKey = krakenApiPairKey.trim()
        if (cleanSym.isBlank() || cleanKey.isBlank()) return
        val prio = when (quote.uppercase()) {
            "USD" -> 4
            "USDT" -> 3
            "USDC" -> 2
            "EUR", "CAD" -> 1
            else -> 0
        }
        val prevPrio = pairPriorityBySymbol[cleanSym] ?: -1
        if (prio >= prevPrio) {
            apiKeyBySymbol[cleanSym] = cleanKey
            pairPriorityBySymbol[cleanSym] = prio
        }
    }

    /** For explicitly selected fiat routing; never substitute the default market. */
    internal fun resolveExactFiatPair(symbol: String, quote: String): String? =
        explicitFiatMarkets.resolve(symbol, quote)

    /** Replace the snapshot so a delisted pair cannot survive a successful refresh. */
    internal fun replaceOnlineFiatPairs(markets: AutopilotQuoteCatalog) {
        explicitFiatMarkets = markets
    }

    fun resolvePair(symbol: String): String {
        val cleanSym = normalize(symbol)
        apiKeyBySymbol[cleanSym]?.let { return it }
        CoinAssets.find(cleanSym)?.krakenPair?.let { return it }
        return "${cleanSym}USD"
    }

    fun hasRegistered(symbol: String): Boolean = apiKeyBySymbol.containsKey(normalize(symbol))

    private fun normalize(raw: String): String = raw.trim().uppercase()
        .removeSuffix("/USD")
        .removeSuffix("-USD")
        .removeSuffix("/USDT")
        .removeSuffix("-USDT")
        .let {
            when (it) {
                "XBT", "XXBT" -> "BTC"
                "XDG", "XXDG" -> "DOGE"
                else -> it
            }
        }
}

/**
 * Thread-safe registry of live official coin logo URLs (populated from CoinGecko,
 * Kraken, Coinbase, KuCoin, CoinCap, and SpotHQ cryptocurrency-icons fallback)
 * so CoinAvatar renders authentic cryptocurrency logos for every supported Kraken/exchange asset.
 */
object CoinLogoCache {
    private val urls = ConcurrentHashMap<String, String>()

    fun register(symbol: String, url: String?) {
        val cleanSym = normalizeSymbol(symbol)
        val cleanUrl = url?.trim().orEmpty()
        if (cleanSym.isNotBlank() && cleanUrl.startsWith("http")) {
            urls[cleanSym] = cleanUrl
        }
    }

    fun urlFor(symbol: String): String {
        val cleanSym = normalizeSymbol(symbol)
        return urls[cleanSym]
            ?: "https://assets.kraken.com/marketing/web/icons-uni-webp/s_${cleanSym.lowercase()}.webp?i=kds"
    }

    fun fallbackUrlsFor(symbol: String, explicitUrl: String? = null): List<String> {
        val cleanSym = normalizeSymbol(symbol)
        val lower = cleanSym.lowercase()
        return buildList {
            explicitUrl?.trim()?.takeIf { it.startsWith("http") }?.let { add(it) }
            urls[cleanSym]?.let { if (it !in this) add(it) }
            val krakenUrl = "https://assets.kraken.com/marketing/web/icons-uni-webp/s_${lower}.webp?i=kds"
            if (krakenUrl !in this) add(krakenUrl)
            val coincapUrl = "https://assets.coincap.io/assets/icons/${lower}@2x.png"
            if (coincapUrl !in this) add(coincapUrl)
            val spotHqUrl = "https://raw.githubusercontent.com/spothq/cryptocurrency-icons/master/128/color/${lower}.png"
            if (spotHqUrl !in this) add(spotHqUrl)
        }
    }

    fun cachedOfficialUrlOrNull(symbol: String): String? = urls[normalizeSymbol(symbol)]

    private fun normalizeSymbol(raw: String): String = raw.trim().uppercase()
        .removeSuffix("/USD")
        .removeSuffix("-USD")
        .removeSuffix("/USDT")
        .removeSuffix("-USDT")
        .let {
            when (it) {
                "XBT", "XXBT" -> "BTC"
                "XDG", "XXDG" -> "DOGE"
                else -> it
            }
        }
}

/**
 * Represents a live tradable cryptocurrency listed on Kraken, Coinbase, KuCoin, or Bitstamp.
 */
data class ExchangeListedCoin(
    val symbol: String,
    val name: String,
    val exchanges: List<String>,
    val primaryPair: String = "$symbol/USD",
    val logoUrl: String? = null
) {
    val exchangesLabel: String
        get() = exchanges.joinToString(" · ")

    val resolvedLogoUrl: String
        get() = logoUrl?.takeIf { it.isNotBlank() } ?: CoinLogoCache.urlFor(symbol)
}

data class ExchangeCoinCatalogSnapshot(
    val activeScopeLabel: String = "Kraken · Coinbase · KuCoin",
    val selectedFilter: ConnectedExchange = ConnectedExchange.ALL_CONNECTED,
    val attachedExchangeIds: List<String> = emptyList(),
    val coins: List<ExchangeListedCoin> = defaultSeedCoins(),
    val triExchangeCoins: List<ExchangeListedCoin> = defaultSeedCoins(),
    val krakenCount: Int = 0,
    val coinbaseCount: Int = 0,
    val kucoinCount: Int = 0,
    val isLoading: Boolean = false,
    val isLoadingTriExchange: Boolean = false,
    val lastUpdatedMs: Long = 0L,
    val triExchangeUpdatedMs: Long = 0L,
    val errorMessage: String? = null,
    val triExchangeError: String? = null
) {
    fun allKrakenEnabledSymbols(): List<String> {
        val ordered = LinkedHashSet<String>()
        CoinAssets.catalog.forEach { ordered.add(it.symbol.uppercase()) }
        triExchangeCoins.forEach { ordered.add(it.symbol.uppercase()) }
        coins.forEach { ordered.add(it.symbol.uppercase()) }
        return ordered.toList()
    }

    companion object {
        fun defaultSeedCoins(): List<ExchangeListedCoin> = CoinAssets.catalog.map { asset ->
            ExchangeListedCoin(
                symbol = asset.symbol,
                name = asset.name,
                exchanges = listOf("Kraken", "Coinbase", "KuCoin"),
                primaryPair = "${asset.symbol}/USD",
                logoUrl = CoinLogoCache.urlFor(asset.symbol)
            )
        }
    }
}

/**
 * App-wide Compose-observable catalog of EVERY tradable coin offered by Kraken, Coinbase,
 * KuCoin (and Bitstamp), read automatically by the Dashboard autocomplete search bar,
 * CoinDropdownSelector, and coin pickers across all screens.
 */
object ExchangeCoinCatalogStore {
    var snapshot by mutableStateOf(ExchangeCoinCatalogSnapshot())
        private set

    var onRequestRefresh: ((ConnectedExchange?) -> Unit)? = null
    var onRequestTriExchangeRefresh: (() -> Unit)? = null

    fun update(transform: (ExchangeCoinCatalogSnapshot) -> ExchangeCoinCatalogSnapshot) {
        snapshot = transform(snapshot)
    }

    fun requestRefresh(overrideExchange: ConnectedExchange? = null) {
        onRequestRefresh?.invoke(overrideExchange)
    }

    fun requestTriExchangeRefresh() {
        onRequestTriExchangeRefresh?.invoke()
    }
}
