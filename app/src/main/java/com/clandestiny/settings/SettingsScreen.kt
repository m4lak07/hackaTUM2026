package com.clandestiny.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.clandestiny.R
import com.clandestiny.core.Disguise
import com.clandestiny.setup.DisguisePicker
import com.clandestiny.ui.AppScaffold

@Composable
fun SettingsScreen(
    hasPin: Boolean,
    disguise: Disguise,
    onDisguise: (Disguise) -> Unit,
    onSetPin: () -> Unit,
    onRemovePin: () -> Unit,
    onBack: () -> Unit,
    onQuickExit: () -> Unit,
    extra: @Composable () -> Unit = {},
) {
    AppScaffold(stringResource(R.string.settings), onQuickExit, onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.setup_disguise_title), style = MaterialTheme.typography.titleMedium)
            DisguisePicker(disguise, onDisguise)
            HorizontalDivider()
            Text(stringResource(R.string.pin), style = MaterialTheme.typography.titleMedium)
            OutlinedButton(onClick = onSetPin, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(if (hasPin) R.string.pin_change else R.string.setup_set_pin))
            }
            if (hasPin) {
                OutlinedButton(onClick = onRemovePin, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.pin_remove))
                }
            }
            extra()
        }
    }
}
