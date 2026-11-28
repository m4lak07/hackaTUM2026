package com.veila.journal.legaladvice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.veila.R
import com.veila.journal.EntryType
import com.veila.journal.chain.ChainRecord
import com.veila.ui.AppScaffold

/** Small prototype note on every screen of this flow. "Nothing is sent yet" only while the app
 *  is not connected to the case server (then it really sends nothing). */
@Composable
private fun DemoBanner(connected: Boolean) {
    Text(
        stringResource(if (connected) R.string.legal_advice_prototype_line else R.string.legal_advice_prototype_not_sent),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun failureText(failure: ApiFailure): String = stringResource(
    when (failure) {
        ApiFailure.OFFLINE -> R.string.legal_advice_error_offline
        ApiFailure.NO_LAWYER_KEY -> R.string.legal_advice_error_no_lawyer
        ApiFailure.RATE_LIMITED -> R.string.legal_advice_error_rate
        ApiFailure.FAILED -> R.string.legal_advice_error_failed
    }
)

@Composable
private fun entryTypeLabel(type: EntryType): String = stringResource(
    when (type) {
        EntryType.NOTE -> R.string.timeline_type_note
        EntryType.IMPORT -> R.string.timeline_type_import
        EntryType.PHOTO -> R.string.timeline_type_photo
        EntryType.AUDIO -> R.string.timeline_type_audio
        EntryType.MEDICAL -> R.string.timeline_type_medical
    }
)

/** Region isn't Germany: no backend/selection flow exists for other places yet. */
@Composable
fun LegalAdviceUnavailableScreen(onSeeHelp: () -> Unit, onBack: () -> Unit, onQuickExit: () -> Unit) {
    AppScaffold(stringResource(R.string.legal_advice), onQuickExit, onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.legal_advice_unavailable_title), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.legal_advice_unavailable_body))
            Button(onClick = onSeeHelp, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.legal_advice_unavailable_help))
            }
        }
    }
}

/** Screen 1 of 3: what happens, what's sent, who can read it, the emergency note. */
@Composable
fun LegalAdviceIntroScreen(connected: Boolean, onContinue: () -> Unit, onEmergency: () -> Unit, onBack: () -> Unit, onQuickExit: () -> Unit) {
    AppScaffold(stringResource(R.string.legal_advice), onQuickExit, onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DemoBanner(connected)
            Text(stringResource(R.string.legal_advice_intro_body1))
            Text(stringResource(R.string.legal_advice_intro_body2))
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.legal_advice_intro_body3))
                    TextButton(onClick = onEmergency) { Text(stringResource(R.string.legal_advice_intro_emergency_link)) }
                }
            }
            Text(stringResource(R.string.legal_advice_intro_medical_note), style = MaterialTheme.typography.bodySmall)
            Button(onClick = onContinue, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.legal_advice_intro_continue))
            }
        }
    }
}

/**
 * Screen 2 of 3: select entries, an optional question and conflict-check names, then an
 * internal review step with the exact summary of what will be sent and the explicit consent
 * tap - two sub-steps of one screen, per the brief's "3 screens".
 */
