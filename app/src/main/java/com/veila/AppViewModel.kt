package com.veila

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.veila.core.PIN_MAX
import com.veila.core.PIN_MIN
import com.veila.core.Settings
import com.veila.core.ThemeMode
import com.veila.decoy.CalculatorEngine
import com.veila.journal.EntryType
import com.veila.settings.PinFormMessage
import com.veila.settings.PinFormState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Screen {
    FIRST_RUN, CALCULATOR, HOME, SETTINGS, JOURNAL,
    REGION_PICKER, LEGAL_TAB, LEGAL_INFO, ENTRY_TYPE, ENTRY_LEGAL_GATE,
    ENTRY_NOTE, ENTRY_IMPORT, ENTRY_PHOTO, ENTRY_AUDIO, ENTRY_MEDICAL,
    EMERGENCY, CONTACT, JOURNAL_SHARE, JOURNAL_EXPORT, HELP, HELP_CATEGORY, HELP_MAP, REGISTER_INFO,
    LEGAL_ADVICE_UNAVAILABLE, LEGAL_ADVICE_INTRO, LEGAL_ADVICE_SELECT, LEGAL_ADVICE_STATUS,
}

/** Navigation, the calculator disguise and the PIN. Feature state lives in each feature's own ViewModel. */
class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val settings = Settings(app)
    private val calculator = CalculatorEngine()

    var screen by mutableStateOf(if (settings.firstRunNoteSeen) Screen.CALCULATOR else Screen.FIRST_RUN)
        private set
    var display by mutableStateOf(calculator.display)
        private set
    var hasPin by mutableStateOf(settings.hasPin())
        private set
    var pinForm by mutableStateOf(PinFormState())
        private set
    var themeMode by mutableStateOf(settings.themeMode)
        private set

    fun setTheme(mode: ThemeMode) {
        settings.themeMode = mode
        themeMode = mode
    }

    /** Swipe-up entry only exists while no PIN is set. */
    val swipeEntryEnabled: Boolean get() = !hasPin

    fun go(to: Screen) {
        if (to == Screen.SETTINGS) pinForm = PinFormState()
        screen = to
    }

    /** Where "Change place" / the first-time place gate returns to once a place is chosen. */
    var regionReturn by mutableStateOf(Screen.ENTRY_TYPE)
        private set

    /** Where the trusted-contact form returns to (Emergency or Share journal). */
    var contactReturn by mutableStateOf(Screen.EMERGENCY)
        private set

    fun goContact(returnTo: Screen) {
        contactReturn = returnTo
        go(Screen.CONTACT)
    }

    fun goRegionPicker(returnTo: Screen) {
        regionReturn = returnTo
        go(Screen.REGION_PICKER)
    }

    /** Which entry type the legal gate screen is currently showing. Only meaningful while
     *  [screen] is [Screen.ENTRY_LEGAL_GATE]. */
    var legalGateFor by mutableStateOf(EntryType.NOTE)
        private set

    fun goLegalGate(type: EntryType) {
        legalGateFor = type
        go(Screen.ENTRY_LEGAL_GATE)
    }

    /** Choosing a place is mandatory, right after the first-run note, before Home. */
    fun firstRunDone() {
        settings.firstRunNoteSeen = true
        goRegionPicker(Screen.JOURNAL)
    }

    /** Set when we opened the dialer, SMS, email or maps app, so leaving for it doesn't lock. */
    private var handoffAt: Long? = null

    fun markHandoff() { handoffAt = System.currentTimeMillis() }

    /** Back from a camera/gallery hand-off. If the app never actually left the screen (some
     *  pickers draw on top), drop the mark so the next real backgrounding still locks. */
    fun endHandoff() { handoffAt = null }

    /** App left the screen: lock unless the user went to an app we opened for them. */
    fun onBackground() {
        if (handoffAt == null) lock()
    }

    /** App is visible again. A hand-off that lasted too long locks anyway. */
    fun onForeground() {
        val since = handoffAt ?: return
        handoffAt = null
        if (System.currentTimeMillis() - since > HANDOFF_MAX_MS) lock()
    }

    /** Back to a cleared calculator. Used for quick exit, back from the landing page and backgrounding. */
    fun lock() {
        if (!settings.firstRunNoteSeen) return
        calculator.clear()
        display = calculator.display
        pinForm = PinFormState()
        screen = Screen.CALCULATOR
    }

    /**
     * A calculator key. With a PIN set, "=" after typing the PIN opens the app.
     * Anything else, including a wrong PIN, is just a normal calculation.
     */
    fun calculatorKey(key: String) {
        val candidate = if (key == "=" && hasPin) calculator.pinCandidate(PIN_MIN, PIN_MAX) else null
        calculator.press(key)
        display = calculator.display
        if (candidate != null) {
            viewModelScope.launch {
                val ok = withContext(Dispatchers.Default) { settings.checkPin(candidate) }
                if (ok && screen == Screen.CALCULATOR) enter()
            }
        }
    }

    fun swipeEnter() {
        if (swipeEntryEnabled) enter()
    }

    private fun enter() {
        calculator.clear()
        display = calculator.display
        go(Screen.JOURNAL)
    }

    fun onNewPin(v: String) { pinForm = pinForm.copy(newPin = v, message = null) }
    fun onConfirmPin(v: String) { pinForm = pinForm.copy(confirmPin = v, message = null) }

    fun savePin() {
        val f = pinForm
        pinForm = when {
            f.newPin.length < PIN_MIN -> f.copy(message = PinFormMessage.TOO_SHORT)
            f.newPin != f.confirmPin -> f.copy(message = PinFormMessage.MISMATCH)
            else -> {
                settings.setPin(f.newPin)
                hasPin = true
                PinFormState(message = PinFormMessage.SAVED)
            }
        }
    }

    fun removePin() {
        settings.clearPin()
        hasPin = false
        pinForm = PinFormState(message = PinFormMessage.REMOVED)
    }

    private companion object {
        /** After this long in another app, coming back shows the calculator. */
        const val HANDOFF_MAX_MS = 5 * 60 * 1000L
    }
}
