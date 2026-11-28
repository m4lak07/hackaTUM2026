package com.veila.legal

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
import com.veila.region.Region
import com.veila.region.RegionNumber
import com.veila.ui.AppScaffold

/**
 * Everything the legal gate screens show, for the fixed place, all expanded at once, plus the
 * help numbers for reference. Reachable any time from Home - "legal information", not advice.
 */
@Composable
fun LegalInfoScreen(
    region: Region?,
    info: LegalInfo,
    /** The place's standard numbers; used when the legal file doesn't list its own. */
    numbers: List<RegionNumber>,
    onOpenSource: (String) -> Unit,
    onCallNumber: (String) -> Unit,
    onBack: (() -> Unit)? = null,
    onQuickExit: () -> Unit,
) {
    AppScaffold(stringResource(R.string.legal_info), onQuickExit, onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                stringResource(R.string.place_current, region?.displayName ?: stringResource(R.string.place_not_chosen)),
                style = MaterialTheme.typography.titleLarge,
            )
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Column(Modifier.padding(12.dp)) { LegalInfoBody(info, onOpenSource) }
            }
            Text(stringResource(R.string.legal_info_help_title), style = MaterialTheme.typography.titleMedium)
            val own = info.numbers
            if (own != null) {
                own.forEach { n ->
                    OutlinedButton(onClick = { onCallNumber(n.number) }, modifier = Modifier.fillMaxWidth()) {
                        Text("${legalNumberLabel(n)}: ${n.number}")
                    }
                }
            } else {
                numbers.forEach { n ->
                    Column {
                        OutlinedButton(onClick = { onCallNumber(n.number) }, modifier = Modifier.fillMaxWidth()) {
                            Text("${n.label}: ${n.number}")
                        }
                        n.note?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
        }
    }
}
