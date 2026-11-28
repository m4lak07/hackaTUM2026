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
        PlaceType.POLICE -> R.string.place_police
        PlaceType.SCHOOL -> R.string.place_school
        PlaceType.PUBLIC_OFFICE -> R.string.place_public_office
        PlaceType.PUBLIC_SUPPORT -> R.string.place_public_support
    }
)

@Composable
fun HelpListScreen(
    places: List<PlaceWithDistance>,
    isSample: Boolean,
    hasLocation: Boolean,
    locating: Boolean,
    onUseLocation: () -> Unit,
    onOpenPlace: (HelpPlace) -> Unit,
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
                    if (isSample) {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                            Text(stringResource(R.string.help_sample_banner), Modifier.padding(12.dp))
                        }
                    }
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
            items(places, key = { it.place.id }) { PlaceCard(it, onOpenPlace) }
            item {
                OutlinedButton(onClick = onRegisterInfo, modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
                    Text(stringResource(R.string.register_title))
                }
            }
        }
    }
}

@Composable
private fun PlaceCard(item: PlaceWithDistance, onOpen: (HelpPlace) -> Unit) {
    val p = item.place
    Card(Modifier.fillMaxWidth().clickable { onOpen(p) }) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(p.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                item.meters?.let { Text(formatDistance(it), style = MaterialTheme.typography.labelLarge) }
            }
            Text(placeTypeLabel(p.type), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Text(p.address, style = MaterialTheme.typography.bodySmall)
            Text(
                if (p.open24h) stringResource(R.string.help_open_24h) else stringResource(R.string.help_hours, p.hours),
                style = MaterialTheme.typography.bodySmall,
            )
            AssistChip(
                onClick = { onOpen(p) },
                label = { Text(stringResource(if (p.verified) R.string.help_verified else R.string.help_not_verified)) },
            )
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
