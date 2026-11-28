package com.clandestiny.lock

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.clandestiny.core.Settings

const val PIN_MIN = 4
const val PIN_MAX = 8

enum class PinMode { UNLOCK, CREATE, CONFIRM }
enum class PinError { WRONG, MISMATCH, LOCKED }

data class PinUiState(
    val mode: PinMode = PinMode.UNLOCK,
    val length: Int = 0,
    val error: PinError? = null,
    val waitSeconds: Long = 0,
)

/** All PIN entry logic. The screen only shows [state] and forwards key presses. */
class PinController(private val settings: Settings) {
    var state by mutableStateOf(PinUiState())
        private set

    private var digits = ""
    private var first: String? = null

    fun start(mode: PinMode) {
        digits = ""
        first = null
        state = PinUiState(mode = mode)
    }

    fun digit(d: Char) {
        if (digits.length < PIN_MAX) digits += d
        state = state.copy(length = digits.length)
    }

    fun backspace() {
        digits = digits.dropLast(1)
        state = state.copy(length = digits.length)
    }

    /**
     * Unlock mode: returns true when the PIN is correct.
     * Create mode: returns true once the PIN was entered twice and saved.
     */
    fun submit(): Boolean {
        if (digits.length < PIN_MIN) return false
        val entered = digits
        digits = ""
        return when (state.mode) {
            PinMode.UNLOCK -> unlock(entered)
            PinMode.CREATE -> { first = entered; state = PinUiState(PinMode.CONFIRM); false }
            PinMode.CONFIRM -> if (entered == first) {
                settings.setPin(entered)
                true
            } else {
                first = null
                state = PinUiState(PinMode.CREATE, error = PinError.MISMATCH)
                false
            }
        }
    }

    private fun unlock(pin: String): Boolean {
        if (settings.checkPin(pin)) return true
        val wait = settings.lockoutRemainingMs()
        state = if (wait > 0) PinUiState(PinMode.UNLOCK, error = PinError.LOCKED, waitSeconds = wait / 1000 + 1)
        else PinUiState(PinMode.UNLOCK, error = PinError.WRONG)
        return false
    }
}
