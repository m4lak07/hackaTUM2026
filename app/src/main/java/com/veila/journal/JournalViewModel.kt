package com.veila.journal

import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.veila.R
import com.veila.journal.pdf.JournalPdfBuilder
import com.veila.journal.pdf.PDF_DATE
import com.veila.journal.pdf.PDF_DATE_TIME
import com.veila.journal.pdf.PdfHeader
import com.veila.journal.pdf.PdfText
import com.veila.journal.pdf.buildPdfEntries
import com.veila.journal.pdf.earliestEntryDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.util.Locale
import android.app.Application
import android.net.Uri
import android.content.Intent
import android.content.Context
import android.content.ClipData
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.veila.BuildConfig
import com.veila.core.AesGcmCrypto
import com.veila.core.KeystoreKeys
import com.veila.core.LocationHelper
import com.veila.core.RecordSigner
import com.veila.core.SharedFiles
import com.veila.journal.chain.ChainRecord
import com.veila.journal.chain.ChainResult
import com.veila.journal.chain.ChainStore
import com.veila.journal.chain.ChainVerifier
import com.veila.journal.chain.ContentFile
import com.veila.journal.chain.EntrySource
import com.veila.journal.chain.ExportBuilder
import com.veila.journal.chain.TimestampClient
import com.veila.journal.chain.TimestampRecord
import com.veila.journal.chain.TsaConfig
import com.veila.journal.chain.canonicalBytes
import com.veila.journal.chain.sha256Hex
import com.veila.region.Region
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.Base64
import java.util.UUID

/** Journal state and actions. Screens read the state and call these functions. */
class JournalViewModel(private val app: Application) : AndroidViewModel(app) {
    private val store by lazy {
        JournalStore(File(app.filesDir, "journal.dat"), AesGcmCrypto { KeystoreKeys.getOrCreate("journal") })
    }
    private val media by lazy {
        MediaVault(File(app.filesDir, "journal_media"), AesGcmCrypto { KeystoreKeys.getOrCreate("journal") })
    }
    private val chainStore by lazy {
        ChainStore(File(app.filesDir, "journal_chain.dat"), AesGcmCrypto { KeystoreKeys.getOrCreate("journal") })
    }
    private val signingKeyPair by lazy { KeystoreKeys.getOrCreateSigningKeyPair("journal_sign") }

    /** Legacy entries saved before this feature existed - read-only, not part of the signed chain. */
    var entries by mutableStateOf<List<JournalEntry>?>(null)
        private set

    /** Every tamper-evident record, in append order (oldest first) - the order the chain is
     *  actually defined over. Includes tombstones and timestamp-attachment follow-ups. */
    var chainEntries by mutableStateOf<List<ChainRecord>?>(null)
        private set

    /** Null while there's nothing to verify yet; otherwise the result of the last check. */
    var chainStatus by mutableStateOf<ChainResult?>(null)
        private set
    var draft by mutableStateOf("")
        private set
    var whereText by mutableStateOf("")
        private set
    var whoText by mutableStateOf("")
        private set
    var withLocation by mutableStateOf(false)
        private set
    var saving by mutableStateOf(false)
        private set

    /** A written note has no required field: any one of them is enough to save. */
    val canSave: Boolean
        get() = !saving && (draft.isNotBlank() || whereText.isNotBlank() || whoText.isNotBlank())

    fun load() {
        viewModelScope.launch {
            // A fresh install starts with an empty journal - no sample entries.
            entries = withContext(Dispatchers.IO) { store.all() }
            reloadChain()
            startTimestampRetryLoop()
        }
    }

    /** Re-reads the chain log and re-verifies it - called after load, every save, and every
     *  delete, so the UI never shows a stale verification state. */
    private suspend fun reloadChain() {
        val chain = withContext(Dispatchers.IO) { chainStore.allInAppendOrder() }
        chainEntries = chain
        chainStatus = if (chain.isEmpty()) null else {
            withContext(Dispatchers.IO) { ChainVerifier.verify(chain, signingKeyPair.public) }
        }
    }

    private fun storeContent(bytes: ByteArray, label: String?): ContentFile =
        ContentFile(media.put(bytes), sha256Hex(bytes), label)

    private fun nowIsoTimes(): Pair<String, String> {
        val now = OffsetDateTime.now()
        return now.toString() to now.withOffsetSameInstant(ZoneOffset.UTC).toString()
    }

