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
import androidx.compose.material3.LocalContentColor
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
import com.veila.ui.theme.EmergencyRed

/**
 * The five main pages. The first four are in the bottom bar in this order (left to right),
 * followed by the calculator button; Settings sits top-right.
 */
enum class MainTab(@param:DrawableRes val icon: Int, @param:StringRes val label: Int) {
    LEGAL(R.drawable.ic_nav_legal, R.string.legal_info),
    EMERGENCY(R.drawable.ic_nav_emergency, R.string.emergency),
    JOURNAL(R.drawable.ic_nav_add_entry, R.string.journal),
    HELP(R.drawable.ic_nav_location, R.string.help),
    SETTINGS(R.drawable.ic_nav_settings, R.string.settings),
}

/**
 * Bottom-bar state for the current screen. [isTabRoot] is true on the five main pages,
 * which show no title or back arrow. Null (no bottom bar) on screens outside the main app,
 * such as the mandatory first place pick.
 */
data class MainNav(val selected: MainTab, val onSelect: (MainTab) -> Unit, val isTabRoot: Boolean)

val LocalMainNav = staticCompositionLocalOf<MainNav?> { null }

/**
 * Shared screen frame: logo top-left, Settings top-right, the main pages and the calculator
 * button (quick exit to the calculator) at the bottom. Deeper screens add a back arrow and title.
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
                        if (nav != null) {
                            IconButton(onClick = { nav.onSelect(MainTab.SETTINGS) }) {
                                Icon(painterResource(MainTab.SETTINGS.icon), stringResource(MainTab.SETTINGS.label))
                            }
                        } else {
                            // No bottom bar here (first place pick): keep the way out to the calculator.
                            IconButton(onClick = onQuickExit) { CalculatorIcon() }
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
                    MainTab.entries.filter { it != MainTab.SETTINGS }.forEach { tab ->
                        NavigationBarItem(
                            selected = tab == nav.selected,
                            onClick = { nav.onSelect(tab) },
                            icon = {
                                Icon(
                                    painterResource(tab.icon), stringResource(tab.label),
                                    tint = if (tab == MainTab.EMERGENCY) EmergencyRed else LocalContentColor.current,
                                )
                            },
                            alwaysShowLabel = false,
                        )
                    }
                    NavigationBarItem(
                        selected = false,
                        onClick = onQuickExit,
                        icon = { CalculatorIcon() },
                        alwaysShowLabel = false,
                    )
                }
            }
        },
        content = content,
    )
}

@Composable
private fun CalculatorIcon() =
    Icon(painterResource(R.drawable.ic_calculator), stringResource(R.string.calculator))
