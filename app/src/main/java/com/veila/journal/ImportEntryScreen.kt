package com.veila.journal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.veila.R
import com.veila.region.Region
import com.veila.region.RegionHeader
import com.veila.region.SafetyNoticeCard
import com.veila.ui.AppScaffold

/**
 * Messages and screenshots. Screenshots come from the system photo picker (several at once);
 * Veila keeps encrypted copies. The saved entry is labelled "imported".
 */
@Composable
fun ImportEntryScreen(
    senderText: String,
    shots: List<MediaRef>,
    error: Boolean,
    saving: Boolean,
    canSave: Boolean,
    region: Region?,
    readContent: (String) -> ByteArray?,
    onSenderChange: (String) -> Unit,
    onAddScreenshots: () -> Unit,
    onRemoveScreenshot: (MediaRef) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    onQuickExit: () -> Unit,
) {
    AppScaffold(stringResource(R.string.entry_import), onQuickExit, onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RegionHeader(region)
            SafetyNoticeCard()
            Text(stringResource(R.string.entry_import_sub))
            OutlinedTextField(
                value = senderText,
                onValueChange = onSenderChange,
                label = { Text(stringResource(R.string.import_sender)) },
                modifier = Modifier.fillMaxWidth(),
            )
            shots.forEachIndexed { i, shot ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stringResource(R.string.import_screenshot_n, i + 1),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        VaultImage(shot.file, readContent, null, whole = true)
                        OutlinedButton(onClick = { onRemoveScreenshot(shot) }) { Text(stringResource(R.string.photo_remove)) }
                    }
                }
            }
            Button(onClick = onAddScreenshots, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(if (shots.isEmpty()) R.string.import_add else R.string.import_add_more))
            }
            if (error) Text(stringResource(R.string.photo_failed), color = MaterialTheme.colorScheme.error)
            Text(
                stringResource(R.string.import_private_notice),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onSave, enabled = canSave, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(if (saving) R.string.journal_saving else R.string.journal_save))
            }
        }
    }
}
