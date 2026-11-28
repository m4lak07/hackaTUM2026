package com.veila.journal.chain

import com.veila.core.RecordSigner
import com.veila.journal.EntryType
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.KeyPairGenerator
import java.security.spec.ECGenParameterSpec
import java.util.Base64

/**
 * The closest a JVM test gets to "an export verifies on another machine" without shelling out
 * to Python: serialize a chain to the exact manifest.json shape ExportBuilder writes, parse it
 * back with a completely independent JSON walk (no ChainRecord class involved, same as verify.py
 * sees it), recompute every hash and signature from those raw fields, and confirm they agree.
 * Actually running verify.py against a real exported package on a separate machine is a manual
 * check, not automated here.
 */
class ExportVerifyTest {
    private val keyPair = KeyPairGenerator.getInstance("EC").apply {
        initialize(ECGenParameterSpec("secp256r1"))
    }.generateKeyPair()

    private fun signedRecord(id: String, prev: String?): ChainRecord {
        val files = listOf(ContentFile("vault-$id", sha256Hex(id.toByteArray())))
        val metadata = mapOf("region" to "DE")
        val hash = sha256Hex(canonicalBytes(id, EntryType.NOTE, EntrySource.CAPTURED, "2026-11-28T10:00:00+01:00", "2026-11-28T09:00:00Z", "0.1", prev, files, metadata, null))
        val signature = Base64.getEncoder().encodeToString(RecordSigner.sign(keyPair.private, hash.toByteArray(Charsets.UTF_8)))
        return ChainRecord(id, EntryType.NOTE, EntrySource.CAPTURED, "2026-11-28T10:00:00+01:00", "2026-11-28T09:00:00Z", "0.1", prev, files, metadata, hash, signature)
    }

    /** Mirrors verify.py's canonical_bytes() exactly, but reading only raw parsed JSON - no
     *  ChainRecord class, same as a from-scratch reimplementation on another machine would do. */
    private fun canonicalBytesFromRawJson(obj: kotlinx.serialization.json.JsonObject): ByteArray {
        fun str(key: String): String =
            (obj[key] as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { it != kotlinx.serialization.json.JsonNull }?.content ?: ""
        val files = (obj["files"] as kotlinx.serialization.json.JsonArray).map {
            ((it as kotlinx.serialization.json.JsonObject)["sha256"] as kotlinx.serialization.json.JsonPrimitive).content
        }
        val metadata = (obj["metadata"] as kotlinx.serialization.json.JsonObject).entries
            .associate { it.key to (it.value as kotlinx.serialization.json.JsonPrimitive).content }
        val lines = listOf(
            str("id"), str("type"), str("source"), str("deviceTimeIso"), str("utcTimeIso"), str("appVersion"),
            str("prevRecordHash"),
            files.joinToString(","),
            metadata.toSortedMap().entries.joinToString(";") { "${it.key}=${it.value}" },
            str("refersTo"),
        )
        return lines.joinToString("\n").toByteArray(Charsets.UTF_8)
    }

    @Test fun manifestJsonRoundTripsAndEveryRecordStillVerifiesFromRawParsedFields() {
        val r1 = signedRecord("e1", null)
        val r2 = signedRecord("e2", r1.recordHash)
        val records = listOf(r1, r2)

        val manifestJson = Json.encodeToString(ListSerializer(ChainRecord.serializer()), records)
        val parsed = Json.parseToJsonElement(manifestJson) as kotlinx.serialization.json.JsonArray

        assertEquals(2, parsed.size)
        parsed.forEachIndexed { index, element ->
            val obj = element as kotlinx.serialization.json.JsonObject
            val recomputedHash = sha256Hex(canonicalBytesFromRawJson(obj))
            val storedHash = (obj["recordHash"] as kotlinx.serialization.json.JsonPrimitive).content
            assertEquals("record $index hash must match when recomputed from raw parsed JSON", storedHash, recomputedHash)

            val signatureBase64 = (obj["signatureBase64"] as kotlinx.serialization.json.JsonPrimitive).content
            val verifies = RecordSigner.verify(keyPair.public, storedHash.toByteArray(Charsets.UTF_8), Base64.getDecoder().decode(signatureBase64))
            assertTrue("record $index signature must verify from raw parsed JSON", verifies)
        }
    }

    @Test fun tamperingTheSerializedJsonIsCaughtByRecomputingTheHash() {
        val record = signedRecord("e1", null)
        val manifestJson = Json.encodeToString(ListSerializer(ChainRecord.serializer()), listOf(record))
        val tampered = manifestJson.replace("\"region\":\"DE\"", "\"region\":\"FR\"")
        val obj = (Json.parseToJsonElement(tampered) as kotlinx.serialization.json.JsonArray)[0] as kotlinx.serialization.json.JsonObject

        val recomputedHash = sha256Hex(canonicalBytesFromRawJson(obj))
        val storedHash = (obj["recordHash"] as kotlinx.serialization.json.JsonPrimitive).content
        assertTrue(storedHash != recomputedHash)
    }
}
