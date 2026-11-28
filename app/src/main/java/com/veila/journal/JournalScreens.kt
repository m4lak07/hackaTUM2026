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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.veila.R
import com.veila.region.RegionGuide
import com.veila.region.RegionHeader
import com.veila.region.SafetyNoticeCard
import com.veila.ui.AppScaffold
import java.text.DateFormat
import java.util.Date

/** Read-only list of entries. [entries] is null while loading. */
@Composable
fun JournalScreen(entries: List<JournalEntry>?, onNew: () -> Unit, onBack: () -> Unit, onQuickExit: () -> Unit) {
    val fmt = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    AppScaffold(stringResource(R.string.journal), onQuickExit, onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onNew, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.journal_new)) }
            NoteText(stringResource(R.string.journal_note))
            if (entries != null && entries.isEmpty()) Text(stringResource(R.string.journal_empty))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(entries.orEmpty()) { e ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(fmt.format(Date(e.createdAt)), style = MaterialTheme.typography.labelMedium)
                            Text(e.text)
                            if (e.lat != null && e.lon != null) {
                                Text(
                                    stringResource(R.string.journal_location_value, e.lat, e.lon),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }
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
    regionGuide: RegionGuide?,
    onChangeRegion: () -> Unit,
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
            RegionHeader(regionGuide, onChangeRegion)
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