    /**
     * Appends one new signed, hashed record to the chain. Must run on Dispatchers.IO (file I/O).
     * Everything here - hash, signature, append - happens before this returns; the timestamp is
     * filled in later, by a separate follow-up record (see [retryPendingTimestamps]), never by
     * rewriting this one.
     */
    private fun appendRecord(
        type: EntryType,
        source: EntrySource,
        files: List<ContentFile>,
        metadata: Map<String, String>,
        refersTo: String? = null,
        timestamp: TimestampRecord? = null,
    ): ChainRecord {
        val (deviceIso, utcIso) = nowIsoTimes()
        val id = UUID.randomUUID().toString()
        val prevHash = chainStore.lastRecordHash()
        val appVersion = BuildConfig.VERSION_NAME
        val hash = sha256Hex(canonicalBytes(id, type, source, deviceIso, utcIso, appVersion, prevHash, files, metadata, refersTo))
        val signature = Base64.getEncoder().encodeToString(RecordSigner.sign(signingKeyPair.private, hash.toByteArray(Charsets.UTF_8)))
        val record = ChainRecord(id, type, source, deviceIso, utcIso, appVersion, prevHash, files, metadata, hash, signature, timestamp, refersTo)
        chainStore.append(record)
        return record
    }

    private var timestampLoopStarted = false

    /** Retries every ~15s while this ViewModel is alive - "retry silently while the app is
     *  unlocked." Never backdates: the confirmed time is always the TSA's own genTime, verbatim. */
    fun startTimestampRetryLoop() {
        if (timestampLoopStarted) return
        timestampLoopStarted = true
        viewModelScope.launch(Dispatchers.IO) {
            while (true) {
                runCatching { retryPendingTimestampsBlocking() }
                withContext(Dispatchers.Main) { reloadChain() }
                delay(15_000)
            }
        }
    }

    /** A record with no [TimestampRecord] of its own gets one via a separate follow-up record
     *  referencing it - records are never rewritten once appended. */
    private fun retryPendingTimestampsBlocking() {
        val all = chainStore.allInAppendOrder()
        val alreadyAttached = all.mapNotNull { it.refersTo }.toSet()
        val pending = all.filter { it.refersTo == null && it.id !in alreadyAttached }
        for (target in pending) {
            // RFC 3161 wants the raw 32-byte SHA-256 digest; recordHash is its hex string.
            // (Sending the hex text's bytes made the TSA reject every request with HTTP 400.)
            val hashBytes = hexToBytes(target.recordHash)
            val request = TimestampClient.buildRequest(hashBytes)
            val response = runCatching { TimestampClient.send(TsaConfig.url, request) }.getOrNull() ?: continue
            val confirmed = TimestampClient.parseAndVerify(request, response, hashBytes) ?: continue
            appendRecord(target.type, target.source, emptyList(), mapOf("kind" to "timestamp"), refersTo = target.id, timestamp = confirmed)
        }
    }

    /** The timestamp-attachment record for [id], if one has arrived yet - null means still
     *  "Waiting for time confirmation…", offline or not yet retried. */
    fun timestampFor(id: String): TimestampRecord? =
        chainEntries?.firstOrNull { it.refersTo == id && it.metadata["kind"] == "timestamp" }?.timestamp

    fun isDeleted(id: String): Boolean =
        chainEntries?.any { it.refersTo == id && it.metadata["kind"] == "deleted" } == true

    /** Real entries only - never the tombstones/timestamp-attachments themselves - newest first. */
    fun visibleChainEntries(): List<ChainRecord> = chainEntries.orEmpty().filter { it.refersTo == null }.asReversed()

