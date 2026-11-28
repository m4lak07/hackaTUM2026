package com.clandestiny.journal

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

enum class VoiceLanguage(val tag: String) { ENGLISH("en-US"), GERMAN("de-DE") }

enum class VoiceError { NO_MATCH, LANGUAGE_UNAVAILABLE, NO_PERMISSION, NETWORK, BUSY, OTHER }

/**
 * Why a recognition round failed: the mapped error, the raw SpeechRecognizer code, and what the
 * microphone delivered (loudest level in dB as reported by the recognizer, and whether it detected speech).
 */
data class VoiceFailure(
    val error: VoiceError,
    val code: Int,
    val maxRmsDb: Float?,
    val speechDetected: Boolean,
) {
    /**
     * Recognizer levels run from about -2 dB (silence) to about 10 dB; normal speech is well above
     * 5 dB. Below this nothing usable reached the microphone (e.g. emulator started without audio).
     */
    val micSilent: Boolean get() = maxRmsDb == null || maxRmsDb < SILENCE_DB

    companion object {
        const val SILENCE_DB = 4f
    }
}

fun speechErrorName(code: Int): String = when (code) {
    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "NETWORK_TIMEOUT"
    SpeechRecognizer.ERROR_NETWORK -> "NETWORK"
    SpeechRecognizer.ERROR_AUDIO -> "AUDIO"
    SpeechRecognizer.ERROR_SERVER -> "SERVER"
    SpeechRecognizer.ERROR_CLIENT -> "CLIENT"
    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "SPEECH_TIMEOUT"
    SpeechRecognizer.ERROR_NO_MATCH -> "NO_MATCH"
    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "RECOGNIZER_BUSY"
    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "INSUFFICIENT_PERMISSIONS"
    SpeechRecognizer.ERROR_TOO_MANY_REQUESTS -> "TOO_MANY_REQUESTS"
    SpeechRecognizer.ERROR_SERVER_DISCONNECTED -> "SERVER_DISCONNECTED"
    SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED -> "LANGUAGE_NOT_SUPPORTED"
    SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "LANGUAGE_UNAVAILABLE"
    SpeechRecognizer.ERROR_CANNOT_CHECK_SUPPORT -> "CANNOT_CHECK_SUPPORT"
    else -> "UNKNOWN"
}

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
    private companion object {
        const val TAG = "VoiceInput"
    }

    private var recognizer: SpeechRecognizer? = null

    /** On-device recognition (Android 12+), audio stays on the phone. */
    fun onDeviceAvailable(): Boolean =
        Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)

    /** The phone's default recognition service, which may send audio to an online service. */
    fun onlineAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    /** Android 13+ can download an on-device language pack. No audio is involved. */
    /**
     * Android 13+: whether the on-device pack for [language] is installed. Null if the phone
     * can't tell. Logged so the reason shows up in Logcat.
     */
    fun checkOnDeviceLanguage(language: VoiceLanguage, onResult: (Boolean?) -> Unit) {
        if (Build.VERSION.SDK_INT < 33 || !onDeviceAvailable()) { onResult(null); return }
        val r = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        r.checkRecognitionSupport(
            recognizeIntent(language, onDevice = true),
            context.mainExecutor,
            object : android.speech.RecognitionSupportCallback {
                override fun onSupportResult(support: android.speech.RecognitionSupport) {
                    val installed = support.installedOnDeviceLanguages.any { it.equals(language.tag, ignoreCase = true) }
                    Log.i(TAG, "on-device ${language.tag}: installed=$installed " +
                        "installedLanguages=${support.installedOnDeviceLanguages} pending=${support.pendingOnDeviceLanguages}")
                    r.destroy()
                    onResult(installed)
                }
                override fun onError(error: Int) {
                    Log.w(TAG, "checkRecognitionSupport error=$error (${speechErrorName(error)})")
                    r.destroy()
                    onResult(null)
                }
            },
        )
    }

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
            // Must be Int: the Google service reads these with getInt() and ignores a Long.
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500)
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2000)

    /** Listens for one utterance. Exactly one of [onFinal] or [onError] is called at the end. */
    fun start(
        language: VoiceLanguage,
        onDevice: Boolean,
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit,
        onError: (VoiceFailure) -> Unit,
    ) {
        cancel()
        Log.i(TAG, "start language=${language.tag} onDevice=$onDevice")
        var maxRms: Float? = null
        var speechDetected = false
        val r = if (onDevice && Build.VERSION.SDK_INT >= 31) SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        else SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = r
        // Callbacks from a recognizer we already replaced or cancelled are ignored.
        fun current() = recognizer === r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onPartialResults(b: Bundle?) { if (current()) firstResult(b)?.let(onPartial) }
            override fun onResults(b: Bundle?) {
                if (!current()) return
                release(r)
                val text = firstResult(b).orEmpty()
                // Log only lengths and levels, never the words.
                Log.i(TAG, "results chars=${text.length} maxRmsDb=$maxRms speechDetected=$speechDetected")
                onFinal(text)
            }
            override fun onError(error: Int) {
                if (!current()) return
                release(r)
                Log.w(TAG, "error code=$error (${speechErrorName(error)}) maxRmsDb=$maxRms speechDetected=$speechDetected")
                onError(VoiceFailure(mapError(error), error, maxRms, speechDetected))
            }
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() { speechDetected = true }
            override fun onRmsChanged(rmsdB: Float) { maxRms = maxOf(maxRms ?: rmsdB, rmsdB) }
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
