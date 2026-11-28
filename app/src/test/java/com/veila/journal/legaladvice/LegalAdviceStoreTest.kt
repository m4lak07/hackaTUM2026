package com.veila.journal.legaladvice

import com.veila.core.AesGcmCrypto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import javax.crypto.KeyGenerator

class LegalAdviceStoreTest {
    private val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    private fun request(status: LegalAdviceStatus = LegalAdviceStatus.SENT) = LegalAdviceRequest(
        id = "r1", status = status, selectedEntryIds = listOf("e1", "e2"), question = "A question?",
        conflictNames = "Jane Doe", createdAtIso = "2026-11-28T14:00:00+01:00", sentAtIso = "2026-11-28T14:00:00+01:00",
        envelopeCiphertextBase64 = "cipher", wrappedKeyBase64 = "wrapped",
    )

    @Test fun savesAndReadsBackEqual() {
        val file = File.createTempFile("legal-advice", ".dat").apply { delete(); deleteOnExit() }
        val store = LegalAdviceStore(file, AesGcmCrypto { key })
        store.save(request())
        assertEquals(request(), store.load())
    }

    @Test fun overwritesRatherThanAppending() {
        val file = File.createTempFile("legal-advice", ".dat").apply { delete(); deleteOnExit() }
        val store = LegalAdviceStore(file, AesGcmCrypto { key })
        store.save(request(LegalAdviceStatus.SENT))
        store.save(request(LegalAdviceStatus.OPENED))
        assertEquals(LegalAdviceStatus.OPENED, store.load()?.status)
    }

    @Test fun emptyStoreHasNothing() {
        val file = File.createTempFile("legal-advice", ".dat").apply { delete(); deleteOnExit() }
        assertNull(LegalAdviceStore(file, AesGcmCrypto { key }).load())
    }

    @Test fun contentOnDiskIsNeverPlaintext() {
        val file = File.createTempFile("legal-advice", ".dat").apply { delete(); deleteOnExit() }
        LegalAdviceStore(file, AesGcmCrypto { key }).save(request())
        assert(!file.readText(Charsets.ISO_8859_1).contains("Jane Doe"))
    }
}
