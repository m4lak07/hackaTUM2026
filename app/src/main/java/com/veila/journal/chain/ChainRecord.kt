package com.veila.journal.chain

import com.veila.journal.EntryType
import kotlinx.serialization.Serializable
import java.security.MessageDigest

enum class EntrySource { CAPTURED, IMPORTED }

/** One encrypted blob referenced by a record. The hash is over the ORIGINAL plaintext bytes,
 *  never the ciphertext - it proves the real content hasn't changed, not just the file on disk. */
@Serializable
data class ContentFile(
    val vaultRef: String,
    val sha256: String,
    val label: String? = null,
)

@Serializable
data class TimestampRecord(
    val tokenBase64: String,
    val certChainBase64: List<String>,
    val genTimeIso: String,
    val verified: Boolean,
)

/**
 * One tamper-evident journal record. Immutable once appended: nothing here is ever rewritten.
 * A correction is a new record; a deletion is a new record with [files] empty and [refersTo] set
 * (see ChainStore/ChainViewModel) - the original record this one refers to is never touched.
 */
@Serializable
data class ChainRecord(
    val id: String,
    val type: EntryType,
    val source: EntrySource,
    /** ISO-8601 with the device's own UTC offset, e.g. "2026-11-28T14:03:11+01:00". */
    val deviceTimeIso: String,
    /** The same instant, forced to UTC - "Always show device time and confirmed time separately." */
    val utcTimeIso: String,
    val appVersion: String,
    /** Hex SHA-256 of the previous record in the chain; null only for the very first record ever. */
    val prevRecordHash: String?,
    val files: List<ContentFile> = emptyList(),
    /** Free-form (region, where/who/examPlace...), sorted by key when hashed so order never matters. */
    val metadata: Map<String, String> = emptyMap(),
    val recordHash: String,
    val signatureBase64: String,
    /** Null = still waiting on the timestamp service (offline, or not retried yet). */
    val timestamp: TimestampRecord? = null,
    /** Set only on a deletion tombstone: the id of the record whose content was removed. */
    val refersTo: String? = null,
)

/**
 * The canonical, documented byte format a [ChainRecord]'s hash is computed over - reimplemented
 * identically by the exported verify.py, so an export can be checked with no trust in this app.
 *
 * UTF-8 text, one field per line, newline-joined, in this exact order:
 *   id
 *   type name (enum constant name)
 *   source name (enum constant name)
 *   deviceTimeIso
 *   utcTimeIso
 *   appVersion
 *   prevRecordHash, or "" if null
 *   each file's sha256, in list order, joined by ","
 *   metadata entries sorted by key, each "key=value", joined by ";"
 *   refersTo, or "" if null
 *
 * recordHash = hex(SHA-256(that UTF-8 byte string)). Computed from everything EXCEPT
 * recordHash/signatureBase64/timestamp themselves, which only exist after this is computed.
 */
fun canonicalBytes(
    id: String,
    type: EntryType,
    source: EntrySource,
    deviceTimeIso: String,
    utcTimeIso: String,
    appVersion: String,
    prevRecordHash: String?,
    files: List<ContentFile>,
    metadata: Map<String, String>,
    refersTo: String?,
): ByteArray {
    val lines = listOf(
        id,
        type.name,
        source.name,
        deviceTimeIso,
        utcTimeIso,
        appVersion,
        prevRecordHash.orEmpty(),
        files.joinToString(",") { it.sha256 },
        metadata.toSortedMap().entries.joinToString(";") { "${it.key}=${it.value}" },
        refersTo.orEmpty(),
    )
    return lines.joinToString("\n").toByteArray(Charsets.UTF_8)
}

fun ChainRecord.canonicalBytes(): ByteArray =
    canonicalBytes(id, type, source, deviceTimeIso, utcTimeIso, appVersion, prevRecordHash, files, metadata, refersTo)

fun sha256Hex(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
