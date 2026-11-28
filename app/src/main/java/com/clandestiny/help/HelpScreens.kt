package com.clandestiny.help

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.clandestiny.R
import com.clandestiny.ui.AppScaffold

@Composable
fun placeTypeLabel(type: PlaceType): String = stringResource(
    when (type) {
        PlaceType.HOSPITAL -> R.string.place_hospital
        PlaceType.CLINIC -> R.string.place_clinic
        PlaceType.MEDICAL_CENTRE -> R.string.place_medical_centre
        PlaceType.POLICE -> R.string.place_police
    }
)

@Composable
fun HelpListScreen(
    places: List<PlaceWithDistance>,
    attribution: String,
    fetched: String,
    hasLocation: Boolean,
    locating: Boolean,
    onUseLocation: () -> Unit,
    onOpenPlace: (HelpPlace) -> Unit,
    onCall: (HelpPlace) -> Unit,
    onShowMap: (() -> Unit)?,
    onRegisterInfo: () -> Unit,
    onBack: () -> Unit,
    onQuickExit: () -> Unit,
) {
    AppScaffold(stringResource(R.string.help), onQuickExit, onBack) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DataNotice(attribution, fetched)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (onShowMap != null) OutlinedButton(onClick = onShowMap) { Text(stringResource(R.string.help_show_map)) }
                        if (!hasLocation) {
                            OutlinedButton(onClick = onUseLocation, enabled = !locating) {
                                Text(stringResource(R.string.help_use_location))
                            }
                        }
                    }
                    Text(
                        stringResource(
                            when {
                                locating -> R.string.help_locating
                                hasLocation -> R.string.help_sorted_distance
                                else -> R.string.help_sorted_name
                            }
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(places, key = { it.place.id }) { PlaceCard(it, onOpenPlace, onCall) }
            item {
                OutlinedButton(onClick = onRegisterInfo, modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
                    Text(stringResource(R.string.register_title))
                }
            }
        }
    }
}

/** Source, date and the not-verified notice. Shown wherever the data is shown. */
@Composable
fun DataNotice(attribution: String, fetched: String) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.padding(12.dp)) {
            Text(attribution, style = MaterialTheme.typography.labelLarge)
            Text(stringResource(R.string.help_fetched, fetched), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.help_not_verified), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun openingHoursText(hours: String): String =
    if (hours.trim() == "24/7") stringResource(R.string.help_open_24h) else stringResource(R.string.help_hours, hours)

@Composable
private fun PlaceCard(item: PlaceWithDistance, onOpen: (HelpPlace) -> Unit, onCall: (HelpPlace) -> Unit) {
    val p = item.place
    Card(Modifier.fillMaxWidth().clickable { onOpen(p) }) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(p.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                item.meters?.let { Text(formatDistance(it), style = MaterialTheme.typography.labelLarge) }
            }
            Text(placeTypeLabel(p.type), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            p.address?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            p.openingHours?.let { Text(openingHoursText(it), style = MaterialTheme.typography.bodySmall) }
            p.phone?.let { phone ->
                AssistChip(onClick = { onCall(p) }, label = { Text(stringResource(R.string.help_call, phone)) })
            }
        }
    }
}

@Composable
fun RegisterInfoScreen(onBack: () -> Unit, onQuickExit: () -> Unit) {
    AppScaffold(stringResource(R.string.register_title), onQuickExit, onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.register_who_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.register_who_body))
            Text(stringResource(R.string.register_how_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.register_how_body))
            Text(stringResource(R.string.register_status_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.register_status_body))
        }
    }
}
