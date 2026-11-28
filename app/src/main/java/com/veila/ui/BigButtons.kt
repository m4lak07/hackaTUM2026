package com.veila.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.ui.res.painterResource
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
import com.veila.ui.theme.AppShape
import com.veila.ui.theme.AppText

/** Large full-width button with a title and a short explanation underneath. */
@Composable
fun BigChoiceButton(title: String, subtitle: String, @DrawableRes trailingIcon: Int? = null, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        shape = AppShape.tile,
        modifier = Modifier.fillMaxWidth().heightIn(min = 104.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(vertical = 8.dp), horizontalAlignment = Alignment.Start) {
                Text(title, style = AppText.bigButtonTitle)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium)
            }
            // Optional icon on the right; the text stays in the box.
            trailingIcon?.let {
                Icon(painterResource(it), contentDescription = null, modifier = Modifier.padding(start = 12.dp).size(40.dp))
            }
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
