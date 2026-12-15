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
                    NdaxReadOnlyGateway(http,"LG-Digital",8000).authenticated(user,c.ndaxApiKey,c.ndaxApiSecret) {
                        oms,account,positions,call ->
                        val products = mutableMapOf<Int,String>()
                        val markets = mutableListOf<VerifiedMarket>()
                        val listed = mutableListOf<JSONObject>()
                        var rate = D.ZERO
                        var feeKnown = false
                        val start = System.currentTimeMillis()
                        val rows=call("GetInstruments",JSONObject().put("OMSId",oms)) as JSONArray
                        for (raw in rows.rows()) {
                            val p=raw.withNdaxMarketKeys()
                            val asset=p.optString("product1symbol")
                            val q=Fiat.values().find{it.name==p.optString("product2symbol")} ?: continue
                            if (!tradableBase(asset, assets) || p.optString("sessionstatus") !in setOf("Running","1")) continue
                            listed += p
                        }
                        val probes = ndaxFeeProbeAssets(listed.map { it.optString("product1symbol") }, assets == null).toSet()
                        for (p in listed) {
                            val asset=p.optString("product1symbol")
                            val q=Fiat.values().find{it.name==p.optString("product2symbol")} ?: continue
                            val id=p.getInt("instrumentid")
                            val base=p.getInt("product1")
                            val quote=p.getInt("product2")
                            products[base]=asset
                            products[quote]=q.name
                            val market = runCatching { VerifiedMarket(venue,asset,q,id.toString(),p.money("priceincrement"),
                                p.money("quantityincrement"),p.money("minimumquantity"),D.ZERO) }
                            if (market.isFailure) { if (assets == null) continue else throw market.exceptionOrNull()!! }
                            if (assets == null && asset !in probes) { markets += market.getOrThrow(); continue }
                            val level=(call("GetLevel1",JSONObject().put("OMSId",oms).put("InstrumentId",id)) as JSONObject).withNdaxMarketKeys()
                            val price=runCatching { level.money("bestoffer") }.getOrDefault(D.ZERO)
                            if (price<=D.ZERO) { if (assets == null) { markets += market.getOrThrow(); continue } else require(price>D.ZERO) }
                            val request=JSONObject().put("OMSId",oms).put("AccountId",account).put("InstrumentId",id)
                                .put("ProductId",base).put("Amount",1).put("Price",price)
                                .put("OrderType",2).put("MakerTaker",2).put("Side",0)
                            val estimate=runCatching { (call("GetOrderFee",request) as JSONObject).withNdaxMarketKeys() }.getOrNull()
                            if (estimate == null) { if (assets == null) { markets += market.getOrThrow(); continue } else error("NDAX fee unavailable for $asset") }
                            rate=maxOf(rate,ndaxFeeRate(estimate.getInt("productid"), base, quote, estimate.money("orderfee"), price))
                            feeKnown = true
                            markets += market.getOrThrow()
                        }
                        if (assets == null) require(feeKnown) { "NDAX fee unavailable" }
                        val amounts=positions.associate { it.symbol to D.valueOf(it.amount)-D.valueOf(it.hold) }
                        require(amounts.size==positions.size)
                        val binding="ndax:$user:${c.ndaxApiKey}:$oms:$account".digest()
                        SpotPlan(venue,binding,markets,Funds(amounts,start),rate,oms=oms,account=account,products=products)
                    }
                }
            }
        }
}
