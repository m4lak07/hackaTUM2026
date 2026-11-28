package com.veila.journal

import com.veila.core.Crypto
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.Base64

enum class EntryType { NOTE, IMPORT, PHOTO, AUDIO, MEDICAL }
enum class MediaKind { IMAGE, SCREENSHOT }

/** One captured or imported file, encrypted separately under filesDir/journal_media. */
@Serializable
data class MediaRef(
    val file: String,
    val kind: MediaKind,
    val label: String? = null,
    val simulated: Boolean = true,
)

/**
 * [text] was the only free-form field; it's now optional ("all fields optional" for a written
 * note) and the newer fields are all nullable with defaults, so an existing 4-field stored line
 * decodes fine with [type] defaulting to [EntryType.NOTE] and everything else empty.
 */
@Serializable
data class JournalEntry(
    val createdAt: Long,
    val text: String = "",
    val lat: Double? = null,
    val lon: Double? = null,
    val type: EntryType = EntryType.NOTE,
    val regionName: String? = null,
    val happenedAt: String? = null,
    val happenedWhere: String? = null,
    val whoWasThere: String? = null,
    val media: List<MediaRef> = emptyList(),
    val imported: Boolean = false,
    val durationMs: Long? = null,
    val examPlace: String? = null,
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
