package com.veila.emergency

import android.app.Application
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.veila.R
import com.veila.core.AesGcmCrypto
import com.veila.core.KeystoreKeys
import com.veila.core.LocationHelper
import kotlinx.coroutines.launch
import java.io.File

enum class ContactChannel { SMS, EMAIL }

class EmergencyViewModel(private val app: Application) : AndroidViewModel(app) {
    private val store = EmergencyContactStore(
        File(app.filesDir, "contact.dat"),
        AesGcmCrypto { KeystoreKeys.getOrCreate("contact") },
    )

    var contact by mutableStateOf(store.load())
        private set

    /** Draft being edited on the contact screen. */
    var draft by mutableStateOf(contact)
        private set

    var preparing by mutableStateOf(false)
        private set

    // --- Emergency message, written in Settings, stored encrypted with the contact. ---
    /** Message text in the Settings editor. */
    var messageDraft by mutableStateOf(contact.message.ifBlank { defaultMessage })
        private set
    /** "Add my location" as shown in the Settings editor. */
    var locationDraft by mutableStateOf(contact.includeLocation)
        private set
    var messageSaved by mutableStateOf(false)
        private set

    val defaultMessage: String get() = app.getString(R.string.emergency_default_message)
    val messageText: String get() = contact.message.ifBlank { defaultMessage }

    fun startEditMessage() {
        messageDraft = messageText
        locationDraft = contact.includeLocation
        messageSaved = false
    }

    fun editMessage(text: String) { messageDraft = text; messageSaved = false }

    /** Call with true only once location permission is granted. */
    fun chooseLocation(on: Boolean) { locationDraft = on && hasLocationPermission(); messageSaved = false }

    fun saveMessage() {
        val text = messageDraft.trim()
        // Saving the default wording, or nothing, keeps "use the default" so a language change still applies.
        val stored = if (text.isEmpty() || text == defaultMessage) "" else text
        contact = contact.copy(message = stored, includeLocation = locationDraft)
        store.save(contact)
        messageDraft = messageText
        messageSaved = true
    }

    fun resetMessage() {
        messageDraft = defaultMessage
        messageSaved = false
    }

    fun dial(number: String): Intent = EmergencyIntents.dial(number)

    /**
     * Opens the SMS app with the emergency message, ready to send. Never sends by itself and never
     * attaches the journal. If location is enabled, waits at most a few seconds for it and goes on
     * without it otherwise.
     */
    fun messageContact(channel: ContactChannel, launch: (Intent) -> Unit) {
        if (preparing) return
        preparing = true
        viewModelScope.launch {
            val c = contact
            val loc = if (c.includeLocation) LocationHelper.current(app, timeoutMs = LOCATION_TIMEOUT_MS) else null
            val body = buildEmergencyMessage(
                messageText,
                loc,
                app.getString(R.string.emergency_location_label),
            )
            preparing = false
            launch(
                when (channel) {
                    ContactChannel.SMS -> EmergencyIntents.sms(c.phone, body)
                    ContactChannel.EMAIL -> EmergencyIntents.email(c.email, app.getString(R.string.emergency_email_subject), body)
                }
            )
        }
    }

    fun startEdit() { draft = contact }
    fun editDraft(update: EmergencyContact) { draft = update }
    fun hasLocationPermission(): Boolean = LocationHelper.hasPermission(app)

    fun saveDraft() {
        val clean = draft.copy(name = draft.name.trim(), phone = draft.phone.trim(), email = draft.email.trim())
        store.save(clean)
        contact = clean
    }

    private companion object {
        const val LOCATION_TIMEOUT_MS = 3_000L
    }
}
