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

/**
 * Everything the legal gate screens show, for the fixed place, all expanded at once, plus the
 * help numbers for reference. Reachable any time from Home - "legal information", not advice.
 */
@Composable
fun LegalInfoScreen(
    guide: RegionGuide?,
    onOpenSource: (String) -> Unit,
    onCallNumber: (String) -> Unit,
    onBack: () -> Unit,
    onQuickExit: () -> Unit,
) {
    AppScaffold(stringResource(R.string.legal_info), onQuickExit, onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                stringResource(R.string.place_current, guide?.name ?: stringResource(R.string.place_not_chosen)),
                style = MaterialTheme.typography.titleLarge,
            )
            LegalTopicSection(stringResource(R.string.entry_audio), guide?.card(CardTopic.AUDIO), onOpenSource)
            LegalTopicSection(stringResource(R.string.entry_photo), guide?.card(CardTopic.PHOTOS), onOpenSource)
            LegalTopicSection(stringResource(R.string.entry_medical), guide?.card(CardTopic.MEDICAL), onOpenSource)
            Text(stringResource(R.string.legal_info_help_title), style = MaterialTheme.typography.titleMedium)
            guide?.help.orEmpty().forEach { n ->
                OutlinedButton(onClick = { onCallNumber(n.number) }, modifier = Modifier.fillMaxWidth()) {
                    Text("${n.label}: ${n.number}")
                }
            }
        }
    }
}

@Composable
private fun LegalTopicSection(title: String, card: LegalCard?, onOpenSource: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (card == null) Text(stringResource(R.string.card_not_checked)) else LegalCardBody(card, onOpenSource)
            }
        }
    }
}
