package com.clandestiny.journal

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

enum class VoiceLanguage(val tag: String) { ENGLISH("en-US"), GERMAN("de-DE") }

enum class VoiceError { NO_MATCH, LANGUAGE_UNAVAILABLE, NO_PERMISSION, NETWORK, BUSY, OTHER }

/** Adds a dictated phrase to existing text with exactly one space between them. */
fun appendDictation(base: String, phrase: String): String {
    val p = phrase.trim()
    if (p.isEmpty()) return base
    val b = base.trimEnd()
    return if (b.isEmpty()) p else "$b $p"
}

/**
 * Speech-to-text with the platform SpeechRecognizer. Only text comes back; the app never
 * receives or stores audio. Must be used on the main thread.
 */
class VoiceInput(private val context: Context) {
    private var recognizer: SpeechRecognizer? = null

    /** On-device recognition (Android 12+), audio stays on the phone. */
    fun onDeviceAvailable(): Boolean =
        Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)

    /** The phone's default recognition service, which may send audio to an online service. */
    fun onlineAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    /** Android 13+ can download an on-device language pack. No audio is involved. */
    fun canDownloadLanguage(): Boolean = Build.VERSION.SDK_INT >= 33 && onDeviceAvailable()

    fun downloadLanguage(language: VoiceLanguage) {
        if (Build.VERSION.SDK_INT < 33) return
        cancel()
        val r = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        recognizer = r
        r.triggerModelDownload(recognizeIntent(language, onDevice = true))
    }

    private fun recognizeIntent(language: VoiceLanguage, onDevice: Boolean) =
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.tag)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.tag)
            .putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, true)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, onDevice)
            // Hints only; some recognizers ignore them. Allow natural pauses between sentences.
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)

    /** Listens for one utterance. Exactly one of [onFinal] or [onError] is called at the end. */
    fun start(
        language: VoiceLanguage,
        onDevice: Boolean,
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit,
        onError: (VoiceError) -> Unit,
    ) {
        cancel()
        val r = if (onDevice && Build.VERSION.SDK_INT >= 31) SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        else SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = r
        // Callbacks from a recognizer we already replaced or cancelled are ignored.
        fun current() = recognizer === r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onPartialResults(b: Bundle?) { if (current()) firstResult(b)?.let(onPartial) }
            override fun onResults(b: Bundle?) { if (current()) { release(r); onFinal(firstResult(b).orEmpty()) } }
            override fun onError(error: Int) { if (current()) { release(r); onError(mapError(error)) } }
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        r.startListening(recognizeIntent(language, onDevice))
    }

    /** Stop listening but still deliver what was heard so far (via onFinal). */
    fun finish() {
        recognizer?.stopListening()
    }

    /** Stop immediately and drop any pending result. */
    fun cancel() {
        recognizer?.let { release(it) }
    }

    private fun release(r: SpeechRecognizer) {
        if (recognizer === r) recognizer = null
        r.cancel()
        r.destroy()
    }

    private fun firstResult(b: Bundle?): String? =
        b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.takeIf { it.isNotBlank() }

    private fun mapError(code: Int): VoiceError = when (code) {
        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> VoiceError.NO_MATCH
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> VoiceError.NO_PERMISSION
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
        SpeechRecognizer.ERROR_SERVER, SpeechRecognizer.ERROR_SERVER_DISCONNECTED -> VoiceError.NETWORK
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
            VoiceError.LANGUAGE_UNAVAILABLE
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> VoiceError.BUSY
        else -> VoiceError.OTHER
    }
}
