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
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.engine.NiceHashCoinIcons
import com.example.domain.models.MarketplaceOptimizerRow
import com.example.ui.theme.LgColors
import com.example.viewmodel.MarketplaceOptimizerUi
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

/**
 * Flagship NiceHash Labs desk — live Top 10 scanner with coin logos beside every
 * algorithm, auto-refresh, edge filters, and direct marketplace buy links.
 * Educational rankings only; orders complete on NiceHash.
 */
@Composable
fun NiceHashMarketplaceDeskSection(
    optimizer: MarketplaceOptimizerUi,
    onScanOptimizer: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    var side by remember { mutableStateOf("buyer") }
    var autoRefresh by remember { mutableStateOf(true) }
    var worthItOnly by remember { mutableStateOf(false) }
    var didInitialScan by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!didInitialScan && optimizer.scan == null && !optimizer.scanning) {
            didInitialScan = true
            onScanOptimizer()
        }
    }

    LaunchedEffect(autoRefresh) {
        while (autoRefresh) {
            delay(60_000L)
            if (autoRefresh && !optimizer.scanning) {
                onScanOptimizer()
            }
        }
    }

    CyberFrameCard(title = "NICEHASH FLAGSHIP DESK") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = R.drawable.nicehash_mark),
                contentDescription = "NiceHash",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, LgColors.Gold.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    .padding(6.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Realtime marketplace intelligence",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = LgColors.GoldBright
                )
                Text(
                    "Coin logo beside each matching algorithm · live public NiceHash APIs · one-tap buy links",
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.InkMuted
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile("API", "Public SMA + Buy", LgColors.Turquoise, Modifier.weight(1f))
            MetricTile("Orders", "On NiceHash", LgColors.GoldBright, Modifier.weight(1f))
            MetricTile("Refresh", if (autoRefresh) "60s live" else "Manual", LgColors.CyanGlow, Modifier.weight(1f))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onScanOptimizer,
                enabled = !optimizer.scanning,
                modifier = Modifier
                    .weight(1f)
                    .testTag("nicehash_desk_scan_button")
            ) {
                Text(if (optimizer.scanning) "Scanning…" else "Scan Top 10 Now")
            }
            OutlinedButton(
                onClick = {
                    runCatching { uriHandler.openUri("https://www.nicehash.com/my/marketplace") }
                },
                modifier = Modifier.weight(1f)
            ) { Text("Buy on NiceHash") }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Auto-refresh every 60s", style = MaterialTheme.typography.labelMedium, color = LgColors.InkSecondary)
            Switch(
                checked = autoRefresh,
                onCheckedChange = { autoRefresh = it },
                modifier = Modifier.testTag("nicehash_auto_refresh")
            )
        }

        optimizer.error?.let { err ->
            Text(err, color = LgColors.AmberWarn, style = MaterialTheme.typography.labelSmall)
        }
        optimizer.scan?.let { scan ->
            val stamp = remember(scan.scannedAtMs) {
                SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(scan.scannedAtMs))
            }
            Text(
                "Live $stamp · ${scan.sellerAlgorithmsScanned} seller / ${scan.buyerAlgorithmsScanned} buyer algos scanned",
                style = MaterialTheme.typography.labelSmall,
                color = LgColors.InkMuted
            )
            val buyerTop = scan.buyerTop.firstOrNull()
            if (buyerTop != null) {
                val topSym = NiceHashCoinIcons.displayTicker(buyerTop.algorithm, buyerTop.ticker)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(LgColors.Gold.copy(alpha = 0.12f))
                        .border(1.dp, LgColors.Gold.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CoinAvatar(
                        symbol = topSym,
                        size = 36.dp,
                        logoUrl = NiceHashCoinIcons.iconUrl(buyerTop.algorithm, buyerTop.ticker)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Spotlight · #$topSym ${buyerTop.title}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = LgColors.GoldBright
                        )
                        Text(
                            buyerTop.edgePct?.let { "Buyer edge ${"%+.1f".format(it)}% · score ${"%.2f".format(buyerTop.profitScore)}" }
                                ?: "Top ranked buyer market · score ${"%.2f".format(buyerTop.profitScore)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = LgColors.InkSecondary
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                uriHandler.openUri(NiceHashCoinIcons.marketplaceBuyUrl(buyerTop.algorithm))
                            }
                        }
                    ) { Text("Buy") }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("buyer" to "Buyer edge", "seller" to "Seller payout").forEach { (id, label) ->
                FilterChip(
                    selected = side == id,
                    onClick = { side = id },
                    label = { Text(label.uppercase(), style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = LgColors.Turquoise.copy(alpha = 0.25f),
                        selectedLabelColor = LgColors.Turquoise
                    ),
                    modifier = Modifier.testTag("nicehash_desk_tab_$id")
                )
            }
            FilterChip(
                selected = worthItOnly,
                onClick = { worthItOnly = !worthItOnly },
                label = { Text("WORTH IT", style = MaterialTheme.typography.labelSmall) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = LgColors.Gold.copy(alpha = 0.25f),
                    selectedLabelColor = LgColors.GoldBright
                ),
                modifier = Modifier.testTag("nicehash_worth_it_filter")
            )
        }

        val rows = when (side) {
            "buyer" -> optimizer.scan?.buyerTop.orEmpty()
            else -> optimizer.scan?.sellerTop.orEmpty()
        }.let { list ->
            if (worthItOnly && side == "buyer") list.filter { it.worthIt } else list
        }

        if (rows.isEmpty() && !optimizer.scanning) {
            Text(
                "Tap Scan Top 10 for live NiceHash public markets. Educational rankings — place buys on NiceHash.",
                style = MaterialTheme.typography.labelSmall,
                color = LgColors.InkMuted
            )
        } else {
            rows.forEach { row -> NiceHashAlgoRow(row) }
        }

        Text(
            "Built on NiceHash public developer APIs. LG Digital ranks markets and deep-links buys — we never place orders or hold funds. Interested in partnering? partners@lg-digital.ca",
            style = MaterialTheme.typography.labelSmall,
            color = LgColors.InkMuted
        )
    }
}

