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
import com.clandestiny.R
import com.clandestiny.ui.AppScaffold
import com.clandestiny.ui.theme.AppShape
import com.clandestiny.ui.theme.AppText

/** One entry on the Clandestiny landing page. New features add a tile. */
data class HomeTile(val label: String, val onClick: () -> Unit)

/** Clandestiny landing page: the real app's start screen. */
@Composable
fun ClandestinyLanding(tiles: List<HomeTile>, onQuickExit: () -> Unit) {
    AppScaffold(title = stringResource(R.string.app_name), onQuickExit = onQuickExit) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            tiles.forEach { tile ->
                FilledTonalButton(
                    onClick = tile.onClick,
                    shape = AppShape.tile,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp),
                ) { Text(tile.label, style = AppText.homeTile) }
            }
        }
    }
}
