package com.veila.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Palette. Change colours here only; screens read them through MaterialTheme.colorScheme
// (or VeilaColors for the few fixed brand colours).
object VeilaColors {
    /** Signature colour. */
    val Signature = Color(0xFFB01884)
    /** Darker accent. */
    val DarkAccent = Color(0xFF560450)
    /** Lighter accent. */
    val LightAccent = Color(0xFFF5D7E3)
    /** Emergency button. */
    val Emergency = Color(0xFFBB310B)
    /** Extra accent (used for the "back to calculator" exit). */
    val Extra = Color(0xFF3A4A32)
}

// Derived tints, all from the palette above.
private val Blush = Color(0xFFFDF3F7)      // content background: a paler LightAccent
private val BlushMid = Color(0xFFFAEAF1)
private val BlushDeep = Color(0xFFF7E1EB)
private val Ink = Color(0xFF241A22)
private val InkSoft = Color(0xFF5E4A58)
private val Moss = Color(0xFFDCE5D4)       // light Extra
private val EmberLight = Color(0xFFFFDBD0) // light Emergency

private val Night = Color(0xFF161014)
private val NightLow = Color(0xFF21161E)
private val NightMid = Color(0xFF2A1D26)
private val NightHigh = Color(0xFF34262F)
private val NightHighest = Color(0xFF3E2F38)
private val Orchid = Color(0xFFF0A3D3)     // signature, lifted for dark mode

val LightColors = lightColorScheme(
    primary = VeilaColors.Signature,
    onPrimary = Color.White,
    primaryContainer = VeilaColors.LightAccent,
    onPrimaryContainer = VeilaColors.DarkAccent,
    secondary = VeilaColors.DarkAccent,
    onSecondary = Color.White,
    secondaryContainer = VeilaColors.LightAccent,
    onSecondaryContainer = VeilaColors.DarkAccent,
    tertiary = VeilaColors.Extra,
    onTertiary = Color.White,
    tertiaryContainer = Moss,
    onTertiaryContainer = VeilaColors.Extra,
    background = Color.White,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = BlushDeep,
    onSurfaceVariant = InkSoft,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Blush,
    surfaceContainer = BlushMid,
    surfaceContainerHigh = BlushMid,
    surfaceContainerHighest = BlushDeep,
    outline = Color(0xFFB98AA8),
    outlineVariant = Color(0xFFEBD2DF),
    error = VeilaColors.Emergency,
    onError = Color.White,
    errorContainer = EmberLight,
    onErrorContainer = Color(0xFF3B0A00),
)

val DarkColors = darkColorScheme(
    primary = Orchid,
    onPrimary = VeilaColors.DarkAccent,
    primaryContainer = Color(0xFF7C1563),
    onPrimaryContainer = VeilaColors.LightAccent,
    secondary = VeilaColors.LightAccent,
    onSecondary = VeilaColors.DarkAccent,
    secondaryContainer = Color(0xFF4B2244),
    onSecondaryContainer = VeilaColors.LightAccent,
    tertiary = Color(0xFFBCCBB0),
    onTertiary = Color(0xFF1F2A19),
    tertiaryContainer = VeilaColors.Extra,
    onTertiaryContainer = Color(0xFFD8E7CB),
    background = Night,
    onBackground = Color(0xFFF1DEE8),
    surface = Night,
    onSurface = Color(0xFFF1DEE8),
    surfaceVariant = NightHighest,
    onSurfaceVariant = Color(0xFFD7C0CD),
    surfaceContainerLowest = Night,
    surfaceContainerLow = NightLow,
    surfaceContainer = NightMid,
    surfaceContainerHigh = NightHigh,
    surfaceContainerHighest = NightHighest,
    outline = Color(0xFF9F8A96),
    outlineVariant = Color(0xFF4E3E48),
    error = Color(0xFFFFB4A1),
    onError = Color(0xFF5F1600),
    errorContainer = Color(0xFF8A2507),
    onErrorContainer = EmberLight,
)
