package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.engine.VirtualMiningMath
import com.example.domain.models.MarketplaceOptimizerRow
import com.example.ui.screens.MembershipTier
import com.example.ui.theme.LgColors
import com.example.viewmodel.MarketplaceOptimizerUi
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun MembershipTier.unlocksMarketplaceOptimizer(): Boolean =
    this == MembershipTier.PRO || this == MembershipTier.ELITE || this == MembershipTier.FOUNDER

@Composable
fun MarketplaceProfitOptimizerSection(
    membershipTier: MembershipTier,
    optimizer: MarketplaceOptimizerUi,
    onScan: () -> Unit,
    onOpenMembership: () -> Unit
) {
    val unlocked = membershipTier.unlocksMarketplaceOptimizer()
    val uriHandler = LocalUriHandler.current

    CyberFrameCard(title = "MARKET QUOTES · VIRTUAL MINING") {
        Text(
            text = "NiceHash quotes are listed alphabetically. Net profit requires matching pool revenue and costs. The rental lab below uses samples.",
            style = MaterialTheme.typography.bodyMedium,
            color = LgColors.InkSecondary
        )

        if (!unlocked) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(LgColors.ElevatedSlate.copy(alpha = 0.72f))
                    .border(1.dp, LgColors.Gold.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .padding(14.dp)
                    .testTag("marketplace_optimizer_paywall"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = LgColors.GoldBright)
                    Text(
                        "Pro / Elite / Founder unlock",
                        style = MaterialTheme.typography.titleMedium,
                        color = LgColors.GoldBright
                    )
                }
                Text(
                    text = "Starter includes free PoW quotes. Marketplace Profit Optimizer (virtual mining rankings + rent economics) is a paid Google Play membership feature inside the app — not a website tool.",
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.InkMuted
                )
                Button(
                    onClick = onOpenMembership,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("marketplace_optimizer_upgrade_button")
                ) {
                    Icon(Icons.Filled.WorkspacePremium, contentDescription = null)
                    Text("  Upgrade via Google Play")
                }
                OutlinedButton(
                    onClick = {
                        runCatching { uriHandler.openUri("https://lg-digital.ca/hashrate-lab") }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Web preview (marketing only)") }
            }
            return@CyberFrameCard
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onScan,
                enabled = !optimizer.scanning,
                modifier = Modifier
                    .weight(1f)
                    .testTag("marketplace_optimizer_scan_button")
            ) {
                Text(if (optimizer.scanning) "Scanning…" else "Scan markets")
            }
            OutlinedButton(
                onClick = {
                    runCatching { uriHandler.openUri("https://www.nicehash.com/marketplace") }
                },
                modifier = Modifier.weight(1f)
            ) { Text("Buy on NiceHash") }
        }

        optimizer.error?.let { err ->
            Text(err, color = LgColors.AmberWarn, style = MaterialTheme.typography.labelSmall)
        }
        optimizer.scan?.let { scan ->
            val stamp = remember(scan.scannedAtMs) {
                SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(scan.scannedAtMs))
            }
            Text(
                "Scanned $stamp · ${scan.sellerAlgorithmsScanned} seller / ${scan.buyerAlgorithmsScanned} buyer algos",
                style = MaterialTheme.typography.labelSmall,
                color = LgColors.InkMuted
            )
        }

        var side by remember { mutableStateOf("seller") }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("seller" to "Seller rates", "buyer" to "Buyer bids").forEach { (id, label) ->
                FilterChip(
                    selected = side == id,
                    onClick = { side = id },
                    label = { Text(label.uppercase(), style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = LgColors.Turquoise.copy(alpha = 0.25f),
                        selectedLabelColor = LgColors.Turquoise
                    ),
                    modifier = Modifier.testTag("marketplace_optimizer_tab_$id")
                )
            }
        }

        val fresh = marketQuotesFresh(optimizer.scan?.scannedAtMs ?: 0L)
        val rows = if (!fresh) emptyList() else when (side) {
            "buyer" -> optimizer.scan?.buyerTop.orEmpty()
            else -> optimizer.scan?.sellerTop.orEmpty()
        }
        if (rows.isEmpty() && !optimizer.scanning) {
            Text(
                "No recent quotes. Scan markets to refresh.",
                style = MaterialTheme.typography.labelSmall,
                color = LgColors.InkMuted
            )
        } else {
            rows.forEach { row -> OptimizerRowCard(row) }
        }

        VirtualMiningLabCard()
    }
}

