package com.veila.help

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.painterResource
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
import com.veila.R
import com.veila.ui.AppScaffold
import com.veila.ui.BigBackButton
import com.veila.ui.BigChoiceButton
import com.veila.ui.theme.AppShape
import com.veila.ui.theme.AppText

@Composable
fun placeTypeLabel(type: PlaceType): String = stringResource(
    when (type) {
        PlaceType.HOSPITAL -> R.string.place_hospital
        PlaceType.CLINIC -> R.string.place_clinic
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
    onBack: (() -> Unit)? = null,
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
    sortedByDistance: Boolean,
    locating: Boolean,
    onAllCategories: () -> Unit,
    onCallNumber: (String) -> Unit,
    onSortName: () -> Unit,
    onSortDistance: () -> Unit,
    onOpenPlace: (HelpPlace) -> Unit,
    onShowMap: () -> Unit,
    onQuickExit: () -> Unit,
) {
    // Back to all categories is the arrow in the top-left corner, next to the title.
    AppScaffold(categoryTitle(category), onQuickExit, onBack = onAllCategories) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (category == HelpCategory.SHELTERS) {
                item { InfoCard(stringResource(R.string.shelters_secret_note)) }
            }
            items(contacts, key = { "c-" + it.id }) { ContactCard(it, onCallNumber) }
            if (category.showsPlaces) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.help_nearby), style = MaterialTheme.typography.titleLarge)
                        DataNotice(attribution, fetched)
                        // "Show map" on the left, the sort menu on the right of the same row.
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(onClick = onShowMap) { Text(stringResource(R.string.help_show_map)) }
                            Spacer(Modifier.weight(1f))
                            SortMenu(sortedByDistance, onSortName, onSortDistance)
                        }
                        SmallNote(
                            stringResource(
                                when {
                                    locating -> R.string.help_locating
                                    sortedByDistance -> R.string.help_sorted_distance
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
private fun ContactCard(c: ContactUi, onCall: (String) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(c.name, style = MaterialTheme.typography.titleLarge)
            if (c.description.isNotBlank()) Text(c.description, style = MaterialTheme.typography.bodyMedium)
            c.phone?.let { phone ->
                Button(
                    onClick = { onCall(phone) },
                    shape = AppShape.tile,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                ) {
                    // Phone icon and the number, centred in the button.
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.ic_phone), stringResource(R.string.call), Modifier.size(28.dp))
                        Text(phone, style = AppText.homeTile, modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
    }
}

/** Sort icon button (same height as the buttons next to it) with a drop-down of the two orders. */
@Composable
private fun SortMenu(sortedByDistance: Boolean, onSortName: () -> Unit, onSortDistance: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedIconButton(
            onClick = { open = true },
            shape = ButtonDefaults.outlinedShape,
            modifier = Modifier.height(ButtonDefaults.MinHeight).width(ButtonDefaults.MinHeight + 16.dp),
        ) {
            Icon(painterResource(R.drawable.ic_sort), stringResource(R.string.help_sort))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            SortOption(stringResource(R.string.help_sort_name), selected = !sortedByDistance) { open = false; onSortName() }
            SortOption(stringResource(R.string.help_sort_distance), selected = sortedByDistance) { open = false; onSortDistance() }
        }
    }
}

@Composable
private fun SortOption(label: String, selected: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        onClick = onClick,
        trailingIcon = if (selected) ({ Icon(Icons.Filled.Check, contentDescription = null) }) else null,
    )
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
            p.nameEn?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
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
