package com.veila.region

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RegionGuideTest {
    @Test fun switchingGermanyToCaliforniaChangesTheAudioCard() {
        val germanyAudio = RegionGuides.card(Region.GERMANY, CardTopic.AUDIO)!!
        val californiaAudio = RegionGuides.card(Region.US_CALIFORNIA, CardTopic.AUDIO)!!
        assertNotEquals(germanyAudio.status, californiaAudio.status)
        assertNotEquals(germanyAudio.text, californiaAudio.text)
    }

    @Test fun unchosenRegionHasNoCardAndIsTreatedAsRisky() {
        assertNull(RegionGuides.card(null, CardTopic.AUDIO))
        assertEquals(Risk.UNKNOWN, RegionGuides.audioRisk(null))
        assertTrue(RegionGuides.offerWrittenAlternative(null))
    }

    @Test fun everyCardHasALastCheckedDateAndIsNotLawyerReviewed() {
        RegionGuides.all.forEach { guide ->
            guide.cards.forEach { card ->
                assertTrue("${guide.name}/${card.topic} missing lastChecked", card.lastChecked.isNotBlank())
                assertFalse("${guide.name}/${card.topic} marked lawyer-reviewed", card.reviewedByLawyer)
            }
        }
    }

    @Test fun everyCardHasASourceOrASourceNote() {
        RegionGuides.all.forEach { guide ->
            guide.cards.forEach { card ->
                assertTrue(
                    "${guide.name}/${card.topic} has neither a source nor a sourceNote",
                    card.sources.isNotEmpty() || card.sourceNote != null,
                )
            }
        }
    }

    @Test fun floridaReusesCaliforniasPhotosAndMedicalAndHelp() {
        val ca = RegionGuides.of(Region.US_CALIFORNIA)!!
        val fl = RegionGuides.of(Region.US_FLORIDA)!!
        assertEquals(ca.card(CardTopic.PHOTOS), fl.card(CardTopic.PHOTOS))
        assertEquals(ca.card(CardTopic.MEDICAL), fl.card(CardTopic.MEDICAL))
        assertEquals(ca.help, fl.help)
    }

    @Test fun regionOrNullRoundTripsEveryRegionName() {
        Region.entries.forEach { assertEquals(it, regionOrNull(it.name)) }
        assertNull(regionOrNull(null))
        assertNull(regionOrNull("not-a-region"))
    }

    @Test fun sixRegionsAreSupported() {
        assertEquals(6, Region.entries.size)
        assertEquals(6, RegionGuides.all.size)
    }

    @Test fun franceAndGermanyAreBothRiskyButDifferentWordingNetherlandsIsLimited() {
        val germanyAudio = RegionGuides.card(Region.GERMANY, CardTopic.AUDIO)!!
        val franceAudio = RegionGuides.card(Region.FRANCE, CardTopic.AUDIO)!!
        val netherlandsAudio = RegionGuides.card(Region.NETHERLANDS, CardTopic.AUDIO)!!
        assertEquals(Risk.RISKY, germanyAudio.risk)
        assertEquals(Risk.RISKY, franceAudio.risk)
        assertNotEquals(germanyAudio.text, franceAudio.text)
        assertEquals(Risk.LIMITED, netherlandsAudio.risk)
    }
}
