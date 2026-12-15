package com.example.data.remote

import com.example.data.local.EncryptedExchangeCredentials
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal as D
import java.util.concurrent.TimeUnit

internal class SpotPlan(
    val venue: SpotVenue, val binding:String, val markets:List<VerifiedMarket>,
    val funds:Funds, val fee:D, val portfolio:String="", val oms:Int=0,
    val account:Int=0, val products:Map<Int,String> = emptyMap()
) {
    init {
        require(markets.isNotEmpty() && markets.all { it.venue==venue && it.tick>D.ZERO &&
            it.step>D.ZERO && it.minSize>D.ZERO && it.minCost>=D.ZERO })
        require(fee >= D.ZERO && fee < D.ONE)
    }
    val limits = markets.associate { it.quote to QuoteLimits.full(fee) }
    fun cadSession() = SpotPlan(venue,binding,markets.filter { it.quote==Fiat.CAD },
        funds,fee,portfolio,oms,account,products)
    fun summary():String {
        val fiat = Fiat.values().joinToString("\n") { q ->
            cashStatus(q, q in limits, funds.available)
        }
        val book = if (markets.size <= 8) markets.joinToString(", ") { it.asset+"/"+it.quote }
            else markets.groupingBy { it.quote }.eachCount().entries.joinToString(" · ") { "${it.value} ${it.key}" } + " markets"
        return "$venue  $fiat\n" + book +
            " · fee estimate " + fee.movePointRight(2).stripTrailingZeros().toPlainString()+"%"
    }
}

internal enum class NdaxCheckStage(val guidance: String) {
    ACCOUNT("Ndax could not verify the account. In Exchange Settings, check your numeric user ID, saved key and account access."),
    BALANCES("Ndax authenticated, but its balance response was ambiguous. No live session can start from those balances."),
    MARKETS("Ndax did not return a running CAD spot market with valid order limits for this selection."),
    BOOK("Ndax did not return a usable CAD ask price. Retry or check BTC on its own."),
    FEE("Ndax did not return a usable trading-fee estimate. Check that Allow Trading is enabled on this key; leave withdrawals off.")
}

internal class NdaxCheckFailure(val stage: NdaxCheckStage) : IllegalStateException(stage.guidance)

