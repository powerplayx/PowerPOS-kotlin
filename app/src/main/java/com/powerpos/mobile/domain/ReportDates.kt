package com.powerpos.mobile.domain

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class ReportDateParts(val year: Int, val month: Int, val day: Int)
data class ReportMonth(val year: Int, val month: Int)

enum class ReportDateError {
    FROM_FORMAT,
    TO_FORMAT,
    ORDER,
}

/** Validates and converts the From/To report dates in their stored yyyy-MM-dd form. */
object ReportDates {
    private val datePattern = Regex("\\d{4}-\\d{2}-\\d{2}")
    private val utc = TimeZone.getTimeZone("UTC")

    fun validate(from: String, to: String): ReportDateError? {
        val start = parse(from.trim()) ?: return ReportDateError.FROM_FORMAT
        val end = parse(to.trim()) ?: return ReportDateError.TO_FORMAT
        if (start.after(end)) return ReportDateError.ORDER
        return null
    }

    fun parts(value: String): ReportDateParts? {
        val date = parse(value.trim()) ?: return null
        val calendar = Calendar.getInstance(utc).apply { time = date }
        return ReportDateParts(
            year = calendar.get(Calendar.YEAR),
            month = calendar.get(Calendar.MONTH) + 1,
            day = calendar.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun iso(year: Int, month: Int, day: Int): String =
        String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

    fun todayParts(nowMillis: Long = System.currentTimeMillis()): ReportDateParts {
        val calendar = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return ReportDateParts(
            year = calendar.get(Calendar.YEAR),
            month = calendar.get(Calendar.MONTH) + 1,
            day = calendar.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun daysInMonth(year: Int, month: Int): Int {
        val calendar = Calendar.getInstance(utc).apply {
            clear()
            set(year, month - 1, 1)
        }
        return calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    /** Monday is 0 and Sunday is 6, matching the report calendar's weekday columns. */
    fun firstWeekdayMondayBased(year: Int, month: Int): Int {
        val calendar = Calendar.getInstance(utc).apply {
            clear()
            set(year, month - 1, 1)
        }
        return (calendar.get(Calendar.DAY_OF_WEEK) + 5) % 7
    }

    fun shiftMonth(year: Int, month: Int, deltaMonths: Int): ReportMonth {
        val calendar = Calendar.getInstance(utc).apply {
            clear()
            set(year, month - 1, 1)
            add(Calendar.MONTH, deltaMonths)
        }
        return ReportMonth(calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH) + 1)
    }

    private fun dateFormat(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            isLenient = false
            timeZone = utc
        }

    private fun parse(value: String): Date? {
        if (!datePattern.matches(value)) return null
        return runCatching {
            val format = dateFormat()
            val parsed = format.parse(value) ?: return@runCatching null
            if (format.format(parsed) == value) parsed else null
        }.getOrNull()
    }
}
