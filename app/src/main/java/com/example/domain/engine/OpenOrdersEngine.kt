package com.example.domain.engine

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

enum class OrderTicketType(val label: String, val krakenOrderType: String) {
    MARKET("Market", "market"),
    LIMIT("Limit", "limit"),
    STOP_LIMIT("Stop-Limit", "stop-loss-limit"),
    TAKE_PROFIT("Take-Profit", "take-profit-limit")
}

data class OpenOrderItem(
    val id: String,
    val symbol: String,
    val pairLabel: String,
    val isBuy: Boolean,
    val orderType: OrderTicketType,
    val notionalUsd: Double,
    val quantity: Double,
    val limitPriceUsd: Double,
    val stopPriceUsd: Double = 0.0,
    val status: String = "OPEN",
    val isLive: Boolean = false,
    val exchangeName: String = "Paper",
    val createdAtMs: Long = System.currentTimeMillis()
)

object PaperOpenOrderStore {
    private const val PREFS_NAME = "lg_paper_open_orders_v1"
    private const val KEY_ORDERS = "open_orders_json"

    fun loadOrders(context: Context): List<OpenOrderItem> {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ORDERS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val sym = o.optString("symbol").trim().uppercase(Locale.US)
                if (sym.isBlank()) return@mapNotNull null
                val typeName = o.optString("orderType", OrderTicketType.LIMIT.name)
                val orderType = OrderTicketType.entries.firstOrNull { it.name == typeName } ?: OrderTicketType.LIMIT
                OpenOrderItem(
                    id = o.optString("id").ifBlank { UUID.randomUUID().toString().take(8) },
                    symbol = sym,
                    pairLabel = o.optString("pairLabel", "$sym/USD"),
                    isBuy = o.optBoolean("isBuy", true),
                    orderType = orderType,
                    notionalUsd = o.optDouble("notionalUsd", 0.0),
                    quantity = o.optDouble("quantity", 0.0),
                    limitPriceUsd = o.optDouble("limitPriceUsd", 0.0),
                    stopPriceUsd = o.optDouble("stopPriceUsd", 0.0),
                    status = o.optString("status", "OPEN"),
                    isLive = false,
                    exchangeName = "Paper",
                    createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveOrders(context: Context, orders: List<OpenOrderItem>) {
        val arr = JSONArray()
        orders.filter { !it.isLive }.forEach { ord ->
            arr.put(
                JSONObject().apply {
                    put("id", ord.id)
                    put("symbol", ord.symbol)
                    put("pairLabel", ord.pairLabel)
                    put("isBuy", ord.isBuy)
                    put("orderType", ord.orderType.name)
                    put("notionalUsd", ord.notionalUsd)
                    put("quantity", ord.quantity)
                    put("limitPriceUsd", ord.limitPriceUsd)
                    put("stopPriceUsd", ord.stopPriceUsd)
                    put("status", ord.status)
                    put("createdAtMs", ord.createdAtMs)
                }
            )
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ORDERS, arr.toString())
            .apply()
    }
}

object OpenOrdersEngine {
    /**
     * Checks whether a resting paper Limit, Stop-Limit, or Take-Profit order should fill
     * at the current live market spot price.
     */
    fun updateTrigger(order: OpenOrderItem, price: Double): OpenOrderItem {
        if (order.isLive || order.status != "OPEN" || !price.isFinite() || price <= 0 ||
            order.orderType !in setOf(OrderTicketType.STOP_LIMIT, OrderTicketType.TAKE_PROFIT)) return order
        val trigger = order.stopPriceUsd.takeIf { it > 0 } ?: order.limitPriceUsd
        if (!trigger.isFinite() || trigger <= 0) return order
        val above = (order.orderType == OrderTicketType.STOP_LIMIT) == order.isBuy
        val crossed = if (above) price >= trigger else price <= trigger
        return if (crossed) order.copy(status = "TRIGGERED") else order
    }

    fun shouldPaperOrderTrigger(order: OpenOrderItem, livePriceUsd: Double): Boolean {
        if (order.isLive || !livePriceUsd.isFinite() || livePriceUsd <= 0 ||
            order.status !in setOf("OPEN", "TRIGGERED")) return false
        if (order.orderType == OrderTicketType.MARKET) return true
        if (!order.limitPriceUsd.isFinite() || order.limitPriceUsd <= 0) return false
        if (order.orderType != OrderTicketType.LIMIT &&
            updateTrigger(order, livePriceUsd).status != "TRIGGERED") return false
        return if (order.isBuy) livePriceUsd <= order.limitPriceUsd else livePriceUsd >= order.limitPriceUsd
    }
}
