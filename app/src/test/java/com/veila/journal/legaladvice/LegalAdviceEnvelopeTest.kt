package com.veila.journal.legaladvice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.security.KeyPairGenerator
import java.util.Base64

/** Plain-JVM RSA key pairs, no AndroidKeyStore needed - exercises the same RSA-OAEP + AES-GCM
 *  envelope LegalAdviceEnvelope uses against a real Keystore key pair in the app. */
class LegalAdviceEnvelopeTest {
    private fun rsaKeyPair() = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()

    @Test fun sealThenOpenRecoversTheExactPayload() {
        val lawyer = rsaKeyPair()
        val payload = """{"entries":[{"id":"e1"}],"question":"How long will this take?","conflictNames":"Jane Doe"}"""
        val sealed = LegalAdviceEnvelope.seal(payload, lawyer.public)
        assertEquals(payload, LegalAdviceEnvelope.open(sealed, lawyer.private))
    }

    @Test fun ciphertextNeverContainsThePlaintext() {
        val lawyer = rsaKeyPair()
        val payload = "a very distinctive secret payload marker"
        val sealed = LegalAdviceEnvelope.seal(payload, lawyer.public)
        assertNotEquals(payload, sealed.ciphertextBase64)
        assert(!sealed.ciphertextBase64.contains(payload))
    }

    @Test fun tamperedCiphertextFailsToOpen() {
        val lawyer = rsaKeyPair()
        val sealed = LegalAdviceEnvelope.seal("""{"entries":[]}""", lawyer.public)
        val tamperedBytes = Base64.getDecoder().decode(sealed.ciphertextBase64)
        tamperedBytes[tamperedBytes.size - 1] = (tamperedBytes[tamperedBytes.size - 1] + 1).toByte()
        val tampered = sealed.copy(ciphertextBase64 = Base64.getEncoder().encodeToString(tamperedBytes))
        assertThrows(Exception::class.java) { LegalAdviceEnvelope.open(tampered, lawyer.private) }
    }

    @Test fun wrongPrivateKeyFailsToOpen() {
        val lawyer = rsaKeyPair()
        val attacker = rsaKeyPair()
        val sealed = LegalAdviceEnvelope.seal("""{"entries":[]}""", lawyer.public)
        assertThrows(Exception::class.java) { LegalAdviceEnvelope.open(sealed, attacker.private) }
    }
}
