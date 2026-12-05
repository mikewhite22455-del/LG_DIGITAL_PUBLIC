package com.example.ui.components

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.engine.AsicMinerValueRanker
import com.example.domain.engine.NiceHashProfitLabEngine
import com.example.domain.engine.PoolProfitCompareEngine
import com.example.domain.engine.RankedAsicMachineRow
import com.example.domain.models.BaseFiatCurrency
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.theme.NiceHashColors
import com.example.ui.theme.NiceHashFontFamily
import org.json.JSONObject
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

/**
 * Lightweight persistence for the user's custom ASIC fleet quantities in Research -> Miner.
 */
object MyAsicFleetStore {
    private const val PREFS_NAME = "lg_my_asic_fleet_v1"
    private const val KEY_FLEET_JSON = "fleet_quantities_json"

    fun load(context: Context): Map<String, Int> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_FLEET_JSON, null)
            .orEmpty()
        if (raw.isBlank()) {
            return mapOf("antminer-z15-pro" to 1)
        }
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val q = obj.optInt(k, 0)
                    if (q > 0) put(k, q)
                }
            }
        }.getOrDefault(mapOf("antminer-z15-pro" to 1))
    }

    fun save(context: Context, fleet: Map<String, Int>) {
        val obj = JSONObject()
        fleet.filterValues { it > 0 }.forEach { (id, qty) -> obj.put(id, qty) }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FLEET_JSON, obj.toString())
            .apply()
    }
}

/**
 * Interactive Custom ASIC Fleet ROI Builder & Electricity Stress-Test Panel in CAD/USD.
 */
