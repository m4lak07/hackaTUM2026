package com.veila.region

import org.junit.Assert.assertEquals
import org.junit.Test

/** Asserts the exact label/number list from CLAUDE1.md section 3, verbatim and in order. */
class RegionNumbersTest {
    private fun pairs(region: Region) = RegionNumbers.of(region).map { it.label to it.number }

    @Test fun germanyMunich() {
        assertEquals(
            listOf(
                "Police" to "110",
                "Ambulance" to "112",
                "Non-urgent doctor" to "116117",
                "Violence against women, 24h" to "116 016",
                "Munich Frauennotruf" to "089 / 76 37 37",
            ),
            pairs(Region.DE),
        )
    }

    @Test fun netherlandsAmsterdam() {
        assertEquals(
            listOf(
                "Police and ambulance emergency" to "112",
                "Police, non-urgent" to "0900-8844",
                "Sexual Assault Center, day and night" to "0800-0188",
            ),
            pairs(Region.NL),
        )
    }

    @Test fun indiaMumbai() {
        assertEquals(
            listOf(
                "Emergency, police and health" to "112",
                "Police" to "100",
                "Ambulance (Maharashtra)" to "108",
                "Women's helpline" to "181",
            ),
            pairs(Region.IN),
        )
    }

    @Test fun southKoreaSeoul() {
        assertEquals(
            listOf(
                "Police" to "112",
                "Ambulance" to "119",
                "Women's emergency line" to "1366",
            ),
            pairs(Region.KR),
        )
    }

    @Test fun usIllinoisChicago() {
        assertEquals(
            listOf(
                "Police and ambulance emergency" to "911",
                "Chicago Rape Crisis Hotline, 24h" to "888-293-2080",
                "Illinois Domestic Violence Hotline" to "877-863-6338",
            ),
            pairs(Region.US_IL),
        )
    }

    @Test fun munichFrauennotrufIsNotLabelled24h() {
        val entry = RegionNumbers.of(Region.DE).single { it.label == "Munich Frauennotruf" }
        assertEquals("Limited opening hours, not 24h", entry.note)
    }

    @Test fun netherlandsSexualAssaultCenterNotesUnreachableFromAbroad() {
        val entry = RegionNumbers.of(Region.NL).single { it.label == "Sexual Assault Center, day and night" }
        assertEquals("Not reachable from abroad", entry.note)
    }
}
