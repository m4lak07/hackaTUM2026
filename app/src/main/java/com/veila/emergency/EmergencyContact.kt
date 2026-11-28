package com.veila.emergency

import com.veila.core.Crypto
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class EmergencyContact(
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    /** Emergency message written in Settings; blank means the default text (in the phone's language). */
    val message: String = "",
    /** Add the current location to the emergency message, if the phone can find it quickly. */
    val includeLocation: Boolean = false,
) {
    val isSet: Boolean get() = phone.isNotBlank() || email.isNotBlank()
}

/** The trusted contact, encrypted on disk like the journal. */
class EmergencyContactStore(private val file: File, private val crypto: Crypto) {
    private val json = Json { ignoreUnknownKeys = true }

    fun load(): EmergencyContact = runCatching {
        json.decodeFromString(EmergencyContact.serializer(), String(crypto.decrypt(file.readBytes())))
    }.getOrDefault(EmergencyContact())

    fun save(contact: EmergencyContact) {
        file.writeBytes(crypto.encrypt(json.encodeToString(EmergencyContact.serializer(), contact).toByteArray()))
    }
}
