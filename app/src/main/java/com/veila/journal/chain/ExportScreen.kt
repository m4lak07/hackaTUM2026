package com.veila.journal.chain

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.veila.R
import com.veila.ui.AppScaffold

/**
 * The verified export flow - distinct from "Share journal": an encrypted package with
 * originals, a readable PDF, the manifest, signatures, the public key, timestamp tokens and
 * deletion records, checkable on another machine, not an unencrypted plaintext summary.
 */
@Composable
fun ExportScreen(
    preparing: Boolean,
    passphrase: String?,
    chainFailure: ChainResult.Failed?,
    onBuild: () -> Unit,
    onShareFile: () -> Unit,
    onCopyPassphrase: () -> Unit,
    onBack: () -> Unit,
    onQuickExit: () -> Unit,
) {
    AppScaffold(stringResource(R.string.export_title), onQuickExit, onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.export_warning_title), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.export_warning_body))
                }
            }
            if (chainFailure != null) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Column(Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.chain_verify_failed_title), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.chain_verify_failed, chainFailure.entryId, chainFailure.reason))
                    }
                }
            } else if (passphrase == null) {
                Text(stringResource(R.string.export_explain))
                Button(onClick = onBuild, enabled = !preparing, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(if (preparing) R.string.export_preparing else R.string.export_build))
                }
            } else {
                Text(stringResource(R.string.export_passphrase_shown_once), style = MaterialTheme.typography.titleSmall)
                Card {
                    Text(passphrase, Modifier.padding(16.dp), style = MaterialTheme.typography.headlineSmall)
                }
                OutlinedButton(onClick = onCopyPassphrase, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.export_copy_passphrase))
                }
                Text(stringResource(R.string.export_send_password_separately), style = MaterialTheme.typography.bodySmall)
                Button(onClick = onShareFile, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.export_share_file))
                }
            }
        }
    }
}
