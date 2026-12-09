package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.engine.NiceHashProfitLabEngine
import com.example.domain.models.BaseFiatCurrency
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.theme.NiceHashColors
import com.example.ui.theme.NiceHashFontFamily
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Hashrate Buyer Lab — how-to, rival book rank, marketplace rules, and extra
 * interactive labs living beside the other NiceHash Adaptive Miner tools.
 */
@Composable
fun NiceHashBuyerLabSection(
    fiat: BaseFiatCurrency,
    btcPriceUsd: Double,
    usdToCadRate: Double
) {
    val coins = NiceHashProfitLabEngine.LAB_COINS
    var coinId by remember { mutableStateOf("btc") }
    val coin = coins.firstOrNull { it.id == coinId } ?: coins.first()
    var priceMul by remember { mutableFloatStateOf(1f) }
    var varianceHours by remember { mutableFloatStateOf(4f) }
    var chasePct by remember { mutableFloatStateOf(0f) }

    fun toFiat(btc: Double): Double =
        NiceHashProfitLabEngine.btcToFiat(btc, btcPriceUsd, fiat, usdToCadRate)
    fun fmtFiat(btc: Double, signed: Boolean = false): String =
        NiceHashProfitLabEngine.formatFiatAmount(toFiat(btc), fiat, signed)
    fun fmtBtc(btc: Double): String = NiceHashProfitLabEngine.formatBtcSub(btc)

    val yourPrice = coin.marketPriceBtc * priceMul.toDouble()
    val ranked = remember(coin.id, yourPrice) {
        NiceHashProfitLabEngine.sortOrderBook(
            NiceHashProfitLabEngine.buildRivalBook(coin, yourPrice)
        )
    }
    val yourRank = ranked.indexOfFirst { it.id == "you" }.let { if (it < 0) ranked.size else it + 1 }
    val winning = yourRank <= 3

    val expectedNet = (coin.poolRevenueBtc - coin.marketPriceBtc * (1.0 + NiceHashProfitLabEngine.BUYER_FEE_RATE)) *
        min(8.0, coin.availableUnits) * (varianceHours.toDouble() / 24.0)
    val samples = remember(coin.id, varianceHours) {
        NiceHashProfitLabEngine.sampleVarianceOutcomes(expectedNet, varianceHours.toDouble())
    }
    val sampleMin = samples.minOrNull() ?: 0.0
    val sampleMax = samples.maxOrNull() ?: 0.0
    val sampleSpan = max(sampleMax - sampleMin, 1e-12)

    val baseEdge = NiceHashProfitLabEngine.coinEdgePct(coin)
    val chasedPrice = coin.marketPriceBtc * (1.0 + chasePct.toDouble() / 100.0)
    val chasedEdge = if (chasedPrice > 0.0) {
        ((coin.poolRevenueBtc - chasedPrice) / chasedPrice) * 100.0
    } else {
        0.0
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.testTag("nh_buyer_lab")
    ) {
        NiceHashBrandedCard {
            Text(
                text = "BUYER LAB · HASHRATE MARKETPLACE",
                fontFamily = DmMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = NiceHashColors.Yellow
            )
            Text(
                text = "How buying works next to the rest of Adaptive Miner",
                fontFamily = NiceHashFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = NiceHashColors.InkWhite
            )
            Text(
                text = "Educational sample data — dial bids, climb the book, and learn fees. Orders still open on NiceHash.com.",
                fontFamily = NiceHashFontFamily,
                fontSize = 12.sp,
                color = NiceHashColors.InkSecondary
            )
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                coins.take(5).forEach { c ->
                    val selected = c.id == coin.id
                    FilterChip(
                        selected = selected,
                        onClick = { coinId = c.id },
                        label = {
                            Text(
                                text = c.ticker,
                                fontFamily = NiceHashFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NiceHashColors.Yellow,
                            selectedLabelColor = NiceHashColors.Charcoal,
                            containerColor = NiceHashColors.CardElevated,
                            labelColor = NiceHashColors.InkSecondary
                        ),
                        modifier = Modifier.testTag("nh_buyer_coin_${c.id}")
                    )
                }
            }
        }

        NiceHashBrandedCard {
            Text(
                text = "01 · SIX MOVES FROM WALLET TO PAYOUT",
                fontFamily = DmMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = NiceHashColors.Yellow
            )
            Text(
                text = "NiceHash connects buyers to sellers of hashrate — you bid, miners attach to your pool, rewards land where you pointed them.",
                fontFamily = NiceHashFontFamily,
                fontSize = 12.sp,
                color = NiceHashColors.InkSecondary
            )
            Spacer(Modifier.height(6.dp))
            NiceHashProfitLabEngine.BUYING_STEPS.forEachIndexed { index, (title, body) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(NiceHashColors.CardElevated.copy(alpha = 0.85f))
                        .border(1.dp, NiceHashColors.BorderHairline, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = String.format(Locale.US, "%02d", index + 1),
                        fontFamily = DmMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = NiceHashColors.Yellow
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            fontFamily = NiceHashFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = NiceHashColors.InkWhite
                        )
                        Text(
                            text = body,
                            fontFamily = NiceHashFontFamily,
                            fontSize = 11.5.sp,
                            color = NiceHashColors.InkSecondary
                        )
                    }
                }
            }
        }

        NiceHashBrandedCard {
            Text(
                text = "02 · CLOUD CONTRACTS VS MARKETPLACE BIDS",
                fontFamily = DmMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = NiceHashColors.Yellow
            )
            Text(
                text = "Classic cloud mining locks prepaid hardware. NiceHash is a short-term book you can exit when the math turns.",
                fontFamily = NiceHashFontFamily,
                fontSize = 12.sp,
                color = NiceHashColors.InkSecondary
            )
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Dimension",
                    modifier = Modifier.weight(0.9f),
                    fontFamily = DmMonoFontFamily,
                    fontSize = 10.sp,
                    color = NiceHashColors.InkMuted
                )
                Text(
                    text = "Cloud",
                    modifier = Modifier.weight(1.1f),
                    fontFamily = DmMonoFontFamily,
                    fontSize = 10.sp,
                    color = NiceHashColors.InkMuted
                )
                Text(
                    text = "NiceHash",
                    modifier = Modifier.weight(1.2f),
                    fontFamily = DmMonoFontFamily,
                    fontSize = 10.sp,
                    color = NiceHashColors.Yellow
                )
            }
            NiceHashProfitLabEngine.CLOUD_VS_NICEHASH.forEach { (label, cloud, nice) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = label,
                        modifier = Modifier.weight(0.9f),
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = NiceHashColors.InkWhite
                    )
                    Text(
                        text = cloud,
                        modifier = Modifier.weight(1.1f),
                        fontFamily = NiceHashFontFamily,
                        fontSize = 11.sp,
                        color = NiceHashColors.InkSecondary
                    )
                    Text(
                        text = nice,
                        modifier = Modifier.weight(1.2f),
                        fontFamily = NiceHashFontFamily,
                        fontSize = 11.sp,
                        color = NiceHashColors.ProfitTeal
                    )
                }
            }
        }

        NiceHashBrandedCard {
            Text(
                text = "03 · RIVAL BOOK RANK",
                fontFamily = DmMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = NiceHashColors.Yellow
            )
            Text(
                text = "Dial ${coin.ticker} bid · watch your sample rank on ${coin.algorithm}",
                fontFamily = NiceHashFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = NiceHashColors.InkWhite
            )
            Text(
                text = "Price ${fmtFiat(yourPrice)}/${coin.unit}/day · ${fmtBtc(yourPrice)}",
                fontFamily = DmMonoFontFamily,
                fontSize = 11.sp,
                color = NiceHashColors.InkSecondary
            )
            Slider(
                value = priceMul,
                onValueChange = { priceMul = it },
                valueRange = 0.85f..1.20f,
                colors = SliderDefaults.colors(
                    thumbColor = NiceHashColors.Yellow,
                    activeTrackColor = NiceHashColors.Yellow
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("nh_buyer_price_mul")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Your rank",
                        fontFamily = DmMonoFontFamily,
                        fontSize = 10.sp,
                        color = NiceHashColors.InkMuted
                    )
                    Text(
                        text = "#$yourRank of ${ranked.size}",
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp,
                        color = if (winning) NiceHashColors.ProfitTeal else NiceHashColors.Yellow,
                        modifier = Modifier.testTag("nh_buyer_rank")
                    )
                }
                Text(
                    text = if (winning) "Near top of book" else "Raise price to climb",
                    fontFamily = NiceHashFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = if (winning) NiceHashColors.ProfitTeal else NiceHashColors.InkSecondary
                )
            }
            Spacer(Modifier.height(6.dp))
            ranked.take(7).forEachIndexed { index, order ->
                val isYou = order.id == "you"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (isYou) NiceHashColors.Yellow.copy(alpha = 0.18f)
                            else NiceHashColors.CardElevated.copy(alpha = 0.7f)
                        )
                        .border(
                            1.dp,
                            if (isYou) NiceHashColors.Yellow.copy(alpha = 0.65f) else NiceHashColors.BorderHairline,
                            RoundedCornerShape(8.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "#${index + 1} · ${if (isYou) "YOU" else order.kind.uppercase(Locale.US)}",
                        fontFamily = DmMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = if (isYou) NiceHashColors.Yellow else NiceHashColors.InkWhite
                    )
                    Text(
                        text = "${fmtBtc(order.priceBtc)} · ${if (isYou) "—" else "${order.limitUnits.toInt()} ${coin.unit}"}",
                        fontFamily = DmMonoFontFamily,
                        fontSize = 11.sp,
                        color = NiceHashColors.InkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            NiceHashBrandedLinkButton(
                text = "Open ${coin.ticker} on NiceHash",
                url = niceHashMarketplaceUrlForAlgo(coin.algorithm),
                filled = true,
                compact = false,
                testTagName = "nh_buyer_open_market"
            )
        }

        NiceHashBrandedCard {
            Text(
                text = "04 · MARKETPLACE PRIORITY RULES",
                fontFamily = DmMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = NiceHashColors.Yellow
            )
            Text(
                text = "Sellers point hardware at whoever pays best. Your edge is bid vs real pool payout after difficulty and fees.",
                fontFamily = NiceHashFontFamily,
                fontSize = 12.sp,
                color = NiceHashColors.InkSecondary
            )
            Spacer(Modifier.height(6.dp))
            NiceHashProfitLabEngine.MARKETPLACE_RULES.forEach { (title, body) ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(NiceHashColors.CardElevated.copy(alpha = 0.85f))
                        .border(1.dp, NiceHashColors.BorderHairline, RoundedCornerShape(10.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = title,
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = NiceHashColors.InkWhite
                    )
                    Text(
                        text = body,
                        fontFamily = NiceHashFontFamily,
                        fontSize = 11.5.sp,
                        color = NiceHashColors.InkSecondary
                    )
                }
            }
        }

        NiceHashBrandedCard {
            Text(
                text = "05 · EXTRA LABS · VARIANCE · BID CHASE · HASH RADAR",
                fontFamily = DmMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = NiceHashColors.Yellow
            )
            Text(
                text = "Why short underfunded orders hurt, why chasing bids burns edge, and how much sample hashrate sits near ${coin.ticker}.",
                fontFamily = NiceHashFontFamily,
                fontSize = 12.sp,
                color = NiceHashColors.InkSecondary
            )

            Spacer(Modifier.height(10.dp))
            Text(
                text = "Variance lab · ${varianceHours.toInt()}h",
                fontFamily = NiceHashFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = NiceHashColors.InkWhite
            )
            Text(
                text = "Short orders swing harder. Stretch duration to smooth luck.",
                fontFamily = NiceHashFontFamily,
                fontSize = 11.sp,
                color = NiceHashColors.InkSecondary
            )
            Slider(
                value = varianceHours,
                onValueChange = { varianceHours = it },
                valueRange = 1f..72f,
                colors = SliderDefaults.colors(
                    thumbColor = NiceHashColors.Yellow,
                    activeTrackColor = NiceHashColors.Yellow
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("nh_buyer_variance_hours")
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp),
                horizontalArrangement = Arrangement.spacedBy(1.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                samples.forEach { v ->
                    val h = 10f + (((v - sampleMin) / sampleSpan) * 62f).toFloat()
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(h.dp)
                            .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                            .background(
                                if (v >= 0) NiceHashColors.ProfitTeal.copy(alpha = 0.75f)
                                else NiceHashColors.LossRed.copy(alpha = 0.75f)
                            )
                    )
                }
            }
            Text(
                text = "Sample range ${fmtBtc(sampleMin)} → ${fmtBtc(sampleMax)}",
                fontFamily = DmMonoFontFamily,
                fontSize = 11.sp,
                color = NiceHashColors.InkSecondary,
                modifier = Modifier.testTag("nh_buyer_variance_range")
            )

            Spacer(Modifier.height(12.dp))
            Text(
                text = "Bid chase meter · +${chasePct.toInt()}%",
                fontFamily = NiceHashFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = NiceHashColors.InkWhite
            )
            Text(
                text = "Raising price to keep hashrate eats your edge. Camp vs chase.",
                fontFamily = NiceHashFontFamily,
                fontSize = 11.sp,
                color = NiceHashColors.InkSecondary
            )
            Slider(
                value = chasePct,
                onValueChange = { chasePct = it },
                valueRange = 0f..25f,
                colors = SliderDefaults.colors(
                    thumbColor = NiceHashColors.Yellow,
                    activeTrackColor = NiceHashColors.Yellow
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("nh_buyer_chase_pct")
            )
            EdgeMeter(label = "Base edge", valuePct = baseEdge, danger = false)
            Spacer(Modifier.height(6.dp))
            EdgeMeter(label = "After chase", valuePct = chasedEdge, danger = chasedEdge < 3.0)
            Text(
                text = "Bid ${fmtBtc(chasedPrice)} /${coin.unit}/day · ${fmtFiat(chasedPrice)}",
                fontFamily = DmMonoFontFamily,
                fontSize = 11.sp,
                color = NiceHashColors.InkSecondary
            )

            Spacer(Modifier.height(12.dp))
            Text(
                text = "Hash radar",
                fontFamily = NiceHashFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = NiceHashColors.InkWhite
            )
            Text(
                text = "Sample available marketplace hashrate near ${coin.ticker}.",
                fontFamily = NiceHashFontFamily,
                fontSize = 11.sp,
                color = NiceHashColors.InkSecondary
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(160.dp)
                        .border(1.dp, NiceHashColors.ProfitTeal.copy(alpha = 0.25f), CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size(110.dp)
                        .border(1.dp, NiceHashColors.ProfitTeal.copy(alpha = 0.35f), CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(NiceHashColors.ProfitTeal.copy(alpha = 0.15f))
                        .border(1.dp, NiceHashColors.ProfitTeal.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = coin.availableUnits.toInt().toString(),
                            fontFamily = NiceHashFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = NiceHashColors.ProfitTeal,
                            modifier = Modifier.testTag("nh_buyer_radar_units")
                        )
                        Text(
                            text = coin.unit,
                            fontFamily = DmMonoFontFamily,
                            fontSize = 10.sp,
                            color = NiceHashColors.InkMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EdgeMeter(label: String, valuePct: Double, danger: Boolean) {
    val widthFrac = min(1f, max(0.04f, (abs(valuePct) * 3.0 / 100.0).toFloat()))
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                fontFamily = DmMonoFontFamily,
                fontSize = 10.sp,
                color = NiceHashColors.InkMuted
            )
            Text(
                text = String.format(Locale.US, "%.1f%%", valuePct),
                fontFamily = DmMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = if (danger) NiceHashColors.LossRed else NiceHashColors.ProfitTeal
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(NiceHashColors.CardElevated)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(widthFrac)
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (danger) NiceHashColors.LossRed else NiceHashColors.ProfitTeal)
            )
        }
    }
}
