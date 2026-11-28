package com.veila.journal.pdf

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.veila.R
import com.veila.journal.PdfExportState
import com.veila.journal.PdfTarget
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Shows whichever PDF dialog belongs to [state]; nothing for Closed/Ready/Saving. */
@Composable
fun PdfExportDialogs(
    state: PdfExportState,
    onRange: (LocalDate, LocalDate) -> Unit,
    onCreate: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
) {
    when (state) {
        is PdfExportState.Choosing -> PdfRangeDialog(state, onRange, onCreate, onDismiss)
        is PdfExportState.Creating -> PdfProgressDialog(state, onCancel)
        is PdfExportState.Failed -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.pdf_failed_title)) },
            text = { Text(stringResource(R.string.pdf_failed_body)) },
            confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) } },
        )
        else -> Unit
    }
}

/** Period (From/To), the number of entries in it, the not-encrypted warning, Create PDF. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PdfRangeDialog(
    state: PdfExportState.Choosing,
    onRange: (LocalDate, LocalDate) -> Unit,
    onCreate: () -> Unit,
    onDismiss: () -> Unit,
) {
    // Which end of the period is being picked: true = From, false = To, null = none.
    var picking by remember { mutableStateOf<Boolean?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(if (state.target == PdfTarget.DOWNLOAD) R.string.pdf_download_title else R.string.pdf_send_title))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.pdf_period))
                OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.pdf_from, PDF_DATE.format(state.from)))
                }
                OutlinedButton(onClick = { picking = false }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.pdf_to, PDF_DATE.format(state.to)))
                }
                Text(pluralStringResource(R.plurals.pdf_entry_count, state.count, state.count))
                Text(
                    stringResource(R.string.pdf_warning),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onCreate, enabled = state.count > 0) { Text(stringResource(R.string.pdf_create)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
    picking?.let { isFrom ->
        val initial = if (isFrom) state.from else state.to
        val picker = rememberDatePickerState(initialSelectedDateMillis = initial.toUtcMillis())
        DatePickerDialog(
            onDismissRequest = { picking = null },
            confirmButton = {
                TextButton(onClick = {
                    picker.selectedDateMillis?.let { ms ->
                        val day = Instant.ofEpochMilli(ms).atOffset(ZoneOffset.UTC).toLocalDate()
                        if (isFrom) onRange(day, state.to) else onRange(state.from, day)
                    }
                    picking = null
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { picking = null }) { Text(stringResource(R.string.cancel)) } },
        ) { DatePicker(picker) }
    }
}

/** "Creating PDF…", entry/page count, a progress bar and Cancel. Back also cancels. */
@Composable
private fun PdfProgressDialog(state: PdfExportState.Creating, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text(stringResource(R.string.pdf_creating)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    if (state.writingPages) stringResource(R.string.pdf_progress_page, state.done, state.total)
                    else stringResource(R.string.pdf_progress_entry, state.done, state.total)
                )
                val fraction = if (state.total == 0) 0f else state.done.toFloat() / state.total
                // First half: laying out the entries; second half: writing the pages.
                LinearProgressIndicator(
                    progress = { if (state.writingPages) 0.5f + fraction / 2 else fraction / 2 },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) } },
    )
}

private fun LocalDate.toUtcMillis(): Long = atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
