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
    val limits = markets.associate { it.quote to QuoteLimits.noDailyCap(fee) }
    fun cadSession(): SpotPlan {
        val cadMarkets = markets.filter { it.quote == Fiat.CAD }
        check(cadMarkets.isNotEmpty()) { "No verified CAD trading pairs for selected coins." }
        return SpotPlan(venue,binding,cadMarkets,funds,fee,portfolio,oms,account,products)
    }
    fun summary():String {
        val fiat = Fiat.values().joinToString("\n") { q ->
            cashStatus(q, q in limits, funds.available)
        }
        return "$venue  $fiat\n" + markets.joinToString(", ") { it.asset+"/"+it.quote } +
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

    suspend fun inspect(venue:SpotVenue,c:EncryptedExchangeCredentials,assets:Set<String>):SpotPlan =
        withContext(Dispatchers.IO) {
            require(assets.isNotEmpty() && assets.all { it.matches(Regex("[A-Z0-9]{2,12}")) &&
                it !in setOf("USD","CAD","USDC","USDT") })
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
                        if(asset !in assets || row.optString("altname")!=parts.joinToString("")) return@mapNotNull null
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
                    val requestedPairs = assets.flatMap { asset -> Fiat.values().map { q -> Triple(asset, q, "$asset-$q") } }
                    val markets = mutableListOf<VerifiedMarket>()
                    for (batch in requestedPairs.chunked(8)) {
                        ensureActive()
                        val batchFound = coroutineScope {
                            batch.map { (asset, q, id) ->
                                async(Dispatchers.IO) {
                                    val p = runCatching { port.product(id) }.getOrNull() ?: return@async null
                                    if (p.optString("product_id") != id || p.optString("product_type") != "SPOT" ||
                                        p.optString("status").lowercase() != "online" ||
                                        listOf("is_disabled","trading_disabled","cancel_only","post_only","view_only","auction_mode")
                                            .any { p.optBoolean(it, false) }) return@async null
                                    runCatching {
                                        VerifiedMarket(venue, asset, q, id, p.money("price_increment"),
                                            p.money("base_increment"), p.money("base_min_size"), p.money("quote_min_size"))
                                    }.getOrNull()
                                }
                            }.awaitAll().filterNotNull()
                        }
                        markets += batchFound
                    }
                    require(markets.isNotEmpty())
                    val fee = port.tradingFee()
                    SpotPlan(venue,port.binding,markets,port.funds(),fee,portfolio=profile)
                }
                SpotVenue.NDAX -> {
                    val user=c.ndaxUserId
                    NdaxReadOnlyGateway(http,"LG-Digital",12_000).authenticated(user,c.ndaxApiKey,c.ndaxApiSecret) {
                        oms,account,positions,call ->
                        val products = mutableMapOf<Int,String>()
                        val markets = mutableListOf<VerifiedMarket>()
                        var failedMarketChecks = 0
                        var rate = D.ZERO
                        val start = System.currentTimeMillis()
                        val rows=call("GetInstruments",JSONObject().put("OMSId",oms)) as JSONArray
                        for (raw in rows.rows()) {
                            val p=raw.withNdaxMarketKeys()
                            val asset=p.optString("product1symbol").trim().uppercase()
                            val q=Fiat.values().find{it.name==p.optString("product2symbol").trim().uppercase()} ?: continue
                            val status = p.optString("sessionstatus")
                            if (asset !in assets || (!status.equals("Running", ignoreCase = true) && status != "1")) continue
                            val verified = runCatching {
                                val id=p.getInt("instrumentid")
                                val base=p.getInt("product1")
                                val quote=p.getInt("product2")
                                val level=(call("GetLevel1",JSONObject().put("OMSId",oms).put("InstrumentId",id)) as JSONObject).withNdaxMarketKeys()
                                val price=level.money("bestoffer")
                                require(price>D.ZERO)
                                val request=JSONObject().put("OMSId",oms).put("AccountId",account).put("InstrumentId",id)
                                    .put("ProductId",base).put("Amount",1).put("Price",price)
                                    .put("OrderType",2).put("MakerTaker",2).put("Side",0)
                                val estimate=(call("GetOrderFee",request) as JSONObject).withNdaxMarketKeys()
                                val fee=estimate.money("orderfee")
                                val pairRate=when(estimate.getInt("productid")) {
                                    base -> fee
                                    quote -> fee.divide(price,16,java.math.RoundingMode.UP)
                                    else -> error("Unknown fee product")
                                }
                                Triple(
                                    Triple(base to asset, quote to q.name, pairRate),
                                    VerifiedMarket(venue,asset,q,id.toString(),p.money("priceincrement"),
                                        p.money("quantityincrement"),p.money("minimumquantity"),D.ZERO),
                                    Unit
                                )
                            }.getOrNull()
                            if (verified == null) {
                                failedMarketChecks++
                                continue
                            }
                            products[verified.first.first.first] = verified.first.first.second
                            products[verified.first.second.first] = verified.first.second.second
                            rate = maxOf(rate, verified.first.third)
                            markets += verified.second
                        }
                        check(markets.isNotEmpty()) {
                            "NDAX found no verified pairs for the selected coins; $failedMarketChecks market price, fee, or rules checks failed."
                        }
                        val amounts=positions.associate { it.symbol to D.valueOf(it.amount)-D.valueOf(it.hold) }
                        require(amounts.size==positions.size)
                        val binding="ndax:$user:${c.ndaxApiKey}:$oms:$account".digest()
                        SpotPlan(venue,binding,markets,Funds(amounts,start),rate,oms=oms,account=account,products=products)
                    }
                }
            }
        }
}
