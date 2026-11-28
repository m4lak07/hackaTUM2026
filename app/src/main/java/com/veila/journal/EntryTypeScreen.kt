package com.veila.journal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.veila.R
import com.veila.region.Region
import com.veila.region.RegionHeader
import com.veila.ui.AppScaffold
import com.veila.ui.BigChoiceButton

/** The five entry options for the fixed place. */
@Composable
fun EntryTypeScreen(
    region: Region?,
    onPick: (EntryType) -> Unit,
    onBack: () -> Unit,
    onQuickExit: () -> Unit,
) {
    AppScaffold(stringResource(R.string.entry_type_title), onQuickExit, onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RegionHeader(region)
            BigChoiceButton(
                stringResource(R.string.entry_note),
                stringResource(R.string.entry_note_sub),
            ) { onPick(EntryType.NOTE) }
            BigChoiceButton(
                stringResource(R.string.entry_import),
                stringResource(R.string.entry_import_sub),
            ) { onPick(EntryType.IMPORT) }
            BigChoiceButton(
                stringResource(R.string.entry_photo),
                stringResource(R.string.entry_photo_sub),
            ) { onPick(EntryType.PHOTO) }
            BigChoiceButton(
                stringResource(R.string.entry_audio),
                stringResource(R.string.entry_audio_sub),
            ) { onPick(EntryType.AUDIO) }
            BigChoiceButton(
                stringResource(R.string.entry_medical),
                stringResource(R.string.entry_medical_sub),
            ) { onPick(EntryType.MEDICAL) }
        }
    }
}
