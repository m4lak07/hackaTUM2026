package com.veila.journal

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaRecorder
import java.io.File

/**
 * Records from the microphone to a temporary AAC file, which [takeBytes] reads and deletes so
 * the caller can encrypt it. Nothing is written to shared storage.
 */
class AudioRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var file: File? = null


    fun start(): Boolean {
        discard()
        if (!hasPermission(context)) return false
        val out = CaptureFiles.newAudioFile(context)
        val r = MediaRecorder(context)
        return try {
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioSamplingRate(44_100)
            r.setAudioEncodingBitRate(96_000)
            r.setOutputFile(out)
            r.prepare()
            r.start()
            recorder = r
            file = out
            true
        } catch (_: Exception) {
            r.release()
            out.delete()
            false
        }
    }

    /** Loudest input since the last call, 0..1. Drives the level bar, so the user can see the
     *  microphone is actually picking up sound. */
    fun level(): Float = (runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0) / 32767f).coerceIn(0f, 1f)

    /** False if nothing usable was recorded (e.g. stopped within a split second). */
    fun stop(): Boolean {
        val r = recorder ?: return false
        recorder = null
        val ok = runCatching { r.stop() }.isSuccess
        r.release()
        if (!ok) { file?.delete(); file = null }
        return ok
    }

    /** The finished recording's bytes; the temp file is deleted. */
    fun takeBytes(): ByteArray? {
        val f = file ?: return null
        file = null
        return runCatching { f.readBytes() }.getOrNull().also { f.delete() }?.takeIf { it.isNotEmpty() }
    }

    fun discard() {
        recorder?.let { runCatching { it.stop() }; it.release() }
        recorder = null
        file?.delete()
        file = null
    }

    companion object {
        const val MIME = "audio/mp4"

        fun hasPermission(context: Context): Boolean =
            context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }
}
