package com.veila.region

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.veila.R
import com.veila.ui.AppScaffold
import com.veila.ui.BigChoiceButton

/** Manual place picker. No GPS, no location permission. */
@Composable
fun RegionPickerScreen(
    guides: List<RegionGuide>,
    selected: Region?,
    onChoose: (Region) -> Unit,
    onBack: () -> Unit,
    onQuickExit: () -> Unit,
) {
    AppScaffold(stringResource(R.string.place_choose_title), onQuickExit, onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.place_choose_body))
            guides.forEach { guide ->
                BigChoiceButton(
                    title = guide.name,
                    subtitle = if (guide.id == selected) stringResource(R.string.place_selected) else "",
                    onClick = { onChoose(guide.id) },
                )
            }
        }
    }
}

/** "Place: Germany [Change]", shown at the top of every entry screen. */
@Composable
fun RegionHeader(guide: RegionGuide?, onChangeRegion: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            stringResource(R.string.place_current, guide?.name ?: stringResource(R.string.place_not_chosen)),
            style = MaterialTheme.typography.titleMedium,
        )
        TextButton(onClick = onChangeRegion) { Text(stringResource(R.string.place_change)) }
    }
}

/** The region's wording, source link and "Last checked" line. Collapsed by default. */
@Composable
fun WhatShouldIKnowPanel(card: LegalCard?, onOpenSource: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            TextButton(onClick = { expanded = !expanded }) { Text(stringResource(R.string.card_what_to_know)) }
            if (expanded) {
                if (card == null) {
                    Text(stringResource(R.string.card_not_checked))
                } else {
                    if (!card.reviewedByLawyer) {
                        // These cards are draft sample text; say so before the user relies on them.
                        Text(
                            stringResource(R.string.card_sample_warning),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Text(card.status, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Text(card.text)
                    card.sources.forEach { url ->
                        TextButton(onClick = { onOpenSource(url) }) { Text(stringResource(R.string.card_source)) }
                    }
                    card.sourceNote?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    if (card.sources.isEmpty()) {
                        Text(stringResource(R.string.card_no_source), style = MaterialTheme.typography.bodySmall)
                    }
                    Text(
                        stringResource(
                            if (card.reviewedByLawyer) R.string.card_checked_reviewed else R.string.card_checked,
                            card.lastChecked,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

/** The mandated danger/legal-info disclaimer. Shown on every new entry screen. */
@Composable
fun SafetyNoticeCard() {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Text(
            stringResource(R.string.safety_notice),
            Modifier.padding(12.dp),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
