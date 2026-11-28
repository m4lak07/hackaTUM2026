package com.clandestiny.journal

import com.clandestiny.core.Crypto
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.Base64

@Serializable
data class JournalEntry(
    val createdAt: Long,
    val text: String,
    val lat: Double? = null,
    val lon: Double? = null,
)

/**
 * Append-only encrypted journal. Each line in the file is one entry, encrypted on its own.
 * There is deliberately no update or delete.
 */
class JournalStore(private val file: File, private val crypto: Crypto) {
    private val json = Json { ignoreUnknownKeys = true }

    @Synchronized
    fun add(entry: JournalEntry) {
        val sealed = crypto.encrypt(json.encodeToString(JournalEntry.serializer(), entry).toByteArray())
        file.appendText(Base64.getEncoder().encodeToString(sealed) + "\n")
    }

    /** All readable entries, newest first. Unreadable lines are skipped, never deleted. */
    @Synchronized
    fun all(): List<JournalEntry> {
        if (!file.exists()) return emptyList()
        return file.readLines().filter { it.isNotBlank() }.mapNotNull { line ->
            runCatching {
                val plain = crypto.decrypt(Base64.getDecoder().decode(line))
                json.decodeFromString(JournalEntry.serializer(), String(plain))
            }.getOrNull()
        }.sortedByDescending { it.createdAt }
    }
}
