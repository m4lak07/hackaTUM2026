package com.veila

import android.Manifest
import android.content.ActivityNotFoundException
import android.net.Uri
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.runtime.saveable.rememberSaveable
import com.veila.journal.CaptureFiles
import com.veila.journal.pdfShareIntent
import com.veila.journal.PdfTarget
import com.veila.journal.PdfExportState
import androidx.compose.runtime.DisposableEffect
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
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
import com.veila.journal.legaladvice.LegalAdviceCase
import com.veila.journal.legaladvice.LegalAdviceIntroScreen
import com.veila.journal.legaladvice.LegalAdviceSelectScreen
import com.veila.journal.legaladvice.LegalAdviceStatus
import com.veila.journal.legaladvice.LegalAdviceStatusScreen
import com.veila.journal.legaladvice.LegalAdviceUnavailableScreen
import com.veila.journal.legaladvice.LegalAdviceViewModel
import com.veila.journal.MedicalEntryScreen
import com.veila.journal.PhotoEntryScreen
import com.veila.journal.JournalViewModel
import com.veila.journal.NewEntryScreen
import com.veila.legal.LegalInfo
import com.veila.legal.LegalInfoRepository
import com.veila.legal.LegalTopic
import com.veila.legal.LegalInfoScreen
import com.veila.legal.LegalTabScreen
import com.veila.onboarding.FirstRunNote
import com.veila.region.Region
import com.veila.region.RegionIntents
import com.veila.region.RegionNumbers
import com.veila.region.RegionPickerScreen
import com.veila.region.RegionViewModel
import com.veila.settings.SettingsScreen
import com.veila.ui.MainShell
import com.veila.ui.ShellTab
import com.veila.ui.rememberIntentLauncher
import kotlinx.coroutines.launch

/**
 * Glue between state and screens. Main screens are framed by [MainShell] (logo, settings and
 * the bottom bar); the calculator, first-run note and place picker stand alone.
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
            AppScreens(vm, screen, onQuickExit)
        } else {
            // Swiping up from the bottom of any app screen goes back to the calculator.
            Box(Modifier.fillMaxSize().onSwipeUp(fromBottom = 120.dp, distance = 80.dp, onSwipeUp = onQuickExit)) {
                Framed(vm, screen, onQuickExit)
            }
        }
    }
}

@Composable
private fun Framed(vm: AppViewModel, screen: Screen, onQuickExit: () -> Unit) {
    val tab = screen.shellTab(vm.contactReturn)
    if (tab == null) {
        AppScreens(vm, screen, onQuickExit)
    } else {
        MainShell(
            selected = tab,
            onSelect = { vm.go(it.rootScreen()) },
            onQuickExit = onQuickExit,
        ) { AppScreens(vm, screen, onQuickExit) }
    }
}

/**
 * Picks the screen for [AppViewModel.screen] and wires ViewModel state and functions into it.
 * Screens themselves hold no logic.
 */
