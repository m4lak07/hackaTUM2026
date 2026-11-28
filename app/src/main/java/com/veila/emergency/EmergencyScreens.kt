package com.veila.emergency

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.veila.R
import com.veila.region.RegionNumber
import com.veila.ui.AppScaffold
import com.veila.ui.theme.AppShape
import com.veila.ui.theme.AppText
import androidx.compose.ui.graphics.Color

@Composable
fun EmergencyScreen(
    helpNumbers: List<RegionNumber>,
    contact: EmergencyContact,
    message: String,
    preparing: Boolean,
    onDial: (String) -> Unit,
    onSms: () -> Unit,
    onEditMessage: () -> Unit,
    onEditContact: () -> Unit,
    onBack: (() -> Unit)? = null,
    onQuickExit: () -> Unit,
) {
    AppScaffold(stringResource(R.string.emergency), onQuickExit, onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (helpNumbers.isEmpty()) {
                Text(stringResource(R.string.emergency_no_numbers), style = MaterialTheme.typography.bodyLarge)
            }
            helpNumbers.forEach { n ->
                BigButton(stringResource(R.string.emergency_call_label, n.label, unbreakable(n.number)), icon = R.drawable.ic_phone) { onDial(n.number) }
                n.note?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text(stringResource(R.string.emergency_contact), style = MaterialTheme.typography.titleMedium)
            if (contact.phone.isNotBlank()) {
                val who = contact.name.ifBlank { contact.phone }
                Button(
                    onClick = onSms,
                    enabled = !preparing,
                    shape = AppShape.tile,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp),
                ) { Text(stringResource(R.string.emergency_send_message, who), style = AppText.homeTile) }
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(message, style = MaterialTheme.typography.bodyLarge)
                        if (contact.includeLocation) {
                            Text(stringResource(R.string.emergency_message_with_location), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                if (preparing) Text(stringResource(R.string.emergency_preparing))
                Text(
                    stringResource(R.string.emergency_contact_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onEditMessage) { Text(stringResource(R.string.emergency_change_message)) }
            } else if (contact.isSet) {
                Text(stringResource(R.string.emergency_needs_phone))
            }
            OutlinedButton(onClick = onEditContact, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(if (contact.isSet) R.string.emergency_edit_contact else R.string.emergency_set_contact))
            }
        }
    }
}

/** Keeps a phone number on one line: if the label wraps, the whole number moves to the next line. */
private fun unbreakable(number: String): String =
    number.replace(' ', '\u00A0').replace("/", "\u2060/\u2060")

@Composable
private fun BigButton(label: String, @DrawableRes icon: Int? = null, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = AppShape.tile,
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = Color.White),
        modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp),
    ) {
        if (icon == null) {
            Text(label, style = AppText.homeTile)
        } else {
            // Icon on the left, the text next to it.
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(icon), stringResource(R.string.call), Modifier.size(28.dp))
                Text(label, style = AppText.homeTile, modifier = Modifier.padding(start = 16.dp).weight(1f))
            }
        }
    }
}

@Composable
fun ContactEditScreen(
    draft: EmergencyContact,
    onChange: (EmergencyContact) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    onQuickExit: () -> Unit,
) {
    AppScaffold(stringResource(R.string.emergency_contact), onQuickExit, onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(draft.name, { onChange(draft.copy(name = it)) }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.contact_name)) }, singleLine = true)
            OutlinedTextField(draft.phone, { onChange(draft.copy(phone = it)) }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.contact_phone)) }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
            OutlinedTextField(draft.email, { onChange(draft.copy(email = it)) }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.contact_email)) }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
            Button(onClick = onSave, enabled = draft.isSet, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.save))
            }
        }
    }
}
