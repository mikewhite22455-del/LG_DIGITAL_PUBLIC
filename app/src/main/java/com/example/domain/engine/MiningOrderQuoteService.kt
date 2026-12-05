package com.example.domain.engine

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Account-scoped mining order quote control plane.
 *
 * Live purchases are enabled as **authorized external checkout** to official NiceHash
 * marketplace / EasyMining URLs. Quotes use per-account idempotency, spend caps, expiry,
 * and audit logs. LG Digital does **not** call NiceHash private order / pool-switch /
 * withdrawal APIs.
 */
enum class MiningOrderQuoteStatus {
    QUOTED,
    REJECTED_CAP,
    REJECTED_INVALID,
    REJECTED_EXPIRED,
    EXECUTE_DISABLED,
    DUPLICATE_IDEMPOTENCY,
    CHECKOUT_READY
}

data class MiningOrderQuoteRequest(
    val accountId: String,
    val algorithm: String,
    val packageOrMarketId: String,
    val spendUsd: Double,
    val idempotencyKey: String,
    val currency: String = "USD"
)

data class MiningOrderQuote(
    val quoteId: String,
    val accountId: String,
    val algorithm: String,
    val packageOrMarketId: String,
    val spendUsd: Double,
    val currency: String,
    val idempotencyKey: String,
    val status: MiningOrderQuoteStatus,
    val createdAtMs: Long,
    val expiresAtMs: Long,
    val message: String,
    val officialBuyUrl: String
)

data class MiningOrderAuditEntry(
    val atMs: Long,
    val accountId: String,
    val quoteId: String,
    val action: String,
    val detail: String
)

object MiningOrderQuoteService {
    /** Authorized: open official NiceHash checkout after quote + spend-cap checks. */
    const val LIVE_PURCHASES_ENABLED: Boolean = true

    const val DEFAULT_DAILY_SPEND_CAP_USD: Double = 250.0
    const val QUOTE_TTL_MS: Long = 5 * 60_000L
    const val NICEHASH_MARKETPLACE_URL: String = "https://www.nicehash.com/my/marketplace"
    const val NICEHASH_EASYMINING_URL: String = "https://www.nicehash.com/my/easymining"

    private val quotesByIdempotency = ConcurrentHashMap<Pair<String, String>, MiningOrderQuote>()
    private val spentTodayUsdByAccount = ConcurrentHashMap<String, Double>()
    private val auditLog = mutableListOf<MiningOrderAuditEntry>()

    @Synchronized
    fun resetForTests() {
        quotesByIdempotency.clear()
        spentTodayUsdByAccount.clear()
        auditLog.clear()
    }

    @Synchronized
    fun auditEntries(): List<MiningOrderAuditEntry> = auditLog.toList()

    fun spentTodayUsd(accountId: String): Double = spentTodayUsdByAccount[accountId.trim()] ?: 0.0

    @Synchronized
    fun createQuote(
        request: MiningOrderQuoteRequest,
        nowMs: Long = System.currentTimeMillis(),
        dailySpendCapUsd: Double = DEFAULT_DAILY_SPEND_CAP_USD
    ): MiningOrderQuote {
        val account = request.accountId.trim()
        val idem = request.idempotencyKey.trim()
        if (account.isEmpty() || idem.isEmpty() || request.algorithm.isBlank() ||
            !request.spendUsd.isFinite() || request.spendUsd <= 0.0
        ) {
            return reject(
                request = request,
                status = MiningOrderQuoteStatus.REJECTED_INVALID,
                message = "Invalid quote request",
                nowMs = nowMs
            )
        }

        val algorithm = request.algorithm.trim()
        val market = request.packageOrMarketId.trim().ifBlank { "marketplace" }
        val currency = request.currency.trim().uppercase().ifBlank { "USD" }
        val key = account to idem
        quotesByIdempotency.entries.removeIf { it.value.expiresAtMs <= nowMs }
        quotesByIdempotency[key]?.let { existing ->
            if (existing.algorithm != algorithm || existing.packageOrMarketId != market ||
                existing.spendUsd != request.spendUsd || existing.currency != currency
            ) {
                return reject(request, MiningOrderQuoteStatus.REJECTED_INVALID, "Quote inputs changed", nowMs)
            }
            audit(account, existing.quoteId, "DUPLICATE_IDEMPOTENCY", "Returned existing quote", nowMs)
            return existing.copy(status = MiningOrderQuoteStatus.DUPLICATE_IDEMPOTENCY)
        }

        val spent = spentTodayUsdByAccount[account] ?: 0.0
        if (spent + request.spendUsd > dailySpendCapUsd) {
            return reject(
                request = request,
                status = MiningOrderQuoteStatus.REJECTED_CAP,
                message = "Spend cap exceeded (cap $$dailySpendCapUsd / day)",
                nowMs = nowMs
            )
        }

        val buyUrl = if (market.contains("easy", ignoreCase = true)) {
            NICEHASH_EASYMINING_URL
        } else {
            niceHashMarketplaceUrlForAlgo(algorithm)
        }

        val quote = MiningOrderQuote(
            quoteId = "mq_${UUID.randomUUID().toString().replace("-", "").take(16)}",
            accountId = account,
            algorithm = algorithm,
            packageOrMarketId = market,
            spendUsd = request.spendUsd,
            currency = currency,
            idempotencyKey = idem,
            status = MiningOrderQuoteStatus.QUOTED,
            createdAtMs = nowMs,
            expiresAtMs = nowMs + QUOTE_TTL_MS,
            message = "Quote reserved. Execute to open authorized NiceHash checkout (spend caps apply).",
            officialBuyUrl = buyUrl
        )
        quotesByIdempotency[key] = quote
        audit(account, quote.quoteId, "QUOTED", "spend=${request.spendUsd} ${quote.currency}", nowMs)
        return quote
    }

