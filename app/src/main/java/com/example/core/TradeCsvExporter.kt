package com.example.core

import android.content.Context
import android.net.Uri
import com.example.data.local.TradeLogEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class TradeCsvExportSummary(
    val rowCount: Int,
    val totalNotionalUsd: Double,
    val netRealizedPnlUsd: Double
)

/**
 * Zero-permission RFC-4180 CSV exporter for LG Digital trade & realized P&L history.
 * Uses Android Storage Access Framework (CreateDocument) so no storage permissions are required.
 */
object TradeCsvExporter {

    fun defaultFileName(nowMs: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US)
        return "lg_digital_trades_${fmt.format(Date(nowMs))}.csv"
    }

    fun buildTradeHistoryCsv(trades: List<TradeLogEntity>): String {
        val utcFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val sb = StringBuilder()
        sb.appendLine("Timestamp_UTC,Symbol,Side,Quantity,Price_USD,Notional_USD,Realized_PnL_USD,Strategy_ID,Notes")
        val ordered = trades.sortedBy { it.timestampMs }
        for (t in ordered) {
            val ts = utcFmt.format(Date(t.timestampMs))
            sb.append(csvCell(ts)).append(',')
            sb.append(csvCell(t.symbol.uppercase(Locale.US))).append(',')
            sb.append(csvCell(t.side.uppercase(Locale.US))).append(',')
            sb.append(String.format(Locale.US, "%.8f", t.quantity)).append(',')
            sb.append(String.format(Locale.US, "%.6f", t.priceUsd)).append(',')
            sb.append(String.format(Locale.US, "%.2f", t.notionalUsd)).append(',')
            sb.append(String.format(Locale.US, "%.2f", t.pnlUsd)).append(',')
            sb.append(csvCell(t.strategyId)).append(',')
            sb.appendLine(csvCell(t.reason))
        }
        return sb.toString()
    }

    fun writeCsvToUri(
        context: Context,
        uri: Uri,
        trades: List<TradeLogEntity>
    ): Result<TradeCsvExportSummary> = runCatching {
        val csv = buildTradeHistoryCsv(trades)
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(csv.toByteArray(Charsets.UTF_8))
            stream.flush()
        } ?: throw IllegalStateException("Unable to open destination file for CSV export.")

        val totalNotional = trades.sumOf { it.notionalUsd }
        val netPnl = trades.filter { it.side.equals("SELL", ignoreCase = true) }.sumOf { it.pnlUsd }
        TradeCsvExportSummary(
            rowCount = trades.size,
            totalNotionalUsd = totalNotional,
            netRealizedPnlUsd = netPnl
        )
    }

    private fun csvCell(raw: String): String {
        val clean = raw.replace("\r", " ").replace("\n", " ")
        return if (clean.contains(',') || clean.contains('"')) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }
}
