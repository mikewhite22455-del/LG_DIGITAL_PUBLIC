package com.example

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val HOME_ORIGIN = "https://command-center.invalid/"

// Drive only the bundled document's existing controls. No WebView history can leave the tab.
private val CLOSE_PANEL_ON_BACK = """
    (() => {
        const closeDrawer = document.querySelector('.drawer.open button[data-close]');
        const mining = document.getElementById('mining');
        const closeMining = mining && !mining.hidden && document.getElementById('hideLab');
        const button = closeDrawer || closeMining;
        if (!button) return false;
        button.click();
        return true;
    })();
""".trimIndent()

@Composable
internal fun CommandCenterHome(onNavigate: (String) -> Unit) {
    val context = LocalContext.current
    val navigate by rememberUpdatedState(onNavigate)
    val html by produceState<String?>(null) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open("home-center.html").bufferedReader().use { it.readText() }
            }.getOrDefault("")
        }
    }
    val page = html ?: return
    if (page.isEmpty()) {
        Button(onClick = { navigate("markets") }) { Text("Open market dashboard") }
        return
    }
    var browser by remember { mutableStateOf<WebView?>(null) }
    BackHandler {
        val view = browser
        if (view == null) {
            navigate("home")
        } else {
            view.evaluateJavascript(CLOSE_PANEL_ON_BACK) { closed ->
                if (browser === view && closed != "true") navigate("home")
            }
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            browser?.stopLoading()
            browser?.destroy()
            browser = null
        }
    }
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            WebView(ctx).apply {
                setBackgroundColor(Color.rgb(2, 10, 13))
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.domStorageEnabled = false
                settings.javaScriptEnabled = true
                settings.javaScriptCanOpenWindowsAutomatically = false
                settings.setSupportMultipleWindows(false)
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        val uri = request.url
                        if (!request.isForMainFrame || uri.scheme != "https") return true
                        if (uri.host == "lg-digital.ca") {
                            val action = when (uri.path) {
                                "/" -> "home"
                                "/memberships" -> "membership"
                                "/native-markets" -> "markets"
                                "/native-miner" -> "miner"
                                "/native-arbitrage" -> "arbitrage"
                                "/trading-desk" -> if (uri.fragment == "volatility-heatmap-panel") "analysis" else "trade"
                                "/hashrate-lab" -> "mining"
                                else -> null
                            }
                            if (action != null) {
                                navigate(action)
                                return true
                            }
                        }
                        if (uri.host in setOf("lg-digital.ca", "yesmining.io", "www.kraken.com",
                                "www.coinbase.com", "ndax.io", "www.coingecko.com")) {
                            try {
                                ctx.startActivity(Intent(Intent.ACTION_VIEW, uri))
                            } catch (_: ActivityNotFoundException) {
                                android.widget.Toast.makeText(ctx, "No browser available", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                        return true
                    }
                }
                browser = this
                loadDataWithBaseURL(HOME_ORIGIN, page, "text/html", "UTF-8", null)
            }
        }
    )
}
