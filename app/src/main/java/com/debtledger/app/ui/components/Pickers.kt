package com.debtledger.app.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.debtledger.app.R
import com.debtledger.app.ui.theme.Spacing
import com.debtledger.app.ui.util.Period
import com.debtledger.app.ui.util.PeriodSel
import com.debtledger.app.ui.util.periodSel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private fun LocalDate.toMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
private fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDatePickerDialog(initial: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initial.toMillis())
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { state.selectedDateMillis?.let { onPick(it.toLocalDate()) } }) {
                Text(stringResource(R.string.ok))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    ) { DatePicker(state) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateRangeDialog(from: LocalDate, to: LocalDate, onPick: (LocalDate, LocalDate) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDateRangePickerState(
        initialSelectedStartDateMillis = from.toMillis(),
        initialSelectedEndDateMillis = to.toMillis(),
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = state.selectedStartDateMillis != null && state.selectedEndDateMillis != null,
                onClick = {
                    val s = state.selectedStartDateMillis
                    val e = state.selectedEndDateMillis
                    if (s != null && e != null) onPick(s.toLocalDate(), e.toLocalDate())
                },
            ) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    ) { DateRangePicker(state, modifier = Modifier.height(500.dp), showModeToggle = false) }
}

@Composable
fun PeriodSelector(sel: PeriodSel, onChange: (PeriodSel) -> Unit, modifier: Modifier = Modifier) {
    var showRange by remember { mutableStateOf(false) }
    val items = listOf(
        Period.DAY to R.string.period_day,
        Period.WEEK to R.string.period_week,
        Period.MONTH to R.string.period_month,
        Period.CUSTOM to R.string.period_custom,
    )
    Row(
        modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        items.forEach { (p, res) ->
            AppChip(
                label = stringResource(res),
                selected = sel.period == p,
                onClick = { if (p == Period.CUSTOM) showRange = true else onChange(periodSel(p)) },
            )
        }
    }
    if (showRange) {
        DateRangeDialog(
            from = sel.from, to = sel.to,
            onPick = { f, t -> onChange(PeriodSel(Period.CUSTOM, f, t)); showRange = false },
            onDismiss = { showRange = false },
        )
    }
}
