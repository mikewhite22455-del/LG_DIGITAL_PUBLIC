package com.example.domain.engine

import com.example.data.local.TradeLogEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

enum class TaxCostBasisMethod(val label: String, val description: String) {
    FIFO("FIFO", "First-In, First-Out — sells oldest tax lots first (IRS default)."),
    LIFO("LIFO", "Last-In, First-Out — sells newest tax lots first."),
    HIFO("HIFO", "Highest-In, First-Out — sells highest cost-basis lots first to minimize gains.")
}

data class RealizedTaxDisposal(
    val id: String,
    val symbol: String,
    val quantity: Double,
    val acquiredAtMs: Long,
    val disposedAtMs: Long,
    val proceedsUsd: Double,
    val costBasisUsd: Double,
    val gainLossUsd: Double,
    val holdingDays: Int,
    val isLongTerm: Boolean,
    val method: TaxCostBasisMethod,
    val washSaleWatch: Boolean
)

data class OpenTaxLot(
    val id: String,
    val symbol: String,
    val remainingQty: Double,
    val acquiredAtMs: Long,
    val unitCostUsd: Double,
    val totalCostBasisUsd: Double,
    val currentPriceUsd: Double,
    val unrealizedGainLossUsd: Double,
    val holdingDays: Int,
    val daysToLongTerm: Int
)

data class TaxSummaryReport(
    val method: TaxCostBasisMethod,
    val totalProceedsUsd: Double,
    val totalCostBasisUsd: Double,
    val netRealizedPnlUsd: Double,
    val shortTermNetUsd: Double,
    val longTermNetUsd: Double,
    val totalUnrealizedPnlUsd: Double,
    val openCostBasisUsd: Double,
    val washSaleWatchCount: Int,
    val disposals: List<RealizedTaxDisposal>,
    val openLots: List<OpenTaxLot>
)

object TaxLotEngine {

    private const val DAY_MS = 86_400_000L
    private const val LONG_TERM_DAYS = 366

    private data class MutableLot(
        val id: String,
        val symbol: String,
        var qty: Double,
        val unitCostUsd: Double,
        val acquiredAtMs: Long
    )

