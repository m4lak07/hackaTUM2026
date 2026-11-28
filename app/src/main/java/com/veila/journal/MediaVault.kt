package com.veila.journal

import com.veila.core.Crypto
import java.io.File
import java.util.UUID

/**
 * Encrypted media blobs, one file each, under filesDir/journal_media. Never touches
 * MediaStore, so nothing a photo/audio entry saves ever reaches the phone's gallery.
 */
class MediaVault(private val dir: File, private val crypto: Crypto) {
    fun put(bytes: ByteArray): String {
        dir.mkdirs()
        val name = UUID.randomUUID().toString() + ".enc"
        File(dir, name).writeBytes(crypto.encrypt(bytes))
        return name
    }

    fun get(name: String): ByteArray? =
        runCatching { crypto.decrypt(File(dir, name).readBytes()) }.getOrNull()

    /** Shreds the content: used for deletion, where the chain record stays but its bytes don't. */
    fun delete(name: String) {
        File(dir, name).delete()
    }
}
