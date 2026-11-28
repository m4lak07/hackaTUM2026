package com.veila.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MenuAnchorType
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.veila.R
import com.veila.core.PIN_MAX
import com.veila.core.PIN_MIN
import com.veila.core.ThemeMode
import com.veila.ui.AppScaffold

enum class PinFormMessage { TOO_SHORT, MISMATCH, SAVED, REMOVED }

data class PinFormState(
    val newPin: String = "",
    val confirmPin: String = "",
    val message: PinFormMessage? = null,
)

@Composable
fun SettingsScreen(
    hasPin: Boolean,
    form: PinFormState,
    placeName: String?,
    onNewPin: (String) -> Unit,
    onConfirmPin: (String) -> Unit,
    onSavePin: () -> Unit,
    onRemovePin: () -> Unit,
    onChangePlace: () -> Unit,
    themeMode: ThemeMode,
    onThemeMode: (ThemeMode) -> Unit,
    emergencyMessage: String,
    messageIncludesLocation: Boolean,
    messageSaved: Boolean,
    onEmergencyMessage: (String) -> Unit,
    onMessageLocation: (Boolean) -> Unit,
    onSaveMessage: () -> Unit,
    onResetMessage: () -> Unit,

    onBack: (() -> Unit)? = null,
    onQuickExit: () -> Unit,
) {
    AppScaffold(stringResource(R.string.settings), onQuickExit, onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.pin), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(if (hasPin) R.string.pin_status_on else R.string.pin_status_off))
            val digits = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
            OutlinedTextField(
                form.newPin, { onNewPin(it.filter(Char::isDigit).take(PIN_MAX)) }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.pin_new)) }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), keyboardOptions = digits,
            )
            OutlinedTextField(
                form.confirmPin, { onConfirmPin(it.filter(Char::isDigit).take(PIN_MAX)) }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.pin_confirm)) }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), keyboardOptions = digits,
            )
            form.message?.let {
                Text(
                    when (it) {
                        PinFormMessage.TOO_SHORT -> stringResource(R.string.pin_length_hint, PIN_MIN, PIN_MAX)
                        PinFormMessage.MISMATCH -> stringResource(R.string.pin_mismatch)
                        PinFormMessage.SAVED -> stringResource(R.string.pin_saved)
                        PinFormMessage.REMOVED -> stringResource(R.string.pin_removed)
                    },
                    color = if (it == PinFormMessage.TOO_SHORT || it == PinFormMessage.MISMATCH)
                        MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
            }
            Button(onClick = onSavePin, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(if (hasPin) R.string.pin_change else R.string.pin_set))
            }
            if (hasPin) {
                OutlinedButton(onClick = onRemovePin, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.pin_remove))
                }
            }
            Text(
                stringResource(R.string.settings_place_label, placeName ?: stringResource(R.string.place_not_chosen)),
                style = MaterialTheme.typography.titleMedium,
            )
            OutlinedButton(onClick = onChangePlace, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.settings_change_place))
            }
            Text(stringResource(R.string.settings_theme_title), style = MaterialTheme.typography.titleMedium)
            ThemeDropdown(themeMode, onThemeMode)
            HorizontalDivider()
            Text(stringResource(R.string.settings_message_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.settings_message_body), style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(
                emergencyMessage, onEmergencyMessage, Modifier.fillMaxWidth().heightIn(min = 120.dp),
                label = { Text(stringResource(R.string.settings_message_title)) },
            )
            Row(
                Modifier.fillMaxWidth().toggleable(messageIncludesLocation, role = Role.Checkbox, onValueChange = onMessageLocation),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = messageIncludesLocation, onCheckedChange = null)
                Text(stringResource(R.string.contact_include_location), Modifier.padding(start = 8.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onSaveMessage) { Text(stringResource(R.string.save)) }
                OutlinedButton(onClick = onResetMessage) { Text(stringResource(R.string.settings_message_reset)) }
            }
            if (messageSaved) Text(stringResource(R.string.settings_message_saved), color = MaterialTheme.colorScheme.primary)
        }
    }
}

/** Drop-down with the three theme choices: system default, light, dark. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThemeDropdown(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = stringResource(selected.label()),
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            ThemeMode.entries.forEach { mode ->
                DropdownMenuItem(
                    text = { Text(stringResource(mode.label())) },
                    onClick = { onSelect(mode); expanded = false },
                )
            }
        }
    }
}

private fun ThemeMode.label(): Int = when (this) {
    ThemeMode.SYSTEM -> R.string.theme_system
    ThemeMode.LIGHT -> R.string.theme_light
    ThemeMode.DARK -> R.string.theme_dark
}
