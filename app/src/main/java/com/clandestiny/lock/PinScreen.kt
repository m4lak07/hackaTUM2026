package com.clandestiny.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.clandestiny.R
import com.clandestiny.ui.theme.AppText

private val KEYS = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("⌫", "0", "OK"))

/** Number pad for unlocking or creating a PIN. Display only; [PinController] holds the logic. */
@Composable
fun PinScreen(
    state: PinUiState,
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    onSubmit: () -> Unit,
    onCancel: (() -> Unit)? = null,
) {
    val title = stringResource(
        when (state.mode) {
            PinMode.UNLOCK -> R.string.pin_enter
            PinMode.CREATE -> R.string.pin_create
            PinMode.CONFIRM -> R.string.pin_confirm
        }
    )
    val message = when (state.error) {
        PinError.WRONG -> stringResource(R.string.pin_wrong)
        PinError.MISMATCH -> stringResource(R.string.pin_mismatch)
        PinError.LOCKED -> stringResource(R.string.pin_wait, state.waitSeconds)
        null -> if (state.mode == PinMode.UNLOCK) " " else stringResource(R.string.pin_length_hint, PIN_MIN, PIN_MAX)
    }

    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(title, style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(16.dp))
            Text(if (state.length == 0) " " else "●".repeat(state.length), style = AppText.pinDots)
            Spacer(Modifier.height(8.dp))
            Text(
                message,
                color = if (state.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
            Column(Modifier.widthIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                KEYS.forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        row.forEach { key ->
                            TextButton(
                                onClick = {
                                    when (key) {
                                        "⌫" -> onBackspace()
                                        "OK" -> onSubmit()
                                        else -> onDigit(key[0])
                                    }
                                },
                                modifier = Modifier.size(80.dp),
                            ) { Text(key, style = AppText.pinKey) }
                        }
                    }
                }
            }
            if (onCancel != null) {
                Spacer(Modifier.height(16.dp))
                TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) }
            }
        }
    }
}
