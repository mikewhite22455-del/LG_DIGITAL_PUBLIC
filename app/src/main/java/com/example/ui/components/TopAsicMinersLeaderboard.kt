package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.engine.NiceHashProfitLabEngine
import com.example.domain.engine.RankedAsicMachineRow
import com.example.domain.models.BaseFiatCurrency
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.theme.NiceHashColors
import com.example.ui.theme.NiceHashFontFamily
import java.util.Locale

private enum class AsicSortMode(val label: String) {
    NET_PROFIT("Top Profit/Day"),
    FASTEST_ROI("Fastest ROI"),
    GROSS_REV("Top Revenue"),
    EFFICIENCY("Most Efficient"),
    TOP_GAINER("Top 24h Gainer")
}

private enum class AsicFilter(val label: String) {
    ALL("All ASICs"),
    SHA256("SHA-256"),
    SCRYPT("Scrypt"),
    EQUIHASH("Equihash"),
    KHEAVYHASH("Kaspa"),
    BLAKE3("Blake3"),
    ETCHASH("Etchash"),
    HYDRO("Hydro"),
    SILENT("Home / Silent")
}

/**
 * Live ASICMinerValue-style Top Daily Earning Machines leaderboard ranked dynamically
 * from real-time NiceHash, 2Miners & ViaBTC algorithm payout rates in CAD or USD.
 */
