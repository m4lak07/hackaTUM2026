package com.clandestiny.decoy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.clandestiny.ui.theme.AppShape
import com.clandestiny.ui.theme.AppText

private val ROWS = listOf(
    listOf("C", "±", "%", "÷"),
    listOf("7", "8", "9", "×"),
    listOf("4", "5", "6", "−"),
    listOf("1", "2", "3", "+"),
    listOf("⌫", "0", ".", "="),
)
private val OPERATORS = setOf("÷", "×", "−", "+", "=")

/**
 * Calculator landing page. This is the app's face: launcher icon, name and first screen.
 * [onSwipeUp] is null when swiping should do nothing (a PIN is set).
 */
@Composable
fun CalculatorLanding(display: String, onKey: (String) -> Unit, onSwipeUp: (() -> Unit)?) {
    val base = Modifier.fillMaxSize()
    Surface(if (onSwipeUp != null) base.onSwipeUp(onSwipeUp) else base) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Bottom),
        ) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.BottomEnd) {
                Text(
                    display,
                    style = if (display.length > 9) AppText.calculatorDisplaySmall else AppText.calculatorDisplay,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
            }
            ROWS.forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { key ->
                        Button(
                            onClick = { onKey(key) },
                            shape = AppShape.calculatorKey,
                            colors = if (key in OPERATORS) ButtonDefaults.buttonColors()
                            else ButtonDefaults.filledTonalButtonColors(),
                            modifier = Modifier.weight(1f).aspectRatio(1f),
                        ) { Text(key, style = AppText.calculatorKey) }
                    }
                }
            }
        }
    }
}
