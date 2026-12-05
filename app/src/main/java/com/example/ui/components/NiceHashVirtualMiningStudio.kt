package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.TrackedVirtualMiningSession
import com.example.data.remote.NiceHashVirtualPackage
import com.example.domain.engine.NiceHashProfitLabEngine
import com.example.domain.models.BaseFiatCurrency
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.theme.NiceHashColors
import com.example.ui.theme.NiceHashFontFamily
import com.example.viewmodel.NiceHashArbitrageUiState
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

private enum class VirtualStudioStyle(val label: String, val tagline: String) {
    EASYMINING("Catch-the-Block", "EasyMining Solo & Team"),
    RENTAL("Steady Hashpower", "Marketplace Pool Rental")
}

private enum class PackageFilter(val label: String) {
    ALL("All"),
    SOLO("Solo"),
    TEAM("Team"),
    UNDER_50("Under $50"),
    BEST_ODDS("Best Odds")
}

private data class OddsSimResult(
    val runs: Int,
    val hits: Int,
    val totalSpendFiat: Double,
    val totalWinFiat: Double
) {
    val netFiat: Double get() = totalWinFiat - totalSpendFiat
}

private data class StudioCoinMeta(
    val symbol: String,
    val name: String,
    val algorithm: String,
    val defaultBlockRewardUsd: Double
)

private val STUDIO_COINS = listOf(
    StudioCoinMeta("BTC", "Bitcoin", "SHA256ASICBOOST", 295_000.0),
    StudioCoinMeta("DOGE", "Dogecoin", "SCRYPT", 1_850.0),
    StudioCoinMeta("LTC", "Litecoin", "SCRYPT", 550.0),
    StudioCoinMeta("KAS", "Kaspa", "KHEAVYHASH", 14.0),
    StudioCoinMeta("ZEC", "Zcash", "EQUIHASH", 72.0),
    StudioCoinMeta("RVN", "Ravencoin", "KAWPOW", 48.0),
    StudioCoinMeta("XMR", "Monero", "RANDOMX", 110.0)
)

/**
 * Interactive, beginner-friendly Virtual Mining Studio in CAD/USD:
 * 1. Pick Coin (with real coin logos) -> 2. Pick Style (EasyMining vs Steady Rental) ->
 * 3. Slide Budget & Duration -> Preview Visual Odds/Spread + 100x Odds Simulator ->
 * 4. One-tap Direct Buy on NiceHash + Launch Live Countdown & Payout Line Chart.
 */
