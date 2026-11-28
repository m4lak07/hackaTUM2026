package com.veila.journal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.veila.R
import com.veila.journal.chain.ChainRecord
import com.veila.journal.chain.ChainResult
import com.veila.journal.chain.TimestampRecord
import com.veila.region.Region
import com.veila.region.RegionHeader
import com.veila.region.SafetyNoticeCard
import com.veila.ui.AppScaffold
import java.text.DateFormat
import java.util.Date

/** Read-only list of entries. [entries] is null while loading. */
@Composable
fun JournalScreen(
    entries: List<JournalEntry>?,
    chainEntries: List<ChainRecord>,
    chainStatus: ChainResult?,
    timestampFor: (String) -> TimestampRecord?,
    isDeleted: (String) -> Boolean,
    readContent: (String) -> ByteArray?,
    onNew: () -> Unit,
    onShare: () -> Unit,
    onExport: () -> Unit,
    onDelete: (String) -> Unit,
    onBack: (() -> Unit)? = null,
    onQuickExit: () -> Unit,
) {
    val fmt = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    var confirmDeleteId by remember { mutableStateOf<String?>(null) }
    val isEmpty = entries != null && entries.isEmpty() && chainEntries.isEmpty()
    AppScaffold(stringResource(R.string.journal), onQuickExit, onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onNew, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.journal_new)) }
            NoteText(stringResource(R.string.journal_note))
            if (chainEntries.isNotEmpty()) NoteText(stringResource(R.string.chain_meaning_note))
            if (chainStatus is ChainResult.Failed) {
                ChainFailureBanner(chainStatus)
            }
            if (chainEntries.isNotEmpty()) {
                OutlinedButton(onClick = onExport, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.export_title))
                }
            }
            if (!entries.isNullOrEmpty() || chainEntries.isNotEmpty()) {
                OutlinedButton(onClick = onShare, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.share_title))
                }
            }
            if (isEmpty) Text(stringResource(R.string.journal_empty))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(chainEntries, key = { "chain-" + it.id }) { r ->
                    ChainEntryCard(
                        record = r,
                        fmt = fmt,
                        timestamp = timestampFor(r.id),
                        deleted = isDeleted(r.id),
                        readContent = readContent,
                        onDelete = { confirmDeleteId = r.id },
                    )
                }
                items(entries.orEmpty(), key = { "legacy-" + it.createdAt }) { e -> LegacyEntryCard(e, fmt) }
            }
        }
    }
    confirmDeleteId?.let { id ->
        AlertDialog(
            onDismissRequest = { confirmDeleteId = null },
            title = { Text(stringResource(R.string.chain_delete_title)) },
            text = { Text(stringResource(R.string.chain_delete_warning)) },
            confirmButton = {
                TextButton(onClick = { onDelete(id); confirmDeleteId = null }) { Text(stringResource(R.string.chain_delete_confirm)) }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteId = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun ChainFailureBanner(failure: ChainResult.Failed) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.chain_verify_failed_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.chain_verify_failed, failure.entryId, failure.reason))
        }
    }
}

@Composable
fun NewEntryScreen(
    text: String,
    whereText: String,
    whoText: String,
    withLocation: Boolean,
    saving: Boolean,
    canSave: Boolean,
    region: Region?,
    onTextChange: (String) -> Unit,
    onWhereChange: (String) -> Unit,
    onWhoChange: (String) -> Unit,
    onToggleLocation: (Boolean) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    onQuickExit: () -> Unit,
) {
    AppScaffold(stringResource(R.string.journal_new), onQuickExit, onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RegionHeader(region)
            SafetyNoticeCard()
            Text(stringResource(R.string.entry_note_sub))
            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                label = { Text(stringResource(R.string.journal_text_label)) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp),
            )
            NoteText(stringResource(R.string.journal_keyboard_voice_note))
            OutlinedTextField(
                value = whereText,
                onValueChange = onWhereChange,
                label = { Text(stringResource(R.string.note_where)) },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = whoText,
                onValueChange = onWhoChange,
                label = { Text(stringResource(R.string.note_who)) },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                Modifier.fillMaxWidth().toggleable(value = withLocation, role = Role.Checkbox, onValueChange = onToggleLocation),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = withLocation, onCheckedChange = null)
                Text(stringResource(R.string.journal_add_location), Modifier.padding(start = 8.dp))
            }
            Button(onClick = onSave, enabled = canSave, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(if (saving) R.string.journal_saving else R.string.journal_save))
            }
            NoteText(stringResource(R.string.journal_note))
        }
    }
}

