package com.clearrupee.app.domain.util

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object InrFormatter {

    private val monthDisplayFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
    private val dateHeaderFormatter = DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", Locale.ENGLISH)
    private val shortDateFormatter = DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH)
    private val isoDateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ENGLISH)
    private val timeFormatter = DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH)

    /**
     * Formats integer paise in strict Indian numbering (e.g. 12450000L -> "₹1,24,500",
     * 125050L -> "₹1,250.50").
     */
    fun formatPaise(
        amountPaise: Long,
        showDecimalsWhenNonZero: Boolean = true,
        masked: Boolean = false
    ): String {
        if (masked) return "₹ •••••"
        val isNegative = amountPaise < 0L
        val absPaise = abs(amountPaise)
        val rupees = absPaise / 100L
        val paise = absPaise % 100L

        val formattedRupees = formatIndianInteger(rupees)
        val decimalSuffix = if (showDecimalsWhenNonZero && paise > 0L) {
            "." + paise.toString().padStart(2, '0')
        } else {
            ""
        }
        val sign = if (isNegative) "-" else ""
        return "${sign}₹$formattedRupees$decimalSuffix"
    }

    /**
     * Formats integer paise as a plain decimal INR string for CSV export (e.g. "1250.50").
     */
    fun formatPaisePlainDecimal(amountPaise: Long): String {
        val isNegative = amountPaise < 0L
        val absPaise = abs(amountPaise)
        val rupees = absPaise / 100L
        val paise = absPaise % 100L
        val sign = if (isNegative) "-" else ""
        return "$sign$rupees.${paise.toString().padStart(2, '0')}"
    }

    /**
     * Converts a user-entered INR string (e.g. "1,250.50", "₹20", "499") to positive Long paise.
     * Returns null if invalid or <= 0.
     */
    fun parseRupeesToPaise(raw: String): Long? {
        val cleaned = raw
            .replace("₹", "")
            .replace(",", "")
            .replace("INR", "", ignoreCase = true)
            .replace("Rs.", "", ignoreCase = true)
            .replace("Rs", "", ignoreCase = true)
            .trim()
        if (cleaned.isEmpty()) return null
        val value = cleaned.toDoubleOrNull() ?: return null
        if (!value.isFinite() || value <= 0.0) return null
        val paise = (value * 100.0).roundToLong()
        return if (paise > 0L) paise else null
    }

    fun formatIndianInteger(value: Long): String {
        val digits = abs(value).toString()
        if (digits.length <= 3) return digits
        val lastThree = digits.takeLast(3)
        val remaining = digits.dropLast(3)
        val groupedRemaining = remaining.reversed().chunked(2).joinToString(",").reversed()
        return "$groupedRemaining,$lastThree"
    }

    fun currentMonthKey(zoneId: ZoneId = ZoneId.systemDefault()): String =
        YearMonth.now(zoneId).toString()

    fun monthKeyFromMillis(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        YearMonth.from(Instant.ofEpochMilli(millis).atZone(zoneId)).toString()

    fun shiftMonthKey(monthKey: String, deltaMonths: Long): String =
        YearMonth.parse(monthKey).plusMonths(deltaMonths).toString()

    fun formatMonthDisplay(monthKey: String): String =
        YearMonth.parse(monthKey).format(monthDisplayFormatter)

    fun formatDateHeader(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val date = Instant.ofEpochMilli(millis).atZone(zoneId).toLocalDate()
        val today = LocalDate.now(zoneId)
        return when (date) {
            today -> "Today · ${date.format(shortDateFormatter)}"
            today.minusDays(1) -> "Yesterday · ${date.format(shortDateFormatter)}"
            else -> date.format(dateHeaderFormatter)
        }
    }

    fun formatShortDate(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(millis).atZone(zoneId).toLocalDate().format(shortDateFormatter)

    fun formatTime12h(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(millis).atZone(zoneId).toLocalTime().format(timeFormatter)

    fun formatIsoDate(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(millis).atZone(zoneId).toLocalDate().format(isoDateFormatter)

    fun localDateFromMillis(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(millis).atZone(zoneId).toLocalDate()
}
