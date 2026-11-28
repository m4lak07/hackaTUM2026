package com.veila.journal.legaladvice

import com.veila.core.AesGcmCrypto
import com.veila.journal.chain.ChainRecord
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.spec.SecretKeySpec

/** Building and reading real (uploaded) cases. Pure functions, no Android, so they are unit-tested. */
object LegalAdviceCase {
    /** File labels that hold the entry's own written text (see JournalViewModel.save / saveMedical). */
    private val TEXT_LABELS = setOf("text", "exam")

    /** Metadata left out of a case: exact coordinates. What she wrote in "where" is kept. */
    private val LEFT_OUT_METADATA = setOf("lat", "lon")

    private val json = Json { ignoreUnknownKeys = true }
    private val random = SecureRandom()

    /**
     * Text-only payload: each chosen entry's written text and details. Photos, recordings and
     * other files are never read; only their number is noted, so the lawyer knows they exist.
     */
    fun textOnlyPayload(
        selected: List<ChainRecord>,
        readContent: (String) -> ByteArray?,
        question: String?,
        conflictNames: String?,
        senderName: String?,
        replyKeyBase64: String,
    ): LegalAdviceEnvelopePayload = LegalAdviceEnvelopePayload(
        entries = selected.map { entry ->
            val textFiles = entry.files.filter { it.label in TEXT_LABELS }
            LegalAdviceEntryPayload(
                id = entry.id,
                type = entry.type.name,
                deviceTimeIso = entry.deviceTimeIso,
                metadata = entry.metadata.filterKeys { it !in LEFT_OUT_METADATA },
                text = textFiles.mapNotNull { f -> readContent(f.vaultRef)?.toString(Charsets.UTF_8) }
                    .joinToString("\n\n").ifBlank { null },
                filesLeftOut = entry.files.size - textFiles.size,
            )
        },
        question = question?.trim()?.ifBlank { null },
        conflictNames = conflictNames?.trim()?.ifBlank { null },
        senderName = senderName?.trim()?.ifBlank { null },
        replyKeyBase64 = replyKeyBase64,
    )

    fun payloadJson(payload: LegalAdviceEnvelopePayload): String =
        json.encodeToString(LegalAdviceEnvelopePayload.serializer(), payload)

    /** Number of photos/recordings/files in [selected] that a text-only case leaves out. */
    fun filesLeftOut(selected: List<ChainRecord>): Int =
        selected.sumOf { e -> e.files.count { it.label !in TEXT_LABELS } }

    /** 32 random bytes, base64. Used for the reply key and the reply secret. */
    fun randomBase64(): String = Base64.getEncoder().encodeToString(ByteArray(32).also(random::nextBytes))

    /** The server stores only this: hex SHA-256 of the secret's UTF-8 bytes (same as cases.sql). */
    fun sha256Hex(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

    /** Opens the lawyer's reply: AES-256-GCM, IV || ciphertext || tag, same layout as the case. */
    fun decryptReply(replyCiphertextBase64: String, replyKeyBase64: String): LegalAdviceReplyPayload {
        val key = SecretKeySpec(Base64.getDecoder().decode(replyKeyBase64), "AES")
        val plain = AesGcmCrypto { key }.decrypt(Base64.getDecoder().decode(replyCiphertextBase64))
        return json.decodeFromString(LegalAdviceReplyPayload.serializer(), plain.toString(Charsets.UTF_8))
    }
}