    /** Removes the content, keeps a signed, chained "deleted" record. Warn first in the UI. */
    fun deleteChainEntry(id: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val target = chainStore.allInAppendOrder().firstOrNull { it.id == id }
                target?.files?.forEach { media.delete(it.vaultRef) }
                appendRecord(target?.type ?: EntryType.NOTE, target?.source ?: EntrySource.CAPTURED, emptyList(), mapOf("kind" to "deleted"), refersTo = id)
            }
            reloadChain()
            onDone()
        }
    }

    /** Decrypted content bytes for display (e.g. the note text, or a photo to render). */
    fun readContent(ref: String): ByteArray? = media.get(ref)

    // --- Verified export: a separate, heavier flow from "Share journal" above. Encrypted
    // package with originals, a PDF timeline, the manifest, signatures, the public key, every
    // timestamp token, and deletion records - verifiable on another machine. ---
    var exportPreparing by mutableStateOf(false)
        private set
    var exportPassphrase by mutableStateOf<String?>(null)
        private set
    var exportChainFailure by mutableStateOf<ChainResult.Failed?>(null)
        private set

    fun startExport() {
        exportPreparing = false
        exportPassphrase = null
        exportChainFailure = null
    }

    /** Verifies the chain first and refuses to export a broken one; otherwise builds the
     *  package, generates a one-time passphrase, and hands back a shareable URI. */
    fun buildExport(onReady: (Uri, String) -> Unit) {
        if (exportPreparing) return
        exportPreparing = true
        exportChainFailure = null
        viewModelScope.launch {
            val chain = withContext(Dispatchers.IO) { chainStore.allInAppendOrder() }
            val result = withContext(Dispatchers.IO) { ChainVerifier.verify(chain, signingKeyPair.public) }
            if (result is ChainResult.Failed) {
                exportChainFailure = result
                exportPreparing = false
                return@launch
            }
            val passphrase = ExportBuilder.generatePassphrase()
            val uri = withContext(Dispatchers.IO) {
                val zip = ExportBuilder.buildZip(chain, media::get, signingKeyPair.public)
                val encrypted = ExportBuilder.encrypt(zip, passphrase)
                SharedFiles.writeBytes(app, "notes_${java.time.LocalDate.now()}.dat", encrypted)
            }
            exportPassphrase = passphrase
            exportPreparing = false
            onReady(uri, passphrase)
        }
    }

    fun startNewEntry() {
        draft = ""
        whereText = ""
        whoText = ""
        withLocation = false
        saving = false
    }

    fun onDraftChange(text: String) { draft = text }
    fun onWhereChange(text: String) { whereText = text }
    fun onWhoChange(text: String) { whoText = text }

    var importSender by mutableStateOf("")
        private set
    /** Screenshots picked for the entry being written, already encrypted in the vault. */
    var importShots by mutableStateOf<List<MediaRef>>(emptyList())
        private set
    var importError by mutableStateOf(false)
        private set

    val canSaveImport: Boolean get() = !saving && importShots.isNotEmpty()

    fun startNewImport() {
        val leftovers = importShots
        importShots = emptyList()
        if (leftovers.isNotEmpty()) viewModelScope.launch(Dispatchers.IO) { leftovers.forEach { media.delete(it.file) } }
        importSender = ""
        importError = false
        saving = false
    }

    fun onImportSenderChange(text: String) { importSender = text }

    /** Screenshots from the photo picker. The originals stay where they are; Veila keeps
     *  encrypted copies of the exact bytes (not re-encoded), so the hash is of the original. */
    fun addImportShots(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val added = withContext(Dispatchers.IO) {
                uris.mapNotNull { uri ->
                    runCatching { app.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
                        ?.takeIf { it.isNotEmpty() }
                        ?.let { MediaRef(media.put(it), MediaKind.IMAGE, simulated = false) }
                }
            }
            importError = added.size < uris.size
            importShots = importShots + added
        }
    }

    fun removeImportShot(ref: MediaRef) {
        importShots = importShots - ref
        viewModelScope.launch(Dispatchers.IO) { media.delete(ref.file) }
    }

    fun saveImport(regionName: String?, onSaved: () -> Unit) {
        if (!canSaveImport) return
        saving = true
        val shots = importShots
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val files = shots.mapIndexed { i, ref ->
                    ContentFile(ref.file, sha256Hex(media.get(ref.file) ?: ByteArray(0)), "Screenshot ${i + 1}")
                }
                val metadata = buildMap {
                    regionName?.let { put("region", it) }
                    importSender.trim().takeIf { it.isNotBlank() }?.let { put("sender", it) }
                }
                appendRecord(EntryType.IMPORT, EntrySource.IMPORTED, files, metadata)
            }
            importShots = emptyList() // saved now, so not a draft to discard
            startNewImport()
            reloadChain()
            onSaved()
        }
    }

    fun hasLocationPermission(): Boolean = LocationHelper.hasPermission(app)

    fun toggleLocation(on: Boolean) { withLocation = on && hasLocationPermission() }

    /** Saves the written note. Location is best effort: if it fails or times out, it saves without it. */
    fun save(regionName: String?, onSaved: () -> Unit) {
        if (!canSave) return
        saving = true
        viewModelScope.launch {
            val loc = if (withLocation) LocationHelper.current(app) else null
            withContext(Dispatchers.IO) {
                val text = draft.trim()
                val files = buildList { if (text.isNotBlank()) add(storeContent(text.toByteArray(Charsets.UTF_8), "text")) }
                val metadata = buildMap {
                    regionName?.let { put("region", it) }
                    whereText.trim().takeIf { it.isNotBlank() }?.let { put("where", it) }
                    whoText.trim().takeIf { it.isNotBlank() }?.let { put("who", it) }
                    loc?.let { put("lat", it.lat.toString()); put("lon", it.lon.toString()) }
                }
                appendRecord(EntryType.NOTE, EntrySource.CAPTURED, files, metadata)
            }
            startNewEntry()
            reloadChain()
            onSaved()
        }
    }

    var photoMedia by mutableStateOf<List<MediaRef>>(emptyList())
        private set

    val overviewPhoto: MediaRef? get() = photoMedia.firstOrNull { it.label == LABEL_OVERVIEW }
    val closeupPhoto: MediaRef? get() = photoMedia.firstOrNull { it.label == LABEL_CLOSEUP }
    val canSavePhoto: Boolean get() = !saving && photoMedia.isNotEmpty()

    fun startNewPhoto() {
        discardDraftPhotos()
        saving = false
    }

    /** Photos added but never saved are shredded, so an abandoned draft leaves nothing behind. */
    private fun discardDraftPhotos() {
        val leftovers = photoMedia
        photoMedia = emptyList()
        if (leftovers.isNotEmpty()) viewModelScope.launch(Dispatchers.IO) { leftovers.forEach { media.delete(it.file) } }
    }

    var photoError by mutableStateOf(false)
        private set

    /** A temporary file the camera app writes into. Read, encrypted and deleted right after. */
    fun newCameraTarget(): Uri = CaptureFiles.newPhotoUri(app)

    /** Camera result: [uri] is our own temp file, deleted once its bytes are in the vault. */
    fun addCameraPhoto(label: String, uri: Uri) = addPhotoFrom(label, uri, deleteAfter = true)

    /** Gallery result: the original stays where it is; Veila keeps an encrypted copy. */
    fun addGalleryPhoto(label: String, uri: Uri) = addPhotoFrom(label, uri, deleteAfter = false)

    private fun addPhotoFrom(label: String, uri: Uri, deleteAfter: Boolean) {
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                val bytes = runCatching { app.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
                if (deleteAfter) CaptureFiles.delete(app, uri)
                bytes?.takeIf { it.isNotEmpty() }?.let { media.put(it) }
            }
            if (file == null) { photoError = true; return@launch }
            photoError = false
            // One photo per kind: a new one replaces the old.
            photoMedia.firstOrNull { it.label == label }?.let { removePhoto(it) }
            photoMedia = photoMedia + MediaRef(file, MediaKind.IMAGE, label = label, simulated = false)
        }
    }

    fun removePhoto(ref: MediaRef) {
        photoMedia = photoMedia - ref
        viewModelScope.launch(Dispatchers.IO) { media.delete(ref.file) }
    }

    fun savePhoto(regionName: String?, onSaved: () -> Unit) {
        if (!canSavePhoto) return
        saving = true
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val files = photoMedia.map { ref -> ContentFile(ref.file, sha256Hex(media.get(ref.file) ?: ByteArray(0)), ref.label) }
                val metadata = buildMap { regionName?.let { put("region", it) } }
                appendRecord(EntryType.PHOTO, EntrySource.CAPTURED, files, metadata)
            }
            photoMedia = emptyList() // saved now, so not a draft to discard
            startNewPhoto()
            reloadChain()
            onSaved()
        }
    }

    var audioRecording by mutableStateOf(false)
        private set
    var audioDurationMs by mutableStateOf(0L)
        private set
    var audioError by mutableStateOf(false)
        private set
    /** Current input loudness while recording, 0..1. */
    var audioLevel by mutableStateOf(0f)
        private set

    private val recorder = AudioRecorder(app)

    /** Set when the stop button finished a recording; cleared when it's saved or discarded. */
    var audioHasRecording by mutableStateOf(false)
        private set

    val canSaveAudio: Boolean get() = !saving && !audioRecording && audioHasRecording

    fun startNewAudio() {
        recorder.discard()
        audioHasRecording = false
        audioRecording = false
        audioDurationMs = 0L
        audioError = false
        saving = false
    }

    fun hasMicPermission(): Boolean = AudioRecorder.hasPermission(app)

    /** Never starts on its own - only a deliberate tap on "Start recording" calls this. */
    fun startAudioRecording() {
        if (audioRecording) return
        audioDurationMs = 0L
        audioHasRecording = false
        if (!recorder.start()) { audioError = true; return }
        audioError = false
        audioRecording = true
        viewModelScope.launch {
            val start = System.currentTimeMillis()
            while (audioRecording) {
                delay(100)
                audioDurationMs = System.currentTimeMillis() - start
                audioLevel = recorder.level()
            }
            audioLevel = 0f
        }
    }

    fun stopAudioRecording() {
        if (!audioRecording) return
        audioRecording = false
        if (recorder.stop()) audioHasRecording = true else audioError = true
    }

    fun saveAudio(regionName: String?, onSaved: () -> Unit) {
        if (!canSaveAudio) return
        saving = true
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                val bytes = recorder.takeBytes() ?: return@withContext false
                val file = storeContent(bytes, "audio")
                val metadata = buildMap {
                    regionName?.let { put("region", it) }
                    put("durationMs", audioDurationMs.toString())
                    put("mime", AudioRecorder.MIME)
                }
                appendRecord(EntryType.AUDIO, EntrySource.CAPTURED, listOf(file), metadata)
                true
            }
            if (!saved) { saving = false; audioHasRecording = false; audioError = true; return@launch }
            startNewAudio()
            reloadChain()
            onSaved()
        }
    }

    override fun onCleared() {
        recorder.discard()
        super.onCleared()
    }

    var examWhen by mutableStateOf("")
        private set
    var examWhere by mutableStateOf("")
        private set
    var examInjuries by mutableStateOf("")
        private set

    val canSaveMedical: Boolean get() = !saving && (examWhen.isNotBlank() || examWhere.isNotBlank() || examInjuries.isNotBlank())

    fun startNewMedical() {
        examWhen = ""
        examWhere = ""
        examInjuries = ""
        saving = false
    }

    fun onExamWhenChange(text: String) { examWhen = text }
    fun onExamWhereChange(text: String) { examWhere = text }
    fun onExamInjuriesChange(text: String) { examInjuries = text }

    fun saveMedical(regionName: String?, onSaved: () -> Unit) {
        if (!canSaveMedical) return
        saving = true
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val text = "When: ${examWhen.trim()}\nWhere: ${examWhere.trim()}\nInjuries: ${examInjuries.trim()}".toByteArray(Charsets.UTF_8)
                val file = storeContent(text, "exam")
                val metadata = buildMap {
                    regionName?.let { put("region", it) }
                    examWhen.trim().takeIf { it.isNotBlank() }?.let { put("examWhen", it) }
                    examWhere.trim().takeIf { it.isNotBlank() }?.let { put("examPlace", it) }
                    examInjuries.trim().takeIf { it.isNotBlank() }?.let { put("injuries", it) }
                }
                appendRecord(EntryType.MEDICAL, EntrySource.CAPTURED, listOf(file), metadata)
            }
            startNewMedical()
            reloadChain()
            onSaved()
        }
    }

    companion object {
        const val LABEL_OVERVIEW = "Overview"
        const val LABEL_CLOSEUP = "Close-up"
    }
    // --- Journal PDF: Download (Save as) or Send (share sheet). Explicit, never automatic. ---
    var pdfState by mutableStateOf<PdfExportState>(PdfExportState.Closed)
        private set
    private var pdfJob: Job? = null

    /** Opens the period dialog: from the first entry to today, with the entry count. */
    fun openPdfDialog(target: PdfTarget) {
        if (pdfState !is PdfExportState.Closed) return
        viewModelScope.launch {
            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            val (from, count) = withContext(Dispatchers.IO) {
                val chain = chainStore.allInAppendOrder()
                val legacy = store.all()
                val first = earliestEntryDate(chain, legacy, zone) ?: today
                first to buildPdfEntries(chain, legacy, first, today, zone) { null }.size
            }
            pdfState = PdfExportState.Choosing(target, minOf(from, today), today, count)
        }
    }

    fun setPdfRange(from: LocalDate, to: LocalDate) {
        val c = pdfState as? PdfExportState.Choosing ?: return
        val (f, t) = if (from <= to) from to to else to to from
        pdfState = c.copy(from = f, to = t)
        viewModelScope.launch {
            val count = withContext(Dispatchers.IO) {
                buildPdfEntries(chainStore.allInAppendOrder(), store.all(), f, t, ZoneId.systemDefault()) { null }.size
            }
            (pdfState as? PdfExportState.Choosing)?.takeIf { it.from == f && it.to == t }?.let { pdfState = it.copy(count = count) }
        }
    }

    /** Builds the PDF into the temporary shared folder; progress is shown while it runs. */
    fun createPdf() {
        val c = pdfState as? PdfExportState.Choosing ?: return
        if (c.count == 0) return
        pdfState = PdfExportState.Creating(c.target, 0, c.count, false)
        val name = "journal_${c.from}_to_${c.to}.pdf"
        val file = SharedFiles.newFile(app, name)
        pdfJob = viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val job = coroutineContext[Job]
                    val zone = ZoneId.systemDefault()
                    val chain = chainStore.allInAppendOrder()
                    val entries = buildPdfEntries(chain, store.all(), c.from, c.to, zone, media::get)
                    val chainText = when {
                        chain.isEmpty() -> PdfText.CHAIN_NONE
                        ChainVerifier.verify(chain, signingKeyPair.public) is ChainResult.Failed -> PdfText.CHAIN_FAILED
                        else -> PdfText.CHAIN_OK
                    }
                    val head = PdfHeader(
                        exportedAt = PDF_DATE_TIME.format(ZonedDateTime.now(zone)) + " " + ZonedDateTime.now(zone).zone.getDisplayName(TextStyle.SHORT, Locale.UK),
                        period = "${PDF_DATE.format(c.from)} – ${PDF_DATE.format(c.to)}",
                        entryCount = entries.size,
                        chainStatus = chainText,
                    )
                    val regular = ResourcesCompat.getFont(app, R.font.liberation_serif_regular) ?: Typeface.SERIF
                    val bold = ResourcesCompat.getFont(app, R.font.liberation_serif_bold) ?: Typeface.create(Typeface.SERIF, Typeface.BOLD)
                    file.outputStream().use { out ->
                        JournalPdfBuilder(regular, bold).write(
                            entries, head, out,
                            progress = { done, total, pages -> pdfState = PdfExportState.Creating(c.target, done, total, pages) },
                            checkCancelled = { job?.ensureActive() },
                        )
                    }
                }
                pdfState = PdfExportState.Ready(c.target, SharedFiles.uriFor(app, file), file, name)
            } catch (e: CancellationException) {
                file.delete()
                throw e
            } catch (e: Exception) {
                file.delete()
                pdfState = PdfExportState.Failed
            }
        }
    }

    /** Cancel button, leaving the page, or locking: stops the build and removes the partial file. */
    fun cancelPdf() {
        pdfJob?.cancel()
        pdfJob = null
        if (pdfState !is PdfExportState.Ready) pdfState = PdfExportState.Closed
    }

    /** Ready -> the Save-as picker or share sheet has been opened; nothing more to show. */
    fun pdfHandedOff() {
        val r = pdfState as? PdfExportState.Ready ?: return
        pdfState = if (r.target == PdfTarget.DOWNLOAD) PdfExportState.Saving(r.file) else PdfExportState.Closed
    }

    /** Result of the Save-as picker: copies the PDF there (null = the user cancelled). */
    fun saveTo(uri: Uri?, onDone: (Boolean?) -> Unit) {
        val file = (pdfState as? PdfExportState.Saving)?.file ?: return
        pdfState = PdfExportState.Closed
        viewModelScope.launch {
            val ok = if (uri == null) null else withContext(Dispatchers.IO) {
                runCatching {
                    app.contentResolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } } != null
                }.getOrDefault(false)
            }
            withContext(Dispatchers.IO) { file.delete() }
            onDone(ok)
        }
    }

    fun closePdfDialog() {
        if (pdfState is PdfExportState.Choosing || pdfState is PdfExportState.Failed) pdfState = PdfExportState.Closed
    }
}

enum class PdfTarget { DOWNLOAD, SEND }

sealed class PdfExportState {
    data object Closed : PdfExportState()
    data class Choosing(val target: PdfTarget, val from: LocalDate, val to: LocalDate, val count: Int) : PdfExportState()
    data class Creating(val target: PdfTarget, val done: Int, val total: Int, val writingPages: Boolean) : PdfExportState()
    data class Ready(val target: PdfTarget, val uri: Uri, val file: File, val suggestedName: String) : PdfExportState()
    data class Saving(val file: File) : PdfExportState()
    data object Failed : PdfExportState()
}

/** Share sheet for the finished PDF (email, messenger, cloud...). */
fun pdfShareIntent(uri: Uri): Intent {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri("", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return Intent.createChooser(send, null).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
}

private fun hexToBytes(hex: String): ByteArray =
    ByteArray(hex.length / 2) { i -> hex.substring(2 * i, 2 * i + 2).toInt(16).toByte() }
