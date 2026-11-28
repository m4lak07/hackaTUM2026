package com.veila

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.veila.decoy.onSwipeUp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import com.veila.core.LOCATION_PERMISSIONS
import com.veila.core.LocationHelper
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
import com.veila.journal.EntryType
import com.veila.journal.EntryTypeScreen
import com.veila.journal.AudioEntryScreen
import com.veila.journal.ImportEntryScreen
import com.veila.journal.JournalScreen
import com.veila.journal.LegalGateScreen
import com.veila.journal.chain.ExportScreen
import com.veila.journal.MedicalEntryScreen
import com.veila.journal.PhotoEntryScreen
import com.veila.journal.JournalViewModel
import com.veila.journal.ShareJournalScreen
import com.veila.journal.NewEntryScreen
import com.veila.legal.LegalInfo
import com.veila.legal.LegalInfoRepository
import com.veila.legal.LegalTopic
import com.veila.legal.LegalInfoScreen
import com.veila.onboarding.FirstRunNote
import com.veila.region.Region
import com.veila.region.RegionIntents
import com.veila.region.RegionNumbers
import com.veila.region.RegionPickerScreen
import com.veila.region.RegionViewModel
import com.veila.settings.SettingsScreen
import com.veila.ui.LocalMainNav
import com.veila.ui.MainNav
import com.veila.ui.MainTab
import com.veila.ui.rememberIntentLauncher
import kotlinx.coroutines.launch

/**
 * Glue between state and screens: picks the screen for [AppViewModel.screen] and wires
 * ViewModel state and functions into it. Screens themselves hold no logic.
 */
@Composable
fun AppRoot(vm: AppViewModel, onQuickExit: () -> Unit) {
    // Switching between the calculator and the app slides the new side up from the bottom,
    // like the swipe. Moves within the app (same content key) are not animated.
    AnimatedContent(
        targetState = vm.screen,
        contentKey = { it == Screen.CALCULATOR },
        transitionSpec = {
            slideInVertically(tween(SWIPE_MS)) { it } togetherWith slideOutVertically(tween(SWIPE_MS)) { -it }
        },
        label = "calculator-swipe",
    ) { screen ->
        if (screen == Screen.CALCULATOR) {
            Screens(vm, screen, onQuickExit)
        } else {
            // Swiping up from the bottom of any app screen goes back to the calculator.
            Box(Modifier.fillMaxSize().onSwipeUp(fromBottom = 120.dp, distance = 80.dp, onSwipeUp = onQuickExit)) {
                Frame(vm, screen, onQuickExit)
            }
        }
    }
}

@Composable
private fun Frame(vm: AppViewModel, screen: Screen, onQuickExit: () -> Unit) {
    val region: RegionViewModel = viewModel()
    // The bottom bar shows inside the main app; not during first run or the first, mandatory place pick.
    val nav = when {
        screen == Screen.FIRST_RUN -> null
        screen == Screen.REGION_PICKER && region.region == null -> null
        else -> MainNav(
            selected = tabOf(screen, vm.contactReturn),
            onSelect = { vm.go(it.rootScreen()) },
            isTabRoot = screen in TAB_ROOTS,
        )
    }
    CompositionLocalProvider(LocalMainNav provides nav) { Screens(vm, screen, onQuickExit) }
}

