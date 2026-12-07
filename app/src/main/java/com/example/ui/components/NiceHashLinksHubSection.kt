package com.example.ui.components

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.EndpointIconKey
import com.example.data.NiceHashEndpointItem
import com.example.data.NiceHashLinkCategory
import com.example.data.NiceHashLinkDiagnosticsClient
import com.example.data.NiceHashLinkProbeResult
import com.example.data.NiceHashPortalCatalog
import com.example.data.ProbeHealth
import com.example.data.copyUrlToClipboard
import com.example.data.openExternalHttpsUrl
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.theme.NiceHashColors
import com.example.ui.theme.NiceHashFontFamily
import kotlinx.coroutines.launch

private fun iconForEndpoint(key: EndpointIconKey): ImageVector = when (key) {
    EndpointIconKey.WEBSITE -> Icons.Default.Language
    EndpointIconKey.MINING -> Icons.Default.Memory
    EndpointIconKey.MARKETPLACE -> Icons.Default.Storefront
    EndpointIconKey.EASYMINING -> Icons.Default.Bolt
    EndpointIconKey.ALGORITHMS -> Icons.Default.Tune
    EndpointIconKey.CALCULATOR -> Icons.Default.Calculate
    EndpointIconKey.DOWNLOAD -> Icons.Default.Download
    EndpointIconKey.STRATUM -> Icons.Default.Hub
    EndpointIconKey.SUPPORT -> Icons.AutoMirrored.Filled.HelpOutline
    EndpointIconKey.STATUS -> Icons.Default.MonitorHeart
    EndpointIconKey.BLOG -> Icons.AutoMirrored.Filled.Article
    EndpointIconKey.API_DOCS -> Icons.Default.Code
}

