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
        ),
        ExchangeAffiliatePartner(
            exchangeId = "ndax",
            displayName = "NDAX Canada",
            tagline = "FINTRAC-Registered CAD Spot · 0.2% Flat Fee · Interac",
            keyScopeHint = "User ID + Trade API Key · Withdrawals OFF",
            officialSignupUrl = "https://ndax.io/",
            configuredAffiliateUrl = BuildConfig.NDAX_AFFILIATE_URL
        ),
        ExchangeAffiliatePartner(
            exchangeId = "dydx",
            displayName = "dYdX v4",
            tagline = "Decentralized Perpetuals Chain · Non-Custodial Wallet Sync",
            keyScopeHint = "Public dydx1... Address Only · Never Share Seed Phrases",
            officialSignupUrl = "https://dydx.trade/",
            configuredAffiliateUrl = BuildConfig.DYDX_AFFILIATE_URL
        )
    ).filter { it.exchangeId in setOf("kraken", "coinbase", "ndax") }

    fun forExchange(exchangeId: String): ExchangeAffiliatePartner? {
        val norm = exchangeId.trim().lowercase()
        return partners.firstOrNull { it.exchangeId == norm }
    }

    const val ECOSYSTEM_DISCLOSURE_TEXT: String =
        "Partner Disclosure: Some tax software and hardware wallet links may be affiliate links. LG Digital may earn a commission at no extra cost to you. Not tax or financial advice."

    val taxPartners: List<EcosystemAffiliatePartner> = listOf(
        EcosystemAffiliatePartner(
            id = "koinly",
            category = PartnerCategory.CRYPTO_TAX,
            displayName = "Koinly",
            badge = "CRA & IRS",
            tagline = "Import your LG Digital CSV for Canada (CRA) & US tax reports",
            officialUrl = "https://koinly.io/",
            configuredAffiliateUrl = BuildConfig.KOINLY_AFFILIATE_URL
        ),
        EcosystemAffiliatePartner(
            id = "cointracker",
            category = PartnerCategory.CRYPTO_TAX,
            displayName = "CoinTracker",
            badge = "AUTO CSV",
            tagline = "Track capital gains & tax-loss harvesting across exchanges",
            officialUrl = "https://www.cointracker.io/",
            configuredAffiliateUrl = BuildConfig.COINTRACKER_AFFILIATE_URL
        ),
        EcosystemAffiliatePartner(
            id = "awaken",
            category = PartnerCategory.CRYPTO_TAX,
            displayName = "Awaken Tax",
            badge = "SPOT + DEFI",
            tagline = "Clean CSV & on-chain tax filing built for active crypto traders",
            officialUrl = "https://awaken.tax/",
            configuredAffiliateUrl = BuildConfig.AWAKEN_AFFILIATE_URL
        )
    )

    val walletPartners: List<EcosystemAffiliatePartner> = listOf(
        EcosystemAffiliatePartner(
            id = "ledger",
            category = PartnerCategory.HARDWARE_WALLET,
            displayName = "Ledger",
            badge = "COLD STORAGE",
            tagline = "Move long-term trading profits off exchanges into offline hardware custody",
            officialUrl = "https://shop.ledger.com/",
            configuredAffiliateUrl = BuildConfig.LEDGER_AFFILIATE_URL
        ),
        EcosystemAffiliatePartner(
            id = "trezor",
            category = PartnerCategory.HARDWARE_WALLET,
            displayName = "Trezor",
            badge = "OPEN SOURCE",
            tagline = "Open-source Bitcoin & multi-asset hardware wallets for self-custody",
            officialUrl = "https://trezor.io/",
            configuredAffiliateUrl = BuildConfig.TREZOR_AFFILIATE_URL
        )
    )

    const val MINING_DISCLOSURE_TEXT: String =
        "Partner Disclosure: Some mining pool and ASIC colocation hosting links may be affiliate partner links. LG Digital may earn a referral fee at no extra cost to you. Mining yields depend on network difficulty, coin price, and power rates."

    val miningPoolPartners: List<EcosystemAffiliatePartner> = listOf(
        EcosystemAffiliatePartner(
            id = "f2pool",
            category = PartnerCategory.MINING_POOL,
            displayName = "F2Pool",
            badge = "BTC · KAS · LTC",
            tagline = "Leading multi-coin PoW pool supporting Bitcoin, Kaspa, and merged LTC+DOGE",
            officialUrl = "https://www.f2pool.com/",
            configuredAffiliateUrl = BuildConfig.F2POOL_AFFILIATE_URL
        ),
        EcosystemAffiliatePartner(
            id = "viabtc",
            category = PartnerCategory.MINING_POOL,
            displayName = "ViaBTC",
            badge = "AUTO-PAYOUTS",
            tagline = "Hourly payouts, merged LTC/DOGE mining, and instant auto-conversion tools",
            officialUrl = "https://www.viabtc.com/",
            configuredAffiliateUrl = "https://www.viabtc.com/signup?refer=2383321"
        ),
        EcosystemAffiliatePartner(
            id = "braiins",
            category = PartnerCategory.MINING_POOL,
            displayName = "Braiins Pool",
            badge = "0% W/ OS+",
            tagline = "Original Bitcoin mining pool with Braiins OS+ autotuning firmware support",
            officialUrl = "https://braiins.com/pool",
            configuredAffiliateUrl = BuildConfig.BRAIINS_AFFILIATE_URL
        ),
        EcosystemAffiliatePartner(
            id = "luxor",
            category = PartnerCategory.MINING_POOL,
            displayName = "Luxor Mining & LuxOS",
            badge = "NORTH AMERICA",
            tagline = "North American FPPS Bitcoin & Kaspa pool with LuxOS efficiency firmware",
            officialUrl = "https://luxor.tech/",
            configuredAffiliateUrl = BuildConfig.LUXOR_AFFILIATE_URL
        ),
        EcosystemAffiliatePartner(
            id = "nicehash",
            category = PartnerCategory.MINING_POOL,
            displayName = "NiceHash",
            badge = "BTC PAYOUTS",
            tagline = "Global hashpower marketplace & QuickMiner/ASIC auto-switching paid in BTC every 4h",
            officialUrl = "https://www.nicehash.com/",
            configuredAffiliateUrl = BuildConfig.NICEHASH_AFFILIATE_URL
        ),
        EcosystemAffiliatePartner(
            id = "hiveos",
            category = PartnerCategory.MINING_POOL,
            displayName = "HiveOS Fleet Manager",
            badge = "ASIC & GPU OS",
            tagline = "Remote farm monitoring, watchdog reboots, and bulk ASIC firmware updates",
            officialUrl = "https://hiveon.com/os/",
            configuredAffiliateUrl = BuildConfig.HIVEOS_AFFILIATE_URL
        )
    )

    val asicHostingPartners: List<EcosystemAffiliatePartner> = listOf(
        EcosystemAffiliatePartner(
            id = "compass_mining",
            category = PartnerCategory.ASIC_HOSTING,
            displayName = "Compass Mining",
            badge = "TURNKEY HOSTING",
            tagline = "Colocate ASIC miners in North American facilities without home 240V wiring",
            officialUrl = "https://compassmining.io/",
            configuredAffiliateUrl = BuildConfig.COMPASS_MINING_AFFILIATE_URL
        ),
        EcosystemAffiliatePartner(
            id = "simple_mining",
            category = PartnerCategory.ASIC_HOSTING,
            displayName = "Simple Mining",
            badge = "MANAGED US POWER",
            tagline = "Low-rate US ASIC colocation with hands-off repair warranty and remote monitoring",
            officialUrl = "https://simplemining.io/",
            configuredAffiliateUrl = BuildConfig.SIMPLE_MINING_AFFILIATE_URL
        ),
        EcosystemAffiliatePartner(
            id = "dcentral",
            category = PartnerCategory.ASIC_HOSTING,
            displayName = "D-Central Technologies",
            badge = "CANADA · REPAIRS",
            tagline = "Canadian Bitaxe home miners, space-heater kits, and professional ASIC repairs",
            officialUrl = "https://d-central.tech/",
            configuredAffiliateUrl = BuildConfig.DCENTRAL_AFFILIATE_URL
        )
    )

    const val SECURITY_ONRAMP_DISCLOSURE_TEXT: String =
        "Partner Disclosure: Some Canadian on-ramp, hardware security, VPN, and charting links may be affiliate partner links. LG Digital may earn a commission at no extra cost to you. Not financial or legal advice."

    val canadianOnRampPartners: List<EcosystemAffiliatePartner> = listOf(
        EcosystemAffiliatePartner(
            id = "ndax",
            category = PartnerCategory.CANADIAN_ONRAMP,
            displayName = "NDAX (Canada)",
            badge = "INTERAC · 0.2%",
            tagline = "Canadian FINTRAC-registered CAD exchange with Interac e-Transfer funding",
            officialUrl = "https://ndax.io/",
            configuredAffiliateUrl = BuildConfig.NDAX_AFFILIATE_URL
        ),
        EcosystemAffiliatePartner(
            id = "bull_bitcoin",
            category = PartnerCategory.CANADIAN_ONRAMP,
            displayName = "Bull Bitcoin",
            badge = "NON-CUSTODIAL CAD",
            tagline = "Canadian non-custodial Bitcoin brokerage — buy with Interac straight to cold storage",
            officialUrl = "https://www.bullbitcoin.com/",
            configuredAffiliateUrl = BuildConfig.BULL_BITCOIN_AFFILIATE_URL
        ),
        EcosystemAffiliatePartner(
            id = "newton",
            category = PartnerCategory.CANADIAN_ONRAMP,
            displayName = "Newton Crypto",
            badge = "CANADA · CAD",
            tagline = "Regulated Canadian CAD on-ramp with fast Interac e-Transfer deposits and withdrawals",
            officialUrl = "https://www.newton.co/",
            configuredAffiliateUrl = BuildConfig.NEWTON_AFFILIATE_URL
        )
    )

    val opsecPartners: List<EcosystemAffiliatePartner> = listOf(
        EcosystemAffiliatePartner(
            id = "coldcard",
            category = PartnerCategory.OPSEC_SECURITY,
            displayName = "Coinkite Coldcard",
            badge = "AIR-GAPPED BTC",
            tagline = "Canadian-engineered air-gapped Bitcoin hardware signer and Seedplate steel backups",
            officialUrl = "https://store.coinkite.com/",
            configuredAffiliateUrl = BuildConfig.COLDCARD_AFFILIATE_URL
        ),
        EcosystemAffiliatePartner(
            id = "tangem",
            category = PartnerCategory.OPSEC_SECURITY,
            displayName = "Tangem Wallet",
            badge = "NFC COLD CARD",
            tagline = "Tap-to-sign NFC hardware wallet cards with EAL6+ secure chip for mobile self-custody",
            officialUrl = "https://tangem.com/",
            configuredAffiliateUrl = BuildConfig.TANGEM_AFFILIATE_URL
        ),
        EcosystemAffiliatePartner(
            id = "yubikey",
            category = PartnerCategory.OPSEC_SECURITY,
            displayName = "Yubico YubiKey",
            badge = "HARDWARE 2FA",
            tagline = "Phishing-resistant FIDO2 hardware 2FA to lock down your Kraken, Coinbase & email logins",
            officialUrl = "https://www.yubico.com/",
            configuredAffiliateUrl = BuildConfig.YUBIKEY_AFFILIATE_URL
        ),
        EcosystemAffiliatePartner(
            id = "proton_vpn",
            category = PartnerCategory.OPSEC_SECURITY,
            displayName = "Proton VPN",
            badge = "SWISS OPSEC",
            tagline = "Open-source, audited Swiss VPN to protect API management sessions on public Wi-Fi",
            officialUrl = "https://protonvpn.com/",
            configuredAffiliateUrl = BuildConfig.PROTON_VPN_AFFILIATE_URL
        )
    )

    val chartingPartners: List<EcosystemAffiliatePartner> = listOf(
        EcosystemAffiliatePartner(
            id = "tradingview",
            category = PartnerCategory.CHARTING_DATA,
            displayName = "TradingView Pro",
            badge = "PRO CHARTING",
            tagline = "Multi-timeframe technical charting, Pine Script alerts, and deep crypto market screeners",
            officialUrl = "https://www.tradingview.com/",
            configuredAffiliateUrl = BuildConfig.TRADINGVIEW_AFFILIATE_URL
        )
    )
}

enum class PartnerCategory {
    CRYPTO_TAX,
    HARDWARE_WALLET,
    MINING_POOL,
    ASIC_HOSTING,
    CANADIAN_ONRAMP,
    OPSEC_SECURITY,
    CHARTING_DATA
}

data class EcosystemAffiliatePartner(
    val id: String,
    val category: PartnerCategory,
    val displayName: String,
    val badge: String,
    val tagline: String,
    val officialUrl: String,
    val configuredAffiliateUrl: String
) {
    val targetUrl: String
        get() {
            val candidate = configuredAffiliateUrl.trim()
            val isValidAffiliate = candidate.startsWith("https://", ignoreCase = true) &&
                !candidate.contains("PLACEHOLDER", ignoreCase = true)
            return if (isValidAffiliate) candidate else officialUrl
        }

    val isAffiliateActive: Boolean
        get() = targetUrl != officialUrl
}
