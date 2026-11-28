package com.veila.journal.legaladvice

import com.veila.core.Crypto
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Local store for the single current legal-advice request. Unlike `ChainStore`, this is not
 * append-only: a request's [LegalAdviceRequest.status] and [LegalAdviceRequest.answer] genuinely
 * change over its lifetime (sent -> opened -> answered, or withdrawn), so this store overwrites
 * one file rather than appending lines. Same encrypt-then-write mechanism as `ChainStore`/
 * `JournalStore` otherwise.
 */
class LegalAdviceStore(private val file: File, private val crypto: Crypto) {
    private val json = Json { ignoreUnknownKeys = true }

    @Synchronized
    fun save(request: LegalAdviceRequest) {
        val sealed = crypto.encrypt(json.encodeToString(LegalAdviceRequest.serializer(), request).toByteArray())
        file.writeBytes(sealed)
    }

    @Synchronized
    fun load(): LegalAdviceRequest? {
        if (!file.exists()) return null
        return runCatching {
            val plain = crypto.decrypt(file.readBytes())
            json.decodeFromString(LegalAdviceRequest.serializer(), String(plain))
        }.getOrNull()
    }

    @Synchronized
    fun clear() {
        file.delete()
    }
}
