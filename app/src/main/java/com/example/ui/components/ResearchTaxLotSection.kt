package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.Formatters
import com.example.domain.engine.PortfolioAnalyticsEngine
import com.example.domain.engine.TaxCostBasisMethod
import com.example.domain.engine.TaxLotEngine
import com.example.domain.models.MarketTicker
import com.example.ui.theme.LgColors
import com.example.viewmodel.VaultUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ResearchTaxLotHubContent(
    vaultState: VaultUiState,
    tickers: List<MarketTicker>
) {
    val context = LocalContext.current
    var selectedMethod by remember { mutableStateOf(TaxCostBasisMethod.FIFO) }
    val dateFmt = remember { SimpleDateFormat("MMM d, yyyy", Locale.US) }

    val livePrices = remember(tickers) {
        tickers.associate { it.symbol.uppercase(Locale.US) to it.priceUsd }
    }

    val report = remember(vaultState.tradeLog, livePrices, selectedMethod) {
        TaxLotEngine.computeTaxReport(
            tradeLog = vaultState.tradeLog,
            livePrices = livePrices,
            method = selectedMethod
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("research_tax_lot_hub"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Accounting Method Selector + Summary KPIs
        CyberFrameCard(title = "TAX-LOT & REALIZED P&L ENGINE") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TaxCostBasisMethod.entries.forEach { method ->
                    FilterChip(
                        selected = selectedMethod == method,
                        onClick = { selectedMethod = method },
                        label = {
                            Text(
                                text = method.label,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = LgColors.Gold.copy(alpha = 0.28f),
                            selectedLabelColor = LgColors.GoldBright,
                            containerColor = LgColors.ElevatedSlate,
                            labelColor = LgColors.InkSecondary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tax_method_${method.label.lowercase()}")
                    )
                }
            }

            Text(
                text = selectedMethod.description,
                style = MaterialTheme.typography.labelSmall,
                color = LgColors.InkMuted
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    label = "Net Realized",
                    value = Formatters.formatUsd(report.netRealizedPnlUsd),
                    valueColor = if (report.netRealizedPnlUsd >= 0.0) LgColors.Turquoise else LgColors.Crimson,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Short-Term",
                    value = Formatters.formatUsd(report.shortTermNetUsd),
                    valueColor = if (report.shortTermNetUsd >= 0.0) LgColors.Turquoise else LgColors.Crimson,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Long-Term",
                    value = Formatters.formatUsd(report.longTermNetUsd),
                    valueColor = if (report.longTermNetUsd >= 0.0) LgColors.CyanGlow else LgColors.Crimson,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    label = "Proceeds",
                    value = Formatters.formatUsd(report.totalProceedsUsd),
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Cost Basis",
                    value = Formatters.formatUsd(report.totalCostBasisUsd),
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Open Unrealized",
                    value = Formatters.formatUsd(report.totalUnrealizedPnlUsd),
                    valueColor = if (report.totalUnrealizedPnlUsd >= 0.0) LgColors.Turquoise else LgColors.Crimson,
                    modifier = Modifier.weight(1f)
                )
            }

            if (report.washSaleWatchCount > 0) {
                StatusPill(
                    text = "30-DAY WASH-SALE WATCH: ${report.washSaleWatchCount} LOSS LOT(S)",
                    color = LgColors.AmberWarn
                )
            }

            Button(
                onClick = {
                    val csv = TaxLotEngine.buildTaxReportCsv(report)
                    PortfolioAnalyticsEngine.launchShareText(
                        context = context,
                        subject = "LG Digital Tax-Lot Report (${report.method.label} · Form 8949 CSV)",
                        mimeType = "text/csv",
                        body = csv
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = LgColors.Turquoise,
                    contentColor = LgColors.ObsidianBg
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("export_tax_csv_button")
            ) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("  Export Tax-Ready CSV (${report.method.label} · Form 8949)", fontWeight = FontWeight.Bold)
            }
        }

        // 2. Realized Disposals Ledger
        CyberFrameCard(title = "REALIZED DISPOSALS (${report.disposals.size})") {
            if (report.disposals.isEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(vertical = 8.dp)
                ) {
                    Icon(
                        Icons.Filled.ReceiptLong,
                        contentDescription = null,
                        tint = LgColors.InkMuted,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "No sell disposals recorded yet. Buy & sell trades placed in Trade Desk automatically match into ${selectedMethod.label} tax lots here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LgColors.InkMuted
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    report.disposals.take(25).forEach { d ->
                        val gainColor = if (d.gainLossUsd >= 0.0) LgColors.Turquoise else LgColors.Crimson
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(LgColors.ElevatedSlate.copy(alpha = 0.7f))
                                .border(1.dp, LgColors.Gold.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CoinAvatar(d.symbol, size = 28.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "${d.symbol} · ${Formatters.formatQty(d.quantity)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    StatusPill(
                                        text = if (d.isLongTerm) "LONG-TERM" else "SHORT-TERM",
                                        color = if (d.isLongTerm) LgColors.CyanGlow else LgColors.Gold
                                    )
                                    if (d.washSaleWatch) {
                                        StatusPill("WASH", LgColors.AmberWarn)
                                    }
                                }
                                Text(
                                    text = "${dateFmt.format(Date(d.acquiredAtMs))} → ${dateFmt.format(Date(d.disposedAtMs))} (${d.holdingDays}d) · Basis ${Formatters.formatUsd(d.costBasisUsd)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LgColors.InkMuted
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${if (d.gainLossUsd >= 0) "+" else ""}${Formatters.formatUsd(d.gainLossUsd)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = gainColor,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Proc ${Formatters.formatUsd(d.proceedsUsd)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LgColors.InkSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Open Tax Lots
        CyberFrameCard(title = "OPEN TAX LOTS (${report.openLots.size})") {
            if (report.openLots.isEmpty()) {
                Text(
                    text = "No open cost-basis lots yet. Buy any Kraken coin in Trade Desk to track holding period & days until Long-Term capital gains eligibility.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LgColors.InkMuted
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    report.openLots.take(25).forEach { lot ->
                        val pnlColor = if (lot.unrealizedGainLossUsd >= 0.0) LgColors.Turquoise else LgColors.Crimson
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(LgColors.ElevatedSlate.copy(alpha = 0.7f))
                                .border(1.dp, LgColors.Gold.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CoinAvatar(lot.symbol, size = 28.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${lot.symbol} · ${Formatters.formatQty(lot.remainingQty)} @ ${Formatters.formatUsd(lot.unitCostUsd)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (lot.daysToLongTerm == 0) {
                                        "Acquired ${dateFmt.format(Date(lot.acquiredAtMs))} · Eligible for Long-Term rate"
                                    } else {
                                        "Acquired ${dateFmt.format(Date(lot.acquiredAtMs))} · ${lot.daysToLongTerm}d to Long-Term"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LgColors.InkMuted
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${if (lot.unrealizedGainLossUsd >= 0) "+" else ""}${Formatters.formatUsd(lot.unrealizedGainLossUsd)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = pnlColor,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Basis ${Formatters.formatUsd(lot.totalCostBasisUsd)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LgColors.InkSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
