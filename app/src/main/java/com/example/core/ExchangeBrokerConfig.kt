package com.example.core

import com.example.BuildConfig
import java.util.UUID

/**
 * Optional, BuildConfig-driven Exchange Broker / Partner Attribution tags.
 *
 * When left as `*_PLACEHOLDER` in `.env.example`, every helper returns null / standard order IDs
 * so live orders behave identically with zero extra fields. Once an exchange approves an official
 * Broker ID or Partner Key, add it to AI Studio Secrets (`.env`) with zero Kotlin code changes.
 */
object ExchangeBrokerConfig {

    private val SAFE_TAG_REGEX = Regex("^[A-Za-z0-9_-]{2,24}$")
    private val NUMERIC_USERREF_REGEX = Regex("^\\d{1,9}$")

    private fun sanitizeTag(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isBlank() || trimmed.contains("PLACEHOLDER", ignoreCase = true) || trimmed.contains("DEFAULT_VALUE", ignoreCase = true)) {
            return null
        }
        return trimmed.takeIf { SAFE_TAG_REGEX.matches(it) }
    }

    private fun sanitizeSecret(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isBlank() || trimmed.contains("PLACEHOLDER", ignoreCase = true) || trimmed.contains("DEFAULT_VALUE", ignoreCase = true)) {
            return null
        }
        if (trimmed.contains('\r') || trimmed.contains('\n')) return null
        return trimmed
    }

    val krakenBrokerId: String?
        get() = sanitizeTag(BuildConfig.KRAKEN_BROKER_ID)

    /** Kraken `AddOrder` accepts an optional signed 32-bit integer `userref` for partner/builder tagging. */
    val krakenNumericUserRef: String?
        get() = krakenBrokerId?.takeIf { NUMERIC_USERREF_REGEX.matches(it) }

    val coinbaseBrokerId: String?
        get() = sanitizeTag(BuildConfig.COINBASE_BROKER_ID)

    val kucoinBrokerPartner: String?
        get() = sanitizeTag(BuildConfig.KUCOIN_BROKER_PARTNER)

    val kucoinBrokerKey: String?
        get() = sanitizeSecret(BuildConfig.KUCOIN_BROKER_KEY)

    val binanceBrokerId: String?
        get() = sanitizeTag(BuildConfig.BINANCE_BROKER_ID)

    val geminiBrokerId: String?
        get() = sanitizeTag(BuildConfig.GEMINI_BROKER_ID)

    fun userAgent(brokerId: String?): String =
        if (brokerId != null) "LGDigital-Android/${BuildConfig.VERSION_NAME} (Broker/$brokerId)" else "LGDigital-Android/${BuildConfig.VERSION_NAME}"

    fun coinbaseClientOrderId(): String {
        val uuid = UUID.randomUUID().toString()
        val tag = coinbaseBrokerId ?: return uuid
        return "$tag-$uuid".take(64)
    }

    fun kucoinClientOid(): String {
        val uuid = UUID.randomUUID().toString().replace("-", "")
        val tag = kucoinBrokerPartner ?: return UUID.randomUUID().toString()
        return "$tag-$uuid".take(40)
    }

    /**
     * Binance Link / Broker Program identifies attributed spot orders via `newClientOrderId`
     * starting with `x-<BROKER_ID>` (max 36 chars, alphanumeric/underscore/hyphen).
     */
    fun binanceLinkClientOrderId(): String? {
        val tag = binanceBrokerId ?: return null
        val suffix = UUID.randomUUID().toString().replace("-", "").take(16)
        return "x-$tag$suffix".take(36)
    }

    fun geminiClientOrderId(): String {
        val prefix = geminiBrokerId ?: "lgd"
        val suffix = UUID.randomUUID().toString().replace("-", "").take(12)
        return "$prefix-$suffix".take(36)
    }
}
