package com.clandestiny.emergency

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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.clandestiny.R
import com.clandestiny.ui.AppScaffold
import com.clandestiny.ui.theme.AppShape
import com.clandestiny.ui.theme.AppText

@Composable
fun EmergencyScreen(
    contact: EmergencyContact,
    preparing: Boolean,
    onDial: (String) -> Unit,
    onSms: () -> Unit,
    onEmail: () -> Unit,
    onEditContact: () -> Unit,
    onBack: () -> Unit,
    onQuickExit: () -> Unit,
) {
    AppScaffold(stringResource(R.string.emergency), onQuickExit, onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BigButton(stringResource(R.string.emergency_call_110), stringResource(R.string.emergency_110_hint)) { onDial("110") }
            BigButton(stringResource(R.string.emergency_call_112), stringResource(R.string.emergency_112_hint)) { onDial("112") }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text(stringResource(R.string.emergency_contact), style = MaterialTheme.typography.titleMedium)
            if (contact.isSet) {
                val who = contact.name.ifBlank { contact.phone.ifBlank { contact.email } }
                if (contact.phone.isNotBlank()) {
                    Button(onClick = onSms, enabled = !preparing, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                        Text(stringResource(R.string.emergency_sms, who))
                    }
                }
                if (contact.email.isNotBlank()) {
                    OutlinedButton(onClick = onEmail, enabled = !preparing, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.emergency_email, who))
                    }
                }
                if (preparing) Text(stringResource(R.string.emergency_preparing))
                Text(
                    stringResource(R.string.emergency_contact_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(onClick = onEditContact, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(if (contact.isSet) R.string.emergency_edit_contact else R.string.emergency_set_contact))
            }
        }
    }
}

@Composable
private fun BigButton(label: String, hint: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = AppShape.tile,
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
        modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = AppText.homeTile)
            Text(hint, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun ContactEditScreen(
    draft: EmergencyContact,
    defaultMessage: String,
    onChange: (EmergencyContact) -> Unit,
    onToggleLocation: (Boolean) -> Unit,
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
            OutlinedTextField(draft.message, { onChange(draft.copy(message = it)) }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.contact_message)) }, placeholder = { Text(defaultMessage) })
            Row(
                Modifier.fillMaxWidth().toggleable(draft.includeLocation, role = Role.Checkbox, onValueChange = onToggleLocation),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = draft.includeLocation, onCheckedChange = null)
                Text(stringResource(R.string.contact_include_location), Modifier.padding(start = 8.dp))
            }
            Button(onClick = onSave, enabled = draft.isSet, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.save))
            }
        }
    }
}
