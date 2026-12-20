package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.Formatters
import com.example.domain.models.LiveAccountSnapshot
import com.example.viewmodel.TradeUiState
import java.text.DateFormat
import java.util.Date
import java.util.Locale

private val ChangeUp = Color(0xFF3DDC97)
private val ChangeDown = Color(0xFFFF6B81)
private val ChangeFlat = Color.White

private fun liveEquityText(tradeState: TradeUiState): String {
    val snap = tradeState.liveAccountSnapshot
    return when {
        tradeState.isSyncingLiveBalance && snap?.isSynced != true -> "Loading…"
        snap == null || !snap.isSynced -> "Unavailable"
        else -> Formatters.formatUsd(snap.totalEquityUsd)
    }
}

/**
 * Legacy 2.2.3 live portfolio preview. HOME now uses PortfolioSummaryWidget for both
 * PAPER and LIVE so the dashboard layout stays consistent.
 */
@Composable
fun LivePortfolioCard(
    tradeState: TradeUiState,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snap: LiveAccountSnapshot? = tradeState.liveAccountSnapshot
    val routeBadge = tradeState.liveExecutionRoute.shortBadge
    CyberFrameCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("portfolio_summary_widget")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PartnerBrandLogo(
                    name = routeBadge,
                    size = 36.dp
                )
                Column {
                    val venueTitle = if (tradeState.liveExecutionRoute.id == "kraken_direct") "Kraken Pro" else routeBadge
                    Text(
                        text = officialBrandLettering(venueTitle, fontSize = 15.sp, customSuffix = "LIVE"),
                        maxLines = 1
                    )
                    Text("READ ONLY", color = Color.White, style = MaterialTheme.typography.labelSmall)
                }
            }
            Text("Account equity (USD)", color = Color.White, style = MaterialTheme.typography.labelMedium)
            Text(
                text = liveEquityText(tradeState),
                color = Color.White,
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.testTag("portfolio_total_value_text")
            )
            when {
                tradeState.isSyncingLiveBalance && snap?.isSynced != true -> Text(
                    "Loading verified $routeBadge balances…",
                    color = Color.White
                )
                snap == null || !snap.isSynced -> Text(
                    tradeState.liveBalanceError
                        ?: snap?.statusMessage?.ifBlank { null }
                        ?: "Connect exchange API keys to sync live balances.",
                    color = Color.White
                )
                else -> {
                    Text(
                        "Updated " + DateFormat.getTimeInstance().format(Date(snap.syncedAtMs)),
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        ChangePicture("CASH", snap.availableCashUsd, null, Modifier.weight(1f))
                        ChangePicture("SPOT ASSETS", snap.holdingsValueUsd, null, Modifier.weight(1f))
                    }
                    Text(
                        "Includes deposits and withdrawals. This is not trading profit.",
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text("$routeBadge balances", color = Color.White, fontWeight = FontWeight.SemiBold)
                    if (snap.holdings.isEmpty()) {
                        Text("No nonzero balances returned.", color = Color.White)
                    }
                    snap.holdings.forEach { holding ->
                        Text(
                            "${holding.symbol}: ${Formatters.formatQty(holding.quantity)}",
                            color = Color.White
                        )
                    }
                }
            }
            TextButton(
                onClick = onRefresh,
                modifier = Modifier.testTag("portfolio_summary_refresh_button")
            ) {
                Text("Refresh ${if (tradeState.liveExecutionRoute.id == "kraken_direct") "Kraken" else routeBadge} account", color = Color.White)
            }
        }
    }
}

@Composable
private fun ChangePicture(
    label: String,
    dollars: Double?,
    percent: Double?,
    modifier: Modifier = Modifier
) {
    val tone = when {
        dollars == null -> ChangeFlat
        dollars > 0.0 -> ChangeUp
        dollars < 0.0 -> ChangeDown
        else -> ChangeFlat
    }
    val sign = when {
        dollars == null -> "—"
        dollars > 0.0 -> "+"
        dollars < 0.0 -> "−"
        else -> "0"
    }
    val dollarsText = if (dollars == null) "Waiting" else {
        (if (sign == "0") "" else sign) + Formatters.formatUsd(kotlin.math.abs(dollars))
    }
    val percentText = if (percent == null) "" else String.format(Locale.US, "%.2f", percent) + "%"
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(tone.copy(alpha = 0.14f))
            .border(1.dp, tone.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
        Text(dollarsText, color = tone, fontWeight = FontWeight.SemiBold)
        if (percentText.isNotEmpty()) {
            Text(percentText, color = tone, style = MaterialTheme.typography.labelSmall)
        }
    }
}
