package com.veila.core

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

    /** The chosen region's enum name (not ordinal), or null if none is chosen yet. */
    var regionName: String?
        get() = prefs.getString(KEY_REGION, null)
        set(v) = prefs.edit().apply { if (v == null) remove(KEY_REGION) else putString(KEY_REGION, v) }.apply()

    /** Whether the person has confirmed they are 18+ for body/injury photos. */
    var adultConfirmed: Boolean
        get() = prefs.getBoolean(KEY_ADULT, false)
        set(v) = prefs.edit().putBoolean(KEY_ADULT, v).apply()

    /** Light/dark choice; unknown or missing values fall back to SYSTEM. */
    var themeMode: ThemeMode
        get() = prefs.getString(KEY_THEME, null)
            ?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } } ?: ThemeMode.SYSTEM
        set(v) = prefs.edit().putString(KEY_THEME, v.name).apply()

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
        const val KEY_PIN_SALT = "pin_salt"
        const val KEY_PIN_HASH = "pin_hash"
        const val KEY_REGION = "region"
        const val KEY_ADULT = "adult_confirmed"
        const val KEY_THEME = "theme_mode"
    }
}
