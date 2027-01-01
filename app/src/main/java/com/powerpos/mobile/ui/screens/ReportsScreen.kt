package com.powerpos.mobile.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.powerpos.mobile.domain.ReportDateError
import com.powerpos.mobile.domain.ReportDates
import com.powerpos.mobile.ui.AppUiState
import com.powerpos.mobile.ui.PosViewModel
import com.powerpos.mobile.ui.components.ReportHtmlPreview
import com.powerpos.mobile.ui.i18n.Text

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportsScreen(state: AppUiState, viewModel: PosViewModel, modifier: Modifier = Modifier) {
    val report = state.report
    var fromText by remember { mutableStateOf(state.reportFrom) }
    var toText by remember { mutableStateOf(state.reportTo) }
    var dateError by remember { mutableStateOf<ReportDateError?>(null) }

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
            OutlinedTextField(
                value = fromText,
                onValueChange = {
                    fromText = it
                    dateError = null
                },
                label = { Text("From date") },
                placeholder = { Text("YYYY-MM-DD") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Ascii,
                    imeAction = ImeAction.Next,
                ),
                modifier = Modifier.width(132.dp),
            )
            OutlinedTextField(
                value = toText,
                onValueChange = {
                    toText = it
                    dateError = null
                },
                label = { Text("To date") },
                placeholder = { Text("YYYY-MM-DD") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Ascii,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { showReport() }),
                modifier = Modifier.width(132.dp),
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
}
