package com.clandestiny.emergency

import com.clandestiny.core.Coordinates
import org.junit.Assert.assertEquals
import org.junit.Test

class EmergencyMessageTest {
    @Test fun withoutLocationIsJustTheMessage() =
        assertEquals("Help", buildEmergencyMessage("Help", null, "At:"))

    @Test fun withLocationAddsMapLink() = assertEquals(
        "Help\nAt: https://www.openstreetmap.org/?mlat=48.13740&mlon=11.57550#map=17/48.13740/11.57550",
        buildEmergencyMessage("Help", Coordinates(48.1374, 11.5755), "At:"),
    )
}
