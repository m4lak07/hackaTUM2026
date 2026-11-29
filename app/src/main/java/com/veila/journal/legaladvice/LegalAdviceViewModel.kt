package com.veila.journal.legaladvice

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.veila.BuildConfig
import com.veila.R
import com.veila.core.AesGcmCrypto
import com.veila.core.KeystoreKeys
import com.veila.journal.chain.ChainRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.time.OffsetDateTime
import java.util.Base64
import java.util.UUID

/** Legal-advice request state and actions. Screens read the state and call these functions,
 *  same division of responsibility as [com.veila.journal.JournalViewModel]. */
class LegalAdviceViewModel(private val app: Application) : AndroidViewModel(app) {
    private val store by lazy {
        LegalAdviceStore(File(app.filesDir, "legal_advice.dat"), AesGcmCrypto { KeystoreKeys.getOrCreate("legal_advice") })
    }

    /** DEMO-only stand-in for the lawyer's own key pair - see [KeystoreKeys.getOrCreateEncryptionKeyPair]. */
    private val lawyerKeyPair by lazy { KeystoreKeys.getOrCreateEncryptionKeyPair(LAWYER_KEY_ALIAS) }
    private val json = Json { ignoreUnknownKeys = true }
    private val api = LegalAdviceApi(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_PUBLISHABLE_KEY)

    /** True when the app is set up to upload real (encrypted) cases; otherwise the on-device demo. */
    val connected: Boolean get() = api.isConfigured

    var request by mutableStateOf<LegalAdviceRequest?>(null)
        private set
    var selectedIds by mutableStateOf<Set<String>>(emptySet())
        private set
    var question by mutableStateOf("")
        private set
    var conflictNames by mutableStateOf("")
        private set
    var reviewing by mutableStateOf(false)
        private set
    var sending by mutableStateOf(false)
        private set
    /** Anonymous by default; she can choose to include her name. */
    var includeName by mutableStateOf(false)
        private set
    var senderName by mutableStateOf("")
        private set
    var sendError by mutableStateOf<ApiFailure?>(null)
        private set
    var checkingReply by mutableStateOf(false)
        private set
    /** Result of the last "Check for reply" that found nothing or failed. */
    var replyCheck by mutableStateOf<ReplyCheck?>(null)
        private set

    /** Reads and decrypts off the main thread: a Keystore decrypt on the UI thread stalled
     *  the tab-switch animation every time the Legal help tab opened. */
    fun load() {
        viewModelScope.launch {
            request = withContext(Dispatchers.IO) { store.load() }
        }
    }

    /** None preselected, per brief §2.2. */
    fun startNewRequest() {
        selectedIds = emptySet()
        question = ""
        conflictNames = ""
        reviewing = false
        sending = false
        includeName = false
        senderName = ""
        sendError = null
    }

    fun chooseIncludeName(on: Boolean) { includeName = on }
    fun onSenderNameChange(text: String) { senderName = text }

    /** Sending needs at least one entry, and a name when she chose to include it. */
    val canSend: Boolean get() = canReview && !sending && (!includeName || senderName.isNotBlank())

    fun toggleSelect(id: String) {
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
    }

    fun selectAll(ids: List<String>) {
        selectedIds = ids.toSet()
    }

    fun onQuestionChange(text: String) { question = text }
    fun onConflictNamesChange(text: String) { conflictNames = text }

    val canReview: Boolean get() = selectedIds.isNotEmpty()

    fun startReview() { if (canReview) { reviewing = true; sendError = null } }
    fun cancelReview() { reviewing = false; sendError = null }

