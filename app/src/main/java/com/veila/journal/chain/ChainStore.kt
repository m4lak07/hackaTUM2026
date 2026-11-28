package com.veila.journal.chain

import com.veila.core.Crypto
import kotlinx.serialization.json.Json
import java.io.File
import java.util.Base64

/**
 * Append-only encrypted chain log, parallel to and separate from the legacy `journal.dat`
 * (`JournalStore`) - this file only ever holds [ChainRecord]s, one per line, same
 * encrypt-then-Base64-then-append-a-line mechanism `JournalStore` already uses. There is
 * deliberately no update or delete: a correction is a new record, a deletion is a tombstone
 * record (see `ChainViewModel`) - this class never rewrites or removes a line.
 */
class ChainStore(private val file: File, private val crypto: Crypto) {
    private val json = Json { ignoreUnknownKeys = true }

    @Synchronized
    fun append(record: ChainRecord) {
        val sealed = crypto.encrypt(json.encodeToString(ChainRecord.serializer(), record).toByteArray())
        file.appendText(Base64.getEncoder().encodeToString(sealed) + "\n")
    }

    /** Raw file order (oldest first) - the only order the hash chain's prevRecordHash linkage is
     *  actually defined over. Unreadable lines are skipped, never deleted, so a corrupted line
     *  shows up as a chain-verification failure rather than silently vanishing. */
    @Synchronized
    fun allInAppendOrder(): List<ChainRecord> {
        if (!file.exists()) return emptyList()
        return file.readLines().filter { it.isNotBlank() }.mapNotNull { line ->
            runCatching {
                val plain = crypto.decrypt(Base64.getDecoder().decode(line))
                json.decodeFromString(ChainRecord.serializer(), String(plain))
            }.getOrNull()
        }
    }

    /** For display only - newest first. Never used for verification. */
    fun allNewestFirst(): List<ChainRecord> = allInAppendOrder().asReversed()

    fun lastRecordHash(): String? = allInAppendOrder().lastOrNull()?.recordHash
}
