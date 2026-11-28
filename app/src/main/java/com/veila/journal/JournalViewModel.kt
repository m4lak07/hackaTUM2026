package com.veila.journal

import android.app.Application
import android.net.Uri
import android.content.Intent
import android.content.Context
import android.content.ClipData
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.veila.BuildConfig
import com.veila.core.AesGcmCrypto
import com.veila.core.KeystoreKeys
import com.veila.core.LocationHelper
import com.veila.core.SharedFiles
import com.veila.region.Region
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Journal state and actions. Screens read the state and call these functions. */
class JournalViewModel(private val app: Application) : AndroidViewModel(app) {
    private val store by lazy {
        JournalStore(File(app.filesDir, "journal.dat"), AesGcmCrypto { KeystoreKeys.getOrCreate("journal") })
    }
    private val media by lazy {
        MediaVault(File(app.filesDir, "journal_media"), AesGcmCrypto { KeystoreKeys.getOrCreate("journal") })
    }

    var entries by mutableStateOf<List<JournalEntry>?>(null)
        private set
    var draft by mutableStateOf("")
        private set
    var whereText by mutableStateOf("")
        private set
    var whoText by mutableStateOf("")
        private set
    var withLocation by mutableStateOf(false)
        private set
    var saving by mutableStateOf(false)
        private set

    /** A written note has no required field: any one of them is enough to save. */
    val canSave: Boolean
        get() = !saving && (draft.isNotBlank() || whereText.isNotBlank() || whoText.isNotBlank())

    fun load() {
        viewModelScope.launch {
            var all = withContext(Dispatchers.IO) { store.all() }
            if (all.isEmpty() && BuildConfig.DEBUG) {
                withContext(Dispatchers.IO) { seedSampleEntries() }
                all = withContext(Dispatchers.IO) { store.all() }
            }
            entries = all
        }
    }

    /**
     * Invented sample entries for the demo, one of each type, so the timeline is never empty
     * right after a fresh install (debug builds only; never runs in a release build).
     */
    private fun seedSampleEntries() {
        val day = 24 * 60 * 60 * 1000L
        val now = System.currentTimeMillis()
        val region = Region.DE.code
        store.add(
            JournalEntry(
                createdAt = now - 4 * day,
                text = "He raised his voice and blocked the door when I tried to leave.",
                type = EntryType.NOTE,
                regionName = region,
                happenedWhere = "Kitchen, home",
                whoWasThere = "Just the two of us",
            )
        )
        store.add(
            JournalEntry(
                createdAt = now - 3 * day,
                type = EntryType.IMPORT,
                regionName = region,
                imported = true,
                media = listOf(MediaRef(media.put(PlaceholderMedia.png("Imported message (simulated)")), MediaKind.SCREENSHOT, label = "Unknown number")),
            )
        )
        store.add(
            JournalEntry(
                createdAt = now - 2 * day,
                type = EntryType.PHOTO,
                regionName = region,
                media = listOf(
                    MediaRef(media.put(PlaceholderMedia.png("Overview photo (simulated)")), MediaKind.IMAGE, label = LABEL_OVERVIEW),
                    MediaRef(media.put(PlaceholderMedia.png("Close-up photo (simulated)")), MediaKind.IMAGE, label = LABEL_CLOSEUP),
                ),
            )
        )
        store.add(JournalEntry(createdAt = now - day, type = EntryType.AUDIO, regionName = region, durationMs = 47_000L))
        store.add(
            JournalEntry(
                createdAt = now - day / 2,
                type = EntryType.MEDICAL,
                regionName = region,
                happenedAt = "Yesterday afternoon",
                examPlace = "Klinikum München",
            )
        )
    }

    fun startNewEntry() {
        draft = ""
        whereText = ""
        whoText = ""
        withLocation = false
        saving = false
    }

    fun onDraftChange(text: String) { draft = text }
    fun onWhereChange(text: String) { whereText = text }
    fun onWhoChange(text: String) { whoText = text }

