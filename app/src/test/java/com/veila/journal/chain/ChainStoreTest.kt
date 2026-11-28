package com.veila.journal.chain

import com.veila.core.AesGcmCrypto
import com.veila.journal.EntryType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import javax.crypto.KeyGenerator

class ChainStoreTest {
    private val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    private fun record(id: String, prev: String?) = ChainRecord(
        id, EntryType.NOTE, EntrySource.CAPTURED, "2026-11-28T14:00:00+01:00", "2026-11-28T13:00:00Z",
        "0.1", prev, emptyList(), emptyMap(), "hash-$id", "sig-$id",
    )

    @Test fun appendsEncryptedAndReadsBackInAppendOrder() {
        val file = File.createTempFile("chain", ".dat").apply { delete(); deleteOnExit() }
        val store = ChainStore(file, AesGcmCrypto { key })
        store.append(record("e1", null))
        store.append(record("e2", "hash-e1"))

        assertFalse(file.readText().contains("e1"))
        assertEquals(listOf("e1", "e2"), store.allInAppendOrder().map { it.id })
        assertEquals(listOf("e2", "e1"), store.allNewestFirst().map { it.id })
        assertEquals("hash-e2", store.lastRecordHash())
    }

    @Test fun emptyStoreHasNoLastHash() {
        val file = File.createTempFile("chain", ".dat").apply { delete(); deleteOnExit() }
        assertNull(ChainStore(file, AesGcmCrypto { key }).lastRecordHash())
    }

    @Test fun skipsUnreadableLinesWithoutLosingOthers() {
        val file = File.createTempFile("chain", ".dat").apply { delete(); deleteOnExit() }
        val store = ChainStore(file, AesGcmCrypto { key })
        store.append(record("e1", null))
        file.appendText("not-valid\n")
        assertEquals(listOf("e1"), store.allInAppendOrder().map { it.id })
    }
}
