package com.example.data.remote

import org.json.JSONObject
import org.json.JSONArray
import java.math.BigDecimal as D
import java.util.UUID

internal fun JSONObject.money(key:String) = D(get(key).toString()).also { require(it >= D.ZERO) }
internal fun JSONObject.identifier(key:String) = get(key).toString().also {
    require(it != "null" && it.matches(Regex("[A-Za-z0-9-]{1,80}")))
}
internal fun JSONArray.rows() = List(length()) { getJSONObject(it) }

/** Coinbase puts the page token under pagination, not on the response root. */
internal fun coinbaseProductCursor(page: JSONObject): String? {
    val pagination = page.optJSONObject("pagination") ?: return null
    if (!pagination.optBoolean("has_next", false)) return null
    val next = pagination.optString("next_cursor")
    if (next.isBlank()) error("Coinbase product list did not include the next page")
    return next
}
internal fun SpotSignal.product(separator:String) = asset + separator + fiat.name

internal class KrakenSpot(override val binding:String,
    private val call:(String,Map<String,String>)->JSONObject) : SpotPort {
    override val venue = SpotVenue.KRAKEN
    fun tradingFee(pairs:List<String>):D {
        val info = call("GetApiKeyInfo",emptyMap()).getJSONArray("permissions")
        val permissions = (0 until info.length()).map { info.getString(it) }
        require(permissions.containsAll(listOf("query-funds","query-open-trades","query-closed-trades","modify-trades")) &&
            permissions.none { it.contains("withdraw",true) })
        return pairs.chunked(20).maxOf { chunk ->
            val fees = call("TradeVolume",mapOf("pair" to chunk.joinToString(","))).getJSONObject("fees")
            require(fees.length()==chunk.size)
            fees.keys().asSequence().map { fees.getJSONObject(it).money("fee").movePointLeft(2) }.max()
        }
    }
    override suspend fun funds():Funds {
        val time = System.currentTimeMillis()
        val raw = call("BalanceEx",emptyMap())
        val amounts = mutableMapOf<String,D>()
        for (k in raw.keys()) {
            val asset = when(k) {
                "ZCAD" -> "CAD"
                "ZUSD" -> "USD"
                "XXBT","XBT" -> "BTC"
                "XETH" -> "ETH"
                else -> k
            }
            val row = raw.getJSONObject(k)
            val free = row.money("balance") - row.money("hold_trade")
            require(amounts.put(asset,free) == null)
        }
        return Funds(amounts,time)
    }
    override suspend fun send(ticket:Ticket):String {
        val s = ticket.signal
        require(s.market == s.product("") || (s.asset == "BTC" && s.market == "XBT"+s.fiat.name))
        val ids = call("AddOrder",mapOf("pair" to s.market,"type" to s.action.name.lowercase(),
            "ordertype" to "limit","price" to s.limit.toPlainString(),"volume" to ticket.size.toPlainString(),
            "timeinforce" to "IOC","oflags" to "fciq","cl_ord_id" to ticket.clientId)).getJSONArray("txid")
        require(ids.length()==1)
        return ids.getString(0).also { require(it.matches(Regex("[A-Z0-9-]+"))) }
    }
    override suspend fun terminal(ticket:Ticket, orderId:String):Settlement? {
        val row = call("QueryOrders",mapOf("txid" to orderId)).getJSONObject(orderId)
        val d = row.getJSONObject("descr")
        val s = ticket.signal
        require(row.getString("cl_ord_id")==ticket.clientId && row.money("vol").compareTo(ticket.size)==0 &&
            d.getString("pair").replace("/","").replace("XBT","BTC")==s.product("") &&
            d.getString("type").uppercase()==s.action.name)
        if (row.getString("status") !in setOf("closed","canceled","expired")) return null
        return Settlement(row.money("vol_exec"),row.money("cost"),row.money("fee"),D.ZERO)
    }
}

