package com.example.domain.engine

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Account-scoped mining order quote control plane.
 *
 * LIVE hashpower purchases stay hard-disabled ([LIVE_PURCHASES_ENABLED] = false)
 * pending separate business, KYB, payment, and regulatory approval.
 * Quotes, idempotency keys, spending caps, and audit logs are recorded so a future
 * enablement path is safe — execute always returns DISABLED.
 */
enum class MiningOrderQuoteStatus {
    QUOTED,
    REJECTED_CAP,
    REJECTED_INVALID,
    EXECUTE_DISABLED,
    DUPLICATE_IDEMPOTENCY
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
    /** Hard gate — do not flip without separate product/legal authorization. */
    const val LIVE_PURCHASES_ENABLED: Boolean = false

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
            message = "Quote reserved. Live purchases disabled — open NiceHash officially to buy.",
            officialBuyUrl = if (request.packageOrMarketId.contains("easy", ignoreCase = true)) {
                NICEHASH_EASYMINING_URL
            } else {
                NICEHASH_MARKETPLACE_URL
            }
        )
        quotesByIdempotency[key] = quote
        audit(account, quote.quoteId, "QUOTED", "spend=${request.spendUsd} ${quote.currency}", nowMs)
        return quote
    }

    fun executeQuote(
        quoteId: String,
        accountId: String,
        nowMs: Long = System.currentTimeMillis()
    ): MiningOrderQuote {
        val quote = quotesByIdempotency.values.firstOrNull {
            it.quoteId == quoteId && it.accountId == accountId.trim() && it.expiresAtMs > nowMs
        } ?: return MiningOrderQuote(
            quoteId = quoteId,
            accountId = accountId,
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

        // Hard refuse — never place marketplace orders from LG Digital.
        val disabled = quote.copy(
            status = MiningOrderQuoteStatus.EXECUTE_DISABLED,
            message = if (!LIVE_PURCHASES_ENABLED) {
                "Live hashpower purchases disabled pending business approval. Use official NiceHash links."
            } else {
                "Execution path not authorized in this build."
            }
        )
        audit(accountId, quoteId, "EXECUTE_DISABLED", disabled.message, nowMs)
        return disabled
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
