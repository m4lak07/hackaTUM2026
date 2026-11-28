package com.clandestiny.journal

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.clandestiny.R
import com.clandestiny.ui.AppScaffold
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

/** Voice dictation state for the new-entry screen. */
data class VoiceUi(
    val language: VoiceLanguage,
    val listening: Boolean,
    val finishing: Boolean,
    val error: VoiceFailure?,
    val unavailable: Boolean,
    val askOnlineConsent: Boolean,
    val languageMissing: Boolean,
    val canDownloadLanguage: Boolean,
)

@Composable
fun NewEntryScreen(
    text: String,
    withLocation: Boolean,
    saving: Boolean,
    canSave: Boolean,
    voice: VoiceUi,
    onTextChange: (String) -> Unit,
    onToggleLocation: (Boolean) -> Unit,
    onLanguage: (VoiceLanguage) -> Unit,
    onDictate: () -> Unit,
    onStopDictation: () -> Unit,
    onOnlineConsent: (Boolean) -> Unit,
    onDownloadLanguage: () -> Unit,
    onDismissVoiceMessage: () -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    onQuickExit: () -> Unit,
) {
    AppScaffold(stringResource(R.string.journal_new), onQuickExit, onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                // While dictating, the recognizer writes into the box; edit once it has stopped.
                readOnly = voice.listening,
                label = { Text(stringResource(R.string.journal_text_label)) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp),
            )
            VoiceControls(voice, onLanguage, onDictate, onStopDictation)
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

    if (voice.askOnlineConsent) {
        AlertDialog(
            onDismissRequest = { onOnlineConsent(false) },
            title = { Text(stringResource(R.string.voice_online_title)) },
            text = {
                Text(stringResource(if (voice.languageMissing) R.string.voice_online_body_language else R.string.voice_online_body))
            },
            confirmButton = { TextButton(onClick = { onOnlineConsent(true) }) { Text(stringResource(R.string.voice_online_yes)) } },
            dismissButton = {
                Row {
                    if (voice.languageMissing && voice.canDownloadLanguage) {
                        TextButton(onClick = onDownloadLanguage) { Text(stringResource(R.string.voice_download)) }
                    }
                    TextButton(onClick = { onOnlineConsent(false) }) { Text(stringResource(R.string.cancel)) }
                }
            },
        )
    }
    if (voice.unavailable) {
        AlertDialog(
            onDismissRequest = onDismissVoiceMessage,
            text = { Text(stringResource(R.string.voice_unavailable)) },
            confirmButton = { TextButton(onClick = onDismissVoiceMessage) { Text(stringResource(R.string.ok)) } },
        )
    }
}

@Composable
private fun VoiceControls(
    voice: VoiceUi,
    onLanguage: (VoiceLanguage) -> Unit,
    onDictate: () -> Unit,
    onStop: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            VoiceLanguage.entries.forEach { l ->
                FilterChip(
                    selected = voice.language == l,
                    onClick = { onLanguage(l) },
                    enabled = !voice.listening,
                    label = {
                        Text(stringResource(if (l == VoiceLanguage.ENGLISH) R.string.voice_lang_en else R.string.voice_lang_de))
                    },
                )
            }
            Spacer(Modifier.weight(1f))
            if (voice.listening) {
                Button(onClick = onStop, enabled = !voice.finishing) { Text(stringResource(R.string.voice_stop)) }
            } else {
                OutlinedButton(onClick = onDictate) { Text(stringResource(R.string.voice_dictate)) }
            }
        }
        if (voice.listening) {
            Text(
                stringResource(if (voice.finishing) R.string.voice_finishing else R.string.voice_listening),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        voice.error?.let { f ->
            Text(
                voiceFailureMessage(f),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        NoteText(stringResource(R.string.voice_note))
    }
}

/** The actual reason, including the recognizer's error code. */
@Composable
private fun voiceFailureMessage(f: VoiceFailure): String {
    val reason = when {
        f.error == VoiceError.NO_PERMISSION -> stringResource(R.string.voice_err_permission)
        f.error == VoiceError.LANGUAGE_UNAVAILABLE -> stringResource(R.string.voice_err_language)
        f.error == VoiceError.NETWORK -> stringResource(R.string.voice_err_network)
        f.error == VoiceError.NO_MATCH && f.micSilent ->
            stringResource(R.string.voice_err_mic_silent, String.format(java.util.Locale.US, "%.1f", f.maxRmsDb ?: -2f))
        f.error == VoiceError.NO_MATCH && !f.speechDetected -> stringResource(R.string.voice_err_no_speech)
        f.error == VoiceError.NO_MATCH -> stringResource(R.string.voice_err_no_match)
        else -> stringResource(R.string.voice_err_other)
    }
    return stringResource(R.string.voice_err_with_code, reason, f.code, speechErrorName(f.code))
}

@Composable
private fun NoteText(text: String) = Text(
    text,
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)
