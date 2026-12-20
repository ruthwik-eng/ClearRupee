package com.clearrupee.app.domain

import com.clearrupee.app.domain.util.BillingCycle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class BillingCycleTest {

    private val zoneId: ZoneId = ZoneId.of("Asia/Kolkata")

    @Test
    fun startDayOneReturnsCalendarMonthAndExactRange() {
        assertEquals("2026-12", BillingCycle.cycleKeyForDate(LocalDate.of(2026, 12, 1), 1))
        assertEquals("2026-12", BillingCycle.cycleKeyForDate(LocalDate.of(2026, 12, 15), 1))
        assertEquals("2026-12", BillingCycle.cycleKeyForDate(LocalDate.of(2026, 12, 31), 1))

        val range = BillingCycle.rangeForKey("2026-12", 1, zoneId)
        val expectedStart = LocalDate.of(2026, 12, 1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val expectedEndExclusive = LocalDate.of(2027, 1, 1).atStartOfDay(zoneId).toInstant().toEpochMilli()

        assertEquals("2026-12", range.cycleKey)
        assertEquals("December 2026", range.label)
        assertEquals(LocalDate.of(2026, 12, 1), range.startDate)
        assertEquals(LocalDate.of(2026, 12, 31), range.endInclusiveDate)
        assertEquals(expectedStart, range.startMillis)
        assertEquals(expectedEndExclusive, range.endExclusiveMillis)
        assertEquals("2026-12", BillingCycle.cycleKeyForMillis(range.startMillis, 1, zoneId))
        assertEquals("2026-12", BillingCycle.cycleKeyForMillis(range.endExclusiveMillis - 1L, 1, zoneId))
        assertEquals("2027-01", BillingCycle.cycleKeyForMillis(range.endExclusiveMillis, 1, zoneId))
    }

    @Test
    fun startDayTwentySplitsDecemberAndCrossesYearContiguously() {
        assertEquals("2026-11", BillingCycle.cycleKeyForDate(LocalDate.of(2026, 12, 19), 20))
        assertEquals("2026-12", BillingCycle.cycleKeyForDate(LocalDate.of(2026, 12, 20), 20))
        assertEquals("2026-12", BillingCycle.cycleKeyForDate(LocalDate.of(2026, 12, 21), 20))

        val novRange = BillingCycle.rangeForKey("2026-11", 20, zoneId)
        val decRange = BillingCycle.rangeForKey("2026-12", 20, zoneId)

        assertEquals("20 Nov – 19 Dec", novRange.label)
        assertEquals(LocalDate.of(2026, 11, 20), novRange.startDate)
        assertEquals(LocalDate.of(2026, 12, 19), novRange.endInclusiveDate)

        assertEquals("20 Dec – 19 Jan 2027", decRange.label)
        assertEquals(LocalDate.of(2026, 12, 20), decRange.startDate)
        assertEquals(LocalDate.of(2027, 1, 19), decRange.endInclusiveDate)

        assertTrue(novRange.startMillis < novRange.endExclusiveMillis)
        assertTrue(decRange.startMillis < decRange.endExclusiveMillis)
        assertEquals(novRange.endExclusiveMillis, decRange.startMillis)
        assertEquals("2026-11", BillingCycle.cycleKeyForMillis(decRange.startMillis - 1L, 20, zoneId))
        assertEquals("2026-12", BillingCycle.cycleKeyForMillis(decRange.startMillis, 20, zoneId))
    }

    @Test
    fun startDayThirtyOneClampsInNonLeapFebruary2026() {
        assertEquals("2026-01", BillingCycle.cycleKeyForDate(LocalDate.of(2026, 1, 31), 31))
        assertEquals("2026-01", BillingCycle.cycleKeyForDate(LocalDate.of(2026, 2, 27), 31))
        assertEquals("2026-02", BillingCycle.cycleKeyForDate(LocalDate.of(2026, 2, 28), 31))
        assertEquals("2026-02", BillingCycle.cycleKeyForDate(LocalDate.of(2026, 3, 30), 31))
        assertEquals("2026-03", BillingCycle.cycleKeyForDate(LocalDate.of(2026, 3, 31), 31))

        val janRange = BillingCycle.rangeForKey("2026-01", 31, zoneId)
        val febRange = BillingCycle.rangeForKey("2026-02", 31, zoneId)
        val marRange = BillingCycle.rangeForKey("2026-03", 31, zoneId)

        assertEquals(LocalDate.of(2026, 1, 31), janRange.startDate)
        assertEquals(LocalDate.of(2026, 2, 27), janRange.endInclusiveDate)
        assertEquals("31 Jan – 27 Feb", janRange.label)

        assertEquals(LocalDate.of(2026, 2, 28), febRange.startDate)
        assertEquals(LocalDate.of(2026, 3, 30), febRange.endInclusiveDate)
        assertEquals("28 Feb – 30 Mar", febRange.label)

        assertEquals(LocalDate.of(2026, 3, 31), marRange.startDate)

        assertEquals(janRange.endExclusiveMillis, febRange.startMillis)
        assertEquals(febRange.endExclusiveMillis, marRange.startMillis)
        assertEquals("2026-01", BillingCycle.cycleKeyForMillis(febRange.startMillis - 1L, 31, zoneId))
        assertEquals("2026-02", BillingCycle.cycleKeyForMillis(febRange.startMillis, 31, zoneId))
        assertEquals("2026-02", BillingCycle.cycleKeyForMillis(marRange.startMillis - 1L, 31, zoneId))
        assertEquals("2026-03", BillingCycle.cycleKeyForMillis(marRange.startMillis, 31, zoneId))
    }

    @Test
    fun formatsOrdinalDaysCorrectly() {
        assertEquals("1st", BillingCycle.formatOrdinalDay(1))
        assertEquals("2nd", BillingCycle.formatOrdinalDay(2))
        assertEquals("3rd", BillingCycle.formatOrdinalDay(3))
        assertEquals("11th", BillingCycle.formatOrdinalDay(11))
        assertEquals("12th", BillingCycle.formatOrdinalDay(12))
        assertEquals("13th", BillingCycle.formatOrdinalDay(13))
        assertEquals("20th", BillingCycle.formatOrdinalDay(20))
        assertEquals("21st", BillingCycle.formatOrdinalDay(21))
        assertEquals("31st (Last)", BillingCycle.formatOrdinalDay(31))
    }
}
