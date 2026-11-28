package com.clandestiny.decoy

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

class CalculatorViewModel : ViewModel() {
    private val engine = CalculatorEngine()

    var display by mutableStateOf(engine.display)
        private set

    fun press(key: String) {
        engine.press(key)
        display = engine.display
    }
}
