package com.veila.region

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RegionSuggestionTest {
    @Test fun manualChoiceAlwaysWinsOverASuggestion() {
        assertEquals(Region.DE, resolveRegion(manual = Region.DE, suggested = Region.US_IL))
    }

    @Test fun suggestionOnlyAppliesWhenNothingIsChosenYet() {
        assertEquals(Region.US_IL, resolveRegion(manual = null, suggested = Region.US_IL))
        assertNull(resolveRegion(manual = null, suggested = null))
    }

    @Test fun nearestRegionPicksTheClosestAnchorCity() {
        assertEquals(Region.NL, nearestRegion(52.37, 4.90)) // Amsterdam
        assertEquals(Region.IN, nearestRegion(19.08, 72.88)) // Mumbai
        assertEquals(Region.KR, nearestRegion(37.57, 126.98)) // Seoul
        assertEquals(Region.US_IL, nearestRegion(41.88, -87.63)) // Chicago
        assertEquals(Region.DE, nearestRegion(48.14, 11.58)) // Munich
    }
}