    var importSender by mutableStateOf("")
        private set
    var importAdded by mutableStateOf(false)
        private set

    val canSaveImport: Boolean get() = !saving && importAdded

    fun startNewImport() {
        importSender = ""
        importAdded = false
        saving = false
    }

    fun onImportSenderChange(text: String) { importSender = text }

    /** Simulated: a real import would pick a message/screenshot. This just marks one "added". */
    fun simulateImport() { importAdded = true }

    fun saveImport(regionName: String?, onSaved: () -> Unit) {
        if (!canSaveImport) return
        saving = true
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val file = media.put(PlaceholderMedia.png("Imported message (simulated)"))
                store.add(
                    JournalEntry(
                        createdAt = System.currentTimeMillis(),
                        type = EntryType.IMPORT,
                        regionName = regionName,
                        imported = true,
                        media = listOf(MediaRef(file, MediaKind.SCREENSHOT, label = importSender.trim().ifBlank { null })),
                    )
                )
            }
            startNewImport()
            onSaved()
        }
    }

    fun hasLocationPermission(): Boolean = LocationHelper.hasPermission(app)

    fun toggleLocation(on: Boolean) { withLocation = on && hasLocationPermission() }

    /** Saves the written note. Location is best effort: if it fails or times out, it saves without it. */
    fun save(regionName: String?, onSaved: () -> Unit) {
        if (!canSave) return
        saving = true
        viewModelScope.launch {
            val loc = if (withLocation) LocationHelper.current(app) else null
            withContext(Dispatchers.IO) {
                store.add(
                    JournalEntry(
                        createdAt = System.currentTimeMillis(),
                        text = draft.trim(),
                        lat = loc?.lat,
                        lon = loc?.lon,
                        type = EntryType.NOTE,
                        regionName = regionName,
                        happenedWhere = whereText.trim().ifBlank { null },
                        whoWasThere = whoText.trim().ifBlank { null },
                    )
                )
            }
            startNewEntry()
            onSaved()
        }
    }

    var photoMedia by mutableStateOf<List<MediaRef>>(emptyList())
        private set

    val hasOverviewPhoto: Boolean get() = photoMedia.any { it.label == LABEL_OVERVIEW }
    val hasCloseupPhoto: Boolean get() = photoMedia.any { it.label == LABEL_CLOSEUP }
    val canSavePhoto: Boolean get() = !saving && photoMedia.isNotEmpty()

    fun startNewPhoto() {
        photoMedia = emptyList()
        saving = false
    }

    /** Simulated: no camera is opened. Each tap adds one placeholder image, once per kind. */
    fun addOverviewPhoto() = addPhoto(LABEL_OVERVIEW, hasOverviewPhoto)
    fun addCloseupPhoto() = addPhoto(LABEL_CLOSEUP, hasCloseupPhoto)

    private fun addPhoto(label: String, already: Boolean) {
        if (already) return
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) { media.put(PlaceholderMedia.png("$label photo (simulated)")) }
            photoMedia = photoMedia + MediaRef(file, MediaKind.IMAGE, label = label)
        }
    }

    fun savePhoto(regionName: String?, onSaved: () -> Unit) {
        if (!canSavePhoto) return
        saving = true
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                store.add(
                    JournalEntry(
                        createdAt = System.currentTimeMillis(),
                        type = EntryType.PHOTO,
                        regionName = regionName,
                        media = photoMedia,
                    )
                )
            }
            startNewPhoto()
            onSaved()
        }
    }

    var audioRecording by mutableStateOf(false)
        private set
    var audioDurationMs by mutableStateOf(0L)
        private set

    val canSaveAudio: Boolean get() = !saving && !audioRecording && audioDurationMs > 0

    fun startNewAudio() {
        audioRecording = false
        audioDurationMs = 0L
        saving = false
    }

    /** Never starts on its own - only a deliberate tap on "Start recording" calls this. */
    fun startAudioRecording() {
        if (audioRecording) return
        audioRecording = true
        audioDurationMs = 0L
        viewModelScope.launch {
            val start = System.currentTimeMillis()
            while (audioRecording) {
                delay(200)
                audioDurationMs = System.currentTimeMillis() - start
            }
        }
    }

    fun stopAudioRecording() { audioRecording = false }

    fun saveAudio(regionName: String?, onSaved: () -> Unit) {
        if (!canSaveAudio) return
        saving = true
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                store.add(
                    JournalEntry(
                        createdAt = System.currentTimeMillis(),
                        type = EntryType.AUDIO,
                        regionName = regionName,
                        durationMs = audioDurationMs,
                    )
                )
            }
            startNewAudio()
            onSaved()
        }
    }

    var examWhen by mutableStateOf("")
        private set
    var examWhere by mutableStateOf("")
        private set

    val canSaveMedical: Boolean get() = !saving && (examWhen.isNotBlank() || examWhere.isNotBlank())

    fun startNewMedical() {
        examWhen = ""
        examWhere = ""
        saving = false
    }

    fun onExamWhenChange(text: String) { examWhen = text }
    fun onExamWhereChange(text: String) { examWhere = text }

    fun saveMedical(regionName: String?, onSaved: () -> Unit) {
        if (!canSaveMedical) return
        saving = true
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                store.add(
                    JournalEntry(
                        createdAt = System.currentTimeMillis(),
                        type = EntryType.MEDICAL,
                        regionName = regionName,
                        happenedAt = examWhen.trim().ifBlank { null },
                        examPlace = examWhere.trim().ifBlank { null },
                    )
                )
            }
            startNewMedical()
            onSaved()
        }
    }

    private companion object {
        const val LABEL_OVERVIEW = "Overview"
        const val LABEL_CLOSEUP = "Close-up"
    }
    // --- Share journal: an explicit, separate action. Never part of the emergency message. ---
    /** "Include my whole journal". Unchecked every time the share screen opens. */
    var shareIncludeAll by mutableStateOf(false)
        private set
    /** The final "are you sure" dialog is showing. */
    var shareConfirming by mutableStateOf(false)
        private set
    var sharePreparing by mutableStateOf(false)
        private set

    fun startShare() {
        shareIncludeAll = false
        shareConfirming = false
        sharePreparing = false
    }

    fun chooseShareIncludeAll(on: Boolean) { shareIncludeAll = on }

    fun askShareConfirmation() { if (shareIncludeAll) shareConfirming = true }

    fun cancelShare() { shareConfirming = false }

    /**
     * After confirmation: writes all entries to a temporary unencrypted text file and opens an
     * email app with it attached, addressed to [email]. The file is readable by the email app
     * only through FileProvider, and deleted on the next app start.
     */
    fun shareJournal(email: String, subject: String, body: String, launch: (Intent) -> Unit) {
        if (!shareIncludeAll || sharePreparing) return
        shareConfirming = false
        sharePreparing = true
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val uri = withContext(Dispatchers.IO) {
                val text = formatJournalExport(store.all(), now)
                SharedFiles.writeText(app, "journal-${java.time.LocalDate.now()}.txt", text)
            }
            sharePreparing = false
            launch(journalEmailIntent(app, email, subject, body, uri))
        }
    }
}

/**
 * Email with the export attached, aimed at the phone's email app. Many email apps accept an
 * attachment only through ACTION_SEND, so the email app is looked up via a mailto: link and the
 * send intent goes straight to it; with several email apps the user picks one.
 */
fun journalEmailIntent(context: Context, email: String, subject: String, body: String, uri: Uri): Intent {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_EMAIL, arrayOf(email))
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, body)
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri("", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val emailApps = context.packageManager
        .queryIntentActivities(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")), 0)
        .map { it.activityInfo.packageName }
        .distinct()
    return when (emailApps.size) {
        1 -> send.setPackage(emailApps.single())
        else -> Intent.createChooser(send, null).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}
