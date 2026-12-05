package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.engine.NiceHashCoinIcons
import com.example.domain.engine.VirtualPackageScannerMath
import com.example.domain.engine.VirtualPackageScannerMath.RankedOffer
import com.example.ui.theme.LgColors
import com.example.viewmodel.VirtualPackageScannerUi

@Composable
fun VirtualPackageScannerSection(
    state: VirtualPackageScannerUi,
    onSelectMode: (VirtualPackageScannerMath.Mode) -> Unit,
    onScan: () -> Unit
) {
    val uriHandler = LocalUriHandler.current

    CyberFrameCard(title = "VIRTUAL MINING PACKAGE SCANNER") {
        Text(
            text = "Real-time public calculator for NiceHash marketplace packages by algorithm. Toggle Hashpower Rentals vs EasyMining Packages. Educational estimates only — LG Digital never buys hashpower or lottery tickets.",
            style = MaterialTheme.typography.bodyMedium,
            color = LgColors.InkSecondary
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VirtualPackageScannerMath.Mode.entries.forEach { mode ->
                FilterChip(
                    selected = state.mode == mode,
                    onClick = { onSelectMode(mode) },
                    label = { Text(mode.label) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("virtual_pkg_mode_${mode.id}"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = LgColors.Gold.copy(alpha = 0.22f),
                        selectedLabelColor = LgColors.GoldBright,
                        containerColor = LgColors.ElevatedSlate,
                        labelColor = LgColors.InkSecondary
                    )
                )
            }
        }

        Button(
            onClick = onScan,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("virtual_pkg_scan_button")
        ) {
            Text(if (state.scanning) "Scanning ${state.mode.label}…" else "Scan ${state.mode.label}")
        }

        state.error?.let {
            Text(it, color = LgColors.AmberWarn, style = MaterialTheme.typography.labelSmall)
        }

        state.offers.forEach { offer ->
            OfferRow(offer)
        }

        Button(
            onClick = { uriHandler.openUri("https://www.nicehash.com/my/marketplace") },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Open NiceHash marketplace (manual)")
        }
    }
}

@Composable
private fun OfferRow(offer: RankedOffer) {
    val uriHandler = LocalUriHandler.current
    val symbol = NiceHashCoinIcons.displayTicker(offer.algorithm, null)
    val buyUrl = NiceHashCoinIcons.marketplaceBuyUrl(offer.algorithm)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(LgColors.ElevatedSlate.copy(alpha = 0.8f))
            .border(
                1.dp,
                if (offer.worthIt) LgColors.Turquoise.copy(alpha = 0.55f) else LgColors.Gold.copy(alpha = 0.35f),
                RoundedCornerShape(12.dp)
            )
            .padding(12.dp)
            .testTag("virtual_pkg_offer_${offer.rank}"),
        verticalArrangement = Arrangement.spacedBy(4.dp)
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
                    size = 30.dp,
                    logoUrl = NiceHashCoinIcons.iconUrl(offer.algorithm, null)
                )
                Text(
                    "#${offer.rank} ${offer.title}",
                    style = MaterialTheme.typography.titleMedium,
                    color = LgColors.GoldBright,
                    fontWeight = FontWeight.Bold
                )
            }
            StatusPill(
                if (offer.worthIt) "EDGE+" else offer.algorithm.take(12),
                if (offer.worthIt) LgColors.Turquoise else LgColors.Gold
            )
        }
        Text(offer.detail, style = MaterialTheme.typography.labelSmall, color = LgColors.InkMuted)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile("Cost BTC", "%.8f".format(offer.costBtc), modifier = Modifier.weight(1f))
            MetricTile(
                "EV / Rev",
                offer.expectedRevenueBtc?.let { "%.8f".format(it) } ?: "—",
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                "Edge %",
                offer.expectedEdgePct?.let { "%+.1f".format(it) } ?: "—",
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedButton(
            onClick = { runCatching { uriHandler.openUri(buyUrl) } },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Buy $symbol on NiceHash")
        }
        Text(offer.disclaimer, style = MaterialTheme.typography.labelSmall, color = LgColors.InkMuted)
    }
}
