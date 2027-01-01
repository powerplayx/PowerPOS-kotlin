package com.powerpos.mobile.domain

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ReportDateError {
    FROM_FORMAT,
    TO_FORMAT,
    ORDER,
}

/** Validates the editable From/To report dates in the stored yyyy-MM-dd form. */
object ReportDates {
    private val datePattern = Regex("\\d{4}-\\d{2}-\\d{2}")

    fun validate(from: String, to: String): ReportDateError? {
        val start = parse(from.trim()) ?: return ReportDateError.FROM_FORMAT
        val end = parse(to.trim()) ?: return ReportDateError.TO_FORMAT
        if (start.after(end)) return ReportDateError.ORDER
        return null
    }

    private fun parse(value: String): Date? {
        if (!datePattern.matches(value)) return null
        return runCatching {
            val format = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            val parsed = format.parse(value) ?: return@runCatching null
            if (format.format(parsed) == value) parsed else null
        }.getOrNull()
    }
}
