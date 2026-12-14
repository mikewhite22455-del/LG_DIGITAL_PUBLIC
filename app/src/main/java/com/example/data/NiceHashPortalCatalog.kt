package com.example.data

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

enum class NiceHashLinkCategory(val label: String) {
    ALL("All"),
    CORE("Core Portal"),
    MINING_TOOLS("Mining Tools"),
    MARKETPLACE("Marketplace"),
    SUPPORT_DEV("Support & Dev")
}

enum class EndpointIconKey {
    WEBSITE,
    MINING,
    MARKETPLACE,
    EASYMINING,
    ALGORITHMS,
    CALCULATOR,
    DOWNLOAD,
    STRATUM,
    SUPPORT,
    STATUS,
    BLOG,
    API_DOCS
}

data class NiceHashEndpointItem(
    val id: String,
    val title: String,
    val shortTitle: String,
    val subtitle: String,
    val url: String,
    val category: NiceHashLinkCategory,
    val iconKey: EndpointIconKey,
    val showInQuickBookmarks: Boolean = false
)

enum class ProbeHealth {
    IDLE,
    CHECKING,
    ONLINE,
    SLOW,
    ERROR
}

data class NiceHashLinkProbeResult(
    val endpointId: String,
    val health: ProbeHealth = ProbeHealth.IDLE,
    val httpCode: Int? = null,
    val latencyMs: Long? = null,
    val checkedAtMs: Long? = null,
    val detail: String = "Tap Check Live to verify"
)

object NiceHashPortalCatalog {
    const val SUPPORT_EMAIL = "lyle.gough@lg-digital.ca"
    const val NICEHASH_YOUTUBE_URL = "https://www.youtube.com/@NiceHash"
    const val NICEHASH_SUPPORT_URL = "https://www.nicehash.com/support"

    val endpoints: List<NiceHashEndpointItem> = listOf(
        NiceHashEndpointItem(
            id = "nh_website",
            title = "NiceHash Official Website",
            shortTitle = "Home",
            subtitle = "Main NiceHash portal, sign-in, and ecosystem overview.",
            url = "https://www.nicehash.com/",
            category = NiceHashLinkCategory.CORE,
            iconKey = EndpointIconKey.WEBSITE,
            showInQuickBookmarks = true
        ),
        NiceHashEndpointItem(
            id = "nh_mining",
            title = "Mining & Rig Manager Hub",
            shortTitle = "Mining",
            subtitle = "Connect GPUs, CPUs, or ASICs and manage payouts & rigs.",
            url = "https://www.nicehash.com/mining",
            category = NiceHashLinkCategory.CORE,
            iconKey = EndpointIconKey.MINING,
            showInQuickBookmarks = true
        ),
        NiceHashEndpointItem(
            id = "nh_marketplace",
            title = "Hashpower Marketplace",
            shortTitle = "Marketplace",
            subtitle = "Live order books and hashpower pricing across algorithms.",
            url = "https://www.nicehash.com/marketplace",
            category = NiceHashLinkCategory.MARKETPLACE,
            iconKey = EndpointIconKey.MARKETPLACE,
            showInQuickBookmarks = true
        ),
        NiceHashEndpointItem(
            id = "nh_easymining",
            title = "EasyMining Packages",
            shortTitle = "EasyMining",
            subtitle = "Solo and TeamMining packages for BTC, LTC, DOGE, KAS, and more.",
            url = "https://www.nicehash.com/easymining",
            category = NiceHashLinkCategory.MARKETPLACE,
            iconKey = EndpointIconKey.EASYMINING,
            showInQuickBookmarks = true
        ),
        NiceHashEndpointItem(
            id = "nh_algorithms",
            title = "Algorithms Directory",
            shortTitle = "Algorithms",
            subtitle = "Compare live payrates, difficulty, and active hashpower by algorithm.",
            url = "https://www.nicehash.com/algorithm",
            category = NiceHashLinkCategory.MARKETPLACE,
            iconKey = EndpointIconKey.ALGORITHMS,
            showInQuickBookmarks = false
        ),
        NiceHashEndpointItem(
            id = "nh_calculator",
            title = "Profitability Calculator",
            shortTitle = "Calculator",
            subtitle = "Estimate daily earnings & power costs for GPUs, CPUs, and ASICs.",
            url = "https://www.nicehash.com/profitability-calculator",
            category = NiceHashLinkCategory.MINING_TOOLS,
            iconKey = EndpointIconKey.CALCULATOR,
            showInQuickBookmarks = true
        ),
        NiceHashEndpointItem(
            id = "nh_downloads",
            title = "Download Center",
            shortTitle = "Downloads",
            subtitle = "Official NiceHash QuickMiner, NiceHash Miner, and NHOS releases.",
            url = "https://www.nicehash.com/download-center",
            category = NiceHashLinkCategory.MINING_TOOLS,
            iconKey = EndpointIconKey.DOWNLOAD,
            showInQuickBookmarks = true
        ),
        NiceHashEndpointItem(
            id = "nh_stratum",
            title = "Stratum Generator",
            shortTitle = "Stratum",
            subtitle = "Generate exact stratum+tcp / SSL URLs and ports for ASICs and miners.",
            url = "https://www.nicehash.com/stratum-generator",
            category = NiceHashLinkCategory.MINING_TOOLS,
            iconKey = EndpointIconKey.STRATUM,
            showInQuickBookmarks = true
        ),
        NiceHashEndpointItem(
            id = "nh_support",
            title = "Help & Mining Guides",
            shortTitle = "Support",
            subtitle = "Official step-by-step setup guides, payouts FAQ, and security docs.",
            url = "https://www.nicehash.com/support",
            category = NiceHashLinkCategory.SUPPORT_DEV,
            iconKey = EndpointIconKey.SUPPORT,
            showInQuickBookmarks = true
        ),
        NiceHashEndpointItem(
            id = "nh_status",
            title = "System Status",
            shortTitle = "Status",
            subtitle = "Real-time uptime monitor for stratum servers, payouts, and web portal.",
            url = "https://status.nicehash.com/",
            category = NiceHashLinkCategory.SUPPORT_DEV,
            iconKey = EndpointIconKey.STATUS,
            showInQuickBookmarks = false
        ),
        NiceHashEndpointItem(
            id = "nh_blog",
            title = "NiceHash Blog & News",
            shortTitle = "Blog",
            subtitle = "Release notes, new algorithm announcements, and mining tutorials.",
            url = "https://www.nicehash.com/blog",
            category = NiceHashLinkCategory.SUPPORT_DEV,
            iconKey = EndpointIconKey.BLOG,
            showInQuickBookmarks = false
        ),
        NiceHashEndpointItem(
            id = "nh_api_docs",
            title = "REST API & Developer Docs",
            shortTitle = "API Docs",
            subtitle = "NiceHash public & authenticated API v2 reference for power users.",
            url = "https://www.nicehash.com/software-developers",
            category = NiceHashLinkCategory.SUPPORT_DEV,
            iconKey = EndpointIconKey.API_DOCS,
            showInQuickBookmarks = false
        )
    )

