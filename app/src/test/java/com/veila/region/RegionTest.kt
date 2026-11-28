package com.veila.region

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RegionTest {
    @Test fun exactlyFiveRegionsAreSupported() {
        assertEquals(setOf("DE", "NL", "IN", "KR", "US-IL"), Region.entries.map { it.code }.toSet())
    }

    @Test fun regionOfCodeRoundTripsEveryCode() {
        Region.entries.forEach { assertEquals(it, regionOfCode(it.code)) }
    }

    @Test fun noOtherRegionIsSelectable() {
        assertNull(regionOfCode(null))
        assertNull(regionOfCode("ES"))
        assertNull(regionOfCode("FR"))
        assertNull(regionOfCode("US"))
        assertNull(regionOfCode("us-il"))
    }
}
