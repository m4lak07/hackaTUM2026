package com.clandestiny.journal

import com.clandestiny.core.AesGcmCrypto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File
import javax.crypto.KeyGenerator

class JournalStoreTest {
    private val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    @Test fun storesEncryptedAndReadsBackNewestFirst() {
        val file = File.createTempFile("journal", ".dat").apply { delete(); deleteOnExit() }
        val store = JournalStore(file, AesGcmCrypto { key })
        store.add(JournalEntry(1_000, "first"))
        store.add(JournalEntry(2_000, "second secret", 48.1, 11.5))

        assertFalse(file.readText().contains("secret"))
        val all = store.all()
        assertEquals(listOf("second secret", "first"), all.map { it.text })
        assertEquals(48.1, all[0].lat!!, 0.0)
    }

    @Test fun skipsUnreadableLinesWithoutLosingOthers() {
        val file = File.createTempFile("journal", ".dat").apply { delete(); deleteOnExit() }
        val store = JournalStore(file, AesGcmCrypto { key })
        store.add(JournalEntry(1_000, "kept"))
        file.appendText("not-valid\n")
        assertEquals(listOf("kept"), store.all().map { it.text })
    }
}
