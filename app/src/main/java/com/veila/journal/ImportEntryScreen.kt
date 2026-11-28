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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.veila.R
import com.veila.region.RegionGuide
import com.veila.region.RegionHeader
import com.veila.region.SafetyNoticeCard
import com.veila.ui.AppScaffold

/** Messages and screenshots. Capture is simulated; the saved entry is labelled "imported". */
@Composable
fun ImportEntryScreen(
    senderText: String,
    added: Boolean,
    saving: Boolean,
    canSave: Boolean,
    regionGuide: RegionGuide?,
    onChangeRegion: () -> Unit,
    onSenderChange: (String) -> Unit,
    onImport: () -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    onQuickExit: () -> Unit,
) {
    AppScaffold(stringResource(R.string.entry_import), onQuickExit, onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RegionHeader(regionGuide, onChangeRegion)
            SafetyNoticeCard()
            Text(stringResource(R.string.entry_import_sub))
            OutlinedTextField(
                value = senderText,
                onValueChange = onSenderChange,
                label = { Text(stringResource(R.string.import_sender)) },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(onClick = onImport, enabled = !added, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.import_add))
            }
            if (added) {
                Text(
                    "✓ " + stringResource(R.string.import_badge),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                stringResource(R.string.simulated_notice),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onSave, enabled = canSave, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(if (saving) R.string.journal_saving else R.string.journal_save))
            }
        }
    }
}
