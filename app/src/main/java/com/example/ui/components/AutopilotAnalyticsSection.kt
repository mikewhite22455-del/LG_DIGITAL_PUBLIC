package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.Formatters
import com.example.domain.engine.AutopilotAnalyticsEngine
import com.example.domain.models.BaseFiatCurrency
import com.example.domain.models.MarketTicker
import com.example.ui.theme.LgColors
import com.example.viewmodel.VaultUiState
import java.util.Locale

@Composable
fun AutopilotAnalyticsSection(
    vaultState: VaultUiState,
    tickers: List<MarketTicker>,
    fiat: BaseFiatCurrency,
    fx: Double,
    onInspectCoin: (String) -> Unit
) {
    val report = remember(vaultState.account.usdBalance, vaultState.tradeLog, vaultState.holdings, tickers) {
        AutopilotAnalyticsEngine.computeReport(
            tradeLog = vaultState.tradeLog,
            holdings = vaultState.holdings,
            cashUsd = vaultState.account.usdBalance,
            tickers = tickers
        )
    }

    val netPnl = report.totalRealizedPnlUsd + report.totalUnrealizedPnlUsd
    val netColor = if (netPnl >= 0.0) LgColors.Turquoise else LgColors.Crimson

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.testTag("autopilot_analytics_section")
    ) {
        // 1. Performance Overview & Equity Curve
        CyberFrameCard(title = "PAPER PORTFOLIO · ${fiat.code}") {
            Text("Recent paper fills only. Win rate includes both fees for sales with known entry costs.",
                color = LgColors.InkPrimary)
            if (report.unmatchedSales > 0) {
                Text("${report.unmatchedSales} sales excluded from win and loss statistics because entry history is incomplete.", color = LgColors.Gold)
            }
            if (report.unpriced.isNotEmpty()) {
                Text("No current quote for " + report.unpriced.joinToString() + ". Equity chart unavailable.",
                    color = LgColors.Gold)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Insights,
                        contentDescription = "Autopilot Analytics",
                        tint = LgColors.GoldBright,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "${report.totalTrades} Total · ${report.autopilotTrades} Autopilot Trades",
                        style = MaterialTheme.typography.titleSmall,
                        color = LgColors.InkPrimary
                    )
                }
                StatusPill(
                    text = if (report.closedSellTrades == 0) "PF unavailable" else if (report.profitFactor.isInfinite()) "No losses" else "PF ${"%.2f".format(Locale.US, report.profitFactor)}",
                    color = if (report.profitFactor >= 1.2) LgColors.Turquoise else LgColors.Gold
                )
            }

            if (report.equityCurve.size >= 2) {
                EquitySparklineChart(
                    curve = report.equityCurve,
                    positive = netPnl >= 0.0
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    label = "Win Rate",
                    value = if (report.closedSellTrades > 0) "${"%.1f".format(Locale.US, report.winRatePct)}%" else "—",
                    valueColor = if (report.winRatePct >= 50.0) LgColors.Turquoise else LgColors.Gold,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Realized P&L",
                    value = Formatters.formatFiat(report.totalRealizedPnlUsd, fiat, fx),
                    valueColor = if (report.totalRealizedPnlUsd >= 0) LgColors.Turquoise else LgColors.Crimson,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Unrealized",
                    value = if (report.unpriced.isEmpty()) Formatters.formatFiat(report.totalUnrealizedPnlUsd, fiat, fx) else "N/A",
                    valueColor = if (report.totalUnrealizedPnlUsd >= 0) LgColors.CyanGlow else LgColors.Crimson,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    label = "Avg Win",
                    value = Formatters.formatFiat(report.avgWinUsd, fiat, fx),
                    valueColor = LgColors.Turquoise,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Avg Loss",
                    value = Formatters.formatFiat(report.avgLossUsd, fiat, fx),
                    valueColor = LgColors.Crimson,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "W / L Sells",
                    value = "${report.winningSells}W / ${report.losingSells}L",
                    valueColor = netColor,
                    modifier = Modifier.weight(1f)
                )
            }

            if (report.closedSellTrades > 0) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile(
                        label = "Best (${report.bestTradeSymbol})",
                        value = Formatters.formatFiat(report.bestTradePnlUsd, fiat, fx),
                        valueColor = LgColors.Turquoise,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Worst (${report.worstTradeSymbol})",
                        value = Formatters.formatFiat(report.worstTradePnlUsd, fiat, fx),
                        valueColor = LgColors.Crimson,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 2. Per-Strategy Leaderboard
        CyberFrameCard(title = "STRATEGY LEADERBOARD") {
            Text("P&L groups each fill by its executing strategy. Win rates group matched sales by exit strategy.", color = LgColors.InkPrimary)
            if (report.strategyLeaderboard.isEmpty()) {
                Text(
                    text = "No completed trades yet. Run Autopilot, place a Limit/Market order, or execute a Rebalance to populate strategy attribution.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LgColors.InkSecondary
                )
            } else {
                report.strategyLeaderboard.forEachIndexed { idx, row ->
                    val pnlColor = if (row.realizedPnlUsd >= 0.0) LgColors.Turquoise else LgColors.Crimson
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(LgColors.ObsidianBg.copy(alpha = 0.86f))
                            .border(
                                width = if (idx == 0) 1.3.dp else 1.dp,
                                color = if (idx == 0) LgColors.GoldBright.copy(alpha = 0.65f) else LgColors.BorderHairline,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (idx == 0) {
                                Icon(
                                    imageVector = Icons.Filled.EmojiEvents,
                                    contentDescription = "Top Strategy",
                                    tint = LgColors.GoldBright,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "#${idx + 1} ${row.displayName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (idx == 0) LgColors.GoldBright else LgColors.InkPrimary
                                )
                                Text(
                                    text = "${row.totalTrades} fills · Win ${if (row.sellTrades > 0) "%.0f%%".format(Locale.US, row.winRatePct) else "—"} · Vol ${Formatters.formatFiat(row.totalVolumeUsd, fiat, fx)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LgColors.InkMuted
                                )
                            }
                        }
                        StatusPill(
                            text = Formatters.formatFiat(row.realizedPnlUsd, fiat, fx),
                            color = pnlColor
                        )
                    }
                }
            }
        }

        // 3. Per-Coin Attribution Leaderboard
        CyberFrameCard(title = "PER-COIN P&L LEADERBOARD") {
            if (report.coinLeaderboard.isEmpty()) {
                Text(
                    text = "Coin attribution will appear once positions are opened or closed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LgColors.InkSecondary
                )
            } else {
                report.coinLeaderboard.take(12).forEach { coin ->
                    val netC = if (coin.netPnlUsd >= 0.0) LgColors.Turquoise else LgColors.Crimson
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(LgColors.ObsidianBg.copy(alpha = 0.86f))
                            .border(1.dp, netC.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                            .clickable { onInspectCoin(coin.symbol) }
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            CoinAvatar(coin.symbol, size = 28.dp)
                            Column {
                                Text(
                                    text = "${coin.symbol} · ${coin.tradeCount} trade(s)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = LgColors.InkPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Real ${Formatters.formatFiat(coin.realizedPnlUsd, fiat, fx)} · Unreal ${if (coin.symbol in report.unpriced) "N/A" else Formatters.formatFiat(coin.unrealizedPnlUsd, fiat, fx)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LgColors.InkSecondary
                                )
                            }
                        }
                        StatusPill(
                            text = if (coin.symbol in report.unpriced) "N/A" else Formatters.formatFiat(coin.netPnlUsd, fiat, fx),
                            color = netC
                        )
                    }
                }
            }
        }
    }
}
