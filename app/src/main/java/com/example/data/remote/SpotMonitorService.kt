package com.example.data.remote

import android.app.*
import android.content.*
import android.os.*
import com.example.core.AutopilotForegroundService
import com.example.data.local.*
import com.example.domain.engine.AutopilotConfigStore
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.UUID

internal class SpotMonitorService:Service() {
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private var task:Job?=null
    private var current:Session?=null
    init { com.example.core.AccountServiceWork.register(checkNotNull(scope.coroutineContext[Job])) }
    private class Session(
        val plans: List<SpotPlan>, val credentials: EncryptedExchangeCredentials, val playUserId: String?
    ) {
        val token=UUID.randomUUID().toString()
        val until=SystemClock.elapsedRealtime()+18_000_000L
    }
    companion object {
        private const val CHANNEL="spot_monitor"
        private const val ID=48191
        @Volatile private var session:Session?=null
        val active=MutableStateFlow(false)
        val status=MutableStateFlow("")
        // The dedicated password reviewer must never be able to arm the production candidate.
        fun playSpotUserId(): String? = runCatching {
            val user = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser ?: return null
            user.uid.takeIf { !user.isAnonymous && user.isEmailVerified &&
                !com.example.core.isPasswordSession(user) &&
                user.providerData.any { provider -> provider.providerId == "google.com" } }
        }.getOrNull()

        fun begin(ctx:Context,plans:List<SpotPlan>,credentials:EncryptedExchangeCredentials):Boolean {
            if (!ReviewTrading.spotSessionEnabled) return false
            val playUserId = if (ReviewTrading.playSpotCandidate) playSpotUserId() ?: return false else null
            if (plans.isEmpty() || plans.map { it.venue }.distinct().size != plans.size ||
                plans.any { plan -> plan.limits.isEmpty() || plan.limits.values.any { !it.withoutFixedCaps } }) return false
            if (com.example.core.AccountDeletionRecovery.load(ctx).retryLocalCleanup) return false
            val nm=ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CHANNEL,"Live spot monitoring",NotificationManager.IMPORTANCE_LOW))
            if (!nm.areNotificationsEnabled() || nm.getNotificationChannel(CHANNEL).importance==0 ||
                session!=null || !AutopilotConfigStore.tryAcquireCycleLock("spot_screen")) return false
            val s=Session(plans.toList(),credentials,playUserId)
            session=s
            active.value=true
            status.value="Starting monitor…"
            return try {
                check(ctx.startForegroundService(Intent(ctx,SpotMonitorService::class.java).setAction(s.token))!=null)
                Handler(Looper.getMainLooper()).postDelayed({
                    if(session===s && status.value=="Starting monitor…") stop(ctx)
                },15000)
                true
            } catch(_:Exception) { finish(s); false }
        }
        private fun finish(s:Session) {
            if(session!==s) return
            session=null
            active.value=false
            status.value="Monitoring ended. Check positions and orders at each exchange."
            AutopilotConfigStore.releaseCycleLock("spot_screen")
        }
        fun stop(ctx:Context) {
            session?.let { finish(it) }
            ctx.stopService(Intent(ctx,SpotMonitorService::class.java))
        }
    }
    override fun onBind(intent:Intent):IBinder?=null
    private fun notification(s:Session):Notification {
        val stop=PendingIntent.getService(this,ID,Intent(this,SpotMonitorService::class.java)
            .setAction("stop-"+s.token),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("LG Digital · Live spot monitoring")
            .setContentText(status.value).setStyle(Notification.BigTextStyle().bigText(status.value))
            .setOngoing(true).setOnlyAlertOnce(true)
            .addAction(Notification.Action.Builder(android.R.drawable.ic_delete,"Stop all",stop).build()).build()
    }
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
        if (com.example.core.AccountDeletionRecovery.load(this).retryLocalCleanup) {
            stop(this)
            return START_NOT_STICKY
        }
        val s=session
        if(s==null) { stopSelf(); return START_NOT_STICKY }
        if(intent?.action=="stop-"+s.token) { stop(this); return START_NOT_STICKY }
        if(intent?.action!=s.token || current===s) return START_NOT_STICKY
        current=s
        val list=s.plans
        val label=list.joinToString { it.venue.name+" "+it.limits.keys.joinToString("/") }
        status.value="$label · checking"
        try { startForeground(ID,notification(s)) } catch(_:Exception) { stop(this); return START_NOT_STICKY }
        task=scope.launch {
            try {
                val now=System.currentTimeMillis()
                check(list.all { now-it.funds.timestamp in 0..120000L })
                fun open()=session===s && SystemClock.elapsedRealtime()<s.until &&
                    (!ReviewTrading.playSpotCandidate || (s.playUserId != null && playSpotUserId() == s.playUserId)) &&
                    !AutopilotForegroundService.isAutopilotArmedPref(applicationContext)
                val grants=list.associate { p -> p.venue to SpotGrant(p.binding,now+18000000L,p.limits,p.markets,
                    { open() && !AutopilotConfigStore.isManualEntriesHalted(applicationContext) },{open()}) }
                val n=list.find { it.venue==SpotVenue.NDAX }
                val portfolio=list.find { it.venue==SpotVenue.COINBASE }?.portfolio.orEmpty()
                val results=mutableMapOf<SpotVenue,SpotResult>()
                withTimeout(18000000L) {
                    ParallelAutopilot(applicationContext,EncryptedExchangeCredentialStore(applicationContext),
                        MarketApiClient(),::open).run(grants,portfolio,n?.oms?:0,n?.account?:0,n?.products.orEmpty(),expected=s.credentials) { v,r ->
                        scope.launch {
                            if(session===s) {
                                results[v]=r
                                status.value=label+"\n"+results.entries.joinToString { it.key.name+" "+it.value.name }+
                                    " · "+java.text.SimpleDateFormat("HH:mm:ss",java.util.Locale.US).format(java.util.Date())
                                getSystemService(NotificationManager::class.java).notify(ID,notification(s))
                            }
                        }
                    }
                }
            } catch(_:Exception) { /* Never re-arm automatically. */ }
            finally { if(session===s) { finish(s); stopSelf() } }
        }
        return START_NOT_STICKY
    }
    override fun onTimeout(startId:Int,fgsType:Int) { stop(this) }
    override fun onDestroy() {
        current?.let { finish(it) }
        scope.cancel()
        super.onDestroy()
    }
}
