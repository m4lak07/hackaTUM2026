package com.veila.journal.chain

import com.veila.core.RecordSigner
import java.security.PublicKey

sealed class ChainResult {
    object Valid : ChainResult()
    object Empty : ChainResult()
    data class Failed(val atIndex: Int, val entryId: String, val reason: String) : ChainResult()
}

/**
 * Verifies a chain in append order: recomputed hash matches the stored one (catches any byte
 * changed anywhere in the record), each record's prevRecordHash matches the previous record's
 * recordHash (catches removal or reordering), and the signature verifies against the given
 * public key. Stops and reports the FIRST failure with which entry and why - never attempts to
 * patch or continue past it.
 */
object ChainVerifier {
    fun verify(records: List<ChainRecord>, publicKey: PublicKey): ChainResult {
        if (records.isEmpty()) return ChainResult.Empty
        records.forEachIndexed { index, record ->
            val recomputed = sha256Hex(record.canonicalBytes())
            if (recomputed != record.recordHash) {
                return ChainResult.Failed(index, record.id, "stored hash does not match its own content")
            }
            val expectedPrev = if (index == 0) null else records[index - 1].recordHash
            if (record.prevRecordHash != expectedPrev) {
                return ChainResult.Failed(index, record.id, "does not chain from the previous entry - removed, reordered, or inserted")
            }
            val signatureOk = runCatching {
                RecordSigner.verify(publicKey, record.recordHash.toByteArray(Charsets.UTF_8), java.util.Base64.getDecoder().decode(record.signatureBase64))
            }.getOrDefault(false)
            if (!signatureOk) {
                return ChainResult.Failed(index, record.id, "signature does not verify")
            }
        }
        return ChainResult.Valid
    }
}