    @Synchronized
    fun executeQuote(
        quoteId: String,
        accountId: String,
        nowMs: Long = System.currentTimeMillis(),
        dailySpendCapUsd: Double = DEFAULT_DAILY_SPEND_CAP_USD
    ): MiningOrderQuote {
        val account = accountId.trim()
        quotesByIdempotency.entries.removeIf {
            it.value.expiresAtMs <= nowMs && it.value.status != MiningOrderQuoteStatus.CHECKOUT_READY
        }

        val quote = quotesByIdempotency.values.firstOrNull {
            it.quoteId == quoteId && it.accountId == account
        } ?: return MiningOrderQuote(
            quoteId = quoteId,
            accountId = account,
            algorithm = "",
            packageOrMarketId = "",
            spendUsd = 0.0,
            currency = "USD",
            idempotencyKey = "",
            status = MiningOrderQuoteStatus.REJECTED_INVALID,
            createdAtMs = nowMs,
            expiresAtMs = nowMs,
            message = "Unknown quote",
            officialBuyUrl = NICEHASH_MARKETPLACE_URL
        )

        if (quote.status == MiningOrderQuoteStatus.CHECKOUT_READY) {
            audit(account, quoteId, "DUPLICATE_EXECUTE", "Idempotent checkout replay", nowMs)
            return quote
        }

        if (!LIVE_PURCHASES_ENABLED) {
            val disabled = quote.copy(
                status = MiningOrderQuoteStatus.EXECUTE_DISABLED,
                message = "Live hashpower purchases disabled pending business approval. Use official NiceHash links."
            )
            audit(account, quoteId, "EXECUTE_DISABLED", disabled.message, nowMs)
            return disabled
        }

        if (nowMs > quote.expiresAtMs) {
            val expired = quote.copy(
                status = MiningOrderQuoteStatus.REJECTED_EXPIRED,
                message = "Quote expired — create a fresh quote before checkout"
            )
            quotesByIdempotency[account to quote.idempotencyKey] = expired
            audit(account, quoteId, "REJECTED_EXPIRED", expired.message, nowMs)
            return expired
        }

        val spent = spentTodayUsdByAccount[account] ?: 0.0
        if (spent + quote.spendUsd > dailySpendCapUsd) {
            val capped = quote.copy(
                status = MiningOrderQuoteStatus.REJECTED_CAP,
                message = "Spend cap exceeded (cap $$dailySpendCapUsd / day)"
            )
            audit(account, quoteId, "REJECTED_CAP", capped.message, nowMs)
            return capped
        }

        spentTodayUsdByAccount[account] = spent + quote.spendUsd
        val ready = quote.copy(
            status = MiningOrderQuoteStatus.CHECKOUT_READY,
            message = "Checkout authorized. Complete purchase on official NiceHash — LG does not place private API orders."
        )
        quotesByIdempotency[account to quote.idempotencyKey] = ready
        audit(
            account,
            quoteId,
            "CHECKOUT_READY",
            "spend=${quote.spendUsd} ${quote.currency} url=${ready.officialBuyUrl}",
            nowMs
        )
        return ready
    }

    fun niceHashMarketplaceUrlForAlgo(algorithm: String): String {
        val slug = algorithm.trim().lowercase().replace(Regex("[^a-z0-9]+"), "")
        return if (slug.isBlank()) NICEHASH_MARKETPLACE_URL else "https://www.nicehash.com/marketplace/$slug"
    }

    private fun reject(
        request: MiningOrderQuoteRequest,
        status: MiningOrderQuoteStatus,
        message: String,
        nowMs: Long
    ): MiningOrderQuote {
        val quote = MiningOrderQuote(
            quoteId = "mq_reject_${nowMs}",
            accountId = request.accountId,
            algorithm = request.algorithm,
            packageOrMarketId = request.packageOrMarketId,
            spendUsd = request.spendUsd,
            currency = request.currency,
            idempotencyKey = request.idempotencyKey,
            status = status,
            createdAtMs = nowMs,
            expiresAtMs = nowMs,
            message = message,
            officialBuyUrl = NICEHASH_MARKETPLACE_URL
        )
        audit(request.accountId, quote.quoteId, status.name, message, nowMs)
        return quote
    }

    @Synchronized
    private fun audit(accountId: String, quoteId: String, action: String, detail: String, nowMs: Long) {
        auditLog.add(
            MiningOrderAuditEntry(
                atMs = nowMs,
                accountId = accountId,
                quoteId = quoteId,
                action = action,
                detail = detail
            )
        )
        if (auditLog.size > 500) {
            auditLog.removeAt(0)
        }
    }
}
