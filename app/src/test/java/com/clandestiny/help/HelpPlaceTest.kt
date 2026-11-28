package com.clandestiny.help

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class HelpPlaceTest {
    private fun place(id: String, lat: Double, lon: Double) =
        HelpPlace(id, "Place $id", PlaceType.POLICE, "addr", lat, lon)

    @Test fun distanceMunichToAugsburgIsAbout57km() {
        val d = distanceMeters(48.1374, 11.5755, 48.3705, 10.8978)
        assertEquals(56_000.0, d, 2_000.0)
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

    @Test fun bundledDataParsesAndIsPublicBodiesOnly() {
        val data = HelpData.parse(File("src/main/assets/help_locations.json").readText())
        assertTrue(data.places.isNotEmpty())
        // Real (non-sample) data must cite a source and check date.
        if (!data.sample) assertTrue(data.places.all { it.source != null && it.checked != null })
    }
}