internal class CoinbaseSpot(override val binding:String, private val portfolio:String,
    private val call:(String,String,JSONObject?)->JSONObject) : SpotPort {
    override val venue = SpotVenue.COINBASE
    fun permittedPortfolio():String {
        val p = call("GET","key_permissions",null)
        require(p.getBoolean("can_view") && p.getBoolean("can_trade") && !p.getBoolean("can_transfer"))
        return p.identifier("portfolio_uuid")
    }
    fun tradingFee() = call("GET","transaction_summary",null).getJSONObject("fee_tier").money("taker_fee_rate")
    fun product(id:String) = call("GET","products/$id",null)
    /** Every online CAD and USD spot product returned by the brokerage catalog. */
    fun onlineFiatSpot(): List<JSONObject> {
        val out = mutableListOf<JSONObject>()
        val seen = mutableSetOf<String>()
        var cursor: String? = null
        repeat(20) {
            val path = buildString {
                append("products?product_type=SPOT&limit=250")
                if (!cursor.isNullOrBlank()) append("&cursor=").append(java.net.URLEncoder.encode(cursor, "UTF-8"))
            }
            val page = call("GET", path, null)
            val products = page.optJSONArray("products") ?: error("Coinbase product list was empty")
            for (p in products.rows()) {
                val quote = p.optString("quote_currency_id").ifBlank { p.optString("quote_currency") }
                if (quote !in setOf("CAD", "USD")) continue
                val id = p.optString("product_id")
                if (id.isNotBlank() && seen.add(id)) out += p
            }
            val next = coinbaseProductCursor(page) ?: return out
            if (!seen.add("cursor:$next")) error("Coinbase product list repeated a page")
            cursor = next
        }
        error("Coinbase product list was longer than expected")
    }
    override suspend fun funds():Funds {
        val time = System.currentTimeMillis()
        val permissions = call("GET","key_permissions",null)
        require(permissions.getBoolean("can_view") && permissions.getBoolean("can_trade") &&
            !permissions.getBoolean("can_transfer") && permissions.getString("portfolio_uuid")==portfolio)
        val amounts = mutableMapOf<String,D>()
        val cursors = mutableSetOf<String>()
        var path = "accounts?limit=250"
        while (true) {
            val page = call("GET",path,null)
            for (a in page.getJSONArray("accounts").rows()) {
                if (a.getString("retail_portfolio_id")!=portfolio || !a.getBoolean("active") ||
                    !a.getBoolean("ready")) continue
                val b = a.getJSONObject("available_balance")
                val asset = a.getString("currency")
                require(asset==b.getString("currency") && amounts.put(asset,b.money("value"))==null)
            }
            if (!page.getBoolean("has_next")) break
            val cursor = page.getString("cursor")
            require(cursor.isNotBlank() && cursors.add(cursor) && cursors.size<=20)
            path = "accounts?limit=250&cursor="+java.net.URLEncoder.encode(cursor,"UTF-8")
        }
        return Funds(amounts,time)
    }
    override suspend fun send(ticket:Ticket):String {
        val s = ticket.signal
        require(s.market==s.product("-"))
        val config = JSONObject().put("base_size",ticket.size.toPlainString()).put("limit_price",s.limit.toPlainString())
        val response = call("POST","orders",JSONObject().put("client_order_id",ticket.clientId)
            .put("side",s.action.name).put("product_id",s.market)
            .put("order_configuration",JSONObject().put("sor_limit_ioc",config)))
        require(response.getBoolean("success"))
        val accepted = response.getJSONObject("success_response")
        require(accepted.getString("client_order_id")==ticket.clientId && accepted.getString("product_id")==s.market)
        return accepted.identifier("order_id")
    }
    override suspend fun terminal(ticket:Ticket, orderId:String):Settlement? {
        val o = call("GET","orders/historical/$orderId",null).getJSONObject("order")
        require(o.getString("order_id")==orderId && o.getString("product_id")==ticket.signal.market &&
            o.getString("client_order_id")==ticket.clientId && o.getString("side")==ticket.signal.action.name &&
            o.getString("retail_portfolio_id")==portfolio)
        if (o.getString("status") !in setOf("FILLED","CANCELLED","EXPIRED","FAILED") || !o.getBoolean("settled")) return null
        return Settlement(o.money("filled_size"),o.money("filled_value"),o.money("total_fees"),D.ZERO)
    }
}

