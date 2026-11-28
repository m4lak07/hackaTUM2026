package com.veila.legal

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
 * Renders one place's legal information in the same layout for every place: a warning only when
 * nothing has been checked for the place, then one card per topic (title, status pill, plain text, "Open source" links), then
 * "Last checked". Cards fold open on tap so the page stays short; [only] limits it to one topic
 * (used before capturing that kind of entry) and shows that card open.
 */
@Composable
fun LegalInfoBody(info: LegalInfo, onOpenSource: (String) -> Unit, only: LegalTopic? = null) {
    val accent = MaterialTheme.colorScheme.secondary // dark accent
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.legal_info_not_advice), style = MaterialTheme.typography.bodyMedium, color = accent)
        if (legalStatus(info) == LegalStatus.NO_CONTENT_AUDIO_WARNING) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Outlined.Info, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                Text(
                    stringResource(R.string.legal_no_content_warning),
                    style = MaterialTheme.typography.bodyMedium,
                    color = accent,
                )
            }
        }
        LegalTopic.entries.filter { only == null || it == only }.forEach { topic ->
            val s = info.section(topic) ?: return@forEach
            LegalTopicCard(
                title = legalTopicTitle(topic),
                status = if (german()) s.statusDe else s.statusEn,
                verified = s.verified,
                text = if (german()) s.textDe else s.textEn,
                sources = s.sources.map { it.url to it.verified },
                startOpen = only != null,
                onOpenSource = onOpenSource,
            )
        }
        if (!info.isEmpty) {
            Text(
                stringResource(
                    if (info.lawyerReviewed) R.string.card_checked_reviewed else R.string.card_checked,
                    info.lastChecked ?: "–",
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun LegalTopicCard(
    title: String,
    status: String,
    verified: Boolean,
    text: String,
    sources: List<Pair<String, Boolean>>,
    startOpen: Boolean,
    onOpenSource: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var open by rememberSaveable { mutableStateOf(startOpen) }
    val turn by animateFloatAsState(if (open) 180f else 0f, label = "chevron")
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier
                .clickable { open = !open }
                .padding(horizontal = 18.dp, vertical = 16.dp)
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.secondary,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    tint = colors.secondary,
                    modifier = Modifier.rotate(turn),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(status)
                if (!verified) Pill(stringResource(R.string.legal_section_not_verified), outlined = true)
            }
            if (open) {
                Text(text, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.sp, lineHeight = 27.sp))
                sources.forEach { (url, ok) ->
                    TextButton(
                        onClick = { onOpenSource(url) },
                        contentPadding = PaddingValues(horizontal = 0.dp),
                        colors = ButtonDefaults.textButtonColors(contentColor = colors.secondary),
                    ) {
                        Text(
                            stringResource(if (ok) R.string.card_source else R.string.legal_source_not_verified),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

/** A small rounded label in the dark accent on the light accent. */
@Composable
private fun Pill(label: String, outlined: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Text(
        label,
        style = MaterialTheme.typography.labelLarge,
        color = colors.secondary,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .then(
                if (outlined) Modifier.border(1.dp, colors.secondary, RoundedCornerShape(50))
                else Modifier.background(colors.secondaryContainer)
            )
            .padding(horizontal = 12.dp, vertical = 5.dp),
    )
}

/** A number label in the user's language, with "(not yet verified)" when its source failed. */
@Composable
fun legalNumberLabel(n: LegalNumber): String {
    val label = if (german()) n.labelDe else n.labelEn
    return if (n.notYetVerified) "$label (${stringResource(R.string.legal_not_yet_verified_short)})" else label
}
