package com.veila.journal

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.veila.core.AesGcmCrypto
import com.veila.core.KeystoreKeys
import com.veila.core.LocationHelper
import kotlinx.coroutines.Dispatchers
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
        viewModelScope.launch { entries = withContext(Dispatchers.IO) { store.all() } }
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
}
