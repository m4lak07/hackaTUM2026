package com.clandestiny

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.clandestiny.core.Disguise
import com.clandestiny.core.Settings

enum class Screen { SETUP, DECOY, UNLOCK, CREATE_PIN, HOME, SETTINGS }

/** Holds which screen is showing and the lock state. Features plug in as new [Screen] values. */
class AppViewModel(app: Application) : AndroidViewModel(app) {
    val settings = Settings(app)

    var disguise by mutableStateOf(settings.disguise)
        private set
    var hasPin by mutableStateOf(settings.hasPin())
        private set
    var screen by mutableStateOf(if (settings.setupDone) lockedScreen() else Screen.SETUP)
        private set

    private var afterPinCreate = Screen.HOME
    private var pinCreateCancel = Screen.SETUP

    /** What the user sees when the app is (re)opened or after quick exit. */
    fun lockedScreen(): Screen = when {
        disguise != Disguise.CLANDESTINY -> Screen.DECOY
        hasPin -> Screen.UNLOCK
        else -> Screen.HOME
    }

    fun go(to: Screen) { screen = to }

    /** Hides everything sensitive. Called on quick exit and whenever the app leaves the foreground. */
    fun lock() {
        if (settings.setupDone) screen = lockedScreen()
    }

    fun enterFromDecoy() { screen = if (hasPin) Screen.UNLOCK else Screen.HOME }

    fun updateDisguise(d: Disguise) {
        settings.disguise = d
        disguise = d
    }

    fun startPinCreate(returnTo: Screen, cancelTo: Screen) {
        afterPinCreate = returnTo
        pinCreateCancel = cancelTo
        screen = Screen.CREATE_PIN
    }

    fun pinCreated(pin: String) {
        settings.setPin(pin)
        hasPin = true
        settings.setupDone = true
        screen = afterPinCreate
    }

    fun cancelPinCreate() { screen = pinCreateCancel }

    fun removePin() {
        settings.clearPin()
        hasPin = false
    }

    fun finishSetupWithoutPin() {
        settings.setupDone = true
        screen = Screen.HOME
    }
}
