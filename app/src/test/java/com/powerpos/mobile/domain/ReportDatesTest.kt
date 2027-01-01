package com.powerpos.mobile.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.TimeZone

class ReportDatesTest {
    @Test
    fun acceptsInclusiveIsoDateRangesAndTrimmedInput() {
        assertNull(ReportDates.validate("2027-01-01", "2027-01-01"))
        assertNull(ReportDates.validate("2027-01-01", "2027-01-31"))
        assertNull(ReportDates.validate(" 2027-01-01 ", " 2027-01-31 "))
        assertNull(ReportDates.validate("2024-02-29", "2024-02-29"))
    }

    @Test
    fun rejectsMalformedOrImpossibleDates() {
        assertEquals(ReportDateError.FROM_FORMAT, ReportDates.validate("", "2027-01-01"))
        assertEquals(ReportDateError.FROM_FORMAT, ReportDates.validate("2027-1-1", "2027-01-01"))
        assertEquals(ReportDateError.FROM_FORMAT, ReportDates.validate("2025-02-29", "2027-01-01"))
        assertEquals(ReportDateError.FROM_FORMAT, ReportDates.validate("not-a-date", "2027-01-01"))
        assertEquals(ReportDateError.TO_FORMAT, ReportDates.validate("2027-01-01", "2027-02-30"))
    }

    @Test
    fun rejectsARangeWhereTheFromDateComesAfterTheToDate() {
        assertEquals(ReportDateError.ORDER, ReportDates.validate("2027-01-02", "2027-01-01"))
    }

    @Test
    fun calendarPartsAndIsoDatesRoundTrip() {
        for (value in listOf("2026-01-01", "2026-12-31", "2027-01-01", "2024-02-29")) {
            val parts = ReportDates.parts(value)!!
            assertEquals(value, ReportDates.iso(parts.year, parts.month, parts.day))
        }
        assertEquals(ReportDateParts(2027, 1, 1), ReportDates.parts("2027-01-01"))
        assertEquals("2024-02-29", ReportDates.iso(2024, 2, 29))
        assertNull(ReportDates.parts(""))
        assertNull(ReportDates.parts("2024-02-30"))
        assertNull(ReportDates.parts("2027-1-1"))
    }

    @Test
    fun calendarGridUsesMondayFirstColumnsAndMonthLengths() {
        assertEquals(4, ReportDates.firstWeekdayMondayBased(2027, 1)) // Friday
        assertEquals(0, ReportDates.firstWeekdayMondayBased(2027, 2)) // Monday
        assertEquals(1, ReportDates.firstWeekdayMondayBased(2026, 12)) // Tuesday
        assertEquals(29, ReportDates.daysInMonth(2024, 2))
        assertEquals(28, ReportDates.daysInMonth(2025, 2))
        assertEquals(31, ReportDates.daysInMonth(2026, 1))
        assertEquals(30, ReportDates.daysInMonth(2026, 4))
    }

    @Test
    fun monthNavigationCrossesYearBoundaries() {
        assertEquals(ReportMonth(2026, 1), ReportDates.shiftMonth(2027, 1, -12))
        assertEquals(ReportMonth(2027, 1), ReportDates.shiftMonth(2026, 1, 12))
        assertEquals(ReportMonth(2026, 12), ReportDates.shiftMonth(2027, 1, -1))
        assertEquals(ReportMonth(2027, 1), ReportDates.shiftMonth(2026, 12, 1))
        assertEquals(ReportMonth(2025, 12), ReportDates.shiftMonth(2027, 2, -14))
    }

    @Test
    fun todayUsesTheLocalCalendarDate() {
        val noonInBangkok = 1_798_779_600_000L // 2027-01-01 12:00 in Asia/Bangkok
        val previousTimezone = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Bangkok"))
            assertEquals(ReportDateParts(2027, 1, 1), ReportDates.todayParts(noonInBangkok))
        } finally {
            TimeZone.setDefault(previousTimezone)
        }
    }
}
