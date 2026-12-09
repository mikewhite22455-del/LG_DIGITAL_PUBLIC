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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.engine.NiceHashProfitLabEngine
import com.example.domain.engine.VirtualPackageScannerMath
import com.example.domain.engine.VirtualPackageScannerMath.RankedOffer
import com.example.domain.models.BaseFiatCurrency
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.theme.LgColors
import com.example.ui.theme.NiceHashColors
import com.example.ui.theme.NiceHashFontFamily
import com.example.viewmodel.VirtualPackageScannerUi
import java.util.Locale

@Composable
fun VirtualPackageScannerSection(
    state: VirtualPackageScannerUi,
    onSelectMode: (VirtualPackageScannerMath.Mode) -> Unit,
    onScan: () -> Unit,
    selectedFiat: BaseFiatCurrency = BaseFiatCurrency.CAD,
    btcPriceUsd: Double = 95_000.0,
    usdToCadRate: Double = 1.38
) {
    NiceHashBrandedCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NiceHashWordmark(
                markSize = 28.dp,
                fontSize = 17.sp,
                subtitle = "TOP 10 PROFIT OPTIMIZER (${selectedFiat.code})"
            )
            StatusPill(
                text = if (state.mode == VirtualPackageScannerMath.Mode.EASYMINING_PACKAGES) "EASYMINING" else "HASHPOWER",
                color = NiceHashColors.Yellow
            )
        }

        Text(
            text = "Compare mining opportunities in ${selectedFiat.code}. Rental rankings require verified pool revenue and complete fees; EasyMining is a separate chance-based estimate.",
            fontFamily = NiceHashFontFamily,
            fontSize = 12.sp,
            color = NiceHashColors.InkSecondary
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VirtualPackageScannerMath.Mode.entries.forEach { mode ->
                FilterChip(
                    selected = state.mode == mode,
                    onClick = { onSelectMode(mode) },
                    label = {
                        Text(
                            text = mode.label,
                            fontFamily = NiceHashFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("virtual_pkg_mode_${mode.id}"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NiceHashColors.Yellow,
                        selectedLabelColor = NiceHashColors.Charcoal,
                        containerColor = NiceHashColors.CardElevated,
                        labelColor = NiceHashColors.InkWhite
                    )
                )
            }
        }

        Button(
            onClick = onScan,
            colors = ButtonDefaults.buttonColors(
                containerColor = NiceHashColors.Yellow,
                contentColor = NiceHashColors.Charcoal
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("virtual_pkg_scan_button")
        ) {
            Text(
                text = if (state.scanning) "Scanning ${state.mode.label}…" else "Scan ${state.mode.label}",
                fontFamily = NiceHashFontFamily,
                fontWeight = FontWeight.ExtraBold
            )
        }

        state.error?.let {
            Text(it, color = LgColors.AmberWarn, style = MaterialTheme.typography.labelSmall)
        }

        if (!state.scanning && state.mode == VirtualPackageScannerMath.Mode.HASHPOWER_RENTALS && state.offers.isEmpty()) {
            Text("No verified rental opportunities available. Pool revenue feed required.", color = LgColors.AmberWarn)
        }

        state.offers.forEach { offer ->
            OfferRow(
                offer = offer,
                mode = state.mode,
                selectedFiat = selectedFiat,
                btcPriceUsd = btcPriceUsd,
                usdToCadRate = usdToCadRate
            )
        }

        NiceHashBrandedLinkButton(
            text = if (state.mode == VirtualPackageScannerMath.Mode.EASYMINING_PACKAGES) {
                "Open NiceHash EasyMining"
            } else {
                "Open NiceHash Marketplace"
            },
            url = if (state.mode == VirtualPackageScannerMath.Mode.EASYMINING_PACKAGES) {
                NICEHASH_EASYMINING_URL
            } else {
                NICEHASH_MY_MARKETPLACE_URL
            },
            filled = false,
            modifier = Modifier.fillMaxWidth(),
            testTagName = "virtual_pkg_open_nicehash_button"
        )
    }
}

@Composable
private fun OfferRow(
    offer: RankedOffer,
    mode: VirtualPackageScannerMath.Mode,
    selectedFiat: BaseFiatCurrency,
    btcPriceUsd: Double,
    usdToCadRate: Double
) {
    val coinSym = NiceHashProfitLabEngine.inferCoinTickerForAlgorithm(offer.algorithm)
    val costFiat = NiceHashProfitLabEngine.btcToFiat(offer.costBtc, btcPriceUsd, selectedFiat, usdToCadRate)
    val evFiat = offer.expectedRevenueBtc?.let {
        NiceHashProfitLabEngine.btcToFiat(it, btcPriceUsd, selectedFiat, usdToCadRate)
    }
    val directUrl = if (mode == VirtualPackageScannerMath.Mode.EASYMINING_PACKAGES) {
        niceHashVirtualPackageBuyUrl(
            packageId = null,
            coinSymbol = coinSym,
            isTeam = offer.title.contains("team", ignoreCase = true) || offer.title.contains("shared", ignoreCase = true)
        )
    } else {
        niceHashMarketplaceUrlForAlgo(offer.algorithm)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(NiceHashColors.CardElevated)
            .border(
                1.dp,
                if (offer.worthIt) NiceHashColors.ProfitTeal.copy(alpha = 0.6f)
                else NiceHashColors.BorderHairline,
                RoundedCornerShape(12.dp)
            )
            .padding(12.dp)
            .testTag("virtual_pkg_offer_${offer.rank}"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NiceHashCoinLogoBadge(symbol = coinSym, size = 28.dp)
            Text(
                text = "#${offer.rank} ${offer.title}",
                fontFamily = NiceHashFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
                color = NiceHashColors.InkWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            StatusPill(
                if (offer.worthIt) "EDGE+" else offer.algorithm.take(12),
                if (offer.worthIt) NiceHashColors.ProfitTeal else NiceHashColors.Yellow
            )
        }
        Text(
            text = offer.detail,
            fontFamily = DmMonoFontFamily,
            fontSize = 10.5.sp,
            color = NiceHashColors.InkSecondary
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile(
                "Cost (${selectedFiat.code})",
                NiceHashProfitLabEngine.formatFiatAmount(costFiat, selectedFiat),
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                "EV (${selectedFiat.code})",
                evFiat?.let { NiceHashProfitLabEngine.formatFiatAmount(it, selectedFiat) } ?: "—",
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                "Edge %",
                offer.expectedEdgePct?.let { String.format(Locale.US, "%+.1f%%", it) } ?: "—",
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = NiceHashProfitLabEngine.formatBtcSub(offer.costBtc),
                fontFamily = DmMonoFontFamily,
                fontSize = 10.sp,
                color = NiceHashColors.InkMuted
            )
            NiceHashBrandedLinkButton(
                text = "View on NiceHash",
                url = directUrl,
                filled = offer.worthIt,
                compact = true,
                testTagName = "virtual_pkg_buy_${offer.rank}"
            )
        }
    }
}
