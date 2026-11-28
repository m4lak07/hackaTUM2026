package com.veila.legal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.veila.R

/** Renders one region's [LegalInfo] in full - no tap-to-expand, the warning always shows first. */
@Composable
fun LegalInfoBody(info: LegalInfo, onOpenSource: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(
                if (legalStatus(info) == LegalStatus.NO_CONTENT_AUDIO_WARNING) R.string.legal_no_content_warning
                else R.string.legal_not_yet_verified
            ),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.error,
        )
        if (info.whatToRecord.isNotBlank()) {
            Text(stringResource(R.string.legal_what_to_record), style = MaterialTheme.typography.titleSmall)
            Text(info.whatToRecord)
        }
        if (info.admissibility.isNotBlank()) {
            Text(stringResource(R.string.legal_admissibility), style = MaterialTheme.typography.titleSmall)
            Text(info.admissibility)
        }
        if (info.steps.isNotEmpty()) {
            Text(stringResource(R.string.legal_steps), style = MaterialTheme.typography.titleSmall)
            info.steps.forEach { Text("• $it") }
        }
        if (info.caveats.isNotBlank()) {
            Text(stringResource(R.string.legal_caveats), style = MaterialTheme.typography.titleSmall)
            Text(info.caveats)
        }
        info.sourceUrl?.let { url ->
            TextButton(onClick = { onOpenSource(url) }) { Text(stringResource(R.string.card_source)) }
        }
    }
}
