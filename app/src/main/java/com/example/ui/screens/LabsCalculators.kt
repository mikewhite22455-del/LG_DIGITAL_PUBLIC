package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.Formatters
import com.example.domain.engine.CalculatorsEngine
import com.example.ui.components.CoinAvatar
import com.example.ui.components.CoinDropdownSelector
import com.example.ui.components.CyberFrameCard
import com.example.ui.components.MetricTile
import com.example.ui.components.SportsLeagueLogo
import com.example.ui.components.StatusPill
import com.example.ui.components.circuitTextFieldBackdrop
import com.example.ui.theme.LgColors
import com.example.ui.theme.TabLabelTextStyle
import java.util.Locale

private data class SportCategoryPreset(
    val name: String,
    val leagueCode: String,
    val matchLabel: String,
    val oddsA: String,
    val oddsB: String,
    val winPct: String,
    val homeXg: String,
    val awayXg: String
)

private val sportCategories = listOf(
    SportCategoryPreset("Football", "NFL", "NE vs BUF · O/U 44.5", "2.18", "2.05", "53.5", "2.4", "2.1"),
    SportCategoryPreset("Basketball", "NBA", "BOS vs NYK · Total 219.5", "2.12", "2.08", "52.0", "1.9", "1.7"),
    SportCategoryPreset("Hockey", "NHL", "TOR vs EDM · Puck Line", "2.25", "1.96", "51.5", "3.2", "2.7"),
    SportCategoryPreset("Baseball", "MLB", "NYY vs LAD · F5 Run Line", "2.10", "2.04", "52.5", "2.6", "2.1"),
    SportCategoryPreset("Soccer", "EPL", "ARS vs MCI · Asian Hcp", "2.15", "2.06", "54.0", "1.65", "1.15"),
    SportCategoryPreset("MMA", "UFC", "Main Card · Method/ML", "2.30", "1.92", "49.5", "1.4", "1.1"),
    SportCategoryPreset("Boxing", "BOXING", "Championship Bout · 12 Rds ML/KO", "2.22", "1.98", "53.0", "1.5", "1.2")
)

private val stakingReferenceAprs = linkedMapOf(
    "SOL" to "7.4",
    "ETH" to "3.8",
    "DOT" to "11.5",
    "AVAX" to "8.1",
    "ADA" to "4.2",
    "USDT" to "8.2",
    "USDC" to "6.5",
    "BTC" to "2.5"
)

private fun fmt(pattern: String, value: Double): String = String.format(Locale.US, pattern, value)

@Composable
private fun calculatorFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
    focusedBorderColor = LgColors.Turquoise,
    unfocusedBorderColor = LgColors.Gold.copy(alpha = 0.55f)
)

@Composable
private fun CalcField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        colors = calculatorFieldColors(),
        modifier = modifier.circuitTextFieldBackdrop(drawBorder = false)
    )
}

