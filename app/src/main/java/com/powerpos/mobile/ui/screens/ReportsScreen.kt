package com.powerpos.mobile.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.KeyboardDoubleArrowLeft
import androidx.compose.material.icons.outlined.KeyboardDoubleArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.powerpos.mobile.domain.ReportDateError
import com.powerpos.mobile.domain.ReportDates
import com.powerpos.mobile.ui.AppUiState
import com.powerpos.mobile.ui.PosViewModel
import com.powerpos.mobile.ui.components.ReportHtmlPreview
import com.powerpos.mobile.ui.i18n.LocalAppStrings
import com.powerpos.mobile.ui.i18n.Text
import java.text.DateFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

private enum class ReportDateField { FROM, TO }
private const val MIN_CALENDAR_YEAR = 1900
private const val MAX_CALENDAR_YEAR = 2100
private val UTC = TimeZone.getTimeZone("UTC")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportsScreen(state: AppUiState, viewModel: PosViewModel, modifier: Modifier = Modifier) {
    val report = state.report
    var fromText by remember { mutableStateOf(state.reportFrom) }
    var toText by remember { mutableStateOf(state.reportTo) }
    var dateError by remember { mutableStateOf<ReportDateError?>(null) }
    var dateField by remember { mutableStateOf<ReportDateField?>(null) }

    LaunchedEffect(state.reportFrom, state.reportTo) {
        fromText = state.reportFrom
        toText = state.reportTo
        dateError = null
    }

    fun showReport() {
        val from = fromText.trim()
        val to = toText.trim()
        val error = ReportDates.validate(from, to)
        dateError = error
        if (error == null) {
            viewModel.loadCustomReport(from, to)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ReportDateButton(
                label = "From date",
                value = fromText,
                onClick = { dateField = ReportDateField.FROM },
            )
            ReportDateButton(
                label = "To date",
                value = toText,
                onClick = { dateField = ReportDateField.TO },
            )
            Button(
                onClick = { showReport() },
                enabled = !state.reportLoading,
                shape = RoundedCornerShape(13.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Text("Show report")
            }
            FilterChip(selected = state.reportPreset == "today", onClick = viewModel::loadTodayReport, label = { Text("Today") })
            FilterChip(selected = state.reportPreset == "7days", onClick = viewModel::loadLast7Report, label = { Text("Last 7 days") })
            FilterChip(selected = state.reportPreset == "month", onClick = viewModel::loadMonthReport, label = { Text("This month") })
        }
        if (dateError != null) {
            val message = when (dateError) {
                ReportDateError.FROM_FORMAT -> "Enter the From date as YYYY-MM-DD."
                ReportDateError.TO_FORMAT -> "Enter the To date as YYYY-MM-DD."
                ReportDateError.ORDER -> "From date must be on or before To date."
                null -> ""
            }
            Text(
                message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 18.dp),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 18.dp),
        ) {
            if (report == null) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(30.dp), strokeWidth = 3.dp)
                    Text(
                        "Calculating the report…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    ReportHtmlPreview(
                        report = report,
                        shop = state.shop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(18.dp)),
                    )
                }
                if (state.reportLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                            .size(22.dp),
                        strokeWidth = 2.5.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }

    dateField?.let { field ->
        ReportCalendarDialog(
            title = if (field == ReportDateField.FROM) "From date" else "To date",
            initialDate = if (field == ReportDateField.FROM) fromText else toText,
            locale = Locale.forLanguageTag(state.language.key),
            onDismiss = { dateField = null },
            onConfirm = { selectedDate ->
                if (field == ReportDateField.FROM) fromText = selectedDate else toText = selectedDate
                dateError = null
                dateField = null
            },
        )
    }
}

