package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val photoUrl: String? = null,
    val platform: String = "android",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "displayName" to displayName.trim().take(120).ifEmpty { "LG Trader" },
        "email" to email?.trim()?.take(200),
        "photoUrl" to photoUrl?.trim()?.take(512),
        "platform" to if (platform == "web") "web" else "android",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "displayName" to displayName.trim().take(120).ifEmpty { "LG Trader" },
        "email" to email?.trim()?.take(200),
        "photoUrl" to photoUrl?.trim()?.take(512),
        "platform" to if (platform == "web") "web" else "android",
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class CloudPortfolioSnapshot(
    @DocumentId val id: String = "",
    val userId: String = "",
    val cashUsd: Double = 10_000.0,
    val totalEquityUsd: Double = 10_000.0,
    val holdingsJson: String = "[]",
    val ordersJson: String = "[]",
    val volatilityThreshold: Long = 55L,
    val volatilityAlertEnabled: Boolean = true,
    val sourceDevice: String = "android",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "cashUsd" to cashUsd.coerceIn(0.0, 1_000_000_000.0),
        "totalEquityUsd" to totalEquityUsd.coerceIn(0.0, 1_000_000_000.0),
        "holdingsJson" to holdingsJson.take(32_000).ifBlank { "[]" },
        "ordersJson" to ordersJson.take(64_000).ifBlank { "[]" },
        "volatilityThreshold" to volatilityThreshold.coerceIn(1L, 99L),
        "volatilityAlertEnabled" to volatilityAlertEnabled,
        "sourceDevice" to sourceDevice.trim().take(40).ifEmpty { "android" },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "cashUsd" to cashUsd.coerceIn(0.0, 1_000_000_000.0),
        "totalEquityUsd" to totalEquityUsd.coerceIn(0.0, 1_000_000_000.0),
        "holdingsJson" to holdingsJson.take(32_000).ifBlank { "[]" },
        "ordersJson" to ordersJson.take(64_000).ifBlank { "[]" },
        "volatilityThreshold" to volatilityThreshold.coerceIn(1L, 99L),
        "volatilityAlertEnabled" to volatilityAlertEnabled,
        "sourceDevice" to sourceDevice.trim().take(40).ifEmpty { "android" },
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class CloudPriceAlert(
    @DocumentId val id: String = "",
    val userId: String = "",
    val symbol: String = "BTC",
    val direction: String = "ABOVE",
    val targetPriceUsd: Double = 0.0,
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    private fun normalizedDirection(): String = when (direction.trim().uppercase()) {
        "BELOW", "PCT_UP", "PCT_DOWN", "RSI_BELOW", "RSI_ABOVE" -> direction.trim().uppercase()
        else -> "ABOVE"
    }

    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "symbol" to symbol.trim().uppercase().take(16).ifEmpty { "BTC" },
        "direction" to normalizedDirection(),
        "targetPriceUsd" to targetPriceUsd.coerceIn(0.000001, 100_000_000.0),
        "enabled" to enabled,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "symbol" to symbol.trim().uppercase().take(16).ifEmpty { "BTC" },
        "direction" to normalizedDirection(),
        "targetPriceUsd" to targetPriceUsd.coerceIn(0.000001, 100_000_000.0),
        "enabled" to enabled,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class CloudStrategyRule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val symbol: String = "BTC",
    val dcaAmountUsd: Double = 250.0,
    val cadenceDays: Long = 7L,
    val trailingStopPct: Double = 8.0,
    val takeProfitPct: Double = 25.0,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "symbol" to symbol.trim().uppercase().take(16).ifEmpty { "BTC" },
        "dcaAmountUsd" to dcaAmountUsd.coerceIn(1.0, 1_000_000.0),
        "cadenceDays" to cadenceDays.coerceIn(1L, 90L),
        "trailingStopPct" to trailingStopPct.coerceIn(0.5, 80.0),
        "takeProfitPct" to takeProfitPct.coerceIn(1.0, 500.0),
        "active" to active,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "symbol" to symbol.trim().uppercase().take(16).ifEmpty { "BTC" },
        "dcaAmountUsd" to dcaAmountUsd.coerceIn(1.0, 1_000_000.0),
        "cadenceDays" to cadenceDays.coerceIn(1L, 90L),
        "trailingStopPct" to trailingStopPct.coerceIn(0.5, 80.0),
        "takeProfitPct" to takeProfitPct.coerceIn(1.0, 500.0),
        "active" to active,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class CloudWatchlist(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "Core Kraken",
    val symbolsCsv: String = "BTC,ETH,SOL,LINK",
    val pinnedToWidget: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedSymbols(): List<String> = symbolsCsv
        .split(",")
        .map { it.trim().uppercase() }
        .filter { it.isNotBlank() }
        .distinct()

    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "name" to name.trim().take(60).ifEmpty { "My Watchlist" },
        "symbolsCsv" to symbolsCsv.trim().take(2000),
        "pinnedToWidget" to pinnedToWidget,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "name" to name.trim().take(60).ifEmpty { "My Watchlist" },
        "symbolsCsv" to symbolsCsv.trim().take(2000),
        "pinnedToWidget" to pinnedToWidget,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
