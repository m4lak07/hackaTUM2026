package com.veila.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.veila.R

/** App-wide font: Kigelia, the secondary brand font (ui/fonts/Kigelia_secondary). */
val AppFont = FontFamily(Font(R.font.kigelia_regular))

/** Primary brand font (Mulegh). Only for the name "Veila" on the welcome page. Demo licence. */
val BrandFont = FontFamily(Font(R.font.mulegh_regular))

/** Every Material text style uses [AppFont], so text without an explicit style gets it too. */
val AppTypography = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = AppFont),
        displayMedium = displayMedium.copy(fontFamily = AppFont),
        displaySmall = displaySmall.copy(fontFamily = AppFont),
        headlineLarge = headlineLarge.copy(fontFamily = AppFont),
        headlineMedium = headlineMedium.copy(fontFamily = AppFont, fontWeight = FontWeight.SemiBold),
        headlineSmall = headlineSmall.copy(fontFamily = AppFont),
        titleLarge = titleLarge.copy(fontFamily = AppFont),
        titleMedium = titleMedium.copy(fontFamily = AppFont, fontWeight = FontWeight.SemiBold),
        titleSmall = titleSmall.copy(fontFamily = AppFont),
        bodyLarge = bodyLarge.copy(fontFamily = AppFont),
        bodyMedium = bodyMedium.copy(fontFamily = AppFont),
        bodySmall = bodySmall.copy(fontFamily = AppFont),
        labelLarge = labelLarge.copy(fontFamily = AppFont),
        labelMedium = labelMedium.copy(fontFamily = AppFont),
        labelSmall = labelSmall.copy(fontFamily = AppFont),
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