@Composable
private fun NoteText(text: String) = Text(
    text,
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

/** One legacy timeline row - saved before the tamper-evident chain existed, read-only. */
@Composable
private fun LegacyEntryCard(e: JournalEntry, fmt: DateFormat) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(fmt.format(Date(e.createdAt)), style = MaterialTheme.typography.labelMedium)
                Text(entryTypeLabel(e.type), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                if (e.imported) {
                    Text(stringResource(R.string.import_badge), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
                }
            }
            Text(stringResource(R.string.chain_legacy_notice), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (e.text.isNotBlank()) Text(e.text)
            e.happenedAt?.let { SmallLine(it) }
            e.happenedWhere?.let { SmallLine(it) }
            e.whoWasThere?.let { SmallLine(it) }
            e.examPlace?.let { SmallLine(it) }
            e.durationMs?.let { SmallLine(stringResource(R.string.audio_length, formatDuration(it))) }
            if (e.media.isNotEmpty()) {
                val labels = e.media.mapNotNull { it.label }
                SmallLine(if (labels.isNotEmpty()) labels.joinToString(", ") else e.media.size.toString())
            }
            if (e.lat != null && e.lon != null) {
                SmallLine(stringResource(R.string.journal_location_value, e.lat, e.lon))
            }
        }
    }
}

/** One tamper-evident timeline row: time (device + confirmed), type, content or its removal. */
@Composable
private fun ChainEntryCard(
    record: ChainRecord,
    fmt: DateFormat,
    timestamp: TimestampRecord?,
    deleted: Boolean,
    readContent: (String) -> ByteArray?,
    onDelete: () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(formatDeviceTime(fmt, record.deviceTimeIso), style = MaterialTheme.typography.labelMedium)
                Text(entryTypeLabel(record.type), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                if (record.source == com.veila.journal.chain.EntrySource.IMPORTED) {
                    Text(stringResource(R.string.import_badge), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
                }
            }
            Text(
                if (timestamp != null) stringResource(R.string.chain_time_confirmed_at, timestamp.genTimeIso)
                else stringResource(R.string.chain_time_waiting),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            if (deleted) {
                Text(stringResource(R.string.chain_content_removed), style = MaterialTheme.typography.bodySmall)
            } else {
                record.metadata["where"]?.let { SmallLine(it) }
                record.metadata["who"]?.let { SmallLine(it) }
                record.metadata["examWhen"]?.let { SmallLine(it) }
                record.metadata["examPlace"]?.let { SmallLine(it) }
                record.metadata["durationMs"]?.toLongOrNull()?.let { SmallLine(stringResource(R.string.audio_length, formatDuration(it))) }
                if (record.type == EntryType.NOTE) {
                    record.files.firstOrNull { it.label == "text" }
                        ?.let { readContent(it.vaultRef) }
                        ?.let { String(it, Charsets.UTF_8) }
                        ?.takeIf { it.isNotBlank() }
                        ?.let { Text(it) }
                }
                if (record.files.isNotEmpty()) {
                    val labels = record.files.mapNotNull { it.label }
                    SmallLine(if (labels.isNotEmpty()) labels.joinToString(", ") else record.files.size.toString())
                }
                TextButton(onClick = onDelete) { Text(stringResource(R.string.chain_delete_action)) }
            }
        }
    }
}

private fun formatDeviceTime(fmt: DateFormat, deviceTimeIso: String): String =
    runCatching { fmt.format(Date.from(java.time.OffsetDateTime.parse(deviceTimeIso).toInstant())) }.getOrDefault(deviceTimeIso)

@Composable
private fun SmallLine(text: String) = Text(text, style = MaterialTheme.typography.bodySmall)

@Composable
private fun entryTypeLabel(type: EntryType): String = stringResource(
    when (type) {
        EntryType.NOTE -> R.string.timeline_type_note
        EntryType.IMPORT -> R.string.timeline_type_import
        EntryType.PHOTO -> R.string.timeline_type_photo
        EntryType.AUDIO -> R.string.timeline_type_audio
        EntryType.MEDICAL -> R.string.timeline_type_medical
    }
)

private fun formatDuration(ms: Long): String {
    val totalSeconds = ms / 1000
    return String.format(java.util.Locale.US, "%d:%02d", totalSeconds / 60, totalSeconds % 60)
}
