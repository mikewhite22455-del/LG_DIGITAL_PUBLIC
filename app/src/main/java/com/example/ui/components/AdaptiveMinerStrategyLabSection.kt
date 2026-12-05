package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.engine.AdaptiveMinerStrategyLab
import com.example.domain.engine.AdaptiveMinerStrategyPlan
import com.example.domain.engine.MiningDataQuality
import com.example.domain.engine.MiningOrderQuoteRequest
import com.example.domain.engine.MiningOrderQuoteService
import com.example.domain.engine.PhysicalMinerInputs
import com.example.domain.engine.RentalMinerInputs
import com.example.domain.models.BaseFiatCurrency
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.theme.NiceHashColors
import com.example.ui.theme.NiceHashFontFamily
import java.util.Locale

@Composable
fun AdaptiveMinerStrategyLabSection(
    btcPriceUsd: Double,
    selectedFiat: BaseFiatCurrency,
    usdToCadRate: Double,
    accountId: String = "local_device",
    modifier: Modifier = Modifier
) {
    val plan = remember(btcPriceUsd) {
        AdaptiveMinerStrategyLab.comparePhysicalVsRental(
            physical = PhysicalMinerInputs(
                profileId = "antminer-s21-pro",
                name = "Antminer S21 Pro (owned)",
                algorithm = "SHA256",
                hashrate = 234.0,
                hashrateUnit = "TH/s",
                powerWatts = 3510.0,
                grossRevenueUsdPerDay = 18.0,
                poolFeePercent = 2.0
            ),
            rental = RentalMinerInputs(
                label = "NiceHash SHA256 rental",
                algorithm = "SHA256",
                units = 1.0,
                unitLabel = "PH/s",
                marketPriceBtcPerUnitDay = 0.000412,
                poolRevenueBtcPerUnitDay = 0.000445,
                durationHours = 24.0,
                isEasyMining = false
            ),
            btcUsd = btcPriceUsd
        )
    }
    val quote = remember(accountId) {
        MiningOrderQuoteService.createQuote(
            MiningOrderQuoteRequest(
                accountId = accountId,
                algorithm = "SHA256",
                packageOrMarketId = "marketplace",
                spendUsd = 25.0,
                idempotencyKey = "adaptive-miner-preview-$accountId"
            )
        )
    }
    val exec = remember(quote.quoteId, accountId) {
        MiningOrderQuoteService.executeQuote(quote.quoteId, accountId)
    }
    val fx = usdToCadRate.takeIf { it in 0.8..2.5 } ?: 1.38

    fun fiat(usd: Double): String {
        val amount = if (selectedFiat == BaseFiatCurrency.CAD) usd * fx else usd
        return String.format(Locale.US, "%s%.2f", selectedFiat.code + " ", amount)
    }

    NiceHashBrandedCard(
        modifier = modifier.testTag("adaptive_miner_strategy_lab"),
        highlightBorder = true
    ) {
        Text(
            text = "ADAPTIVE MINER · STRATEGY LAB",
            fontFamily = NiceHashFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 14.sp,
            color = NiceHashColors.Yellow
        )
        Text(
            text = "Physical ASIC vs NiceHash rental — advisory rankings only. Live purchases stay disabled.",
            fontFamily = NiceHashFontFamily,
            fontSize = 12.sp,
            color = NiceHashColors.InkSecondary
        )

        plan.ranked.forEachIndexed { index, side ->
            StrategyRow(
                rank = index + 1,
                title = side.title,
                kind = side.kind.name,
                net = fiat(side.dailyNetUsd),
                edge = String.format(Locale.US, "%+.1f%%", side.edgePct),
                quality = side.provenance.quality,
                notes = side.notes
            )
        }

        Text(
            text = "Owned vs rental Δ ${fiat(plan.physicalVsRentalDeltaUsd)}/day · Recommended: ${plan.recommended?.title ?: "—"}",
            fontFamily = DmMonoFontFamily,
            fontSize = 11.sp,
            color = NiceHashColors.YellowBright
        )

        QuoteGateCard(plan = plan, quoteStatus = exec.status.name, quoteMessage = exec.message)

        NiceHashBrandedLinkButton(
            text = "Buy on NiceHash (official)",
            url = MiningOrderQuoteService.NICEHASH_MARKETPLACE_URL,
            filled = true,
            modifier = Modifier.fillMaxWidth(),
            testTagName = "adaptive_miner_official_buy_link"
        )

        Text(
            text = AdaptiveMinerStrategyPlan.DISCLAIMER,
            fontFamily = NiceHashFontFamily,
            fontSize = 10.5.sp,
            color = NiceHashColors.InkSecondary
        )
    }
}

@Composable
private fun StrategyRow(
    rank: Int,
    title: String,
    kind: String,
    net: String,
    edge: String,
    quality: MiningDataQuality,
    notes: String
) {
    val badgeColor = when (quality) {
        MiningDataQuality.ACTUAL -> NiceHashColors.YellowBright
        MiningDataQuality.ESTIMATE -> NiceHashColors.Yellow
        MiningDataQuality.STALE -> NiceHashColors.InkSecondary
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(NiceHashColors.CardElevated)
            .border(1.dp, NiceHashColors.Yellow.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "#$rank $title",
                fontFamily = NiceHashFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp,
                color = NiceHashColors.InkWhite,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = quality.name,
                fontFamily = DmMonoFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = badgeColor
            )
        }
        Text(
            text = "$kind · Net $net/d · Edge $edge",
            fontFamily = DmMonoFontFamily,
            fontSize = 11.sp,
            color = NiceHashColors.YellowBright
        )
        Text(
            text = notes,
            fontFamily = NiceHashFontFamily,
            fontSize = 11.sp,
            color = NiceHashColors.InkSecondary
        )
    }
}

@Composable
private fun QuoteGateCard(
    plan: AdaptiveMinerStrategyPlan,
    quoteStatus: String,
    quoteMessage: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(NiceHashColors.Charcoal)
            .border(1.dp, NiceHashColors.Yellow.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            .padding(10.dp)
            .testTag("adaptive_miner_quote_gate"),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "ORDER QUOTE GATE · LIVE OFF",
            fontFamily = NiceHashFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 11.sp,
            color = NiceHashColors.Yellow
        )
        Text(
            text = "Status: $quoteStatus · purchasesEnabled=${plan.livePurchasesEnabled}",
            fontFamily = DmMonoFontFamily,
            fontSize = 10.5.sp,
            color = NiceHashColors.InkWhite
        )
        Text(
            text = quoteMessage,
            fontFamily = NiceHashFontFamily,
            fontSize = 11.sp,
            color = NiceHashColors.InkSecondary
        )
    }
}
