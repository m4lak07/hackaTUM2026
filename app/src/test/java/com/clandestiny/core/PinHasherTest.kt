package com.clandestiny.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PinHasherTest {
    @Test fun matchesSamePinOnly() {
        val salt = PinHasher.newSalt()
        val hash = PinHasher.hash("2468", salt)
        assertTrue(PinHasher.matches("2468", salt, hash))
        assertFalse(PinHasher.matches("2469", salt, hash))
        assertFalse(PinHasher.matches("2468", PinHasher.newSalt(), hash))
    }
}
