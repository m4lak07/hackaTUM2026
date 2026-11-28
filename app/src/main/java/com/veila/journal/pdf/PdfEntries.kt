package com.veila.journal.pdf

import com.veila.journal.EntryType
import com.veila.journal.JournalEntry
import com.veila.journal.chain.ChainRecord
import com.veila.journal.chain.EntrySource
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One block of an entry's content, in reading order. */
sealed class PdfBlock {
    data class Text(val text: String) : PdfBlock()
    /** A picture from the vault; [load] decrypts it only when it is laid out or drawn. */
    class Image(val label: String?, val load: () -> ByteArray?) : PdfBlock()
    /** A short remark in place of content (audio not included, entry deleted, legacy entry). */
    data class Note(val text: String) : PdfBlock()
}

/** One journal entry as it appears in the PDF. */
data class PdfEntry(
    val time: OffsetDateTime,
    val timeConfirmed: Boolean,
    val title: String,
    val details: List<String>,
    val blocks: List<PdfBlock>,
    /** Record id and hash fingerprint; null for legacy entries, which are not signed. */
    val proof: String?,
)

/** English texts used inside the PDF. Kept in one place so they are easy to change. */
object PdfText {
    const val HEADER_TITLE = "Veila – Journal export"
    const val TIME_CONFIRMED = " (time confirmed)"
    const val AUDIO_NOT_INCLUDED = "Audio recording, %s – not included in this PDF."
    const val DELETED = "Entry deleted on %s – content removed."
    const val LEGACY = "Legacy – saved before signing existed; not part of the signed chain."
    const val FIRST_PAGE_NOTE = "This PDF is a readable copy of the journal kept in the Veila app. " +
        "Entries cannot be edited in the app. For independent verification use the app's \"Verified export\" " +
        "package; each entry's record ID and fingerprint match that package."
    const val CHAIN_OK = "Signed chain verified: intact"
    const val CHAIN_FAILED = "Signed chain check FAILED – contents may have been altered"
    const val CHAIN_NONE = "No signed entries"

    fun title(type: EntryType, imported: Boolean): String = when (type) {
        EntryType.NOTE -> "Written note"
        EntryType.IMPORT -> "Messages (imported)"
        EntryType.PHOTO -> if (imported) "Photo (imported)" else "Photo"
        EntryType.AUDIO -> "Audio recording"
        EntryType.MEDICAL -> "Medical examination"
    }
}

val PDF_DATE_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.UK)
val PDF_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.UK)

/**
 * Collects the entries for the PDF: signed chain records and legacy entries, merged and sorted
 * oldest first, keeping only those whose local date (in [zone]) lies within [from]..[to].
 * [read] decrypts a vault file by reference.
 */
fun buildPdfEntries(
    chain: List<ChainRecord>,
    legacy: List<JournalEntry>,
    from: LocalDate,
    to: LocalDate,
    zone: ZoneId,
    read: (String) -> ByteArray?,
): List<PdfEntry> {
    val deletedAt = chain.filter { it.metadata["kind"] == "deleted" && it.refersTo != null }
        .associate { it.refersTo!! to parseTime(it.deviceTimeIso) }
    val confirmed = chain.filter { it.metadata["kind"] == "timestamp" && it.timestamp != null }
        .mapNotNull { it.refersTo }.toSet()

    val fromChain = chain.filter { it.refersTo == null }.mapNotNull { r ->
        val time = parseTime(r.deviceTimeIso) ?: return@mapNotNull null
        chainEntry(r, time, r.id in confirmed, deletedAt[r.id], read)
    }
    val fromLegacy = legacy.map { e ->
        legacyEntry(e, Instant.ofEpochMilli(e.createdAt).atZone(zone).toOffsetDateTime(), read)
    }
    return (fromChain + fromLegacy)
        .filter { it.time.atZoneSameInstant(zone).toLocalDate() in from..to }
        .sortedBy { it.time.toInstant() }
}

/** Earliest entry date (local), used as the default "From" of the export dialog. */
fun earliestEntryDate(chain: List<ChainRecord>, legacy: List<JournalEntry>, zone: ZoneId): LocalDate? {
    val times = chain.filter { it.refersTo == null }.mapNotNull { parseTime(it.deviceTimeIso)?.toInstant() } +
        legacy.map { Instant.ofEpochMilli(it.createdAt) }
    return times.minOrNull()?.atZone(zone)?.toLocalDate()
}

fun proofLine(id: String, recordHash: String): String =
    "Record ${id.take(8)} · SHA-256 ${recordHash.take(8)}…${recordHash.takeLast(8)}"

