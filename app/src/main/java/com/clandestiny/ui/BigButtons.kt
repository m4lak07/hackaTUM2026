package com.clandestiny.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.clandestiny.ui.theme.AppShape
import com.clandestiny.ui.theme.AppText

/** Large full-width button with a title and a short explanation underneath. */
@Composable
fun BigChoiceButton(title: String, subtitle: String, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        shape = AppShape.tile,
        modifier = Modifier.fillMaxWidth().heightIn(min = 104.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.Start) {
            Text(title, style = AppText.bigButtonTitle)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Large, easy-to-hit back button shown at the top of a screen. */
@Composable
fun BigBackButton(label: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = AppShape.tile,
        contentPadding = ButtonDefaults.ContentPadding,
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
    ) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
        Text(label, style = AppText.homeTile, modifier = Modifier.padding(start = 12.dp))
    }
}
