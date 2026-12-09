package com.example.data.remote

import com.example.BuildConfig
import com.example.core.RemoteMiningPoolProvider
import com.example.core.SavedAsicRigConfig
import com.example.core.SavedRemotePoolAccount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.max

data class NiceHashAuthCredentials(
    val orgId: String = "",
    val apiKey: String = "",
    val apiSecret: String = ""
) {
    val isConfigured: Boolean
        get() = orgId.isNotBlank() && apiKey.isNotBlank() && apiSecret.isNotBlank()
}

data class AsicHashboardStats(
    val index: Int,
    val activeChips: Int,
    val hashrate: Double,
    val pcbTempC: Double,
    val chipTempC: Double
)

data class AsicPoolStatus(
    val url: String,
    val worker: String,
    val status: String,
    val accepted: Long,
    val rejected: Long,
    val isStratumActive: Boolean
)

data class AsicRigTelemetry(
    val rigId: String,
    val online: Boolean,
    val firmwareType: String = "",
    val realtimeHashrate: Double = 0.0,
    val averageHashrate: Double = 0.0,
    val hashrate30m: Double = 0.0,
    val unitLabel: String = "kSol/s",
    val uptimeSeconds: Long = 0L,
    val acceptedShares: Long = 0L,
    val rejectedShares: Long = 0L,
    val staleShares: Long = 0L,
    val hardwareErrors: Long = 0L,
    val rejectRatePct: Double = 0.0,
    val maxTempC: Double = 0.0,
    val boardTempsC: List<Double> = emptyList(),
    val fanRpms: List<Int> = emptyList(),
    val hashboards: List<AsicHashboardStats> = emptyList(),
    val activePools: List<AsicPoolStatus> = emptyList(),
    val primaryPoolUrl: String = "",
    val primaryWorker: String = "",
    val latencyMs: Long = 0L,
    val errorMessage: String? = null,
    val polledAtMs: Long = System.currentTimeMillis()
) {
    val thermalStatus: String
        get() = when {
            !online -> "OFFLINE"
            maxTempC <= 0.0 -> "OK"
            maxTempC >= 82.0 -> "HOT"
            maxTempC >= 74.0 -> "WARM"
            else -> "COOL"
        }
}

data class DiscoveredLanAsic(
    val ipAddress: String,
    val port: Int,
    val modelLabel: String,
    val realtimeHashrate: Double,
    val unitLabel: String,
    val latencyMs: Long
)

data class RemotePoolWorkerTelemetry(
    val name: String,
    val currentHashrateRaw: Double,
    val avgHashrateRaw: Double,
    val formattedHashrate: String,
    val shares: Long,
    val invalidShares: Long,
    val staleShares: Long,
    val offline: Boolean,
    val lastSeenEpochSec: Long
)

data class RemotePoolSnapshot(
    val accountId: String,
    val online: Boolean,
    val provider: RemoteMiningPoolProvider,
    val coinSymbol: String,
    val unpaidBalanceCoin: Double = 0.0,
    val immatureBalanceCoin: Double = 0.0,
    val totalPaidCoin: Double = 0.0,
    val unpaidBalanceUsd: Double = 0.0,
    val totalHashrateFormatted: String = "0 kSol/s",
    val totalHashrateKsol: Double = 0.0,
    val onlineWorkers: Int = 0,
    val offlineWorkers: Int = 0,
    val dailyEstRevenueUsd: Double = 0.0,
    val workers: List<RemotePoolWorkerTelemetry> = emptyList(),
    val errorMessage: String? = null,
    val polledAtMs: Long = System.currentTimeMillis()
)

data class FleetEconomicsSummary(
    val activeKsolPerSec: Double,
    val ratedKsolPerSec: Double,
    val totalWatts: Int,
    val dailyKwh: Double,
    val dailyPowerCostUsd: Double,
    val monthlyPowerCostUsd: Double,
    val dailyGrossRevenueUsd: Double,
    val dailyGrossZec: Double,
    val dailyNetProfitUsd: Double,
    val monthlyNetProfitUsd: Double,
    val breakEvenUsdPerKwh: Double,
    val rateSourceLabel: String
)

/**
 * Real-hardware remote telemetry client for Bitmain Antminer Z15 Pro (and other CGMiner/BMMiner ASICs)
 * over local LAN TCP port 4028 plus away-from-home HTTPS mining pool monitoring (2Miners ZEC/ZEN, NiceHash).
 * Performs ZERO on-device cryptocurrency mining (100% Google Play Policy compliant).
 */
class AsicFarmClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()
) {

    /**
     * Queries a Bitmain Antminer Z15 Pro (or any CGMiner/BMMiner ASIC) directly over TCP port 4028.
     */
    suspend fun pollLanRig(rig: SavedAsicRigConfig): AsicRigTelemetry = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        val cleanHost = rig.host.trim()
        if (!isValidHostOrIp(cleanHost)) {
            return@withContext AsicRigTelemetry(
                rigId = rig.id,
                online = false,
                unitLabel = rig.unitLabel,
                errorMessage = "Enter a valid local IP (e.g. 192.168.1.105) or Tailscale/LAN hostname."
            )
        }

        try {
            val summaryRaw = sendCgMinerCommand(cleanHost, rig.port, """{"command":"summary"}""", 2600)
            val statsRaw = runCatching { sendCgMinerCommand(cleanHost, rig.port, """{"command":"stats"}""", 2600) }.getOrNull()
            val poolsRaw = runCatching { sendCgMinerCommand(cleanHost, rig.port, """{"command":"pools"}""", 2600) }.getOrNull()
            val latencyMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)

            val summaryJson = JSONObject(summaryRaw)
            val summaryObj = summaryJson.optJSONArray("SUMMARY")?.optJSONObject(0) ?: JSONObject()

            val ghs5s = readDouble(summaryObj, "GHS 5s", "MHS 5s", "KHS 5s", "RT")
            val ghsAv = readDouble(summaryObj, "GHS av", "MHS av", "KHS av", "AV")
            val ghs30m = readDouble(summaryObj, "GHS 30m", "MHS 30m", "GHS av")

            val isEquihash = rig.algorithm.contains("equihash", ignoreCase = true) ||
                rig.modelName.contains("z15", ignoreCase = true) ||
                rig.unitLabel.contains("sol", ignoreCase = true)

            val unit = if (isEquihash) "kSol/s" else rig.unitLabel
            val realtimeRate = normalizeAsicRate(ghs5s.takeIf { it > 0.0 } ?: ghsAv, unit, summaryObj)
            val avgRate = normalizeAsicRate(ghsAv.takeIf { it > 0.0 } ?: ghs5s, unit, summaryObj)
            val rate30m = normalizeAsicRate(ghs30m.takeIf { it > 0.0 } ?: avgRate, unit, summaryObj)

            val elapsed = summaryObj.optLong("Elapsed", 0L).coerceAtLeast(0L)
            val accepted = summaryObj.optLong("Accepted", 0L).coerceAtLeast(0L)
            val rejected = summaryObj.optLong("Rejected", 0L).coerceAtLeast(0L)
            val stale = summaryObj.optLong("Stale", 0L).coerceAtLeast(0L)
            val hwErrors = summaryObj.optLong("Hardware Errors", 0L).coerceAtLeast(0L)
            val totalShares = accepted + rejected + stale
            val rejectPct = if (totalShares > 0L) (rejected.toDouble() / totalShares.toDouble()) * 100.0 else 0.0

            // Parse hardware stats (temps, fans, hashboard chains)
            var firmwareType = rig.modelName
            val fans = mutableListOf<Int>()
            val temps = mutableListOf<Double>()
            val boards = mutableListOf<AsicHashboardStats>()

            if (!statsRaw.isNullOrBlank()) {
                runCatching {
                    val statsRoot = JSONObject(statsRaw)
                    val statsArr = statsRoot.optJSONArray("STATS")
                    if (statsArr != null) {
                        for (i in 0 until statsArr.length()) {
                            val obj = statsArr.optJSONObject(i) ?: continue
                            val typeStr = obj.optString("Type").trim()
                            if (typeStr.isNotBlank()) firmwareType = typeStr

                            // Fans: fan1..fan4
                            for (f in 1..6) {
                                val rpm = obj.optInt("fan$f", 0)
                                if (rpm > 0) fans += rpm
                            }

                            // Board temps & chip temps across Antminer Z15 Pro / CGMiner variants
                            for (b in 1..4) {
                                val acn = obj.optInt("chain_acn$b", 0)
                                val chainRate = parseFlexibleNumber(obj.opt("chain_rate$b"))
                                val pcbTemp = max(
                                    parseTempField(obj, "temp_pcb$b"),
                                    parseTempField(obj, "temp$b")
                                )
                                val chipTemp = max(
                                    parseTempField(obj, "temp_chip$b"),
                                    parseTempField(obj, "temp2_$b")
                                )
                                val bestTemp = max(chipTemp, pcbTemp)
                                if (bestTemp > 0.0) temps += bestTemp
                                if (acn > 0 || chainRate > 0.0 || bestTemp > 0.0) {
                                    boards += AsicHashboardStats(
                                        index = b,
                                        activeChips = acn,
                                        hashrate = chainRate,
                                        pcbTempC = pcbTemp,
                                        chipTempC = chipTemp.takeIf { it > 0.0 } ?: pcbTemp
                                    )
                                }
                            }

                            // Fallback temp_max / temp_pic / temp_board keys
                            if (temps.isEmpty()) {
                                val fallbackKeys = listOf("temp_max", "temp_chip", "temp_board", "Temp")
                                fallbackKeys.forEach { k ->
                                    val v = parseTempField(obj, k)
                                    if (v > 0.0) temps += v
                                }
                            }
                        }
                    }
                }
            }

            // Parse active stratum pools
            val pools = mutableListOf<AsicPoolStatus>()
            if (!poolsRaw.isNullOrBlank()) {
                runCatching {
                    val poolsRoot = JSONObject(poolsRaw)
                    val poolsArr = poolsRoot.optJSONArray("POOLS")
                    if (poolsArr != null) {
                        for (i in 0 until poolsArr.length()) {
                            val p = poolsArr.optJSONObject(i) ?: continue
                            val url = p.optString("URL").trim()
                            if (url.isBlank()) continue
                            pools += AsicPoolStatus(
                                url = url,
                                worker = p.optString("User").trim(),
                                status = p.optString("Status").ifBlank { "Unknown" },
                                accepted = p.optLong("Accepted", 0L),
                                rejected = p.optLong("Rejected", 0L),
                                isStratumActive = p.optBoolean("Stratum Active", false)
                            )
                        }
                    }
                }
            }

            val primaryPool = pools.firstOrNull { it.isStratumActive } ?: pools.firstOrNull()

            AsicRigTelemetry(
                rigId = rig.id,
                online = true,
                firmwareType = firmwareType,
                realtimeHashrate = realtimeRate,
                averageHashrate = avgRate,
                hashrate30m = rate30m,
                unitLabel = unit,
                uptimeSeconds = elapsed,
                acceptedShares = accepted,
                rejectedShares = rejected,
                staleShares = stale,
                hardwareErrors = hwErrors,
                rejectRatePct = rejectPct,
                maxTempC = temps.maxOrNull() ?: 0.0,
                boardTempsC = temps.distinct(),
                fanRpms = fans.take(4),
                hashboards = boards.distinctBy { it.index }.sortedBy { it.index },
                activePools = pools,
                primaryPoolUrl = primaryPool?.url.orEmpty(),
                primaryWorker = primaryPool?.worker.orEmpty(),
                latencyMs = latencyMs,
                errorMessage = null,
                polledAtMs = System.currentTimeMillis()
            )
        } catch (e: Exception) {
            val friendly = when {
                e.message?.contains("ECONNREFUSED", ignoreCase = true) == true ->
                    "Port ${rig.port} refused connection on $cleanHost — verify Antminer is booted and API port ${rig.port} is open."
                e.message?.contains("timed out", ignoreCase = true) == true ||
                    e.message?.contains("timeout", ignoreCase = true) == true ->
                    "Timed out reaching $cleanHost:${rig.port} — make sure phone is on the same Wi-Fi LAN (or VPN/Tailscale), or use Remote Pool Watch when away."
                e.message?.contains("EHOSTUNREACH", ignoreCase = true) == true ||
                    e.message?.contains("ENETUNREACH", ignoreCase = true) == true ->
                    "Host $cleanHost unreachable from this network — connect to home Wi-Fi or VPN."
                else -> "Connection check failed ($cleanHost:${rig.port}): ${e.localizedMessage ?: "Unreachable"}"
            }
            AsicRigTelemetry(
                rigId = rig.id,
                online = false,
                unitLabel = rig.unitLabel,
                errorMessage = friendly,
                polledAtMs = System.currentTimeMillis()
            )
        }
    }

    /**
     * Detects the device's current private LAN IPv4 prefix (e.g. "192.168.1") without needing Location permissions.
     */
    fun detectLocalSubnetPrefix(): String {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback) continue
                for (addr in iface.inetAddresses.toList()) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        if (ip.startsWith("192.168.") || ip.startsWith("10.") || ip.startsWith("172.")) {
                            val parts = ip.split(".")
                            if (parts.size == 4) {
                                return@runCatching "${parts[0]}.${parts[1]}.${parts[2]}"
                            }
                        }
                    }
                }
            }
            "192.168.1"
        }.getOrDefault("192.168.1")
    }

    /**
     * Concurrently probes a /24 home LAN subnet on TCP port 4028 to discover running Antminer Z15 Pro rigs.
     */
    suspend fun scanLanSubnetForAsics(
        subnetPrefix: String,
        port: Int = 4028
    ): List<DiscoveredLanAsic> = withContext(Dispatchers.IO) {
        val cleanedPrefix = subnetPrefix.trim().trimEnd('.')
        val octets = cleanedPrefix.split(".")
        if (octets.size != 3 || octets.any { it.toIntOrNull() !in 0..255 }) {
            return@withContext emptyList()
        }

        val semaphore = Semaphore(36)
        coroutineScope {
            (1..254).map { hostOctet ->
                async {
                    semaphore.withPermit {
                        val ip = "$cleanedPrefix.$hostOctet"
                        probeSingleLanHost(ip, port)
                    }
                }
            }.awaitAll().filterNotNull().sortedBy { it.ipAddress }
        }
    }

    private fun probeSingleLanHost(ip: String, port: Int): DiscoveredLanAsic? {
        val start = System.currentTimeMillis()
        return runCatching {
            val summaryRaw = sendCgMinerCommand(ip, port, """{"command":"summary"}""", 420)
            val summaryJson = JSONObject(summaryRaw)
            val summaryObj = summaryJson.optJSONArray("SUMMARY")?.optJSONObject(0) ?: return null
            val statsRaw = runCatching { sendCgMinerCommand(ip, port, """{"command":"stats"}""", 500) }.getOrNull()
            var modelLabel = "Antminer ASIC"
            if (!statsRaw.isNullOrBlank()) {
                val statsArr = JSONObject(statsRaw).optJSONArray("STATS")
                if (statsArr != null) {
                    for (i in 0 until statsArr.length()) {
                        val t = statsArr.optJSONObject(i)?.optString("Type")?.trim().orEmpty()
                        if (t.isNotBlank()) {
                            modelLabel = t
                            break
                        }
                    }
                }
            }
            val isZ15 = modelLabel.contains("z15", ignoreCase = true) ||
                modelLabel.contains("equihash", ignoreCase = true)
            val unit = if (isZ15) "kSol/s" else "TH/s"
            val rawRate = readDouble(summaryObj, "GHS 5s", "GHS av", "MHS 5s")
            val normalized = normalizeAsicRate(rawRate, unit, summaryObj)
            DiscoveredLanAsic(
                ipAddress = ip,
                port = port,
                modelLabel = modelLabel,
                realtimeHashrate = normalized,
                unitLabel = unit,
                latencyMs = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            )
        }.getOrNull()
    }

    /**
     * Fetches away-from-home live mining worker & payout stats over HTTPS (works on cellular anywhere).
     */
    suspend fun pollRemotePoolAccount(
        account: SavedRemotePoolAccount,
        spotPricesUsd: Map<String, Double>,
        niceHashAuth: NiceHashAuthCredentials = NiceHashAuthCredentials()
    ): RemotePoolSnapshot = withContext(Dispatchers.IO) {
        val cleanAddr = account.walletAddress.trim()
        if (cleanAddr.isBlank()) {
            return@withContext RemotePoolSnapshot(
                accountId = account.id,
                online = false,
                provider = account.provider,
                coinSymbol = account.provider.coinSymbol,
                errorMessage = "Wallet / mining address is empty."
            )
        }

        return@withContext when (account.provider) {
            RemoteMiningPoolProvider.TWO_MINERS_ZEC ->
                fetch2MinersAccount(account, "https://zec.2miners.com/api/accounts/", "ZEC", 1e8, spotPricesUsd["ZEC"] ?: 45.0)
            RemoteMiningPoolProvider.TWO_MINERS_ZEC_SOLO ->
                fetch2MinersAccount(account, "https://solo-zec.2miners.com/api/accounts/", "ZEC", 1e8, spotPricesUsd["ZEC"] ?: 45.0)
            RemoteMiningPoolProvider.TWO_MINERS_ZEN ->
                fetch2MinersAccount(account, "https://zen.2miners.com/api/accounts/", "ZEN", 1e8, spotPricesUsd["ZEN"] ?: 12.0)
            RemoteMiningPoolProvider.NICEHASH_EXTERNAL ->
                fetchNiceHashAccount(account, spotPricesUsd["BTC"] ?: 95_000.0, niceHashAuth)
        }
    }

    private fun fetch2MinersAccount(
        account: SavedRemotePoolAccount,
        baseUrl: String,
        coinSymbol: String,
        divisor: Double,
        coinPriceUsd: Double
    ): RemotePoolSnapshot {
        return try {
            val encoded = URLEncoder.encode(account.walletAddress.trim(), "UTF-8")
            val body = httpGet("$baseUrl$encoded")
            val root = JSONObject(body)
            val stats = root.optJSONObject("stats") ?: JSONObject()

            val unpaid = stats.optDouble("balance", 0.0) / divisor
            val immature = stats.optDouble("immature", 0.0) / divisor
            val paid = stats.optDouble("paid", 0.0) / divisor

            val workersObj = root.optJSONObject("workers") ?: JSONObject()
            val workers = mutableListOf<RemotePoolWorkerTelemetry>()
            val keys = workersObj.keys()
            var totalSolPerSec = 0.0
            var onlineCount = 0
            var offlineCount = 0

            while (keys.hasNext()) {
                val workerName = keys.next()
                val w = workersObj.optJSONObject(workerName) ?: continue
                val hr = w.optDouble("hr", 0.0)
                val hr2 = w.optDouble("hr2", hr)
                val offline = w.optBoolean("offline", false)
                if (offline) offlineCount++ else {
                    onlineCount++
                    totalSolPerSec += hr
                }
                workers += RemotePoolWorkerTelemetry(
                    name = workerName,
                    currentHashrateRaw = hr,
                    avgHashrateRaw = hr2,
                    formattedHashrate = formatEquihashSolRate(hr),
                    shares = w.optLong("shares", 0L),
                    invalidShares = w.optLong("invalid", 0L),
                    staleShares = w.optLong("stale", 0L),
                    offline = offline,
                    lastSeenEpochSec = w.optLong("lastBeat", 0L)
                )
            }

            // Fallback to top-level currentHashrate if worker list was summarized
            val effectiveSolPerSec = if (totalSolPerSec > 0.0) totalSolPerSec else root.optDouble("currentHashrate", 0.0)
            val totalKsol = effectiveSolPerSec / 1000.0

            // Sum last 24h rewards if provided by 2Miners sumrewards
            var dailyCoin = 0.0
            val sumRewards = root.optJSONArray("sumrewards")
            if (sumRewards != null) {
                for (i in 0 until sumRewards.length()) {
                    val item = sumRewards.optJSONObject(i) ?: continue
                    if (item.optInt("inverval", item.optInt("interval", 0)) == 86400) {
                        dailyCoin = item.optDouble("reward", 0.0) / divisor
                        break
                    }
                }
            }

            RemotePoolSnapshot(
                accountId = account.id,
                online = true,
                provider = account.provider,
                coinSymbol = coinSymbol,
                unpaidBalanceCoin = unpaid,
                immatureBalanceCoin = immature,
                totalPaidCoin = paid,
                unpaidBalanceUsd = (unpaid + immature) * coinPriceUsd,
                totalHashrateFormatted = formatEquihashSolRate(effectiveSolPerSec),
                totalHashrateKsol = totalKsol,
                onlineWorkers = onlineCount,
                offlineWorkers = offlineCount,
                dailyEstRevenueUsd = dailyCoin * coinPriceUsd,
                workers = workers.sortedWith(compareBy<RemotePoolWorkerTelemetry> { it.offline }.thenByDescending { it.currentHashrateRaw }),
                errorMessage = null,
                polledAtMs = System.currentTimeMillis()
            )
        } catch (e: Exception) {
            RemotePoolSnapshot(
                accountId = account.id,
                online = false,
                provider = account.provider,
                coinSymbol = coinSymbol,
                errorMessage = "Pool sync failed (${account.provider.label}): ${e.localizedMessage ?: "Check address"}",
                polledAtMs = System.currentTimeMillis()
            )
        }
    }

    private fun fetchNiceHashAccount(
        account: SavedRemotePoolAccount,
        btcPriceUsd: Double,
        niceHashAuth: NiceHashAuthCredentials
    ): RemotePoolSnapshot {
        val cleanAddr = account.walletAddress.trim()
        val isInternalNhAddress = cleanAddr.startsWith("NH", ignoreCase = true)

        if (isInternalNhAddress && !niceHashAuth.isConfigured) {
            return RemotePoolSnapshot(
                accountId = account.id,
                online = false,
                provider = account.provider,
                coinSymbol = "BTC",
                errorMessage = "Internal NiceHash Mining Address saved! NiceHash blocks public lookup on NH... accounts — add your read-only NiceHash API Key (Org ID + Key + Secret with View Mining Data) below to sync live cloud rig stats, or use Scan LAN on home Wi-Fi.",
                polledAtMs = System.currentTimeMillis()
            )
        }

        return try {
            val body = if (isInternalNhAddress || niceHashAuth.isConfigured) {
                signedNiceHashGet(
                    path = "/main/api/v2/mining/rigs2",
                    queryString = "",
                    auth = niceHashAuth
                )
            } else {
                val encoded = URLEncoder.encode(cleanAddr, "UTF-8")
                httpGet("https://api2.nicehash.com/main/api/v2/mining/external/$encoded/rigs2")
            }
            val root = JSONObject(body)
            val unpaidBtc = root.optDouble("unpaidAmount", 0.0)
            val extBalanceBtc = root.optDouble("externalBalance", 0.0)
            val totalProfBtcDay = root.optDouble("totalProfitability", 0.0)

            val rigsArr = root.optJSONArray("miningRigs") ?: root.optJSONArray("rigs")
            val workers = mutableListOf<RemotePoolWorkerTelemetry>()
            var onlineCount = 0
            var offlineCount = 0
            var totalKsol = 0.0

            if (rigsArr != null) {
                for (i in 0 until rigsArr.length()) {
                    val r = rigsArr.optJSONObject(i) ?: continue
                    val name = r.optString("name").ifBlank { r.optString("rigId", "Rig #${i + 1}") }
                    val status = r.optString("minerStatus", r.optString("status", "UNKNOWN"))
                    val isOffline = !status.equals("MINING", ignoreCase = true)
                    if (isOffline) offlineCount++ else onlineCount++

                    var speedKsol = 0.0
                    var accepted = 0L
                    var rejected = 0L
                    val statsArr = r.optJSONArray("stats")
                    if (statsArr != null) {
                        for (s in 0 until statsArr.length()) {
                            val st = statsArr.optJSONObject(s) ?: continue
                            val spd = st.optDouble("speedAccepted", 0.0)
                            if (spd > 0.0) speedKsol += spd
                            accepted += st.optLong("sharesAccepted", 0L)
                            rejected += st.optLong("sharesRejectedTotal", 0L)
                        }
                    }
                    if (!isOffline) totalKsol += speedKsol

                    workers += RemotePoolWorkerTelemetry(
                        name = name,
                        currentHashrateRaw = speedKsol * 1000.0,
                        avgHashrateRaw = speedKsol * 1000.0,
                        formattedHashrate = if (speedKsol > 0.0) "${"%.1f".format(Locale.US, speedKsol)} kSol/s" else status,
                        shares = accepted,
                        invalidShares = rejected,
                        staleShares = 0L,
                        offline = isOffline,
                        lastSeenEpochSec = System.currentTimeMillis() / 1000L
                    )
                }
            }

            RemotePoolSnapshot(
                accountId = account.id,
                online = true,
                provider = account.provider,
                coinSymbol = "BTC",
                unpaidBalanceCoin = unpaidBtc,
                immatureBalanceCoin = 0.0,
                totalPaidCoin = extBalanceBtc,
                unpaidBalanceUsd = (unpaidBtc + extBalanceBtc) * btcPriceUsd,
                totalHashrateFormatted = "${"%.1f".format(Locale.US, totalKsol)} kSol/s",
                totalHashrateKsol = totalKsol,
                onlineWorkers = onlineCount,
                offlineWorkers = offlineCount,
                dailyEstRevenueUsd = totalProfBtcDay * btcPriceUsd,
                workers = workers,
                errorMessage = null,
                polledAtMs = System.currentTimeMillis()
            )
        } catch (e: Exception) {
            RemotePoolSnapshot(
                accountId = account.id,
                online = false,
                provider = account.provider,
                coinSymbol = "BTC",
                errorMessage = "NiceHash external miner lookup failed: ${e.localizedMessage ?: "Verify mining address"}",
                polledAtMs = System.currentTimeMillis()
            )
        }
    }

    /**
     * Computes live Z15 Pro fleet revenue, electricity cost, and net profit using real NiceHash Equihash
     * paying rate and live BTC/ZEC spot prices.
     */
    fun computeFleetEconomics(
        rigs: List<SavedAsicRigConfig>,
        telemetryByRigId: Map<String, AsicRigTelemetry>,
        remotePools: Map<String, RemotePoolSnapshot>,
        equihashBtcPerMsolDay: Double?,
        btcPriceUsd: Double,
        zecPriceUsd: Double,
        defaultElectricityRateUsd: Double
    ): FleetEconomicsSummary {
        val safeBtc = btcPriceUsd.coerceAtLeast(1000.0)
        val safeZec = zecPriceUsd.coerceAtLeast(1.0)

        // Sum live LAN kSol/s if rigs are online; fallback to remote pool kSol/s; otherwise configured rated capacity
        val liveLanKsol = rigs.sumOf { rig ->
            val t = telemetryByRigId[rig.id]
            if (t != null && t.online && t.realtimeHashrate > 0.0 && t.unitLabel.contains("sol", ignoreCase = true)) {
                t.realtimeHashrate
            } else {
                0.0
            }
        }
        val remoteKsol = remotePools.values.filter { it.online }.sumOf { it.totalHashrateKsol }
        val ratedKsol = if (rigs.isNotEmpty()) {
            rigs.sumOf { it.ratedHashrate }
        } else {
            840.0 // Reference single Bitmain Antminer Z15 Pro
        }
        val activeKsol = when {
            liveLanKsol > 0.0 -> liveLanKsol
            remoteKsol > 0.0 -> remoteKsol
            else -> ratedKsol
        }

        val totalWatts = if (rigs.isNotEmpty()) {
            rigs.sumOf { it.ratedWatts }
        } else {
            2780
        }
        val effectiveRateKwh = if (rigs.isNotEmpty()) {
            rigs.map { it.electricityUsdPerKwh }.average()
        } else {
            defaultElectricityRateUsd
        }

        val dailyKwh = (totalWatts / 1000.0) * 24.0
        val dailyPowerUsd = dailyKwh * effectiveRateKwh

        // NiceHash simplemultialgo returns paying in BTC per MSol/s/day (1 MSol/s = 1,000 kSol/s) for Equihash.
        val msolPerSec = activeKsol / 1000.0
        val remotePoolReportedDailyUsd = remotePools.values.filter { it.online }.sumOf { it.dailyEstRevenueUsd }

        val (dailyGrossUsd, sourceLabel) = when {
            equihashBtcPerMsolDay != null && equihashBtcPerMsolDay > 0.0 -> {
                val gross = msolPerSec * equihashBtcPerMsolDay * safeBtc
                gross to "Live NiceHash Equihash Index"
            }
            remotePoolReportedDailyUsd > 0.0 -> {
                remotePoolReportedDailyUsd to "Live Pool 24h Payout Rate"
            }
            else -> {
                // Conservative baseline fallback (~0.000185 BTC/MSol/day) only if both feeds are offline
                (msolPerSec * 0.000185 * safeBtc) to "Reference Z15 Pro Estimate"
            }
        }

        val dailyGrossZec = dailyGrossUsd / safeZec
        val dailyNet = dailyGrossUsd - dailyPowerUsd
        val breakEvenKwh = if (dailyKwh > 0.0) dailyGrossUsd / dailyKwh else 0.0

        return FleetEconomicsSummary(
            activeKsolPerSec = activeKsol,
            ratedKsolPerSec = ratedKsol,
            totalWatts = totalWatts,
            dailyKwh = dailyKwh,
            dailyPowerCostUsd = dailyPowerUsd,
            monthlyPowerCostUsd = dailyPowerUsd * 30.0,
            dailyGrossRevenueUsd = dailyGrossUsd,
            dailyGrossZec = dailyGrossZec,
            dailyNetProfitUsd = dailyNet,
            monthlyNetProfitUsd = dailyNet * 30.0,
            breakEvenUsdPerKwh = breakEvenKwh,
            rateSourceLabel = sourceLabel
        )
    }

    private fun sendCgMinerCommand(host: String, port: Int, commandJson: String, timeoutMs: Int): String {
        Socket().use { socket ->
            socket.connect(InetSocketAddress(host, port), timeoutMs)
            socket.soTimeout = timeoutMs
            val out = socket.getOutputStream()
            out.write(commandJson.toByteArray(StandardCharsets.UTF_8))
            out.flush()

            val input = socket.getInputStream()
            val buffer = ByteArrayOutputStream()
            val chunk = ByteArray(4096)
            while (true) {
                val n = input.read(chunk)
                if (n <= 0) break
                buffer.write(chunk, 0, n)
                if (buffer.size() > 256_000) break
            }
            // CGMiner appends a trailing NUL byte (\u0000) and occasionally invalid control bytes
            val raw = buffer.toString(StandardCharsets.UTF_8.name())
                .replace("\u0000", "")
                .trim()
            if (raw.isBlank()) throw IllegalStateException("Empty CGMiner API response")
            return raw
        }
    }

    private fun signedNiceHashGet(
        path: String,
        queryString: String,
        auth: NiceHashAuthCredentials
    ): String {
        val serverTimeMs = runCatching {
            val timeBody = httpGet("https://api2.nicehash.com/api/v2/time")
            JSONObject(timeBody).optLong("serverTime", System.currentTimeMillis())
        }.getOrDefault(System.currentTimeMillis())

        val xTime = serverTimeMs.toString()
        val xNonce = UUID.randomUUID().toString()
        val xRequestId = UUID.randomUUID().toString()
        val orgId = auth.orgId.trim()
        val apiKey = auth.apiKey.trim()
        val apiSecret = auth.apiSecret.trim()

        // Official NiceHash API v2 HMAC-SHA256 null-byte separated signing payload:
        // API_KEY\0X-Time\0X-Nonce\0\0OrgId\0\0METHOD\0PATH\0QUERY_STRING
        val payload = buildString {
            append(apiKey)
            append('\u0000')
            append(xTime)
            append('\u0000')
            append(xNonce)
            append('\u0000')
            append('\u0000')
            append(orgId)
            append('\u0000')
            append('\u0000')
            append("GET")
            append('\u0000')
            append(path)
            append('\u0000')
            append(queryString)
        }

        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(apiSecret.toByteArray(StandardCharsets.ISO_8859_1), "HmacSHA256"))
        val digestBytes = mac.doFinal(payload.toByteArray(StandardCharsets.ISO_8859_1))
        val signatureHex = digestBytes.joinToString("") { "%02x".format(it) }

        val fullUrl = buildString {
            append("https://api2.nicehash.com")
            append(path)
            if (queryString.isNotBlank()) {
                append('?')
                append(queryString)
            }
        }

        val req = Request.Builder()
            .url(fullUrl)
            .header("Accept", "application/json")
            .header("X-Time", xTime)
            .header("X-Nonce", xNonce)
            .header("X-Organization-Id", orgId)
            .header("X-Request-Id", xRequestId)
            .header("X-Auth", "$apiKey:$signatureHex")
            .header("User-Agent", "LGDigital-Android/${BuildConfig.VERSION_NAME}")
            .get()
            .build()

        httpClient.newCall(req).execute().use { resp ->
            val respBody = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val snippet = respBody.take(140).ifBlank { "Check Org ID / API Key / VMDS permission" }
                throw IllegalStateException("NiceHash API HTTP ${resp.code}: $snippet")
            }
            return respBody.ifBlank { throw IllegalStateException("Empty NiceHash rigs2 response") }
        }
    }

    private fun httpGet(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "LGDigital-Android/${BuildConfig.VERSION_NAME}")
            .get()
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("HTTP ${resp.code}")
            }
            return resp.body?.string() ?: throw IllegalStateException("Empty HTTP body")
        }
    }

    private fun readDouble(obj: JSONObject, vararg keys: String): Double {
        for (key in keys) {
            if (obj.has(key)) {
                val parsed = parseFlexibleNumber(obj.opt(key))
                if (parsed > 0.0) return parsed
            }
        }
        return 0.0
    }

    private fun normalizeAsicRate(rawValue: Double, unitLabel: String, summaryObj: JSONObject): Double {
        if (rawValue <= 0.0) return 0.0
        return when {
            unitLabel.equals("kSol/s", ignoreCase = true) -> {
                // Antminer Z15 Pro reports kSol/s directly in GHS 5s / GHS av (~840.0);
                // if firmware reports raw Sol/s (> 50,000), scale down by 1,000.
                if (rawValue > 50_000.0) rawValue / 1000.0 else rawValue
            }
            unitLabel.equals("TH/s", ignoreCase = true) -> {
                // Standard SHA-256 Antminer reports GH/s in GHS 5s (e.g. 234,000 GH/s = 234 TH/s)
                if (rawValue > 2000.0) rawValue / 1000.0 else rawValue
            }
            unitLabel.equals("GH/s", ignoreCase = true) -> {
                if (summaryObj.has("MHS 5s") && rawValue > 500.0) rawValue / 1000.0 else rawValue
            }
            else -> rawValue
        }
    }

    private fun parseTempField(obj: JSONObject, key: String): Double {
        if (!obj.has(key)) return 0.0
        val raw = obj.opt(key) ?: return 0.0
        if (raw is Number) return raw.toDouble().takeIf { it in 5.0..135.0 } ?: 0.0
        // Some Bitmain firmwares format chip temps as "62-64-65-63"
        val str = raw.toString()
        val parts = str.split("-", "/", ",", " ").mapNotNull { it.trim().toDoubleOrNull() }
        return parts.filter { it in 5.0..135.0 }.maxOrNull() ?: 0.0
    }

    private fun parseFlexibleNumber(raw: Any?): Double {
        if (raw == null) return 0.0
        if (raw is Number) return raw.toDouble()
        return raw.toString().replace(",", "").trim().toDoubleOrNull() ?: 0.0
    }

    private fun isValidHostOrIp(host: String): Boolean {
        if (host.isBlank() || host.length > 253) return false
        if (host.any { it.isWhitespace() || it == '/' || it == ':' }) return false
        return true
    }

    companion object {
        fun formatUptime(seconds: Long): String {
            if (seconds <= 0L) return "--"
            val days = seconds / 86400
            val hours = (seconds % 86400) / 3600
            val mins = (seconds % 3600) / 60
            return when {
                days > 0L -> "${days}d ${hours}h ${mins}m"
                hours > 0L -> "${hours}h ${mins}m"
                else -> "${mins}m"
            }
        }

        fun formatEquihashSolRate(solPerSec: Double): String {
            return when {
                solPerSec >= 1_000_000.0 -> "${"%.2f".format(Locale.US, solPerSec / 1_000_000.0)} MSol/s"
                solPerSec >= 1_000.0 -> "${"%.1f".format(Locale.US, solPerSec / 1_000.0)} kSol/s"
                solPerSec > 0.0 -> "${"%.0f".format(Locale.US, solPerSec)} Sol/s"
                else -> "0 kSol/s"
            }
        }
    }
}
