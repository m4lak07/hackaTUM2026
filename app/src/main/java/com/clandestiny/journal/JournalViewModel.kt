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
import com.clandestiny.core.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
    private val settings = Settings(app)

    var voiceLanguage by mutableStateOf(
        settings.voiceLanguage?.let { runCatching { VoiceLanguage.valueOf(it) }.getOrNull() }
            ?: if (Locale.getDefault().language == "de") VoiceLanguage.GERMAN else VoiceLanguage.ENGLISH
    )
        private set
    /** True from tapping Dictate until dictation has fully ended. */
    var listening by mutableStateOf(false)
        private set
    /** True after Stop while the last words are still being turned into text. */
    var finishing by mutableStateOf(false)
        private set
    var voiceError by mutableStateOf<VoiceFailure?>(null)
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
    /** Text confirmed so far; the phrase being spoken is shown after it. */
    private var dictationBase = ""
    /** The user wants to keep dictating (until Stop). Recognition restarts after each phrase. */
    private var keepListening = false
    private var usingOnDevice = true
    private var silentRounds = 0
    private var heardSomething = false
    private var lastFailure: VoiceFailure? = null

    fun selectVoiceLanguage(l: VoiceLanguage) {
        voiceLanguage = l
        settings.voiceLanguage = l.name
        onDeviceLanguageMissing = false
    }

    /** Call after the microphone permission is granted. */
    fun startVoice() {
        voiceError = null
        voiceUnavailable = false
        if (voice.onDeviceAvailable() && !onDeviceLanguageMissing) {
            // Ask the phone whether the language pack is installed instead of waiting for a failure.
            voice.checkOnDeviceLanguage(voiceLanguage) { installed ->
                if (installed == false) onDeviceLanguageMissing = true
                chooseRecognizer()
            }
        } else {
            chooseRecognizer()
        }
    }

    private fun chooseRecognizer() {
        when {
            voice.onDeviceAvailable() && !onDeviceLanguageMissing -> beginDictation(onDevice = true)
            !voice.onlineAvailable() -> voiceUnavailable = true
            onlineConsent -> beginDictation(onDevice = false)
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
        if (useOnline) beginDictation(onDevice = false)
    }

    fun dismissVoiceMessage() {
        voiceUnavailable = false
        voiceError = null
    }

    /** Stop button: keep everything heard so far, including the phrase being spoken. */
    fun stopVoice() {
        if (!listening) return
        keepListening = false
        finishing = true
        voice.finish()
        // Some recognizers never answer after stop; don't leave the user waiting.
        viewModelScope.launch {
            delay(FINISH_TIMEOUT_MS)
            if (finishing) endDictation()
        }
    }

    /** Leaving the screen or locking: stop at once. Text already shown in the box stays. */
    fun cancelVoice() {
        keepListening = false
        voice.cancel()
        endDictation()
    }

    private fun beginDictation(onDevice: Boolean) {
        usingOnDevice = onDevice
        dictationBase = draft
        keepListening = true
        silentRounds = 0
        heardSomething = false
        listening = true
        finishing = false
        listenOnce()
    }

    private fun listenOnce() {
        voice.start(
            voiceLanguage, usingOnDevice,
            onPartial = { phrase ->
                heardSomething = true
                draft = appendDictation(dictationBase, phrase)
            },
            onFinal = { phrase ->
                if (phrase.isBlank()) silentRounds++ else { silentRounds = 0; heardSomething = true }
                dictationBase = appendDictation(dictationBase, phrase)
                draft = dictationBase
                continueOrEnd()
            },
            onError = { failure ->
                val e = failure.error
                // Keep a phrase that was shown but never confirmed.
                dictationBase = draft
                when {
                    usingOnDevice && e == VoiceError.LANGUAGE_UNAVAILABLE -> {
                        // Treat as "on-device not available": say so and ask before going online.
                        endDictation()
                        onDeviceLanguageMissing = true
                        if (onlineConsent && voice.onlineAvailable()) beginDictation(onDevice = false)
                        else askOnlineConsent = true
                    }
                    e == VoiceError.NO_MATCH -> {
                        silentRounds++
                        lastFailure = failure
                        if (!keepListening && !heardSomething) voiceError = failure
                        continueOrEnd()
                    }
                    e == VoiceError.BUSY && keepListening -> viewModelScope.launch {
                        delay(300)
                        if (keepListening) listenOnce() else endDictation()
                    }
                    else -> {
                        voiceError = failure
                        endDictation()
                    }
                }
            },
        )
    }

    private fun continueOrEnd() {
        if (keepListening && silentRounds < MAX_SILENT_ROUNDS) {
            listenOnce()
        } else {
            if (keepListening && !heardSomething) voiceError = lastFailure
            endDictation()
        }
    }

    private fun endDictation() {
        keepListening = false
        listening = false
        finishing = false
    }

    override fun onCleared() = voice.cancel()

    fun load() {
        viewModelScope.launch { entries = withContext(Dispatchers.IO) { store.all() } }
    }

    fun startNewEntry() {
        cancelVoice()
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

    private companion object {
        /** After this many silent rounds in a row, dictation ends by itself. */
        const val MAX_SILENT_ROUNDS = 3
        const val FINISH_TIMEOUT_MS = 3_000L
    }
}
