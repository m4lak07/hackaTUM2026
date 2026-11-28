package com.veila.journal.pdf

import com.veila.journal.EntryType
import com.veila.journal.JournalEntry
import com.veila.journal.chain.ChainRecord
import com.veila.journal.chain.ContentFile
import com.veila.journal.chain.EntrySource
import com.veila.journal.chain.TimestampRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId

class PdfEntriesTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val hash = "0123456789abcdef".repeat(4)

    private fun record(
        id: String,
        time: String,
        type: EntryType = EntryType.NOTE,
        files: List<ContentFile> = emptyList(),
        metadata: Map<String, String> = emptyMap(),
        refersTo: String? = null,
        timestamp: TimestampRecord? = null,
    ) = ChainRecord(id, type, EntrySource.CAPTURED, time, time, "1", null, files, metadata, hash, "sig", timestamp, refersTo)

    private val content = mapOf("t1" to "Hello".toByteArray())
    private val read: (String) -> ByteArray? = { content[it] }

    private fun build(chain: List<ChainRecord>, legacy: List<JournalEntry> = emptyList(),
                      from: String = "2026-01-01", to: String = "2026-12-31") =
        buildPdfEntries(chain, legacy, LocalDate.parse(from), LocalDate.parse(to), zone, read)

    @Test fun dateRangeIsInclusiveInLocalTime() {
        val chain = listOf(
            record("a", "2026-11-01T00:30:00+01:00"),
            record("b", "2026-11-28T23:30:00+01:00"),
            record("c", "2026-11-29T00:10:00+01:00"),
            record("d", "2026-10-31T23:59:00+01:00"),
        )
        val out = build(chain, from = "2026-11-01", to = "2026-11-28")
        assertEquals(listOf("2026-11-01T00:30+01:00", "2026-11-28T23:30+01:00"), out.map { it.time.toString() })
    }

    @Test fun chainAndLegacyMergedOldestFirst() {
        val chain = listOf(record("a", "2026-11-10T12:00:00+01:00"))
        val legacyTime = OffsetDateTime.parse("2026-11-05T12:00:00+01:00").toInstant().toEpochMilli()
        val legacy = listOf(JournalEntry(createdAt = legacyTime, text = "old"))
        val out = build(chain, legacy)
        assertEquals(2, out.size)
        assertNull(out[0].proof) // legacy first, unsigned
        assertTrue(out[0].blocks.first() is PdfBlock.Note)
        assertTrue(out[1].proof!!.startsWith("Record a"))
    }

    @Test fun noteTextComesFromTheVault() {
        val out = build(listOf(record("a", "2026-11-10T12:00:00+01:00", files = listOf(ContentFile("t1", "x", "text")))))
        assertEquals(PdfBlock.Text("Hello"), out.single().blocks.single())
        assertEquals("Written note", out.single().title)
    }

    @Test fun deletedEntryBecomesNoteWithoutContent() {
        val chain = listOf(
            record("a", "2026-11-10T12:00:00+01:00", files = listOf(ContentFile("t1", "x", "text")), metadata = mapOf("where" to "Home")),
            record("del", "2026-11-12T09:00:00+01:00", metadata = mapOf("kind" to "deleted"), refersTo = "a"),
        )
        val e = build(chain).single()
        assertEquals(PdfBlock.Note("Entry deleted on 12 Nov 2026 – content removed."), e.blocks.single())
        assertTrue(e.details.isEmpty())
    }

    @Test fun audioIsANoteWithItsLength() {
        val out = build(listOf(record("a", "2026-11-10T12:00:00+01:00", type = EntryType.AUDIO, metadata = mapOf("durationMs" to "47000"))))
        assertEquals(PdfBlock.Note("Audio recording, 0:47 – not included in this PDF."), out.single().blocks.single())
    }

    @Test fun confirmedTimeAndProofLine() {
        val ts = TimestampRecord("tok", emptyList(), "2026-11-10T11:00:05Z", true)
        val chain = listOf(
            record("abcdef123456", "2026-11-10T12:00:00+01:00"),
            record("t", "2026-11-10T12:00:10+01:00", metadata = mapOf("kind" to "timestamp"), refersTo = "abcdef123456", timestamp = ts),
        )
        val e = build(chain).single()
        assertTrue(e.timeConfirmed)
        assertEquals("Record abcdef12 · SHA-256 01234567…89abcdef", e.proof)
    }

    @Test fun medicalInjuriesAndImportSenderAreDetails() {
        val chain = listOf(
            record("m", "2026-11-10T12:00:00+01:00", type = EntryType.MEDICAL,
                metadata = mapOf("examWhen" to "Monday", "examPlace" to "Klinikum", "injuries" to "Bruise")),
            record("i", "2026-11-11T12:00:00+01:00", type = EntryType.IMPORT,
                files = listOf(ContentFile("s1", "x", "Screenshot 1")), metadata = mapOf("sender" to "Unknown")),
        )
        val (med, imp) = build(chain)
        assertEquals(listOf("Examination: Monday, Klinikum", "Injuries: Bruise"), med.details)
        assertEquals(listOf("Sender: Unknown"), imp.details)
        assertEquals("Screenshot 1", (imp.blocks.single() as PdfBlock.Image).label)
    }

    @Test fun fitImageScalesOnlyDown() {
        assertEquals(200f to 100f, fitImage(200, 100, 483f, 700f))
        assertEquals(483f to 241.5f, fitImage(966, 483, 483f, 700f))
        assertEquals(350f to 700f, fitImage(400, 800, 483f, 700f))
    }
}
