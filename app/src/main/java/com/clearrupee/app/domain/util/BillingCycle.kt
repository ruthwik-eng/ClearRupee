package com.clearrupee.app.domain.util

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class BillingCycleRange(
    val cycleKey: String,
    val startDate: LocalDate,
    val endInclusiveDate: LocalDate,
    val startMillis: Long,
    val endExclusiveMillis: Long,
    val label: String
)

/**
 * Computes custom monthly salary/billing cycles starting on any day from 1 to 31.
 * Days 29–31 automatically clamp to the last day of shorter months (e.g., Feb 28/29),
 * ensuring every calendar day belongs to exactly one cycle with zero gaps or overlaps.
 */
object BillingCycle {

    const val MIN_START_DAY = 1
    const val MAX_START_DAY = 31

    private val shortDayMonthFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
    private val shortDayMonthYearFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

    fun normalizeStartDay(day: Int): Int = day.coerceIn(MIN_START_DAY, MAX_START_DAY)

    fun startDateFor(yearMonth: YearMonth, startDay: Int): LocalDate {
        val clamped = normalizeStartDay(startDay).coerceAtMost(yearMonth.lengthOfMonth())
        return yearMonth.atDay(clamped)
    }

    fun cycleKeyForDate(date: LocalDate, startDay: Int): String {
        val ym = YearMonth.from(date)
        val startForThisMonth = startDateFor(ym, startDay)
        val cycleYm = if (!date.isBefore(startForThisMonth)) ym else ym.minusMonths(1)
        return cycleYm.toString()
    }

    fun cycleKeyForMillis(
        millis: Long,
        startDay: Int,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val date = Instant.ofEpochMilli(millis).atZone(zoneId).toLocalDate()
        return cycleKeyForDate(date, startDay)
    }

    fun currentCycleKey(
        startDay: Int,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String = cycleKeyForDate(LocalDate.now(zoneId), startDay)

    fun rangeForKey(
        cycleKey: String,
        startDay: Int,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): BillingCycleRange {
        val safeDay = normalizeStartDay(startDay)
        val ym = YearMonth.parse(cycleKey)
        val startDate = startDateFor(ym, safeDay)
        val nextStartDate = startDateFor(ym.plusMonths(1), safeDay)
        val endInclusive = nextStartDate.minusDays(1)

        val startMillis = startDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endExclusiveMillis = nextStartDate.atStartOfDay(zoneId).toInstant().toEpochMilli()

        val label = if (safeDay == 1) {
            InrFormatter.formatMonthDisplay(cycleKey)
        } else if (startDate.year == endInclusive.year) {
            "${startDate.format(shortDayMonthFormatter)} – ${endInclusive.format(shortDayMonthFormatter)}"
        } else {
            "${startDate.format(shortDayMonthFormatter)} – ${endInclusive.format(shortDayMonthYearFormatter)}"
        }

        return BillingCycleRange(
            cycleKey = cycleKey,
            startDate = startDate,
            endInclusiveDate = endInclusive,
            startMillis = startMillis,
            endExclusiveMillis = endExclusiveMillis,
            label = label
        )
    }

    fun formatOrdinalDay(day: Int): String {
        val safe = normalizeStartDay(day)
        val suffix = when {
            safe in 11..13 -> "th"
            safe % 10 == 1 -> "st"
            safe % 10 == 2 -> "nd"
            safe % 10 == 3 -> "rd"
            else -> "th"
        }
        return if (safe == 31) "31st (Last)" else "$safe$suffix"
    }
}
