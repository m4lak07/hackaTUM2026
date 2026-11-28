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
import com.clandestiny.emergency.ContactChannel
import com.clandestiny.emergency.ContactEditScreen
import com.clandestiny.emergency.EmergencyScreen
import com.clandestiny.emergency.EmergencyViewModel
import com.clandestiny.decoy.CalculatorViewModel
import com.clandestiny.help.HelpListScreen
import com.clandestiny.help.HelpMapScreen
import com.clandestiny.help.HelpViewModel
import com.clandestiny.help.RegisterInfoScreen
import com.clandestiny.home.ClandestinyLanding
import com.clandestiny.home.HomeTile
import com.clandestiny.journal.JournalScreen
import com.clandestiny.journal.JournalViewModel
import com.clandestiny.journal.NewEntryScreen
import com.clandestiny.lock.PinScreen
import com.clandestiny.settings.SettingsScreen
import com.clandestiny.setup.SetupScreen
import com.clandestiny.ui.rememberIntentLauncher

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
                    HomeTile(stringResource(R.string.emergency)) { vm.go(Screen.EMERGENCY) },
                    HomeTile(stringResource(R.string.help)) { vm.go(Screen.HELP) },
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
    
        Screen.EMERGENCY -> {
            val em: EmergencyViewModel = viewModel()
            val launch = rememberIntentLauncher()
            BackHandler(onBack = home)
            EmergencyScreen(
                contact = em.contact,
                preparing = em.preparing,
                onDial = { launch(em.dial(it)) },
                onSms = { em.messageContact(ContactChannel.SMS, launch) },
                onEmail = { em.messageContact(ContactChannel.EMAIL, launch) },
                onEditContact = { em.startEdit(); vm.go(Screen.CONTACT) },
                onBack = home,
                onQuickExit = onQuickExit,
            )
        }

        Screen.CONTACT -> {
            val em: EmergencyViewModel = viewModel()
            val toEmergency = { vm.go(Screen.EMERGENCY) }
            val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}
            BackHandler(onBack = toEmergency)
            ContactEditScreen(
                draft = em.draft,
                defaultMessage = em.defaultMessage,
                onChange = em::editDraft,
                onToggleLocation = { on ->
                    em.editDraft(em.draft.copy(includeLocation = on))
                    if (on && !em.hasLocationPermission()) permission.launch(LOCATION_PERMISSIONS)
                },
                onSave = { em.saveDraft(); toEmergency() },
                onBack = toEmergency,
                onQuickExit = onQuickExit,
            )
        }
    
        Screen.HELP -> {
            val help: HelpViewModel = viewModel()
            val launch = rememberIntentLauncher()
            val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
                help.refreshLocation()
            }
            BackHandler(onBack = home)
            HelpListScreen(
                places = help.places,
                isSample = help.isSample,
                hasLocation = help.myLocation != null,
                locating = help.locating,
                onUseLocation = {
                    if (help.hasLocationPermission()) help.refreshLocation() else permission.launch(LOCATION_PERMISSIONS)
                },
                onOpenPlace = { launch(help.mapsIntent(it)) },
                onShowMap = { help.select(null); vm.go(Screen.HELP_MAP) },
                onRegisterInfo = { vm.go(Screen.REGISTER_INFO) },
                onBack = home,
                onQuickExit = onQuickExit,
            )
        }

        Screen.HELP_MAP -> {
            val help: HelpViewModel = viewModel()
            val launch = rememberIntentLauncher()
            val toHelp = { vm.go(Screen.HELP) }
            BackHandler(onBack = toHelp)
            HelpMapScreen(
                places = help.places,
                myLocation = help.myLocation,
                selected = help.selected,
                onSelect = help::select,
                onNavigate = { launch(help.mapsIntent(it)) },
                onBack = toHelp,
                onQuickExit = onQuickExit,
            )
        }

        Screen.REGISTER_INFO -> {
            val toHelp = { vm.go(Screen.HELP) }
            BackHandler(onBack = toHelp)
            RegisterInfoScreen(onBack = toHelp, onQuickExit = onQuickExit)
        }
    }
}
