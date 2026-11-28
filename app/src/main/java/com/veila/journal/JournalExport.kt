package com.veila.journal

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Plain-text copy of the whole journal for sharing: every entry with its date and any saved
 * details and location, oldest first. Photos and recordings are not included, only noted.
 */
fun formatJournalExport(entries: List<JournalEntry>, exportedAt: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US).withZone(zone)
    val sb = StringBuilder()
    sb.appendLine("Journal export")
    sb.appendLine("Exported: ${fmt.format(Instant.ofEpochMilli(exportedAt))}")
    sb.appendLine("Entries: ${entries.size}")
    sb.appendLine("Entries were written in the app and cannot be edited or deleted there.")
    entries.sortedBy { it.createdAt }.forEachIndexed { i, e ->
        sb.appendLine()
        sb.appendLine("---- Entry ${i + 1} ----")
        sb.appendLine("Written: ${fmt.format(Instant.ofEpochMilli(e.createdAt))}")
        sb.appendLine("Type: ${e.type.name.lowercase().replaceFirstChar { it.uppercase() }}${if (e.imported) " (imported)" else ""}")
        e.happenedAt?.takeIf { it.isNotBlank() }?.let { sb.appendLine("When it happened: $it") }
        e.happenedWhere?.takeIf { it.isNotBlank() }?.let { sb.appendLine("Where: $it") }
        e.whoWasThere?.takeIf { it.isNotBlank() }?.let { sb.appendLine("Who was there: $it") }
        e.examPlace?.takeIf { it.isNotBlank() }?.let { sb.appendLine("Examination place: $it") }
        e.durationMs?.let { sb.appendLine("Recording length: ${it / 60_000}:${"%02d".format((it / 1000) % 60)}") }
        if (e.lat != null && e.lon != null) {
            val lat = "%.5f".format(Locale.US, e.lat)
            val lon = "%.5f".format(Locale.US, e.lon)
            sb.appendLine("Saved location: $lat, $lon (https://www.openstreetmap.org/?mlat=$lat&mlon=$lon)")
        }
        if (e.media.isNotEmpty()) sb.appendLine("Attachments kept in the app, not included: ${e.media.size}")
        if (e.text.isNotBlank()) {
            sb.appendLine()
            sb.appendLine(e.text.trim())
        }
    }
    return sb.toString()
}
