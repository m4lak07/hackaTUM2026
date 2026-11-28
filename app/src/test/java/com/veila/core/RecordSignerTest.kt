package com.veila.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.KeyPairGenerator
import java.security.spec.ECGenParameterSpec

/** Plain-JVM EC key pair, no AndroidKeyStore needed - exercises the same SHA256withECDSA
 *  algorithm RecordSigner uses against a real Keystore key pair in the app. */
class RecordSignerTest {
    private val keyPair = KeyPairGenerator.getInstance("EC").apply {
        initialize(ECGenParameterSpec("secp256r1"))
    }.generateKeyPair()

    @Test fun validSignatureVerifies() {
        val data = "record-hash-bytes".toByteArray()
        val signature = RecordSigner.sign(keyPair.private, data)
        assertTrue(RecordSigner.verify(keyPair.public, data, signature))
    }

    @Test fun tamperedDataFailsVerification() {
        val signature = RecordSigner.sign(keyPair.private, "original".toByteArray())
        assertFalse(RecordSigner.verify(keyPair.public, "tampered".toByteArray(), signature))
    }

    @Test fun wrongKeyFailsVerification() {
        val otherKeyPair = KeyPairGenerator.getInstance("EC").apply {
            initialize(ECGenParameterSpec("secp256r1"))
        }.generateKeyPair()
        val signature = RecordSigner.sign(keyPair.private, "data".toByteArray())
        assertFalse(RecordSigner.verify(otherKeyPair.public, "data".toByteArray(), signature))
    }
}
