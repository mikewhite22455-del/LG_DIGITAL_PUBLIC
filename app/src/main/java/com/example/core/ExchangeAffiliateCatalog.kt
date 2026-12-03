package com.example.core

import com.example.BuildConfig

data class ExchangeAffiliatePartner(
    val exchangeId: String,
    val displayName: String,
    val tagline: String,
    val keyScopeHint: String,
    val officialSignupUrl: String,
    val configuredAffiliateUrl: String
) {
    /**
     * Returns the approved affiliate link if configured in Secrets / BuildConfig (must be https:// and not a placeholder),
     * otherwise cleanly falls back to the exchange's official registration page.
     */
    val signupUrl: String
        get() {
            val candidate = configuredAffiliateUrl.trim()
            val isValidAffiliate = candidate.startsWith("https://", ignoreCase = true) &&
                !candidate.contains("PLACEHOLDER", ignoreCase = true)
            return if (isValidAffiliate) candidate else officialSignupUrl
        }

    val isAffiliateActive: Boolean
        get() = signupUrl != officialSignupUrl
}

object ExchangeAffiliateCatalog {

    const val DISCLOSURE_TEXT: String =
        "Partner Disclosure: Some exchange signup links may be affiliate links. LG Digital may earn a referral commission at no extra cost to you. Always create trade-only API keys with Withdrawals disabled."

    val partners: List<ExchangeAffiliatePartner> = listOf(
        ExchangeAffiliatePartner(
            exchangeId = "kraken",
            displayName = "Kraken Pro",
            tagline = "Supports Native Stop-Loss · CAD & USD Spot",
            keyScopeHint = "Query + Create/Cancel Orders · Withdrawals OFF",
            officialSignupUrl = "https://www.kraken.com/sign-up",
            configuredAffiliateUrl = BuildConfig.KRAKEN_AFFILIATE_URL
        ),
        ExchangeAffiliatePartner(
            exchangeId = "coinbase",
            displayName = "Coinbase Advanced",
            tagline = "Deep USD Liquidity · Regulated North American Venue",
            keyScopeHint = "View + Spot Trade · Transfers OFF",
            officialSignupUrl = "https://www.coinbase.com/signup",
            configuredAffiliateUrl = BuildConfig.COINBASE_AFFILIATE_URL
        ),
        ExchangeAffiliatePartner(
            exchangeId = "kucoin",
            displayName = "KuCoin Spot",
            tagline = "700+ Altcoins Including KAS · Global Spot Pairs",
            keyScopeHint = "General + Spot Trade · Withdrawals OFF",
            officialSignupUrl = "https://www.kucoin.com/ucenter/signup",
            configuredAffiliateUrl = BuildConfig.KUCOIN_AFFILIATE_URL
        ),
        ExchangeAffiliatePartner(
            exchangeId = "bitstamp",
            displayName = "Bitstamp",
            tagline = "Long-Running Regulated Exchange · USD & EUR Spot",
            keyScopeHint = "Balance + Market Orders · Withdrawals OFF",
            officialSignupUrl = "https://www.bitstamp.net/onboarding/register/account-type",
            configuredAffiliateUrl = BuildConfig.BITSTAMP_AFFILIATE_URL
        ),
        ExchangeAffiliatePartner(
            exchangeId = "binance",
            displayName = "Binance Spot",
            tagline = "High Global Volume · Tight USDT/USDC Spreads",
            keyScopeHint = "Read + Spot Trading · Withdrawals OFF",
            officialSignupUrl = "https://accounts.binance.com/register",
            configuredAffiliateUrl = BuildConfig.BINANCE_AFFILIATE_URL
        ),
        ExchangeAffiliatePartner(
            exchangeId = "gemini",
            displayName = "Gemini",
            tagline = "US & Canada Regulated Spot · SOC 2 Custody",
            keyScopeHint = "Auditor + Trader Scope · Fund Management OFF",
            officialSignupUrl = "https://exchange.gemini.com/register",
            configuredAffiliateUrl = BuildConfig.GEMINI_AFFILIATE_URL
        )
    )

    fun forExchange(exchangeId: String): ExchangeAffiliatePartner? {
        val norm = exchangeId.trim().lowercase()
        return partners.firstOrNull { it.exchangeId == norm }
    }
}
