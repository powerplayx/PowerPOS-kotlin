package com.powerpos.mobile.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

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
}
