package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.MotionEvent
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.NiceHashPortalCatalog
import com.example.data.copyUrlToClipboard
import com.example.data.openExternalHttpsUrl
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.theme.NiceHashColors
import com.example.ui.theme.NiceHashFontFamily

private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

private const val MOBILE_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

private fun sanitizePortalUrl(raw: String): String {
    val trimmed = raw.trim()
    return when {
        trimmed.startsWith("https://www.nicehash.com/") -> normalizeNiceHashWebUrl(trimmed)
        trimmed.startsWith("https://status.nicehash.com") -> trimmed
        trimmed.startsWith("https://") -> trimmed
        else -> NICEHASH_MARKETPLACE_BASE_URL
    }
}

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
fun NiceHashWebPortalSection(
    targetUrl: String,
    urlRequestNonce: Int,
    onUrlChanged: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val initialUrl = remember { sanitizePortalUrl(targetUrl) }

    var currentUrl by remember { mutableStateOf(initialUrl) }
    var pageTitle by remember { mutableStateOf("NiceHash Portal") }
    var loadProgress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var desktopMode by remember { mutableStateOf(false) }
    var expandedHeight by remember { mutableStateOf(false) }
    var loadErrorMessage by remember { mutableStateOf<String?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    fun navigatePortal(rawUrl: String) {
        val safe = sanitizePortalUrl(rawUrl)
        loadErrorMessage = null
        currentUrl = safe
        onUrlChanged(safe)
        webViewRef?.loadUrl(safe)
    }

    LaunchedEffect(targetUrl, urlRequestNonce) {
        val safe = sanitizePortalUrl(targetUrl)
        val wv = webViewRef
        if (wv != null && (wv.url != safe || loadErrorMessage != null)) {
            loadErrorMessage = null
            currentUrl = safe
            wv.loadUrl(safe)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                CookieManager.getInstance().flush()
                webViewRef?.stopLoading()
                webViewRef?.destroy()
                webViewRef = null
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("nicehash_web_portal_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Portal control card (bookmarks + toolbar + URL status)
        NiceHashBrandedCard(highlightBorder = true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "BUILT-IN NICEHASH WEB PORTAL",
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        color = NiceHashColors.Yellow
                    )
                    Text(
                        text = pageTitle.ifBlank { "NiceHash Portal" },
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.5.sp,
                        color = NiceHashColors.InkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Desktop / Mobile Mode Toggle Pill
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (desktopMode) NiceHashColors.Yellow else NiceHashColors.CardElevated)
                        .border(
                            1.dp,
                            if (desktopMode) NiceHashColors.Yellow else NiceHashColors.BorderHairline,
                            RoundedCornerShape(999.dp)
                        )
                        .clickable {
                            desktopMode = !desktopMode
                            webViewRef?.let { wv ->
                                wv.settings.userAgentString =
                                    if (desktopMode) DESKTOP_USER_AGENT else MOBILE_USER_AGENT
                                wv.settings.useWideViewPort = true
                                wv.settings.loadWithOverviewMode = true
                                loadErrorMessage = null
                                wv.reload()
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                        .testTag("portal_desktop_mode_toggle"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (desktopMode) Icons.Default.DesktopWindows else Icons.Default.PhoneAndroid,
                        contentDescription = "Toggle Desktop Mode",
                        tint = if (desktopMode) NiceHashColors.Charcoal else NiceHashColors.YellowBright,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (desktopMode) "Desktop" else "Mobile",
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = if (desktopMode) NiceHashColors.Charcoal else NiceHashColors.InkWhite
                    )
                }
            }

            // Quick Bookmark Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                NiceHashPortalCatalog.quickBookmarks.forEach { item ->
                    val isCurrent = currentUrl.trimEnd('/').equals(item.url.trimEnd('/'), ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (isCurrent) NiceHashColors.Yellow else NiceHashColors.CardElevated)
                            .border(
                                1.dp,
                                if (isCurrent) NiceHashColors.Yellow else NiceHashColors.Yellow.copy(alpha = 0.35f),
                                RoundedCornerShape(999.dp)
                            )
                            .clickable { navigatePortal(item.url) }
                            .padding(horizontal = 11.dp, vertical = 7.dp)
                            .testTag("portal_bookmark_${item.id}")
                    ) {
                        Text(
                            text = item.shortTitle,
                            fontFamily = NiceHashFontFamily,
                            fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.SemiBold,
                            fontSize = 11.sp,
                            color = if (isCurrent) NiceHashColors.Charcoal else NiceHashColors.InkWhite
                        )
                    }
                }
            }

            // Address bar + navigation toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(NiceHashColors.CardElevated)
                    .border(1.dp, NiceHashColors.BorderHairline, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "HTTPS Secure",
                    tint = NiceHashColors.ProfitTeal,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = currentUrl.removePrefix("https://"),
                    fontFamily = DmMonoFontFamily,
                    fontSize = 11.sp,
                    color = NiceHashColors.InkWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { webViewRef?.goBack() },
                        enabled = canGoBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("portal_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = if (canGoBack) NiceHashColors.InkWhite else NiceHashColors.InkMuted
                        )
                    }
                    IconButton(
                        onClick = { webViewRef?.goForward() },
                        enabled = canGoForward,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("portal_forward_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Forward",
                            tint = if (canGoForward) NiceHashColors.InkWhite else NiceHashColors.InkMuted
                        )
                    }
                    IconButton(
                        onClick = {
                            loadErrorMessage = null
                            webViewRef?.reload()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("portal_reload_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Reload",
                            tint = NiceHashColors.Yellow
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { expandedHeight = !expandedHeight },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("portal_height_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (expandedHeight) Icons.Default.UnfoldLess else Icons.Default.UnfoldMore,
                            contentDescription = if (expandedHeight) "Compact View" else "Expand View",
                            tint = NiceHashColors.InkSecondary
                        )
                    }
                    IconButton(
                        onClick = { copyUrlToClipboard(context, "NiceHash Portal", currentUrl) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("portal_copy_url_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy Current URL",
                            tint = NiceHashColors.InkSecondary
                        )
                    }
                    IconButton(
                        onClick = { openExternalHttpsUrl(context, currentUrl) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("portal_open_external_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Open in External Browser",
                            tint = NiceHashColors.Yellow
                        )
                    }
                }
            }
        }

        // Embedded WebView viewport container with loading bar & error recovery overlay
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (expandedHeight) 680.dp else 520.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(NiceHashColors.Charcoal)
                .border(1.2.dp, NiceHashColors.Yellow.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
        ) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("nicehash_webview_container"),
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        settings.setSupportZoom(true)
                        settings.setSupportMultipleWindows(false)
                        settings.javaScriptCanOpenWindowsAutomatically = false
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        settings.userAgentString = if (desktopMode) DESKTOP_USER_AGENT else MOBILE_USER_AGENT

                        val webView = this
                        CookieManager.getInstance().apply {
                            setAcceptCookie(true)
                            setAcceptThirdPartyCookies(webView, true)
                        }

                        // Let the embedded page scroll smoothly inside the parent LazyColumn
                        setOnTouchListener { v, event ->
                            when (event.action) {
                                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                                    v.parent?.requestDisallowInterceptTouchEvent(true)
                                }
                                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                    v.parent?.requestDisallowInterceptTouchEvent(false)
                                }
                            }
                            false
                        }

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                loadProgress = newProgress
                                isLoading = newProgress in 1..99
                            }

                            override fun onReceivedTitle(view: WebView?, title: String?) {
                                if (!title.isNullOrBlank()) {
                                    pageTitle = title
                                }
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val uri = request?.url ?: return true
                                val scheme = uri.scheme?.lowercase().orEmpty()
                                val urlStr = uri.toString()
                                if (scheme != "https") {
                                    // Strictly block file://, javascript:, content://, http://
                                    return true
                                }
                                // Keep NiceHash & Cloudflare/auth flows in-portal; rewrite legacy broken paths
                                if (urlStr.startsWith("https://www.nicehash.com/")) {
                                    val normalized = normalizeNiceHashWebUrl(urlStr)
                                    if (normalized != urlStr) {
                                        view?.loadUrl(normalized)
                                        return true
                                    }
                                }
                                return false
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                loadErrorMessage = null
                                isLoading = true
                                if (!url.isNullOrBlank() && url.startsWith("https://")) {
                                    currentUrl = url
                                    onUrlChanged(url)
                                }
                                canGoBack = view?.canGoBack() == true
                                canGoForward = view?.canGoForward() == true
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                isLoading = false
                                loadProgress = 100
                                if (!url.isNullOrBlank() && url.startsWith("https://")) {
                                    currentUrl = url
                                    onUrlChanged(url)
                                }
                                canGoBack = view?.canGoBack() == true
                                canGoForward = view?.canGoForward() == true
                                runCatching { CookieManager.getInstance().flush() }
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                if (request?.isForMainFrame == true) {
                                    isLoading = false
                                    loadErrorMessage = error?.description?.toString()
                                        ?.takeIf { it.isNotBlank() }
                                        ?: "Unable to load this page inside Web Portal."
                                }
                            }
                        }

                        webViewRef = this
                        loadUrl(initialUrl)
                    }
                }
            )

            // Top loading indicator
            if (isLoading && loadProgress in 1..99) {
                LinearProgressIndicator(
                    progress = { loadProgress / 100f },
                    color = NiceHashColors.Yellow,
                    trackColor = NiceHashColors.Charcoal.copy(alpha = 0.7f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .align(Alignment.TopCenter)
                )
            }

            // Error Recovery Overlay
            val err = loadErrorMessage
            if (err != null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(NiceHashColors.Charcoal.copy(alpha = 0.96f))
                        .padding(24.dp)
                        .testTag("portal_error_overlay"),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.WifiOff,
                        contentDescription = "Page Load Error",
                        tint = NiceHashColors.Yellow,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Page Could Not Load In-App",
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        color = NiceHashColors.InkWhite,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = err,
                        fontFamily = DmMonoFontFamily,
                        fontSize = 11.5.sp,
                        color = NiceHashColors.InkSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                loadErrorMessage = null
                                webViewRef?.reload()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NiceHashColors.Yellow,
                                contentColor = NiceHashColors.Charcoal
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Retry", fontFamily = NiceHashFontFamily, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { openExternalHttpsUrl(context, currentUrl) },
                            border = BorderStroke(1.dp, NiceHashColors.Yellow),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = NiceHashColors.Yellow),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Open Browser", fontFamily = NiceHashFontFamily, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            desktopMode = !desktopMode
                            loadErrorMessage = null
                            webViewRef?.let { wv ->
                                wv.settings.userAgentString =
                                    if (desktopMode) DESKTOP_USER_AGENT else MOBILE_USER_AGENT
                                wv.reload()
                            }
                        },
                        border = BorderStroke(1.dp, NiceHashColors.BorderHairline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = NiceHashColors.InkSecondary),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = if (desktopMode) "Switch to Mobile Mode & Retry" else "Switch to Desktop Mode & Retry",
                            fontFamily = NiceHashFontFamily,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}
