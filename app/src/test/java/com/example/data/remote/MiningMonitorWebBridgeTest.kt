package com.example.data.remote

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class MiningMonitorWebBridgeTest {
    private val now = 1_800_000_000_000L
    private fun at(ageMs: Long) = Instant.ofEpochMilli(now - ageMs).toString()
    private fun miner(status: String = "online", ageMs: Long = 20_000L, power: Double? = 2800.0): JSONObject =
        JSONObject().put("miner_name", "Z15 Pro").put("miner_type", "ASIC")
            .put("status", status).put("hashrate", 850.0).put("hashrate_unit", "kSol/s")
            .put("power_watts", power ?: JSONObject.NULL)
            .put("observed_at", at(ageMs)).put("received_at", at(ageMs))
    private fun wire(vararg miners: JSONObject, email: String = "Trader@example.com", serverAge: Long = 1000L): String {
        val data = JSONObject().put("state", "ok").put("email", email)
            .put("user_id", "account-verified-on-server")
            .put("server_time", at(serverAge))
            .put("miners", JSONArray().apply { miners.forEach { put(it) } })
        return JSONObject.quote(data.toString())
    }
    private fun parse(raw: String, email: String? = "TRADER@example.com", verified: Boolean = true) =
        MiningMonitorWebBridge.parseJsReply(raw, email, verified, now)

    @Test fun acceptedOriginIsExactHttpsAndHasNoUserinfoOrAlternatePort() {
        assertTrue(MiningMonitorWebBridge.trusted("https://app.lg-digital.ca/mining.html#mining"))
        assertTrue(MiningMonitorWebBridge.trusted("https://app.lg-digital.ca/studio-v5.html"))
        for (url in listOf("http://app.lg-digital.ca", "https://app.lg-digital.ca.evil.test/",
                "https://app.lg-digital.ca:8080", "https://bad@app.lg-digital.ca",
                "https://lg-digital-owner.onrender.com", "file:///etc/passwd", "javascript:alert(1)")) {
            assertFalse(url, MiningMonitorWebBridge.trusted(url))
        }
    }
    @Test fun verifiedSameEmailCanReadNativeMinerDataWithoutTakingBrowserCredentials() {
        val result = parse(wire(miner()))
        assertTrue(result is MiningMonitorWebBridge.Result.Connected)
        val ready = result as MiningMonitorWebBridge.Result.Connected
        assertEquals(1, ready.miners.size)
        assertEquals(850.0, ready.miners[0].hashrate!!, 0.00001)
        assertEquals(2800.0, ready.watts!!, 0.00001)
        assertTrue(MiningMonitorWebBridge.beginScript.contains("credentials:'same-origin'"))
        assertFalse(MiningMonitorWebBridge.beginScript.contains("document.cookie"))
        assertFalse(MiningMonitorWebBridge.beginScript.contains("X-Ingest-Key"))
        assertFalse(MiningMonitorWebBridge.beginScript.contains("X-Telemetry-Key"))
        assertFalse(MiningMonitorWebBridge.beginScript.contains("lg-digital-owner.onrender.com"))
    }
    @Test fun mismatchedOrUnverifiedAccountsFailClosed() {
        assertTrue(parse(wire(miner()), "different@example.com") is MiningMonitorWebBridge.Result.Failed)
        assertTrue(parse(wire(miner()), "trader@example.com", false) is MiningMonitorWebBridge.Result.Failed)
        assertTrue(parse(wire(miner()), null) is MiningMonitorWebBridge.Result.Failed)
    }
    @Test fun loginAndMfaAreNotMisrepresentedAsConnected() {
        assertEquals(MiningMonitorWebBridge.Result.LoginRequired,
            parse(JSONObject.quote(JSONObject().put("state","login").toString())))
        assertEquals(MiningMonitorWebBridge.Result.Pending,
            parse(JSONObject.quote(JSONObject().put("state","pending").toString())))
        assertTrue(parse(JSONObject.quote(JSONObject().put("state","error").toString())) is MiningMonitorWebBridge.Result.Failed)
    }
    @Test fun offlineStaleMissingPowerAndMixedFleetAreNotCountedAsZero() {
        val stale = parse(wire(miner(ageMs = 200_000L))) as MiningMonitorWebBridge.Result.Connected
        assertNull(stale.watts)
        assertNull(stale.miners[0].powerWatts)
        val offline = parse(wire(miner(status = "offline"))) as MiningMonitorWebBridge.Result.Connected
        assertNull(offline.watts)
        val mixed = parse(wire(miner(), miner(power = null))) as MiningMonitorWebBridge.Result.Connected
        assertNull(mixed.watts)
        val valid = parse(wire(miner(), miner(power = 1600.0))) as MiningMonitorWebBridge.Result.Connected
        assertEquals(4400.0, valid.watts!!, 0.00001)
    }
    @Test fun invalidServerClockOrPayloadCannotProduceMeasurements() {
        assertTrue(parse(wire(miner(), serverAge = 200_000L)) is MiningMonitorWebBridge.Result.Failed)
        assertTrue(parse(JSONObject.quote("{bad-json")) is MiningMonitorWebBridge.Result.Failed)
        val bad = JSONObject(wire(miner()).let { org.json.JSONTokener(it).nextValue() as String })
        bad.remove("server_time")
        assertTrue(parse(JSONObject.quote(bad.toString())) is MiningMonitorWebBridge.Result.Failed)
    }
}
