package com.clandestiny.emergency

import android.app.Application
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.clandestiny.R
import com.clandestiny.core.AesGcmCrypto
import com.clandestiny.core.KeystoreKeys
import com.clandestiny.core.LocationHelper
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

    val defaultMessage: String get() = app.getString(R.string.emergency_default_message)

    fun dial(number: String): Intent = EmergencyIntents.dial(number)

    /**
     * Prepares the SMS or email to the contact and passes the intent to [launch].
     * Waits at most a few seconds for location and sends without it if none arrives.
     */
    fun messageContact(channel: ContactChannel, launch: (Intent) -> Unit) {
        if (preparing) return
        preparing = true
        viewModelScope.launch {
            val c = contact
            val loc = if (c.includeLocation) LocationHelper.current(app, timeoutMs = LOCATION_TIMEOUT_MS) else null
            val body = buildEmergencyMessage(
                c.message.ifBlank { defaultMessage },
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
        const val LOCATION_TIMEOUT_MS = 4_000L
    }
}
