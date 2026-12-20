package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.Formatters
import com.example.domain.engine.OpenOrderItem
import com.example.domain.engine.OrderTicketType
import com.example.ui.theme.LgColors
import com.example.ui.theme.TabLabelTextStyle
import java.util.Locale

@Composable
fun AdvancedOrderTypeControls(
    selectedType: OrderTicketType,
    onSelectType: (OrderTicketType) -> Unit,
    liveSpotPriceUsd: Double,
    limitPriceText: String,
    onLimitPriceChange: (String) -> Unit,
    stopPriceText: String,
    onStopPriceChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "ORDER EXECUTION TYPE",
            style = MaterialTheme.typography.labelSmall,
            color = LgColors.Gold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OrderTicketType.entries.forEach { ot ->
                val selected = ot == selectedType
                FilterChip(
                    selected = selected,
                    onClick = { onSelectType(ot) },
                    label = {
                        Text(
                            text = ot.label,
                            style = TabLabelTextStyle,
                            maxLines = 1
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = LgColors.Turquoise.copy(alpha = 0.24f),
                        selectedLabelColor = LgColors.GoldBright,
                        containerColor = LgColors.ObsidianBg,
                        labelColor = LgColors.InkSecondary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("order_type_${ot.name.lowercase(Locale.US)}")
                )
            }
        }

        if (selectedType != OrderTicketType.MARKET) {
            if (liveSpotPriceUsd > 0.0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(-0.05 to "-5%", -0.02 to "-2%", 0.02 to "+2%", 0.05 to "+5%").forEach { (pct, label) ->
                        val target = liveSpotPriceUsd * (1.0 + pct)
                        val formatted = formatInputPrice(target)
                        Text(
                            text = "Spot $label",
                            style = TabLabelTextStyle,
                            color = if (pct < 0) LgColors.Turquoise else LgColors.GoldBright,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(LgColors.ObsidianBg)
                                .border(1.dp, LgColors.BorderHairline, RoundedCornerShape(8.dp))
                                .clickable {
                                    onLimitPriceChange(formatted)
                                    if (selectedType == OrderTicketType.STOP_LIMIT || selectedType == OrderTicketType.TAKE_PROFIT) {
                                        val trigger = liveSpotPriceUsd * (1.0 + pct * 0.9)
                                        onStopPriceChange(formatInputPrice(trigger))
                                    }
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp)
                                .testTag("price_offset_${label.replace("%", "")}"),
                            maxLines = 1
                        )
                    }
                }
            }

            if (selectedType == OrderTicketType.STOP_LIMIT || selectedType == OrderTicketType.TAKE_PROFIT) {
                OutlinedTextField(
                    value = stopPriceText,
                    onValueChange = { onStopPriceChange(it.filter { ch -> ch.isDigit() || ch == '.' }) },
                    label = {
                        Text(
                            if (selectedType == OrderTicketType.STOP_LIMIT) "Stop Trigger Price (USD)"
                            else "Take-Profit Trigger Price (USD)"
                        )
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LgColors.Turquoise,
                        unfocusedBorderColor = LgColors.Gold.copy(alpha = 0.55f),
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .circuitTextFieldBackdrop(drawBorder = false)
                        .testTag("order_stop_price_input")
                )
            }

            OutlinedTextField(
                value = limitPriceText,
                onValueChange = { onLimitPriceChange(it.filter { ch -> ch.isDigit() || ch == '.' }) },
                label = { Text("Limit Execution Price (USD)") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = LgColors.Turquoise,
                    unfocusedBorderColor = LgColors.Gold.copy(alpha = 0.55f),
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .circuitTextFieldBackdrop(drawBorder = false)
                    .testTag("order_limit_price_input")
            )
        }
    }
}

@Composable
fun OpenOrdersDeskCard(
    openOrders: List<OpenOrderItem>,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onCancelOrder: (OpenOrderItem) -> Unit,
    onInspectCoin: (String) -> Unit
) {
    CyberFrameCard(title = "OPEN ORDERS DESK (${openOrders.size})") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                PartnerBrandLogo(brand = PartnerBrand.KRAKEN, size = 18.dp)
                Text(
                    text = "Active Kraken Live & Paper Limit / Stop / TP orders",
                    style = MaterialTheme.typography.labelSmall,
                    color = LgColors.InkMuted
                )
            }
            IconButton(
                onClick = onRefresh,
                enabled = !isLoading,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("refresh_open_orders_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = LgColors.Turquoise
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh open orders",
                        tint = LgColors.Turquoise
                    )
                }
            }
        }

        if (openOrders.isEmpty()) {
            Text(
                text = "No resting Limit, Stop-Limit, or Take-Profit orders right now. Select Limit or Stop-Limit above to place one.",
                style = MaterialTheme.typography.bodySmall,
                color = LgColors.InkSecondary
            )
        } else {
            openOrders.forEach { order ->
                val sideColor = if (order.isBuy) LgColors.Turquoise else LgColors.Crimson
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(LgColors.ObsidianBg.copy(alpha = 0.88f))
                        .border(1.dp, sideColor.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .clickable { onInspectCoin(order.symbol) }
                        .padding(10.dp)
                        .testTag("open_order_${order.id}"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        CoinAvatar(order.symbol, size = 28.dp)
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${if (order.isBuy) "BUY" else "SELL"} ${order.symbol}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = sideColor,
                                    fontWeight = FontWeight.Bold
                                )
                                StatusPill(
                                    text = order.orderType.label,
                                    color = if (order.isLive) LgColors.GoldBright else LgColors.CyanGlow
                                )
                                PartnerBrandWordmark(
                                    name = order.exchangeName,
                                    logoSize = 15.dp,
                                    fontSize = 10.sp
                                )
                            }
                            Text(
                                text = buildString {
                                    append("Limit ${Formatters.formatUsd(order.limitPriceUsd)}")
                                    if (order.stopPriceUsd > 0.0) {
                                        append(" · Trigger ${Formatters.formatUsd(order.stopPriceUsd)}")
                                    }
                                    append(" · ${Formatters.formatUsd(order.notionalUsd)}")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = LgColors.InkSecondary
                            )
                        }
                    }

                    IconButton(
                        onClick = { onCancelOrder(order) },
                        modifier = Modifier.testTag("cancel_open_order_${order.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Cancel,
                            contentDescription = "Cancel ${order.symbol} order",
                            tint = LgColors.Crimson
                        )
                    }
                }
            }
        }
    }
}

private fun formatInputPrice(price: Double): String = when {
    price >= 1000.0 -> String.format(Locale.US, "%.1f", price)
    price >= 1.0 -> String.format(Locale.US, "%.3f", price)
    else -> String.format(Locale.US, "%.5f", price)
}