@Composable
private fun ReportCalendarDialog(
    title: String,
    initialDate: String,
    locale: Locale,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val initial = remember(initialDate) { ReportDates.parts(initialDate) ?: ReportDates.todayParts() }
    var selectedDate by remember(initialDate) {
        mutableStateOf(ReportDates.iso(initial.year, initial.month, initial.day))
    }
    var displayedYear by remember(initialDate) { mutableStateOf(initial.year) }
    var displayedMonth by remember(initialDate) { mutableStateOf(initial.month) }
    val today = remember {
        val parts = ReportDates.todayParts()
        ReportDates.iso(parts.year, parts.month, parts.day)
    }
    val strings = LocalAppStrings.current
    val weekdayLabels = remember(locale) {
        val symbols = DateFormatSymbols(locale)
        listOf(
            Calendar.MONDAY,
            Calendar.TUESDAY,
            Calendar.WEDNESDAY,
            Calendar.THURSDAY,
            Calendar.FRIDAY,
            Calendar.SATURDAY,
            Calendar.SUNDAY,
        ).map { symbols.shortWeekdays[it].orEmpty() }
    }
    val daysInMonth = ReportDates.daysInMonth(displayedYear, displayedMonth)
    val firstWeekday = ReportDates.firstWeekdayMondayBased(displayedYear, displayedMonth)
    val monthTitle = calendarMonthTitle(displayedYear, displayedMonth, locale)
    val canPreviousYear = displayedYear > MIN_CALENDAR_YEAR
    val canNextYear = displayedYear < MAX_CALENDAR_YEAR
    val canPreviousMonth = displayedYear > MIN_CALENDAR_YEAR || displayedMonth > 1
    val canNextMonth = displayedYear < MAX_CALENDAR_YEAR || displayedMonth < 12

    fun moveMonth(delta: Int) {
        val moved = ReportDates.shiftMonth(displayedYear, displayedMonth, delta)
        displayedYear = moved.year
        displayedMonth = moved.month
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp,
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                    Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            Text(
                selectedDate,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { moveMonth(-12) },
                enabled = canPreviousYear,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    Icons.Outlined.KeyboardDoubleArrowLeft,
                    contentDescription = strings.t("Previous year"),
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(
                onClick = { moveMonth(-1) },
                enabled = canPreviousMonth,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    Icons.Outlined.KeyboardArrowLeft,
                    contentDescription = strings.t("Previous month"),
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                monthTitle,
                style = MaterialTheme.typography.titleSmall,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = { moveMonth(1) },
                enabled = canNextMonth,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    Icons.Outlined.KeyboardArrowRight,
                    contentDescription = strings.t("Next month"),
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(
                onClick = { moveMonth(12) },
                enabled = canNextYear,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    Icons.Outlined.KeyboardDoubleArrowRight,
                    contentDescription = strings.t("Next year"),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            weekdayLabels.forEach { label ->
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        repeat(6) { row ->
            Row(modifier = Modifier.fillMaxWidth()) {
                for (column in 0..6) {
                    val day = row * 7 + column - firstWeekday + 1
                    if (day in 1..daysInMonth) {
                        val value = ReportDates.iso(displayedYear, displayedMonth, day)
                        CalendarDay(
                            day = day,
                            selected = value == selectedDate,
                            today = value == today,
                            onClick = { selectedDate = value },
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        Spacer(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp),
                        )
                    }
                }
            }
        }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text("Cancel")
                        }
                        TextButton(onClick = { onConfirm(selectedDate) }) {
                            Text("Done")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDay(
    day: Int,
    selected: Boolean,
    today: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(40.dp)
            .padding(2.dp)
            .clip(CircleShape)
            .background(
                when {
                    selected -> MaterialTheme.colorScheme.primary
                    today -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                    else -> Color.Transparent
                },
            )
            .clickable(onClick = onClick),
    ) {
        Text(
            day.toString(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected || today) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

private fun calendarMonthTitle(year: Int, month: Int, locale: Locale): String {
    val calendar = Calendar.getInstance(UTC).apply {
        clear()
        set(year, month - 1, 1)
    }
    val monthName = SimpleDateFormat("MMM", locale).apply { timeZone = UTC }.format(calendar.time)
    return "$monthName $year"
}

@Composable
private fun ReportDateButton(
    label: String,
    value: String,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        modifier = Modifier.width(132.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Text(
                value.ifBlank { "—" },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(4.dp))
        Icon(
            Icons.Outlined.CalendarMonth,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
    }
}
