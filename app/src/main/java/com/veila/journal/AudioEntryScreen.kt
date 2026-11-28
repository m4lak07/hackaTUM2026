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
import androidx.compose.material3.TextButton
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.veila.R
import com.veila.region.Region
import com.veila.region.RegionHeader
import com.veila.region.SafetyNoticeCard
import com.veila.ui.AppScaffold
import java.util.Locale

/**
 * Audio recording from the microphone. Starts only on a deliberate tap; never on opening the
 * screen. "Write a note instead" is always offered - a safer alternative is never wrong.
 */
@Composable
fun AudioEntryScreen(
    recording: Boolean,
    durationMs: Long,
    level: Float,
    hasRecording: Boolean,
    error: Boolean,
    micDenied: Boolean,
    saving: Boolean,
    canSave: Boolean,
    region: Region?,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onOpenLegalInfo: () -> Unit,
    onWriteInstead: () -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    onQuickExit: () -> Unit,
) {
    // Leaving the screen mid-recording stops it; what was recorded so far can still be saved.
    DisposableEffect(Unit) { onDispose { onStop() } }
    AppScaffold(stringResource(R.string.entry_audio), onQuickExit, onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RegionHeader(region)
            SafetyNoticeCard()
            TextButton(onClick = onOpenLegalInfo) { Text(stringResource(R.string.legal_info_link)) }
            OutlinedButton(onClick = onWriteInstead, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.audio_write_instead))
            }
            if (recording) {
                Text(
                    stringResource(R.string.audio_recording_now) + "  " + formatDuration(durationMs),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                LevelBar(level)
                Button(onClick = onStop, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.audio_stop)) }
            } else {
                Button(onClick = onStart, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.audio_start)) }
                if (hasRecording) Text(stringResource(R.string.audio_length, formatDuration(durationMs)))
            }
            if (micDenied) Text(stringResource(R.string.audio_mic_denied), color = MaterialTheme.colorScheme.error)
            else if (error) Text(stringResource(R.string.audio_failed), color = MaterialTheme.colorScheme.error)
            Text(
                stringResource(R.string.audio_private_notice),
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

/** Live microphone level. Flat means no sound is reaching the microphone. */
@Composable
private fun LevelBar(level: Float) {
    // Speech peaks sit low on a linear scale; a square root makes normal talking clearly visible.
    val shown by animateFloatAsState(kotlin.math.sqrt(level), animationSpec = tween(90), label = "micLevel")
    LinearProgressIndicator(
        progress = { shown },
        modifier = Modifier.fillMaxWidth().height(10.dp),
        color = MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.primaryContainer,
        drawStopIndicator = {},
    )
}

private fun formatDuration(ms: Long): String {
    val totalSeconds = ms / 1000
    return String.format(Locale.US, "%d:%02d", totalSeconds / 60, totalSeconds % 60)
}
