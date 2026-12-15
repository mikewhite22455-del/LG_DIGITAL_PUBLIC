package com.example.data.remote

import android.content.Context
import com.example.data.local.AppDatabase
import kotlinx.coroutines.flow.first
import com.example.data.local.EncryptedExchangeCredentialStore
import com.example.data.local.EncryptedExchangeCredentials
import com.example.domain.engine.AdaptiveAutopilotEngine
import com.example.domain.engine.AutopilotConfigStore
import com.example.domain.engine.TechnicalEngine
import com.example.domain.models.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect
import java.io.File
import java.math.BigDecimal as D
import java.math.RoundingMode

/** Only verified spot products from a specific account may be supplied. Never persist grants. */
internal data class VerifiedMarket(
    val venue:SpotVenue, val asset:String, val quote:Fiat, val market:String,
    val tick:D, val step:D, val minSize:D, val minCost:D
)
internal class SpotGrant(
    val binding:String, val expiresAt:Long, val limits:Map<Fiat,QuoteLimits>,
    val markets:List<VerifiedMarket>, val riskAllowsEntry:()->Boolean,
    val valid:()->Boolean
)
internal class ParallelAutopilot(
    private val context:Context, private val store:EncryptedExchangeCredentialStore,
    private val api:MarketApiClient, private val liveSessionOpen:()->Boolean
) {
    suspend fun run(grants:Map<SpotVenue,SpotGrant>, portfolio:String, oms:Int, account:Int,
                    products:Map<Int,String>, expected:EncryptedExchangeCredentials?=null, report:(SpotVenue,SpotResult)->Unit) = coroutineScope {
        val snapshot = store.getCredentials()
        check(expected==null || expected==snapshot)
        fun same(v:SpotVenue, c:EncryptedExchangeCredentials) = when (v) {
            SpotVenue.KRAKEN -> c.krakenApiKey==snapshot.krakenApiKey && c.krakenApiSecret==snapshot.krakenApiSecret
            SpotVenue.COINBASE -> c.coinbaseApiKey==snapshot.coinbaseApiKey && c.coinbaseApiSecret==snapshot.coinbaseApiSecret
            SpotVenue.NDAX -> c.ndaxUserId==snapshot.ndaxUserId && c.ndaxApiKey==snapshot.ndaxApiKey && c.ndaxApiSecret==snapshot.ndaxApiSecret
        }
        val revoked = java.util.concurrent.ConcurrentHashMap.newKeySet<SpotVenue>()
        val watcher = launch(start=CoroutineStart.UNDISPATCHED) {
            store.credentialsFlow.collect { c -> grants.keys.filterNot { same(it,c) }.forEach { revoked.add(it) } }
        }
        val job = coroutineContext.job
        fun authorized(v:SpotVenue, binding:String):Boolean {
            val grant = grants[v] ?: return false
            return job.isActive && liveSessionOpen() && v !in revoked && grant.valid() &&
                System.currentTimeMillis()<grant.expiresAt && grant.binding==binding
        }
        try {
            val factory = SpotConnections(::authorized)
            if (expected != null && com.example.BuildConfig.PARALLEL_DEVICE_SESSION &&
                !com.example.BuildConfig.DEBUG) factory.permitOrders(::authorized)
            val ports = grants.mapNotNull { (v,g) ->
                try {
                    require(g.markets.isNotEmpty() && g.markets.all { it.venue==v && it.tick>D.ZERO &&
                        it.step>D.ZERO && it.minSize>D.ZERO && it.minCost>=D.ZERO && it.quote in g.limits })
                    when(v) {
                        SpotVenue.KRAKEN -> factory.kraken(snapshot.krakenApiKey,snapshot.krakenApiSecret) {
                            LiveTradingClient.nextKrakenNonce()
                        }
                        SpotVenue.COINBASE -> factory.coinbase(snapshot.coinbaseApiKey,snapshot.coinbaseApiSecret,portfolio)
                        SpotVenue.NDAX -> factory.ndax(snapshot.ndaxUserId,snapshot.ndaxApiKey,snapshot.ndaxApiSecret,
                            oms,account,g.markets.associate { it.asset+it.quote.name to it.market.toInt() },products)
                    }
                } catch (_:IllegalArgumentException) { report(v,SpotResult.OFF); null }
            }
            val limits = grants.flatMap { (v,g) -> g.limits.map { (q,l) -> (v to q) to l } }.toMap()
            val covered=java.util.concurrent.ConcurrentHashMap.newKeySet<SpotVenue>()
            ParallelSpot(File(context.noBackupFilesDir,"parallel-spot")).monitor(ports,limits,
                { p -> authorized(p.venue,p.binding) && same(p.venue,store.getCredentials()) },
                { v -> check(v in covered); scan(v,grants.getValue(v)) },report,
                { v ->
                    covered.remove(v)
                    val g=grants.getValue(v)
                    protection(g).also { if(it.size==g.markets.size) covered.add(v) }
                })
        } finally { watcher.cancel() }
    }

    private suspend fun protection(g:SpotGrant):List<SpotSignal> = coroutineScope {
        val cfg=AutopilotConfigStore.loadConfig(context)
        val bids=g.markets.map { m -> async(Dispatchers.IO) {
            val start=System.currentTimeMillis()
            try {
                val bid=api.exitBid(m)
                SpotSignal(m.venue,m.asset,m.quote,Action.BUY,start,bid,m.step,m.minSize,m.minCost,
                    m.market,null,hardStopPct=D.valueOf(cfg.hardStopLossPct.toDouble()),
                    trailingPct=D.valueOf(cfg.trailingStopPct.toDouble()),observeOnly=true,
                    takeProfitPct=D.valueOf(cfg.takeProfitPct))
            } catch(e:CancellationException) { throw e } catch(_:Exception) { null }
        } }.awaitAll().filterNotNull().filter { System.currentTimeMillis()-it.timestamp in 0..30000L }
        check(bids.isNotEmpty())
        bids
    }

    private suspend fun scan(v:SpotVenue,g:SpotGrant):List<SpotSignal> {
        val cfg = AutopilotConfigStore.loadConfig(context)
        val account = AppDatabase.getInstance(context).appDao().observeAccount().first() ?: return emptyList()
        val quiet = TechnicalEngine.isInsideStopSchedule(account.stopSchedule)
        val started = System.currentTimeMillis()
        val fx = api.optimizerFxRate()
        val markets = api.scanEntireExchangeMarket(ConnectedExchange.valueOf(v.name),fx,retainQuotes=true,
            selectedCoinbaseProducts=if (v==SpotVenue.COINBASE) g.markets.map { it.market }.toSet() else null,
            includeThinMarkets=true).getOrThrow()
        val signals = mutableListOf<SpotSignal>()
        for (ticker in markets.candidates) {
            val m = g.markets.singleOrNull { it.asset==ticker.symbol && it.quote.name==ticker.quoteCurrency } ?: continue
            val rules = g.limits.getValue(m.quote)
            val multiplier = if (m.quote==Fiat.CAD) fx.takeIf { it in 0.8..2.5 } ?: continue else 1.0
            val local = D.valueOf(ticker.priceUsd)*D.valueOf(multiplier)
            if (local.signum()<=0) continue
            val candles = api.fetchCandles(m.asset,ChartTimeframe.H1).getOrNull()
            val eval = candles?.takeIf { it.size>=30 }?.let {
                AdaptiveAutopilotEngine.evaluateCoinEnsemble(
                    symbol=m.asset,exchangeName=ticker.exchangeName,pairLabel=ticker.pairLabel,
                    priceUsd=ticker.priceUsd,change24hPct=ticker.change24hPct,volume24hUsd=ticker.volume24hUsd,
                    candles=it,timeframe=ChartTimeframe.H1,feeBps=rules.feeRate.movePointRight(4).toDouble(),
                    slippageBps=5.0,minConsensus=cfg.minConsensusStrategies,spreadBps=ticker.spreadBps,
                    asOfSec=System.currentTimeMillis()/1000L)
            }
            val sell = eval?.consensusAction==SignalAction.SELL
            val buy = eval!=null && eval.consensusAction==SignalAction.BUY && eval.opportunity.profitScore>=64 &&
                !quiet && g.riskAllowsEntry() && !AutopilotConfigStore.isManualEntriesHalted(context) &&
                (cfg.maxSpreadBps==0 || ticker.spreadBps<=cfg.maxSpreadBps) &&
                api.fetchCandles(m.asset,ChartTimeframe.H4).getOrNull()?.let {
                    AdaptiveAutopilotEngine.validHistory(it,ChartTimeframe.H4,System.currentTimeMillis()/1000L,30) &&
                        TechnicalEngine.evaluateStrategy(it,StrategyType.TREND_CROSS).action!=SignalAction.SELL
                }==true
            val price = local.divide(m.tick,0,if(sell) RoundingMode.UP else RoundingMode.DOWN)*m.tick
            signals.add(SpotSignal(v,m.asset,m.quote,if(sell) Action.SELL else Action.BUY,started,price,
                m.step,m.minSize,m.minCost,m.market,rules.order,D.valueOf(cfg.hardStopLossPct.toDouble()),
                D.valueOf(cfg.trailingStopPct.toDouble()),cfg.maxConcurrentCoins,!buy && !sell,D.valueOf(account.maxDrawdownPct),
                D.valueOf(cfg.takeProfitPct),cfg.cooldownMinutes.toLong()*60_000L))
        }
        return signals
    }
}
