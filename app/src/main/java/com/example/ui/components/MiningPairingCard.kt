package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.net.http.SslError
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.remote.MiningMonitorWebBridge
import com.example.data.remote.MiningTelemetryReading
import com.example.ui.theme.LgColors
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.delay

/**
 * The public Mining Monitor authenticates via server-verified Supabase cookies.
 * Android's Firebase token is not a Supabase session and MUST NOT be forwarded.
 *
 * Only same-origin HTTPS WebView fetches can use the website session. The native
 * Compose tiles receive sanitized read-only readings, not browser cookies,
 * login credentials, bearer tokens or ingest keys.
 */
private fun readMiningMonitor(
    view: WebView, nativeEmail: String?, verified: Boolean,
    onResult: (MiningMonitorWebBridge.Result) -> Unit
) {
    if (!MiningMonitorWebBridge.trusted(view.url)) {
        onResult(MiningMonitorWebBridge.Result.Failed("Untrusted Mining Monitor page."))
        return
    }
    fun poll(n: Int) {
        if (!MiningMonitorWebBridge.trusted(view.url)) {
            onResult(MiningMonitorWebBridge.Result.Failed("Mining Monitor navigated away."))
            return
        }
        view.evaluateJavascript(MiningMonitorWebBridge.readScript) { raw ->
            val result = MiningMonitorWebBridge.parseJsReply(
                raw, nativeEmail, verified, System.currentTimeMillis()
            )
            if (result == MiningMonitorWebBridge.Result.Pending && n < 15) {
                view.postDelayed({ poll(n + 1) }, 900)
            } else {
                onResult(if (result == MiningMonitorWebBridge.Result.Pending)
                    MiningMonitorWebBridge.Result.Failed("Mining Monitor request timed out.")
                else result)
            }
        }
    }
    view.evaluateJavascript(MiningMonitorWebBridge.beginScript) { started ->
        if (started == "\"started\"") view.postDelayed({ poll(0) }, 900)
        else onResult(MiningMonitorWebBridge.Result.Failed("Mining Monitor origin rejected."))
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MiningPairingCard() {
    val context = LocalContext.current
    val auth = remember { runCatching { FirebaseAuth.getInstance() }.getOrNull() }
    var nativeUid by remember { mutableStateOf(auth?.currentUser?.uid) }
    var nativeEmail by remember { mutableStateOf(auth?.currentUser?.email) }
    var verified by remember { mutableStateOf(auth?.currentUser?.isEmailVerified == true) }
    var readings by remember { mutableStateOf<List<MiningTelemetryReading>>(emptyList()) }
    var measuredPower by remember { mutableStateOf<Double?>(null) }
    var status by remember { mutableStateOf("Open Mining Monitor to sign in and sync your rigs.") }
    var webOpen by remember { mutableStateOf(false) }
    var showBrowser by remember { mutableStateOf(true) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var busy by remember { mutableStateOf(false) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener {
            nativeUid = it.currentUser?.uid
            nativeEmail = it.currentUser?.email
            verified = it.currentUser?.isEmailVerified == true
        }
        auth?.addAuthStateListener(listener)
        onDispose { auth?.removeAuthStateListener(listener) }
    }
    LaunchedEffect(nativeUid, nativeEmail, verified) {
        // Any native sign-in change invalidates the visible browser and readings.
        // Web cookies remain inside WebView, never copied to native credentials.
        webOpen = false
        showBrowser = true
        webView?.stopLoading()
        webView?.loadUrl("about:blank")
        readings = emptyList()
        measuredPower = null
        status = "Use the same verified email in Android and the web Mining Monitor."
    }
    fun sync(view: WebView) {
        if (busy) return
        val requestedUser = nativeUid
        val requestedEmail = nativeEmail
        val requestedVerified = verified
        busy = true
        status = "Checking authenticated mining telemetry..."
        readMiningMonitor(view, requestedEmail, requestedVerified) { result ->
            busy = false
            // Discard any in-flight result after logout/account switch.
            if (requestedUser != nativeUid || requestedUser != auth?.currentUser?.uid ||
                requestedEmail != nativeEmail || requestedVerified != verified) {
                readings = emptyList()
                measuredPower = null
                status = "Account changed. Reconnect Mining Monitor."
                return@readMiningMonitor
            }
            when (result) {
                MiningMonitorWebBridge.Result.LoginRequired -> {
                    readings = emptyList()
                    measuredPower = null
                    showBrowser = true
                    status = "Sign in to the LG Digital web account below, then tap Sync."
                }
                is MiningMonitorWebBridge.Result.Failed -> {
                    readings = emptyList()
                    measuredPower = null
                    showBrowser = true
                    status = result.reason
                }
                is MiningMonitorWebBridge.Result.Connected -> {
                    readings = result.miners
                    measuredPower = result.watts
                    showBrowser = false
                    status = if (readings.isEmpty()) "Connected · no current miners reported."
                        else "Connected · read-only account telemetry."
                }
                MiningMonitorWebBridge.Result.Pending -> status = "Checking Mining Monitor..."
            }
        }
    }
    // Do not poll when the monitor is closed or Android login is unverified.
    LaunchedEffect(webOpen, nativeUid, nativeEmail, verified, webView) {
        while (webOpen && verified && !nativeEmail.isNullOrBlank()) {
            delay(60_000L)
            webView?.let { if (!busy) sync(it) }
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                webView?.stopLoading()
                webView?.destroy()
                webView = null
            }
        }
    }

    CyberFrameCard(title = "MINING MONITOR") {
        Column(
            modifier = Modifier.fillMaxWidth().testTag("unified_native_mining_monitor"),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Security, contentDescription = null, tint = LgColors.Turquoise)
                Text(
                    "One LG Digital account · secure read-only rig monitoring",
                    style = MaterialTheme.typography.bodySmall,
                    color = LgColors.InkSecondary
                )
            }
            Text(status, color = LgColors.InkMuted, style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (!webOpen) {
                            showBrowser = true
                            webOpen = true
                        } else webView?.let { sync(it) }
                    },
                    enabled = !busy,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null)
                    Text(if (webOpen) " Sync" else " Connect")
                }
                OutlinedButton(
                    onClick = {
                        val link = Intent(Intent.ACTION_VIEW, Uri.parse(MiningMonitorWebBridge.MONITOR_URL))
                            .addCategory(Intent.CATEGORY_BROWSABLE)
                        runCatching { context.startActivity(link) }
                    }
                ) {
                    Icon(Icons.Filled.OpenInBrowser, contentDescription = "Open Mining Monitor in browser")
                }
            }
            if (webOpen) {
                OutlinedButton(
                    onClick = { showBrowser = !showBrowser },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (showBrowser) "Hide sign-in panel" else "Show signed-in monitor") }
                // Keep the secure page alive for same-origin reads when collapsed.
                AndroidView(
                    modifier = Modifier.fillMaxWidth().height(if (showBrowser) 360.dp else 1.dp)
                        .testTag("mining_monitor_authenticated_web_session"),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            settings.javaScriptCanOpenWindowsAutomatically = false
                            settings.setSupportMultipleWindows(false)
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView, request: WebResourceRequest
                                ): Boolean {
                                    if (!request.isForMainFrame) return false
                                    if (MiningMonitorWebBridge.trusted(request.url.toString())) return false
                                    status = "Only the secure LG Digital site is allowed in this panel."
                                    return true
                                }
                                override fun onReceivedSslError(
                                    view: WebView, handler: SslErrorHandler, error: SslError
                                ) {
                                    handler.cancel()
                                    readings = emptyList()
                                    measuredPower = null
                                    status = "Mining Monitor certificate check failed."
                                }
                                override fun onReceivedError(
                                    view: WebView, request: WebResourceRequest, error: WebResourceError
                                ) {
                                    if (request.isForMainFrame) {
                                        status = "Mining Monitor page could not load."
                                        readings = emptyList()
                                        measuredPower = null
                                    }
                                }
                                override fun onPageFinished(view: WebView, url: String) {
                                    if (MiningMonitorWebBridge.trusted(url)) sync(view)
                                }
                            }
                            webView = this
                            loadUrl(MiningMonitorWebBridge.MONITOR_URL)
                        }
                    },
                    update = { view -> if (webView !== view) webView = view }
                )
            }
            if (readings.isNotEmpty()) {
                readings.forEach { rig ->
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                        Text(rig.name + " · " + rig.model,
                            color = LgColors.Gold, style = MaterialTheme.typography.titleSmall)
                        val rate = rig.hashrate?.let { "%.3f %s".format(it, rig.hashrateUnit) }
                            ?: "Hashrate unavailable"
                        val watts = rig.powerWatts?.let { "%.0f W".format(it) }
                            ?: "Power unavailable"
                        Text(rig.status.uppercase() + " · " + rate + " · " + watts,
                            style = MaterialTheme.typography.bodySmall,
                            color = LgColors.InkSecondary)
                    }
                }
            }
            Text(
                "Web and native sign-in must use the same verified email. " +
                    "Your encrypted legacy pairing token is never transmitted. " +
                    "Stale readings cannot be used as measured power.",
                color = LgColors.InkMuted,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
    MiningOptimizerCard(measuredPower, "unified-account-mining-monitor")
}