@Composable
fun NiceHashLinksHubSection(
    onOpenInPortal: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(NiceHashLinkCategory.ALL) }
    var probeResults by remember { mutableStateOf<Map<String, NiceHashLinkProbeResult>>(emptyMap()) }
    var isCheckingAll by remember { mutableStateOf(false) }

    fun checkAllEndpoints() {
        if (isCheckingAll) return
        isCheckingAll = true
        probeResults = NiceHashPortalCatalog.endpoints.associate { item ->
            item.id to NiceHashLinkProbeResult(
                endpointId = item.id,
                health = ProbeHealth.CHECKING,
                detail = "Checking live HTTP reachability…"
            )
        }
        scope.launch {
            val results = NiceHashLinkDiagnosticsClient.probeAll(NiceHashPortalCatalog.endpoints)
            probeResults = results
            isCheckingAll = false
        }
    }

    fun checkSingleEndpoint(item: NiceHashEndpointItem) {
        probeResults = probeResults + (
            item.id to NiceHashLinkProbeResult(
                endpointId = item.id,
                health = ProbeHealth.CHECKING,
                detail = "Pinging…"
            )
        )
        scope.launch {
            val res = NiceHashLinkDiagnosticsClient.probeEndpoint(item)
            probeResults = probeResults + (item.id to res)
        }
    }

    // Automatically run an initial live check the first time this tab is opened
    LaunchedEffect(Unit) {
        if (probeResults.isEmpty()) {
            checkAllEndpoints()
        }
    }

    val filteredEndpoints = remember(searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        NiceHashPortalCatalog.endpoints.filter { item ->
            val catMatch = selectedCategory == NiceHashLinkCategory.ALL || item.category == selectedCategory
            val qMatch = q.isBlank() ||
                item.title.lowercase().contains(q) ||
                item.subtitle.lowercase().contains(q) ||
                item.url.lowercase().contains(q)
            catMatch && qMatch
        }
    }

    val onlineCount = probeResults.values.count {
        it.health == ProbeHealth.ONLINE || it.health == ProbeHealth.SLOW
    }
    val avgLatencyMs = remember(probeResults) {
        val latencies = probeResults.values.mapNotNull { it.latencyMs }
        if (latencies.isNotEmpty()) latencies.average().toLong() else null
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("nicehash_links_hub_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Diagnostics summary & Search card
        NiceHashBrandedCard(highlightBorder = true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "VERIFIED NICEHASH LINKS & LIVE PING",
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.5.sp,
                        color = NiceHashColors.Yellow
                    )
                    Text(
                        text = when {
                            isCheckingAll -> "Checking all ${NiceHashPortalCatalog.endpoints.size} official endpoints live…"
                            probeResults.isNotEmpty() -> {
                                val avgTxt = avgLatencyMs?.let { " · avg ${it}ms" } ?: ""
                                "$onlineCount / ${NiceHashPortalCatalog.endpoints.size} Online$avgTxt"
                            }
                            else -> "12 verified official NiceHash HTTPS endpoints"
                        },
                        fontFamily = DmMonoFontFamily,
                        fontSize = 11.sp,
                        color = if (onlineCount == NiceHashPortalCatalog.endpoints.size) {
                            NiceHashColors.ProfitTeal
                        } else {
                            NiceHashColors.InkSecondary
                        }
                    )
                }

                Button(
                    onClick = { checkAllEndpoints() },
                    enabled = !isCheckingAll,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NiceHashColors.Yellow,
                        contentColor = NiceHashColors.Charcoal
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("links_check_all_live_button")
                ) {
                    if (isCheckingAll) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = NiceHashColors.Charcoal
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.NetworkCheck,
                            contentDescription = "Check All Live",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isCheckingAll) "Checking…" else "Check Live",
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.5.sp
                    )
                }
            }

            // Search box
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        text = "Search links (stratum, calculator, rigs, status…)",
                        fontFamily = NiceHashFontFamily,
                        fontSize = 12.sp,
                        color = NiceHashColors.InkMuted
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search Links",
                        tint = NiceHashColors.Yellow
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Clear Search",
                                tint = NiceHashColors.InkSecondary
                            )
                        }
                    }
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NiceHashColors.Yellow,
                    unfocusedBorderColor = NiceHashColors.BorderHairline,
                    focusedTextColor = NiceHashColors.InkWhite,
                    unfocusedTextColor = NiceHashColors.InkWhite,
                    cursorColor = NiceHashColors.Yellow,
                    focusedContainerColor = NiceHashColors.CardElevated,
                    unfocusedContainerColor = NiceHashColors.CardElevated
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("links_search_input")
            )

            // Category filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NiceHashLinkCategory.entries.forEach { cat ->
                    val isSelected = selectedCategory == cat
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedCategory = cat },
                        label = {
                            Text(
                                text = cat.label,
                                fontFamily = NiceHashFontFamily,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                fontSize = 11.5.sp
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NiceHashColors.Yellow,
                            selectedLabelColor = NiceHashColors.Charcoal,
                            containerColor = NiceHashColors.CardElevated,
                            labelColor = NiceHashColors.InkWhite
                        ),
                        modifier = Modifier.testTag("links_cat_${cat.name.lowercase()}")
                    )
                }
            }
        }

        // Endpoint cards
        if (filteredEndpoints.isEmpty()) {
            NiceHashBrandedCard {
                Text(
                    text = "No verified links match \"$searchQuery\". Try clearing the filter.",
                    fontFamily = NiceHashFontFamily,
                    fontSize = 13.sp,
                    color = NiceHashColors.InkSecondary
                )
            }
        } else {
            filteredEndpoints.forEach { item ->
                val probe = probeResults[item.id] ?: NiceHashLinkProbeResult(item.id)
                EndpointDiagnosticCard(
                    item = item,
                    probe = probe,
                    onPing = { checkSingleEndpoint(item) },
                    onOpenPortal = { onOpenInPortal(item.url) },
                    onOpenBrowser = { openExternalHttpsUrl(context, item.url) },
                    onCopy = { copyUrlToClipboard(context, item.title, item.url) }
                )
            }
        }
    }
}

