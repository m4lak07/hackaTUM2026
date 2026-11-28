package com.veila.journal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.veila.R
import com.veila.region.Region
import com.veila.region.RegionHeader
import com.veila.region.RegionNumber
import com.veila.region.SafetyNoticeCard
import com.veila.ui.AppScaffold

/**
 * Photo of injuries or damage. Age-gated: under 18, body photos are switched off and this
 * shows help numbers instead. Photos come from the camera app or the gallery and are stored
 * encrypted inside Veila only (never written to the gallery).
 */
@Composable
fun PhotoEntryScreen(
    adultConfirmed: Boolean,
    overview: MediaRef?,
    closeup: MediaRef?,
    photoError: Boolean,
    saving: Boolean,
    canSave: Boolean,
    region: Region?,
    helpNumbers: List<RegionNumber>,
    readContent: (String) -> ByteArray?,
    onConfirmAdult: (Boolean) -> Unit,
    onTakePhoto: (label: String) -> Unit,
    onPickPhoto: (label: String) -> Unit,
    onRemovePhoto: (MediaRef) -> Unit,
    onOpenLegalInfo: () -> Unit,
    onCallNumber: (String) -> Unit,
    onOpenHelp: () -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    onQuickExit: () -> Unit,
) {
    var answeredNo by remember { mutableStateOf(false) }
    AppScaffold(stringResource(R.string.entry_photo), onQuickExit, onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RegionHeader(region)
            if (!adultConfirmed) {
                if (!answeredNo) {
                    Text(stringResource(R.string.age_gate_question), style = MaterialTheme.typography.titleMedium)
                    Button(onClick = { onConfirmAdult(true) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.age_gate_yes))
                    }
                    OutlinedButton(onClick = { answeredNo = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.age_gate_no))
                    }
                } else {
                    Under18Panel(helpNumbers, onCallNumber, onOpenHelp)
                }
            } else {
                SafetyNoticeCard()
                Text(stringResource(R.string.photo_no_intimate), color = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.photo_scale_hint))
                PhotoSlot(stringResource(R.string.photo_overview), JournalViewModel.LABEL_OVERVIEW, overview, readContent, onTakePhoto, onPickPhoto, onRemovePhoto)
                PhotoSlot(stringResource(R.string.photo_closeup), JournalViewModel.LABEL_CLOSEUP, closeup, readContent, onTakePhoto, onPickPhoto, onRemovePhoto)
                if (photoError) Text(stringResource(R.string.photo_failed), color = MaterialTheme.colorScheme.error)
                Text(
                    stringResource(R.string.photo_private_notice),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onOpenLegalInfo) { Text(stringResource(R.string.legal_info_link)) }
                TextButton(onClick = { onConfirmAdult(false) }) { Text(stringResource(R.string.age_gate_change)) }
                Button(onClick = onSave, enabled = canSave, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(if (saving) R.string.journal_saving else R.string.journal_save))
                }
            }
        }
    }
}

/** One photo: camera / gallery buttons until it's added, then the picture with Remove. */
@Composable
private fun PhotoSlot(
    title: String,
    label: String,
    photo: MediaRef?,
    readContent: (String) -> ByteArray?,
    onTake: (String) -> Unit,
    onPick: (String) -> Unit,
    onRemove: (MediaRef) -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary)
            if (photo != null) {
                VaultImage(photo.file, readContent, title)
                OutlinedButton(onClick = { onRemove(photo) }) { Text(stringResource(R.string.photo_remove)) }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onTake(label) }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.photo_take)) }
                    OutlinedButton(onClick = { onPick(label) }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.photo_pick)) }
                }
            }
        }
    }
}

@Composable
private fun Under18Panel(numbers: List<RegionNumber>, onCallNumber: (String) -> Unit, onOpenHelp: () -> Unit) {
    Text(stringResource(R.string.age_under18_title), style = MaterialTheme.typography.titleMedium)
    Text(stringResource(R.string.age_under18_body))
    numbers.forEach { number ->
        OutlinedButton(onClick = { onCallNumber(number.number) }, modifier = Modifier.fillMaxWidth()) {
            Text("${number.label}: ${number.number}")
        }
    }
    Button(onClick = onOpenHelp, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.age_under18_help))
    }
}
