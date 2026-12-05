package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.TrackedVirtualMiningSession
import com.example.data.remote.NiceHashMarketplaceClient
import com.example.domain.engine.NiceHashProfitLabEngine
import com.example.domain.models.BaseFiatCurrency
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.theme.NiceHashColors
import com.example.ui.theme.NiceHashFontFamily
import com.example.viewmodel.HomeMineUiState
import com.example.viewmodel.NiceHashArbitrageUiState
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.max

private enum class VirtualChartMode(val label: String) {
    PAYOUT_PROGRESS("Payout & Progress"),
    LIVE_RATE("Live Rate Stream")
}

private data class LiveRateTick(
    val timestampMs: Long,
    val rateFiatPerUnitDay: Double,
    val payoutFiat: Double
)

/**
 * Real-time Virtual Mining Live Dashboard with interactive multi-series Canvas line chart,
 * 1-second live countdown progress timers, CAD/USD payout tracking, connected NiceHash
 * account telemetry, and direct NiceHash buy-and-track package links.
 */
@Composable
fun NiceHashVirtualDashboardSection(
    state: NiceHashArbitrageUiState,
    homeMineState: HomeMineUiState?,
    sessions: List<TrackedVirtualMiningSession>,
    selectedFiat: BaseFiatCurrency,
    btcPriceUsd: Double,
    usdToCadRate: Double,
    onAddSession: (TrackedVirtualMiningSession) -> Unit,
    onUpdateSessionPayout: (sessionId: String, payoutUsd: Double, status: String) -> Unit,
    onRemoveSession: (sessionId: String) -> Unit,
    onRefreshLive: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    val fx = usdToCadRate.takeIf { it in 0.8..2.5 } ?: 1.38
    val fiatMult = if (selectedFiat == BaseFiatCurrency.CAD) fx else 1.0
    fun usdToFiat(usd: Double): Double = usd * fiatMult
    fun fiatToUsd(fiat: Double): Double = if (fiatMult > 0.0) fiat / fiatMult else fiat

    // 1-second real-time clock for live progress bars, countdowns, and smooth line-chart telemetry
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    // Pulsing indicator animation for live telemetry badge
    val pulseTransition = rememberInfiniteTransition(label = "nh_live_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "nh_pulse_alpha"
    )

    // Real-time live rate & payout history captured from live NiceHash polls
    val liveTicks = remember { mutableStateListOf<LiveRateTick>() }
    val activeAlgoRateBtc = state.orderBookAnalysis?.globalPayingBtcPerUnitDay
        ?: state.algoRates[state.selectedAlgorithm]?.payingBtcPerUnitDay
        ?: state.algoRates.values.firstOrNull()?.payingBtcPerUnitDay
        ?: 0.00042
    val activeAlgoUnit = state.orderBookAnalysis?.unitLabel
        ?: state.algoRates[state.selectedAlgorithm]?.unitLabel
        ?: "TH"
    val liveRateFiat = NiceHashProfitLabEngine.btcToFiat(activeAlgoRateBtc, btcPriceUsd, selectedFiat, fx)

    // Connected NiceHash account real-time payout (if configured in Home Mine)
    val connectedNhSnapshot = remember(homeMineState?.remotePoolSnapshots) {
        homeMineState?.remotePoolSnapshots?.values?.firstOrNull {
            it.provider.name.contains("NICEHASH", ignoreCase = true) && it.online
        }
    }
    val connectedUnpaidUsd = connectedNhSnapshot?.unpaidBalanceUsd
        ?.takeIf { it > 0.0 } ?: ((connectedNhSnapshot?.unpaidBalanceCoin ?: 0.0) * btcPriceUsd)
    val connectedDailyUsd = connectedNhSnapshot?.dailyEstRevenueUsd ?: 0.0

    // Aggregate tracked sessions
    val activeSessions = sessions.filter { !it.isFinished(nowMs) }
    val totalCostUsd = sessions.sumOf { it.costUsd }
    val totalLivePayoutUsd = sessions.sumOf { it.liveAccruedPayoutUsd(nowMs) } + connectedUnpaidUsd
    val avgProgressPct = if (sessions.isNotEmpty()) {
        (sessions.map { it.progressFraction(nowMs) }.average() * 100.0)
    } else if (connectedNhSnapshot != null && connectedUnpaidUsd > 0.0) {
        ((connectedUnpaidUsd / (0.0005 * btcPriceUsd)).coerceIn(0.0, 1.0) * 100.0)
    } else 0.0

    // Record live telemetry sample whenever NiceHash updates or every 15s while screen is active
    LaunchedEffect(state.lastUpdatedMs, totalLivePayoutUsd, liveRateFiat) {
        val last = liveTicks.lastOrNull()
        val shouldAppend = last == null ||
            (System.currentTimeMillis() - last.timestampMs) >= 12_000L ||
            kotlin.math.abs(last.rateFiatPerUnitDay - liveRateFiat) > 0.0001
        if (shouldAppend) {
            liveTicks.add(
                LiveRateTick(
                    timestampMs = System.currentTimeMillis(),
                    rateFiatPerUnitDay = liveRateFiat,
                    payoutFiat = usdToFiat(totalLivePayoutUsd)
                )
            )
            if (liveTicks.size > 40) liveTicks.removeAt(0)
        }
    }

    var chartMode by remember { mutableStateOf(VirtualChartMode.PAYOUT_PROGRESS) }
    var showAddForm by remember { mutableStateOf(false) }
    var editingPayoutSessionId by remember { mutableStateOf<String?>(null) }
    var payoutEditInput by remember { mutableStateOf("") }

    // Manual tracker form state
    var formAlgoIdx by remember { mutableStateOf(0) }
    var formCostFiatText by remember { mutableStateOf("50") }
    var formDurationMin by remember { mutableStateOf(60) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("nicehash_virtual_dashboard_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. REAL-TIME VIRTUAL MINING COMMAND HEADER & KPI STRIP
        NiceHashBrandedCard(highlightBorder = true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(NiceHashColors.ProfitTeal.copy(alpha = pulseAlpha))
                    )
                    Column {
                        Text(
                            text = "LIVE VIRTUAL MINING DASHBOARD",
                            fontFamily = DmMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = NiceHashColors.Yellow
                        )
                        Text(
                            text = "${activeSessions.size} active · ${sessions.size} tracked · Live 1s clock (${selectedFiat.code})",
                            fontFamily = DmMonoFontFamily,
                            fontSize = 10.sp,
                            color = NiceHashColors.InkMuted
                        )
                    }
                }
                OutlinedButton(
                    onClick = onRefreshLive,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .testTag("nh_vboard_sync_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Sync live", tint = NiceHashColors.Yellow, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Sync", fontFamily = NiceHashFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = NiceHashColors.Yellow)
                }
            }

            // 4 Live KPI Cards in CAD / USD
            val totalPayoutFiat = usdToFiat(totalLivePayoutUsd)
            val totalCostFiat = usdToFiat(totalCostUsd)
            val netFiat = totalPayoutFiat - totalCostFiat

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DashboardKpiBox(
                    label = "Live Payout (${selectedFiat.code})",
                    value = NiceHashProfitLabEngine.formatFiatAmount(totalPayoutFiat, selectedFiat),
                    sub = NiceHashProfitLabEngine.formatBtcSub(if (btcPriceUsd > 0) totalLivePayoutUsd / btcPriceUsd else 0.0),
                    valueColor = NiceHashColors.ProfitTeal,
                    modifier = Modifier.weight(1f)
                )
                DashboardKpiBox(
                    label = "Progress / Active",
                    value = "${"%.1f".format(Locale.US, avgProgressPct)}%",
                    sub = if (activeSessions.isNotEmpty()) {
                        "Next: ${formatCountdown(activeSessions.minOf { it.remainingMillis(nowMs) })}"
                    } else "Ready to track",
                    valueColor = NiceHashColors.YellowBright,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DashboardKpiBox(
                    label = "Net vs Cost (${selectedFiat.code})",
                    value = NiceHashProfitLabEngine.formatFiatAmount(netFiat, selectedFiat, signed = true),
                    sub = "Cost ${NiceHashProfitLabEngine.formatFiatAmount(totalCostFiat, selectedFiat)}",
                    valueColor = if (netFiat >= 0.0) NiceHashColors.ProfitTeal else NiceHashColors.LossRed,
                    modifier = Modifier.weight(1f)
                )
                DashboardKpiBox(
                    label = "Live NiceHash Rate",
                    value = "${NiceHashProfitLabEngine.formatFiatAmount(liveRateFiat, selectedFiat)}/$activeAlgoUnit/d",
                    sub = state.orderBookAnalysis?.title ?: state.selectedAlgorithm,
                    valueColor = NiceHashColors.InkWhite,
                    modifier = Modifier.weight(1f)
                )
            }

            // Connected NiceHash Account Live Stream (if already configured in Home Mine)
            if (connectedNhSnapshot != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(NiceHashColors.ProfitTeal.copy(alpha = 0.10f))
                        .border(1.dp, NiceHashColors.ProfitTeal.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "NICEHASH ACCOUNT LIVE · ${connectedNhSnapshot.onlineWorkers} WORKERS ONLINE",
                            fontFamily = DmMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = NiceHashColors.ProfitTeal
                        )
                        Text(
                            text = "Unpaid ${NiceHashProfitLabEngine.formatFiatAmount(usdToFiat(connectedUnpaidUsd), selectedFiat)} · Est. ${NiceHashProfitLabEngine.formatFiatAmount(usdToFiat(connectedDailyUsd), selectedFiat)}/day",
                            fontFamily = NiceHashFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.5.sp,
                            color = NiceHashColors.InkWhite
                        )
                    }
                    NiceHashMarkLogo(size = 24.dp)
                }
            }

            // 2. REAL-TIME MULTI-SERIES LINE CHART
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VirtualChartMode.entries.forEach { mode ->
                    val sel = chartMode == mode
                    FilterChip(
                        selected = sel,
                        onClick = { chartMode = mode },
                        label = {
                            Text(
                                text = mode.label,
                                fontFamily = NiceHashFontFamily,
                                fontWeight = if (sel) FontWeight.ExtraBold else FontWeight.SemiBold,
                                fontSize = 11.5.sp
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NiceHashColors.Yellow,
                            selectedLabelColor = NiceHashColors.Charcoal,
                            containerColor = NiceHashColors.CardElevated,
                            labelColor = NiceHashColors.InkWhite
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("nh_vchart_mode_${mode.name.lowercase(Locale.US)}")
                    )
                }
            }

            // Build time-series points for the real-time line chart
            val payoutCurvePoints = remember(sessions, nowMs, selectedFiat, connectedUnpaidUsd, btcPriceUsd) {
                buildRealtimePayoutCurve(
                    sessions = sessions,
                    nowMs = nowMs,
                    connectedUnpaidUsd = connectedUnpaidUsd,
                    fiatMult = fiatMult
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(NiceHashColors.Charcoal)
                    .border(1.dp, NiceHashColors.Yellow.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val primarySeries: List<Double> = when (chartMode) {
                        VirtualChartMode.PAYOUT_PROGRESS -> payoutCurvePoints.map { it.first }
                        VirtualChartMode.LIVE_RATE -> {
                            val raw = liveTicks.map { it.rateFiatPerUnitDay }
                            if (raw.size >= 2) raw else listOf(liveRateFiat * 0.992, liveRateFiat * 0.998, liveRateFiat)
                        }
                    }
                    val baselineFiat: Double? = if (chartMode == VirtualChartMode.PAYOUT_PROGRESS && totalCostFiat > 0.0) {
                        totalCostFiat
                    } else null
                    val maxVal = max(
                        max(primarySeries.maxOrNull() ?: 1.0, baselineFiat ?: 0.0),
                        1.0
                    ) * 1.12
                    val minVal = if (chartMode == VirtualChartMode.LIVE_RATE) {
                        (primarySeries.minOrNull() ?: 0.0) * 0.96
                    } else 0.0
                    val range = max(maxVal - minVal, 0.001)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (chartMode == VirtualChartMode.PAYOUT_PROGRESS) {
                                "Real-Time Accrued Payout (${selectedFiat.code})"
                            } else {
                                "Live Paying Rate Stream (${selectedFiat.code}/$activeAlgoUnit/d)"
                            },
                            fontFamily = NiceHashFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            color = NiceHashColors.YellowBright
                        )
                        Text(
                            text = "Peak ${NiceHashProfitLabEngine.formatFiatAmount(maxVal, selectedFiat)}",
                            fontFamily = DmMonoFontFamily,
                            fontSize = 10.sp,
                            color = NiceHashColors.ProfitTeal
                        )
                    }

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(175.dp)
                            .testTag("nh_virtual_realtime_line_chart")
                    ) {
                        val padL = 8.dp.toPx()
                        val padR = 12.dp.toPx()
                        val padT = 10.dp.toPx()
                        val padB = 14.dp.toPx()
                        val chartW = (size.width - padL - padR).coerceAtLeast(1f)
                        val chartH = (size.height - padT - padB).coerceAtLeast(1f)

                        // Subtle horizontal grid lines
                        for (g in 0..3) {
                            val gy = padT + (g / 3f) * chartH
                            drawLine(
                                color = NiceHashColors.BorderHairline.copy(alpha = 0.55f),
                                start = Offset(padL, gy),
                                end = Offset(size.width - padR, gy),
                                strokeWidth = 1.dp.toPx()
                            )
                        }

                        // Cost Breakeven dashed line (gold)
                        if (baselineFiat != null) {
                            val by = padT + chartH - (((baselineFiat - minVal) / range).toFloat().coerceIn(0f, 1f) * chartH)
                            drawLine(
                                color = NiceHashColors.Yellow.copy(alpha = 0.85f),
                                start = Offset(padL, by),
                                end = Offset(size.width - padR, by),
                                strokeWidth = 1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                            )
                        }

                        // Primary real-time line + glow gradient fill
                        if (primarySeries.size >= 2) {
                            val linePath = Path()
                            val fillPath = Path()
                            var lastPt = Offset(padL, padT + chartH)

                            primarySeries.forEachIndexed { idx, value ->
                                val x = padL + (idx.toFloat() / (primarySeries.size - 1).toFloat()) * chartW
                                val y = padT + chartH - (((value - minVal) / range).toFloat().coerceIn(0f, 1f) * chartH)
                                if (idx == 0) {
                                    linePath.moveTo(x, y)
                                    fillPath.moveTo(x, padT + chartH)
                                    fillPath.lineTo(x, y)
                                } else {
                                    linePath.lineTo(x, y)
                                    fillPath.lineTo(x, y)
                                }
                                lastPt = Offset(x, y)
                            }
                            fillPath.lineTo(lastPt.x, padT + chartH)
                            fillPath.close()

                            val accent = if (chartMode == VirtualChartMode.PAYOUT_PROGRESS) NiceHashColors.ProfitTeal else NiceHashColors.Yellow
                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(accent.copy(alpha = 0.28f), Color.Transparent),
                                    startY = padT,
                                    endY = padT + chartH
                                )
                            )
                            drawPath(
                                path = linePath,
                                color = accent,
                                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                            )
                            // Live pulsing head marker
                            drawCircle(
                                color = accent.copy(alpha = pulseAlpha * 0.35f),
                                radius = 9.dp.toPx(),
                                center = lastPt
                            )
                            drawCircle(
                                color = accent,
                                radius = 4.dp.toPx(),
                                center = lastPt
                            )
                        }
                    }

                    // Chart Legend
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (chartMode == VirtualChartMode.PAYOUT_PROGRESS) {
                                "● Payout Curve (${selectedFiat.code})   --- Cost Breakeven"
                            } else {
                                "● Live NiceHash Rate (${liveTicks.size} live ticks)"
                            },
                            fontFamily = DmMonoFontFamily,
                            fontSize = 10.sp,
                            color = NiceHashColors.InkMuted
                        )
                        Text(
                            text = "NOW",
                            fontFamily = DmMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = NiceHashColors.ProfitTeal
                        )
                    }
                }
            }

            // Quick action row: Add manual tracked session or jump to NiceHash EasyMining
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { showAddForm = !showAddForm },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NiceHashColors.Yellow,
                        contentColor = NiceHashColors.Charcoal
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp)
                        .testTag("nh_vboard_add_session_toggle")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Track virtual mining", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (showAddForm) "Hide Tracker Form" else "Track Active Order",
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp
                    )
                }
                NiceHashBrandedLinkButton(
                    text = "Buy EasyMining",
                    url = NICEHASH_EASYMINING_URL,
                    filled = false,
                    compact = true,
                    testTagName = "nh_vboard_easymining_link"
                )
            }

            // Expandable Manual Virtual Mining Tracker Form (CAD / USD)
            if (showAddForm) {
                val algos = NiceHashMarketplaceClient.SUPPORTED_ALGORITHMS
                val pickedAlgo = algos[formAlgoIdx.coerceIn(0, algos.lastIndex)]
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(NiceHashColors.CardElevated)
                        .border(1.dp, NiceHashColors.Yellow.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "START TRACKING A NICEHASH PACKAGE OR ORDER (${selectedFiat.code})",
                        fontFamily = DmMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        color = NiceHashColors.Yellow
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        algos.forEachIndexed { idx, algo ->
                            val sel = formAlgoIdx == idx
                            FilterChip(
                                selected = sel,
                                onClick = { formAlgoIdx = idx },
                                leadingIcon = { NiceHashCoinLogoBadge(algo.primaryCoin, size = 18.dp) },
                                label = { Text(algo.primaryCoin, fontFamily = NiceHashFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NiceHashColors.Yellow,
                                    selectedLabelColor = NiceHashColors.Charcoal,
                                    containerColor = NiceHashColors.Charcoal,
                                    labelColor = NiceHashColors.InkWhite
                                )
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = formCostFiatText,
                            onValueChange = { s -> formCostFiatText = s.filter { it.isDigit() || it == '.' } },
                            label = { Text("Budget (${selectedFiat.code})", fontSize = 11.sp) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NiceHashColors.Yellow,
                                unfocusedBorderColor = NiceHashColors.BorderHairline,
                                focusedTextColor = NiceHashColors.InkWhite,
                                unfocusedTextColor = NiceHashColors.InkWhite
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Row(
                            modifier = Modifier.weight(1.2f),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(60 to "1h", 240 to "4h", 360 to "6h", 1440 to "24h").forEach { (mins, lbl) ->
                                val sel = formDurationMin == mins
                                FilterChip(
                                    selected = sel,
                                    onClick = { formDurationMin = mins },
                                    label = { Text(lbl, fontSize = 10.5.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = NiceHashColors.Yellow,
                                        selectedLabelColor = NiceHashColors.Charcoal,
                                        containerColor = NiceHashColors.Charcoal,
                                        labelColor = NiceHashColors.InkWhite
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val costFiat = formCostFiatText.toDoubleOrNull()?.coerceAtLeast(1.0) ?: 50.0
                                val costUsd = fiatToUsd(costFiat)
                                val buyLink = niceHashMarketplaceUrlForAlgo(pickedAlgo.code)
                                onAddSession(
                                    TrackedVirtualMiningSession(
                                        name = "${pickedAlgo.title} Virtual Order",
                                        coinSymbol = pickedAlgo.primaryCoin.substringBefore("/"),
                                        algorithm = pickedAlgo.code,
                                        sessionType = "HASHPOWER_ORDER",
                                        buyUrl = buyLink,
                                        costUsd = costUsd,
                                        costBtc = if (btcPriceUsd > 0) costUsd / btcPriceUsd else 0.0,
                                        durationMinutes = formDurationMin,
                                        estimatedReturnUsd = costUsd * 1.01
                                    )
                                )
                                showAddForm = false
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NiceHashColors.ProfitTeal,
                                contentColor = NiceHashColors.Charcoal
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .testTag("nh_vboard_start_tracking_button")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Start Tracking", fontFamily = NiceHashFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // 3. TRACKED VIRTUAL MINING SESSIONS (REAL-TIME COUNTDOWN + LOG PAYOUT)
        NiceHashBrandedCard {
            Text(
                text = "ACTIVE & TRACKED VIRTUAL SESSIONS (${sessions.size})",
                fontFamily = DmMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = NiceHashColors.Yellow
            )
            if (sessions.isEmpty()) {
                Text(
                    text = "No active packages tracked yet. Tap \"Buy & Track\" on any Top Virtual Mining option below to open NiceHash and monitor live countdown progress and payouts on the line chart above.",
                    fontFamily = NiceHashFontFamily,
                    fontSize = 12.sp,
                    color = NiceHashColors.InkSecondary
                )
            } else {
                sessions.forEach { session ->
                    val progress = session.progressFraction(nowMs)
                    val remaining = session.remainingMillis(nowMs)
                    val accruedFiat = usdToFiat(session.liveAccruedPayoutUsd(nowMs))
                    val costFiat = usdToFiat(session.costUsd)
                    val isEditing = editingPayoutSessionId == session.id

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(NiceHashColors.CardElevated)
                            .border(
                                1.dp,
                                if (!session.isFinished(nowMs)) NiceHashColors.ProfitTeal.copy(alpha = 0.55f)
                                else NiceHashColors.BorderHairline,
                                RoundedCornerShape(12.dp)
                            )
                            .padding(11.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            NiceHashCoinLogoBadge(session.coinSymbol, size = 28.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${session.name} · ${session.coinSymbol}",
                                    fontFamily = NiceHashFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    color = NiceHashColors.InkWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (session.isFinished(nowMs)) {
                                        "Completed · Cost ${NiceHashProfitLabEngine.formatFiatAmount(costFiat, selectedFiat)}"
                                    } else {
                                        "LIVE · ${formatCountdown(remaining)} left · ${(progress * 100).toInt()}%"
                                    },
                                    fontFamily = DmMonoFontFamily,
                                    fontSize = 10.5.sp,
                                    color = if (session.isFinished(nowMs)) NiceHashColors.InkMuted else NiceHashColors.ProfitTeal
                                )
                            }
                            IconButton(
                                onClick = { onRemoveSession(session.id) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove session", tint = NiceHashColors.InkMuted, modifier = Modifier.size(17.dp))
                            }
                        }

                        LinearProgressIndicator(
                            progress = { progress },
                            color = if (session.recordedPayoutUsd >= session.costUsd) NiceHashColors.ProfitTeal else NiceHashColors.Yellow,
                            trackColor = NiceHashColors.Charcoal,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${if (session.recordedPayoutUsd > 0.0) "Realized" else "Est. Accrued"}: ${NiceHashProfitLabEngine.formatFiatAmount(accruedFiat, selectedFiat)}",
                                fontFamily = DmMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = if (accruedFiat >= costFiat) NiceHashColors.ProfitTeal else NiceHashColors.YellowBright
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        if (isEditing) {
                                            editingPayoutSessionId = null
                                        } else {
                                            editingPayoutSessionId = session.id
                                            payoutEditInput = "%.2f".format(Locale.US, accruedFiat)
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier.heightIn(min = 32.dp)
                                ) {
                                    Text("Log Payout", fontSize = 10.5.sp, color = NiceHashColors.ProfitTeal)
                                }
                                NiceHashBrandedLinkButton(
                                    text = "NiceHash",
                                    url = session.buyUrl,
                                    filled = false,
                                    compact = true
                                )
                            }
                        }

                        if (isEditing) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = payoutEditInput,
                                    onValueChange = { s -> payoutEditInput = s.filter { it.isDigit() || it == '.' } },
                                    label = { Text("Actual Payout (${selectedFiat.code})", fontSize = 10.5.sp) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = NiceHashColors.ProfitTeal,
                                        unfocusedBorderColor = NiceHashColors.BorderHairline,
                                        focusedTextColor = NiceHashColors.InkWhite,
                                        unfocusedTextColor = NiceHashColors.InkWhite
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        val actualFiat = payoutEditInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                                        val actualUsd = fiatToUsd(actualFiat)
                                        val nextStatus = if (actualUsd > session.costUsd * 1.5) "BLOCK_CAUGHT" else "COMPLETED"
                                        onUpdateSessionPayout(session.id, actualUsd, nextStatus)
                                        editingPayoutSessionId = null
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = NiceHashColors.ProfitTeal,
                                        contentColor = NiceHashColors.Charcoal
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier.heightIn(min = 44.dp)
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = "Save payout", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Save", fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. TOP VIRTUAL MINING OPTIONS — DIRECT NICEHASH BUY LINKS + 1-TAP LIVE TRACKER
        NiceHashBrandedCard {
            Text(
                text = "TOP VIRTUAL MINING OPTIONS · DIRECT NICEHASH BUY LINKS",
                fontFamily = DmMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = NiceHashColors.Yellow
            )
            Text(
                text = "Each link opens the exact NiceHash purchase page for that package or algorithm. Tap \"Buy & Track\" to open NiceHash and immediately watch progress & payouts on your live chart above.",
                fontFamily = NiceHashFontFamily,
                fontSize = 11.5.sp,
                color = NiceHashColors.InkSecondary
            )

            // Live EasyMining Packages first (if loaded from NiceHash API)
            state.virtualPackages.take(6).forEach { pkg ->
                val directBuyUrl = niceHashVirtualPackageBuyUrl(pkg.id, pkg.coinSymbol, pkg.isTeamPackage, pkg.buyUrl)
                val pkgCostFiat = usdToFiat(pkg.priceUsd)
                val pkgEvFiat = usdToFiat(pkg.expectedValueUsd)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(NiceHashColors.CardElevated)
                        .border(1.dp, NiceHashColors.Yellow.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(11.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NiceHashCoinLogoBadge(pkg.coinSymbol, size = 30.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${pkg.name} · ${pkg.coinSymbol}${if (pkg.isTeamPackage) " (Team)" else " (Solo)"}",
                                fontFamily = NiceHashFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                color = NiceHashColors.InkWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Cost ${NiceHashProfitLabEngine.formatFiatAmount(pkgCostFiat, selectedFiat)} · ${pkg.durationMinutes}m · Odds ${pkg.oddsLabel}",
                                fontFamily = DmMonoFontFamily,
                                fontSize = 10.5.sp,
                                color = NiceHashColors.YellowBright
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NiceHashBrandedLinkButton(
                            text = "Buy on NiceHash",
                            url = directBuyUrl,
                            filled = true,
                            modifier = Modifier.weight(1f),
                            testTagName = "nh_top_vpkg_buy_${pkg.id}"
                        )
                        OutlinedButton(
                            onClick = {
                                onAddSession(
                                    TrackedVirtualMiningSession(
                                        name = pkg.name,
                                        coinSymbol = pkg.coinSymbol,
                                        algorithm = pkg.algorithm,
                                        sessionType = if (pkg.isTeamPackage) "EASYMINING_TEAM" else "EASYMINING_SOLO",
                                        buyUrl = directBuyUrl,
                                        costUsd = pkg.priceUsd.coerceAtLeast(1.0),
                                        costBtc = pkg.priceBtc,
                                        durationMinutes = pkg.durationMinutes,
                                        estimatedReturnUsd = if (pkg.expectedValueUsd > 0.0) pkg.expectedValueUsd else pkg.priceUsd * 0.9
                                    )
                                )
                                runCatching { uriHandler.openUri(directBuyUrl) }
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("nh_top_vpkg_track_${pkg.id}")
                        ) {
                            Text("Buy & Track", fontFamily = NiceHashFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = NiceHashColors.ProfitTeal)
                        }
                    }
                }
            }

            // Always show live Hashpower Virtual Mining Options (directly priced from live NiceHash API)
            val quickAlgos = if (state.multiAlgoSpreads.isNotEmpty()) {
                state.multiAlgoSpreads.take(5).map { spread ->
                    Triple(
                        spread.algorithm,
                        "${spread.title} Hashpower (${spread.primaryCoin})",
                        spread.cheapestFloorBtc
                    )
                }
            } else {
                NiceHashMarketplaceClient.SUPPORTED_ALGORITHMS.take(5).map { meta ->
                    val rate = state.algoRates[meta.code]?.payingBtcPerUnitDay ?: 0.0004
                    Triple(meta.code, "${meta.title} Hashpower (${meta.primaryCoin})", rate)
                }
            }

            quickAlgos.forEachIndexed { idx, (algoCode, title, rateBtc) ->
                val primaryCoin = NiceHashProfitLabEngine.inferCoinTickerForAlgorithm(algoCode)
                val buyUrl = niceHashMarketplaceUrlForAlgo(algoCode)
                val rateFiat = NiceHashProfitLabEngine.btcToFiat(rateBtc, btcPriceUsd, selectedFiat, fx)
                val starterBudgetUsd = 50.0
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(11.dp))
                        .background(NiceHashColors.CardElevated)
                        .border(1.dp, NiceHashColors.BorderHairline, RoundedCornerShape(11.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NiceHashCoinLogoBadge(primaryCoin, size = 28.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            fontFamily = NiceHashFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = NiceHashColors.InkWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Live ${NiceHashProfitLabEngine.formatFiatAmount(rateFiat, selectedFiat)}/unit/d",
                            fontFamily = DmMonoFontFamily,
                            fontSize = 10.5.sp,
                            color = NiceHashColors.ProfitTeal
                        )
                    }
                    NiceHashBrandedLinkButton(
                        text = "Buy",
                        url = buyUrl,
                        filled = idx == 0,
                        compact = true,
                        testTagName = "nh_quick_hash_buy_${algoCode.lowercase(Locale.US)}"
                    )
                    OutlinedButton(
                        onClick = {
                            onAddSession(
                                TrackedVirtualMiningSession(
                                    name = title,
                                    coinSymbol = primaryCoin,
                                    algorithm = algoCode,
                                    sessionType = "HASHPOWER_ORDER",
                                    buyUrl = buyUrl,
                                    costUsd = starterBudgetUsd,
                                    costBtc = if (btcPriceUsd > 0) starterBudgetUsd / btcPriceUsd else 0.0,
                                    durationMinutes = 60,
                                    estimatedReturnUsd = starterBudgetUsd * 1.02
                                )
                            )
                            runCatching { uriHandler.openUri(buyUrl) }
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 34.dp)
                    ) {
                        Text("Track", fontFamily = NiceHashFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = NiceHashColors.ProfitTeal)
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardKpiBox(
    label: String,
    value: String,
    sub: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(NiceHashColors.CardElevated)
            .border(1.dp, NiceHashColors.BorderHairline, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            fontFamily = DmMonoFontFamily,
            fontSize = 9.5.sp,
            color = NiceHashColors.InkMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            fontFamily = NiceHashFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 14.sp,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = sub,
            fontFamily = DmMonoFontFamily,
            fontSize = 9.5.sp,
            color = NiceHashColors.InkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun formatCountdown(remainingMs: Long): String {
    val totalSec = (remainingMs / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) {
        "%dh %02dm %02ds".format(Locale.US, h, m, s)
    } else {
        "%02dm %02ds".format(Locale.US, m, s)
    }
}

private fun buildRealtimePayoutCurve(
    sessions: List<TrackedVirtualMiningSession>,
    nowMs: Long,
    connectedUnpaidUsd: Double,
    fiatMult: Double
): List<Pair<Double, Double>> {
    val steps = 16
    if (sessions.isEmpty()) {
        // Show live connected NiceHash unpaid balance curve (or clean zero baseline)
        return (0..steps).map { i ->
            val frac = i.toDouble() / steps.toDouble()
            (connectedUnpaidUsd * frac * fiatMult) to (frac * 100.0)
        }
    }
    val earliestStart = sessions.minOf { it.startedAtMs }
    val spanMs = max(nowMs - earliestStart, 60_000L)
    return (0..steps).map { i ->
        val frac = i.toDouble() / steps.toDouble()
        val sampleTime = earliestStart + (spanMs * frac).toLong()
        val payoutUsdAtT = sessions.sumOf { s ->
            if (sampleTime < s.startedAtMs) 0.0 else s.liveAccruedPayoutUsd(sampleTime)
        } + (connectedUnpaidUsd * frac)
        (payoutUsdAtT * fiatMult) to (frac * 100.0)
    }
}
