package com.veila.journal.chain

import org.bouncycastle.asn1.ASN1ObjectIdentifier
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.asn1.x509.ExtendedKeyUsage
import org.bouncycastle.asn1.x509.Extension
import org.bouncycastle.asn1.x509.KeyPurposeId
import org.bouncycastle.cert.X509v3CertificateBuilder
import org.bouncycastle.cert.jcajce.JcaCertStore
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder
import org.bouncycastle.tsp.TSPAlgorithms
import org.bouncycastle.tsp.TimeStampRequestGenerator
import org.bouncycastle.tsp.TimeStampResponseGenerator
import org.bouncycastle.tsp.TimeStampTokenGenerator
import org.bouncycastle.cms.jcajce.JcaSignerInfoGeneratorBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Security
import java.util.Date

/**
 * Builds a real, self-signed local "TSA" so these tests exercise the real BouncyCastle request/
 * response/verification path with no live network call and no dependency on an external
 * service's availability - a live offline-then-online retry against the real configured TSA is
 * a manual/emulator check, not something a JVM unit test can exercise meaningfully.
 */
class TimestampClientTest {
    init { Security.addProvider(org.bouncycastle.jce.provider.BouncyCastleProvider()) }

    private val tsaKeyPair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()

    private val tsaCert = run {
        val issuer = X500Name("CN=Test TSA")
        val signer = JcaContentSignerBuilder("SHA256withRSA").build(tsaKeyPair.private)
        val now = System.currentTimeMillis()
        val builder: X509v3CertificateBuilder = JcaX509v3CertificateBuilder(
            issuer, BigInteger.valueOf(1), Date(now - 86_400_000L), Date(now + 10L * 365 * 86_400_000L), issuer, tsaKeyPair.public,
        ).addExtension(Extension.extendedKeyUsage, true, ExtendedKeyUsage(KeyPurposeId.id_kp_timeStamping))
        JcaX509CertificateConverter().getCertificate(builder.build(signer))
    }

    private fun respondTo(requestBytes: ByteArray): ByteArray {
        val digestCalculatorProvider = JcaDigestCalculatorProviderBuilder().build()
        val signerInfoGenerator = JcaSignerInfoGeneratorBuilder(digestCalculatorProvider)
            .build(JcaContentSignerBuilder("SHA256withRSA").build(tsaKeyPair.private), tsaCert)
        val tokenGenerator = TimeStampTokenGenerator(
            signerInfoGenerator, digestCalculatorProvider.get(org.bouncycastle.asn1.x509.AlgorithmIdentifier(ASN1ObjectIdentifier("2.16.840.1.101.3.4.2.1"))),
            ASN1ObjectIdentifier("1.2.3.4.5.6"),
        )
        tokenGenerator.addCertificates(JcaCertStore(listOf(tsaCert)))
        val responseGenerator = TimeStampResponseGenerator(tokenGenerator, TSPAlgorithms.ALLOWED)
        val request = org.bouncycastle.tsp.TimeStampRequest(requestBytes)
        return responseGenerator.generate(request, BigInteger.valueOf(1), Date()).encoded
    }

    private fun hashOf(text: String) = MessageDigest.getInstance("SHA-256").digest(text.toByteArray())

    @Test fun validResponseVerifiesAndCarriesTheRecordHash() {
        val hash = hashOf("record-hash-hex-string")
        val request = TimestampClient.buildRequest(hash)
        val response = respondTo(request)

        val result = TimestampClient.parseAndVerify(request, response, hash)
        assertNotNull(result)
        assertTrue(result!!.verified)
        assertTrue(result.certChainBase64.isNotEmpty())
        assertTrue(result.genTimeIso.isNotBlank())
    }

    @Test fun responseForADifferentHashIsRejected() {
        val requestedHash = hashOf("what we actually asked to timestamp")
        val differentHash = hashOf("something else entirely")
        val request = TimestampClient.buildRequest(requestedHash)
        val response = respondTo(request)

        // Verifying against a hash that doesn't match what the token actually timestamps must fail.
        assertNull(TimestampClient.parseAndVerify(request, response, differentHash))
    }

    @Test fun tamperedResponseBytesFailVerification() {
        val hash = hashOf("some content")
        val request = TimestampClient.buildRequest(hash)
        val response = respondTo(request).also { it[it.size - 1] = (it[it.size - 1] + 1).toByte() }

        assertNull(TimestampClient.parseAndVerify(request, response, hash))
    }

    @Test fun requestBuiltForOneHashCannotBeUsedToValidateAnotherTokenRequest() {
        val hashA = hashOf("A")
        val hashB = hashOf("B")
        val requestForA = TimestampClient.buildRequest(hashA)
        val requestForB = TimestampClient.buildRequest(hashB)
        val responseForB = respondTo(requestForB)

        // response.validate(request) inside parseAndVerify must reject a request/response mismatch.
        assertEquals(null, TimestampClient.parseAndVerify(requestForA, responseForB, hashB))
    }
}
