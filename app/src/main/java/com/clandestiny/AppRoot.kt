package com.clandestiny

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import com.clandestiny.core.Disguise
import com.clandestiny.core.LOCATION_PERMISSIONS
import com.clandestiny.decoy.CalculatorLanding
import com.clandestiny.decoy.CalculatorViewModel
import com.clandestiny.home.ClandestinyLanding
import com.clandestiny.home.HomeTile
import com.clandestiny.journal.JournalScreen
import com.clandestiny.journal.JournalViewModel
import com.clandestiny.journal.NewEntryScreen
import com.clandestiny.lock.PinScreen
import com.clandestiny.settings.SettingsScreen
import com.clandestiny.setup.SetupScreen

/**
 * Glue between state and screens: picks the screen for [AppViewModel.screen] and wires
 * ViewModel state and functions into it. Screens themselves hold no logic.
 */
@Composable
fun AppRoot(vm: AppViewModel, onQuickExit: () -> Unit) {
    val home = { vm.go(Screen.HOME) }
    when (vm.screen) {
        Screen.SETUP -> SetupScreen(
            disguise = vm.disguise,
            onDisguise = vm::updateDisguise,
            onSetPin = { vm.startPinCreate(Screen.HOME, Screen.SETUP) },
            onSkipPin = vm::finishSetupWithoutPin,
        )

        // Period tracker landing arrives in a later step; calculator stands in until then.
        Screen.DECOY -> {
            val calc: CalculatorViewModel = viewModel()
            CalculatorLanding(display = calc.display, onKey = calc::press, onSwipeUp = vm::enterFromDecoy)
        }

        Screen.UNLOCK -> {
            if (vm.disguise != Disguise.CLANDESTINY) BackHandler { vm.leaveUnlock() }
            PinScreen(vm.pin.state, vm.pin::digit, vm.pin::backspace, vm::submitPin)
        }

        Screen.CREATE_PIN -> {
            BackHandler(onBack = vm::cancelPinCreate)
            PinScreen(vm.pin.state, vm.pin::digit, vm.pin::backspace, vm::submitPin, onCancel = vm::cancelPinCreate)
        }

        Screen.HOME -> {
            if (vm.disguise != Disguise.CLANDESTINY) BackHandler(onBack = onQuickExit)
            ClandestinyLanding(
                tiles = listOf(
                    HomeTile(stringResource(R.string.journal)) { vm.go(Screen.JOURNAL) },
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

        Screen.JOURNAL -> {
            val journal: JournalViewModel = viewModel()
            LaunchedEffect(Unit) { journal.load() }
            BackHandler(onBack = home)
            JournalScreen(
                entries = journal.entries,
                onNew = { journal.startNewEntry(); vm.go(Screen.JOURNAL_NEW) },
                onBack = home,
                onQuickExit = onQuickExit,
            )
        }

        Screen.JOURNAL_NEW -> {
            val journal: JournalViewModel = viewModel()
            val toList = { vm.go(Screen.JOURNAL) }
            val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
                journal.toggleLocation(true)
            }
            BackHandler(onBack = toList)
            NewEntryScreen(
                text = journal.draft,
                withLocation = journal.withLocation,
                saving = journal.saving,
                canSave = journal.canSave,
                onTextChange = journal::onDraftChange,
                onToggleLocation = { on ->
                    if (on && !journal.hasLocationPermission()) permission.launch(LOCATION_PERMISSIONS)
                    else journal.toggleLocation(on)
                },
                onSave = { journal.save(onSaved = toList) },
                onBack = toList,
                onQuickExit = onQuickExit,
            )
        }
    }
}
