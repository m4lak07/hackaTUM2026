package com.veila.journal.chain

import com.veila.core.RecordSigner
import com.veila.journal.EntryType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.KeyPairGenerator
import java.security.spec.ECGenParameterSpec
import java.util.Base64

class ChainVerifierTest {
    private val keyPair = KeyPairGenerator.getInstance("EC").apply {
        initialize(ECGenParameterSpec("secp256r1"))
    }.generateKeyPair()

    /** Builds a valid, signed record chaining from [prevHash]. */
    private fun record(id: String, prevHash: String?, deviceTime: String = "2026-11-28T14:0${id.last()}:00+01:00"): ChainRecord {
        val files = listOf(ContentFile("vault-$id", sha256Hex(id.toByteArray())))
        val metadata = mapOf("note" to id)
        val hash = sha256Hex(canonicalBytes(id, EntryType.NOTE, EntrySource.CAPTURED, deviceTime, deviceTime, "0.1", prevHash, files, metadata, null))
        val signature = Base64.getEncoder().encodeToString(RecordSigner.sign(keyPair.private, hash.toByteArray(Charsets.UTF_8)))
        return ChainRecord(id, EntryType.NOTE, EntrySource.CAPTURED, deviceTime, deviceTime, "0.1", prevHash, files, metadata, hash, signature)
    }

    private fun validChain(): List<ChainRecord> {
        val r1 = record("e1", null)
        val r2 = record("e2", r1.recordHash)
        val r3 = record("e3", r2.recordHash)
        return listOf(r1, r2, r3)
    }

    @Test fun validChainVerifies() {
        assertEquals(ChainResult.Valid, ChainVerifier.verify(validChain(), keyPair.public))
    }

    @Test fun emptyChainIsReportedAsEmptyNotValidOrFailed() {
        assertEquals(ChainResult.Empty, ChainVerifier.verify(emptyList(), keyPair.public))
    }

    @Test fun flippingOneByteOfAFileHashFailsAtThatEntry() {
        val chain = validChain().toMutableList()
        val tampered = chain[1].copy(files = listOf(ContentFile("vault-e2", "0000000000000000000000000000000000000000000000000000000000000f")))
        chain[1] = tampered
        val result = ChainVerifier.verify(chain, keyPair.public) as ChainResult.Failed
        assertEquals(1, result.atIndex)
        assertEquals("e2", result.entryId)
    }

    @Test fun alteringADeviceTimeFailsAtThatEntry() {
        val chain = validChain().toMutableList()
        chain[2] = chain[2].copy(deviceTimeIso = "2026-01-01T00:00:00+01:00")
        val result = ChainVerifier.verify(chain, keyPair.public) as ChainResult.Failed
        assertEquals(2, result.atIndex)
        assertEquals("e3", result.entryId)
    }

    @Test fun removingTheMiddleEntryFailsOnTheEntryAfterIt() {
        val chain = validChain()
        val withoutMiddle = listOf(chain[0], chain[2])
        val result = ChainVerifier.verify(withoutMiddle, keyPair.public) as ChainResult.Failed
        assertEquals(1, result.atIndex)
        assertEquals("e3", result.entryId)
        assertTrue(result.reason.contains("chain"))
    }

    @Test fun swappingTwoEntriesOrderFails() {
        val chain = validChain()
        val swapped = listOf(chain[0], chain[2], chain[1])
        val result = ChainVerifier.verify(swapped, keyPair.public)
        assertTrue(result is ChainResult.Failed)
    }

    @Test fun wrongPublicKeyFailsSignatureCheck() {
        val otherKeyPair = KeyPairGenerator.getInstance("EC").apply {
            initialize(ECGenParameterSpec("secp256r1"))
        }.generateKeyPair()
        val result = ChainVerifier.verify(validChain(), otherKeyPair.public) as ChainResult.Failed
        assertEquals(0, result.atIndex)
        assertTrue(result.reason.contains("signature"))
    }
}
