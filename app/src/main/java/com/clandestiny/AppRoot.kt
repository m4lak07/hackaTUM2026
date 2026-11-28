package com.clandestiny

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.clandestiny.core.Disguise
import com.clandestiny.decoy.CalculatorScreen
import com.clandestiny.home.HomeScreen
import com.clandestiny.home.HomeTile
import com.clandestiny.lock.PinCreateScreen
import com.clandestiny.lock.PinEntryScreen
import com.clandestiny.settings.SettingsScreen
import com.clandestiny.setup.SetupScreen

/** Routes between screens. [onQuickExit] hides the app (decoy or background). */
@Composable
fun AppRoot(vm: AppViewModel, onQuickExit: () -> Unit) {
    val home = { vm.go(Screen.HOME) }
    when (vm.screen) {
        Screen.SETUP -> SetupScreen(
            initial = vm.disguise,
            onSetPin = { vm.updateDisguise(it); vm.startPinCreate(Screen.HOME, Screen.SETUP) },
            onSkipPin = { vm.updateDisguise(it); vm.finishSetupWithoutPin() },
        )

        // Period tracker decoy arrives in a later step; calculator stands in until then.
        Screen.DECOY -> CalculatorScreen(onSwipeUp = vm::enterFromDecoy)

        Screen.UNLOCK -> {
            if (vm.disguise != Disguise.CLANDESTINY) BackHandler { vm.go(Screen.DECOY) }
            PinEntryScreen(
                check = vm.settings::checkPin,
                lockoutMs = { vm.settings.lockoutRemainingMs() },
                onSuccess = home,
            )
        }

        Screen.CREATE_PIN -> {
            BackHandler(onBack = vm::cancelPinCreate)
            PinCreateScreen(onCreated = vm::pinCreated, onCancel = vm::cancelPinCreate)
        }

        Screen.HOME -> {
            if (vm.disguise != Disguise.CLANDESTINY) BackHandler(onBack = onQuickExit)
            HomeScreen(
                tiles = listOf(
                    HomeTile(stringResource(R.string.settings)) { vm.go(Screen.SETTINGS) },
                ),
                onQuickExit = onQuickExit,
            )
        }

        Screen.SETTINGS -> {
            BackHandler(onBack = home)
            SettingsScreen(
                hasPin = vm.hasPin,
                disguise = vm.disguise,
                onDisguise = vm::updateDisguise,
                onSetPin = { vm.startPinCreate(Screen.SETTINGS, Screen.SETTINGS) },
                onRemovePin = vm::removePin,
                onBack = home,
                onQuickExit = onQuickExit,
            )
        }
    }
}