@Composable
private fun EndpointDiagnosticCard(
    item: NiceHashEndpointItem,
    probe: NiceHashLinkProbeResult,
    onPing: () -> Unit,
    onOpenPortal: () -> Unit,
    onOpenBrowser: () -> Unit,
    onCopy: () -> Unit
) {
    val statusColor = when (probe.health) {
        ProbeHealth.ONLINE -> NiceHashColors.ProfitTeal
        ProbeHealth.SLOW -> NiceHashColors.Yellow
        ProbeHealth.ERROR -> NiceHashColors.LossRed
        ProbeHealth.CHECKING -> NiceHashColors.YellowBright
        ProbeHealth.IDLE -> NiceHashColors.InkMuted
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(NiceHashColors.CardDark)
            .border(1.dp, NiceHashColors.BorderHairline, RoundedCornerShape(14.dp))
            .padding(13.dp)
            .testTag("endpoint_card_${item.id}"),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(NiceHashColors.Yellow.copy(alpha = 0.14f))
                        .border(1.dp, NiceHashColors.Yellow.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = iconForEndpoint(item.iconKey),
                        contentDescription = item.title,
                        tint = NiceHashColors.Yellow,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                        color = NiceHashColors.InkWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.url.removePrefix("https://"),
                        fontFamily = DmMonoFontFamily,
                        fontSize = 10.5.sp,
                        color = NiceHashColors.YellowBright,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Live status pill (tap to re-ping individually)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(statusColor.copy(alpha = 0.15f))
                    .border(1.dp, statusColor.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                    .clickable(onClick = onPing)
                    .padding(horizontal = 9.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                when (probe.health) {
                    ProbeHealth.CHECKING -> CircularProgressIndicator(
                        modifier = Modifier.size(11.dp),
                        strokeWidth = 1.6.dp,
                        color = statusColor
                    )
                    ProbeHealth.ONLINE, ProbeHealth.SLOW -> Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Online",
                        tint = statusColor,
                        modifier = Modifier.size(12.dp)
                    )
                    ProbeHealth.ERROR -> Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = "Error",
                        tint = statusColor,
                        modifier = Modifier.size(12.dp)
                    )
                    ProbeHealth.IDLE -> Icon(
                        imageVector = Icons.Default.NetworkCheck,
                        contentDescription = "Ping",
                        tint = statusColor,
                        modifier = Modifier.size(12.dp)
                    )
                }
                Text(
                    text = when (probe.health) {
                        ProbeHealth.ONLINE -> "${probe.latencyMs ?: 0}ms"
                        ProbeHealth.SLOW -> "Slow ${probe.latencyMs ?: 0}ms"
                        ProbeHealth.ERROR -> probe.httpCode?.let { "HTTP $it" } ?: "Error"
                        ProbeHealth.CHECKING -> "Ping…"
                        ProbeHealth.IDLE -> "Ping"
                    },
                    fontFamily = DmMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = statusColor
                )
            }
        }

        Text(
            text = item.subtitle,
            fontFamily = NiceHashFontFamily,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            color = NiceHashColors.InkSecondary
        )

        if (probe.health != ProbeHealth.IDLE) {
            Text(
                text = probe.detail,
                fontFamily = DmMonoFontFamily,
                fontSize = 10.sp,
                color = statusColor
            )
        }

        // 3 Actions: Open in Portal, Open in Browser, Copy URL
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onOpenPortal,
                colors = ButtonDefaults.buttonColors(
                    containerColor = NiceHashColors.Yellow,
                    contentColor = NiceHashColors.Charcoal
                ),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier
                    .weight(1.3f)
                    .heightIn(min = 48.dp)
                    .testTag("endpoint_open_portal_${item.id}")
            ) {
                Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "Open Portal",
                    fontFamily = NiceHashFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 11.5.sp,
                    maxLines = 1
                )
            }

            OutlinedButton(
                onClick = onOpenBrowser,
                border = BorderStroke(1.dp, NiceHashColors.Yellow.copy(alpha = 0.65f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = NiceHashColors.YellowBright),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("endpoint_open_browser_${item.id}")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Browser",
                    fontFamily = NiceHashFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    maxLines = 1
                )
            }

            OutlinedButton(
                onClick = onCopy,
                border = BorderStroke(1.dp, NiceHashColors.BorderHairline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = NiceHashColors.InkSecondary),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("endpoint_copy_${item.id}")
            ) {
                Icon(
                    Icons.Default.ContentCopy,
                    contentDescription = "Copy ${item.title} URL",
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
