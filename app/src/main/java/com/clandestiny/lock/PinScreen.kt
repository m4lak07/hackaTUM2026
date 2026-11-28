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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clandestiny.R

const val PIN_MIN = 4
const val PIN_MAX = 8

/** Asks for the existing PIN. [check] returns true when correct; [lockoutMs] reports a wait after too many tries. */
@Composable
fun PinEntryScreen(check: (String) -> Boolean, lockoutMs: () -> Long, onSuccess: () -> Unit) {
    var error by remember { mutableStateOf<String?>(null) }
    val wrong = stringResource(R.string.pin_wrong)
    val wait = stringResource(R.string.pin_wait)
    PinPad(title = stringResource(R.string.pin_enter), error = error) { pin ->
        when {
            lockoutMs() > 0 -> { error = wait.format(lockoutMs() / 1000 + 1); false }
            check(pin) -> { onSuccess(); true }
            else -> { error = if (lockoutMs() > 0) wait.format(lockoutMs() / 1000 + 1) else wrong; false }
        }
    }
}

/** Creates a new PIN: enter it twice. */
@Composable
fun PinCreateScreen(onCreated: (String) -> Unit, onCancel: () -> Unit) {
    var first by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val mismatch = stringResource(R.string.pin_mismatch)
    PinPad(
        title = stringResource(if (first == null) R.string.pin_create else R.string.pin_confirm),
        error = error,
        hint = stringResource(R.string.pin_length_hint, PIN_MIN, PIN_MAX),
        onCancel = onCancel,
    ) { pin ->
        val f = first
        when {
            f == null -> { first = pin; error = null; false }
            f == pin -> { onCreated(pin); true }
            else -> { first = null; error = mismatch; false }
        }
    }
}

/** Number pad with dots. [onSubmit] returns true if the entry was accepted. */
@Composable
private fun PinPad(
    title: String,
    error: String?,
    hint: String? = null,
    onCancel: (() -> Unit)? = null,
    onSubmit: (String) -> Boolean,
) {
    var pin by remember(title) { mutableStateOf("") }
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(title, style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(16.dp))
            Text(
                if (pin.isEmpty()) " " else "●".repeat(pin.length),
                fontSize = 28.sp,
                letterSpacing = 8.sp,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                error ?: hint ?: " ",
                color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
            val keys = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("⌫", "0", "OK"))
            Column(Modifier.widthIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                keys.forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        row.forEach { key ->
                            TextButton(
                                onClick = {
                                    when (key) {
                                        "⌫" -> pin = pin.dropLast(1)
                                        "OK" -> if (pin.length >= PIN_MIN) { onSubmit(pin); pin = "" }
                                        else -> if (pin.length < PIN_MAX) pin += key
                                    }
                                },
                                modifier = Modifier.size(80.dp),
                            ) { Text(key, fontSize = 26.sp) }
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
