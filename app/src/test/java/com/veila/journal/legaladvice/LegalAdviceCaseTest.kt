package com.veila.journal.legaladvice

import com.veila.core.AesGcmCrypto
import com.veila.journal.EntryType
import com.veila.journal.chain.ChainRecord
import com.veila.journal.chain.ContentFile
import com.veila.journal.chain.EntrySource
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.KeyPairGenerator
import java.util.Base64
import javax.crypto.spec.SecretKeySpec

/** Fake data only. */
class LegalAdviceCaseTest {
    private fun record(id: String, type: EntryType, files: List<ContentFile>, metadata: Map<String, String> = emptyMap()) =
        ChainRecord(id, type, EntrySource.CAPTURED, "2026-11-28T10:00:00+01:00", "2026-11-28T09:00:00Z", "0.1",
            null, files, metadata, "hash-$id", "sig")

    private val vault = mapOf(
        "note-ref" to "Fake note: he shouted at me on Tuesday.".toByteArray(),
        "exam-ref" to "When: Monday\nWhere: Fake Clinic".toByteArray(),
        "photo-ref" to byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1, 2, 3),
        "audio-ref" to byteArrayOf(9, 9, 9),
    )
    private val read: (String) -> ByteArray? = { ref -> vault[ref] }

    private val note = record("n1", EntryType.NOTE, listOf(ContentFile("note-ref", "h", "text")),
        mapOf("where" to "Fake Street 1", "lat" to "48.1", "lon" to "11.5", "region" to "Munich"))
    private val photo = record("p1", EntryType.PHOTO, listOf(ContentFile("photo-ref", "h", "Overview")))
    private val medical = record("m1", EntryType.MEDICAL, listOf(ContentFile("exam-ref", "h", "exam")))
    private val audio = record("a1", EntryType.AUDIO, listOf(ContentFile("audio-ref", "h", null)))

    @Test
    fun textOnlyPayloadNeverContainsMediaBytes() {
        val readRefs = mutableListOf<String>()
        val payload = LegalAdviceCase.textOnlyPayload(listOf(note, photo, medical, audio), { readRefs += it; read(it) },
            null, null, null, "rk")
        assertEquals(listOf("note-ref", "exam-ref"), readRefs) // photo and audio are never even read
        assertEquals("Fake note: he shouted at me on Tuesday.", payload.entries[0].text)
        assertEquals("When: Monday\nWhere: Fake Clinic", payload.entries[2].text)
        assertNull(payload.entries[1].text)
        assertEquals(1, payload.entries[1].filesLeftOut)
        assertEquals(1, payload.entries[3].filesLeftOut)
        assertTrue(payload.entries.all { it.fileContentsBase64.isEmpty() })
        assertEquals(2, LegalAdviceCase.filesLeftOut(listOf(note, photo, medical, audio)))
    }

    @Test
    fun exactCoordinatesAreLeftOutButWrittenPlaceIsKept() {
        val meta = LegalAdviceCase.textOnlyPayload(listOf(note), read, null, null, null, "rk").entries.single().metadata
        assertFalse("lat" in meta || "lon" in meta)
        assertEquals("Fake Street 1", meta["where"])
    }

    @Test
    fun anonymousByDefaultNameOnlyWhenGiven() {
        assertNull(LegalAdviceCase.textOnlyPayload(listOf(note), read, null, null, null, "rk").senderName)
        assertNull(LegalAdviceCase.textOnlyPayload(listOf(note), read, null, null, "  ", "rk").senderName)
        assertEquals("Fake Name", LegalAdviceCase.textOnlyPayload(listOf(note), read, null, null, " Fake Name ", "rk").senderName)
    }

    @Test
    fun sealedCaseOpensWithLawyerKeyAndCarriesReplyKey() {
        val lawyer = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val replyKey = LegalAdviceCase.randomBase64()
        val payload = LegalAdviceCase.textOnlyPayload(listOf(note, photo), read, "Fake question?", null, null, replyKey)
        val sealed = LegalAdviceEnvelope.seal(LegalAdviceCase.payloadJson(payload), lawyer.public)
        assertFalse(String(Base64.getDecoder().decode(sealed.ciphertextBase64), Charsets.ISO_8859_1).contains("shouted"))
        val opened = Json.decodeFromString(LegalAdviceEnvelopePayload.serializer(),
            LegalAdviceEnvelope.open(sealed, lawyer.private))
        assertEquals(replyKey, opened.replyKeyBase64)
        assertEquals("Fake question?", opened.question)
    }

    @Test
    fun replyDecryptsWithReplyKeyOnly() {
        val replyKey = LegalAdviceCase.randomBase64()
        val json = """{"documentsWell":"Fake: dates are clear.","nextSteps":"Fake: step one."}"""
        val ct = AesGcmCrypto { SecretKeySpec(Base64.getDecoder().decode(replyKey), "AES") }.encrypt(json.toByteArray())
        val reply = LegalAdviceCase.decryptReply(Base64.getEncoder().encodeToString(ct), replyKey)
        assertEquals("Fake: dates are clear.", reply.documentsWell)
        assertEquals("", reply.expectedOutcome)
        val wrong = runCatching { LegalAdviceCase.decryptReply(Base64.getEncoder().encodeToString(ct), LegalAdviceCase.randomBase64()) }
        assertTrue(wrong.isFailure)
    }

    @Test
    fun secretHashMatchesTheDatabaseFormula() {
        // cases.sql: encode(sha256(convert_to(secret, 'UTF8')), 'hex')
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", LegalAdviceCase.sha256Hex("abc"))
        assertNotEquals(LegalAdviceCase.randomBase64(), LegalAdviceCase.randomBase64())
        assertEquals(32, Base64.getDecoder().decode(LegalAdviceCase.randomBase64()).size)
    }

    @Test
    fun oldSavedRequestsStillLoad() {
        val old = """{"id":"x","status":"SENT","selectedEntryIds":[],"question":null,"conflictNames":null,
            "createdAtIso":"t","envelopeCiphertextBase64":"c","wrappedKeyBase64":"w"}"""
        val req = Json { ignoreUnknownKeys = true }.decodeFromString(LegalAdviceRequest.serializer(), old)
        assertFalse(req.isUploaded)
    }
}
