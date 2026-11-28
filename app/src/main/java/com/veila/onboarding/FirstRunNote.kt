package com.veila.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import com.veila.R
import com.veila.ui.theme.BrandFont

/** Shown once, on first launch: explains the calculator disguise and how to get in. */
@Composable
fun FirstRunNote(onDone: () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // The app's name is set in the primary brand font and colour; the rest of the title in the app font.
            val title = stringResource(R.string.first_run_title)
            val name = stringResource(R.string.app_name)
            val brand = MaterialTheme.colorScheme.primary
            Text(
                buildAnnotatedString {
                    append(title)
                    val at = title.indexOf(name)
                    if (at >= 0) addStyle(SpanStyle(fontFamily = BrandFont, color = brand), at, at + name.length)
                },
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(stringResource(R.string.first_run_intro))
            Text(stringResource(R.string.first_run_disguise_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.first_run_disguise_body))
            Text(stringResource(R.string.first_run_enter_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.first_run_enter_body))
            Text(stringResource(R.string.first_run_pin_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.first_run_pin_body))
            Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.first_run_ok)) }
        }
    }
}
