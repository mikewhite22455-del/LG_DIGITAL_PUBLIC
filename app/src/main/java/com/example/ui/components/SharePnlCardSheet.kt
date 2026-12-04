package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.Formatters
import com.example.core.PnlShareCardRenderer
import com.example.core.PnlShareSnapshot
import com.example.core.ShareHoldingSlice
import com.example.ui.theme.LgColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

private enum class ShareWindowMode(val label: String) {
    ALL_TIME("All-Time Return"),
    DAILY("24H Snapshot")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharePnlCardSheet(
    isLiveMode: Boolean,
    venueLabel: String,
    totalEquityUsd: Double,
    cashUsd: Double,
    holdingsValueUsd: Double,
    allTimeReturnUsd: Double,
    allTimeReturnPct: Double,
    dailyPnlUsd: Double,
    dailyPnlPct: Double,
    topHoldings: List<ShareHoldingSlice>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var hideDollars by remember { mutableStateOf(false) }
    var windowMode by remember { mutableStateOf(ShareWindowMode.ALL_TIME) }
    var isSharing by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val activePnlUsd = if (windowMode == ShareWindowMode.ALL_TIME) allTimeReturnUsd else dailyPnlUsd
    val activePnlPct = if (windowMode == ShareWindowMode.ALL_TIME) allTimeReturnPct else dailyPnlPct
    val isPositive = activePnlPct >= 0.0 && activePnlUsd >= 0.0
    val accent = if (isPositive) LgColors.Turquoise else LgColors.Crimson

    val snapshot = remember(
        isLiveMode,
        venueLabel,
        windowMode,
        totalEquityUsd,
        cashUsd,
        holdingsValueUsd,
        activePnlUsd,
        activePnlPct,
        topHoldings,
        hideDollars
    ) {
        PnlShareSnapshot(
            isLiveMode = isLiveMode,
            venueLabel = venueLabel,
            timeframeLabel = windowMode.label,
            totalEquityUsd = totalEquityUsd,
            cashUsd = cashUsd,
            holdingsValueUsd = holdingsValueUsd,
            headlinePnlUsd = activePnlUsd,
            headlinePnlPct = activePnlPct,
            topHoldings = topHoldings,
            hideDollarAmounts = hideDollars
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "SHARE PERFORMANCE SNAPSHOT",
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.Turquoise,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Branded PnL & Risk Card",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Exports a crisp 1080×1350 PNG card watermarked with lg-digital.ca/links — ready for X, Telegram, Instagram, or TikTok.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Live Branded Card Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                LgColors.ObsidianBg,
                                LgColors.PanelSlate,
                                LgColors.ObsidianBg
                            )
                        )
                    )
                    .border(
                        width = 1.5.dp,
                        brush = Brush.linearGradient(listOf(LgColors.Turquoise, LgColors.Gold)),
                        shape = RoundedCornerShape(18.dp)
                    )
                    .padding(16.dp)
                    .testTag("share_pnl_card_preview")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "LG DIGITAL",
                                style = MaterialTheme.typography.titleMedium,
                                color = LgColors.InkPrimary,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "QUANT COMMAND · NON-CUSTODIAL",
                                style = MaterialTheme.typography.labelSmall,
                                color = LgColors.Turquoise
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = (if (isLiveMode) LgColors.Turquoise else LgColors.Gold).copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, if (isLiveMode) LgColors.Turquoise else LgColors.Gold)
                        ) {
                            Text(
                                text = if (isLiveMode) "LIVE · $venueLabel" else "PAPER SIMULATED",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isLiveMode) LgColors.Turquoise else LgColors.GoldBright,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = LgColors.ElevatedSlate.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = windowMode.label.uppercase(Locale.US),
                                style = MaterialTheme.typography.labelSmall,
                                color = LgColors.InkSecondary
                            )
                            val pctPrefix = if (activePnlPct > 0.0) "+" else ""
                            Text(
                                text = String.format(Locale.US, "%s%.2f%%", pctPrefix, activePnlPct),
                                style = MaterialTheme.typography.displaySmall,
                                color = accent,
                                fontWeight = FontWeight.Bold
                            )
                            val netLabel = if (hideDollars) {
                                "Net P&L: •••••• (Privacy Mode)"
                            } else {
                                val sign = if (activePnlUsd > 0.0) "+" else ""
                                "Net P&L: $sign${Formatters.formatUsd(activePnlUsd)}"
                            }
                            Text(
                                text = netLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = LgColors.InkPrimary,
                                fontWeight = FontWeight.SemiBold
                            )

                            HorizontalDivider(color = LgColors.BorderHairline.copy(alpha = 0.5f))

                            val investedPct = if (totalEquityUsd > 0.0) {
                                ((holdingsValueUsd / totalEquityUsd) * 100.0).roundToInt().coerceIn(0, 100)
                            } else 0
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("EQUITY", style = MaterialTheme.typography.labelSmall, color = LgColors.InkMuted)
                                    Text(
                                        text = if (hideDollars) "••••••" else Formatters.formatUsd(totalEquityUsd),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = LgColors.GoldBright,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("CASH", style = MaterialTheme.typography.labelSmall, color = LgColors.InkMuted)
                                    Text(
                                        text = if (hideDollars) "••••••" else Formatters.formatUsd(cashUsd),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = LgColors.InkPrimary
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("DEPLOYED", style = MaterialTheme.typography.labelSmall, color = LgColors.InkMuted)
                                    Text(
                                        text = "$investedPct%",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = LgColors.Turquoise,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    if (topHoldings.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            topHoldings.take(3).forEach { slice ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = slice.symbol,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = LgColors.InkPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    val cSign = if (slice.changePct > 0.0) "+" else ""
                                    Text(
                                        text = "${slice.weightPct}% wt · ${String.format(Locale.US, "%s%.2f%%", cSign, slice.changePct)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (slice.changePct >= 0.0) LgColors.Turquoise else LgColors.Crimson
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { (slice.weightPct / 100f).coerceIn(0.05f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(999.dp)),
                                    color = LgColors.Turquoise,
                                    trackColor = LgColors.ElevatedSlate
                                )
                            }
                        }
                    }

                    // Organic Referral Footer Watermark
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = LgColors.Gold.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, LgColors.Gold.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "lg-digital.ca/links",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = LgColors.GoldBright,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Start Risk-Free in Paper Mode · Android + Web",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LgColors.InkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Customization Controls
            if (!isLiveMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ShareWindowMode.entries.forEach { mode ->
                        FilterChip(
                            selected = windowMode == mode,
                            onClick = { windowMode = mode },
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LgColors.Turquoise.copy(alpha = 0.18f),
                                selectedLabelColor = LgColors.Turquoise
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("share_pnl_mode_${mode.name.lowercase()}")
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = LgColors.ElevatedSlate.copy(alpha = 0.6f),
                border = BorderStroke(1.dp, LgColors.BorderHairline.copy(alpha = 0.6f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VisibilityOff,
                            contentDescription = "Hide dollar amounts",
                            tint = LgColors.GoldBright,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Hide Dollar Balances (% Only)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Masks USD equity & cash while keeping return % visible",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = hideDollars,
                        onCheckedChange = { hideDollars = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = LgColors.ObsidianBg,
                            checkedTrackColor = LgColors.GoldBright
                        ),
                        modifier = Modifier.testTag("share_pnl_privacy_switch")
                    )
                }
            }

            statusMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = LgColors.Turquoise
                )
            }

            Button(
                onClick = {
                    if (isSharing) return@Button
                    isSharing = true
                    statusMessage = null
                    scope.launch {
                        val result = withContext(Dispatchers.Default) {
                            PnlShareCardRenderer.shareCardImage(context, snapshot)
                        }
                        isSharing = false
                        result.onFailure { err ->
                            statusMessage = err.message ?: "Could not open share sheet on this device."
                        }
                    }
                },
                enabled = !isSharing,
                colors = ButtonDefaults.buttonColors(
                    containerColor = LgColors.GoldBright,
                    contentColor = LgColors.ObsidianBg
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("share_pnl_card_confirm_button")
            ) {
                if (isSharing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = LgColors.ObsidianBg
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Text(
                        text = "Share PnL Card to X / Telegram / Stories",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
