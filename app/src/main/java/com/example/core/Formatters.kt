package com.example.core

import com.example.domain.models.BaseFiatCurrency
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

object Formatters {

    fun formatUsd(value: Double): String = formatWithPrefix(value, "$")

    fun formatFiat(valueUsd: Double, currency: BaseFiatCurrency, usdToCadRate: Double = 1.38): String {
        val converted = when (currency) {
            BaseFiatCurrency.USD -> valueUsd
            BaseFiatCurrency.CAD -> valueUsd * usdToCadRate.coerceAtLeast(0.5)
        }
        return formatWithPrefix(converted, currency.symbolPrefix)
    }

    private fun formatWithPrefix(value: Double, prefix: String): String {
        if (!value.isFinite()) return "${prefix}0.00"
        val absVal = abs(value)
        val sign = if (value < 0) "-" else ""
        return when {
            absVal == 0.0 -> "${prefix}0.00"
            absVal < 0.001 -> "$sign$prefix${"%.7f".format(Locale.US, absVal)}"
            absVal < 1.0 -> "$sign$prefix${"%.4f".format(Locale.US, absVal)}"
            absVal >= 1000.0 -> {
                val nf = NumberFormat.getNumberInstance(Locale.US).apply {
                    minimumFractionDigits = 2
                    maximumFractionDigits = 2
                }
                "$sign$prefix${nf.format(absVal)}"
            }
            else -> "$sign$prefix${"%.2f".format(Locale.US, absVal)}"
        }
    }

    fun formatCompactUsd(value: Double): String {
        if (!value.isFinite()) return "$0.00"
        val absVal = abs(value)
        val sign = if (value < 0) "-" else ""
        return when {
            absVal >= 1_000_000_000_000.0 -> "$sign$${"%.2f".format(Locale.US, absVal / 1_000_000_000_000.0)}T"
            absVal >= 1_000_000_000.0 -> "$sign$${"%.2f".format(Locale.US, absVal / 1_000_000_000.0)}B"
            absVal >= 1_000_000.0 -> "$sign$${"%.2f".format(Locale.US, absVal / 1_000_000.0)}M"
            absVal >= 1_000.0 -> "$sign$${"%.1f".format(Locale.US, absVal / 1_000.0)}K"
            else -> formatUsd(value)
        }
    }

    fun formatPct(value: Double, includeSign: Boolean = true): String {
        if (!value.isFinite()) return "0.00%"
        val prefix = if (includeSign && value > 0) "+" else ""
        return "$prefix${"%.2f".format(Locale.US, value)}%"
    }

    fun formatBps(value: Double): String {
        if (!value.isFinite()) return "0.0 bps"
        val prefix = if (value > 0) "+" else ""
        return "$prefix${"%.1f".format(Locale.US, value)} bps"
    }

    fun formatQty(value: Double): String {
        if (!value.isFinite()) return "0"
        val absVal = abs(value)
        return when {
            absVal >= 100.0 -> "%.2f".format(Locale.US, value)
            absVal >= 1.0 -> "%.4f".format(Locale.US, value)
            else -> "%.6f".format(Locale.US, value)
        }
    }

    fun formatTimeShort(timestampMs: Long): String =
        SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(timestampMs))

    fun formatUtcClock(timestampMs: Long): String {
        val fmt = SimpleDateFormat("HH:mm:ss 'UTC'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date(timestampMs))
    }

    fun formatHourMinute(timestampMs: Long): String =
        SimpleDateFormat("HH:mm", Locale.US).format(Date(timestampMs))
}
