package com.veila.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import com.veila.core.ThemeMode

/** True when the app is drawing in dark colours: the in-app choice, not just the phone's setting. */
val LocalDarkTheme = staticCompositionLocalOf { false }

@Composable
fun VeilaTheme(mode: ThemeMode = ThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val dark = mode.isDark()
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
    ) { CompositionLocalProvider(LocalDarkTheme provides dark, content = content) }
}

/** Whether [this] choice means dark colours right now (SYSTEM follows the phone). */
@Composable
fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}
