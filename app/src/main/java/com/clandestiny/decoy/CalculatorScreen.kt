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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val ROWS = listOf(
    listOf("C", "±", "%", "÷"),
    listOf("7", "8", "9", "×"),
    listOf("4", "5", "6", "−"),
    listOf("1", "2", "3", "+"),
    listOf("⌫", "0", ".", "="),
)

/** A fully working calculator. A long swipe up anywhere opens the real app. */
@Composable
fun CalculatorScreen(onSwipeUp: () -> Unit) {
    val engine = remember { CalculatorEngine() }
    var display by remember { mutableStateOf(engine.display) }

    Surface(Modifier.fillMaxSize().onSwipeUp(onSwipeUp)) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp),
            verticalArrangement = Arrangement.Bottom,
        ) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.BottomEnd) {
                Text(
                    display,
                    fontSize = if (display.length > 9) 44.sp else 64.sp,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    modifier = Modifier.padding(bottom = 24.dp),
                )
            }
            ROWS.forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { key ->
                        val isOp = key in setOf("÷", "×", "−", "+", "=")
                        Button(
                            onClick = { engine.press(key); display = engine.display },
                            shape = CircleShape,
                            colors = if (isOp) ButtonDefaults.buttonColors()
                            else ButtonDefaults.filledTonalButtonColors(),
                            modifier = Modifier.weight(1f).aspectRatio(1f),
                        ) { Text(key, fontSize = 26.sp) }
                    }
                }
                Box(Modifier.padding(bottom = 12.dp))
            }
        }
    }
}