@Composable
fun TopAsicMinersLeaderboard(
    machines: List<RankedAsicMachineRow>,
    isLoading: Boolean,
    selectedFiat: BaseFiatCurrency,
    fx: Double,
    kwhUsd: Double,
    onAddToFleet: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var sortMode by remember { mutableStateOf(AsicSortMode.NET_PROFIT) }
    var filter by remember { mutableStateOf(AsicFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var expandedId by remember { mutableStateOf<String?>(null) }

    val visibleMachines = remember(machines, sortMode, filter, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.US)
        val filtered = machines.filter { row ->
            val matchesFilter = when (filter) {
                AsicFilter.ALL -> true
                AsicFilter.SHA256 -> row.spec.algorithm == "SHA256"
                AsicFilter.SCRYPT -> row.spec.algorithm == "SCRYPT"
                AsicFilter.EQUIHASH -> row.spec.algorithm == "EQUIHASH"
                AsicFilter.KHEAVYHASH -> row.spec.algorithm == "KHEAVYHASH"
                AsicFilter.BLAKE3 -> row.spec.algorithm == "BLAKE3"
                AsicFilter.ETCHASH -> row.spec.algorithm == "ETCHASH"
                AsicFilter.HYDRO -> row.spec.cooling.equals("Hydro", ignoreCase = true) ||
                    row.spec.cooling.equals("Immersion", ignoreCase = true)
                AsicFilter.SILENT -> row.spec.cooling.equals("Silent", ignoreCase = true)
            }
            val matchesQuery = q.isEmpty() ||
                row.spec.model.lowercase(Locale.US).contains(q) ||
                row.spec.brand.lowercase(Locale.US).contains(q) ||
                row.spec.coinSymbol.lowercase(Locale.US).contains(q) ||
                row.spec.algoDisplay.lowercase(Locale.US).contains(q) ||
                row.bestPoolName.lowercase(Locale.US).contains(q)
            matchesFilter && matchesQuery
        }
        when (sortMode) {
            AsicSortMode.NET_PROFIT -> filtered.sortedByDescending { it.dailyNetProfitUsd }
            AsicSortMode.FASTEST_ROI -> filtered.sortedBy { it.paybackDays ?: Int.MAX_VALUE }
            AsicSortMode.GROSS_REV -> filtered.sortedByDescending { it.dailyGrossUsd }
            AsicSortMode.EFFICIENCY -> filtered.sortedByDescending { it.efficiencyScore }
            AsicSortMode.TOP_GAINER -> filtered.sortedByDescending { it.change24hPct }
        }
    }

    val topMachine = visibleMachines.firstOrNull()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("top_asic_miners_leaderboard"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // #1 TOP EARNING MACHINE SPOTLIGHT CARD
        if (topMachine != null) {
            val profitFiat = topMachine.dailyNetProfitUsd * fx
            val revFiat = topMachine.dailyNetBeforePowerUsd * fx
            val elecFiat = topMachine.dailyPowerCostUsd * fx
            val isProfit = topMachine.dailyNetProfitUsd >= 0.0
            NiceHashBrandedCard(highlightBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "#1 TOP DAILY EARNING MACHINE",
                        fontFamily = DmMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        color = NiceHashColors.Yellow
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(NiceHashColors.ProfitTeal.copy(alpha = 0.2f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "Best Pool: ${topMachine.bestPoolName}",
                            fontFamily = DmMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = NiceHashColors.ProfitTeal
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NiceHashCoinLogoBadge(symbol = topMachine.spec.coinSymbol, size = 38.dp)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "${topMachine.spec.brand} ${topMachine.spec.model}",
                            fontFamily = NiceHashFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = NiceHashColors.InkWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${topMachine.spec.algoDisplay} · ${topMachine.spec.hashrateLabel} · ${topMachine.spec.watts}W · ${topMachine.spec.cooling}",
                            fontFamily = DmMonoFontFamily,
                            fontSize = 10.5.sp,
                            color = NiceHashColors.InkSecondary
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${NiceHashProfitLabEngine.formatFiatAmount(profitFiat, selectedFiat, signed = true)}/d",
                            fontFamily = DmMonoFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            color = if (isProfit) NiceHashColors.ProfitTeal else NiceHashColors.LossRed
                        )
                        Text(
                            text = topMachine.paybackDays?.let { "~${it}d ROI" }
                                ?: String.format(Locale.US, "%+.1f%% (24h)", topMachine.change24hPct),
                            fontFamily = DmMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            color = NiceHashColors.YellowBright
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Rev ${NiceHashProfitLabEngine.formatFiatAmount(revFiat, selectedFiat)}/d",
                        fontFamily = DmMonoFontFamily,
                        fontSize = 10.5.sp,
                        color = NiceHashColors.YellowBright
                    )
                    Text(
                        text = "Elec -${NiceHashProfitLabEngine.formatFiatAmount(elecFiat, selectedFiat)}/d",
                        fontFamily = DmMonoFontFamily,
                        fontSize = 10.5.sp,
                        color = NiceHashColors.InkMuted
                    )
                    Text(
                        text = "BE $${"%.3f".format(Locale.US, topMachine.breakEvenKwhUsd)}/kWh",
                        fontFamily = DmMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        color = NiceHashColors.ProfitTeal
                    )
                }
            }
        }

        // SEARCH, FILTER & SORT CONTROLS + FULL RANKED ASIC TABLE
        NiceHashBrandedCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ASIC MINER VALUE · LIVE RANKING (${visibleMachines.size})",
                    fontFamily = DmMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.5.sp,
                    color = NiceHashColors.Yellow
                )
                Text(
                    text = if (kwhUsd == 0.0) "Gross (no power)" else "@ $${"%.2f".format(Locale.US, kwhUsd)}/kWh",
                    fontFamily = DmMonoFontFamily,
                    fontSize = 10.sp,
                    color = NiceHashColors.InkMuted
                )
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = "Search ASICs", tint = NiceHashColors.Yellow, modifier = Modifier.size(18.dp))
                },
                placeholder = { Text("Search Z15, L9, S21, IceRiver, 2Miners…", fontSize = 12.sp) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NiceHashColors.Yellow,
                    unfocusedBorderColor = NiceHashColors.BorderHairline,
                    focusedTextColor = NiceHashColors.InkWhite,
                    unfocusedTextColor = NiceHashColors.InkWhite
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("asic_search_input")
            )

            // Sort chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AsicSortMode.entries.forEach { mode ->
                    val isSel = sortMode == mode
                    FilterChip(
                        selected = isSel,
                        onClick = { sortMode = mode },
                        label = {
                            Text(
                                text = mode.label,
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
                        modifier = Modifier.testTag("asic_sort_${mode.name.lowercase(Locale.US)}")
                    )
                }
            }

            // Algorithm & Cooling filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AsicFilter.entries.forEach { f ->
                    val isSel = filter == f
                    FilterChip(
                        selected = isSel,
                        onClick = { filter = f },
                        label = {
                            Text(
                                text = f.label,
                                fontFamily = NiceHashFontFamily,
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
                        modifier = Modifier.testTag("asic_filter_${f.name.lowercase(Locale.US)}")
                    )
                }
            }

            if (visibleMachines.isEmpty()) {
                Text(
                    text = if (isLoading) "Computing live ASIC profitability across NiceHash, 2Miners & ViaBTC..."
                    else "No machines match this filter yet. Clear search or choose All ASICs.",
                    fontFamily = NiceHashFontFamily,
                    fontSize = 12.sp,
                    color = NiceHashColors.InkMuted
                )
            } else {
                visibleMachines.forEachIndexed { idx, row ->
                    AsicLeaderboardRow(
                        rank = idx + 1,
                        row = row,
                        selectedFiat = selectedFiat,
                        fx = fx,
                        expanded = expandedId == row.spec.id,
                        onToggleExpand = {
                            expandedId = if (expandedId == row.spec.id) null else row.spec.id
                        },
                        onAddToFleet = onAddToFleet
                    )
                }
            }
        }
    }
}

