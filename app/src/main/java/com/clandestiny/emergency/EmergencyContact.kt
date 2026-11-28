package com.clandestiny.emergency

import com.clandestiny.core.Crypto
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class EmergencyContact(
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    /** Custom message; blank means the default text is used. */
    val message: String = "",
    val includeLocation: Boolean = true,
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
