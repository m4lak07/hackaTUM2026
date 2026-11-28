package com.veila

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import com.veila.core.LOCATION_PERMISSIONS
import com.veila.decoy.CalculatorLanding
import com.veila.emergency.ContactChannel
import com.veila.emergency.ContactEditScreen
import com.veila.emergency.EmergencyScreen
import com.veila.emergency.EmergencyViewModel
import com.veila.help.HelpCategoriesScreen
import com.veila.help.HelpCategoryScreen
import com.veila.help.categoryTitle
import com.veila.help.HelpMapScreen
import com.veila.help.HelpViewModel
import com.veila.help.RegisterInfoScreen
import com.veila.home.VeilaLanding
import com.veila.home.HomeTile
import com.veila.journal.EntryType
import com.veila.journal.EntryTypeScreen
import com.veila.journal.AudioEntryScreen
import com.veila.journal.ImportEntryScreen
import com.veila.journal.JournalScreen
import com.veila.journal.LegalGateScreen
import com.veila.journal.MedicalEntryScreen
import com.veila.journal.PhotoEntryScreen
import com.veila.journal.JournalViewModel
import com.veila.journal.NewEntryScreen
import com.veila.onboarding.FirstRunNote
import com.veila.region.CardTopic
import com.veila.region.LegalInfoScreen
import com.veila.region.RegionGuides
import com.veila.region.RegionIntents
import com.veila.region.RegionPickerScreen
import com.veila.region.RegionViewModel
import com.veila.settings.SettingsScreen
import com.veila.ui.rememberIntentLauncher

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
            VeilaLanding(
                tiles = listOf(
                    HomeTile(stringResource(R.string.emergency)) { vm.go(Screen.EMERGENCY) },
                    HomeTile(stringResource(R.string.help)) { vm.go(Screen.HELP) },
                    HomeTile(stringResource(R.string.journal)) { vm.go(Screen.JOURNAL) },
                    HomeTile(stringResource(R.string.legal_info)) { vm.go(Screen.LEGAL_INFO) },
                    HomeTile(stringResource(R.string.settings)) { vm.go(Screen.SETTINGS) },
                ),
                onQuickExit = onQuickExit,
            )
        }

        Screen.SETTINGS -> {
            val region: RegionViewModel = viewModel()
            BackHandler(onBack = home)
            SettingsScreen(
                hasPin = vm.hasPin,
                form = vm.pinForm,
                placeName = region.guide?.name,
                onNewPin = vm::onNewPin,
                onConfirmPin = vm::onConfirmPin,
                onSavePin = vm::savePin,
                onRemovePin = vm::removePin,
                onChangePlace = { vm.goRegionPicker(Screen.SETTINGS) },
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
                // A place is always chosen by now - it's required right after the first-run note.
                onNew = { journal.startNewEntry(); vm.go(Screen.ENTRY_TYPE) },
                onBack = home,
                onQuickExit = onQuickExit,
            )
        }

        Screen.REGION_PICKER -> {
            val region: RegionViewModel = viewModel()
            // No sensible "back" out of the mandatory first pick; quick exit still works.
            val back = { if (region.region != null) vm.go(vm.regionReturn) }
            BackHandler(onBack = back)
            RegionPickerScreen(
                guides = RegionGuides.all,
                selected = region.region,
                onChoose = { region.choose(it); vm.go(vm.regionReturn) },
                onBack = back,
                onQuickExit = onQuickExit,
            )
        }

        Screen.LEGAL_INFO -> {
            val region: RegionViewModel = viewModel()
            val launch = rememberIntentLauncher(vm::markHandoff)
            BackHandler(onBack = home)
            LegalInfoScreen(
                guide = region.guide,
                onOpenSource = { launch(RegionIntents.webIntent(it)) },
                onCallNumber = { launch(RegionIntents.dial(it)) },
                onBack = home,
                onQuickExit = onQuickExit,
            )
        }

        Screen.ENTRY_TYPE -> {
            val journal: JournalViewModel = viewModel()
            val region: RegionViewModel = viewModel()
            val toList = { vm.go(Screen.JOURNAL) }
            BackHandler(onBack = toList)
            EntryTypeScreen(
                guide = region.guide,
                onPick = { type ->
                    when (type) {
                        EntryType.NOTE -> vm.go(Screen.ENTRY_NOTE)
                        EntryType.IMPORT -> { journal.startNewImport(); vm.go(Screen.ENTRY_IMPORT) }
                        // Photo/Audio/Medical show the full-screen legal gate first.
                        EntryType.PHOTO -> { journal.startNewPhoto(); vm.goLegalGate(type) }
                        EntryType.AUDIO -> { journal.startNewAudio(); vm.goLegalGate(type) }
                        EntryType.MEDICAL -> { journal.startNewMedical(); vm.goLegalGate(type) }
                    }
                },
                onBack = toList,
                onQuickExit = onQuickExit,
            )
        }

        Screen.ENTRY_LEGAL_GATE -> {
            val region: RegionViewModel = viewModel()
            val launch = rememberIntentLauncher(vm::markHandoff)
            val toTypes = { vm.go(Screen.ENTRY_TYPE) }
            BackHandler(onBack = toTypes)
            LegalGateScreen(
                card = vm.legalGateFor.legalTopic()?.let { region.guide?.card(it) },
                onOpenSource = { launch(RegionIntents.webIntent(it)) },
                onContinue = { vm.go(vm.legalGateFor.captureScreen()) },
                onBack = toTypes,
                onQuickExit = onQuickExit,
            )
        }

        Screen.ENTRY_NOTE -> {
            val journal: JournalViewModel = viewModel()
            val region: RegionViewModel = viewModel()
            val toTypes = { vm.go(Screen.ENTRY_TYPE) }
            val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
                journal.toggleLocation(true)
            }
            BackHandler(onBack = toTypes)
            NewEntryScreen(
                text = journal.draft,
                whereText = journal.whereText,
                whoText = journal.whoText,
                withLocation = journal.withLocation,
                saving = journal.saving,
                canSave = journal.canSave,
                regionGuide = region.guide,
                onTextChange = journal::onDraftChange,
                onWhereChange = journal::onWhereChange,
                onWhoChange = journal::onWhoChange,
                onToggleLocation = { on ->
                    if (on && !journal.hasLocationPermission()) permission.launch(LOCATION_PERMISSIONS)
                    else journal.toggleLocation(on)
                },
                onSave = { journal.save(region.region?.name, onSaved = { vm.go(Screen.JOURNAL) }) },
                onBack = toTypes,
                onQuickExit = onQuickExit,
            )
        }

        Screen.ENTRY_IMPORT -> {
            val journal: JournalViewModel = viewModel()
            val region: RegionViewModel = viewModel()
            val toTypes = { vm.go(Screen.ENTRY_TYPE) }
            BackHandler(onBack = toTypes)
            ImportEntryScreen(
                senderText = journal.importSender,
                added = journal.importAdded,
                saving = journal.saving,
                canSave = journal.canSaveImport,
                regionGuide = region.guide,
                onSenderChange = journal::onImportSenderChange,
                onImport = journal::simulateImport,
                onSave = { journal.saveImport(region.region?.name, onSaved = { vm.go(Screen.JOURNAL) }) },
                onBack = toTypes,
                onQuickExit = onQuickExit,
            )
        }

        Screen.ENTRY_PHOTO -> {
            val journal: JournalViewModel = viewModel()
            val region: RegionViewModel = viewModel()
            val launch = rememberIntentLauncher(vm::markHandoff)
            val toTypes = { vm.go(Screen.ENTRY_TYPE) }
            BackHandler(onBack = toTypes)
            PhotoEntryScreen(
                adultConfirmed = region.adultConfirmed,
                hasOverview = journal.hasOverviewPhoto,
                hasCloseup = journal.hasCloseupPhoto,
                saving = journal.saving,
                canSave = journal.canSavePhoto,
                regionGuide = region.guide,
                onConfirmAdult = region::confirmAdult,
                onAddOverview = journal::addOverviewPhoto,
                onAddCloseup = journal::addCloseupPhoto,
                onOpenSource = { launch(RegionIntents.webIntent(it)) },
                onCallNumber = { launch(RegionIntents.dial(it)) },
                onOpenHelp = { vm.go(Screen.HELP) },
                onSave = { journal.savePhoto(region.region?.name, onSaved = { vm.go(Screen.JOURNAL) }) },
                onBack = toTypes,
                onQuickExit = onQuickExit,
            )
        }

        Screen.ENTRY_AUDIO -> {
            val journal: JournalViewModel = viewModel()
            val region: RegionViewModel = viewModel()
            val launch = rememberIntentLauncher(vm::markHandoff)
            val toTypes = { vm.go(Screen.ENTRY_TYPE) }
            BackHandler(onBack = toTypes)
            AudioEntryScreen(
                recording = journal.audioRecording,
                durationMs = journal.audioDurationMs,
                saving = journal.saving,
                canSave = journal.canSaveAudio,
                regionGuide = region.guide,
                offerWrittenNoteInstead = RegionGuides.offerWrittenAlternative(region.region),
                onStart = journal::startAudioRecording,
                onStop = journal::stopAudioRecording,
                onOpenSource = { launch(RegionIntents.webIntent(it)) },
                onWriteInstead = { vm.go(Screen.ENTRY_NOTE) },
                onSave = { journal.saveAudio(region.region?.name, onSaved = { vm.go(Screen.JOURNAL) }) },
                onBack = toTypes,
                onQuickExit = onQuickExit,
            )
        }

        Screen.ENTRY_MEDICAL -> {
            val journal: JournalViewModel = viewModel()
            val region: RegionViewModel = viewModel()
            val launch = rememberIntentLauncher(vm::markHandoff)
            val toTypes = { vm.go(Screen.ENTRY_TYPE) }
            BackHandler(onBack = toTypes)
            MedicalEntryScreen(
                whenText = journal.examWhen,
                whereText = journal.examWhere,
                saving = journal.saving,
                canSave = journal.canSaveMedical,
                regionGuide = region.guide,
                onWhenChange = journal::onExamWhenChange,
                onWhereChange = journal::onExamWhereChange,
                onOpenSource = { launch(RegionIntents.webIntent(it)) },
                onSave = { journal.saveMedical(region.region?.name, onSaved = { vm.go(Screen.JOURNAL) }) },
                onBack = toTypes,
                onQuickExit = onQuickExit,
            )
        }

        Screen.EMERGENCY -> {
            val em: EmergencyViewModel = viewModel()
            val region: RegionViewModel = viewModel()
            val launch = rememberIntentLauncher(vm::markHandoff)
            BackHandler(onBack = home)
            EmergencyScreen(
                helpNumbers = region.guide?.help.orEmpty(),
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

private fun EntryType.captureScreen(): Screen = when (this) {
    EntryType.NOTE -> Screen.ENTRY_NOTE
    EntryType.IMPORT -> Screen.ENTRY_IMPORT
    EntryType.PHOTO -> Screen.ENTRY_PHOTO
    EntryType.AUDIO -> Screen.ENTRY_AUDIO
    EntryType.MEDICAL -> Screen.ENTRY_MEDICAL
}

/** Note/Import have no legal card topic - they skip the legal gate entirely. */
private fun EntryType.legalTopic(): CardTopic? = when (this) {
    EntryType.PHOTO -> CardTopic.PHOTOS
    EntryType.AUDIO -> CardTopic.AUDIO
    EntryType.MEDICAL -> CardTopic.MEDICAL
    EntryType.NOTE, EntryType.IMPORT -> null
}
