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
    var withLocation by mutableStateOf(false)
        private set
    var saving by mutableStateOf(false)
        private set

    val canSave: Boolean get() = draft.isNotBlank() && !saving


    fun load() {
        viewModelScope.launch { entries = withContext(Dispatchers.IO) { store.all() } }
    }

    fun startNewEntry() {
        draft = ""
        withLocation = false
        saving = false
    }

    fun onDraftChange(text: String) { draft = text }

    fun hasLocationPermission(): Boolean = LocationHelper.hasPermission(app)

    fun toggleLocation(on: Boolean) { withLocation = on && hasLocationPermission() }

    /** Saves the draft. Location is best effort: if it fails or times out, the entry is saved without it. */
    fun save(onSaved: () -> Unit) {
        if (!canSave) return
        saving = true
        viewModelScope.launch {
            val loc = if (withLocation) LocationHelper.current(app) else null
            withContext(Dispatchers.IO) {
                store.add(JournalEntry(System.currentTimeMillis(), draft.trim(), loc?.lat, loc?.lon))
            }
            startNewEntry()
            onSaved()
        }
    }
}