internal class NdaxSpot(override val binding:String, private val oms:Int, private val account:Int,
    private val positions:()->List<NdaxReadOnlyGateway.Position>,
    private val call:(String,JSONObject)->JSONObject,
    private val instruments:Map<String,Int>, private val products:Map<Int,String>,
    private val trades:(JSONObject)->JSONArray) : SpotPort {
    override val venue = SpotVenue.NDAX
    private fun params() = JSONObject().put("OMSId",oms).put("AccountId",account)
    private fun client(ticket:Ticket) = UUID.fromString(ticket.clientId).leastSignificantBits and 0x1fffffffffffffL
    override suspend fun funds():Funds {
        val time = System.currentTimeMillis()
        val rows = positions()
        require(rows.distinctBy { it.symbol }.size==rows.size)
        return Funds(rows.associate { it.symbol to D.valueOf(it.amount)-D.valueOf(it.hold) },time)
    }
    override suspend fun send(ticket:Ticket):String {
        val s = ticket.signal
        val instrument = instruments.getValue(s.product(""))
        require(instrument>0 && s.market==instrument.toString() && client(ticket)>0)
        val result = call("SendOrder",params().put("InstrumentId",instrument).put("TimeInForce",3)
            .put("ClientOrderId",client(ticket)).put("OrderIdOCO",0).put("UseDisplayQuantity",false)
            .put("Side",if(s.action==Action.BUY) 0 else 1).put("Quantity",ticket.size)
            .put("OrderType",2).put("PegPriceType",3).put("LimitPrice",s.limit))
        require(result.getString("status")=="Accepted")
        return result.identifier("OrderId").also { require(it.toLong()>0) }
    }
    override suspend fun terminal(ticket:Ticket, orderId:String):Settlement? {
        val o = call("GetOrderStatus",params().put("OrderId",orderId.toLong()))
        require(o.getLong(if(o.has("AccountId")) "AccountId" else "Account")==account.toLong() && o.getLong("OrderId")==orderId.toLong() &&
            o.getLong("ClientOrderId")==client(ticket) && o.getInt(if(o.has("InstrumentId")) "InstrumentId" else "Instrument").toString()==ticket.signal.market &&
            o.getString("Side").uppercase()==ticket.signal.action.name)
        if(o.getString("OrderState") !in setOf("FullyExecuted","Canceled","Cancelled","Expired","Rejected")) return null
        val qty = o.money("QuantityExecuted")
        if(qty.signum()==0) return Settlement(D.ZERO,D.ZERO,D.ZERO,D.ZERO)
        // Never infer the fee currency from the side of the order.
        val fills = trades(params().put("StartIndex",0).put("Count",100)).rows()
            .map { row -> JSONObject().apply { for(k in row.keys()) put(k.lowercase(),row.get(k)) } }
            .filter { it.getLong("orderid")==orderId.toLong() }
        if (fills.isEmpty()) return null
        require(fills.distinctBy { it.getLong("tradeid") }.size==fills.size)
        var cost = D.ZERO
        var executed = D.ZERO
        var base = D.ZERO
        var quote = D.ZERO
        for (f in fills) {
            require(f.getInt("accountid")==account && f.getInt("omsid")==oms &&
                f.getLong("clientorderid")==client(ticket) && f.getInt("instrumentid").toString()==ticket.signal.market)
            executed += f.money("quantity")
            cost += f.money("value")
            val fee = f.money("fee")
            if (fee.signum()>0) when (products.getValue(f.getInt("feeproductid"))) {
                ticket.signal.asset -> base += fee
                ticket.signal.fiat.name -> quote += fee
                else -> error("Unrecognized fee currency")
            }
        }
        if (qty.compareTo(executed)!=0) return null
        return Settlement(qty,cost,quote,base)
    }
}