@Composable
fun MyFleetRoiBuilderCard(
    fleetQuantities: Map<String, Int>,
    rankedMachines: List<RankedAsicMachineRow>,
    selectedFiat: BaseFiatCurrency,
    fx: Double,
    kwhUsd: Double,
    onUpdateQuantity: (machineId: String, newQty: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val rankedById = rankedMachines.associateBy { it.spec.id }
    val activeEntries = fleetQuantities.entries
        .filter { it.value > 0 }
        .mapNotNull { (id, qty) ->
            val spec = AsicMinerValueRanker.byId(id) ?: return@mapNotNull null
            Triple(spec, rankedById[id], qty)
        }

    val totalUnits = activeEntries.sumOf { it.third }
    val totalWatts = activeEntries.sumOf { it.first.watts * it.third }
    val totalAmps240v = totalWatts / 240.0
    val totalCapexUsd = activeEntries.sumOf { it.first.estHardwareUsd * it.third }
    val totalRevBeforePowerUsd = activeEntries.sumOf { (it.second?.dailyNetBeforePowerUsd ?: 0.0) * it.third }
    val totalPowerUsd = PoolProfitCompareEngine.powerCostUsdPerDay(totalWatts, kwhUsd)
    val totalNetUsd = totalRevBeforePowerUsd - totalPowerUsd
    val totalBreakEvenKwh = if (totalWatts > 0) {
        totalRevBeforePowerUsd / ((totalWatts / 1000.0) * 24.0)
    } else 0.0
    val fleetPaybackDays = if (totalCapexUsd > 0.0 && totalNetUsd > 0.10) {
        (totalCapexUsd / totalNetUsd).toInt().coerceIn(1, 9999)
    } else null

    val quickAddIds = listOf(
        "antminer-z15-pro" to "Z15 Pro",
        "antminer-l9-17" to "Antminer L9",
        "s21-pro" to "S21 Pro",
        "antminer-ks5-pro" to "KS5 Pro",
        "avalon-q" to "Avalon Q",
        "fluminer-l1" to "Fluminer L1"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("my_fleet_roi_builder_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        NiceHashBrandedCard(highlightBorder = true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "MY ASIC FLEET · LIVE ROI CALCULATOR",
                        fontFamily = DmMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        color = NiceHashColors.Yellow
                    )
                    Text(
                        text = "$totalUnits Rig${if (totalUnits == 1) "" else "s"} · ${"%.2f".format(Locale.US, totalWatts / 1000.0)} kW · ${"%.1f".format(Locale.US, totalAmps240v)}A @ 240V",
                        fontFamily = DmMonoFontFamily,
                        fontSize = 11.sp,
                        color = NiceHashColors.InkSecondary
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${NiceHashProfitLabEngine.formatFiatAmount(totalNetUsd * fx, selectedFiat, signed = true)}/d",
                        fontFamily = DmMonoFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp,
                        color = if (totalNetUsd >= 0.0) NiceHashColors.ProfitTeal else NiceHashColors.LossRed
                    )
                    Text(
                        text = fleetPaybackDays?.let { "ROI ~$it days" } ?: "Break-even $${"%.3f".format(Locale.US, totalBreakEvenKwh)}/kWh",
                        fontFamily = DmMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = NiceHashColors.YellowBright
                    )
                }
            }

            // Summary Tiles (Daily Rev / Power / Monthly / Yearly)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    "Daily Rev",
                    NiceHashProfitLabEngine.formatFiatAmount(totalRevBeforePowerUsd * fx, selectedFiat),
                    NiceHashColors.Yellow,
                    Modifier.weight(1f)
                )
                MetricTile(
                    "Power/d",
                    "-${NiceHashProfitLabEngine.formatFiatAmount(totalPowerUsd * fx, selectedFiat)}",
                    NiceHashColors.LossRed,
                    Modifier.weight(1f)
                )
                MetricTile(
                    "Monthly",
                    NiceHashProfitLabEngine.formatFiatAmount(totalNetUsd * 30.0 * fx, selectedFiat, signed = true),
                    if (totalNetUsd >= 0.0) NiceHashColors.ProfitTeal else NiceHashColors.LossRed,
                    Modifier.weight(1f)
                )
            }

            // Quick-Add Popular Rigs Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Quick +:",
                    fontFamily = DmMonoFontFamily,
                    fontSize = 10.sp,
                    color = NiceHashColors.InkMuted
                )
                quickAddIds.forEach { (id, shortName) ->
                    FilterChip(
                        selected = (fleetQuantities[id] ?: 0) > 0,
                        onClick = { onUpdateQuantity(id, (fleetQuantities[id] ?: 0) + 1) },
                        label = {
                            Text(
                                text = "+ $shortName",
                                fontFamily = NiceHashFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NiceHashColors.Yellow.copy(alpha = 0.22f),
                            selectedLabelColor = NiceHashColors.Yellow,
                            containerColor = NiceHashColors.CardElevated,
                            labelColor = NiceHashColors.InkWhite
                        )
                    )
                }
            }

            // Active Fleet Rows with - / + Steppers
            if (activeEntries.isEmpty()) {
                Text(
                    text = "Tap any quick-add rig above or tap '+ Fleet' in Top ASICs to build your live fleet ROI.",
                    fontFamily = NiceHashFontFamily,
                    fontSize = 12.sp,
                    color = NiceHashColors.InkMuted
                )
            } else {
                activeEntries.forEach { (spec, ranked, qty) ->
                    val unitNetUsd = ranked?.dailyNetProfitUsd ?: 0.0
                    val rowNetFiat = unitNetUsd * qty * fx
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(NiceHashColors.CardElevated)
                            .border(1.dp, NiceHashColors.BorderHairline, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NiceHashCoinLogoBadge(symbol = spec.coinSymbol, size = 28.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${qty}× ${spec.model}",
                                fontFamily = NiceHashFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.5.sp,
                                color = NiceHashColors.InkWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${spec.watts * qty}W · ${ranked?.bestPoolName ?: spec.algoDisplay} · ${NiceHashProfitLabEngine.formatFiatAmount(rowNetFiat, selectedFiat, signed = true)}/d",
                                fontFamily = DmMonoFontFamily,
                                fontSize = 10.sp,
                                color = if (unitNetUsd >= 0.0) NiceHashColors.ProfitTeal else NiceHashColors.LossRed
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            IconButton(
                                onClick = { onUpdateQuantity(spec.id, (qty - 1).coerceAtLeast(0)) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Filled.Remove, contentDescription = "Decrease quantity", tint = NiceHashColors.InkSecondary, modifier = Modifier.size(16.dp))
                            }
                            Text(
                                text = "$qty",
                                fontFamily = DmMonoFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp,
                                color = NiceHashColors.Yellow
                            )
                            IconButton(
                                onClick = { onUpdateQuantity(spec.id, qty + 1) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Increase quantity", tint = NiceHashColors.Yellow, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }

        // ELECTRICITY RATE STRESS-TEST CHART
        if (totalWatts > 0 && totalRevBeforePowerUsd > 0.0) {
            NiceHashBrandedCard {
                Text(
                    text = "ELECTRICITY RATE STRESS TEST (BREAK-EVEN: $${"%.3f".format(Locale.US, totalBreakEvenKwh)}/kWh)",
                    fontFamily = DmMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = NiceHashColors.Yellow
                )
                val rates = listOf(0.04, 0.08, 0.12, 0.16, 0.20)
                val nets = rates.map { r ->
                    (totalRevBeforePowerUsd - PoolProfitCompareEngine.powerCostUsdPerDay(totalWatts, r)) * fx
                }
                val maxAbs = max(nets.maxOfOrNull { abs(it) } ?: 1.0, 1.0)

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(84.dp)
                ) {
                    val midY = size.height * 0.55f
                    drawLine(
                        color = Color(0xFF3A414E),
                        start = Offset(0f, midY),
                        end = Offset(size.width, midY),
                        strokeWidth = 1.dp.toPx()
                    )
                    val slotW = size.width / rates.size.toFloat()
                    val barW = slotW * 0.52f
                    nets.forEachIndexed { idx, net ->
                        val norm = (abs(net) / maxAbs).toFloat().coerceIn(0.05f, 1f)
                        val barH = norm * (size.height * 0.42f)
                        val x = idx * slotW + (slotW - barW) / 2f
                        val y = if (net >= 0.0) midY - barH else midY
                        drawRoundRect(
                            color = if (net >= 0.0) NiceHashColors.ProfitTeal else NiceHashColors.LossRed,
                            topLeft = Offset(x, y),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    rates.forEachIndexed { idx, r ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$${"%.2f".format(Locale.US, r)}",
                                fontFamily = DmMonoFontFamily,
                                fontSize = 9.5.sp,
                                color = NiceHashColors.InkMuted
                            )
                            Text(
                                text = NiceHashProfitLabEngine.formatFiatAmount(nets[idx], selectedFiat, signed = true),
                                fontFamily = DmMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                color = if (nets[idx] >= 0.0) NiceHashColors.ProfitTeal else NiceHashColors.LossRed
                            )
                        }
                    }
                }
            }
        }
    }
}
