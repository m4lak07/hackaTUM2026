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
import java.util.Locale

private fun german() = Locale.getDefault().language == "de"

@Composable
fun legalTopicTitle(topic: LegalTopic): String = stringResource(
    when (topic) {
        LegalTopic.AUDIO -> R.string.legal_topic_audio
        LegalTopic.PHOTO -> R.string.legal_topic_photo
        LegalTopic.MEDICAL -> R.string.legal_topic_medical
    }
)

/**
 * Renders one place's legal information in the same layout for every place: red sample-text
 * warning, then per topic a title, status label, plain text and one "Open source" link per URL,
 * then "Last checked". [only] limits it to one topic (used before capturing that kind of entry).
 */
@Composable
fun LegalInfoBody(info: LegalInfo, onOpenSource: (String) -> Unit, only: LegalTopic? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(
                if (legalStatus(info) == LegalStatus.NO_CONTENT_AUDIO_WARNING) R.string.legal_no_content_warning
                else R.string.legal_sample_warning
            ),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.error,
        )
        LegalTopic.entries.filter { only == null || it == only }.forEach { topic ->
            val s = info.section(topic) ?: return@forEach
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(legalTopicTitle(topic), style = MaterialTheme.typography.titleMedium)
                Text(
                    if (german()) s.statusDe else s.statusEn,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (!s.verified) {
                    Text(
                        stringResource(R.string.legal_section_not_verified),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Text(if (german()) s.textDe else s.textEn)
                s.sources.forEach { src ->
                    TextButton(onClick = { onOpenSource(src.url) }) {
                        Text(
                            if (src.verified) stringResource(R.string.card_source)
                            else stringResource(R.string.legal_source_not_verified)
                        )
                    }
                }
            }
        }
        if (!info.isEmpty) {
            Text(
                stringResource(
                    if (info.lawyerReviewed) R.string.card_checked_reviewed else R.string.card_checked,
                    info.lastChecked ?: "–",
                ),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

/** A number label in the user's language, with "(not yet verified)" when its source failed. */
@Composable
fun legalNumberLabel(n: LegalNumber): String {
    val label = if (german()) n.labelDe else n.labelEn
    return if (n.notYetVerified) "$label (${stringResource(R.string.legal_not_yet_verified_short)})" else label
}
