package com.veila.legal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Mirrors the real per-region JSON assets under app/src/main/assets/legal, verbatim. */
class LegalInfoTest {
    private val de = """
        {"whatToRecord":"","admissibility":"","steps":[],
         "caveats":"Recording private speech without permission can be a crime.",
         "sourceUrl":"https://www.gesetze-im-internet.de/stgb/__201.html","checkedOn":null}
    """.trimIndent()

    private val nl = """
        {"whatToRecord":"","admissibility":"","steps":[],
         "caveats":"Recording a conversation you take part in is not a crime; do not record others' conversations.",
         "sourceUrl":"https://lawandmore.nl/undercover-opnames-en-heimelijk-filmen-als-bewijs-toegestaan-of-niet/","checkedOn":null}
    """.trimIndent()

    private val empty = """
        {"whatToRecord":"","admissibility":"","steps":[],"caveats":"","sourceUrl":null,"checkedOn":null}
    """.trimIndent()

    @Test fun everyRegionIsCheckedOnNull() {
        listOf(de, nl, empty).forEach { assertNull(parseLegalInfo(it).checkedOn) }
    }

    @Test fun germanyAndNetherlandsHaveDraftCaveatsAndASource() {
        val germany = parseLegalInfo(de)
        assertTrue(germany.caveats.isNotBlank())
        assertEquals("https://www.gesetze-im-internet.de/stgb/__201.html", germany.sourceUrl)
        assertEquals(LegalStatus.NOT_YET_VERIFIED, legalStatus(germany))

        val netherlands = parseLegalInfo(nl)
        assertTrue(netherlands.caveats.isNotBlank())
        assertEquals(LegalStatus.NOT_YET_VERIFIED, legalStatus(netherlands))
    }

    @Test fun regionsWithNothingDraftedWarnThatAudioMayBeIllegal() {
        val info = parseLegalInfo(empty)
        assertTrue(info.isEmpty)
        assertEquals(LegalStatus.NO_CONTENT_AUDIO_WARNING, legalStatus(info))
    }

    @Test fun missingFieldsDecodeToEmptyDefaultsNotCrashes() {
        val minimal = parseLegalInfo("{}")
        assertEquals("", minimal.caveats)
        assertNull(minimal.sourceUrl)
        assertNull(minimal.checkedOn)
        assertTrue(minimal.isEmpty)
    }
}
