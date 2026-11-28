package com.clandestiny.help

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class HelpPlaceTest {
    private fun place(id: String, lat: Double, lon: Double) = HelpPlace(id, "Place $id", PlaceType.POLICE, lat, lon)

    @Test fun distanceMunichToAugsburgIsAbout57km() {
        assertEquals(56_000.0, distanceMeters(48.1374, 11.5755, 48.3705, 10.8978), 2_000.0)
    }

    @Test fun sortsNearestFirst() {
        val sorted = sortPlaces(listOf(place("far", 48.2, 11.6), place("near", 48.138, 11.576)), 48.1374, 11.5755)
        assertEquals(listOf("near", "far"), sorted.map { it.place.id })
    }

    @Test fun withoutLocationSortsByName() {
        val sorted = sortPlaces(listOf(place("b", 0.0, 0.0), place("a", 1.0, 1.0)), null, null)
        assertEquals(listOf("a", "b"), sorted.map { it.place.id })
        assertTrue(sorted.all { it.meters == null })
    }

    @Test fun bundledDataHasSourceDateAndRealPlacesInMunich() {
        val data = HelpData.parse(File("src/main/assets/help_locations.json").readText())
        assertEquals("© OpenStreetMap contributors", data.attribution)
        assertTrue(Regex("""\d{4}-\d{2}-\d{2}""").matches(data.fetched))
        assertFalse(data.verified)
        assertTrue(data.places.size > 50)
        assertTrue(data.places.all { it.name.isNotBlank() && it.id.startsWith("osm:") })
        assertTrue(data.places.all { it.lat in 48.0..48.3 && it.lon in 11.3..11.8 })
        assertTrue(PlaceType.entries.all { t -> data.places.any { it.type == t } })
    }

    @Test fun everyContactCitesASourceAndCheckDate() {
        val contacts = HelpData.parseContacts(File("src/main/assets/help_contacts.json").readText()).contacts
        assertTrue(contacts.isNotEmpty())
        contacts.forEach {
            assertTrue(it.id, it.source.startsWith("https://"))
            assertTrue(it.id, Regex("""\d{4}-\d{2}-\d{2}""").matches(it.checked))
            assertTrue(it.id, it.phone != null || it.url != null)
        }
        // Shelters are phone/web contacts only, never places with addresses.
        assertFalse(HelpCategory.SHELTERS.showsPlaces)
        assertTrue(contacts.any { HelpCategory.SHELTERS in it.categories })
    }
}
