package com.example.domain.engine

/**
 * Maps NiceHash algorithms / tickers to coin icon URLs (jsDelivr cryptocurrency-icons).
 * Used so each scanner row shows the matching coin beside its algorithm.
 */
object NiceHashCoinIcons {
    private const val CDN =
        "https://cdn.jsdelivr.net/gh/spothq/cryptocurrency-icons@master/32/color"

    private val algoToSymbol = mapOf(
        "SHA256" to "btc",
        "SHA256ASICBOOST" to "btc",
        "SCRYPT" to "ltc",
        "KAWPOW" to "rvn",
        "RANDOMX" to "xmr",
        "RANDOMXMONERO" to "xmr",
        "KHEAVYHASH" to "kas",
        "EQUIHASH" to "zec",
        "ZELHASH" to "flux",
        "DAGGERHASHIMOTO" to "eth",
        "ETCHASH" to "etc",
        "AUTOLYKOS" to "erg",
        "OCTOPUS" to "cfx",
        "NEOSCRYPT" to "ftc",
        "X16RV2" to "rvn",
        "BEAMV3" to "beam",
        "GRINCUCKATOO32" to "grin",
        "EAGLESONG" to "ckb",
        "HANDSHAKE" to "hns"
    )

    private val tickerToSymbol = mapOf(
        "BTC" to "btc",
        "LTC" to "ltc",
        "DOGE" to "doge",
        "LTC/DOGE" to "ltc",
        "XMR" to "xmr",
        "RVN" to "rvn",
        "KAS" to "kas",
        "ZEC" to "zec",
        "ETC" to "etc",
        "ERG" to "erg",
        "CFX" to "cfx",
        "FLUX" to "flux",
        "ETH" to "eth"
    )

    fun symbolFor(algorithm: String?, ticker: String? = null): String {
        val fromTicker = ticker?.uppercase()?.let { tickerToSymbol[it] }
        if (fromTicker != null) return fromTicker
        val key = algorithm?.uppercase()?.replace(" ", "")?.replace("/", "") ?: return "btc"
        return algoToSymbol[key] ?: "btc"
    }

    /** Uppercase ticker for CoinAvatar / row labels (e.g. BTC, LTC, KAS). */
    fun displayTicker(algorithm: String?, ticker: String? = null): String {
        val raw = ticker?.trim().orEmpty()
        if (raw.isNotBlank()) {
            return raw.substringBefore("/").uppercase()
        }
        return symbolFor(algorithm, ticker).uppercase()
    }

    fun iconUrl(algorithm: String?, ticker: String? = null): String {
        val symbol = symbolFor(algorithm, ticker)
        return "$CDN/$symbol.png"
    }

    fun marketplaceBuyUrl(algorithm: String?): String {
        val slug = algorithm.orEmpty()
            .trim()
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "")
        return if (slug.isBlank()) {
            "https://www.nicehash.com/my/marketplace"
        } else {
            "https://www.nicehash.com/marketplace/$slug"
        }
    }
}
