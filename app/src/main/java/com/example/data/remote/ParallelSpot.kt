package com.example.data.remote

import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile
import java.math.BigDecimal as D
import java.math.RoundingMode.DOWN
import java.security.MessageDigest
import java.util.UUID

internal enum class SpotVenue { KRAKEN, NDAX, COINBASE }
internal enum class Fiat { CAD, USD }

internal fun selectSpotProducts(ranked:List<Triple<String,String,String>>, requested:Set<String>?) =
    if (requested == null) ranked.take(24)
    else ranked.filter { it.second in requested }.distinctBy { it.second }

/** Full-catalog checks price one liquid pair. A typed list still prices every requested asset. */
internal fun ndaxFeeProbeAssets(listed: List<String>, everyMarket: Boolean): List<String> {
    val unique = listed.distinct()
    if (!everyMarket) return unique
    val preferred = listOf("BTC", "ETH", "SOL").filter { it in unique }
    if (preferred.isNotEmpty()) return preferred
    return unique.take(1)
}

internal fun ndaxFeeRate(productId: Int, base: Int, quote: Int, fee: D, price: D): D = when (productId) {
    base -> fee
    quote -> fee.divide(price, 16, java.math.RoundingMode.UP)
    else -> error("Unknown fee product")
}

/** Null selection means every listed base. Fiat and stablecoin symbols are never bases. */
internal fun tradableBase(asset: String, selected: Set<String>?): Boolean {
    val clean = asset.trim().uppercase()
    if (!clean.matches(Regex("[A-Z0-9]{2,12}"))) return false
    if (clean in setOf("USD", "CAD", "USDC", "USDT", "EUR", "GBP")) return false
    return selected == null || clean in selected
}

internal fun cashStatus(q:Fiat, listed:Boolean, available:Map<String,D>):String {
    val amount = available[q.name]
    val state = when {
        !listed -> "no verified pair"
        amount == null -> "balance unavailable"
        amount.signum() <= 0 -> "no free cash"
        else -> "free cash"
    }
    val value = amount?.setScale(2,java.math.RoundingMode.DOWN)?.toPlainString() ?: "—"
    return "$q $value · $state"
}
internal enum class Action { BUY, SELL }
internal data class SpotSignal(
    val venue: SpotVenue, val asset: String, val fiat: Fiat, val action: Action,
    val timestamp: Long, val limit: D, val step: D, val minimum: D,
    val minimumCost: D, val market: String, val requested: D?,
    val hardStopPct: D? = null, val trailingPct: D? = null, val maxPositions: Int = 1,
    val observeOnly:Boolean = false, val drawdownPct:D? = null,
    val takeProfitPct:D? = null, val cooldownMs:Long = 900_000L
)
internal data class Funds(val available: Map<String,D>, val timestamp: Long)
internal data class Settlement(val executed: D, val cost: D, val quoteFee: D, val baseFee: D)
internal data class Ticket(val signal: SpotSignal, val size: D, val clientId: String)
internal interface SpotPort {
    val venue: SpotVenue
    val binding: String
    suspend fun funds(): Funds
    suspend fun send(ticket: Ticket): String
    suspend fun terminal(ticket: Ticket, orderId: String): Settlement?
}
internal data class QuoteLimits(val order: D?, val daily: D?, val feeRate: D) {
    companion object {
        fun full(feeRate: D) = QuoteLimits(null,null,feeRate)
    }
    val uncapped get() = order == null && daily == null
    init {
        require(uncapped || (order != null && daily != null && order.signum() > 0 && daily >= order))
        require(feeRate >= D.ZERO && feeRate < D.ONE)
    }
}
internal enum class SpotResult { OFF, BUSY, SKIPPED, CHECK_ORDER, FILLED, PARTIAL, UNFILLED, ERROR }
internal fun String.digest() = MessageDigest.getInstance("SHA-256").digest(toByteArray())
    .joinToString("") { "%02x".format(it.toInt() and 255) }

