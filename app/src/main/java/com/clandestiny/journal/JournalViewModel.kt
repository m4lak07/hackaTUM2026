package com.clandestiny.journal

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.clandestiny.core.AesGcmCrypto
import com.clandestiny.core.KeystoreKeys
import com.clandestiny.core.LocationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/** Journal state and actions. Screens read the state and call these functions. */
class JournalViewModel(private val app: Application) : AndroidViewModel(app) {
    private val store by lazy {
        JournalStore(File(app.filesDir, "journal.dat"), AesGcmCrypto { KeystoreKeys.getOrCreate("journal") })
    }

    var entries by mutableStateOf<List<JournalEntry>?>(null)
        private set
    var draft by mutableStateOf("")
        private set
    var withLocation by mutableStateOf(false)
        private set
    var saving by mutableStateOf(false)
        private set

    val canSave: Boolean get() = draft.isNotBlank() && !saving && !listening

    // --- Voice input. Text only; no audio is ever stored. ---
    private val voice = VoiceInput(app)

    var voiceLanguage by mutableStateOf(
        if (Locale.getDefault().language == "de") VoiceLanguage.GERMAN else VoiceLanguage.ENGLISH
    )
        private set
    var listening by mutableStateOf(false)
        private set
    var partialSpeech by mutableStateOf("")
        private set
    var voiceError by mutableStateOf<VoiceError?>(null)
        private set
    /** On-device recognition is missing; ask the user before using an online service. */
    var askOnlineConsent by mutableStateOf(false)
        private set
    /** Speech recognition isn't available at all on this phone. */
    var voiceUnavailable by mutableStateOf(false)
        private set
    /** True when on-device recognition exists but lacks the chosen language. */
    var onDeviceLanguageMissing by mutableStateOf(false)
        private set
    val canDownloadLanguage: Boolean get() = voice.canDownloadLanguage()

    /** Consent for online recognition, for this session only. */
    private var onlineConsent = false

    fun selectVoiceLanguage(l: VoiceLanguage) {
        voiceLanguage = l
        onDeviceLanguageMissing = false
    }

    /** Call after the microphone permission is granted. */
    fun startVoice() {
        voiceError = null
        voiceUnavailable = false
        when {
            voice.onDeviceAvailable() && !onDeviceLanguageMissing -> listen(onDevice = true)
            !voice.onlineAvailable() -> voiceUnavailable = true
            onlineConsent -> listen(onDevice = false)
            else -> askOnlineConsent = true
        }
    }

    fun downloadLanguage() {
        askOnlineConsent = false
        voice.downloadLanguage(voiceLanguage)
    }

    fun answerOnlineConsent(useOnline: Boolean) {
        askOnlineConsent = false
        onlineConsent = useOnline
        if (useOnline) listen(onDevice = false)
    }

    fun dismissVoiceMessage() {
        voiceUnavailable = false
        voiceError = null
    }

    fun stopVoice() {
        voice.stop()
        listening = false
        partialSpeech = ""
    }

    private fun listen(onDevice: Boolean) {
        listening = true
        partialSpeech = ""
        voice.start(
            voiceLanguage, onDevice,
            onPartial = { partialSpeech = it },
            onFinal = { text ->
                if (text.isNotBlank()) draft = listOf(draft.trimEnd(), text).filter { it.isNotEmpty() }.joinToString(" ")
                listening = false
                partialSpeech = ""
            },
            onError = { e ->
                listening = false
                partialSpeech = ""
                if (onDevice && e == VoiceError.LANGUAGE_UNAVAILABLE) {
                    // Treat as "on-device not available": say so and ask before going online.
                    onDeviceLanguageMissing = true
                    if (onlineConsent && voice.onlineAvailable()) listen(onDevice = false) else askOnlineConsent = true
                } else {
                    voiceError = e
                }
            },
        )
    }

    override fun onCleared() = voice.stop()

    fun load() {
        viewModelScope.launch { entries = withContext(Dispatchers.IO) { store.all() } }
    }

    fun startNewEntry() {
        stopVoice()
        voiceError = null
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
