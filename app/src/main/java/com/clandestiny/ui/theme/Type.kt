package com.clandestiny.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** App-wide font. Swap for a bundled font here if wanted. */
val AppFont = FontFamily.Default

val AppTypography = Typography().run {
    copy(
        headlineMedium = headlineMedium.copy(fontFamily = AppFont, fontWeight = FontWeight.SemiBold),
        headlineSmall = headlineSmall.copy(fontFamily = AppFont),
        titleMedium = titleMedium.copy(fontFamily = AppFont, fontWeight = FontWeight.SemiBold),
        bodyLarge = bodyLarge.copy(fontFamily = AppFont),
        bodyMedium = bodyMedium.copy(fontFamily = AppFont),
        bodySmall = bodySmall.copy(fontFamily = AppFont),
    )
}

/** Special text sizes used by individual screens. */
object AppText {
    val calculatorDisplay = TextStyle(fontFamily = AppFont, fontSize = 64.sp, fontWeight = FontWeight.Light)
    val calculatorDisplaySmall = calculatorDisplay.copy(fontSize = 44.sp)
    val calculatorKey = TextStyle(fontFamily = AppFont, fontSize = 26.sp)
    val pinKey = TextStyle(fontFamily = AppFont, fontSize = 26.sp)
    val pinDots = TextStyle(fontFamily = AppFont, fontSize = 28.sp, letterSpacing = 8.sp)
    val homeTile = TextStyle(fontFamily = AppFont, fontSize = 20.sp)
    val bigButtonTitle = TextStyle(fontFamily = AppFont, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
}
