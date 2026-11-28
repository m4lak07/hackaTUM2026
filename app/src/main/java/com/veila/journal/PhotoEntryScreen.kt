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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.veila.R
import com.veila.region.CardTopic
import com.veila.region.HelpNumber
import com.veila.region.RegionGuide
import com.veila.region.RegionHeader
import com.veila.region.SafetyNoticeCard
import com.veila.region.WhatShouldIKnowPanel
import com.veila.ui.BigChoiceButton
import com.veila.ui.AppScaffold

/**
 * Photo of injuries or damage. Age-gated: under 18, body photos are switched off and this
 * shows help numbers instead. Capture is simulated (no camera, no gallery write).
 */
@Composable
fun PhotoEntryScreen(
    adultConfirmed: Boolean,
    hasOverview: Boolean,
    hasCloseup: Boolean,
    saving: Boolean,
    canSave: Boolean,
    regionGuide: RegionGuide?,
    onChangeRegion: () -> Unit,
    onConfirmAdult: (Boolean) -> Unit,
    onAddOverview: () -> Unit,
    onAddCloseup: () -> Unit,
    onOpenSource: (String) -> Unit,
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
            RegionHeader(regionGuide, onChangeRegion)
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
                    Under18Panel(regionGuide?.help.orEmpty(), onCallNumber, onOpenHelp)
                }
            } else {
                SafetyNoticeCard()
                Text(stringResource(R.string.photo_no_intimate), color = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.photo_scale_hint))
                BigChoiceButton(
                    stringResource(R.string.photo_overview),
                    if (hasOverview) stringResource(R.string.place_selected) else "",
                ) { if (!hasOverview) onAddOverview() }
                BigChoiceButton(
                    stringResource(R.string.photo_closeup),
                    if (hasCloseup) stringResource(R.string.place_selected) else "",
                ) { if (!hasCloseup) onAddCloseup() }
                Text(
                    stringResource(R.string.simulated_notice),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                WhatShouldIKnowPanel(regionGuide?.card(CardTopic.PHOTOS), onOpenSource)
                TextButton(onClick = { onConfirmAdult(false) }) { Text(stringResource(R.string.age_gate_change)) }
                Button(onClick = onSave, enabled = canSave, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(if (saving) R.string.journal_saving else R.string.journal_save))
                }
            }
        }
    }
}

@Composable
private fun Under18Panel(help: List<HelpNumber>, onCallNumber: (String) -> Unit, onOpenHelp: () -> Unit) {
    Text(stringResource(R.string.age_under18_title), style = MaterialTheme.typography.titleMedium)
    Text(stringResource(R.string.age_under18_body))
    help.forEach { number ->
        OutlinedButton(onClick = { onCallNumber(number.number) }, modifier = Modifier.fillMaxWidth()) {
            Text("${number.label}: ${number.number}")
        }
    }
    Button(onClick = onOpenHelp, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.age_under18_help))
    }
}
