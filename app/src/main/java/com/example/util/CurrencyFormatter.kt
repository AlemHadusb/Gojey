package com.example.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

object CurrencyFormatter {

    private val symbols = DecimalFormatSymbols(Locale.US)

    fun formatEtb(minorUnits: Long): String {
        val df = DecimalFormat("#,##0.00", symbols)
        val major = minorUnits / 100.0
        return "${df.format(major)} ETB"
    }

    fun parseEtbToMinor(raw: String): Long? {
        val cleaned = raw.trim()
            .replace("ETB", "", ignoreCase = true)
            .replace(",", "")
            .trim()
        if (cleaned.isEmpty()) return null
        val parsed = cleaned.toDoubleOrNull() ?: return null
        if (parsed.isNaN() || parsed.isInfinite()) return null
        return (parsed * 100.0).roundToLong()
    }

    fun formatDate(epochMillis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date(epochMillis))
    }

    fun formatDateTime(epochMillis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        return sdf.format(Date(epochMillis))
    }

    fun formatFileDate(epochMillis: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy_MM_dd", Locale.US)
        return sdf.format(Date(epochMillis))
    }
}
