package com.example.data.remote

import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** Private clients are created only after an explicit, account-bound run authorization. */
internal class SpotConnections(private val stillAuthorized:(SpotVenue,String)->Boolean) {
    // Only the opt-in session factory gets an order permit. Read-only clients always fail closed.
    private var orderPermit: ((SpotVenue,String)->Boolean)? = null
    internal fun permitOrders(permit:(SpotVenue,String)->Boolean): SpotConnections {
        orderPermit = permit
        return this
    }
    private fun requireOrder(v:SpotVenue,b:String) {
        if (orderPermit?.invoke(v,b) != true) ReviewTrading.requireEnabled()
    }
    private val http = OkHttpClient.Builder().retryOnConnectionFailure(false)
        .followRedirects(false).followSslRedirects(false).callTimeout(12,TimeUnit.SECONDS).build()
    private fun execute(request:Request):JSONObject = http.newCall(request).execute().use {
        check(it.isSuccessful)
        JSONObject(checkNotNull(it.body).string())
    }

    fun kraken(key:String, secret:String, nextNonce:()->String):KrakenSpot {
        require(key.isNotBlank() && secret.isNotBlank())
        val binding = "kraken:$key".digest()
        return KrakenSpot(binding) { method,args ->
            require(method in setOf("BalanceEx","AddOrder","QueryOrders","GetApiKeyInfo","TradeVolume"))
            if (method=="AddOrder") requireOrder(SpotVenue.KRAKEN,binding)
            val path = "/0/private/$method"
            val nonce = nextNonce()
            val form = FormBody.Builder().add("nonce",nonce)
            for ((k,v) in args) form.add(k,v)
            val body = form.build()
            val buf = okio.Buffer()
            body.writeTo(buf)
            val digest = MessageDigest.getInstance("SHA-256").digest(nonce.toByteArray()+buf.readByteArray())
            val sig = Mac.getInstance("HmacSHA512").run {
                init(SecretKeySpec(Base64.getDecoder().decode(secret),"HmacSHA512"))
                Base64.getEncoder().encodeToString(doFinal(path.toByteArray()+digest))
            }
            val request = Request.Builder().url("https://api.kraken.com$path").header("API-Key",key)
                .header("API-Sign",sig).post(body).build()
            check(stillAuthorized(SpotVenue.KRAKEN,binding))
            val result = execute(request)
            check(result.getJSONArray("error").length()==0)
            result.getJSONObject("result")
        }
    }

    fun coinbase(key:String, pem:String, portfolio:String):CoinbaseSpot {
        require(key.isNotBlank() && pem.contains("PRIVATE KEY") && portfolio.isNotBlank())
        val binding = "coinbase:$key:$portfolio".digest()
        return CoinbaseSpot(binding,portfolio) { method,endpoint,json ->
            if (method=="POST") requireOrder(SpotVenue.COINBASE,binding)
            val path = "/api/v3/brokerage/$endpoint"
            val uri = "$method api.coinbase.com"+path.substringBefore('?')
            val jwt = CoinbaseCdpJwt.requestToken(key,pem,uri)
            val request = Request.Builder().url("https://api.coinbase.com$path")
                .header("Authorization","Bearer $jwt")
                .method(method,json?.toString()?.toRequestBody("application/json".toMediaType())).build()
            check(stillAuthorized(SpotVenue.COINBASE,binding))
            http.newCall(request).execute().use {
                if (!it.isSuccessful) throw CoinbaseHttpStatus(it.code)
                JSONObject(checkNotNull(it.body).string())
            }
        }
    }

    fun ndax(user:String,key:String,secret:String,oms:Int,account:Int,
             instruments:Map<String,Int>, products:Map<Int,String>):SpotPort {
        require(oms>0 && account>0 && user.isNotBlank() && key.isNotBlank() && secret.isNotBlank())
        val binding = "ndax:$user:$key:$oms:$account".digest()
        val gateway = NdaxReadOnlyGateway(http,"LG-Digital",8000)
        fun <T> access(block:(List<NdaxReadOnlyGateway.Position>,(String,JSONObject)->Any)->T):T {
            check(stillAuthorized(SpotVenue.NDAX,binding))
            return gateway.authenticated(user,key,secret) { actualOms,actualAccount,positions,call ->
                require(actualOms==oms && actualAccount==account)
                check(stillAuthorized(SpotVenue.NDAX,binding))
                block(positions,call)
            }
        }
        return NdaxSpot(binding,oms,account,{ access { rows,_ -> rows } },
            { method,args ->
                if (method=="SendOrder") requireOrder(SpotVenue.NDAX,binding)
                require(method=="GetOrderStatus" || method=="SendOrder")
                access { _,call ->
                    if (method=="SendOrder") requireOrder(SpotVenue.NDAX,binding)
                    call(method,args) as JSONObject
                }
            },instruments.toMap(),products.toMap(),
            { args -> access { _,call -> call("GetAccountTrades",args) as JSONArray } })
    }
}