@Composable
fun NiceHashAlgoRow(row: MarketplaceOptimizerRow) {
    val uriHandler = LocalUriHandler.current
    val symbol = NiceHashCoinIcons.displayTicker(row.algorithm, row.ticker)
    val buyUrl = NiceHashCoinIcons.marketplaceBuyUrl(row.algorithm)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(LgColors.ElevatedSlate.copy(alpha = 0.65f))
            .border(1.dp, LgColors.Turquoise.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
            .padding(12.dp)
            .testTag("nicehash_algo_row_${row.rank}"),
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
                CoinAvatar(
                    symbol = symbol,
                    size = 32.dp,
                    logoUrl = NiceHashCoinIcons.iconUrl(row.algorithm, row.ticker)
                )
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
            Text(
                "Score ${"%.2f".format(row.profitScore)}",
                style = MaterialTheme.typography.labelMedium,
                color = LgColors.GoldBright
            )
        }
        if (row.side == "seller") {
            Text(
                "Paying ${"%.10f".format(row.paying ?: 0.0)} · speed ${row.speed ?: 0.0}",
                style = MaterialTheme.typography.labelSmall,
                color = LgColors.InkMuted
            )
        } else {
            val edge = row.edgePct
            val edgeLabel = when {
                edge == null -> "Edge n/a (need live market)"
                else -> "Edge ${"%+.1f".format(edge)}% · ${if (row.worthIt) "Worth a look" else "Thin / skip"}"
            }
            Text(
                "${row.unit ?: "—"} · $edgeLabel",
                style = MaterialTheme.typography.labelSmall,
                color = if ((edge ?: 0.0) >= 0) LgColors.Turquoise else LgColors.AmberWarn
            )
        }
        OutlinedButton(
            onClick = { runCatching { uriHandler.openUri(buyUrl) } },
            modifier = Modifier.fillMaxWidth()
        ) {
            Image(
                painter = painterResource(id = R.drawable.nicehash_mark),
                contentDescription = null,
                modifier = Modifier
                    .size(16.dp)
                    .padding(end = 6.dp)
            )
            Text(if (row.side == "buyer") "Buy $symbol hashrate on NiceHash" else "Open $symbol market on NiceHash")
        }
    }
}