/** [screen] is passed in (not read from [vm]) so the outgoing side of the animation keeps its content. */
@Composable
private fun Screens(vm: AppViewModel, screen: Screen, onQuickExit: () -> Unit) {
    // The Journal page is the landing page; the other main pages go back to it.
    val home = { vm.go(Screen.JOURNAL) }
    when (screen) {
        Screen.FIRST_RUN -> FirstRunNote(onDone = vm::firstRunDone)

        // The calculator is the app's face. Back here leaves the app (system default).
        Screen.CALCULATOR -> CalculatorLanding(
            display = vm.display,
            onKey = vm::calculatorKey,
            onSwipeUp = if (vm.swipeEntryEnabled) vm::swipeEnter else null,
        )

        Screen.SETTINGS -> {
            val region: RegionViewModel = viewModel()
            val em: EmergencyViewModel = viewModel()
            LaunchedEffect(Unit) { em.startEditMessage() }
            val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
                em.chooseLocation(true)
            }
            BackHandler(onBack = home)
            SettingsScreen(
                hasPin = vm.hasPin,
                form = vm.pinForm,
                placeName = region.region?.displayName,
                onNewPin = vm::onNewPin,
                onConfirmPin = vm::onConfirmPin,
                onSavePin = vm::savePin,
                onRemovePin = vm::removePin,
                onChangePlace = { vm.goRegionPicker(Screen.SETTINGS) },
                emergencyMessage = em.messageDraft,
                messageIncludesLocation = em.locationDraft,
                messageSaved = em.messageSaved,
                onEmergencyMessage = em::editMessage,
                onMessageLocation = { on ->
                    if (on && !em.hasLocationPermission()) locationPermission.launch(LOCATION_PERMISSIONS)
                    else em.chooseLocation(on)
                },
                onSaveMessage = em::saveMessage,
                onResetMessage = em::resetMessage,
                onBack = home,
                onQuickExit = onQuickExit,
            )
        }

        Screen.JOURNAL -> {
            val journal: JournalViewModel = viewModel()
            LaunchedEffect(Unit) { journal.load() }
            BackHandler(onBack = onQuickExit)
            JournalScreen(
                entries = journal.entries,
                chainEntries = journal.visibleChainEntries(),
                chainStatus = journal.chainStatus,
                timestampFor = journal::timestampFor,
                isDeleted = journal::isDeleted,
                readContent = journal::readContent,
                // A place is always chosen by now - it's required right after the first-run note.
                onNew = { journal.startNewEntry(); vm.go(Screen.ENTRY_TYPE) },
                onShare = { journal.startShare(); vm.go(Screen.JOURNAL_SHARE) },
                onExport = { journal.startExport(); vm.go(Screen.JOURNAL_EXPORT) },
                onDelete = { journal.deleteChainEntry(it) },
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
                regions = Region.entries.toList(),
                selected = region.region,
                onChoose = { region.choose(it); vm.go(vm.regionReturn) },
                onBack = back,
                onQuickExit = onQuickExit,
            )
        }

        Screen.LEGAL_INFO -> {
            val region: RegionViewModel = viewModel()
            val context = LocalContext.current
            val info = remember(region.region) { loadLegalInfo(context, region.region) }
            val launch = rememberIntentLauncher(vm::markHandoff)
            BackHandler(onBack = home)
            LegalInfoScreen(
                region = region.region,
                info = info,
                numbers = region.region?.let { RegionNumbers.of(it) }.orEmpty(),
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
                region = region.region,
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
            val context = LocalContext.current
            val info = remember(region.region) { loadLegalInfo(context, region.region) }
            val launch = rememberIntentLauncher(vm::markHandoff)
            val toTypes = { vm.go(Screen.ENTRY_TYPE) }
            BackHandler(onBack = toTypes)
            LegalGateScreen(
                info = info,
                topic = when (vm.legalGateFor) {
                    EntryType.PHOTO -> LegalTopic.PHOTO
                    EntryType.AUDIO -> LegalTopic.AUDIO
                    EntryType.MEDICAL -> LegalTopic.MEDICAL
                    else -> null
                },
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
                region = region.region,
                onTextChange = journal::onDraftChange,
                onWhereChange = journal::onWhereChange,
                onWhoChange = journal::onWhoChange,
                onToggleLocation = { on ->
                    if (on && !journal.hasLocationPermission()) permission.launch(LOCATION_PERMISSIONS)
                    else journal.toggleLocation(on)
                },
                onSave = { journal.save(region.region?.code, onSaved = { vm.go(Screen.JOURNAL) }) },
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
                region = region.region,
                onSenderChange = journal::onImportSenderChange,
                onImport = journal::simulateImport,
                onSave = { journal.saveImport(region.region?.code, onSaved = { vm.go(Screen.JOURNAL) }) },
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
                region = region.region,
                helpNumbers = region.region?.let { RegionNumbers.of(it) }.orEmpty(),
                onConfirmAdult = region::confirmAdult,
                onAddOverview = journal::addOverviewPhoto,
                onAddCloseup = journal::addCloseupPhoto,
                onOpenLegalInfo = { vm.go(Screen.LEGAL_INFO) },
                onCallNumber = { launch(RegionIntents.dial(it)) },
                onOpenHelp = { vm.go(Screen.HELP) },
                onSave = { journal.savePhoto(region.region?.code, onSaved = { vm.go(Screen.JOURNAL) }) },
                onBack = toTypes,
                onQuickExit = onQuickExit,
            )
        }

        Screen.ENTRY_AUDIO -> {
            val journal: JournalViewModel = viewModel()
            val region: RegionViewModel = viewModel()
            val toTypes = { vm.go(Screen.ENTRY_TYPE) }
            BackHandler(onBack = toTypes)
            AudioEntryScreen(
                recording = journal.audioRecording,
                durationMs = journal.audioDurationMs,
                saving = journal.saving,
                canSave = journal.canSaveAudio,
                region = region.region,
                onStart = journal::startAudioRecording,
                onStop = journal::stopAudioRecording,
                onOpenLegalInfo = { vm.go(Screen.LEGAL_INFO) },
                onWriteInstead = { vm.go(Screen.ENTRY_NOTE) },
                onSave = { journal.saveAudio(region.region?.code, onSaved = { vm.go(Screen.JOURNAL) }) },
                onBack = toTypes,
                onQuickExit = onQuickExit,
            )
        }

        Screen.ENTRY_MEDICAL -> {
            val journal: JournalViewModel = viewModel()
            val region: RegionViewModel = viewModel()
            val toTypes = { vm.go(Screen.ENTRY_TYPE) }
            BackHandler(onBack = toTypes)
            MedicalEntryScreen(
                whenText = journal.examWhen,
                whereText = journal.examWhere,
                saving = journal.saving,
                canSave = journal.canSaveMedical,
                region = region.region,
                onWhenChange = journal::onExamWhenChange,
                onWhereChange = journal::onExamWhereChange,
                onOpenLegalInfo = { vm.go(Screen.LEGAL_INFO) },
                onSave = { journal.saveMedical(region.region?.code, onSaved = { vm.go(Screen.JOURNAL) }) },
                onBack = toTypes,
                onQuickExit = onQuickExit,
            )
        }

        Screen.JOURNAL_SHARE -> {
            val journal: JournalViewModel = viewModel()
            val em: EmergencyViewModel = viewModel()
            // Marks the hand-off so opening the email app doesn't lock Veila behind the user.
            val launch = rememberIntentLauncher(vm::markHandoff)
            val subject = stringResource(R.string.share_email_subject)
            val body = stringResource(R.string.share_email_body)
            val toJournal = { journal.cancelShare(); vm.go(Screen.JOURNAL) }
            BackHandler(onBack = toJournal)
            ShareJournalScreen(
                contactEmail = em.contact.email.ifBlank { null },
                includeAll = journal.shareIncludeAll,
                confirming = journal.shareConfirming,
                preparing = journal.sharePreparing,
                onIncludeAll = journal::chooseShareIncludeAll,
                onShare = journal::askShareConfirmation,
                onConfirm = { journal.shareJournal(em.contact.email, subject, body, launch) },
                onCancelConfirm = journal::cancelShare,
                onSetUpContact = { em.startEdit(); vm.goContact(Screen.JOURNAL_SHARE) },
                onBack = toJournal,
                onQuickExit = onQuickExit,
            )
        }

        Screen.JOURNAL_EXPORT -> {
            val journal: JournalViewModel = viewModel()
            val launch = rememberIntentLauncher(vm::markHandoff)
            val context = androidx.compose.ui.platform.LocalContext.current
            var exportedUri by remember { mutableStateOf<android.net.Uri?>(null) }
            val toJournal = { vm.go(Screen.JOURNAL) }
            BackHandler(onBack = toJournal)
            ExportScreen(
                preparing = journal.exportPreparing,
                passphrase = journal.exportPassphrase,
                chainFailure = journal.exportChainFailure,
                onBuild = { journal.buildExport { uri, _ -> exportedUri = uri } },
                onShareFile = {
                    exportedUri?.let { uri ->
                        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "application/octet-stream"
                            putExtra(android.content.Intent.EXTRA_STREAM, uri)
                            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        launch(android.content.Intent.createChooser(send, null).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION))
                    }
                },
                onCopyPassphrase = {
                    journal.exportPassphrase?.let { pass ->
                        val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
                        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("password", pass))
                    }
                },
                onBack = toJournal,
                onQuickExit = onQuickExit,
            )
        }

        Screen.EMERGENCY -> {
            val em: EmergencyViewModel = viewModel()
            val region: RegionViewModel = viewModel()
            val launch = rememberIntentLauncher(vm::markHandoff)
            BackHandler(onBack = home)
            EmergencyScreen(
                helpNumbers = region.region?.let { RegionNumbers.of(it) }.orEmpty(),
                contact = em.contact,
                message = em.messageText,
                preparing = em.preparing,
                onEditMessage = { vm.go(Screen.SETTINGS) },
                onDial = { launch(em.dial(it)) },
                onSms = { em.messageContact(ContactChannel.SMS, launch) },
                onEditContact = { em.startEdit(); vm.goContact(Screen.EMERGENCY) },
                onBack = home,
                onQuickExit = onQuickExit,
            )
        }

        Screen.CONTACT -> {
            val em: EmergencyViewModel = viewModel()
            val back = { vm.go(vm.contactReturn) }
            BackHandler(onBack = back)
            ContactEditScreen(
                draft = em.draft,
                onChange = em::editDraft,
                onSave = { em.saveDraft(); back() },
                onBack = back,
                onQuickExit = onQuickExit,
            )
        }

        Screen.HELP -> {
            val help: HelpViewModel = viewModel()
            val region: RegionViewModel = viewModel()
            LaunchedEffect(region.region) { help.load(region.region) }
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

private const val SWIPE_MS = 150

private val TAB_ROOTS = setOf(Screen.SETTINGS, Screen.EMERGENCY, Screen.JOURNAL, Screen.HELP, Screen.LEGAL_INFO)

private fun MainTab.rootScreen(): Screen = when (this) {
    MainTab.SETTINGS -> Screen.SETTINGS
    MainTab.EMERGENCY -> Screen.EMERGENCY
    MainTab.JOURNAL -> Screen.JOURNAL
    MainTab.HELP -> Screen.HELP
    MainTab.LEGAL -> Screen.LEGAL_INFO
}

/** Which bottom-bar page a screen belongs to. */
private fun tabOf(screen: Screen, contactReturn: Screen): MainTab = when (screen) {
    Screen.SETTINGS, Screen.REGION_PICKER -> MainTab.SETTINGS
    Screen.EMERGENCY -> MainTab.EMERGENCY
    Screen.HELP, Screen.HELP_CATEGORY, Screen.HELP_MAP, Screen.REGISTER_INFO -> MainTab.HELP
    Screen.LEGAL_INFO -> MainTab.LEGAL
    Screen.CONTACT -> if (contactReturn == Screen.CONTACT) MainTab.JOURNAL else tabOf(contactReturn, contactReturn)
    else -> MainTab.JOURNAL
}

private fun EntryType.captureScreen(): Screen = when (this) {
    EntryType.NOTE -> Screen.ENTRY_NOTE
    EntryType.IMPORT -> Screen.ENTRY_IMPORT
    EntryType.PHOTO -> Screen.ENTRY_PHOTO
    EntryType.AUDIO -> Screen.ENTRY_AUDIO
    EntryType.MEDICAL -> Screen.ENTRY_MEDICAL
}

private fun loadLegalInfo(context: android.content.Context, region: Region?): LegalInfo =
    region?.let { LegalInfoRepository(context).load(it) } ?: LegalInfo()