fun formatDuration(ms: Long): String {
    val s = ms / 1000
    return String.format(Locale.US, "%d:%02d", s / 60, s % 60)
}

private fun parseTime(iso: String): OffsetDateTime? = runCatching { OffsetDateTime.parse(iso) }.getOrNull()

private fun chainEntry(
    r: ChainRecord,
    time: OffsetDateTime,
    timeConfirmed: Boolean,
    deletedAt: OffsetDateTime?,
    read: (String) -> ByteArray?,
): PdfEntry {
    val title = PdfText.title(r.type, r.source == EntrySource.IMPORTED)
    val proof = proofLine(r.id, r.recordHash)
    if (deletedAt != null) {
        return PdfEntry(time, timeConfirmed, title, emptyList(), listOf(PdfBlock.Note(PdfText.DELETED.format(PDF_DATE.format(deletedAt)))), proof)
    }
    val m = r.metadata
    // Older imports kept the sender as the screenshot's label; newer ones have a "sender" field.
    val oldSender = if (r.type == EntryType.IMPORT && m["sender"] == null) r.files.firstOrNull()?.label else null
    val details = buildList {
        m["where"]?.let { add("Where: $it") }
        m["who"]?.let { add("Who was there: $it") }
        (m["sender"] ?: oldSender)?.let { add("Sender: $it") }
        listOfNotNull(m["examWhen"], m["examPlace"]).takeIf { it.isNotEmpty() }?.let { add("Examination: " + it.joinToString(", ")) }
        m["injuries"]?.let { add("Injuries: $it") }
        location(m["lat"]?.toDoubleOrNull(), m["lon"]?.toDoubleOrNull())?.let { add(it) }
    }
    val blocks = buildList {
        when (r.type) {
            EntryType.NOTE -> r.files.firstOrNull { it.label == "text" }
                ?.let { read(it.vaultRef) }?.let { String(it, Charsets.UTF_8).trim() }
                ?.takeIf { it.isNotBlank() }?.let { add(PdfBlock.Text(it)) }
            EntryType.PHOTO -> r.files.forEach { f -> add(PdfBlock.Image(f.label) { read(f.vaultRef) }) }
            EntryType.IMPORT -> r.files.forEach { f ->
                add(PdfBlock.Image(f.label.takeIf { it != oldSender }) { read(f.vaultRef) })
            }
            EntryType.AUDIO -> add(PdfBlock.Note(PdfText.AUDIO_NOT_INCLUDED.format(formatDuration(m["durationMs"]?.toLongOrNull() ?: 0))))
            EntryType.MEDICAL -> Unit
        }
    }
    return PdfEntry(time, timeConfirmed, title, details, blocks, proof)
}

private fun legacyEntry(e: JournalEntry, time: OffsetDateTime, read: (String) -> ByteArray?): PdfEntry {
    val details = buildList {
        e.happenedAt?.takeIf { it.isNotBlank() }?.let { add("When it happened: $it") }
        e.happenedWhere?.takeIf { it.isNotBlank() }?.let { add("Where: $it") }
        e.whoWasThere?.takeIf { it.isNotBlank() }?.let { add("Who was there: $it") }
        e.examPlace?.takeIf { it.isNotBlank() }?.let { add("Examination: $it") }
        location(e.lat, e.lon)?.let { add(it) }
    }
    val blocks = buildList {
        add(PdfBlock.Note(PdfText.LEGACY))
        e.text.trim().takeIf { it.isNotBlank() }?.let { add(PdfBlock.Text(it)) }
        e.media.forEach { ref -> add(PdfBlock.Image(ref.label) { read(ref.file) }) }
        if (e.type == EntryType.AUDIO) add(PdfBlock.Note(PdfText.AUDIO_NOT_INCLUDED.format(formatDuration(e.durationMs ?: 0))))
    }
    return PdfEntry(time, false, PdfText.title(e.type, e.imported), details, blocks, null)
}

private fun location(lat: Double?, lon: Double?): String? =
    if (lat == null || lon == null) null
    else "Location: " + String.format(Locale.US, "%.5f, %.5f", lat, lon)

/**
 * Image size on the page: unchanged if it fits, otherwise scaled down (keeping its aspect ratio)
 * to the text width and, if still too tall, to [maxH]. Never scaled up.
 */
fun fitImage(w: Int, h: Int, maxW: Float, maxH: Float): Pair<Float, Float> {
    if (w <= 0 || h <= 0) return 0f to 0f
    val scale = minOf(1f, maxW / w, maxH / h)
    return w * scale to h * scale
}
