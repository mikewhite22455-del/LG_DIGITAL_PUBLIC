package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.engine.NiceHashLabCoin
import com.example.domain.engine.NiceHashProfitLabEngine
import com.example.domain.models.BaseFiatCurrency
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.theme.NiceHashColors
import com.example.ui.theme.NiceHashFontFamily
import java.util.Locale
import kotlin.math.abs

/**
 * Full Hashrate Buyer Lab calculator suite (ported from web/hashrate-lab) with
 * intuitive CAD / USD fiat currency translation, coin logos, and NiceHash branded links.
 */
@Composable
fun NiceHashCalculatorsLabSection(
    fiat: BaseFiatCurrency,
    btcPriceUsd: Double,
    usdToCadRate: Double
) {
    val fiatCode = fiat.code
    val coins = NiceHashProfitLabEngine.LAB_COINS
    val boardRows = remember { NiceHashProfitLabEngine.buildAlgoCompare(coins) }

    fun toFiat(btc: Double): Double = NiceHashProfitLabEngine.btcToFiat(btc, btcPriceUsd, fiat, usdToCadRate)
    fun toBtc(fiatAmt: Double): Double = NiceHashProfitLabEngine.fiatToBtc(fiatAmt, btcPriceUsd, fiat, usdToCadRate)
    fun fmtFiat(btc: Double, signed: Boolean = false): String =
        NiceHashProfitLabEngine.formatFiatAmount(toFiat(btc), fiat, signed)

    // Compare state
    var leftCoinId by remember { mutableStateOf("btc") }
    var rightCoinId by remember { mutableStateOf("kas") }
    var compareUnits by remember { mutableFloatStateOf(20f) }

    // Order Economics Simulator state (fiat-first budget!)
    var orderCoinId by remember { mutableStateOf("btc") }
    var orderBudgetFiat by remember { mutableFloatStateOf(250f) }
    var orderPriceMul by remember { mutableFloatStateOf(1.00f) }
    var orderSpeedLimit by remember { mutableFloatStateOf(10f) }

    // Chart coin state
    var chartCoinId by remember { mutableStateOf("btc") }

    // Net P&L Calculator state (direct CAD/USD dollar inputs!)
    var pnlSpentFiatInput by remember { mutableStateOf("150.00") }
    var pnlPayoutFiatInput by remember { mutableStateOf("162.50") }
    var pnlPoolFeePctInput by remember { mutableStateOf("1.0") }
    var pnlOtherFeeFiatInput by remember { mutableStateOf("0.50") }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 01 · PRICE VS. HASHRATE EDGE BOARD (in CAD / USD)
        NiceHashBrandedCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "01 · PRICE VS. HASHRATE EDGE BOARD",
                        fontFamily = DmMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = NiceHashColors.Yellow
                    )
                    Text(
                        text = "Market Bid vs. Pool Revenue ($fiatCode / unit / day)",
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = NiceHashColors.InkWhite
                    )
                }
            }

            boardRows.forEach { row ->
                val c = row.coin
                val edgePos = row.edgePct >= 0.0
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(NiceHashColors.CardElevated.copy(alpha = 0.85f))
                        .border(
                            1.dp,
                            if (row.worthIt) NiceHashColors.Yellow.copy(alpha = 0.5f) else NiceHashColors.BorderHairline,
                            RoundedCornerShape(12.dp)
                        )
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NiceHashCoinLogoBadge(symbol = c.ticker, size = 30.dp)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = c.ticker,
                                fontFamily = NiceHashFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.5.sp,
                                color = NiceHashColors.InkWhite
                            )
                            Text(
                                text = c.algorithm,
                                fontFamily = DmMonoFontFamily,
                                fontSize = 10.sp,
                                color = NiceHashColors.InkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "Bid ${fmtFiat(c.marketPriceBtc)}/${c.unit}/d · Pool ${fmtFiat(c.poolRevenueBtc)}",
                            fontFamily = DmMonoFontFamily,
                            fontSize = 10.5.sp,
                            color = NiceHashColors.InkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${if (edgePos) "+" else ""}${"%.1f".format(Locale.US, row.edgePct)}% edge · ${if (row.worthIt) "Worth a look" else "Thin / skip"}",
                            fontFamily = DmMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            color = if (edgePos) NiceHashColors.ProfitTeal else NiceHashColors.LossRed
                        )
                    }
                    NiceHashBrandedLinkButton(
                        text = "Buy",
                        url = niceHashMarketplaceUrlForAlgo(c.algorithm),
                        filled = row.worthIt,
                        compact = true,
                        testTagName = "nh_lab_board_buy_${c.id}"
                    )
                }
            }
        }

        // 02 · SIDE-BY-SIDE ALGORITHM COMPARE (in CAD / USD)
        val leftCoin = coins.firstOrNull { it.id == leftCoinId } ?: coins.first()
        val rightCoin = coins.firstOrNull { it.id == rightCoinId } ?: coins.last()
        val leftCalc = NiceHashProfitLabEngine.compareHashBudget(leftCoin, compareUnits.toDouble())
        val rightCalc = NiceHashProfitLabEngine.compareHashBudget(rightCoin, compareUnits.toDouble())
        val winner = when {
            leftCalc.netDayBtc > rightCalc.netDayBtc -> leftCoin
            rightCalc.netDayBtc > leftCalc.netDayBtc -> rightCoin
            else -> null
        }
        val deltaBtc = abs(leftCalc.netDayBtc - rightCalc.netDayBtc)

        NiceHashBrandedCard {
            Text(
                text = "02 · SIDE-BY-SIDE ALGORITHM COMPARE",
                fontFamily = DmMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = NiceHashColors.Yellow
            )
            Text(
                text = "Compare Net Daily Yield in $fiatCode (after 3% buyer fee)",
                fontFamily = NiceHashFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = NiceHashColors.InkWhite
            )

            Text(
                text = "Coin A",
                fontFamily = DmMonoFontFamily,
                fontSize = 10.sp,
                color = NiceHashColors.InkMuted
            )
            CoinPickerRow(coins = coins, selectedId = leftCoinId, onSelect = { leftCoinId = it }, tagPrefix = "nh_cmp_a")

            Text(
                text = "Coin B",
                fontFamily = DmMonoFontFamily,
                fontSize = 10.sp,
                color = NiceHashColors.InkMuted
            )
            CoinPickerRow(coins = coins, selectedId = rightCoinId, onSelect = { rightCoinId = it }, tagPrefix = "nh_cmp_b")

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Hashrate Budget",
                    fontFamily = NiceHashFontFamily,
                    fontSize = 12.sp,
                    color = NiceHashColors.InkSecondary
                )
                Text(
                    text = "${compareUnits.toInt()} units / day",
                    fontFamily = DmMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = NiceHashColors.Yellow
                )
            }
            Slider(
                value = compareUnits,
                onValueChange = { compareUnits = it },
                valueRange = 1f..100f,
                colors = SliderDefaults.colors(
                    thumbColor = NiceHashColors.Yellow,
                    activeTrackColor = NiceHashColors.Yellow,
                    inactiveTrackColor = NiceHashColors.BorderHairline
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompareSideTile(
                    coin = leftCoin,
                    isWinner = winner?.id == leftCoin.id,
                    costLabel = fmtFiat(leftCalc.costBtc),
                    revLabel = fmtFiat(leftCalc.revenueBtc),
                    netLabel = fmtFiat(leftCalc.netDayBtc, signed = true),
                    netPositive = leftCalc.netDayBtc >= 0.0,
                    edgePct = leftCalc.edgePct,
                    modifier = Modifier.weight(1f)
                )
                CompareSideTile(
                    coin = rightCoin,
                    isWinner = winner?.id == rightCoin.id,
                    costLabel = fmtFiat(rightCalc.costBtc),
                    revLabel = fmtFiat(rightCalc.revenueBtc),
                    netLabel = fmtFiat(rightCalc.netDayBtc, signed = true),
                    netPositive = rightCalc.netDayBtc >= 0.0,
                    edgePct = rightCalc.edgePct,
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = if (winner != null) {
                    "At ${compareUnits.toInt()} units/day after NiceHash's 3% buyer fee, ${winner.ticker} nets ${fmtFiat(deltaBtc)}/day more (${NiceHashProfitLabEngine.formatBtcSub(deltaBtc)})."
                } else {
                    "Both selections land at the same net daily result."
                },
                fontFamily = NiceHashFontFamily,
                fontSize = 12.sp,
                color = NiceHashColors.YellowBright
            )
        }

        // 03 · ORDER ECONOMICS SIMULATOR (CAD / USD Budget!)
        val orderCoin = coins.firstOrNull { it.id == orderCoinId } ?: coins.first()
        val amountBtc = toBtc(orderBudgetFiat.toDouble())
        val effectiveBidBtc = orderCoin.marketPriceBtc * orderPriceMul.toDouble()
        val eco = NiceHashProfitLabEngine.calcOrderEconomics(
            amountBtc = amountBtc,
            priceBtcPerUnitDay = effectiveBidBtc,
            limitUnits = orderSpeedLimit.toDouble()
        )
        val estRevenueBtc = if (orderCoin.marketPriceBtc > 0.0) {
            (orderCoin.poolRevenueBtc / orderCoin.marketPriceBtc) * eco.projectedSpendBtc
        } else 0.0
        val spreadBtc = estRevenueBtc - eco.totalCostBtc
        val marginPct = if (eco.totalCostBtc > 0.0) (spreadBtc / eco.totalCostBtc) * 100.0 else 0.0

        NiceHashBrandedCard {
            Text(
                text = "03 · ORDER ECONOMICS SIMULATOR ($fiatCode)",
                fontFamily = DmMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = NiceHashColors.Yellow
            )
            Text(
                text = "Simulate Budget, Bid Multiplier & 3% NiceHash Fee",
                fontFamily = NiceHashFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = NiceHashColors.InkWhite
            )

            CoinPickerRow(coins = coins, selectedId = orderCoinId, onSelect = { orderCoinId = it }, tagPrefix = "nh_ord")

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Order Budget ($fiatCode)", fontFamily = NiceHashFontFamily, fontSize = 12.sp, color = NiceHashColors.InkSecondary)
                Text(
                    "${NiceHashProfitLabEngine.formatFiatAmount(orderBudgetFiat.toDouble(), fiat)} (${NiceHashProfitLabEngine.formatBtcSub(amountBtc)})",
                    fontFamily = DmMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    color = NiceHashColors.Yellow
                )
            }
            Slider(
                value = orderBudgetFiat,
                onValueChange = { orderBudgetFiat = it },
                valueRange = 25f..2500f,
                colors = SliderDefaults.colors(thumbColor = NiceHashColors.Yellow, activeTrackColor = NiceHashColors.Yellow)
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Bid Multiplier", fontFamily = NiceHashFontFamily, fontSize = 12.sp, color = NiceHashColors.InkSecondary)
                Text(
                    "${"%.2f".format(Locale.US, orderPriceMul)}× · ${fmtFiat(effectiveBidBtc)}/${orderCoin.unit}/d",
                    fontFamily = DmMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    color = NiceHashColors.YellowBright
                )
            }
            Slider(
                value = orderPriceMul,
                onValueChange = { orderPriceMul = it },
                valueRange = 0.85f..1.20f,
                colors = SliderDefaults.colors(thumbColor = NiceHashColors.Yellow, activeTrackColor = NiceHashColors.Yellow)
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Speed Limit", fontFamily = NiceHashFontFamily, fontSize = 12.sp, color = NiceHashColors.InkSecondary)
                Text(
                    "${"%.1f".format(Locale.US, orderSpeedLimit)} ${orderCoin.unit}",
                    fontFamily = DmMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    color = NiceHashColors.InkWhite
                )
            }
            Slider(
                value = orderSpeedLimit,
                onValueChange = { orderSpeedLimit = it },
                valueRange = 1f..50f,
                colors = SliderDefaults.colors(thumbColor = NiceHashColors.Yellow, activeTrackColor = NiceHashColors.Yellow)
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    label = "Est. Duration",
                    value = if (eco.durationHours < 1.0) "${(eco.durationHours * 60).toInt()}m" else "${"%.1f".format(Locale.US, eco.durationHours)}h",
                    valueColor = NiceHashColors.InkWhite,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Total w/ 3% Fee",
                    value = fmtFiat(eco.totalCostBtc),
                    valueColor = NiceHashColors.Yellow,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Est. Spread",
                    value = fmtFiat(spreadBtc, signed = true),
                    valueColor = if (spreadBtc >= 0.0) NiceHashColors.ProfitTeal else NiceHashColors.LossRed,
                    modifier = Modifier.weight(1f)
                )
            }

            val bandColor = when {
                marginPct >= 5.0 -> NiceHashColors.ProfitTeal
                marginPct >= 0.0 -> NiceHashColors.Yellow
                else -> NiceHashColors.LossRed
            }
            Text(
                text = when {
                    marginPct >= 5.0 -> "Est. margin +${"%.1f".format(Locale.US, marginPct)}% after 3% buyer fee & create fee — strong edge, subject to pool luck."
                    marginPct >= 0.0 -> "Est. margin +${"%.1f".format(Locale.US, marginPct)}% — typical thin/break-even zone after NiceHash's 3% fee."
                    else -> "Est. margin ${"%.1f".format(Locale.US, marginPct)}% — projected loss unless bid is lowered or coin rallies."
                },
                fontFamily = DmMonoFontFamily,
                fontSize = 11.sp,
                color = bandColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(bandColor.copy(alpha = 0.12f))
                    .border(1.dp, bandColor.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                    .padding(9.dp)
            )

            NiceHashBrandedLinkButton(
                text = "Place ${orderCoin.ticker} Buy on NiceHash",
                url = niceHashMarketplaceUrlForAlgo(orderCoin.algorithm),
                filled = true,
                modifier = Modifier.fillMaxWidth(),
                testTagName = "nh_order_sim_open_nicehash"
            )
        }

        // 04 · HASHRATE-TO-EARNINGS CURVE CHART (in CAD / USD)
        val chartCoin = coins.firstOrNull { it.id == chartCoinId } ?: coins.first()
        val curve = remember(chartCoinId) { NiceHashProfitLabEngine.buildHashrateCurve(chartCoin, points = 10) }

        NiceHashBrandedCard {
            Text(
                text = "04 · HASHRATE-TO-EARNINGS CHART ($fiatCode / DAY)",
                fontFamily = DmMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = NiceHashColors.Yellow
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NiceHashCoinLogoBadge(symbol = chartCoin.ticker, size = 24.dp)
                Text(
                    text = "${chartCoin.name} (${chartCoin.algorithm}) — Earnings vs. Cost + 3%",
                    fontFamily = NiceHashFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                    color = NiceHashColors.InkWhite
                )
            }

            CoinPickerRow(coins = coins, selectedId = chartCoinId, onSelect = { chartCoinId = it }, tagPrefix = "nh_chart")

            val maxFiatY = remember(curve, fiat, btcPriceUsd, usdToCadRate) {
                curve.maxOfOrNull { maxOf(toFiat(it.earningsBtc), toFiat(it.costBtc)) }?.coerceAtLeast(1.0) ?: 1.0
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(NiceHashColors.Charcoal)
                    .border(1.dp, NiceHashColors.BorderHairline, RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxWidth().height(146.dp)) {
                    val w = size.width
                    val h = size.height
                    val pad = 12f
                    val maxX = curve.maxOfOrNull { it.hashrate }?.coerceAtLeast(1.0) ?: 1.0

                    // Horizontal subtle gridlines
                    for (g in 0..3) {
                        val gy = pad + (g / 3f) * (h - pad * 2f)
                        drawLine(
                            color = NiceHashColors.BorderHairline.copy(alpha = 0.55f),
                            start = Offset(pad, gy),
                            end = Offset(w - pad, gy),
                            strokeWidth = 1f
                        )
                    }

                    val earnPath = Path()
                    val costPath = Path()
                    curve.forEachIndexed { i, pt ->
                        val px = pad + ((pt.hashrate / maxX).toFloat()) * (w - pad * 2f)
                        val pyEarn = h - pad - ((toFiat(pt.earningsBtc) / maxFiatY).toFloat()) * (h - pad * 2f)
                        val pyCost = h - pad - ((toFiat(pt.costBtc) / maxFiatY).toFloat()) * (h - pad * 2f)
                        if (i == 0) {
                            earnPath.moveTo(px, pyEarn)
                            costPath.moveTo(px, pyCost)
                        } else {
                            earnPath.lineTo(px, pyEarn)
                            costPath.lineTo(px, pyCost)
                        }
                    }
                    drawPath(earnPath, color = NiceHashColors.ProfitTeal, style = Stroke(width = 5f, cap = StrokeCap.Round))
                    drawPath(costPath, color = NiceHashColors.Yellow, style = Stroke(width = 5f, cap = StrokeCap.Round))
                }
            }

            val topPt = curve.lastOrNull()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(NiceHashColors.ProfitTeal))
                    Text(
                        text = "Pool Rev: ${topPt?.let { fmtFiat(it.earningsBtc) } ?: "--"}",
                        fontFamily = DmMonoFontFamily,
                        fontSize = 10.5.sp,
                        color = NiceHashColors.ProfitTeal
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(NiceHashColors.Yellow))
                    Text(
                        text = "Buy+3%: ${topPt?.let { fmtFiat(it.costBtc) } ?: "--"}",
                        fontFamily = DmMonoFontFamily,
                        fontSize = 10.5.sp,
                        color = NiceHashColors.Yellow
                    )
                }
            }
        }

        // 05 · REAL NET P&L CALCULATOR (CAD / USD DOLLAR INPUTS!)
        val spentFiat = pnlSpentFiatInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
        val payoutFiat = pnlPayoutFiatInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
        val poolFeeRate = ((pnlPoolFeePctInput.toDoubleOrNull() ?: 1.0) / 100.0).coerceIn(0.0, 0.25)
        val otherFeeFiat = pnlOtherFeeFiatInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
        val pnlResult = NiceHashProfitLabEngine.calcProfit(
            orderSpentBtc = toBtc(spentFiat),
            poolPayoutBtc = toBtc(payoutFiat),
            poolFeeRate = poolFeeRate,
            otherFeesBtc = toBtc(otherFeeFiat)
        )
        val netProfitFiat = toFiat(pnlResult.profitBtc)

        NiceHashBrandedCard {
            Text(
                text = "05 · REAL NET P&L CALCULATOR ($fiatCode)",
                fontFamily = DmMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = NiceHashColors.Yellow
            )
            Text(
                text = "Enter amounts in $fiatCode — auto-applies 3% NiceHash buyer fee + order create fee + pool fee",
                fontFamily = NiceHashFontFamily,
                fontSize = 12.sp,
                color = NiceHashColors.InkSecondary
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = pnlSpentFiatInput,
                    onValueChange = { pnlSpentFiatInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Order Spent ($fiatCode)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = niceHashFieldColors(),
                    modifier = Modifier.weight(1f).testTag("nh_pnl_spent_input")
                )
                OutlinedTextField(
                    value = pnlPayoutFiatInput,
                    onValueChange = { pnlPayoutFiatInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Pool Payout ($fiatCode)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = niceHashFieldColors(),
                    modifier = Modifier.weight(1f).testTag("nh_pnl_payout_input")
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = pnlPoolFeePctInput,
                    onValueChange = { pnlPoolFeePctInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Pool Fee (%)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = niceHashFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = pnlOtherFeeFiatInput,
                    onValueChange = { pnlOtherFeeFiatInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Network/Other ($fiatCode)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = niceHashFieldColors(),
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider(color = NiceHashColors.Yellow.copy(alpha = 0.22f))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    label = "Net P&L ($fiatCode)",
                    value = NiceHashProfitLabEngine.formatFiatAmount(netProfitFiat, fiat, signed = true),
                    valueColor = if (netProfitFiat >= 0.0) NiceHashColors.ProfitTeal else NiceHashColors.LossRed,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "3% Buyer Fee",
                    value = fmtFiat(pnlResult.buyerFeeBtc),
                    valueColor = NiceHashColors.Yellow,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Total Cost",
                    value = fmtFiat(pnlResult.totalCostBtc),
                    valueColor = NiceHashColors.InkWhite,
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                text = "Net BTC equivalent: ${NiceHashProfitLabEngine.formatBtcSub(pnlResult.profitBtc)} · Create fee: ${fmtFiat(NiceHashProfitLabEngine.ORDER_CREATE_FEE_BTC)}",
                fontFamily = DmMonoFontFamily,
                fontSize = 10.5.sp,
                color = NiceHashColors.InkMuted
            )
        }
    }
}

@Composable
private fun CoinPickerRow(
    coins: List<NiceHashLabCoin>,
    selectedId: String,
    onSelect: (String) -> Unit,
    tagPrefix: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        coins.forEach { coin ->
            val selected = coin.id == selectedId
            FilterChip(
                selected = selected,
                onClick = { onSelect(coin.id) },
                leadingIcon = { NiceHashCoinLogoBadge(symbol = coin.ticker, size = 18.dp) },
                label = {
                    Text(
                        text = coin.ticker,
                        fontFamily = NiceHashFontFamily,
                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        fontSize = 11.5.sp
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = NiceHashColors.Yellow,
                    selectedLabelColor = NiceHashColors.Charcoal,
                    containerColor = NiceHashColors.CardElevated,
                    labelColor = NiceHashColors.InkWhite
                ),
                modifier = Modifier.testTag("${tagPrefix}_${coin.id}")
            )
        }
    }
}

@Composable
private fun CompareSideTile(
    coin: NiceHashLabCoin,
    isWinner: Boolean,
    costLabel: String,
    revLabel: String,
    netLabel: String,
    netPositive: Boolean,
    edgePct: Double,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(NiceHashColors.CardElevated)
            .border(
                width = if (isWinner) 1.4.dp else 1.dp,
                color = if (isWinner) NiceHashColors.Yellow else NiceHashColors.BorderHairline,
                shape = RoundedCornerShape(12.dp)
            )
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NiceHashCoinLogoBadge(symbol = coin.ticker, size = 22.dp)
            Text(
                text = coin.ticker,
                fontFamily = NiceHashFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp,
                color = NiceHashColors.InkWhite
            )
            if (isWinner) {
                Text(
                    text = "BEST",
                    fontFamily = DmMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    color = NiceHashColors.Charcoal,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(NiceHashColors.Yellow)
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }
        Text("Cost +3%: $costLabel", fontFamily = DmMonoFontFamily, fontSize = 10.sp, color = NiceHashColors.InkMuted)
        Text("Pool Rev: $revLabel", fontFamily = DmMonoFontFamily, fontSize = 10.sp, color = NiceHashColors.InkSecondary)
        Text(
            text = "Net: $netLabel",
            fontFamily = DmMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.5.sp,
            color = if (netPositive) NiceHashColors.ProfitTeal else NiceHashColors.LossRed
        )
        Text(
            text = "Edge ${if (edgePct >= 0) "+" else ""}${"%.1f".format(Locale.US, edgePct)}%",
            fontFamily = DmMonoFontFamily,
            fontSize = 10.sp,
            color = NiceHashColors.YellowBright
        )
    }
}

@Composable
private fun niceHashFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = NiceHashColors.Yellow,
    unfocusedBorderColor = NiceHashColors.BorderHairline,
    focusedLabelColor = NiceHashColors.Yellow,
    unfocusedLabelColor = NiceHashColors.InkMuted,
    focusedTextColor = NiceHashColors.InkWhite,
    unfocusedTextColor = NiceHashColors.InkWhite,
    cursorColor = NiceHashColors.Yellow
)
