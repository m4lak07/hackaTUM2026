package com.clandestiny.help

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.clandestiny.R
import com.clandestiny.ui.AppScaffold
import com.clandestiny.ui.BigBackButton
import com.clandestiny.ui.BigChoiceButton
import com.clandestiny.ui.theme.AppShape
import com.clandestiny.ui.theme.AppText

@Composable
fun placeTypeLabel(type: PlaceType): String = stringResource(
    when (type) {
        PlaceType.HOSPITAL -> R.string.place_hospital
        PlaceType.CLINIC -> R.string.place_clinic
        PlaceType.MEDICAL_CENTRE -> R.string.place_medical_centre
        PlaceType.DOCTOR -> R.string.place_doctor
        PlaceType.POLICE -> R.string.place_police
    }
)

@Composable
fun categoryTitle(c: HelpCategory): String = stringResource(
    when (c) {
        HelpCategory.POLICE -> R.string.cat_police
        HelpCategory.MEDICAL -> R.string.cat_medical
        HelpCategory.SHELTERS -> R.string.cat_shelters
        HelpCategory.SUPPORT -> R.string.cat_support
    }
)

@Composable
private fun categorySubtitle(c: HelpCategory): String = stringResource(
    when (c) {
        HelpCategory.POLICE -> R.string.cat_police_sub
        HelpCategory.MEDICAL -> R.string.cat_medical_sub
        HelpCategory.SHELTERS -> R.string.cat_shelters_sub
        HelpCategory.SUPPORT -> R.string.cat_support_sub
    }
)

/** Start screen: one big button per kind of help. */
@Composable
fun HelpCategoriesScreen(
    onCategory: (HelpCategory) -> Unit,
    onRegisterInfo: () -> Unit,
    onBack: () -> Unit,
    onQuickExit: () -> Unit,
) {
    AppScaffold(stringResource(R.string.help), onQuickExit, onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            HelpCategory.entries.forEach { c ->
                BigChoiceButton(categoryTitle(c), categorySubtitle(c)) { onCategory(c) }
            }
            TextButton(onClick = onRegisterInfo, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.register_title))
            }
        }
    }
}

/** One category: verified contacts first, then nearby places (police and medical only). */
@Composable
fun HelpCategoryScreen(
    category: HelpCategory,
    contacts: List<ContactUi>,
    places: List<PlaceWithDistance>,
    attribution: String,
    fetched: String,
    hasLocation: Boolean,
    locating: Boolean,
    onAllCategories: () -> Unit,
    onCallNumber: (String) -> Unit,
    onOpenWebsite: (String) -> Unit,
    onUseLocation: () -> Unit,
    onOpenPlace: (HelpPlace) -> Unit,
    onShowMap: () -> Unit,
    onQuickExit: () -> Unit,
) {
    AppScaffold(categoryTitle(category), onQuickExit) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Column(Modifier.padding(top = 8.dp)) { BigBackButton(stringResource(R.string.help_all_categories), onAllCategories) } }
            if (category == HelpCategory.SHELTERS) {
                item { InfoCard(stringResource(R.string.shelters_secret_note)) }
            }
            items(contacts, key = { "c-" + it.id }) { ContactCard(it, onCallNumber, onOpenWebsite) }
            if (contacts.any { it.url != null }) {
                item { SmallNote(stringResource(R.string.help_browser_note)) }
            }
            if (category.showsPlaces) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.help_nearby), style = MaterialTheme.typography.titleLarge)
                        DataNotice(attribution, fetched)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onShowMap) { Text(stringResource(R.string.help_show_map)) }
                            if (!hasLocation) {
                                OutlinedButton(onClick = onUseLocation, enabled = !locating) {
                                    Text(stringResource(R.string.help_use_location))
                                }
                            }
                        }
                        SmallNote(
                            stringResource(
                                when {
                                    locating -> R.string.help_locating
                                    hasLocation -> R.string.help_sorted_distance
                                    else -> R.string.help_sorted_name
                                }
                            )
                        )
                    }
                }
                items(places, key = { it.place.id }) { PlaceCard(it, onOpenPlace, onCallNumber) }
            }
            item { Column(Modifier.padding(bottom = 24.dp)) {} }
        }
    }
}

@Composable
private fun ContactCard(c: ContactUi, onCall: (String) -> Unit, onWebsite: (String) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(c.name, style = MaterialTheme.typography.titleLarge)
            c.hours?.let { Text(it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
            Text(c.description, style = MaterialTheme.typography.bodyMedium)
            c.phone?.let { phone ->
                Button(
                    onClick = { onCall(phone) },
                    shape = AppShape.tile,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                ) { Text(stringResource(R.string.help_call, phone), style = AppText.homeTile) }
            }
            c.url?.let { url ->
                OutlinedButton(onClick = { onWebsite(url) }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.help_open_website))
                }
            }
        }
    }
}

@Composable
private fun InfoCard(text: String) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Text(text, Modifier.padding(12.dp))
    }
}

@Composable
private fun SmallNote(text: String) = Text(
    text,
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

/** Source, date and the not-verified notice. Shown wherever OpenStreetMap data is shown. */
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
private fun PlaceCard(item: PlaceWithDistance, onOpen: (HelpPlace) -> Unit, onCall: (String) -> Unit) {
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
                AssistChip(onClick = { onCall(phone) }, label = { Text(stringResource(R.string.help_call, phone)) })
            }
        }
    }
}

@Composable
fun RegisterInfoScreen(onBack: () -> Unit, onQuickExit: () -> Unit) {
    AppScaffold(stringResource(R.string.register_title), onQuickExit) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BigBackButton(stringResource(R.string.help_all_categories), onBack)
            Text(stringResource(R.string.register_who_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.register_who_body))
            Text(stringResource(R.string.register_how_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.register_how_body))
            Text(stringResource(R.string.register_status_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.register_status_body))
        }
    }
}