@Composable
fun NiceHashVirtualMiningStudio(
    state: NiceHashArbitrageUiState,
    selectedFiat: BaseFiatCurrency,
    btcPriceUsd: Double,
    usdToCadRate: Double,
    onLaunchAndTrack: (TrackedVirtualMiningSession) -> Unit,
    onRefreshLive: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uriHandler = LocalUriHandler.current
    val fx = if (selectedFiat == BaseFiatCurrency.CAD) usdToCadRate else 1.0

    var selectedCoin by remember { mutableStateOf(STUDIO_COINS.first()) }
    var studioStyle by remember { mutableStateOf(VirtualStudioStyle.EASYMINING) }
    var budgetFiat by remember { mutableFloatStateOf(50f) }
    var durationHours by remember { mutableIntStateOf(4) }
    var simResult by remember { mutableStateOf<OddsSimResult?>(null) }
    var activeFilter by remember { mutableStateOf(PackageFilter.ALL) }

    val matchingPackage = remember(state.virtualPackages, selectedCoin, budgetFiat, fx) {
        val coinPkgs = state.virtualPackages.filter {
            it.coinSymbol.equals(selectedCoin.symbol, ignoreCase = true)
        }
        val budgetUsd = budgetFiat.toDouble() / fx.coerceAtLeast(0.5)
        coinPkgs.minByOrNull { kotlin.math.abs(it.priceUsd - budgetUsd) }
    }

    val labCoin = remember(selectedCoin) {
        NiceHashProfitLabEngine.LAB_COINS.firstOrNull {
            it.ticker.equals(selectedCoin.symbol, ignoreCase = true)
        } ?: NiceHashProfitLabEngine.LAB_COINS.first()
    }

    val liveBuyerRow = remember(state.buyerOptimizerTop10, selectedCoin) {
        state.buyerOptimizerTop10.firstOrNull {
            it.ticker.equals(selectedCoin.symbol, ignoreCase = true)
        }
    }

    // Derived EasyMining economics
    val effectiveCostFiat = if (studioStyle == VirtualStudioStyle.EASYMINING && matchingPackage != null) {
        matchingPackage.priceUsd * fx
    } else {
        budgetFiat.toDouble()
    }
    val effectiveCostUsd = effectiveCostFiat / fx.coerceAtLeast(0.5)
    val effectiveCostBtc = if (btcPriceUsd > 0.0) effectiveCostUsd / btcPriceUsd else 0.0

    val blockJackpotUsd = matchingPackage?.estimatedRewardUsd?.takeIf { it > 0.0 }
        ?: selectedCoin.defaultBlockRewardUsd
    val blockJackpotFiat = blockJackpotUsd * fx

    val winProbPct = matchingPackage?.winProbabilityPct?.takeIf { it > 0.0 }
        ?: ((effectiveCostUsd * 0.90 / blockJackpotUsd.coerceAtLeast(1.0)) * 100.0).coerceIn(0.005, 85.0)
    val oddsDenominator = if (winProbPct > 0.0) max(1, (100.0 / winProbPct).roundToInt()) else 0
    val oddsText = matchingPackage?.oddsLabel?.takeIf { it.isNotBlank() }
        ?: if (oddsDenominator > 0) "1 in $oddsDenominator" else "Live"

    // Derived Steady Hashpower Rental economics
    val edgePct = liveBuyerRow?.edgePct ?: NiceHashProfitLabEngine.coinEdgePct(labCoin)
    val buyerFeeFiat = budgetFiat.toDouble() * NiceHashProfitLabEngine.BUYER_FEE_RATE
    val totalRentalCostFiat = budgetFiat.toDouble() + buyerFeeFiat
    val estRentalPayoutFiat = budgetFiat.toDouble() * (1.0 + edgePct / 100.0)
    val estRentalNetFiat = estRentalPayoutFiat - totalRentalCostFiat
    val rentalVerdict = when {
        estRentalNetFiat > 0.0 -> "Positive Edge"
        estRentalNetFiat > -totalRentalCostFiat * 0.04 -> "Near Break-Even"
        else -> "Overpaying — Wait"
    }

    val directBuyUrl = if (studioStyle == VirtualStudioStyle.EASYMINING) {
        niceHashVirtualPackageBuyUrl(
            packageId = matchingPackage?.id,
            coinSymbol = selectedCoin.symbol,
            isTeam = matchingPackage?.isTeamPackage == true,
            explicitUrl = matchingPackage?.buyUrl
        )
    } else {
        niceHashMarketplaceUrlForAlgo(selectedCoin.algorithm)
    }

    val filteredPackages = remember(state.virtualPackages, activeFilter, fx) {
        val base = when (activeFilter) {
            PackageFilter.ALL -> state.virtualPackages
            PackageFilter.SOLO -> state.virtualPackages.filter { !it.isTeamPackage }
            PackageFilter.TEAM -> state.virtualPackages.filter { it.isTeamPackage }
            PackageFilter.UNDER_50 -> state.virtualPackages.filter { (it.priceUsd * fx) <= 50.0 }
            PackageFilter.BEST_ODDS -> state.virtualPackages.sortedByDescending { it.winProbabilityPct }
        }
        base.take(12)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("nicehash_virtual_mining_studio"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // GUIDED 3-STEP INTERACTIVE STUDIO CARD
        NiceHashBrandedCard(highlightBorder = true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "VIRTUAL MINING STUDIO",
                        fontFamily = DmMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = NiceHashColors.Yellow
                    )
                    Text(
                        text = "Build, preview & track in ${selectedFiat.code}",
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        color = NiceHashColors.InkWhite
                    )
                }
                OutlinedButton(
                    onClick = onRefreshLive,
                    border = BorderStroke(1.dp, NiceHashColors.Yellow.copy(alpha = 0.6f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .testTag("studio_refresh_live_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh live packages",
                        tint = NiceHashColors.Yellow,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Live Sync",
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        color = NiceHashColors.Yellow
                    )
                }
            }

            // STEP 1: COIN PICKER
            StepHeaderLabel(step = "STEP 1", title = "Choose coin to mine virtually")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                STUDIO_COINS.forEach { coin ->
                    val isSel = coin.symbol == selectedCoin.symbol
                    Column(
                        modifier = Modifier
                            .width(74.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (isSel) NiceHashColors.Yellow.copy(alpha = 0.18f)
                                else NiceHashColors.CardElevated
                            )
                            .border(
                                width = if (isSel) 1.6.dp else 1.dp,
                                color = if (isSel) NiceHashColors.Yellow else NiceHashColors.BorderHairline,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                selectedCoin = coin
                                simResult = null
                            }
                            .padding(vertical = 10.dp, horizontal = 6.dp)
                            .testTag("studio_coin_${coin.symbol.lowercase(Locale.US)}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        NiceHashCoinLogoBadge(symbol = coin.symbol, size = 30.dp)
                        Text(
                            text = coin.symbol,
                            fontFamily = NiceHashFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp,
                            color = if (isSel) NiceHashColors.Yellow else NiceHashColors.InkWhite
                        )
                        Text(
                            text = coin.name,
                            fontFamily = NiceHashFontFamily,
                            fontSize = 9.5.sp,
                            color = NiceHashColors.InkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // STEP 2: STYLE PICKER
            StepHeaderLabel(step = "STEP 2", title = "Pick your mining style")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VirtualStudioStyle.entries.forEach { style ->
                    val isSel = studioStyle == style
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (isSel) NiceHashColors.Yellow.copy(alpha = 0.16f)
                                else NiceHashColors.CardElevated
                            )
                            .border(
                                width = if (isSel) 1.5.dp else 1.dp,
                                color = if (isSel) NiceHashColors.Yellow else NiceHashColors.BorderHairline,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                studioStyle = style
                                simResult = null
                            }
                            .padding(11.dp)
                            .testTag("studio_style_${style.name.lowercase(Locale.US)}"),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (style == VirtualStudioStyle.EASYMINING) Icons.Filled.Casino else Icons.Filled.Bolt,
                                contentDescription = style.label,
                                tint = if (isSel) NiceHashColors.Yellow else NiceHashColors.InkSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = style.label,
                                fontFamily = NiceHashFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.5.sp,
                                color = if (isSel) NiceHashColors.Yellow else NiceHashColors.InkWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = style.tagline,
                            fontFamily = NiceHashFontFamily,
                            fontSize = 10.5.sp,
                            color = NiceHashColors.InkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // STEP 3: INTERACTIVE BUDGET & DURATION
            StepHeaderLabel(
                step = "STEP 3",
                title = "Target budget (${NiceHashProfitLabEngine.formatFiatAmount(budgetFiat.toDouble(), selectedFiat)}) & duration (${durationHours}h)"
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(25f, 50f, 100f, 250f, 500f).forEach { preset ->
                    val isSel = kotlin.math.abs(budgetFiat - preset) < 1f
                    FilterChip(
                        selected = isSel,
                        onClick = {
                            budgetFiat = preset
                            simResult = null
                        },
                        label = {
                            Text(
                                text = NiceHashProfitLabEngine.formatFiatAmount(preset.toDouble(), selectedFiat),
                                fontFamily = DmMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NiceHashColors.Yellow,
                            selectedLabelColor = NiceHashColors.Charcoal,
                            containerColor = NiceHashColors.CardElevated,
                            labelColor = NiceHashColors.InkWhite
                        ),
                        modifier = Modifier.testTag("studio_budget_${preset.toInt()}")
                    )
                }
            }
            Slider(
                value = budgetFiat,
                onValueChange = {
                    budgetFiat = (it / 5f).roundToInt() * 5f
                    simResult = null
                },
                valueRange = 10f..1000f,
                colors = SliderDefaults.colors(
                    thumbColor = NiceHashColors.Yellow,
                    activeTrackColor = NiceHashColors.Yellow,
                    inactiveTrackColor = NiceHashColors.BorderHairline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("studio_budget_slider")
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(1, 2, 4, 6, 12, 24).forEach { hrs ->
                    val isSel = durationHours == hrs
                    FilterChip(
                        selected = isSel,
                        onClick = { durationHours = hrs },
                        label = {
                            Text(
                                text = "${hrs}h",
                                fontFamily = DmMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NiceHashColors.Yellow.copy(alpha = 0.24f),
                            selectedLabelColor = NiceHashColors.Yellow,
                            containerColor = NiceHashColors.CardElevated,
                            labelColor = NiceHashColors.InkSecondary
                        ),
                        modifier = Modifier.testTag("studio_duration_${hrs}h")
                    )
                }
            }

            // LIVE VISUAL GAUGE & PREVIEW PANEL
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(NiceHashColors.Charcoal)
                    .border(1.dp, NiceHashColors.Yellow.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (studioStyle == VirtualStudioStyle.EASYMINING) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OddsArcGauge(
                            winProbPct = winProbPct,
                            oddsLabel = oddsText,
                            modifier = Modifier.size(92.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = matchingPackage?.name ?: "${selectedCoin.symbol} EasyMining Plan",
                                fontFamily = NiceHashFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                                color = NiceHashColors.InkWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Jackpot: ${NiceHashProfitLabEngine.formatFiatAmount(blockJackpotFiat, selectedFiat)} (${selectedCoin.symbol} block)",
                                fontFamily = DmMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = NiceHashColors.YellowBright
                            )
                            Text(
                                text = "Cost: ${NiceHashProfitLabEngine.formatFiatAmount(effectiveCostFiat, selectedFiat)} (${NiceHashProfitLabEngine.formatBtcSub(effectiveCostBtc)}) · Win chance ${"%.3f".format(Locale.US, winProbPct)}%",
                                fontFamily = DmMonoFontFamily,
                                fontSize = 10.5.sp,
                                color = NiceHashColors.InkSecondary
                            )
                        }
                    }

                    // Interactive 100x Odds Simulator for beginners
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Test real variance before buying:",
                            fontFamily = NiceHashFontFamily,
                            fontSize = 11.5.sp,
                            color = NiceHashColors.InkSecondary
                        )
                        OutlinedButton(
                            onClick = {
                                val runs = 100
                                val p = (winProbPct / 100.0).coerceIn(0.00001, 0.99)
                                var hits = 0
                                repeat(runs) {
                                    if (Random.nextDouble() < p) hits++
                                }
                                simResult = OddsSimResult(
                                    runs = runs,
                                    hits = hits,
                                    totalSpendFiat = effectiveCostFiat * runs,
                                    totalWinFiat = hits * blockJackpotFiat
                                )
                            },
                            border = BorderStroke(1.dp, NiceHashColors.ProfitTeal.copy(alpha = 0.75f)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .testTag("studio_simulate_odds_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Casino,
                                contentDescription = "Simulate 100 runs",
                                tint = NiceHashColors.ProfitTeal,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Simulate 100× Odds",
                                fontFamily = NiceHashFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                color = NiceHashColors.ProfitTeal
                            )
                        }
                    }

                    simResult?.let { sim ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(NiceHashColors.CardElevated)
                                .border(1.dp, NiceHashColors.ProfitTeal.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "EDUCATIONAL ODDS PREVIEW (100 SIMULATED PACKAGES — NOT REAL PAYOUT)",
                                fontFamily = DmMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                color = NiceHashColors.ProfitTeal
                            )
                            Text(
                                text = "Blocks Caught: ${sim.hits}/100 · Spend ${NiceHashProfitLabEngine.formatFiatAmount(sim.totalSpendFiat, selectedFiat)} · Sim Payout ${NiceHashProfitLabEngine.formatFiatAmount(sim.totalWinFiat, selectedFiat)} · Net ${NiceHashProfitLabEngine.formatFiatAmount(sim.netFiat, selectedFiat, signed = true)}",
                                fontFamily = DmMonoFontFamily,
                                fontSize = 11.sp,
                                color = if (sim.netFiat >= 0.0) NiceHashColors.ProfitTeal else NiceHashColors.InkWhite
                            )
                        }
                    }
                } else {
                    // STEADY HASHPOWER RENTAL VISUAL SPREAD METER
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${selectedCoin.symbol} · ${selectedCoin.algorithm}",
                            fontFamily = NiceHashFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            color = NiceHashColors.InkWhite
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (estRentalNetFiat >= 0.0) NiceHashColors.ProfitTeal.copy(alpha = 0.18f)
                                    else NiceHashColors.Yellow.copy(alpha = 0.18f)
                                )
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = rentalVerdict,
                                fontFamily = DmMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                color = if (estRentalNetFiat >= 0.0) NiceHashColors.ProfitTeal else NiceHashColors.Yellow
                            )
                        }
                    }

                    RentalSpreadVisualBar(
                        costFiat = totalRentalCostFiat,
                        payoutFiat = estRentalPayoutFiat,
                        fiat = selectedFiat
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Cost + 3% Fee: ${NiceHashProfitLabEngine.formatFiatAmount(totalRentalCostFiat, selectedFiat)}",
                            fontFamily = DmMonoFontFamily,
                            fontSize = 11.sp,
                            color = NiceHashColors.InkSecondary
                        )
                        Text(
                            text = "Est. Net: ${NiceHashProfitLabEngine.formatFiatAmount(estRentalNetFiat, selectedFiat, signed = true)}",
                            fontFamily = DmMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            color = if (estRentalNetFiat >= 0.0) NiceHashColors.ProfitTeal else NiceHashColors.LossRed
                        )
                    }
                }
            }

            // PRIMARY LAUNCH ACTIONS: BUY DIRECTLY ON NICEHASH + START LIVE DASHBOARD TRACKER
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NiceHashBrandedLinkButton(
                    text = "Buy ${selectedCoin.symbol} on NiceHash",
                    url = directBuyUrl,
                    filled = true,
                    modifier = Modifier.weight(1f),
                    testTagName = "studio_buy_nicehash_button"
                )
                Button(
                    onClick = {
                        runCatching { uriHandler.openUri(directBuyUrl) }
                        val durationMins = if (studioStyle == VirtualStudioStyle.EASYMINING && matchingPackage != null) {
                            matchingPackage.durationMinutes
                        } else {
                            durationHours * 60
                        }
                        val session = TrackedVirtualMiningSession(
                            name = if (studioStyle == VirtualStudioStyle.EASYMINING) {
                                matchingPackage?.name ?: "${selectedCoin.symbol} EasyMining Package"
                            } else {
                                "${selectedCoin.symbol} ${selectedCoin.algorithm} Rental"
                            },
                            coinSymbol = selectedCoin.symbol,
                            algorithm = matchingPackage?.algorithm ?: selectedCoin.algorithm,
                            sessionType = when {
                                studioStyle == VirtualStudioStyle.RENTAL -> "HASHPOWER_ORDER"
                                matchingPackage?.isTeamPackage == true -> "EASYMINING_TEAM"
                                else -> "EASYMINING_SOLO"
                            },
                            buyUrl = directBuyUrl,
                            costUsd = effectiveCostUsd,
                            costBtc = effectiveCostBtc,
                            durationMinutes = durationMins.coerceAtLeast(15),
                            estimatedReturnUsd = if (studioStyle == VirtualStudioStyle.RENTAL) {
                                estRentalPayoutFiat / fx.coerceAtLeast(0.5)
                            } else {
                                matchingPackage?.expectedValueUsd?.takeIf { it > 0.0 } ?: (effectiveCostUsd * 0.92)
                            }
                        )
                        onLaunchAndTrack(session)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NiceHashColors.ProfitTeal,
                        contentColor = NiceHashColors.Charcoal
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("studio_buy_and_watch_live_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoGraph,
                        contentDescription = "Buy and watch live chart",
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "Watch Live",
                        fontFamily = NiceHashFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.5.sp
                    )
                }
            }
        }

        // INTERACTIVE LIVE EASYMINING PACKAGES EXPLORER
        NiceHashBrandedCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "LIVE EASYMINING PACKAGES (${state.virtualPackages.size})",
                        fontFamily = DmMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = NiceHashColors.Yellow
                    )
                    Text(
                        text = "Tap any package to buy directly on NiceHash or watch live payout progress.",
                        fontFamily = NiceHashFontFamily,
                        fontSize = 11.5.sp,
                        color = NiceHashColors.InkSecondary
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PackageFilter.entries.forEach { filter ->
                    val isSel = activeFilter == filter
                    FilterChip(
                        selected = isSel,
                        onClick = { activeFilter = filter },
                        label = {
                            Text(
                                text = filter.label,
                                fontFamily = NiceHashFontFamily,
                                fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.SemiBold,
                                fontSize = 11.sp
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NiceHashColors.Yellow,
                            selectedLabelColor = NiceHashColors.Charcoal,
                            containerColor = NiceHashColors.CardElevated,
                            labelColor = NiceHashColors.InkWhite
                        ),
                        modifier = Modifier.testTag("studio_pkg_filter_${filter.name.lowercase(Locale.US)}")
                    )
                }
            }

            if (filteredPackages.isEmpty()) {
                Text(
                    text = if (state.isLoading) "Loading live EasyMining packages from NiceHash..."
                    else "No packages match this filter right now. Tap Live Sync or choose All.",
                    fontFamily = NiceHashFontFamily,
                    fontSize = 12.sp,
                    color = NiceHashColors.InkMuted
                )
            } else {
                filteredPackages.forEach { pkg ->
                    StudioPackageCard(
                        pkg = pkg,
                        selectedFiat = selectedFiat,
                        fx = fx,
                        onBuyAndWatch = { buyUrl ->
                            runCatching { uriHandler.openUri(buyUrl) }
                            onLaunchAndTrack(
                                TrackedVirtualMiningSession(
                                    name = pkg.name,
                                    coinSymbol = pkg.coinSymbol,
                                    algorithm = pkg.algorithm,
                                    sessionType = if (pkg.isTeamPackage) "EASYMINING_TEAM" else "EASYMINING_SOLO",
                                    buyUrl = buyUrl,
                                    costUsd = pkg.priceUsd,
                                    costBtc = pkg.priceBtc,
                                    durationMinutes = pkg.durationMinutes.coerceAtLeast(15),
                                    estimatedReturnUsd = pkg.expectedValueUsd
                                )
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun StepHeaderLabel(step: String, title: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(NiceHashColors.Yellow.copy(alpha = 0.2f))
                .padding(horizontal = 7.dp, vertical = 2.dp)
        ) {
            Text(
                text = step,
                fontFamily = DmMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.5.sp,
                color = NiceHashColors.Yellow
            )
        }
        Text(
            text = title,
            fontFamily = NiceHashFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.5.sp,
            color = NiceHashColors.InkWhite
        )
    }
}

@Composable
private fun OddsArcGauge(
    winProbPct: Double,
    oddsLabel: String,
    modifier: Modifier = Modifier
) {
    val sweepFraction = (kotlin.math.ln(1.0 + winProbPct * 4.0) / kotlin.math.ln(1.0 + 400.0))
        .toFloat()
        .coerceIn(0.08f, 1f)
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val strokePx = 9.dp.toPx()
            val inset = strokePx / 2f + 2.dp.toPx()
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            drawArc(
                color = Color(0xFF2B2F36),
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                color = NiceHashColors.Yellow,
                startAngle = 140f,
                sweepAngle = 260f * sweepFraction,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = oddsLabel,
                fontFamily = DmMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = NiceHashColors.Yellow,
                maxLines = 1
            )
            Text(
                text = "ODDS",
                fontFamily = DmMonoFontFamily,
                fontSize = 8.5.sp,
                color = NiceHashColors.InkMuted
            )
        }
    }
}

@Composable
private fun RentalSpreadVisualBar(
    costFiat: Double,
    payoutFiat: Double,
    fiat: BaseFiatCurrency
) {
    val maxVal = max(costFiat, payoutFiat).coerceAtLeast(1.0)
    val costRatio = (costFiat / maxVal).toFloat().coerceIn(0.05f, 1f)
    val payoutRatio = (payoutFiat / maxVal).toFloat().coerceIn(0.05f, 1f)
    val isPositive = payoutFiat >= costFiat

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
        ) {
            val barH = 12.dp.toPx()
            drawRoundRect(
                color = Color(0xFF2B2F36),
                topLeft = Offset(0f, 0f),
                size = Size(size.width, barH),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
            drawRoundRect(
                color = NiceHashColors.Yellow,
                topLeft = Offset(0f, 0f),
                size = Size(size.width * costRatio, barH),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
            val secondY = barH + 8.dp.toPx()
            drawRoundRect(
                color = Color(0xFF2B2F36),
                topLeft = Offset(0f, secondY),
                size = Size(size.width, barH),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
            drawRoundRect(
                color = if (isPositive) NiceHashColors.ProfitTeal else NiceHashColors.LossRed,
                topLeft = Offset(0f, secondY),
                size = Size(size.width * payoutRatio, barH),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Yellow = Cost (${NiceHashProfitLabEngine.formatFiatAmount(costFiat, fiat)})",
                fontFamily = DmMonoFontFamily,
                fontSize = 10.sp,
                color = NiceHashColors.Yellow
            )
            Text(
                text = "Pool Est. (${NiceHashProfitLabEngine.formatFiatAmount(payoutFiat, fiat)})",
                fontFamily = DmMonoFontFamily,
                fontSize = 10.sp,
                color = if (isPositive) NiceHashColors.ProfitTeal else NiceHashColors.LossRed
            )
        }
    }
}

@Composable
private fun StudioPackageCard(
    pkg: NiceHashVirtualPackage,
    selectedFiat: BaseFiatCurrency,
    fx: Double,
    onBuyAndWatch: (String) -> Unit
) {
    val buyUrl = niceHashVirtualPackageBuyUrl(
        packageId = pkg.id,
        coinSymbol = pkg.coinSymbol,
        isTeam = pkg.isTeamPackage,
        explicitUrl = pkg.buyUrl
    )
    val costFiat = pkg.priceUsd * fx
    val rewardFiat = pkg.estimatedRewardUsd * fx
    val evBarFraction = (pkg.evRatioPct / 110.0).toFloat().coerceIn(0.06f, 1f)
    val durationText = if (pkg.durationMinutes >= 60) {
        "${pkg.durationMinutes / 60}h"
    } else {
        "${pkg.durationMinutes}m"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(NiceHashColors.CardElevated)
            .border(1.dp, NiceHashColors.BorderHairline, RoundedCornerShape(14.dp))
            .padding(12.dp)
            .testTag("studio_pkg_card_${pkg.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NiceHashCoinLogoBadge(symbol = pkg.coinSymbol, size = 32.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pkg.name,
                    fontFamily = NiceHashFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                    color = NiceHashColors.InkWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${if (pkg.isTeamPackage) "TEAM" else "SOLO"} · $durationText · ${pkg.oddsLabel}",
                    fontFamily = DmMonoFontFamily,
                    fontSize = 10.5.sp,
                    color = NiceHashColors.InkSecondary
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = NiceHashProfitLabEngine.formatFiatAmount(costFiat, selectedFiat),
                    fontFamily = DmMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = NiceHashColors.Yellow
                )
                Text(
                    text = NiceHashProfitLabEngine.formatBtcSub(pkg.priceBtc),
                    fontFamily = DmMonoFontFamily,
                    fontSize = 9.5.sp,
                    color = NiceHashColors.InkMuted
                )
            }
        }

        // Visual EV meter bar + Jackpot label
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Block Jackpot ${NiceHashProfitLabEngine.formatFiatAmount(rewardFiat, selectedFiat)}",
                fontFamily = DmMonoFontFamily,
                fontSize = 10.5.sp,
                color = NiceHashColors.ProfitTeal
            )
            Text(
                text = "EV ${"%.0f".format(Locale.US, pkg.evRatioPct)}%",
                fontFamily = DmMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.5.sp,
                color = NiceHashColors.YellowBright
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(Color(0xFF2B2F36))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(evBarFraction)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(if (pkg.evRatioPct >= 85.0) NiceHashColors.ProfitTeal else NiceHashColors.Yellow)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NiceHashBrandedLinkButton(
                text = "Buy on NiceHash",
                url = buyUrl,
                filled = true,
                compact = true,
                modifier = Modifier.weight(1f),
                testTagName = "studio_pkg_buy_${pkg.id}"
            )
            OutlinedButton(
                onClick = { onBuyAndWatch(buyUrl) },
                border = BorderStroke(1.dp, NiceHashColors.ProfitTeal.copy(alpha = 0.75f)),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .heightIn(min = 38.dp)
                    .testTag("studio_pkg_watch_${pkg.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "Buy and watch live",
                    tint = NiceHashColors.ProfitTeal,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    text = "Buy & Watch",
                    fontFamily = NiceHashFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = NiceHashColors.ProfitTeal
                )
            }
        }
    }
}
