package com.example.domain.engine

import java.io.File
import java.util.UUID
import org.json.JSONObject

/**
 * Device-wide guard for Kraken spot market submissions. The filename is the intent,
 * so even a crash before the exchange returns an ID leaves the symbol blocked.
 * All callers share the app process and cycle gate. No account secrets on disk.
 */
class KrakenMarketJournal(root: File) {
    private val dir = File(root, "kraken-market-pending")
    private companion object { val lock = Any() }

    fun pending(): List<String> = synchronized(lock) {
        check(dir.isDirectory || dir.mkdirs() || dir.isDirectory) { "Order journal unavailable." }
        checkNotNull(dir.list()) { "Cannot read order journal." }.sorted()
    }

    fun checkClear(symbol: String, buy: Boolean) {
        require(symbol.matches(Regex("[A-Z0-9]{2,10}")))
        val blocked = pending().firstOrNull { buy || it.substringBefore('-') == symbol }
        check(blocked == null) {
            "Unresolved Kraken ${blocked?.substringBefore('-', "")} order. Check Trade → Analytics before retrying."
        }
    }

    fun reserve(symbol: String, buy: Boolean): String = synchronized(lock) {
        checkClear(symbol, buy)
        val token = "$symbol-${if (buy) "BUY" else "SELL"}-${UUID.randomUUID()}"
        check(File(dir, token).createNewFile()) { "Could not reserve order." }
        token
    }

    fun recordId(token: String, id: String) = synchronized(lock) {
        check(token in pending())
        File(dir, token).outputStream().use {
            it.write(id.toByteArray())
            it.fd.sync()
        }
    }

    fun describe(token: String): String = synchronized(lock) {
        check(token in pending())
        val file = File(dir, token)
        val label = token.split('-').take(2).joinToString(" ")
        "$label · ID ${file.readText().ifBlank { "unknown" }} · ${java.util.Date(file.lastModified())}"
    }

    fun resolve(token: String) = synchronized(lock) {
        check(token in pending() && File(dir, token).delete()) { "Order changed. Check Kraken again." }
    }
}

internal object KrakenMarketReply {
    // Only a definitive exchange rejection may release a reservation without a fill.
    fun rejection(success: Boolean, json: JSONObject?): String? {
        if (!success || json == null || !json.isNull("result")) return null
        val errors = json.optJSONArray("error") ?: return null
        if (errors.length() != 1) return null
        val error = errors.opt(0) as? String ?: return null
        // In particular EService:Deadline elapsed or timeout is not proof of non-execution.
        return error.takeIf { it.startsWith("EOrder:Insufficient funds") ||
            it.startsWith("EOrder:Order minimum not met") || it.startsWith("EOrder:Cost minimum not met") ||
            it.startsWith("EAccount:Invalid permissions") || it.startsWith("EGeneral:Permission denied") ||
            it.startsWith("EGeneral:Invalid arguments") || it.startsWith("EQuery:Unknown asset pair") }
    }

    fun id(success: Boolean, json: JSONObject?): String {
        val ids = json?.optJSONObject("result")?.optJSONArray("txid")
        if (!success || json?.optJSONArray("error")?.length() != 0 || ids == null || ids.length() != 1)
            throw UnconfirmedOrder(null)
        return runCatching { ExecutionChecks.confirmedId(ids.opt(0) as? String) }
            .getOrNull() ?: throw UnconfirmedOrder(null)
    }
}
