package com.veila.journal

import com.veila.core.AesGcmCrypto
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import javax.crypto.KeyGenerator

class MediaVaultTest {
    private val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    @Test fun putThenGetRoundTripsAndFileOnDiskIsEncrypted() {
        val dir = File.createTempFile("media", "").apply { delete(); mkdirs(); deleteOnExit() }
        val vault = MediaVault(dir, AesGcmCrypto { key })
        val bytes = byteArrayOf(1, 2, 3, 4, 5)

        val name = vault.put(bytes)
        assertArrayEquals(bytes, vault.get(name))
        assertFalse(File(dir, name).readBytes().contentEquals(bytes))
    }

    @Test fun getOnMissingFileReturnsNull() {
        val dir = File.createTempFile("media", "").apply { delete(); mkdirs(); deleteOnExit() }
        assertNull(MediaVault(dir, AesGcmCrypto { key }).get("does-not-exist.enc"))
    }
}
