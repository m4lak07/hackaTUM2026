package com.veila.journal.legaladvice

import com.veila.core.AesGcmCrypto
import kotlinx.serialization.Serializable
import java.security.PrivateKey
import java.security.PublicKey
import java.security.spec.MGF1ParameterSpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.OAEPParameterSpec
import javax.crypto.spec.PSource
import javax.crypto.spec.SecretKeySpec

/** One timeline entry's real content, exactly as it will be sent - full file content (base64),
 *  not just metadata, per the decision that a useful first assessment needs the actual evidence. */
@Serializable
data class LegalAdviceEntryPayload(
    val id: String,
    val type: String,
    val deviceTimeIso: String,
    val metadata: Map<String, String>,
    val fileContentsBase64: List<String> = emptyList(),
    /** Text-only cases: the entry's own written text (note, exam details). */
    val text: String? = null,
    /** How many photos / recordings / other files of this entry were left out (text-only cases). */
    val filesLeftOut: Int = 0,
)

@Serializable
data class LegalAdviceEnvelopePayload(
    val entries: List<LegalAdviceEntryPayload>,
    val question: String?,
    /** Collected separately from the timeline, per brief §4 - only used for a conflict-of-interest check. */
    val conflictNames: String?,
    /** Null = sent anonymously. */
    val senderName: String? = null,
    /** Random AES-256 key (base64) the lawyer uses to encrypt the reply; only she and the app have it. */
    val replyKeyBase64: String? = null,
    val format: Int = 1,
)

/** What the lawyer's page encrypts with [LegalAdviceEnvelopePayload.replyKeyBase64]: the fixed
 *  answer template, without the lawyer's name. */
@Serializable
data class LegalAdviceReplyPayload(
    val documentsWell: String = "",
    val missingOrUnclear: String = "",
    val nextSteps: String = "",
    val expectedOutcome: String = "",
    val furtherHelp: String = "",
)

/**
 * Hybrid (envelope) encryption: a random one-time AES-256 key encrypts the payload, and the
 * lawyer's RSA-OAEP public key wraps that AES key. "The server" (there is none here, see
 * [com.veila.core.KeystoreKeys.getOrCreateEncryptionKeyPair]) only ever holds the two outputs of
 * [seal] - it cannot decrypt either without the lawyer's private key.
 *
 * Uses explicit [OAEPParameterSpec] with SHA-256 for both the digest and the MGF1 digest on
 * both sides, rather than relying on the transformation string's defaults - Android's Keystore
 * provider otherwise defaults the MGF1 digest to SHA-1 even when the main digest is SHA-256,
 * which silently breaks decryption of anything sealed against a non-Keystore RSA key (e.g. in
 * tests). Being explicit keeps this correct with plain-JVM RSA keys and Keystore-backed ones.
 */
object LegalAdviceEnvelope {
    private const val RSA_TRANSFORMATION = "RSA/ECB/OAEPWithSHA-256AndMGF1Padding"
    private val OAEP_PARAMS = OAEPParameterSpec("SHA-256", "MGF1", MGF1ParameterSpec.SHA256, PSource.PSpecified.DEFAULT)

    data class Sealed(val ciphertextBase64: String, val wrappedKeyBase64: String)

    fun seal(payloadJson: String, lawyerPublicKey: PublicKey): Sealed {
        val aesKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val ciphertext = AesGcmCrypto { aesKey }.encrypt(payloadJson.toByteArray(Charsets.UTF_8))

        val rsaCipher = Cipher.getInstance(RSA_TRANSFORMATION)
        rsaCipher.init(Cipher.ENCRYPT_MODE, lawyerPublicKey, OAEP_PARAMS)
        val wrappedKey = rsaCipher.doFinal(aesKey.encoded)

        return Sealed(
            Base64.getEncoder().encodeToString(ciphertext),
            Base64.getEncoder().encodeToString(wrappedKey),
        )
    }

    /** Only the lawyer's private key can recover the payload - this is what "cannot be
     *  decrypted without the lawyer's private key" (brief §7) means in practice. */
    fun open(sealed: Sealed, lawyerPrivateKey: PrivateKey): String {
        val rsaCipher = Cipher.getInstance(RSA_TRANSFORMATION)
        rsaCipher.init(Cipher.DECRYPT_MODE, lawyerPrivateKey, OAEP_PARAMS)
        val aesKeyBytes = rsaCipher.doFinal(Base64.getDecoder().decode(sealed.wrappedKeyBase64))
        val aesKey = SecretKeySpec(aesKeyBytes, "AES")

        val plaintext = AesGcmCrypto { aesKey }.decrypt(Base64.getDecoder().decode(sealed.ciphertextBase64))
        return String(plaintext, Charsets.UTF_8)
    }
}
