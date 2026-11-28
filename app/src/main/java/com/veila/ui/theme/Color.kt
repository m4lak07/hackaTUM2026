package com.veila.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Palette. Change colours here only; screens read them through MaterialTheme.colorScheme.
private val Plum = Color(0xFF6A4C93)
private val PlumLight = Color(0xFFD7C6F0)
private val PlumDark = Color(0xFF3E2A5C)
private val Lavender = Color(0xFFEDE4F7)
private val Rose = Color(0xFFC2185B)
private val RoseLight = Color(0xFFF8BBD0)
private val Ink = Color(0xFF1D1B20)
private val Paper = Color(0xFFFFFBFE)
private val Night = Color(0xFF141218)
private val NightSurface = Color(0xFF211F26)
private val ErrorRed = Color(0xFFB3261E)
private val ErrorRedLight = Color(0xFFF2B8B5)

/** "Rusty Spice" from the Veila palette. Marks the emergency button. */
val EmergencyRed = Color(0xFFBB310B)

val LightColors = lightColorScheme(
    primary = Plum,
    onPrimary = Color.White,
    primaryContainer = PlumLight,
    onPrimaryContainer = PlumDark,
    secondaryContainer = Lavender,
    onSecondaryContainer = PlumDark,
    tertiary = Rose,
    tertiaryContainer = RoseLight,
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    error = ErrorRed,
)

val DarkColors = darkColorScheme(
    primary = PlumLight,
    onPrimary = PlumDark,
    primaryContainer = PlumDark,
    onPrimaryContainer = PlumLight,
    secondaryContainer = Color(0xFF4A4458),
    onSecondaryContainer = Lavender,
    tertiary = RoseLight,
    tertiaryContainer = Color(0xFF8C1D47),
    background = Night,
    onBackground = Color(0xFFE6E0E9),
    surface = Night,
    onSurface = Color(0xFFE6E0E9),
    surfaceVariant = NightSurface,
    error = ErrorRedLight,
)
