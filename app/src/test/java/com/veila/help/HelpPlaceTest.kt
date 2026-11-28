package com.veila.help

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
        val data = HelpData.parse(File("src/main/assets/help_locations_DE.json").readText())
        assertEquals("© OpenStreetMap contributors", data.attribution)
        assertTrue(Regex("""\d{4}-\d{2}-\d{2}""").matches(data.fetched))
        assertFalse(data.verified)
        assertTrue(data.places.isNotEmpty())
        assertTrue(data.places.all { it.name.isNotBlank() && it.id.startsWith("osm:") })
        assertTrue(data.places.all { it.lat in 47.9..48.4 && it.lon in 11.2..11.9 })
    }

    @Test fun everyRegionHasABundledLocationsFile() {
        listOf("DE", "NL", "IN", "KR", "US-IL").forEach { code ->
            val data = HelpData.parse(File("src/main/assets/help_locations_$code.json").readText())
            assertFalse(data.verified)
            assertTrue(code, Regex("""\d{4}-\d{2}-\d{2}""").matches(data.fetched))
        }
        // Shelters are phone contacts only, never places with addresses.
        assertFalse(HelpCategory.SHELTERS.showsPlaces)
    }
}
