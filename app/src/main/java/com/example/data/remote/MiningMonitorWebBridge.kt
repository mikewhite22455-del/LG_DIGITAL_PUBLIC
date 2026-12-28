package com.example.data.remote

import org.json.JSONObject
import org.json.JSONTokener
import java.net.URI
import java.time.Instant
import java.util.Locale

/**
 * Bridge for a same-origin WebView, not a Firebase -> Supabase token exchange.
 * Browser cookies stay exclusively inside the WebView. Only read-only,
 * server-authenticated mining measurements cross into the Compose UI.
 */
object MiningMonitorWebBridge {
    const val ORIGIN = "https://app.lg-digital.ca"
    const val MONITOR_URL = "$ORIGIN/mining.html#mining"
    private const val MAX_AGE_MS = 120_000L
    private const val MAX_MINERS = 500

    fun trusted(url: String?): Boolean = try {
        val u = URI(url ?: "")
        u.scheme.equals("https", true) && u.host.equals("app.lg-digital.ca", true) &&
            u.port in listOf(-1, 443) && u.rawUserInfo == null
    } catch (_: Exception) { false }

    // Runs ONLY after trusted(url) passes in the WebView client.
    // Authenticated session AND telemetry are fetched by the browser itself.
    // Never extract cookies, OAuth codes or bearer tokens to Kotlin.
    val beginScript = """
        (function() {
          if (location.origin !== 'https://app.lg-digital.ca') return 'wrong-origin';
          window.__lgNativeMiningSnapshot = JSON.stringify({state:'pending'});
          fetch('/api/auth/session',{credentials:'same-origin',cache:'no-store',redirect:'error'})
            .then(async function(response) {
              if (!response.ok) throw new Error('session');
              var s = await response.json();
              if (!s || s.mode !== 'supabase' || s.variant !== 'public' || !s.authenticated ||
                  s.mfa_required || !s.email || !s.user_id) {
                window.__lgNativeMiningSnapshot = JSON.stringify({state:'login'});
                return;
              }
              var t = await fetch('/api/v1/mining/telemetry',
                {credentials:'same-origin',cache:'no-store',redirect:'error'});
              if (t.status === 401 || t.status === 403) {
                window.__lgNativeMiningSnapshot = JSON.stringify({state:'login'});
                return;
              }
              if (!t.ok) throw new Error('telemetry');
              var body = await t.text();
              if (body.length > 262144) throw new Error('oversized');
              var data = JSON.parse(body);
              if (!data || !Array.isArray(data.miners) || data.miners.length > 500)
                throw new Error('invalid');
              window.__lgNativeMiningSnapshot = JSON.stringify({
                state:'ok',email:s.email,user_id:s.user_id,
                server_time:data.server_time,miners:data.miners
              });
            }).catch(function() {
              window.__lgNativeMiningSnapshot = JSON.stringify({state:'error'});
            });
          return 'started';
        })();
    """.trimIndent()
    val readScript = """
        (function() {
          if (location.origin !== 'https://app.lg-digital.ca') return '';
          var result = window.__lgNativeMiningSnapshot || '';
          if (result && result.indexOf('"pending"') < 0) window.__lgNativeMiningSnapshot = '';
          return result;
        })();
    """.trimIndent()

    sealed interface Result {
        data object Pending : Result
        data object LoginRequired : Result
        data class Failed(val reason: String) : Result
        data class Connected(val miners: List<MiningTelemetryReading>, val watts: Double?) : Result
    }

    fun parseJsReply(reply: String?, firebaseEmail: String?, firebaseVerified: Boolean,
                     nowMs: Long): Result {
        if (reply.isNullOrBlank()) return Result.Failed("Mining response unavailable.")
        val inner = try { JSONTokener(reply).nextValue() as? String }
            catch (_: Exception) { null }
            ?: return Result.Failed("Invalid browser response.")
        if (inner.isBlank()) return Result.Pending
        val json = try { JSONObject(inner) }
            catch (_: Exception) { return Result.Failed("Invalid telemetry data.") }
        return when (json.optString("state")) {
            "pending" -> Result.Pending
            "login" -> Result.LoginRequired
            "error" -> Result.Failed("Mining Monitor is temporarily unavailable.")
            "ok" -> parseAuthenticated(json, firebaseEmail, firebaseVerified, nowMs)
            else -> Result.Failed("Unrecognized telemetry status.")
        }
    }

    private fun parseAuthenticated(json: JSONObject, firebaseEmail: String?,
                                   firebaseVerified: Boolean, nowMs: Long): Result {
        val accountEmail = json.optString("email").trim().lowercase(Locale.ROOT)
        val nativeEmail = firebaseEmail?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (!firebaseVerified || nativeEmail.isEmpty() || accountEmail != nativeEmail ||
            json.optString("user_id").isBlank()
        ) return Result.Failed("Sign in to the same verified LG Digital email on web and Android.")
        val serverAt = try { Instant.parse(json.getString("server_time")).toEpochMilli() }
            catch (_: Exception) { return Result.Failed("Missing trusted telemetry timestamp.") }
        if (serverAt > nowMs + 60_000 || nowMs - serverAt > MAX_AGE_MS) {
            return Result.Failed("Telemetry time is stale or the device clock differs.")
        }
        val miners = json.optJSONArray("miners") ?: return Result.Failed("Missing miner list.")
        if (miners.length() > MAX_MINERS) return Result.Failed("Unexpected miner count.")
        val list = buildList {
            for (i in 0 until miners.length()) {
                val row = miners.optJSONObject(i) ?: return Result.Failed("Invalid miner.")
                val status = row.optString("status").lowercase(Locale.ROOT)
                if (status !in setOf("online", "offline", "error", "stale")) {
                    return Result.Failed("Unknown miner state.")
                }
                val observed = row.optString("observed_at")
                val received = row.optString("received_at")
                val ageOk = try {
                    val obs = Instant.parse(observed).toEpochMilli()
                    val recv = Instant.parse(received).toEpochMilli()
                    obs <= nowMs + 30_000 && recv <= nowMs + 30_000 &&
                        nowMs - obs in 0..MAX_AGE_MS && nowMs - recv in 0..MAX_AGE_MS
                } catch (_: Exception) { false }
                val current = status == "online" && ageOk
                val hash = if (current) row.optDouble("hashrate").takeIf {
                    it.isFinite() && it >= 0 && it <= 1e18
                } else null
                val power = if (current) row.optDouble("power_watts").takeIf {
                    it.isFinite() && it > 0 && it <= 1e8
                } else null
                add(MiningTelemetryReading(
                    name = row.optString("miner_name","Miner").take(100),
                    model = row.optString("miner_type","ASIC").take(50),
                    status = if (current) "online" else if (status == "online") "stale" else status,
                    hashrate = hash,
                    hashrateUnit = row.optString("hashrate_unit","TH/s").take(12),
                    powerWatts = power,
                    observedAt = observed.take(64)
                ))
            }
        }
        // Never turn absent/stale meter readings into zero watts for optimizer.
        val watts = list.takeIf { it.isNotEmpty() &&
            it.all { m -> m.status == "online" && m.powerWatts != null }
        }?.sumOf { it.powerWatts!! }
        return Result.Connected(list, watts)
    }
}
