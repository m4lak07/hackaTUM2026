package com.clandestiny

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.clandestiny.core.Disguise
import com.clandestiny.core.Settings
import com.clandestiny.lock.PinController
import com.clandestiny.lock.PinMode

enum class Screen { SETUP, DECOY, UNLOCK, CREATE_PIN, HOME, SETTINGS, JOURNAL, JOURNAL_NEW, EMERGENCY, CONTACT, HELP, HELP_MAP, REGISTER_INFO }

/** Navigation, lock state, disguise and PIN. Feature state lives in each feature's own ViewModel. */
class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val settings = Settings(app)
    val pin = PinController(settings)

    var disguise by mutableStateOf(settings.disguise)
        private set
    var hasPin by mutableStateOf(settings.hasPin())
        private set
    var screen by mutableStateOf(Screen.SETUP)
        private set

    private var afterPinCreate = Screen.HOME
    private var pinCreateCancel = Screen.SETUP

    init {
        if (settings.setupDone) lock()
    }

    private fun lockedScreen(): Screen = when {
        disguise != Disguise.CLANDESTINY -> Screen.DECOY
        hasPin -> Screen.UNLOCK
        else -> Screen.HOME
    }

    fun go(to: Screen) {
        if (to == Screen.UNLOCK) pin.start(PinMode.UNLOCK)
        screen = to
    }

    /** Hides everything sensitive. Called on quick exit and whenever the app leaves the foreground. */
    fun lock() {
        if (settings.setupDone) go(lockedScreen())
    }

    fun enterFromDecoy() = go(if (hasPin) Screen.UNLOCK else Screen.HOME)

    /** Back from the PIN screen: to the decoy if there is one. */
    fun leaveUnlock(): Boolean {
        if (disguise == Disguise.CLANDESTINY) return false
        go(Screen.DECOY)
        return true
    }

    fun updateDisguise(d: Disguise) {
        settings.disguise = d
        disguise = d
    }

    fun startPinCreate(returnTo: Screen, cancelTo: Screen) {
        afterPinCreate = returnTo
        pinCreateCancel = cancelTo
        pin.start(PinMode.CREATE)
        screen = Screen.CREATE_PIN
    }

    fun submitPin() {
        if (!pin.submit()) return
        if (screen == Screen.CREATE_PIN) {
            hasPin = true
            settings.setupDone = true
            go(afterPinCreate)
        } else {
            go(Screen.HOME)
        }
    }

    fun cancelPinCreate() = go(pinCreateCancel)

    fun removePin() {
        settings.clearPin()
        hasPin = false
    }

    fun finishSetupWithoutPin() {
        settings.setupDone = true
        go(Screen.HOME)
    }
}
