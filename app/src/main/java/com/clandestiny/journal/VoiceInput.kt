package com.clandestiny.journal

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

enum class VoiceLanguage(val tag: String) { ENGLISH("en-US"), GERMAN("de-DE") }

enum class VoiceError { NO_MATCH, LANGUAGE_UNAVAILABLE, NO_PERMISSION, NETWORK, OTHER }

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
        stop()
        val r = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        recognizer = r
        r.triggerModelDownload(recognizeIntent(language, onDevice = true))
    }

    private fun recognizeIntent(language: VoiceLanguage, onDevice: Boolean) =
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.tag)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, onDevice)

    fun start(
        language: VoiceLanguage,
        onDevice: Boolean,
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit,
        onError: (VoiceError) -> Unit,
    ) {
        stop()
        val r = if (onDevice && Build.VERSION.SDK_INT >= 31) SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        else SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onPartialResults(b: Bundle?) { firstResult(b)?.let(onPartial) }
            override fun onResults(b: Bundle?) { onFinal(firstResult(b).orEmpty()); stop() }
            override fun onError(error: Int) { onError(mapError(error)); stop() }
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        r.startListening(recognizeIntent(language, onDevice))
    }

    fun stop() {
        recognizer?.run { cancel(); destroy() }
        recognizer = null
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
        else -> VoiceError.OTHER
    }
}
