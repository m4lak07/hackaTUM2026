package com.clandestiny.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clandestiny.R
import com.clandestiny.ui.AppScaffold

/** One entry on the home screen. New features add a tile here. */
data class HomeTile(val label: String, val onClick: () -> Unit)

@Composable
fun HomeScreen(tiles: List<HomeTile>, onQuickExit: () -> Unit) {
    AppScaffold(title = stringResource(R.string.app_name), onQuickExit = onQuickExit) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            tiles.forEach { tile ->
                FilledTonalButton(
                    onClick = tile.onClick,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp),
                ) { Text(tile.label, fontSize = 20.sp) }
            }
        }
    }
}
