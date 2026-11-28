package com.veila.legal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Checks the real per-place JSON assets under app/src/main/assets/legal. */
class LegalInfoTest {
    private val codes = listOf("DE", "NL", "IN", "KR", "US-IL")
    private fun load(code: String) = parseLegalInfo(File("src/main/assets/legal/$code.json").readText())

    @Test fun everyPlaceHasTheSameThreeSectionsInOrder() {
        codes.forEach { code ->
            val info = load(code)
            assertEquals(code, listOf(LegalTopic.AUDIO, LegalTopic.PHOTO, LegalTopic.MEDICAL), info.sections.map { it.topic })
            assertEquals(code, "28 Nov 2026", info.lastChecked)
            assertFalse(code, info.lawyerReviewed)
            assertEquals(LegalStatus.NOT_YET_VERIFIED, legalStatus(info))
            info.sections.forEach { s ->
                listOf(s.statusEn, s.statusDe, s.textEn, s.textDe).forEach { assertTrue("$code ${s.topic}", it.isNotBlank()) }
                assertTrue("$code ${s.topic}", s.sources.isNotEmpty() && s.sources.all { it.url.startsWith("https://") })
                // A section counts as verified only if at least one of its sources was confirmed.
                if (s.verified) assertTrue("$code ${s.topic}", s.sources.any { it.verified })
            }
        }
    }

    @Test fun newPlacesListTheirOwnNumbersWithoutSeparateMensLines() {
        listOf("IN", "KR", "US-IL").forEach { code ->
            val numbers = load(code).numbers
            assertTrue(code, !numbers.isNullOrEmpty())
            assertFalse(code, numbers!!.any { Regex("""\bmen\b""", RegexOption.IGNORE_CASE).containsMatchIn(it.labelEn) })
        }
        // Munich and Amsterdam keep using the place's standard numbers.
        assertNull(load("DE").numbers)
        assertNull(load("NL").numbers)
    }

    @Test fun placesWithNothingDraftedWarnThatAudioMayBeIllegal() {
        val info = parseLegalInfo("{}")
        assertTrue(info.isEmpty)
        assertEquals(LegalStatus.NO_CONTENT_AUDIO_WARNING, legalStatus(info))
        assertNull(info.lastChecked)
    }
}
