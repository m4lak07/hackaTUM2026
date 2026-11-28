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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.veila.R
import com.veila.core.PIN_MAX
import com.veila.core.PIN_MIN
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
    onBack: () -> Unit,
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
        }
    }
}
