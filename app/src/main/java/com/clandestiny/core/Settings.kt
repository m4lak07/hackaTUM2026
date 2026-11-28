package com.clandestiny.core

import android.content.Context
import java.util.Base64

/** Small local settings store. Holds no personal content; journal data lives elsewhere, encrypted. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val b64e = Base64.getEncoder()
    private val b64d = Base64.getDecoder()

    var setupDone: Boolean
        get() = prefs.getBoolean(KEY_SETUP_DONE, false)
        set(v) = prefs.edit().putBoolean(KEY_SETUP_DONE, v).apply()

    var disguise: Disguise
        get() = runCatching { Disguise.valueOf(prefs.getString(KEY_DISGUISE, null)!!) }
            .getOrDefault(Disguise.CLANDESTINY)
        set(v) = prefs.edit().putString(KEY_DISGUISE, v.name).apply()

    fun hasPin(): Boolean = prefs.contains(KEY_PIN_HASH)

    fun setPin(pin: String) {
        val salt = PinHasher.newSalt()
        prefs.edit()
            .putString(KEY_PIN_SALT, b64e.encodeToString(salt))
            .putString(KEY_PIN_HASH, b64e.encodeToString(PinHasher.hash(pin, salt)))
            .putInt(KEY_FAILED, 0)
            .apply()
    }

    fun clearPin() {
        prefs.edit().remove(KEY_PIN_SALT).remove(KEY_PIN_HASH).putInt(KEY_FAILED, 0).apply()
    }

    /** Milliseconds the user still has to wait before trying again, or 0. */
    fun lockoutRemainingMs(now: Long = System.currentTimeMillis()): Long =
        (prefs.getLong(KEY_LOCKOUT_UNTIL, 0) - now).coerceAtLeast(0)

    fun checkPin(pin: String, now: Long = System.currentTimeMillis()): Boolean {
        if (lockoutRemainingMs(now) > 0) return false
        val salt = prefs.getString(KEY_PIN_SALT, null)?.let(b64d::decode) ?: return true
        val hash = prefs.getString(KEY_PIN_HASH, null)?.let(b64d::decode) ?: return true
        if (PinHasher.matches(pin, salt, hash)) {
            prefs.edit().putInt(KEY_FAILED, 0).apply()
            return true
        }
        val failed = prefs.getInt(KEY_FAILED, 0) + 1
        val edit = prefs.edit().putInt(KEY_FAILED, failed)
        if (failed % MAX_ATTEMPTS == 0) edit.putLong(KEY_LOCKOUT_UNTIL, now + LOCKOUT_MS)
        edit.apply()
        return false
    }

    private companion object {
        const val KEY_SETUP_DONE = "setup_done"
        const val KEY_DISGUISE = "disguise"
        const val KEY_PIN_SALT = "pin_salt"
        const val KEY_PIN_HASH = "pin_hash"
        const val KEY_FAILED = "pin_failed"
        const val KEY_LOCKOUT_UNTIL = "pin_lockout_until"
        const val MAX_ATTEMPTS = 5
        const val LOCKOUT_MS = 30_000L
    }
}
