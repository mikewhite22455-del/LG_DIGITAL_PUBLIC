package com.example.core

import android.content.Context
import com.example.data.local.EncryptedExchangeCredentialStore
import com.example.data.remote.AsicFarmClient
import com.example.data.remote.NiceHashAuthCredentials
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

data class HomeMineWatchdogSummary(
    val rigsChecked: Int = 0,
    val rigsOnline: Int = 0,
    val poolsChecked: Int = 0,
    val onlinePoolWorkers: Int = 0,
    val peakTempC: Double = 0.0,
    val alertsDispatched: Int = 0
)

/**
 * Play-compliant remote telemetry watchdog for Bitmain Antminer Z15 Pro LAN rigs
 * and remote NiceHash / 2Miners pool accounts. Dispatches local Android alerts if
 * hashboard temperature exceeds the configured threshold or if a running rig/worker drops offline.
 */
object HomeMineWatchdog {

    suspend fun runHealthCheck(context: Context): HomeMineWatchdogSummary = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val cfg = AsicFarmStore.loadWatchdogConfig(appContext)
        if (!cfg.enabled) return@withContext HomeMineWatchdogSummary()

        val rigs = AsicFarmStore.loadRigs(appContext)
        val pools = AsicFarmStore.loadPoolAccounts(appContext)
        if (rigs.isEmpty() && pools.isEmpty()) return@withContext HomeMineWatchdogSummary()

        val client = AsicFarmClient()
        var rigsOnline = 0
        var peakTemp = 0.0
        var alertsSent = 0

        for (rig in rigs) {
            val stats = runCatching { client.pollLanRig(rig) }.getOrNull() ?: continue
            val wasOnline = AsicFarmStore.wasTargetPreviouslyOnline(appContext, "rig_${rig.id}")
            if (stats.online) {
                rigsOnline++
                if (stats.maxTempC > peakTemp) peakTemp = stats.maxTempC
                AsicFarmStore.setTargetOnlineState(appContext, "rig_${rig.id}", true)

                if (stats.maxTempC >= cfg.maxTempAlertC &&
                    AsicFarmStore.canNotifyWatchdogEvent(appContext, "temp_${rig.id}", cooldownMs = 20L * 60_000L)
                ) {
                    val tempStr = String.format(Locale.US, "%.1f°C", stats.maxTempC)
                    val limitStr = String.format(Locale.US, "%.0f°C", cfg.maxTempAlertC)
                    AlertNotificationManager.postAlertNotification(
                        context = appContext,
                        notificationId = ("mine_temp_${rig.id}".hashCode() and 0x7FFFFFFF).coerceAtLeast(8100),
                        title = "Z15 Pro Overheat Alert · ${rig.nickname}",
                        body = "Peak hashboard temp reached $tempStr (threshold $limitStr) at ${rig.host}. Check airflow & fan RPM."
                    )
                    AsicFarmStore.markWatchdogEventNotified(appContext, "temp_${rig.id}")
                    alertsSent++
                }
            } else {
                if (cfg.alertOnOffline && wasOnline &&
                    AsicFarmStore.canNotifyWatchdogEvent(appContext, "offline_${rig.id}", cooldownMs = 30L * 60_000L)
                ) {
                    AlertNotificationManager.postAlertNotification(
                        context = appContext,
                        notificationId = ("mine_off_${rig.id}".hashCode() and 0x7FFFFFFF).coerceAtLeast(8200),
                        title = "Z15 Pro Rig Offline · ${rig.nickname}",
                        body = "Lost CGMiner telemetry from ${rig.host}:${rig.port}. Verify power, Ethernet, or Wi-Fi connection."
                    )
                    AsicFarmStore.markWatchdogEventNotified(appContext, "offline_${rig.id}")
                    alertsSent++
                }
                AsicFarmStore.setTargetOnlineState(appContext, "rig_${rig.id}", false)
            }
        }

        val cred = runCatching { EncryptedExchangeCredentialStore(appContext).getCredentials() }.getOrNull()
        val nhAuth = NiceHashAuthCredentials(
            orgId = cred?.niceHashOrgId.orEmpty(),
            apiKey = cred?.niceHashApiKey.orEmpty(),
            apiSecret = cred?.niceHashApiSecret.orEmpty()
        )
        val fallbackPrices = mapOf("BTC" to 92_000.0, "ZEC" to 48.0, "ZEN" to 12.0)

        var totalPoolWorkers = 0
        for (pool in pools) {
            val snap = runCatching {
                client.pollRemotePoolAccount(pool, fallbackPrices, nhAuth)
            }.getOrNull() ?: continue
            val isActivelyMining = snap.online && snap.onlineWorkers > 0
            val wasMining = AsicFarmStore.wasTargetPreviouslyOnline(appContext, "pool_${pool.id}")
            if (isActivelyMining) {
                totalPoolWorkers += snap.onlineWorkers
                AsicFarmStore.setTargetOnlineState(appContext, "pool_${pool.id}", true)
            } else if (snap.online && snap.onlineWorkers == 0) {
                if (cfg.alertOnOffline && wasMining &&
                    AsicFarmStore.canNotifyWatchdogEvent(appContext, "pool_off_${pool.id}", cooldownMs = 30L * 60_000L)
                ) {
                    AlertNotificationManager.postAlertNotification(
                        context = appContext,
                        notificationId = ("pool_off_${pool.id}".hashCode() and 0x7FFFFFFF).coerceAtLeast(8300),
                        title = "Home Mine Pool Dropped · ${pool.label}",
                        body = "${pool.provider.label} reports 0 active workers for ${pool.walletAddress.take(12)}... Check your Z15 Pro rigs."
                    )
                    AsicFarmStore.markWatchdogEventNotified(appContext, "pool_off_${pool.id}")
                    alertsSent++
                }
                AsicFarmStore.setTargetOnlineState(appContext, "pool_${pool.id}", false)
            }
        }

        HomeMineWatchdogSummary(
            rigsChecked = rigs.size,
            rigsOnline = rigsOnline,
            poolsChecked = pools.size,
            onlinePoolWorkers = totalPoolWorkers,
            peakTempC = peakTemp,
            alertsDispatched = alertsSent
        )
    }
}
