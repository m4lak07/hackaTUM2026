package com.veila.journal

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.veila.R
import com.veila.region.Region
import com.veila.region.RegionHeader
import com.veila.ui.AppScaffold
import com.veila.ui.theme.AppShape
import com.veila.ui.theme.AppText

/** The five entry options for the fixed place - same pictograms as the journal's history
 *  timeline, so the icon a person picks here is the one they'll recognise later in the list. */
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            RegionHeader(region)
            EntryTypeChoiceTile(stringResource(R.string.entry_note), entryTypeIcon(EntryType.NOTE)) { onPick(EntryType.NOTE) }
            EntryTypeChoiceTile(stringResource(R.string.entry_import), entryTypeIcon(EntryType.IMPORT)) { onPick(EntryType.IMPORT) }
            EntryTypeChoiceTile(stringResource(R.string.entry_photo), entryTypeIcon(EntryType.PHOTO)) { onPick(EntryType.PHOTO) }
            EntryTypeChoiceTile(stringResource(R.string.entry_audio), entryTypeIcon(EntryType.AUDIO)) { onPick(EntryType.AUDIO) }
            EntryTypeChoiceTile(stringResource(R.string.entry_medical), entryTypeIcon(EntryType.MEDICAL)) { onPick(EntryType.MEDICAL) }
        }
    }
}

/** One pictogram tile: the type's icon in a filled circle, its title, nothing else. */
@Composable
private fun EntryTypeChoiceTile(title: String, @DrawableRes icon: Int, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = AppShape.tile,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(56.dp),
            ) {
                Icon(
                    painterResource(icon),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(14.dp),
                )
            }
            Text(title, style = AppText.bigButtonTitle, modifier = Modifier.weight(1f))
        }
    }
}
