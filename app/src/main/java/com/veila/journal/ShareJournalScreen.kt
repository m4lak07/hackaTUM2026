package com.veila.journal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.veila.R
import com.veila.ui.AppScaffold

/**
 * Share the whole journal as an unencrypted text file by email. Nothing happens until the box is
 * ticked, the warning is read and the final dialog is confirmed.
 */
@Composable
fun ShareJournalScreen(
    contactEmail: String?,
    includeAll: Boolean,
    confirming: Boolean,
    preparing: Boolean,
    onIncludeAll: (Boolean) -> Unit,
    onShare: () -> Unit,
    onConfirm: () -> Unit,
    onCancelConfirm: () -> Unit,
    onSetUpContact: () -> Unit,
    onBack: () -> Unit,
    onQuickExit: () -> Unit,
) {
    AppScaffold(stringResource(R.string.share_title), onQuickExit, onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.share_warning_title), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.share_warning_body))
                }
            }
            Text(stringResource(R.string.share_what_body), style = MaterialTheme.typography.bodyMedium)
            if (contactEmail.isNullOrBlank()) {
                Text(stringResource(R.string.share_needs_email))
                Button(onClick = onSetUpContact, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.share_add_email))
                }
            } else {
                Text(stringResource(R.string.share_to, contactEmail), style = MaterialTheme.typography.titleSmall)
                Row(
                    Modifier.fillMaxWidth().toggleable(includeAll, role = Role.Checkbox, onValueChange = onIncludeAll),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = includeAll, onCheckedChange = null)
                    Text(stringResource(R.string.share_include_all), Modifier.padding(start = 8.dp))
                }
                Button(
                    onClick = onShare,
                    enabled = includeAll && !preparing,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) { Text(stringResource(if (preparing) R.string.share_preparing else R.string.share_button)) }
            }
        }
    }
    if (confirming) {
        AlertDialog(
            onDismissRequest = onCancelConfirm,
            title = { Text(stringResource(R.string.share_confirm_title)) },
            text = { Text(stringResource(R.string.share_confirm_body)) },
            confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.share_confirm_yes)) } },
            dismissButton = { TextButton(onClick = onCancelConfirm) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
