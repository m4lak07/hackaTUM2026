package com.veila.journal.chain

import org.bouncycastle.cert.X509CertificateHolder
import org.bouncycastle.cms.jcajce.JcaSimpleSignerInfoVerifierBuilder
import org.bouncycastle.util.Selector
import org.bouncycastle.tsp.TSPAlgorithms
import org.bouncycastle.tsp.TimeStampRequest
import org.bouncycastle.tsp.TimeStampRequestGenerator
import org.bouncycastle.tsp.TimeStampResponse
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64

/** The RFC 3161 service URL. A single configurable string, not hardcoded per call site - swap it
 *  for an EU-qualified (eIDAS) TSA later without touching anything else. */
object TsaConfig {
    var url: String = "http://timestamp.digicert.com"
}

/**
 * Builds RFC 3161 requests, sends only the hash (never the content), and verifies the response
 * before it's ever trusted - a response that doesn't answer our exact request, isn't granted,
 * doesn't timestamp our exact hash, or doesn't carry a valid signature over its own embedded
 * certificate is rejected outright, never accepted as a best effort.
 */
object TimestampClient {
    fun buildRequest(hash: ByteArray): ByteArray {
        val generator = TimeStampRequestGenerator().apply { setCertReq(true) }
        return generator.generate(TSPAlgorithms.SHA256, hash).encoded
    }

    fun send(url: String, requestBytes: ByteArray): ByteArray {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/timestamp-query")
            doOutput = true
            connectTimeout = 10_000
            readTimeout = 15_000
        }
        connection.outputStream.use { it.write(requestBytes) }
        val code = connection.responseCode
        if (code != HttpURLConnection.HTTP_OK) throw IOException("TSA returned HTTP $code")
        return connection.inputStream.use { it.readBytes() }
    }

    fun parseAndVerify(requestBytes: ByteArray, responseBytes: ByteArray, expectedHash: ByteArray): TimestampRecord? = runCatching {
        val request = TimeStampRequest(requestBytes)
        val response = TimeStampResponse(responseBytes)
        response.validate(request)
        if (response.status != 0 && response.status != 1) return null // 0=granted, 1=granted-with-mods

        val token = response.timeStampToken ?: return null
        val info = token.timeStampInfo
        if (!info.messageImprintDigest.contentEquals(expectedHash)) return null

        @Suppress("UNCHECKED_CAST")
        val sidSelector = token.sid as Selector<X509CertificateHolder>
        val signerCert = token.certificates.getMatches(sidSelector).firstOrNull() as? X509CertificateHolder ?: return null
        token.validate(JcaSimpleSignerInfoVerifierBuilder().build(signerCert)) // throws on a bad signature

        val certChainBase64 = token.certificates.getMatches(null).filterIsInstance<X509CertificateHolder>()
            .map { Base64.getEncoder().encodeToString(it.encoded) }

        TimestampRecord(
            tokenBase64 = Base64.getEncoder().encodeToString(response.timeStampToken.encoded),
            certChainBase64 = certChainBase64,
            genTimeIso = info.genTime.toInstant().toString(),
            verified = true,
        )
    }.getOrNull()
}