@Composable
fun LegalAdviceSelectScreen(
    entries: List<ChainRecord>,
    selectedIds: Set<String>,
    question: String,
    conflictNames: String,
    reviewing: Boolean,
    sending: Boolean,
    connected: Boolean,
    includeName: Boolean,
    senderName: String,
    filesLeftOut: Int,
    sendError: ApiFailure?,
    canSend: Boolean,
    onIncludeNameChange: (Boolean) -> Unit,
    onSenderNameChange: (String) -> Unit,
    onToggle: (String) -> Unit,
    onSelectAll: () -> Unit,
    onQuestionChange: (String) -> Unit,
    onConflictNamesChange: (String) -> Unit,
    onReview: () -> Unit,
    onCancelReview: () -> Unit,
    onConsentSend: () -> Unit,
    onBack: () -> Unit,
    onQuickExit: () -> Unit,
) {
    val title = stringResource(if (reviewing) R.string.legal_advice_review_title else R.string.legal_advice_select_title)
    AppScaffold(title, onQuickExit, if (reviewing) onCancelReview else onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DemoBanner(connected)
            if (reviewing) {
                Text(
                    stringResource(R.string.legal_advice_review_entries_count, selectedIds.size),
                    style = MaterialTheme.typography.titleMedium,
                )
                entries.filter { it.id in selectedIds }.forEach { entry ->
                    Text("• ${entryTypeLabel(entry.type)} — ${entry.deviceTimeIso}")
                }
                question.takeIf { it.isNotBlank() }?.let { Text(stringResource(R.string.legal_advice_review_question, it)) }
                conflictNames.takeIf { it.isNotBlank() }?.let { Text(stringResource(R.string.legal_advice_review_names, it)) }
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Text(
                        stringResource(R.string.legal_advice_confidentiality_note),
                        Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (connected) {
                    Text(stringResource(R.string.legal_advice_text_only), style = MaterialTheme.typography.bodyMedium)
                    if (filesLeftOut > 0) {
                        Text(stringResource(R.string.legal_advice_text_only_left_out, filesLeftOut), style = MaterialTheme.typography.bodySmall)
                    }
                    Text(stringResource(R.string.legal_advice_sender_title), style = MaterialTheme.typography.titleSmall)
                    Row(
                        Modifier.fillMaxWidth().selectable(!includeName, role = Role.RadioButton) { onIncludeNameChange(false) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = !includeName, onClick = null)
                        Text(stringResource(R.string.legal_advice_send_without_name), Modifier.padding(start = 8.dp))
                    }
                    Row(
                        Modifier.fillMaxWidth().selectable(includeName, role = Role.RadioButton) { onIncludeNameChange(true) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = includeName, onClick = null)
                        Text(stringResource(R.string.legal_advice_send_with_name), Modifier.padding(start = 8.dp))
                    }
                    if (includeName) {
                        OutlinedTextField(
                            value = senderName,
                            onValueChange = onSenderNameChange,
                            label = { Text(stringResource(R.string.legal_advice_name_label)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                        Text(
                            stringResource(R.string.legal_advice_identify_warning),
                            Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                Text(stringResource(R.string.legal_advice_consent_text), style = MaterialTheme.typography.bodyMedium)
                sendError?.let {
                    Text(failureText(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
                Button(
                    onClick = onConsentSend,
                    enabled = if (connected) canSend else !sending,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) { Text(stringResource(if (sending) R.string.legal_advice_sending else R.string.legal_advice_consent_button)) }
                OutlinedButton(onClick = onCancelReview, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.legal_advice_back_to_select))
                }
            } else {
                if (entries.isEmpty()) {
                    Text(stringResource(R.string.legal_advice_select_empty))
                } else {
                    OutlinedButton(onClick = onSelectAll, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.legal_advice_select_all))
                    }
                    entries.forEach { entry ->
                        val checked = entry.id in selectedIds
                        Row(
                            Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox, onValueChange = { onToggle(entry.id) }),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = checked, onCheckedChange = null)
                            Text("${entryTypeLabel(entry.type)} — ${entry.deviceTimeIso}", Modifier.padding(start = 8.dp))
                        }
                    }
                }
                OutlinedTextField(
                    value = question,
                    onValueChange = onQuestionChange,
                    label = { Text(stringResource(R.string.legal_advice_question_label)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = conflictNames,
                    onValueChange = onConflictNamesChange,
                    label = { Text(stringResource(R.string.legal_advice_conflict_names_label)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(stringResource(R.string.legal_advice_conflict_names_why), style = MaterialTheme.typography.bodySmall)
                Button(onClick = onReview, enabled = selectedIds.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.legal_advice_review_button))
                }
            }
        }
    }
}

private fun statusLabelRes(status: LegalAdviceStatus): Int = when (status) {
    LegalAdviceStatus.SENT -> R.string.legal_advice_status_sent
    LegalAdviceStatus.OPENED -> R.string.legal_advice_status_opened
    LegalAdviceStatus.ANSWERED -> R.string.legal_advice_status_answered
    LegalAdviceStatus.WITHDRAWN -> R.string.legal_advice_status_withdrawn
}

/** Screen 3 of 3: current status, the fixed-template answer once ready, withdraw and the
 *  demo-only status-advance controls. */
@Composable
fun LegalAdviceStatusScreen(
    request: LegalAdviceRequest,
    connected: Boolean,
    checkingReply: Boolean,
    replyCheck: LegalAdviceViewModel.ReplyCheck?,
    onCheckReply: () -> Unit,
    onWithdraw: () -> Unit,
    onSimulateAdvance: () -> Unit,
    onBack: () -> Unit,
    onQuickExit: () -> Unit,
) {
    var confirmingWithdraw by remember { mutableStateOf(false) }
    AppScaffold(stringResource(R.string.legal_advice_status_title), onQuickExit, onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DemoBanner(connected && request.isUploaded)
            Text(stringResource(statusLabelRes(request.status)), style = MaterialTheme.typography.titleLarge)

            if (request.isUploaded) {
                Text(stringResource(R.string.legal_advice_case_code, request.caseCode!!), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(if (request.sentWithName) R.string.legal_advice_case_code_named else R.string.legal_advice_case_code_no_name),
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            if (request.status == LegalAdviceStatus.ANSWERED && request.answer != null) {
                AnswerCard(request.answer, real = request.isUploaded)
            } else if (request.isUploaded) {
                Text(stringResource(R.string.legal_advice_reply_not_guaranteed), style = MaterialTheme.typography.bodyMedium)
                replyCheck?.let {
                    Text(
                        stringResource(
                            when (it) {
                                LegalAdviceViewModel.ReplyCheck.NONE_YET -> R.string.legal_advice_reply_none_yet
                                LegalAdviceViewModel.ReplyCheck.OFFLINE -> R.string.legal_advice_error_offline_short
                                LegalAdviceViewModel.ReplyCheck.FAILED -> R.string.legal_advice_reply_failed
                            }
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Button(onClick = onCheckReply, enabled = !checkingReply, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Text(stringResource(if (checkingReply) R.string.legal_advice_checking else R.string.legal_advice_check_reply))
                }
            }

            // Withdraw and the demo status buttons belong to the on-device demo only: an uploaded
            // case can't be withdrawn from the server in this prototype, so the button is not shown.
            if (request.canWithdraw && !request.isUploaded) {
                if (request.status == LegalAdviceStatus.OPENED) {
                    Text(stringResource(R.string.legal_advice_withdraw_after_opened), style = MaterialTheme.typography.bodySmall)
                }
                OutlinedButton(onClick = { confirmingWithdraw = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.legal_advice_withdraw_button))
                }
            }

            if (!request.isUploaded) when (request.status) {
                LegalAdviceStatus.SENT -> Button(onClick = onSimulateAdvance, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.legal_advice_simulate_to_opened))
                }
                LegalAdviceStatus.OPENED -> Button(onClick = onSimulateAdvance, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.legal_advice_simulate_to_answered))
                }
                else -> {}
            }
        }
    }
    if (confirmingWithdraw) {
        AlertDialog(
            onDismissRequest = { confirmingWithdraw = false },
            title = { Text(stringResource(R.string.legal_advice_withdraw_confirm_title)) },
            text = {
                Text(
                    stringResource(
                        if (request.status == LegalAdviceStatus.OPENED) R.string.legal_advice_withdraw_after_opened
                        else R.string.legal_advice_withdraw_before_opened
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmingWithdraw = false; onWithdraw() }) {
                    Text(stringResource(R.string.legal_advice_withdraw_confirm_yes))
                }
            },
            dismissButton = { TextButton(onClick = { confirmingWithdraw = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun AnswerCard(answer: LegalAdviceAnswer, real: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (real) {
            Text(stringResource(R.string.legal_advice_reply_title), style = MaterialTheme.typography.titleMedium)
        } else {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Text(
                    stringResource(R.string.legal_advice_answer_placeholder_banner),
                    Modifier.padding(12.dp),
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        }
        LabeledAnswerText(R.string.legal_advice_answer_documents_well_label, answer.documentsWell)
        LabeledAnswerText(R.string.legal_advice_answer_missing_label, answer.missingOrUnclear)
        LabeledAnswerText(R.string.legal_advice_answer_next_steps_label, answer.nextSteps)
        LabeledAnswerText(R.string.legal_advice_answer_outcome_label, answer.expectedOutcome)
        LabeledAnswerText(R.string.legal_advice_answer_further_help_label, answer.furtherHelp)
        // Users never see the lawyer's name: real replies show only the date.
        Text(
            if (answer.lawyerName.isBlank()) stringResource(R.string.legal_advice_reply_received, answer.dateIso.take(10))
            else stringResource(R.string.legal_advice_answer_signature, answer.lawyerName, answer.barChamber, answer.dateIso),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun LabeledAnswerText(labelRes: Int, value: String) {
    if (value.isBlank()) return
    Column {
        Text(stringResource(labelRes), style = MaterialTheme.typography.titleSmall)
        Text(value)
    }
}