    fun computeTaxReport(
        tradeLog: List<TradeLogEntity>,
        livePrices: Map<String, Double>,
        method: TaxCostBasisMethod,
        nowMs: Long = System.currentTimeMillis()
    ): TaxSummaryReport {
        val sortedTrades = tradeLog.sortedBy { it.timestampMs }
        val lotsBySymbol = LinkedHashMap<String, MutableList<MutableLot>>()
        val disposals = ArrayList<RealizedTaxDisposal>()

        // Pre-index BUY timestamps per symbol to flag potential 30-day wash-sale windows on realized losses
        val buyTimestampsBySymbol = HashMap<String, MutableList<Long>>()
        sortedTrades.forEach { t ->
            if (t.side.equals("BUY", ignoreCase = true) && t.quantity > 0.0) {
                buyTimestampsBySymbol.getOrPut(t.symbol.uppercase(Locale.US)) { mutableListOf() }
                    .add(t.timestampMs)
            }
        }

        sortedTrades.forEachIndexed { idx, trade ->
            val sym = trade.symbol.uppercase(Locale.US).ifBlank { return@forEachIndexed }
            val qty = trade.quantity
            if (qty <= 1e-12) return@forEachIndexed
            val unitPrice = if (trade.priceUsd > 0.0) trade.priceUsd else (trade.notionalUsd / qty).coerceAtLeast(0.0)

            if (trade.side.equals("BUY", ignoreCase = true)) {
                lotsBySymbol.getOrPut(sym) { mutableListOf() }.add(
                    MutableLot(
                        id = "${sym}_lot_${trade.id}_${idx}",
                        symbol = sym,
                        qty = qty,
                        unitCostUsd = unitPrice,
                        acquiredAtMs = trade.timestampMs
                    )
                )
            } else if (trade.side.equals("SELL", ignoreCase = true)) {
                val lots = lotsBySymbol.getOrPut(sym) { mutableListOf() }
                var remainingToSell = qty

                while (remainingToSell > 1e-10 && lots.isNotEmpty()) {
                    val chosenIndex = when (method) {
                        TaxCostBasisMethod.FIFO -> 0
                        TaxCostBasisMethod.LIFO -> lots.lastIndex
                        TaxCostBasisMethod.HIFO -> lots.indices.maxByOrNull { lots[it].unitCostUsd } ?: 0
                    }
                    val lot = lots[chosenIndex]
                    val matchedQty = minOf(remainingToSell, lot.qty)
                    val proceeds = matchedQty * unitPrice
                    val basis = matchedQty * lot.unitCostUsd
                    val gainLoss = proceeds - basis
                    val holdingDays = ((trade.timestampMs - lot.acquiredAtMs).coerceAtLeast(0L) / DAY_MS).toInt()
                    val isLongTerm = holdingDays >= LONG_TERM_DAYS

                    val washWindowMs = 30L * DAY_MS
                    val washWatch = gainLoss < -0.01 && (buyTimestampsBySymbol[sym]?.any { buyTs ->
                        buyTs != lot.acquiredAtMs && abs(buyTs - trade.timestampMs) <= washWindowMs
                    } == true)

                    disposals.add(
                        RealizedTaxDisposal(
                            id = "${sym}_disp_${trade.id}_${disposals.size}",
                            symbol = sym,
                            quantity = matchedQty,
                            acquiredAtMs = lot.acquiredAtMs,
                            disposedAtMs = trade.timestampMs,
                            proceedsUsd = proceeds,
                            costBasisUsd = basis,
                            gainLossUsd = gainLoss,
                            holdingDays = holdingDays,
                            isLongTerm = isLongTerm,
                            method = method,
                            washSaleWatch = washWatch
                        )
                    )

                    lot.qty -= matchedQty
                    remainingToSell -= matchedQty
                    if (lot.qty <= 1e-10) {
                        lots.removeAt(chosenIndex)
                    }
                }

                // If a sell occurred without prior recorded buy lot (e.g. synced holding), record zero-basis fallback
                if (remainingToSell > 1e-9) {
                    val proceeds = remainingToSell * unitPrice
                    val fallbackBasis = (proceeds - trade.pnlUsd).coerceAtLeast(0.0)
                    disposals.add(
                        RealizedTaxDisposal(
                            id = "${sym}_disp_unmatched_${trade.id}_${disposals.size}",
                            symbol = sym,
                            quantity = remainingToSell,
                            acquiredAtMs = trade.timestampMs,
                            disposedAtMs = trade.timestampMs,
                            proceedsUsd = proceeds,
                            costBasisUsd = fallbackBasis,
                            gainLossUsd = proceeds - fallbackBasis,
                            holdingDays = 0,
                            isLongTerm = false,
                            method = method,
                            washSaleWatch = false
                        )
                    )
                }
            }
        }

        val openLots = lotsBySymbol.values.flatten()
            .filter { it.qty > 1e-10 }
            .map { lot ->
                val curPx = livePrices[lot.symbol]?.takeIf { it > 0.0 } ?: lot.unitCostUsd
                val basis = lot.qty * lot.unitCostUsd
                val marketVal = lot.qty * curPx
                val heldDays = ((nowMs - lot.acquiredAtMs).coerceAtLeast(0L) / DAY_MS).toInt()
                OpenTaxLot(
                    id = lot.id,
                    symbol = lot.symbol,
                    remainingQty = lot.qty,
                    acquiredAtMs = lot.acquiredAtMs,
                    unitCostUsd = lot.unitCostUsd,
                    totalCostBasisUsd = basis,
                    currentPriceUsd = curPx,
                    unrealizedGainLossUsd = marketVal - basis,
                    holdingDays = heldDays,
                    daysToLongTerm = (LONG_TERM_DAYS - heldDays).coerceAtLeast(0)
                )
            }
            .sortedByDescending { it.totalCostBasisUsd }

        val shortTermNet = disposals.filter { !it.isLongTerm }.sumOf { it.gainLossUsd }
        val longTermNet = disposals.filter { it.isLongTerm }.sumOf { it.gainLossUsd }
        val totalProceeds = disposals.sumOf { it.proceedsUsd }
        val totalBasis = disposals.sumOf { it.costBasisUsd }

        return TaxSummaryReport(
            method = method,
            totalProceedsUsd = totalProceeds,
            totalCostBasisUsd = totalBasis,
            netRealizedPnlUsd = shortTermNet + longTermNet,
            shortTermNetUsd = shortTermNet,
            longTermNetUsd = longTermNet,
            totalUnrealizedPnlUsd = openLots.sumOf { it.unrealizedGainLossUsd },
            openCostBasisUsd = openLots.sumOf { it.totalCostBasisUsd },
            washSaleWatchCount = disposals.count { it.washSaleWatch },
            disposals = disposals.sortedByDescending { it.disposedAtMs },
            openLots = openLots
        )
    }

    fun buildTaxReportCsv(report: TaxSummaryReport): String {
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val sb = StringBuilder()
        sb.appendLine("# LG Digital Form 8949 / Tax-Lot Realized Gain-Loss Report")
        sb.appendLine("# Cost Basis Method,${report.method.label}")
        sb.appendLine("# Total Proceeds USD,${"%.2f".format(Locale.US, report.totalProceedsUsd)}")
        sb.appendLine("# Total Cost Basis USD,${"%.2f".format(Locale.US, report.totalCostBasisUsd)}")
        sb.appendLine("# Net Realized Gain/Loss USD,${"%.2f".format(Locale.US, report.netRealizedPnlUsd)}")
        sb.appendLine("# Short-Term Net USD,${"%.2f".format(Locale.US, report.shortTermNetUsd)}")
        sb.appendLine("# Long-Term Net USD,${"%.2f".format(Locale.US, report.longTermNetUsd)}")
        sb.appendLine("# Open Lots Unrealized PnL USD,${"%.2f".format(Locale.US, report.totalUnrealizedPnlUsd)}")
        sb.appendLine("Asset,Description,DateAcquiredUTC,DateSoldUTC,Quantity,ProceedsUSD,CostBasisUSD,GainOrLossUSD,Term,HoldingDays,CostBasisMethod,WashSaleWatch")
        report.disposals.forEach { d ->
            val term = if (d.isLongTerm) "LONG_TERM" else "SHORT_TERM"
            sb.appendLine(
                "${d.symbol},\"${"%.6f".format(Locale.US, d.quantity)} ${d.symbol}\",${isoFmt.format(Date(d.acquiredAtMs))},${isoFmt.format(Date(d.disposedAtMs))},${"%.8f".format(Locale.US, d.quantity)},${"%.2f".format(Locale.US, d.proceedsUsd)},${"%.2f".format(Locale.US, d.costBasisUsd)},${"%.2f".format(Locale.US, d.gainLossUsd)},$term,${d.holdingDays},${d.method.label},${d.washSaleWatch}"
            )
        }
        return sb.toString()
    }
}
