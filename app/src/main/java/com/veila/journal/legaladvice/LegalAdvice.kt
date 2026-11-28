package com.veila.journal.legaladvice

import kotlinx.serialization.Serializable

enum class LegalAdviceStatus { SENT, OPENED, ANSWERED, WITHDRAWN }

/**
 * The lawyer's answer always follows this fixed template (brief §3): what the timeline
 * documents well, what's missing, next steps in order, what can realistically be expected (in
 * words, never a percentage or score), where to get further free help, and who answered.
 * Never generated or pre-filled by AI - only ever the fixed DEMO placeholder until a real lawyer
 * answers.
 */
@Serializable
data class LegalAdviceAnswer(
    val documentsWell: String,
    val missingOrUnclear: String,
    val nextSteps: String,
    val expectedOutcome: String,
    val furtherHelp: String,
    val lawyerName: String,
    val barChamber: String,
    val dateIso: String,
)

/**
 * One legal-advice request. There is only ever one at a time - a withdrawn or answered request
 * is replaced by the next one, never edited in place (the envelope itself is immutable once
 * sent; only [status] and [answer] change afterwards).
 */
@Serializable
data class LegalAdviceRequest(
    val id: String,
    val status: LegalAdviceStatus,
    val selectedEntryIds: List<String>,
    val question: String?,
    val conflictNames: String?,
    val createdAtIso: String,
    val sentAtIso: String? = null,
    val openedAtIso: String? = null,
    val answeredAtIso: String? = null,
    val withdrawnAtIso: String? = null,
    /** What "the server" holds: ciphertext and a wrapped AES key only. Cannot be decrypted
     *  without the lawyer's private key - see [com.veila.journal.legaladvice.LegalAdviceEnvelope]. */
    val envelopeCiphertextBase64: String,
    val wrappedKeyBase64: String,
    val answer: LegalAdviceAnswer? = null,
    /** Set only when the case was really uploaded (see LegalAdviceApi). */
    val caseCode: String? = null,
    /** Unguessable per-case secret; the server keeps only its SHA-256. Needed to fetch the reply. */
    val replySecret: String? = null,
    /** The AES key the reply is encrypted with (also inside the encrypted case for the lawyer). */
    val replyKeyBase64: String? = null,
    val sentWithName: Boolean = false,
) {
    /** Uploaded to the real case server, as opposed to the earlier on-device demo. */
    val isUploaded: Boolean get() = caseCode != null && replySecret != null && replyKeyBase64 != null

    /** Withdrawing is possible before AND after the lawyer opens it (brief §4) - after that the
     *  UI must honestly say records may have to be kept, not hide the option. Once answered or
     *  already withdrawn there is nothing left to withdraw. */
    val canWithdraw: Boolean
        get() = status == LegalAdviceStatus.SENT || status == LegalAdviceStatus.OPENED
}
