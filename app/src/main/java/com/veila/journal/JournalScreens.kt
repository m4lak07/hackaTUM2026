package com.veila.journal

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import com.veila.ui.PressCard
import com.veila.journal.pdf.PdfExportDialogs
import androidx.compose.material3.OutlinedIconButton
import java.time.LocalDate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import com.veila.ui.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.veila.ui.TextButton
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.veila.ui.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.veila.R
import com.veila.journal.chain.ChainRecord
import com.veila.journal.chain.ChainResult
import com.veila.journal.chain.EntrySource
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
    pdfState: PdfExportState,
    onPdfDownload: () -> Unit,
    onPdfSend: () -> Unit,
    onPdfRange: (LocalDate, LocalDate) -> Unit,
    onPdfCreate: () -> Unit,
    onPdfCancel: () -> Unit,
    onPdfDismiss: () -> Unit,
    onDelete: (String) -> Unit,
    onBack: (() -> Unit)? = null,
    onQuickExit: () -> Unit,
) {
    val fmt = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    var confirmDeleteId by remember { mutableStateOf<String?>(null) }
    val legacyEntries = entries.orEmpty()
    val isEmpty = entries != null && entries.isEmpty() && chainEntries.isEmpty()
    AppScaffold(stringResource(R.string.journal), onQuickExit, onBack) { padding ->
        // One scrolling list for the whole page: the buttons and notes scroll away upwards, so the
        // history gets the full screen instead of the space left under them.
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
        ) {
            item {
                Column(Modifier.padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = onNew, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.journal_new)) }
                    NoteText(stringResource(R.string.journal_note))
                    if (chainEntries.isNotEmpty()) NoteText(stringResource(R.string.chain_meaning_note))
                    if (chainStatus is ChainResult.Failed) {
                        ChainFailureBanner(chainStatus)
                    }
                    // "History" on the left, the journal-as-PDF buttons (Download, Send) on the right.
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(R.string.journal_history_title),
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier.weight(1f),
                        )
                        if (!entries.isNullOrEmpty() || chainEntries.isNotEmpty()) {
                            OutlinedIconButton(onClick = onPdfDownload) {
                                Icon(painterResource(R.drawable.ic_download), stringResource(R.string.pdf_download_cd), Modifier.size(20.dp))
                            }
                            OutlinedIconButton(onClick = onPdfSend) {
                                Icon(painterResource(R.drawable.ic_share), stringResource(R.string.pdf_send_cd), Modifier.size(20.dp))
                            }
                        }
                    }
                    if (isEmpty) Text(stringResource(R.string.journal_empty))
                }
            }
            // One continuous timeline line runs across both groups below - chain entries (newest)
            // then legacy entries - so isFirst/isLast are computed against the combined sequence,
            // not per group, otherwise the line would visibly break where the groups meet.
            itemsIndexed(chainEntries, key = { _, r -> "chain-" + r.id }) { index, r ->
                ChainEntryCard(
                    record = r,
                    fmt = fmt,
                    timestamp = timestampFor(r.id),
                    deleted = isDeleted(r.id),
                    readContent = readContent,
                    onDelete = { confirmDeleteId = r.id },
                    isFirst = index == 0,
                    isLast = index == chainEntries.lastIndex && legacyEntries.isEmpty(),
                )
            }
            itemsIndexed(legacyEntries, key = { _, e -> "legacy-" + e.createdAt }) { index, e ->
                LegacyEntryCard(
                    e = e,
                    fmt = fmt,
                    isFirst = index == 0 && chainEntries.isEmpty(),
                    isLast = index == legacyEntries.lastIndex,
                )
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
    PdfExportDialogs(pdfState, onPdfRange, onPdfCreate, onPdfCancel, onPdfDismiss)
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

/**
 * One row of the journal timeline: a vertical line through a type icon on the left (connecting to
 * the row above/below, so the whole list reads as one continuous history), and the entry's own
 * content on the right. [isFirst]/[isLast] trim the line to the icon's centre at the very top/
 * bottom of the combined list, so it never dangles past the first or last entry.
 */
@Composable
private fun TimelineRow(
    icon: Int,
    isFirst: Boolean,
    isLast: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    val lineColor = MaterialTheme.colorScheme.outlineVariant
    // The icon circle sits at a fixed offset from the lane's top (not the lane's vertical centre -
    // the lane's height is the whole row's height, which is usually much taller than the icon).
    // isFirst/isLast must stop the line exactly at that same offset, or it dangles short of the
    // very first/last icon instead of touching it.
    val iconTopPadding = 10.dp
    val iconSize = 36.dp
    val iconCenterOffset = iconTopPadding + iconSize / 2
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Box(Modifier.width(48.dp).fillMaxHeight()) {
            Canvas(Modifier.fillMaxSize()) {
                val x = size.width / 2
                val centerY = iconCenterOffset.toPx()
                val top = if (isFirst) centerY else 0f
                val bottom = if (isLast) centerY else size.height
                if (bottom > top) {
                    drawLine(lineColor, Offset(x, top), Offset(x, bottom), strokeWidth = 4f, cap = StrokeCap.Round)
                }
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = iconTopPadding).size(iconSize),
            ) {
                Icon(
                    painterResource(icon),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(6.dp),
                )
            }
        }
        Column(Modifier.weight(1f).padding(start = 4.dp, bottom = 8.dp)) {
            content()
        }
    }
}