private inline fun <T> ndaxAttempt(block: () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (e: NdaxCheckFailure) {
    throw e
} catch (_: Exception) {
    null
}

internal fun checkedNdaxFunds(positions: List<NdaxReadOnlyGateway.Position>, at: Long): Funds {
    val amounts = linkedMapOf<String, D>()
    for ((symbol, amount, hold) in positions) {
        if (symbol.isBlank() || !amount.isFinite() || !hold.isFinite() || amount < 0 || hold < 0 ||
            amounts.containsKey(symbol)) throw NdaxCheckFailure(NdaxCheckStage.BALANCES)
        amounts[symbol] = D.valueOf(amount) - D.valueOf(hold)
    }
    return Funds(amounts, at)
}

internal data class NdaxCadMarket(val market: VerifiedMarket, val id: Int, val base: Int, val quote: Int)

internal fun readNdaxCadMarket(raw: JSONObject, assets: Set<String>?): NdaxCadMarket? = ndaxAttempt {
    val row = raw.withNdaxMarketKeys()
    val asset = row.optString("product1symbol").trim().uppercase()
    val quoteCode = row.optString("product2symbol").trim().uppercase()
    val status = row.optString("sessionstatus").trim()
    if (quoteCode != "CAD" || !tradableBase(asset, assets) ||
        !(status == "1" || status.equals("Running", ignoreCase = true))) return@ndaxAttempt null
    val id = row.getInt("instrumentid")
    val base = row.getInt("product1")
    val quote = row.getInt("product2")
    require(id > 0 && base > 0 && quote > 0 && base != quote)
    val tick = row.money("priceincrement")
    val step = row.money("quantityincrement")
    val minimum = row.money("minimumquantity")
    require(tick > D.ZERO && step > D.ZERO && minimum > D.ZERO)
    NdaxCadMarket(VerifiedMarket(SpotVenue.NDAX, asset, Fiat.CAD, id.toString(),
        tick, step, minimum, D.ZERO), id, base, quote)
}

internal object SpotPreflight {
    private val http = OkHttpClient.Builder().retryOnConnectionFailure(false).followRedirects(false)
        .callTimeout(12,TimeUnit.SECONDS).build()
    private fun json(url:String):JSONObject = http.newCall(Request.Builder().url(url).build()).execute().use {
        check(it.isSuccessful)
        JSONObject(checkNotNull(it.body).string())
    }

    /** Null assets means every online CAD and USD market. A set limits the check to those bases. */
    suspend fun inspect(venue:SpotVenue,c:EncryptedExchangeCredentials,assets:Set<String>?):SpotPlan =
        withContext(Dispatchers.IO) {
            require(assets == null || assets.isNotEmpty() && assets.all { tradableBase(it, null) })
            val factory = SpotConnections { v,_ -> v==venue }
            when(venue) {
                SpotVenue.KRAKEN -> {
                    val port = factory.kraken(c.krakenApiKey,c.krakenApiSecret){LiveTradingClient.nextKrakenNonce()}
                    val pairs=json("https://api.kraken.com/0/public/AssetPairs").getJSONObject("result")
                    val markets=pairs.keys().asSequence().mapNotNull { k ->
                        val row=pairs.getJSONObject(k)
                        val parts=row.optString("wsname").split("/")
                        if(parts.size!=2 || row.optString("status")!="online") return@mapNotNull null
                        val asset=if(parts[0]=="XBT") "BTC" else parts[0]
                        val q=Fiat.values().find{it.name==parts[1]} ?: return@mapNotNull null
                        if(!tradableBase(asset, assets) || row.optString("altname")!=parts.joinToString("")) return@mapNotNull null
                        VerifiedMarket(venue,asset,q,row.getString("altname"),row.money("tick_size"),
                            D.ONE.movePointLeft(row.getInt("lot_decimals")),row.money("ordermin"),row.money("costmin"))
                    }.toList()
                    require(markets.isNotEmpty())
                    val fee=port.tradingFee(markets.map { it.market })
                    SpotPlan(venue,port.binding,markets,port.funds(),fee)
                }
                SpotVenue.COINBASE -> {
                    val profile=factory.coinbase(c.coinbaseApiKey,c.coinbaseApiSecret,"discovery").permittedPortfolio()
                    val port=factory.coinbase(c.coinbaseApiKey,c.coinbaseApiSecret,profile)
                    val markets=mutableListOf<VerifiedMarket>()
                    val catalog = if (assets == null) port.onlineFiatSpot() else assets.flatMap { asset ->
                        Fiat.values().mapNotNull { q -> runCatching { port.product("$asset-$q") }.getOrNull() }
                    }
                    for (p in catalog) {
                        ensureActive()
                        val asset = p.optString("base_currency_id").ifBlank { p.optString("base_currency") }.uppercase()
                        val quoteName = p.optString("quote_currency_id").ifBlank { p.optString("quote_currency") }
                        val q = Fiat.values().find { it.name == quoteName } ?: continue
                        val id = "$asset-$q"
                        if (!tradableBase(asset, assets) || p.optString("product_id") != id) continue
                        if (p.optString("product_id")!=id || p.optString("product_type")!="SPOT" ||
                            p.optString("status").lowercase()!="online" ||
                            listOf("is_disabled","trading_disabled","cancel_only","post_only","view_only","auction_mode")
                                .any { p.optBoolean(it,false) }) continue
                        markets += VerifiedMarket(venue,asset,q,id,p.money("price_increment"),
                            p.money("base_increment"),p.money("base_min_size"),p.money("quote_min_size"))
                    }
                    val fee = port.tradingFee()
                    SpotPlan(venue,port.binding,markets,port.funds(),fee,portfolio=profile)
                }
                SpotVenue.NDAX -> {
                    val user=c.ndaxUserId
                    val plan = ndaxAttempt {
                        ndaxAccountGateway().authenticated(user, c.ndaxApiKey, c.ndaxApiSecret) {
                            oms, account, positions, call ->
                            val funds = checkedNdaxFunds(positions, System.currentTimeMillis())
                            val rows = ndaxAttempt { call("GetInstruments", JSONObject().put("OMSId", oms)) as JSONArray }
                                ?: throw NdaxCheckFailure(NdaxCheckStage.MARKETS)
                            val listed = (0 until rows.length()).mapNotNull { rows.optJSONObject(it) }
                                .mapNotNull { readNdaxCadMarket(it, assets) }.distinctBy { it.id }
                            if (listed.isEmpty()) throw NdaxCheckFailure(NdaxCheckStage.MARKETS)
                            val preferred = ndaxFeeProbeAssets(listed.map { it.market.asset }, assets == null)
                            val probes = if (assets == null) {
                                (preferred.flatMap { asset -> listed.filter { it.market.asset == asset } } + listed)
                                    .distinctBy { it.id }.take(4)
                            } else listed
                            val checked = mutableListOf<Pair<NdaxCadMarket, D>>()
                            var sawBook = false
                            for (pair in probes) {
                                ensureActive()
                                val price = ndaxAttempt {
                                    (call("GetLevel1", JSONObject().put("OMSId", oms).put("InstrumentId", pair.id)) as JSONObject)
                                        .withNdaxMarketKeys().money("bestoffer")
                                }?.takeIf { it > D.ZERO } ?: continue
                                sawBook = true
                                val fee = ndaxAttempt {
                                    val request = JSONObject().put("OMSId", oms).put("AccountId", account)
                                        .put("InstrumentId", pair.id).put("ProductId", pair.base)
                                        .put("Amount", 1).put("Price", price)
                                        .put("OrderType", 2).put("MakerTaker", 2).put("Side", 0)
                                    val estimate = (call("GetOrderFee", request) as JSONObject).withNdaxMarketKeys()
                                    ndaxFeeRate(estimate.getInt("productid"), pair.base, pair.quote,
                                        estimate.money("orderfee"), price).also { require(it >= D.ZERO && it < D.ONE) }
                                } ?: continue
                                checked += pair to fee
                            }
                            if (checked.isEmpty() || (assets != null && checked.size != listed.size)) {
                                throw NdaxCheckFailure(if (sawBook) NdaxCheckStage.FEE else NdaxCheckStage.BOOK)
                            }
                            val eligible = if (assets == null) listed else checked.map { it.first }
                            val products = buildMap {
                                eligible.forEach { put(it.base, it.market.asset); put(it.quote, "CAD") }
                            }
                            val binding = "ndax:$user:${c.ndaxApiKey}:$oms:$account".digest()
                            SpotPlan(venue, binding, eligible.map { it.market }, funds,
                                checked.maxOf { it.second }, oms = oms, account = account, products = products)
                        }
                    }
                    plan ?: throw NdaxCheckFailure(NdaxCheckStage.ACCOUNT)
                }
            }
        }
}
