package com.clandestiny.core

import android.content.Context
import java.util.Base64

const val PIN_MIN = 4
const val PIN_MAX = 8

/** Small local settings store. Holds no personal content; journal data lives elsewhere, encrypted. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val b64e = Base64.getEncoder()
    private val b64d = Base64.getDecoder()

    var firstRunNoteSeen: Boolean
        get() = prefs.getBoolean(KEY_FIRST_RUN, false)
        set(v) = prefs.edit().putBoolean(KEY_FIRST_RUN, v).apply()

    /** Last chosen dictation language (enum name), remembered between entries. */
    var voiceLanguage: String?
        get() = prefs.getString(KEY_VOICE_LANGUAGE, null)
        set(v) = prefs.edit().putString(KEY_VOICE_LANGUAGE, v).apply()

    fun hasPin(): Boolean = prefs.contains(KEY_PIN_HASH)

    fun setPin(pin: String) {
        val salt = PinHasher.newSalt()
        prefs.edit()
            .putString(KEY_PIN_SALT, b64e.encodeToString(salt))
            .putString(KEY_PIN_HASH, b64e.encodeToString(PinHasher.hash(pin, salt)))
            .apply()
    }

    fun clearPin() {
        prefs.edit().remove(KEY_PIN_SALT).remove(KEY_PIN_HASH).apply()
    }

    /** Slow on purpose (PBKDF2). Call off the main thread. */
    fun checkPin(pin: String): Boolean {
        val salt = prefs.getString(KEY_PIN_SALT, null)?.let(b64d::decode) ?: return false
        val hash = prefs.getString(KEY_PIN_HASH, null)?.let(b64d::decode) ?: return false
        return PinHasher.matches(pin, salt, hash)
    }

    private companion object {
        const val KEY_FIRST_RUN = "first_run_note_seen"
        const val KEY_VOICE_LANGUAGE = "voice_language"
        const val KEY_PIN_SALT = "pin_salt"
        const val KEY_PIN_HASH = "pin_hash"
    }
}