@Composable
fun SportsCalculatorsSection() {
    var selectedCategory by remember { mutableStateOf(sportCategories.first()) }
    var oddsA by remember { mutableStateOf(selectedCategory.oddsA) }
    var oddsB by remember { mutableStateOf(selectedCategory.oddsB) }
    var stake by remember { mutableStateOf("500") }
    var kellyOdds by remember { mutableStateOf(selectedCategory.oddsA) }
    var kellyWinPct by remember { mutableStateOf(selectedCategory.winPct) }
    var bankroll by remember { mutableStateOf("10000") }
    var kellyFraction by remember { mutableStateOf(0.5) }
    var homeXg by remember { mutableStateOf(selectedCategory.homeXg) }
    var awayXg by remember { mutableStateOf(selectedCategory.awayXg) }

    val arb = CalculatorsEngine.calculateSportsArb(
        oddsA.toDoubleOrNull() ?: 0.0,
        oddsB.toDoubleOrNull() ?: 0.0,
        stake.toDoubleOrNull() ?: 0.0
    )
    val kelly = CalculatorsEngine.calculateKelly(
        kellyOdds.toDoubleOrNull() ?: 2.0,
        kellyWinPct.toDoubleOrNull() ?: 50.0,
        bankroll.toDoubleOrNull() ?: 1000.0,
        kellyFraction
    )
    val devig = CalculatorsEngine.calculateDevig(
        oddsA.toDoubleOrNull() ?: 2.0,
        oddsB.toDoubleOrNull() ?: 2.0
    )
    val poisson = CalculatorsEngine.simulatePoissonMatch(
        homeXg.toDoubleOrNull() ?: 1.4,
        awayXg.toDoubleOrNull() ?: 1.1
    )

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        CyberFrameCard(title = "SPORTS LEAGUES & CATEGORIES") {
            sportCategories.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowItems.forEach { preset ->
                        val isSelected = preset.name == selectedCategory.name
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) LgColors.Turquoise.copy(alpha = 0.18f)
                                    else LgColors.ElevatedSlate.copy(alpha = 0.72f)
                                )
                                .border(
                                    if (isSelected) 1.4.dp else 1.0.dp,
                                    if (isSelected) LgColors.Gold else LgColors.BorderHairline,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    selectedCategory = preset
                                    oddsA = preset.oddsA
                                    oddsB = preset.oddsB
                                    kellyOdds = preset.oddsA
                                    kellyWinPct = preset.winPct
                                    homeXg = preset.homeXg
                                    awayXg = preset.awayXg
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("sport_category_${preset.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SportsLeagueLogo(preset.leagueCode, size = 30.dp)
                            Column {
                                Text(
                                    text = preset.leagueCode,
                                    color = if (isSelected) LgColors.Gold else LgColors.Turquoise,
                                    style = TabLabelTextStyle
                                )
                                Text(
                                    text = preset.name,
                                    color = if (isSelected) LgColors.InkPrimary else LgColors.InkSecondary,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SportsLeagueLogo(selectedCategory.leagueCode, size = 22.dp)
                Text(
                    text = selectedCategory.leagueCode + " · " + selectedCategory.matchLabel,
                    color = LgColors.Gold,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }

        CyberFrameCard(title = "SPORTS EDGE & ODDS SCANNER") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = false,
                    onClick = {
                        oddsA = "2.18"
                        oddsB = "2.05"
                        stake = "500"
                    },
                    label = { Text("Load +5.6% Arb") }
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        oddsA = "1.91"
                        oddsB = "1.91"
                        stake = "500"
                    },
                    label = { Text("Standard -110 Vig") }
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CalcField("Odds A", oddsA, { oddsA = it }, Modifier.weight(1f))
                CalcField("Odds B", oddsB, { oddsB = it }, Modifier.weight(1f))
                CalcField("Stake $", stake, { stake = it }, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    label = if (arb.isArbitrage) "Arb Profit" else "Expected Net",
                    value = Formatters.formatUsd(arb.guaranteedProfit) + " (" + Formatters.formatPct(arb.edgePct) + ")",
                    valueColor = if (arb.isArbitrage) LgColors.Turquoise else LgColors.Crimson,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Stake Split",
                    value = Formatters.formatUsd(arb.stakeA) + " / " + Formatters.formatUsd(arb.stakeB),
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                text = "No-Vig Fair Odds: " + fmt("%.2f", devig.fairOddsA) + " (" + fmt("%.1f", devig.fairProbA) + "%) vs " +
                    fmt("%.2f", devig.fairOddsB) + " (" + fmt("%.1f", devig.fairProbB) + "%) · Vig " + fmt("%.2f", devig.vigPct) + "%",
                color = LgColors.InkSecondary,
                style = MaterialTheme.typography.labelMedium
            )
        }

        CyberFrameCard(title = "BANKROLL & KELLY SIZING") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CalcField("Odds", kellyOdds, { kellyOdds = it }, Modifier.weight(1f))
                CalcField("Win %", kellyWinPct, { kellyWinPct = it }, Modifier.weight(1f))
                CalcField("Bankroll", bankroll, { bankroll = it }, Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(0.25 to "1/4 Kelly", 0.5 to "1/2 Kelly", 1.0 to "Full Kelly").forEach { (fraction, label) ->
                    FilterChip(
                        selected = kellyFraction == fraction,
                        onClick = { kellyFraction = fraction },
                        label = { Text(label) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("Kelly Bet", Formatters.formatUsd(kelly.recommendedStakeUsd), LgColors.Turquoise, Modifier.weight(1f))
                MetricTile("Fraction", fmt("%.2f", kelly.fractionalKellyPct) + "%", LgColors.Gold, Modifier.weight(1f))
                MetricTile(
                    "EV Edge",
                    Formatters.formatPct(kelly.expectedValuePct),
                    if (kelly.expectedValuePct >= 0.0) LgColors.Turquoise else LgColors.Crimson,
                    Modifier.weight(1f)
                )
            }
        }

        CyberFrameCard(title = "POISSON SCORELINE MATRIX") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CalcField("Home xG", homeXg, { homeXg = it }, Modifier.weight(1f))
                CalcField("Away xG", awayXg, { awayXg = it }, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("Home Win", fmt("%.1f", poisson.homeWinPct) + "%", LgColors.Turquoise, Modifier.weight(1f))
                MetricTile("Draw", fmt("%.1f", poisson.drawPct) + "%", LgColors.Gold, Modifier.weight(1f))
                MetricTile("Away Win", fmt("%.1f", poisson.awayWinPct) + "%", LgColors.CyanGlow, Modifier.weight(1f))
            }
            Text(
                text = "Over 2.5 Goals: " + fmt("%.1f", poisson.over25Pct) + "% · Most Likely Score: " + poisson.mostLikelyScore,
                color = LgColors.InkSecondary,
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

@Composable
fun EarnAndRiskCalculatorsSection() {
    var selectedStakingCoin by remember { mutableStateOf("SOL") }
    var principal by remember { mutableStateOf("5000") }
    var apr by remember { mutableStateOf("7.4") }
    var years by remember { mutableStateOf("2") }
    var lpDeposit by remember { mutableStateOf("2000") }
    var priceMult by remember { mutableStateOf("1.8") }
    var account by remember { mutableStateOf("10000") }
    var riskPct by remember { mutableStateOf("1.5") }
    var entry by remember { mutableStateOf("86500") }
    var stop by remember { mutableStateOf("83900") }

    val apy = CalculatorsEngine.calculateCompoundApy(
        principal.toDoubleOrNull() ?: 0.0,
        apr.toDoubleOrNull() ?: 0.0,
        365,
        years.toDoubleOrNull() ?: 1.0
    )
    val il = CalculatorsEngine.calculateImpermanentLoss(
        lpDeposit.toDoubleOrNull() ?: 0.0,
        priceMult.toDoubleOrNull() ?: 1.0
    )
    val risk = CalculatorsEngine.calculatePositionRiskSize(
        account.toDoubleOrNull() ?: 0.0,
        riskPct.toDoubleOrNull() ?: 1.0,
        entry.toDoubleOrNull() ?: 0.0,
        stop.toDoubleOrNull() ?: 0.0
    )

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        CyberFrameCard(title = "STAKING & EARN YIELDS") {
            CoinDropdownSelector(
                selectedSymbol = if (selectedStakingCoin == "CUSTOM") "SOL" else selectedStakingCoin,
                symbols = stakingReferenceAprs.keys.toList(),
                onSelectSymbol = { sym ->
                    selectedStakingCoin = sym
                    apr = stakingReferenceAprs[sym] ?: "6.0"
                },
                label = "Select Any Staking Coin",
                displayLabelFor = { sym -> sym + " Pool · " + (stakingReferenceAprs[sym] ?: "6.0") + "% APR" },
                testTag = "staking_coin_dropdown",
                showCatalogScope = false
            )
            Text(
                text = "APR is an estimate, not a quoted or guaranteed yield.",
                color = LgColors.InkSecondary,
                style = MaterialTheme.typography.labelSmall
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StakingPoolCard(
                    symbol = "SOL",
                    title = "SOL POOL",
                    apr = "7.4%",
                    selected = selectedStakingCoin == "SOL",
                    onClick = {
                        selectedStakingCoin = "SOL"
                        apr = "7.4"
                    },
                    modifier = Modifier.weight(1f)
                )
                StakingPoolCard(
                    symbol = "USDT",
                    title = "USDT POOL",
                    apr = "8.2%",
                    selected = selectedStakingCoin == "USDT",
                    onClick = {
                        selectedStakingCoin = "USDT"
                        apr = "8.2"
                    },
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CalcField("Principal $", principal, { principal = it }, Modifier.weight(1f))
                CalcField(
                    "APR %",
                    apr,
                    {
                        apr = it
                        selectedStakingCoin = "CUSTOM"
                    },
                    Modifier.weight(1f)
                )
                CalcField("Years", years, { years = it }, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("Eff. APY", fmt("%.2f", apy.effectiveApyPct) + "%", LgColors.Turquoise, Modifier.weight(1f))
                MetricTile("Total Yield", Formatters.formatUsd(apy.totalYieldUsd), LgColors.Gold, Modifier.weight(1f))
                MetricTile("End Value", Formatters.formatUsd(apy.finalValueUsd), LgColors.InkPrimary, Modifier.weight(1f))
            }
        }

        CyberFrameCard(title = "POSITION RISK SIZER") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CalcField("Account $", account, { account = it }, Modifier.weight(1f))
                CalcField("Risk %", riskPct, { riskPct = it }, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CalcField("Entry $", entry, { entry = it }, Modifier.weight(1f))
                CalcField("Stop $", stop, { stop = it }, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("Max Risk", Formatters.formatUsd(risk.riskAmountUsd), LgColors.Crimson, Modifier.weight(1f))
                MetricTile("Size Units", Formatters.formatQty(risk.positionQuantity), LgColors.Turquoise, Modifier.weight(1f))
                MetricTile("Notional", Formatters.formatUsd(risk.positionNotionalUsd), LgColors.CyanGlow, Modifier.weight(1f))
            }
            Text(
                text = "Stop " + fmt("%.2f", risk.stopDistancePct) + "% · 2R Target: " + Formatters.formatUsd(risk.target2RPrice) +
                    " · 3R Target: " + Formatters.formatUsd(risk.target3RPrice),
                color = LgColors.Gold,
                style = MaterialTheme.typography.labelMedium
            )
        }

        CyberFrameCard(title = "50/50 LP IMPERMANENT LOSS") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CalcField("LP Deposit $", lpDeposit, { lpDeposit = it }, Modifier.weight(1f))
                CalcField("Price Mult (e.g. 2.0)", priceMult, { priceMult = it }, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("IL Impact", fmt("%.2f", il.ilPct) + "%", LgColors.Crimson, Modifier.weight(1f))
                MetricTile("HODL Val", Formatters.formatUsd(il.hodlValueUsd), LgColors.InkPrimary, Modifier.weight(1f))
                MetricTile("LP Val", Formatters.formatUsd(il.lpValueUsd), LgColors.CyanGlow, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StakingPoolCard(
    symbol: String,
    title: String,
    apr: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .heightIn(min = 90.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                (if (selected) LgColors.Turquoise else LgColors.ElevatedSlate)
                    .copy(alpha = if (selected) 0.16f else 0.72f)
            )
            .border(
                if (selected) 1.5.dp else 1.0.dp,
                if (selected) LgColors.Turquoise else LgColors.BorderHairline,
                RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CoinAvatar(symbol, size = 24.dp)
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = LgColors.InkPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
            if (selected) {
                StatusPill("Active", LgColors.Turquoise)
            }
        }
        Text(
            text = apr,
            style = MaterialTheme.typography.titleLarge,
            color = LgColors.Gold,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Reference APR",
            style = MaterialTheme.typography.labelSmall,
            color = LgColors.InkMuted
        )
    }
}
