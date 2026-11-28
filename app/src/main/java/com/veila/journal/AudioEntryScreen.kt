package com.veila.journal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.veila.R
import com.veila.region.CardTopic
import com.veila.region.RegionGuide
import com.veila.region.RegionHeader
import com.veila.region.SafetyNoticeCard
import com.veila.region.WhatShouldIKnowPanel
import com.veila.ui.AppScaffold
import java.util.Locale

/** Audio recording. Starts only on a deliberate tap; never on opening the screen. */
@Composable
fun AudioEntryScreen(
    recording: Boolean,
    durationMs: Long,
    saving: Boolean,
    canSave: Boolean,
    regionGuide: RegionGuide?,
    offerWrittenNoteInstead: Boolean,
    onChangeRegion: () -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onOpenSource: (String) -> Unit,
    onWriteInstead: () -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    onQuickExit: () -> Unit,
) {
    AppScaffold(stringResource(R.string.entry_audio), onQuickExit, onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RegionHeader(regionGuide, onChangeRegion)
            SafetyNoticeCard()
            WhatShouldIKnowPanel(regionGuide?.card(CardTopic.AUDIO), onOpenSource)
            if (offerWrittenNoteInstead) {
                OutlinedButton(onClick = onWriteInstead, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.audio_write_instead))
                }
            }
            if (recording) {
                Text(stringResource(R.string.audio_length, formatDuration(durationMs)), style = MaterialTheme.typography.titleMedium)
                Button(onClick = onStop, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.audio_stop)) }
            } else {
                Button(onClick = onStart, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.audio_start)) }
                if (durationMs > 0) Text(stringResource(R.string.audio_length, formatDuration(durationMs)))
            }
            Text(
                stringResource(R.string.simulated_notice),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                stringResource(R.string.share_warning),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onSave, enabled = canSave, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(if (saving) R.string.journal_saving else R.string.journal_save))
            }
        }
    }
}

private fun formatDuration(ms: Long): String {
    val totalSeconds = ms / 1000
    return String.format(Locale.US, "%d:%02d", totalSeconds / 60, totalSeconds % 60)
}
