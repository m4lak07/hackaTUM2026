package com.veila.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.veila.R

/** The five main pages, in bottom-bar order (left to right). */
enum class MainTab(@param:DrawableRes val icon: Int, @param:StringRes val label: Int) {
    SETTINGS(R.drawable.ic_nav_settings, R.string.settings),
    EMERGENCY(R.drawable.ic_nav_emergency, R.string.emergency),
    JOURNAL(R.drawable.ic_nav_add_entry, R.string.journal),
    HELP(R.drawable.ic_nav_location, R.string.help),
    LEGAL(R.drawable.ic_nav_legal, R.string.legal_info),
}

/**
 * Bottom-bar state for the current screen. [isTabRoot] is true on the five main pages,
 * which show no title or back arrow. Null (no bottom bar) on screens outside the main app,
 * such as the mandatory first place pick.
 */
data class MainNav(val selected: MainTab, val onSelect: (MainTab) -> Unit, val isTabRoot: Boolean)

val LocalMainNav = staticCompositionLocalOf<MainNav?> { null }

/**
 * Shared screen frame: logo top-left, calculator button top-right (quick exit to the
 * calculator), the five main pages at the bottom. Deeper screens add a back arrow and title.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppScaffold(
    title: String,
    onQuickExit: () -> Unit,
    onBack: (() -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    val nav = LocalMainNav.current
    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Image(
                            painterResource(R.drawable.veila_logo),
                            contentDescription = stringResource(R.string.app_name),
                            modifier = Modifier.height(32.dp),
                        )
                    },
                    actions = {
                        IconButton(onClick = onQuickExit) {
                            Icon(painterResource(R.drawable.ic_calculator), stringResource(R.string.calculator))
                        }
                    },
                )
                if (nav?.isTabRoot != true && onBack != null) {
                    TopAppBar(
                        title = { Text(title) },
                        navigationIcon = {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                            }
                        },
                        windowInsets = WindowInsets(0),
                    )
                }
            }
        },
        bottomBar = {
            if (nav != null) {
                NavigationBar {
                    MainTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = tab == nav.selected,
                            onClick = { nav.onSelect(tab) },
                            icon = { Icon(painterResource(tab.icon), stringResource(tab.label)) },
                            alwaysShowLabel = false,
                        )
                    }
                }
            }
        },
        content = content,
    )
}
