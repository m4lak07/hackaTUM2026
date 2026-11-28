package com.veila.journal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.veila.R
import com.veila.region.Region
import com.veila.region.RegionHeader
import com.veila.region.SafetyNoticeCard
import com.veila.ui.AppScaffold

/** Log the date and place of a medical/forensic exam. */
@Composable
fun MedicalEntryScreen(
    whenText: String,
    whereText: String,
    injuriesText: String,
    saving: Boolean,
    canSave: Boolean,
    region: Region?,
    onWhenChange: (String) -> Unit,
    onWhereChange: (String) -> Unit,
    onInjuriesChange: (String) -> Unit,
    onOpenLegalInfo: () -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    onQuickExit: () -> Unit,
) {
    AppScaffold(stringResource(R.string.entry_medical), onQuickExit, onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RegionHeader(region)
            SafetyNoticeCard()
            Text(stringResource(R.string.entry_medical_sub))
            TextButton(onClick = onOpenLegalInfo) { Text(stringResource(R.string.legal_info_link)) }
            OutlinedTextField(
                value = whenText,
                onValueChange = onWhenChange,
                label = { Text(stringResource(R.string.medical_when)) },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = whereText,
                onValueChange = onWhereChange,
                label = { Text(stringResource(R.string.medical_where)) },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = injuriesText,
                onValueChange = onInjuriesChange,
                label = { Text(stringResource(R.string.medical_injuries)) },
                placeholder = { Text(stringResource(R.string.medical_injuries_hint)) },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(onClick = onSave, enabled = canSave, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(if (saving) R.string.journal_saving else R.string.journal_save))
            }
        }
    }
}