@Composable
private fun AsicLeaderboardRow(
    rank: Int,
    row: RankedAsicMachineRow,
    selectedFiat: BaseFiatCurrency,
    fx: Double,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onAddToFleet: ((String) -> Unit)?
) {
    val netFiat = row.dailyNetProfitUsd * fx
    val revFiat = row.dailyNetBeforePowerUsd * fx
    val elecFiat = row.dailyPowerCostUsd * fx
    val isProfitable = row.dailyNetProfitUsd >= 0.0
    val profitColor = if (isProfitable) NiceHashColors.ProfitTeal else NiceHashColors.LossRed
    val deltaColor = if (row.change24hPct >= 0.0) NiceHashColors.ProfitTeal else NiceHashColors.LossRed

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(NiceHashColors.CardElevated)
            .border(
                width = 1.dp,
                color = if (expanded) NiceHashColors.Yellow.copy(alpha = 0.7f) else NiceHashColors.BorderHairline,
                shape = RoundedCornerShape(13.dp)
            )
            .clickable { onToggleExpand() }
            .padding(10.dp)
            .testTag("asic_row_${row.spec.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "#$rank",
                fontFamily = DmMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp,
                color = if (rank <= 3) NiceHashColors.Yellow else NiceHashColors.InkMuted,
                modifier = Modifier.width(24.dp)
            )
            NiceHashCoinLogoBadge(symbol = row.spec.coinSymbol, size = 30.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = row.spec.model,
                    fontFamily = NiceHashFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                    color = NiceHashColors.InkWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "${row.spec.brand} · ${row.spec.hashrateLabel} · ${row.spec.watts}W",
                        fontFamily = DmMonoFontFamily,
                        fontSize = 9.5.sp,
                        color = NiceHashColors.InkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (row.spec.cooling != "Air") {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(NiceHashColors.Yellow.copy(alpha = 0.16f))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = row.spec.cooling.uppercase(Locale.US),
                                fontFamily = DmMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 8.5.sp,
                                color = NiceHashColors.Yellow
                            )
                        }
                    }
                }
            }

            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${NiceHashProfitLabEngine.formatFiatAmount(netFiat, selectedFiat, signed = true)}/d",
                    fontFamily = DmMonoFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                    color = profitColor
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = row.bestPoolName,
                        fontFamily = DmMonoFontFamily,
                        fontSize = 9.5.sp,
                        color = NiceHashColors.InkMuted
                    )
                    Text(
                        text = String.format(Locale.US, "%+.1f%%", row.change24hPct),
                        fontFamily = DmMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        color = deltaColor
                    )
                }
            }
        }

        if (expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(NiceHashColors.Charcoal)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Income: ${NiceHashProfitLabEngine.formatFiatAmount(revFiat, selectedFiat)}/d",
                        fontFamily = DmMonoFontFamily,
                        fontSize = 11.sp,
                        color = NiceHashColors.YellowBright
                    )
                    Text(
                        text = "Power: -${NiceHashProfitLabEngine.formatFiatAmount(elecFiat, selectedFiat)}/d",
                        fontFamily = DmMonoFontFamily,
                        fontSize = 11.sp,
                        color = NiceHashColors.LossRed
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Monthly: ${NiceHashProfitLabEngine.formatFiatAmount(netFiat * 30.0, selectedFiat, signed = true)}",
                        fontFamily = DmMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = profitColor
                    )
                    Text(
                        text = "Break-even: $${"%.3f".format(Locale.US, row.breakEvenKwhUsd)}/kWh",
                        fontFamily = DmMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = NiceHashColors.Yellow
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val priceLabel = if (row.spec.estHardwareUsd > 0.0) {
                        "Est. Rig ${NiceHashProfitLabEngine.formatFiatAmount(row.spec.estHardwareUsd * fx, selectedFiat)}"
                    } else "Est. Rig —"
                    val roiLabel = row.paybackDays?.let { "ROI ~$it days (${"%.0f".format(Locale.US, row.annualRoiPct ?: 0.0)}%/yr)" }
                        ?: "Unprofitable at current power"
                    Text(
                        text = priceLabel,
                        fontFamily = DmMonoFontFamily,
                        fontSize = 10.sp,
                        color = NiceHashColors.InkSecondary
                    )
                    Text(
                        text = roiLabel,
                        fontFamily = DmMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = if (row.paybackDays != null) NiceHashColors.ProfitTeal else NiceHashColors.LossRed
                    )
                }
                Text(
                    text = "${row.spec.algoDisplay} · ${row.spec.efficiencyLabel} · ${row.spec.noiseDb} dB · ${row.spec.releaseYear}",
                    fontFamily = DmMonoFontFamily,
                    fontSize = 10.sp,
                    color = NiceHashColors.InkMuted
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onAddToFleet != null) {
                        OutlinedButton(
                            onClick = { onAddToFleet(row.spec.id) },
                            border = BorderStroke(1.dp, NiceHashColors.ProfitTeal.copy(alpha = 0.75f)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .testTag("asic_add_to_fleet_${row.spec.id}")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Add to My Fleet", tint = NiceHashColors.ProfitTeal, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "My Fleet",
                                fontFamily = NiceHashFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = NiceHashColors.ProfitTeal
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    NiceHashBrandedLinkButton(
                        text = "Mine on ${row.bestPoolName}",
                        url = row.bestPoolUrl,
                        filled = row.bestPoolName.equals("NiceHash", ignoreCase = true),
                        compact = true
                    )
                }
            }
        }
    }
}
