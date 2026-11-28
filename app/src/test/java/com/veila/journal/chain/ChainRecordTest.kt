package com.veila.journal.chain

import com.veila.journal.EntryType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ChainRecordTest {
    private fun bytes(
        id: String = "id-1",
        prev: String? = "prevHash",
        files: List<ContentFile> = listOf(ContentFile("v1", "aa"), ContentFile("v2", "bb")),
        metadata: Map<String, String> = mapOf("region" to "DE", "who" to "me"),
        refersTo: String? = null,
    ) = canonicalBytes(id, EntryType.NOTE, EntrySource.CAPTURED, "2026-11-28T14:00:00+01:00", "2026-11-28T13:00:00Z", "0.1", prev, files, metadata, refersTo)

    /** Same inputs must always produce the same 32-byte (64 hex char) SHA-256 hash. */
    @Test fun sameInputsAlwaysProduceTheSameHash() {
        val hash = sha256Hex(bytes())
        assertEquals(64, hash.length)
        assertEquals(hash, sha256Hex(bytes()))
    }

    /** The exact byte layout is pinned here, character for character - this is what verify.py
     *  must reproduce too, so a format change here is a deliberate, visible decision. */
    @Test fun canonicalByteLayoutIsExactlyThisAndNothingElse() {
        val text = String(bytes(), Charsets.UTF_8)
        assertEquals(
            "id-1\nNOTE\nCAPTURED\n2026-11-28T14:00:00+01:00\n2026-11-28T13:00:00Z\n0.1\nprevHash\naa,bb\nregion=DE;who=me\n",
            text,
        )
    }

    @Test fun metadataOrderNeverMattersOnlyKeysAndValuesDo() {
        val a = bytes(metadata = linkedMapOf("who" to "me", "region" to "DE"))
        val b = bytes(metadata = linkedMapOf("region" to "DE", "who" to "me"))
        assertEquals(sha256Hex(a), sha256Hex(b))
    }

    @Test fun changingAnyFieldChangesTheHash() {
        val base = sha256Hex(bytes())
        assertNotEquals(base, sha256Hex(bytes(id = "id-2")))
        assertNotEquals(base, sha256Hex(bytes(prev = "otherHash")))
        assertNotEquals(base, sha256Hex(bytes(files = listOf(ContentFile("v1", "zz")))))
        assertNotEquals(base, sha256Hex(bytes(metadata = mapOf("region" to "NL"))))
        assertNotEquals(base, sha256Hex(bytes(refersTo = "id-0")))
    }

    @Test fun missingPrevHashAndNoFilesEncodeAsEmptyNotNull() {
        val tombstone = canonicalBytes(
            "id-del", EntryType.NOTE, EntrySource.CAPTURED, "2026-11-28T14:00:00+01:00", "2026-11-28T13:00:00Z",
            "0.1", null, emptyList(), mapOf("deleted" to "true"), "id-1",
        )
        val text = String(tombstone, Charsets.UTF_8)
        assertEquals(
            "id-del\nNOTE\nCAPTURED\n2026-11-28T14:00:00+01:00\n2026-11-28T13:00:00Z\n0.1\n\n\ndeleted=true\nid-1",
            text,
        )
    }

    @Test fun chainRecordExtensionMatchesTheFreeFunction() {
        val record = ChainRecord(
            id = "id-1", type = EntryType.NOTE, source = EntrySource.CAPTURED,
            deviceTimeIso = "2026-11-28T14:00:00+01:00", utcTimeIso = "2026-11-28T13:00:00Z",
            appVersion = "0.1", prevRecordHash = "prevHash",
            files = listOf(ContentFile("v1", "aa"), ContentFile("v2", "bb")),
            metadata = mapOf("region" to "DE", "who" to "me"),
            recordHash = "placeholder", signatureBase64 = "placeholder",
        )
        assertEquals(sha256Hex(bytes()), sha256Hex(record.canonicalBytes()))
    }
}