@Composable
private fun OptimizerRowCard(row: MarketplaceOptimizerRow) {
    val uriHandler = LocalUriHandler.current
    val symbol = (row.ticker ?: row.algorithm).substringBefore("/").ifBlank { "BTC" }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(LgColors.ElevatedSlate.copy(alpha = 0.65f))
            .border(1.dp, LgColors.Turquoise.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NiceHashCoinLogoBadge(symbol = symbol, size = 30.dp)
                Column {
                    Text(
                        "#${row.rank} ${row.title}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = LgColors.InkPrimary
                    )
                    Text(
                        "${row.algorithm} · $symbol",
                        style = MaterialTheme.typography.labelSmall,
                        color = LgColors.InkMuted
                    )
                }
            }
        }
        if (row.side == "seller") {
            Text(
                "Paying ${"%.10f".format(row.paying ?: 0.0)} · speed ${row.speed ?: 0.0}",
                style = MaterialTheme.typography.labelSmall,
                color = LgColors.InkMuted
            )
        } else {
            Text(
                "Minimum bid ${row.minBidBtc} BTC/${row.unit}/day before fees",
                style = MaterialTheme.typography.labelSmall,
                color = LgColors.InkMuted
            )
        }
        OutlinedButton(
            onClick = {
                runCatching { uriHandler.openUri(niceHashMarketplaceUrlForAlgo(row.algorithm)) }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (row.side == "buyer") "Buy $symbol on NiceHash" else "Open $symbol market")
        }
    }
}