    /**
     * Builds the envelope from exactly the selected entries' real content (full file content,
     * not just metadata) and the separately-collected question/conflict names, persists only
     * the ciphertext as "the server copy", and sets status SENT. Nothing leaves this device for
     * real - there is no backend in this prototype; this is the one real cryptographic artifact
     * standing in for what a server would receive.
     */
    fun send(allEntries: List<ChainRecord>, readContent: (String) -> ByteArray?, onSent: () -> Unit) {
        if (connected) return sendForReal(allEntries, readContent, onSent)
        if (!canReview || sending) return
        sending = true
        val selectedQuestion = question.trim().ifBlank { null }
        val selectedNames = conflictNames.trim().ifBlank { null }
        viewModelScope.launch {
            val newRequest = withContext(Dispatchers.IO) {
                val selected = allEntries.filter { it.id in selectedIds }
                val payload = LegalAdviceEnvelopePayload(
                    entries = selected.map { entry ->
                        LegalAdviceEntryPayload(
                            id = entry.id,
                            type = entry.type.name,
                            deviceTimeIso = entry.deviceTimeIso,
                            metadata = entry.metadata,
                            fileContentsBase64 = entry.files.map { file ->
                                Base64.getEncoder().encodeToString(readContent(file.vaultRef) ?: ByteArray(0))
                            },
                        )
                    },
                    question = selectedQuestion,
                    conflictNames = selectedNames,
                )
                val payloadJson = json.encodeToString(LegalAdviceEnvelopePayload.serializer(), payload)
                val sealed = LegalAdviceEnvelope.seal(payloadJson, lawyerKeyPair.public)
                val now = OffsetDateTime.now().toString()
                LegalAdviceRequest(
                    id = UUID.randomUUID().toString(),
                    status = LegalAdviceStatus.SENT,
                    selectedEntryIds = selectedIds.toList(),
                    question = selectedQuestion,
                    conflictNames = selectedNames,
                    createdAtIso = now,
                    sentAtIso = now,
                    envelopeCiphertextBase64 = sealed.ciphertextBase64,
                    wrappedKeyBase64 = sealed.wrappedKeyBase64,
                )
            }
            store.save(newRequest)
            request = newRequest
            reviewing = false
            sending = false
            onSent()
        }
    }

