package com.clandestiny

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import com.clandestiny.core.LOCATION_PERMISSIONS
import com.clandestiny.decoy.CalculatorLanding
import com.clandestiny.emergency.ContactChannel
import com.clandestiny.emergency.ContactEditScreen
import com.clandestiny.emergency.EmergencyScreen
import com.clandestiny.emergency.EmergencyViewModel
import com.clandestiny.help.HelpCategoriesScreen
import com.clandestiny.help.HelpCategoryScreen
import com.clandestiny.help.categoryTitle
import com.clandestiny.help.HelpMapScreen
import com.clandestiny.help.HelpViewModel
import com.clandestiny.help.RegisterInfoScreen
import com.clandestiny.home.ClandestinyLanding
import com.clandestiny.home.HomeTile
import com.clandestiny.journal.JournalScreen
import com.clandestiny.journal.JournalViewModel
import com.clandestiny.journal.NewEntryScreen
import com.clandestiny.journal.VoiceUi
import com.clandestiny.onboarding.FirstRunNote
import com.clandestiny.settings.SettingsScreen
import com.clandestiny.ui.rememberIntentLauncher

/**
 * Glue between state and screens: picks the screen for [AppViewModel.screen] and wires
 * ViewModel state and functions into it. Screens themselves hold no logic.
 */
@Composable
fun AppRoot(vm: AppViewModel, onQuickExit: () -> Unit) {
    val home = { vm.go(Screen.HOME) }
    when (vm.screen) {
        Screen.FIRST_RUN -> FirstRunNote(onDone = vm::firstRunDone)

        // The calculator is the app's face. Back here leaves the app (system default).
        Screen.CALCULATOR -> CalculatorLanding(
            display = vm.display,
            onKey = vm::calculatorKey,
            onSwipeUp = if (vm.swipeEntryEnabled) vm::swipeEnter else null,
        )

        Screen.HOME -> {
            BackHandler(onBack = onQuickExit)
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
                form = vm.pinForm,
                onNewPin = vm::onNewPin,
                onConfirmPin = vm::onConfirmPin,
                onSavePin = vm::savePin,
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
            val toList = { journal.cancelVoice(); vm.go(Screen.JOURNAL) }
            val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
                journal.toggleLocation(true)
            }
            val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                if (granted) journal.startVoice()
            }
            val context = LocalContext.current
            // Stop listening whenever this screen goes away (including quick exit and locking).
            DisposableEffect(Unit) { onDispose { journal.cancelVoice() } }
            BackHandler(onBack = toList)
            NewEntryScreen(
                text = journal.draft,
                withLocation = journal.withLocation,
                saving = journal.saving,
                canSave = journal.canSave,
                voice = VoiceUi(
                    language = journal.voiceLanguage,
                    listening = journal.listening,
                    finishing = journal.finishing,
                    error = journal.voiceError,
                    unavailable = journal.voiceUnavailable,
                    askOnlineConsent = journal.askOnlineConsent,
                    languageMissing = journal.onDeviceLanguageMissing,
                    canDownloadLanguage = journal.canDownloadLanguage,
                ),
                onTextChange = journal::onDraftChange,
                onToggleLocation = { on ->
                    if (on && !journal.hasLocationPermission()) permission.launch(LOCATION_PERMISSIONS)
                    else journal.toggleLocation(on)
                },
                onLanguage = journal::selectVoiceLanguage,
                onDictate = {
                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                        PackageManager.PERMISSION_GRANTED
                    if (granted) journal.startVoice() else micPermission.launch(Manifest.permission.RECORD_AUDIO)
                },
                onStopDictation = journal::stopVoice,
                onOnlineConsent = journal::answerOnlineConsent,
                onDownloadLanguage = journal::downloadLanguage,
                onDismissVoiceMessage = journal::dismissVoiceMessage,
                onSave = { journal.save(onSaved = { vm.go(Screen.JOURNAL) }) },
                onBack = toList,
                onQuickExit = onQuickExit,
            )
        }

        Screen.EMERGENCY -> {
            val em: EmergencyViewModel = viewModel()
            val launch = rememberIntentLauncher(vm::markHandoff)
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
            BackHandler(onBack = home)
            HelpCategoriesScreen(
                onCategory = { help.open(it); vm.go(Screen.HELP_CATEGORY) },
                onRegisterInfo = { vm.go(Screen.REGISTER_INFO) },
                onBack = home,
                onQuickExit = onQuickExit,
            )
        }

        Screen.HELP_CATEGORY -> {
            val help: HelpViewModel = viewModel()
            val launch = rememberIntentLauncher(vm::markHandoff)
            val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
                help.refreshLocation()
            }
            val toCategories = { vm.go(Screen.HELP) }
            BackHandler(onBack = toCategories)
            HelpCategoryScreen(
                category = help.category,
                contacts = help.contacts,
                places = help.places,
                attribution = help.attribution,
                fetched = help.fetched,
                hasLocation = help.myLocation != null,
                locating = help.locating,
                onAllCategories = toCategories,
                onCallNumber = { launch(help.dialIntent(it)) },
                onOpenWebsite = { launch(help.webIntent(it)) },
                onUseLocation = {
                    if (help.hasLocationPermission()) help.refreshLocation() else permission.launch(LOCATION_PERMISSIONS)
                },
                onOpenPlace = { launch(help.mapsIntent(it)) },
                onShowMap = { help.select(null); vm.go(Screen.HELP_MAP) },
                onQuickExit = onQuickExit,
            )
        }

        Screen.HELP_MAP -> {
            val help: HelpViewModel = viewModel()
            val launch = rememberIntentLauncher(vm::markHandoff)
            val toList = { vm.go(Screen.HELP_CATEGORY) }
            BackHandler(onBack = toList)
            HelpMapScreen(
                screenTitle = categoryTitle(help.category),
                places = help.places,
                myLocation = help.myLocation,
                fetched = help.fetched,
                selected = help.selected,
                onSelect = help::select,
                onNavigate = { launch(help.mapsIntent(it)) },
                onBack = toList,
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
