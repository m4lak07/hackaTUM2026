package com.veila.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Palette. Change colours here only; screens read them through MaterialTheme.colorScheme
// (or VeilaColors for the few fixed brand colours).
object VeilaColors {
    /** Signature colour. */
    val Signature = Color(0xFFB01984)
    /** Darker accent. */
    val DarkAccent = Color(0xFF560450)
    /** Lighter accent. */
    val LightAccent = Color(0xFFF5D7E3)
    /** Emergency button. Screens use MaterialTheme.colorScheme.error, which is this in light mode. */
    val Emergency = Color(0xFFBB310C)
    /** Extra accent (used for the "back to calculator" exit). */
    val Extra = Color(0xFF3A4932)

    // Dark-mode palette.
    val SignatureDark = Color(0xFF9D2677)
    val SecondaryDark = Color(0xFFC37DBA)
    val NightBg = Color(0xFF111827)
    val EmergencyDark = Color(0xFFA03015)
    val ExtraDark = Color(0xFF7B8A74)
}

// Derived tints, all from the palette above.
private val Blush = Color(0xFFFDF3F7)      // content background: a paler LightAccent
private val BlushMid = Color(0xFFFAEAF1)
private val BlushDeep = Color(0xFFF7E1EB)
private val Ink = Color(0xFF241A22)
private val InkSoft = Color(0xFF5E4A58)
private val Moss = Color(0xFFDCE5D4)       // light Extra
private val EmberLight = Color(0xFFFFDBD0) // light Emergency

// Dark-mode surfaces: stepped lighter navy from NightBg.
private val NightLow = Color(0xFF161E2E)
private val NightMid = Color(0xFF1B2435)
private val NightHigh = Color(0xFF212B3D)
private val NightHigher = Color(0xFF283346)
private val NightHighest = Color(0xFF2F3B4F)
private val NightText = Color(0xFFF3E6EE)
private val NightTextSoft = Color(0xFFC9BAC5)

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
    primary = VeilaColors.SignatureDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF5E1747),
    onPrimaryContainer = VeilaColors.LightAccent,
    secondary = VeilaColors.SecondaryDark,
    onSecondary = VeilaColors.NightBg,
    secondaryContainer = Color(0xFF3F2440),
    onSecondaryContainer = VeilaColors.LightAccent,
    tertiary = VeilaColors.ExtraDark,
    onTertiary = VeilaColors.NightBg,
    tertiaryContainer = Color(0xFF3A4535),
    onTertiaryContainer = Color(0xFFD8E2D2),
    background = VeilaColors.NightBg,
    onBackground = NightText,
    surface = VeilaColors.NightBg,
    onSurface = NightText,
    surfaceVariant = NightHighest,
    onSurfaceVariant = NightTextSoft,
    surfaceContainerLowest = VeilaColors.NightBg,
    surfaceContainerLow = NightLow,
    surfaceContainer = NightMid,
    surfaceContainerHigh = NightHigh,
    surfaceContainerHighest = NightHigher,
    outline = Color(0xFF6B7488),
    outlineVariant = Color(0xFF353F52),
    error = VeilaColors.EmergencyDark,
    onError = Color.White,
    errorContainer = Color(0xFF5A1A0B),
    onErrorContainer = Color(0xFFFFDBD0),
)
