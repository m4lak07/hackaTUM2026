package com.veila.journal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.veila.R
import com.veila.legal.LegalInfo
import com.veila.legal.LegalInfoBody
import com.veila.legal.LegalTopic
import com.veila.region.SafetyNoticeCard
import com.veila.ui.AppScaffold

/**
 * Full-screen "what you're allowed to do" step, shown every time Photo/Audio/Medical is opened
 * from the entry-type list - the legal wording must be seen, not just available behind a tap.
 * There is one legal blob per place (not per entry type), so all three types show the same gate.
 */
@Composable
fun LegalGateScreen(
    info: LegalInfo,
    /** The topic of the entry about to be captured; null shows all topics. */
    topic: LegalTopic?,
    onOpenSource: (String) -> Unit,
    onContinue: () -> Unit,
    onBack: () -> Unit,
    onQuickExit: () -> Unit,
) {
    AppScaffold(stringResource(R.string.legal_info), onQuickExit, onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SafetyNoticeCard()
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Column(Modifier.padding(16.dp)) { LegalInfoBody(info, onOpenSource, only = topic) }
            }
            Button(onClick = onContinue, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.legal_gate_continue))
            }
        }
    }
}