@Composable
private fun AppScreens(vm: AppViewModel, screen: Screen, onQuickExit: () -> Unit) {
    // "Home" is the Evidence section, the middle of the bottom bar.
    val home = { vm.go(Screen.JOURNAL) }
    val toLegalTab = { vm.go(Screen.LEGAL_TAB) }
    // [screen] is passed in (not read from vm) so the outgoing side of the animation keeps its content.
    when (screen) {
        Screen.FIRST_RUN -> FirstRunNote(onDone = vm::firstRunDone)

        // The calculator is the app's face. Back here leaves the app (system default).
        Screen.CALCULATOR -> CalculatorLanding(
            display = vm.display,
            onKey = vm::calculatorKey,
            onSwipeUp = if (vm.swipeEntryEnabled) vm::swipeEnter else null,
        )

        // Older entry points still say HOME; it is the Evidence section now.
        Screen.HOME -> LaunchedEffect(Unit) { vm.go(Screen.JOURNAL) }

        // The Law tab's own landing page: general info on top, personal advice from a real
        // lawyer on the bottom - see LegalTabScreen.
        Screen.LEGAL_TAB -> {
            val region: RegionViewModel = viewModel()
            val legalAdvice: LegalAdviceViewModel = viewModel()
            LaunchedEffect(Unit) { legalAdvice.load() }
            BackHandler(onBack = home)
            LegalTabScreen(
                onGeneralInfo = { vm.go(Screen.LEGAL_INFO) },
                onPersonalAdvice = {
                    when {
                        region.region != Region.DE -> vm.go(Screen.LEGAL_ADVICE_UNAVAILABLE)
                        legalAdvice.request?.status?.let { it != LegalAdviceStatus.WITHDRAWN } == true ->
                            vm.go(Screen.LEGAL_ADVICE_STATUS)
                        else -> vm.go(Screen.LEGAL_ADVICE_INTRO)
                    }
                },
                onBack = home,
                onQuickExit = onQuickExit,
            )
        }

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
                themeMode = vm.themeMode,
                onThemeMode = vm::setTheme,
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
                onBack = null,
                onQuickExit = onQuickExit,
            )
        }

        Screen.JOURNAL -> {
            val journal: JournalViewModel = viewModel()
            LaunchedEffect(Unit) { journal.load() }
            // Leaving the page (another tab, the calculator, locking) stops a PDF that is still being made.
            DisposableEffect(Unit) { onDispose { journal.cancelPdf() } }
            val context = LocalContext.current
            val launch = rememberIntentLauncher(vm::markHandoff)
            val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
                journal.saveTo(uri) { ok ->
                    if (ok != null) Toast.makeText(context, if (ok) R.string.pdf_saved else R.string.pdf_save_failed, Toast.LENGTH_SHORT).show()
                }
            }
            // The finished PDF opens the Save-as picker (Download) or the share sheet (Send).
            LaunchedEffect(journal.pdfState) {
                val ready = journal.pdfState as? PdfExportState.Ready ?: return@LaunchedEffect
                journal.pdfHandedOff()
                when (ready.target) {
                    PdfTarget.DOWNLOAD -> { vm.markHandoff(); saveLauncher.launch(ready.suggestedName) }
                    PdfTarget.SEND -> launch(pdfShareIntent(ready.uri))
                }
            }
            // The Evidence section is the start page: back from here leaves, like the old landing page.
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
                pdfState = journal.pdfState,
                onPdfDownload = { journal.openPdfDialog(PdfTarget.DOWNLOAD) },
                onPdfSend = { journal.openPdfDialog(PdfTarget.SEND) },
                onPdfRange = journal::setPdfRange,
                onPdfCreate = journal::createPdf,
                onPdfCancel = journal::cancelPdf,
                onPdfDismiss = journal::closePdfDialog,
                onExport = { journal.startExport(); vm.go(Screen.JOURNAL_EXPORT) },
                onDelete = { journal.deleteChainEntry(it) },
                onBack = null,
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
            BackHandler(onBack = toLegalTab)
            LegalInfoScreen(
                region = region.region,
                info = info,
                numbers = region.region?.let { RegionNumbers.of(it) }.orEmpty(),
                onOpenSource = { launch(RegionIntents.webIntent(it)) },
                onCallNumber = { launch(RegionIntents.dial(it)) },
                onBack = toLegalTab,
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
            val shotPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris ->
                vm.endHandoff()
                journal.addImportShots(uris)
            }
            ImportEntryScreen(
                senderText = journal.importSender,
                shots = journal.importShots,
                error = journal.importError,
                saving = journal.saving,
                canSave = journal.canSaveImport,
                region = region.region,
                readContent = journal::readContent,
                onSenderChange = journal::onImportSenderChange,
                onAddScreenshots = {
                    vm.markHandoff()
                    shotPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onRemoveScreenshot = journal::removeImportShot,
                onSave = { journal.saveImport(region.region?.code, onSaved = { vm.go(Screen.JOURNAL) }) },
                onBack = toTypes,
                onQuickExit = onQuickExit,
            )
        }

        Screen.ENTRY_PHOTO -> {
            val journal: JournalViewModel = viewModel()
            val region: RegionViewModel = viewModel()
            val launch = rememberIntentLauncher(vm::markHandoff)
            val context = LocalContext.current
            val toTypes = { vm.go(Screen.ENTRY_TYPE) }
            BackHandler(onBack = toTypes)
            // Survives the activity being recreated while the camera app is open.
            var pendingLabel by rememberSaveable { mutableStateOf<String?>(null) }
            var pendingUri by rememberSaveable { mutableStateOf<Uri?>(null) }
            val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
                vm.endHandoff()
                val label = pendingLabel
                val uri = pendingUri
                pendingLabel = null
                pendingUri = null
                if (label != null && uri != null) {
                    if (ok) journal.addCameraPhoto(label, uri) else CaptureFiles.delete(context, uri)
                }
            }
            val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
                vm.endHandoff()
                val label = pendingLabel
                pendingLabel = null
                if (label != null && uri != null) journal.addGalleryPhoto(label, uri)
            }
            PhotoEntryScreen(
                adultConfirmed = region.adultConfirmed,
                overview = journal.overviewPhoto,
                closeup = journal.closeupPhoto,
                photoError = journal.photoError,
                saving = journal.saving,
                canSave = journal.canSavePhoto,
                region = region.region,
                helpNumbers = region.region?.let { RegionNumbers.of(it) }.orEmpty(),
                readContent = journal::readContent,
                onConfirmAdult = region::confirmAdult,
                onTakePhoto = { label ->
                    val uri = journal.newCameraTarget()
                    pendingLabel = label
                    pendingUri = uri
                    vm.markHandoff()
                    try {
                        camera.launch(uri)
                    } catch (_: ActivityNotFoundException) {
                        vm.endHandoff()
                        CaptureFiles.delete(context, uri)
                        Toast.makeText(context, R.string.no_app_found, Toast.LENGTH_SHORT).show()
                    }
                },
                onPickPhoto = { label ->
                    pendingLabel = label
                    vm.markHandoff()
                    gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onRemovePhoto = journal::removePhoto,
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
            var micDenied by remember { mutableStateOf(false) }
            val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                micDenied = !granted
                if (granted) journal.startAudioRecording()
            }
            AudioEntryScreen(
                recording = journal.audioRecording,
                durationMs = journal.audioDurationMs,
                level = journal.audioLevel,
                hasRecording = journal.audioHasRecording,
                error = journal.audioError,
                micDenied = micDenied,
                saving = journal.saving,
                canSave = journal.canSaveAudio,
                region = region.region,
                onStart = {
                    if (journal.hasMicPermission()) journal.startAudioRecording()
                    else micPermission.launch(Manifest.permission.RECORD_AUDIO)
                },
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
                injuriesText = journal.examInjuries,
                saving = journal.saving,
                canSave = journal.canSaveMedical,
                region = region.region,
                onWhenChange = journal::onExamWhenChange,
                onWhereChange = journal::onExamWhereChange,
                onInjuriesChange = journal::onExamInjuriesChange,
                onOpenLegalInfo = { vm.go(Screen.LEGAL_INFO) },
                onSave = { journal.saveMedical(region.region?.code, onSaved = { vm.go(Screen.JOURNAL) }) },
                onBack = toTypes,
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
                onBack = null,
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
                onBack = null,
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
                sortedByDistance = help.sortedByDistance,
                locating = help.locating,
                onAllCategories = toCategories,
                onCallNumber = { launch(help.dialIntent(it)) },
                onSortName = help::sortByName,
                onSortDistance = {
                    help.sortByDistance()
                    if (!help.hasLocationPermission()) permission.launch(LOCATION_PERMISSIONS)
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

        Screen.LEGAL_ADVICE_UNAVAILABLE -> {
            BackHandler(onBack = toLegalTab)
            LegalAdviceUnavailableScreen(
                onSeeHelp = { vm.go(Screen.HELP) },
                onBack = toLegalTab,
                onQuickExit = onQuickExit,
            )
        }

        Screen.LEGAL_ADVICE_INTRO -> {
            val legalAdvice: LegalAdviceViewModel = viewModel()
            BackHandler(onBack = toLegalTab)
            LegalAdviceIntroScreen(
                connected = legalAdvice.connected,
                onContinue = { legalAdvice.startNewRequest(); vm.go(Screen.LEGAL_ADVICE_SELECT) },
                onEmergency = { vm.go(Screen.EMERGENCY) },
                onBack = toLegalTab,
                onQuickExit = onQuickExit,
            )
        }

        Screen.LEGAL_ADVICE_SELECT -> {
            val journal: JournalViewModel = viewModel()
            val legalAdvice: LegalAdviceViewModel = viewModel()
            LaunchedEffect(Unit) { journal.load() }
            val toIntro = { vm.go(Screen.LEGAL_ADVICE_INTRO) }
            // While reviewing, back returns to selecting rather than leaving the flow.
            BackHandler(onBack = if (legalAdvice.reviewing) legalAdvice::cancelReview else toIntro)
            LegalAdviceSelectScreen(
                entries = journal.visibleChainEntries(),
                selectedIds = legalAdvice.selectedIds,
                question = legalAdvice.question,
                conflictNames = legalAdvice.conflictNames,
                reviewing = legalAdvice.reviewing,
                sending = legalAdvice.sending,
                connected = legalAdvice.connected,
                includeName = legalAdvice.includeName,
                senderName = legalAdvice.senderName,
                filesLeftOut = LegalAdviceCase.filesLeftOut(journal.visibleChainEntries().filter { it.id in legalAdvice.selectedIds }),
                sendError = legalAdvice.sendError,
                canSend = legalAdvice.canSend,
                onIncludeNameChange = legalAdvice::chooseIncludeName,
                onSenderNameChange = legalAdvice::onSenderNameChange,
                onToggle = legalAdvice::toggleSelect,
                onSelectAll = { legalAdvice.selectAll(journal.visibleChainEntries().map { it.id }) },
                onQuestionChange = legalAdvice::onQuestionChange,
                onConflictNamesChange = legalAdvice::onConflictNamesChange,
                onReview = legalAdvice::startReview,
                onCancelReview = legalAdvice::cancelReview,
                onConsentSend = {
                    legalAdvice.send(journal.visibleChainEntries(), journal::readContent) {
                        vm.go(Screen.LEGAL_ADVICE_STATUS)
                    }
                },
                onBack = toIntro,
                onQuickExit = onQuickExit,
            )
        }

        Screen.LEGAL_ADVICE_STATUS -> {
            val legalAdvice: LegalAdviceViewModel = viewModel()
            LaunchedEffect(Unit) { legalAdvice.load() }
            BackHandler(onBack = toLegalTab)
            legalAdvice.request?.let { req ->
                LegalAdviceStatusScreen(
                    request = req,
                    connected = legalAdvice.connected,
                    checkingReply = legalAdvice.checkingReply,
                    replyCheck = legalAdvice.replyCheck,
                    onCheckReply = legalAdvice::checkForReply,
                    onWithdraw = legalAdvice::withdraw,
                    onSimulateAdvance = legalAdvice::simulateAdvanceStatus,
                    onBack = toLegalTab,
                    onQuickExit = onQuickExit,
                )
            }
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

private fun loadLegalInfo(context: android.content.Context, region: Region?): LegalInfo =
    region?.let { LegalInfoRepository(context).load(it) } ?: LegalInfo()

/** Which shell section a screen belongs to; null for screens shown without the shell. */
private fun Screen.shellTab(contactReturn: Screen): ShellTab? = when (this) {
    Screen.FIRST_RUN, Screen.CALCULATOR, Screen.REGION_PICKER -> null
    Screen.SETTINGS -> ShellTab.SETTINGS
    Screen.LEGAL_TAB, Screen.LEGAL_INFO, Screen.LEGAL_ADVICE_UNAVAILABLE, Screen.LEGAL_ADVICE_INTRO,
    Screen.LEGAL_ADVICE_SELECT, Screen.LEGAL_ADVICE_STATUS -> ShellTab.EXPERT
    Screen.EMERGENCY -> ShellTab.EMERGENCY
    Screen.CONTACT -> if (contactReturn == Screen.EMERGENCY) ShellTab.EMERGENCY else ShellTab.EVIDENCE
    Screen.HELP, Screen.HELP_CATEGORY, Screen.HELP_MAP, Screen.REGISTER_INFO -> ShellTab.MAP
    Screen.HOME, Screen.JOURNAL, Screen.ENTRY_TYPE, Screen.ENTRY_LEGAL_GATE, Screen.ENTRY_NOTE,
    Screen.ENTRY_IMPORT, Screen.ENTRY_PHOTO, Screen.ENTRY_AUDIO, Screen.ENTRY_MEDICAL,
    Screen.JOURNAL_EXPORT -> ShellTab.EVIDENCE
}

private const val SWIPE_MS = 90

private fun ShellTab.rootScreen(): Screen = when (this) {
    ShellTab.EXPERT -> Screen.LEGAL_TAB
    ShellTab.EMERGENCY -> Screen.EMERGENCY
    ShellTab.EVIDENCE -> Screen.JOURNAL
    ShellTab.MAP -> Screen.HELP
    ShellTab.SETTINGS -> Screen.SETTINGS
}