@Composable
private fun VirtualMiningLabCard() {
    var leftId by remember { mutableStateOf("btc") }
    var rightId by remember { mutableStateOf("kas") }
    var units by remember { mutableFloatStateOf(10f) }
    var orderId by remember { mutableStateOf("btc") }
    var priceMul by remember { mutableFloatStateOf(1f) }
    var limit by remember { mutableFloatStateOf(12f) }
    var amount by remember { mutableFloatStateOf(0.0025f) }
    var spent by remember { mutableFloatStateOf(0.002f) }
    var payout by remember { mutableFloatStateOf(0.0022f) }
    var poolFee by remember { mutableFloatStateOf(0.01f) }

    val compare = remember(leftId, rightId, units, poolFee) {
        VirtualMiningMath.compare(leftId, rightId, units.toDouble(), poolFee.toDouble())
    }
    val order = remember(orderId, priceMul, limit, amount) {
        VirtualMiningMath.projectOrder(orderId, priceMul.toDouble(), limit.toDouble(), amount.toDouble())
    }
    val pnl = remember(spent, payout, poolFee) {
        VirtualMiningMath.realizedPnl(spent.toDouble(), payout.toDouble(), poolFee.toDouble(), 0.0)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            "VIRTUAL HASHRATE RENT LAB",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = LgColors.Turquoise
        )
        Text(
            "Sample marketplace prices vs pool-revenue hints. Compare two algos, project duration from rental spend and model fees separately. No actual payouts or orders.",
            style = MaterialTheme.typography.labelSmall,
            color = LgColors.InkMuted
        )

        Text("Sample daily net at each listed speed · 3% buyer fee, 0.00001 BTC creation fee and ${"%.1f".format(poolFee * 100)}% pool fee", style = MaterialTheme.typography.labelSmall, color = LgColors.GoldBright)
        VirtualMiningMath.sampleRanking(units.toDouble(), poolFee.toDouble())
            .forEach { row ->
                val s = row.scenario
                Text(
                    "${s.ticker} · ${s.algorithm} · ${row.units.toInt()} ${s.unit} · ${"%+.8f".format(row.netBtc)} BTC/day",
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.InkSecondary
                )
            }

        Text("Compare · ${units.toInt()} units/day", style = MaterialTheme.typography.labelSmall, color = LgColors.GoldBright)
        Slider(value = units, onValueChange = { units = it }, valueRange = 1f..100f)
        ScenarioChipRow(selected = leftId, onSelect = { leftId = it }, label = "Left")
        ScenarioChipRow(selected = rightId, onSelect = { rightId = it }, label = "Right")
        Text(
            text = compare.betterTicker?.let {
                "At ${units.toInt()} units/day after modeled fees, $it nets about ${"%.8f".format(compare.netDeltaBtc)} BTC/day more on this sample."
            } ?: "Both sides land the same net on this sample.",
            style = MaterialTheme.typography.labelSmall,
            color = LgColors.InkSecondary
        )

        Text("Order economics", style = MaterialTheme.typography.labelSmall, color = LgColors.GoldBright)
        ScenarioChipRow(selected = orderId, onSelect = { orderId = it }, label = "Coin")
        Text("Price ×${"%.2f".format(priceMul)} · ${"%.8f".format(order.priceBtc)} BTC", style = MaterialTheme.typography.labelSmall, color = LgColors.InkMuted)
        Slider(value = priceMul, onValueChange = { priceMul = it }, valueRange = 0.5f..2f)
        Text("Limit ${"%.1f".format(limit)}", style = MaterialTheme.typography.labelSmall, color = LgColors.InkMuted)
        Slider(value = limit, onValueChange = { limit = it }, valueRange = 1f..50f)
        Text("Amount ${"%.5f".format(amount)} BTC", style = MaterialTheme.typography.labelSmall, color = LgColors.InkMuted)
        Slider(value = amount, onValueChange = { amount = it }, valueRange = 0.0005f..0.02f)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile("Duration", "${"%.1f".format(order.durationHours)} h", modifier = Modifier.weight(1f))
            MetricTile("Spend", "${"%.6f".format(order.projectedSpendBtc)}", modifier = Modifier.weight(1f))
            MetricTile("w/ fees", "${"%.6f".format(order.totalCostBtc)}", modifier = Modifier.weight(1f))
        }

        Text("Sample P&L after fees", style = MaterialTheme.typography.labelSmall, color = LgColors.GoldBright)
        Text("Spent ${"%.5f".format(spent)} BTC", style = MaterialTheme.typography.labelSmall, color = LgColors.InkMuted)
        Slider(value = spent, onValueChange = { spent = it }, valueRange = 0.00001f..0.02f)
        Text("Gross pool reward ${"%.5f".format(payout)} BTC", style = MaterialTheme.typography.labelSmall, color = LgColors.InkMuted)
        Slider(value = payout, onValueChange = { payout = it }, valueRange = 0f..0.03f)
        Text("Pool fee ${"%.0f".format(poolFee * 100)}%", style = MaterialTheme.typography.labelSmall, color = LgColors.InkMuted)
        Slider(value = poolFee, onValueChange = { poolFee = it }, valueRange = 0f..0.05f)
        val profitColor = if (pnl.profitBtc >= 0) LgColors.Turquoise else LgColors.Crimson
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile("Total cost", "${"%.6f".format(pnl.totalCostBtc)}", modifier = Modifier.weight(1f))
            MetricTile("Net in", "${"%.6f".format(pnl.netReceivedBtc)}", modifier = Modifier.weight(1f))
            MetricTile("Result", "${"%+.6f".format(pnl.profitBtc)}", profitColor, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ScenarioChipRow(selected: String, onSelect: (String) -> Unit, label: String) {
    Text(label, style = MaterialTheme.typography.labelSmall, color = LgColors.InkMuted)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        VirtualMiningMath.SAMPLE_SCENARIOS.forEach { s ->
            FilterChip(
                selected = selected == s.id,
                onClick = { onSelect(s.id) },
                label = { Text(s.ticker, style = MaterialTheme.typography.labelSmall) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = LgColors.Gold.copy(alpha = 0.22f),
                    selectedLabelColor = LgColors.GoldBright
                )
            )
        }
    }
}

@Composable
internal fun marketQuotesFresh(timestamp: Long): Boolean =
    androidx.compose.runtime.key(timestamp) {
        fun fresh() = com.example.domain.engine.MiningProfitMath.isFreshQuote(timestamp, System.currentTimeMillis())
        androidx.compose.runtime.produceState(initialValue = fresh()) {
            while (value) {
                kotlinx.coroutines.delay(1000L)
                value = fresh()
            }
        }.value
    }