// One writer per venue even across foreground/background instances. Keep pending state
// durable before network I/O. Unknown acknowledgements must never trigger a replay.
internal class ParallelSpot(
    private val directory: File,
    private val now: () -> Long = System::currentTimeMillis
) {
    init { require(directory.isDirectory || directory.mkdirs()) }

    // A slow market must not determine the next scan time of the other markets.
    suspend fun monitor(ports:List<SpotPort>, caps:Map<Pair<SpotVenue,Fiat>,QuoteLimits>,
                        authorized:suspend (SpotPort)->Boolean, signals:suspend (SpotVenue)->List<SpotSignal>,
                        report:(SpotVenue,SpotResult)->Unit,
                        protection:(suspend (SpotVenue)->List<SpotSignal>)?=null) = supervisorScope {
        require(ports.distinctBy { it.venue }.size == ports.size)
        val limits = caps.toMap()
        ports.map { port ->
            launch(Dispatchers.IO) {
                while (isActive) {
                    val guard=protection?.let { cycle(listOf(port),limits,authorized,it).getValue(port.venue) }
                    val result = if(guard==null || guard==SpotResult.SKIPPED)
                        cycle(listOf(port),limits,authorized,signals).getValue(port.venue) else guard
                    report(port.venue,result)
                    if (result == SpotResult.OFF) break
                    delay(60_000)
                }
            }
        }.joinAll()
    }

    suspend fun cycle(ports: List<SpotPort>, caps: Map<Pair<SpotVenue,Fiat>,QuoteLimits>,
                      authorized: suspend (SpotPort) -> Boolean,
                      signals: suspend (SpotVenue) -> List<SpotSignal>): Map<SpotVenue,SpotResult> = supervisorScope {
        require(ports.distinctBy { it.venue }.size == ports.size)
        ports.associate { port ->
            port.venue to async(Dispatchers.IO) {
                try {
                    val key = port.venue.name
                    RandomAccessFile(File(directory, "$key.lock"), "rw").use { lock ->
                        val lease = try { lock.channel.tryLock() } catch (_: java.nio.channels.OverlappingFileLockException) { null }
                        if (lease == null) return@async SpotResult.BUSY
                        try {
                            if (!authorized(port)) return@async SpotResult.OFF
                            val file = File(directory, "$key.json")
                            val state = if (file.exists()) JSONObject(file.readText()) else JSONObject()
                            val owner = port.binding.digest()
                            require(port.binding.isNotBlank())
                            if (file.exists()) {
                                if (state.getString("owner") != owner) return@async SpotResult.OFF
                            } else state.put("owner", owner)
                            val pending = state.optJSONObject("pending")
                            if (pending != null) return@async reconcile(port, state, file, pending)
                            val candidates = signals(port.venue)
                            var snapshot: Funds? = null
                            val ranked = candidates.map { candidate ->
                                val key = positionKey(candidate)
                                val entry = state.amount("entry:$key")
                                if (candidate.venue == port.venue && entry > D.ZERO &&
                                    now()-candidate.timestamp in 0..30_000L && candidate.limit.signum()>0) {
                                    val peak = maxOf(entry,state.amount("peak:$key"),candidate.limit)
                                    state.put("peak:$key",peak.toPlainString())
                                    val hard = candidate.hardStopPct
                                    val trail = candidate.trailingPct
                                    val profit = candidate.takeProfitPct
                                    if ((profit != null && profit > D.ZERO && candidate.limit >= entry*(D.ONE+profit.movePointLeft(2))) ||
                                        (hard != null && hard > D.ZERO && candidate.limit <= entry*(D.ONE-hard.movePointLeft(2))) ||
                                        (trail != null && trail > D.ZERO && candidate.limit <= peak*(D.ONE-trail.movePointLeft(2)))) {
                                        candidate.copy(action=Action.SELL,observeOnly=false)
                                    } else candidate
                                } else candidate
                            }
                            if (file.exists()) persist(file,state)
                            for (s in ranked.sortedBy { it.action != Action.SELL }) {
                                if (s.observeOnly) continue
                                if (s.action == Action.BUY && state.keys().asSequence().count {
                                    it.startsWith("owned:") && state.amount(it)>D.ZERO
                                } >= s.maxPositions) continue
                                val rules = caps[port.venue to s.fiat] ?: continue
                                if (s.venue != port.venue || !s.asset.matches(Regex("[A-Z0-9]{2,12}")) ||
                                    s.asset in setOf("CAD","USD","USDC","USDT") || s.market.isBlank() ||
                                    listOfNotNull(s.limit,s.requested,s.step,s.minimum).any { it.signum() <= 0 } ||
                                    s.minimumCost.signum() < 0 || now()-s.timestamp !in 0..30_000L) continue
                                val position = positionKey(s)
                                val owned = state.amount(position)
                                val last = state.optLong("last:$position", 0L)
                                if (s.timestamp <= last || (s.action == Action.BUY &&
                                    (owned.signum() > 0 || now()-last < s.cooldownMs))) continue
                                val funds = snapshot ?: port.funds().also { snapshot = it }
                                if (now()-funds.timestamp !in 0..15_000L) continue
                                val q = s.fiat.name
                                val stepCost = s.limit * s.step
                                val size = if (s.action == Action.BUY) {
                                    val free = funds.available[q] ?: continue
                                    if (free <= D.ZERO) continue
                                    if (s.drawdownPct != null) {
                                        val holdings = state.keys().asSequence().filter {
                                            it.startsWith("owned:") && it.endsWith(":$q") && state.amount(it)>D.ZERO
                                        }.toList()
                                        var equity = free
                                        var complete = true
                                        for (key in holdings) {
                                            val mark = candidates.singleOrNull { it.venue==port.venue &&
                                                positionKey(it)==key && now()-it.timestamp in 0..30_000L }
                                            if (mark==null || mark.limit<=D.ZERO) { complete=false; break }
                                            equity += mark.limit*state.amount(key)
                                        }
                                        if (!complete) continue
                                        val high=maxOf(equity,state.amount("high:$q"))
                                        state.put("high:$q",high.toPlainString())
                                        if (equity<=high*(D.ONE-s.drawdownPct.movePointLeft(2))) continue
                                    }
                                    val available = if (rules.uncapped) free else minOf(
                                        free * D("0.95"),requireNotNull(rules.order),
                                        requireNotNull(rules.daily)-state.amount(dayKey(s)))
                                    val eligible = if (rules.uncapped) ranked.count { candidate ->
                                        candidate.venue==port.venue && candidate.action==Action.BUY && !candidate.observeOnly &&
                                            candidate.fiat==s.fiat && state.amount(positionKey(candidate)).signum()==0
                                    }.coerceIn(1,s.maxPositions.coerceAtLeast(1)) else 1
                                    val budget = minOf(available,s.requested ?: available).divide(D(eligible),24,DOWN)
                                    if (budget <= D.ZERO) continue
                                    budget.divide(stepCost*(D.ONE+rules.feeRate),0,DOWN)*s.step
                                } else {
                                    val tradable = minOf(owned,funds.available[s.asset] ?: continue)
                                    if (tradable <= D.ZERO) continue
                                    val cap = listOfNotNull(s.requested,rules.order).minOrNull()
                                    val lots = tradable.divide(s.step,0,DOWN)
                                    (if (cap==null) lots else minOf(lots,cap.divide(stepCost,0,DOWN)))*s.step
                                }
                                if (size <= D.ZERO || size < s.minimum || size*s.limit < s.minimumCost) continue
                                if (!authorized(port) || now()-s.timestamp !in 0..30_000L ||
                                    now()-funds.timestamp !in 0..15_000L) return@async SpotResult.OFF
                                val client = UUID.randomUUID().toString()
                                val intent = JSONObject().put("asset",s.asset).put("quote",q).put("market",s.market)
                                    .put("time",s.timestamp).put("action",s.action.name).put("client",client)
                                    .put("size",size.toPlainString()).put("limit",s.limit.toPlainString())
                                state.put("pending",intent)
                                persist(file,state)
                                if (!authorized(port) || now()-funds.timestamp !in 0..15_000L || now()-s.timestamp !in 0..30_000L) {
                                    state.remove("pending")
                                    persist(file,state)
                                    return@async SpotResult.OFF
                                }
                                val id = port.send(Ticket(s,size,client))
                                require(id.isNotBlank())
                                intent.put("id",id)
                                persist(file,state)
                                return@async reconcile(port,state,file,intent)
                            }
                            SpotResult.SKIPPED
                        } finally { lease.release() }
                    }
                } catch (_: TimeoutCancellationException) { SpotResult.ERROR }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { SpotResult.ERROR }
            }
        }.mapValues { it.value.await() }
    }

    private suspend fun reconcile(port: SpotPort, state: JSONObject, file: File, pending: JSONObject): SpotResult {
        if (!pending.has("id")) return SpotResult.CHECK_ORDER
        val s = SpotSignal(port.venue,pending.getString("asset"),Fiat.valueOf(pending.getString("quote")),
            Action.valueOf(pending.getString("action")),pending.getLong("time"),pending.amount("limit"),
            D.ONE,D.ONE,D.ZERO,pending.getString("market"),D.ZERO)
        val ticket = Ticket(s,pending.amount("size"),pending.getString("client"))
        val fill = port.terminal(ticket,pending.getString("id")) ?: return SpotResult.CHECK_ORDER
        require(fill.executed in D.ZERO..ticket.size && fill.cost >= D.ZERO &&
            fill.quoteFee >= D.ZERO && fill.baseFee in D.ZERO..fill.executed)
        require((fill.cost.signum() == 0) == (fill.executed.signum() == 0))
        val buy = s.action == Action.BUY
        require(if (buy) fill.cost <= s.limit*fill.executed else fill.cost >= s.limit*fill.executed)
        val key = positionKey(s)
        val owned = state.amount(key) + (if (buy) fill.executed else -fill.executed) - fill.baseFee
        require(owned >= D.ZERO)
        if (buy && owned > D.ZERO) {
            val basis = (fill.cost+fill.quoteFee).divide(owned,24,java.math.RoundingMode.UP)
            state.put("entry:$key",basis.toPlainString()).put("peak:$key",basis.toPlainString())
        } else if (owned.signum()==0) {
            state.remove("entry:$key")
            state.remove("peak:$key")
        }
        state.put(key,owned.toPlainString()).put("last:$key",s.timestamp)
        if (buy) state.put(dayKey(s),(state.amount(dayKey(s))+fill.cost+fill.quoteFee).toPlainString())
        state.put("lastOrder",pending.put("executed",fill.executed.toPlainString())
            .put("cost",fill.cost.toPlainString()).put("fee",fill.quoteFee.toPlainString())
            .put("baseFee",fill.baseFee.toPlainString()))
        state.remove("pending")
        persist(file,state)
        return when {
            fill.executed.signum() == 0 -> SpotResult.UNFILLED
            fill.executed < ticket.size -> SpotResult.PARTIAL
            else -> SpotResult.FILLED
        }
    }
    private fun positionKey(s: SpotSignal) = "owned:${s.asset}:${s.fiat}"
    private fun dayKey(s: SpotSignal) = "used:${s.timestamp/86400000L}:${s.fiat}"
    private fun JSONObject.amount(k:String) = if (has(k)) D(getString(k)) else D.ZERO
    private fun persist(file:File, data:JSONObject) {
        val tmp = File(file.parentFile,file.name+".tmp")
        tmp.outputStream().use { it.write(data.toString().toByteArray()); it.fd.sync() }
        check(tmp.renameTo(file))
    }
}
