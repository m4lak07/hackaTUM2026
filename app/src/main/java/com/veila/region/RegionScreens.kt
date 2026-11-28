package com.veila.region

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.veila.R
import com.veila.ui.AppScaffold
import com.veila.ui.BigChoiceButton

/**
 * Manual place picker. No GPS, no location permission by default - [onUseLocation] is an
 * explicit opt-in that only *suggests* [suggested]; the person still has to tap a region
 * themselves to choose it.
 */
@Composable
fun RegionPickerScreen(
    regions: List<Region>,
    selected: Region?,
    suggested: Region?,
    onUseLocation: () -> Unit,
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
            OutlinedButton(onClick = onUseLocation, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.place_use_location))
            }
            regions.forEach { region ->
                val subtitle = when {
                    region == selected -> stringResource(R.string.place_selected)
                    region == suggested -> stringResource(R.string.place_suggested_near_you)
                    else -> ""
                }
                BigChoiceButton(title = region.displayName, subtitle = subtitle, onClick = { onChoose(region) })
            }
        }
    }
}

/** "Place: Germany (Munich)", shown at the top of every entry screen. The place is fixed once
 *  chosen; it can only be changed from Settings, so this is a label, not a button. */
@Composable
fun RegionHeader(region: Region?) {
    Text(
        stringResource(R.string.place_current, region?.displayName ?: stringResource(R.string.place_not_chosen)),
        style = MaterialTheme.typography.titleMedium,
    )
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