    /**
     * Real case: text-only payload sealed on this phone with her [LegalAdviceEnvelope] for the
     * lawyer's published public key, then only the ciphertext is uploaded. "Sent" is shown only
     * after the server has confirmed and returned a case code.
     */
    private fun sendForReal(allEntries: List<ChainRecord>, readContent: (String) -> ByteArray?, onSent: () -> Unit) {
        if (!canSend) return
        sending = true
        sendError = null
        val chosenName = senderName.takeIf { includeName }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val key = api.lawyerPublicKey()
                    val replyKey = LegalAdviceCase.randomBase64()
                    val secret = LegalAdviceCase.randomBase64()
                    val selected = allEntries.filter { it.id in selectedIds }
                    val payload = LegalAdviceCase.textOnlyPayload(selected, readContent, question, conflictNames, chosenName, replyKey)
                    val sealed = LegalAdviceEnvelope.seal(LegalAdviceCase.payloadJson(payload), key.publicKey())
                    val code = api.submitCase(sealed, key.keyId, LegalAdviceCase.sha256Hex(secret))
                    val now = OffsetDateTime.now().toString()
                    LegalAdviceRequest(
                        id = UUID.randomUUID().toString(),
                        status = LegalAdviceStatus.SENT,
                        selectedEntryIds = selectedIds.toList(),
                        question = payload.question,
                        conflictNames = payload.conflictNames,
                        createdAtIso = now,
                        sentAtIso = now,
                        envelopeCiphertextBase64 = sealed.ciphertextBase64,
                        wrappedKeyBase64 = sealed.wrappedKeyBase64,
                        caseCode = code,
                        replySecret = secret,
                        replyKeyBase64 = replyKey,
                        sentWithName = chosenName != null,
                    ).also { store.save(it) }
                }
            }
            sending = false
            result.onSuccess {
                request = it
                reviewing = false
                replyCheck = null
                onSent()
            }.onFailure { e ->
                sendError = (e as? LegalAdviceApiException)?.failure ?: ApiFailure.FAILED
            }
        }
    }

    /** "Check for reply": fetches the encrypted reply with the case secret and decrypts it here. */
    fun checkForReply() {
        val current = request ?: return
        if (!current.isUploaded || checkingReply) return
        checkingReply = true
        replyCheck = null
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    api.replyCiphertext(current.caseCode!!, current.replySecret!!)?.let { ct ->
                        val reply = LegalAdviceCase.decryptReply(ct, current.replyKeyBase64!!)
                        val now = OffsetDateTime.now().toString()
                        current.copy(
                            status = LegalAdviceStatus.ANSWERED,
                            answeredAtIso = now,
                            answer = LegalAdviceAnswer(
                                documentsWell = reply.documentsWell,
                                missingOrUnclear = reply.missingOrUnclear,
                                nextSteps = reply.nextSteps,
                                expectedOutcome = reply.expectedOutcome,
                                furtherHelp = reply.furtherHelp,
                                lawyerName = "", // users never see the lawyer's name
                                barChamber = "",
                                dateIso = now,
                            ),
                        ).also { store.save(it) }
                    }
                }
            }
            checkingReply = false
            result.onSuccess { answered ->
                if (answered != null) request = answered else replyCheck = ReplyCheck.NONE_YET
            }.onFailure { e ->
                replyCheck = if ((e as? LegalAdviceApiException)?.failure == ApiFailure.OFFLINE) ReplyCheck.OFFLINE else ReplyCheck.FAILED
            }
        }
    }

    /** Before the lawyer opens it, this just removes the request. After, the honest caveat
     *  (brief §4) is shown by the screen - the button itself stays visible either way. */
    fun withdraw() {
        val current = request ?: return
        if (!current.canWithdraw) return
        viewModelScope.launch {
            val withdrawn = current.copy(status = LegalAdviceStatus.WITHDRAWN, withdrawnAtIso = OffsetDateTime.now().toString())
            withContext(Dispatchers.IO) { store.save(withdrawn) }
            request = withdrawn
        }
    }

    /**
     * DEMO only: there is no real lawyer, so one tap advances SENT -> OPENED, and the next tap
     * OPENED -> ANSWERED. On that final step this really decrypts the stored envelope with the
     * Keystore private key to prove the round trip genuinely works, then discards the decrypted
     * payload and shows only the fixed PLACEHOLDER template - never a generated assessment.
     */
    fun simulateAdvanceStatus() {
        val current = request ?: return
        viewModelScope.launch {
            val now = OffsetDateTime.now().toString()
            val advanced = when (current.status) {
                LegalAdviceStatus.SENT -> current.copy(status = LegalAdviceStatus.OPENED, openedAtIso = now)
                LegalAdviceStatus.OPENED -> withContext(Dispatchers.IO) {
                    runCatching {
                        LegalAdviceEnvelope.open(
                            LegalAdviceEnvelope.Sealed(current.envelopeCiphertextBase64, current.wrappedKeyBase64),
                            lawyerKeyPair.private,
                        )
                    }
                    current.copy(status = LegalAdviceStatus.ANSWERED, answeredAtIso = now, answer = placeholderAnswer(now))
                }
                LegalAdviceStatus.ANSWERED, LegalAdviceStatus.WITHDRAWN -> current
            }
            if (advanced != current) {
                withContext(Dispatchers.IO) { store.save(advanced) }
                request = advanced
            }
        }
    }

    private fun placeholderAnswer(nowIso: String) = LegalAdviceAnswer(
        documentsWell = app.getString(R.string.legal_advice_sample_documents_well),
        missingOrUnclear = app.getString(R.string.legal_advice_sample_missing),
        nextSteps = app.getString(R.string.legal_advice_sample_next_steps),
        expectedOutcome = app.getString(R.string.legal_advice_sample_outcome),
        furtherHelp = app.getString(R.string.legal_advice_sample_further_help),
        lawyerName = app.getString(R.string.legal_advice_sample_lawyer_name),
        barChamber = app.getString(R.string.legal_advice_sample_bar_chamber),
        dateIso = nowIso,
    )

    enum class ReplyCheck { NONE_YET, OFFLINE, FAILED }

    private companion object {
        const val LAWYER_KEY_ALIAS = "demo_lawyer_rsa"
    }
}