/** Tap target for any timeline entry: shows everything the compact card clips - full text and
 *  every metadata field - in a scrollable dialog. */
@Composable
private fun EntryDetailDialog(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.entry_detail_close)) } },
        text = {
            Column(
                Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                content()
            }
        },
    )
}

/** One legacy timeline row - saved before the tamper-evident chain existed, read-only. */
@Composable
private fun LegacyEntryCard(e: JournalEntry, fmt: DateFormat, isFirst: Boolean, isLast: Boolean) {
    var expanded by remember { mutableStateOf(false) }
    TimelineRow(icon = entryTypeIcon(e.type), isFirst = isFirst, isLast = isLast) {
        PressCard(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(fmt.format(Date(e.createdAt)), style = MaterialTheme.typography.titleSmall)
                    Text(entryTypeLabel(e.type), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    if (e.imported) {
                        Text(stringResource(R.string.import_badge), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.tertiary)
                    }
                }
                Text(stringResource(R.string.chain_legacy_notice), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (e.text.isNotBlank()) {
                    // One-line preview; the full text is in the detail dialog.
                    Text(e.text.replace('\n', ' '), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
    if (expanded) {
        EntryDetailDialog(onDismiss = { expanded = false }) {
            Text(fmt.format(Date(e.createdAt)), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(entryTypeLabel(e.type), color = MaterialTheme.colorScheme.primary)
                if (e.imported) {
                    Text(stringResource(R.string.import_badge), color = MaterialTheme.colorScheme.tertiary)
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
    isFirst: Boolean,
    isLast: Boolean,
) {
    var expanded by remember { mutableStateOf(false) }
    val noteText = remember(record.id, deleted) {
        if (!deleted && record.type == EntryType.NOTE) {
            record.files.firstOrNull { it.label == "text" }
                ?.let { readContent(it.vaultRef) }
                ?.let { String(it, Charsets.UTF_8) }
                ?.takeIf { it.isNotBlank() }
        } else null
    }
    TimelineRow(icon = entryTypeIcon(record.type), isFirst = isFirst, isLast = isLast) {
        PressCard(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth(), enabled = !deleted) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(formatDeviceTime(fmt, record.deviceTimeIso), style = MaterialTheme.typography.titleSmall)
                    Text(entryTypeLabel(record.type), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    if (record.source == EntrySource.IMPORTED) {
                        Text(stringResource(R.string.import_badge), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.tertiary)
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
                    if (noteText != null) {
                        // One-line preview; the full text is in the detail dialog.
                        Text(noteText.replace('\n', ' '), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    // A plain clickable Text, not TextButton - TextButton enforces a 40dp
                    // minimum touch height internally that no outer modifier can shrink.
                    Text(
                        stringResource(R.string.chain_delete_action),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.clickable(onClick = onDelete),
                    )
                }
            }
        }
    }
    if (expanded) {
        EntryDetailDialog(onDismiss = { expanded = false }) {
            Text(formatDeviceTime(fmt, record.deviceTimeIso), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(entryTypeLabel(record.type), color = MaterialTheme.colorScheme.primary)
                if (record.source == EntrySource.IMPORTED) {
                    Text(stringResource(R.string.import_badge), color = MaterialTheme.colorScheme.tertiary)
                }
            }
            Text(
                if (timestamp != null) stringResource(R.string.chain_time_confirmed_at, timestamp.genTimeIso)
                else stringResource(R.string.chain_time_waiting),
                color = MaterialTheme.colorScheme.primary,
            )
            record.metadata["where"]?.let { SmallLine(it) }
            record.metadata["who"]?.let { SmallLine(it) }
            record.metadata["examWhen"]?.let { SmallLine(it) }
            record.metadata["examPlace"]?.let { SmallLine(it) }
            record.metadata["injuries"]?.let { SmallLine(it) }
            record.metadata["sender"]?.let { SmallLine(it) }
            record.metadata["durationMs"]?.toLongOrNull()?.let { SmallLine(stringResource(R.string.audio_length, formatDuration(it))) }
            if (noteText != null) Text(noteText)
            if (record.type == EntryType.PHOTO || record.type == EntryType.IMPORT) {
                record.files.forEach { f -> VaultImage(f.vaultRef, readContent, f.label, whole = record.type == EntryType.IMPORT) }
            }
            if (record.type == EntryType.AUDIO) {
                record.files.firstOrNull()?.let { VaultAudioButton(it.vaultRef, readContent) }
            }
            // Names of attached photos/screenshots. "text" and "audio" are internal file labels
            // (the note text shown above, the recording's player), not something to show a person.
            val labels = record.files.mapNotNull { it.label }.filter { it != "text" && it != "audio" }
            if (labels.isNotEmpty()) SmallLine(labels.joinToString(", "))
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

/** Not file-private - reused by [EntryTypeScreen] so "New entry" shows the same pictograms as
 *  the history timeline. */
fun entryTypeIcon(type: EntryType): Int = when (type) {
    EntryType.NOTE -> R.drawable.ic_entry_note
    EntryType.IMPORT -> R.drawable.ic_entry_import
    EntryType.PHOTO -> R.drawable.ic_entry_photo
    EntryType.AUDIO -> R.drawable.ic_entry_audio
    EntryType.MEDICAL -> R.drawable.ic_entry_medical
}

private fun formatDuration(ms: Long): String {
    val totalSeconds = ms / 1000
    return String.format(java.util.Locale.US, "%d:%02d", totalSeconds / 60, totalSeconds % 60)
}
