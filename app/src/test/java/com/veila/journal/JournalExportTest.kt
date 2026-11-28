package com.veila.journal

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class JournalExportTest {
    private val utc = ZoneId.of("UTC")

    @Test fun includesEveryEntryWithDateAndLocationOldestFirst() {
        val entries = listOf(
            JournalEntry(createdAt = 1_764_300_000_000, text = "Second entry", lat = 48.1374, lon = 11.5755),
            JournalEntry(createdAt = 1_764_200_000_000, text = "First entry", happenedWhere = "Kitchen"),
        )
        val out = formatJournalExport(entries, exportedAt = 1_764_400_000_000, zone = utc)
        assertTrue(out.contains("Entries: 2"))
        assertTrue(out.indexOf("First entry") < out.indexOf("Second entry"))
        assertTrue(out.contains("Written: 2025-11-26 23:33"))
        assertTrue(out.contains("Where: Kitchen"))
        assertTrue(out.contains("Saved location: 48.13740, 11.57550"))
    }

    @Test fun leavesOutMissingDetails() {
        val out = formatJournalExport(listOf(JournalEntry(createdAt = 0, text = "Only text")), 0, utc)
        assertFalse(out.contains("Saved location"))
        assertFalse(out.contains("Where:"))
        assertTrue(out.contains("Only text"))
    }
}