    val quickBookmarks: List<NiceHashEndpointItem>
        get() = endpoints.filter { it.showInQuickBookmarks }
}

/**
 * Live HTTP endpoint reachability and latency diagnostics powered by OkHttp.
 */
object NiceHashLinkDiagnosticsClient {
    private const val BROWSER_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .callTimeout(8, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    suspend fun probeEndpoint(item: NiceHashEndpointItem): NiceHashLinkProbeResult =
        withContext(Dispatchers.IO) {
            val started = SystemClock.elapsedRealtime()
            try {
                val headReq = Request.Builder()
                    .url(item.url)
                    .head()
                    .header("User-Agent", BROWSER_UA)
                    .header("Accept", "text/html,application/xhtml+xml,*/*;q=0.8")
                    .build()

                val code = client.newCall(headReq).execute().use { resp ->
                    if (resp.code in setOf(403, 405, 501)) {
                        // Some CDNs block HEAD; retry with a lightweight ranged GET.
                        val getReq = Request.Builder()
                            .url(item.url)
                            .get()
                            .header("User-Agent", BROWSER_UA)
                            .header("Range", "bytes=0-1024")
                            .build()
                        client.newCall(getReq).execute().use { getResp -> getResp.code }
                    } else {
                        resp.code
                    }
                }
                val elapsed = (SystemClock.elapsedRealtime() - started).coerceAtLeast(1L)
                val now = System.currentTimeMillis()
                when {
                    code in 200..399 -> NiceHashLinkProbeResult(
                        endpointId = item.id,
                        health = if (elapsed > 1800L) ProbeHealth.SLOW else ProbeHealth.ONLINE,
                        httpCode = code,
                        latencyMs = elapsed,
                        checkedAtMs = now,
                        detail = if (elapsed > 1800L) "HTTP $code · Slow (${elapsed}ms)" else "HTTP $code · ${elapsed}ms"
                    )
                    code == 403 -> NiceHashLinkProbeResult(
                        endpointId = item.id,
                        health = ProbeHealth.ONLINE,
                        httpCode = code,
                        latencyMs = elapsed,
                        checkedAtMs = now,
                        detail = "Reachable (Bot Shield · ${elapsed}ms)"
                    )
                    else -> NiceHashLinkProbeResult(
                        endpointId = item.id,
                        health = ProbeHealth.ERROR,
                        httpCode = code,
                        latencyMs = elapsed,
                        checkedAtMs = now,
                        detail = "HTTP $code · ${elapsed}ms"
                    )
                }
            } catch (e: Exception) {
                val elapsed = (SystemClock.elapsedRealtime() - started).coerceAtLeast(1L)
                NiceHashLinkProbeResult(
                    endpointId = item.id,
                    health = ProbeHealth.ERROR,
                    httpCode = null,
                    latencyMs = elapsed,
                    checkedAtMs = System.currentTimeMillis(),
                    detail = e.javaClass.simpleName + ": " + (e.localizedMessage?.take(48) ?: "Unreachable")
                )
            }
        }

    suspend fun probeAll(items: List<NiceHashEndpointItem>): Map<String, NiceHashLinkProbeResult> =
        coroutineScope {
            items.map { item -> async { item.id to probeEndpoint(item) } }
                .awaitAll()
                .toMap()
        }
}

private val HTTPS_URL_REGEX = Regex("""https://[a-zA-Z0-9.-]+(?:/[^\s)\]}"'<>]*)?""")

/** Extracts deduplicated official NiceHash / YouTube HTTPS URLs from AI text replies. */
fun extractActionableUrls(text: String): List<String> {
    if (text.isBlank()) return emptyList()
    return HTTPS_URL_REGEX.findAll(text)
        .map { it.value.trimEnd('.', ',', ';', ':', '!', '?', ')') }
        .filter { url ->
            url.startsWith("https://www.nicehash.com") ||
                url.startsWith("https://status.nicehash.com") ||
                url.startsWith("https://www.youtube.com/@NiceHash")
        }
        .distinct()
        .take(5)
        .toList()
}

fun friendlyLabelForNiceHashUrl(url: String): String {
    val clean = url.trim().lowercase()
    return when {
        clean.startsWith("https://status.nicehash.com") -> "System Status"
        clean.contains("/profitability-calculator") -> "Profit Calculator"
        clean.contains("/download-center") -> "Download Center"
        clean.contains("/stratum-generator") -> "Stratum Generator"
        clean.contains("/software-developers") -> "REST API Docs"
        clean.contains("/easymining") -> "EasyMining"
        clean.contains("/marketplace") -> "Marketplace"
        clean.contains("/algorithm/") -> "Algorithm: ${url.substringAfter("/algorithm/").substringBefore("?").uppercase()}"
        clean.contains("/algorithm") -> "Algorithms"
        clean.contains("/mining") -> "Mining & Rigs"
        clean.contains("/support") -> "Help & Guides"
        clean.contains("/blog") -> "NiceHash Blog"
        clean.contains("youtube.com") -> "NiceHash YouTube"
        else -> "NiceHash Portal"
    }
}

/** Validates HTTPS-only URL and launches external Android browser safely. */
fun openExternalHttpsUrl(context: Context, rawUrl: String): Boolean {
    val url = rawUrl.trim()
    if (!url.startsWith("https://")) return false
    return runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrElse {
        Toast.makeText(context, "Could not open browser for this link.", Toast.LENGTH_SHORT).show()
        false
    }
}

fun copyUrlToClipboard(context: Context, label: String, url: String) {
    runCatching {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, url))
        Toast.makeText(context, "Copied $label link", Toast.LENGTH_SHORT).show()
    }
}

fun launchSupportEmailDraft(
    context: Context,
    subject: String,
    body: String
): Boolean {
    return runCatching {
        val mailtoUri = Uri.parse(
            "mailto:${NiceHashPortalCatalog.SUPPORT_EMAIL}" +
                "?subject=${Uri.encode(subject)}" +
                "&body=${Uri.encode(body)}"
        )
        val intent = Intent(Intent.ACTION_SENDTO, mailtoUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrElse {
        Toast.makeText(
            context,
            "No email app found. Support email: ${NiceHashPortalCatalog.SUPPORT_EMAIL}",
            Toast.LENGTH_LONG
        ).show()
        false
    }
}
