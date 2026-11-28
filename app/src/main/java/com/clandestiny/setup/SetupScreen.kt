package com.clandestiny.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.clandestiny.R
import com.clandestiny.core.Disguise

/** Disguises offered in the UI. Period tracker joins once its decoy exists. */
val AVAILABLE_DISGUISES = listOf(Disguise.CLANDESTINY, Disguise.CALCULATOR)

@Composable
fun disguiseLabel(d: Disguise): String = stringResource(
    when (d) {
        Disguise.CLANDESTINY -> R.string.disguise_clandestiny
        Disguise.CALCULATOR -> R.string.disguise_calculator
        Disguise.PERIOD_TRACKER -> R.string.disguise_period
    }
)

@Composable
fun DisguisePicker(selected: Disguise, onSelect: (Disguise) -> Unit) {
    Column {
        AVAILABLE_DISGUISES.forEach { d ->
            Row(
                Modifier.fillMaxWidth().selectable(selected = d == selected, onClick = { onSelect(d) }).padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = d == selected, onClick = { onSelect(d) })
                Text(disguiseLabel(d))
            }
        }
        if (selected != Disguise.CLANDESTINY) {
            Text(
                stringResource(R.string.disguise_swipe_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** First run: choose a disguise, then set a PIN (recommended) or skip. */
@Composable
fun SetupScreen(initial: Disguise, onSetPin: (Disguise) -> Unit, onSkipPin: (Disguise) -> Unit) {
    var disguise by remember { mutableStateOf(initial) }
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.setup_welcome), style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(R.string.setup_intro))
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.setup_disguise_title), style = MaterialTheme.typography.titleMedium)
            DisguisePicker(disguise) { disguise = it }
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.setup_pin_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.setup_pin_body))
            Button(onClick = { onSetPin(disguise) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.setup_set_pin))
            }
            OutlinedButton(onClick = { onSkipPin(disguise) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.setup_skip_pin))
            }
        }
    }
}
