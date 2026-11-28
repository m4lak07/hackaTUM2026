package com.veila.journal.chain

import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.veila.core.AesGcmCrypto
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.security.PublicKey
import java.security.SecureRandom
import java.util.Base64
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Builds the verifiable export package: originals, a readable PDF timeline, a JSON manifest,
 * the signing public key, every timestamp token + certificate chain, every deletion record, and
 * the standalone verify.py - all zipped, then the zip itself is encrypted with a fresh random
 * passphrase (never the Keystore key - that part never leaves the device at all).
 */
object ExportBuilder {
    private val json = Json { prettyPrint = true }
    private val listSerializer = ListSerializer(ChainRecord.serializer())

    fun buildZip(records: List<ChainRecord>, readContent: (String) -> ByteArray?, publicKey: PublicKey): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            val realEntries = records.filter { it.refersTo == null }

            realEntries.forEach { r ->
                r.files.forEachIndexed { i, file ->
                    val bytes = readContent(file.vaultRef) ?: return@forEachIndexed
                    zip.writeEntry("originals/${r.id}/${file.label ?: "file$i"}", bytes)
                }
            }

            zip.writeEntry("manifest.json", json.encodeToString(listSerializer, records).toByteArray(Charsets.UTF_8))

            val deletions = records.filter { it.metadata["kind"] == "deleted" }
            zip.writeEntry("deletions.json", json.encodeToString(listSerializer, deletions).toByteArray(Charsets.UTF_8))

            zip.writeEntry("signing_public_key.pem", toPem(publicKey.encoded, "PUBLIC KEY").toByteArray(Charsets.UTF_8))

            records.filter { it.refersTo != null && it.timestamp != null }.forEach { r ->
                val ts = r.timestamp!!
                zip.writeEntry("timestamps/${r.refersTo}.tsr", Base64.getDecoder().decode(ts.tokenBase64))
                val chainPem = ts.certChainBase64.joinToString("\n") { toPem(Base64.getDecoder().decode(it), "CERTIFICATE") }
                zip.writeEntry("timestamps/${r.refersTo}.chain.pem", chainPem.toByteArray(Charsets.UTF_8))
            }

            zip.writeEntry("timeline.pdf", buildTimelinePdf(records))
            zip.writeEntry("verify.py", VerifyScript.PYTHON_SOURCE.toByteArray(Charsets.UTF_8))
        }
        return out.toByteArray()
    }

    private fun ZipOutputStream.writeEntry(name: String, bytes: ByteArray) {
        putNextEntry(ZipEntry(name))
        write(bytes)
        closeEntry()
    }

    private fun toPem(der: ByteArray, label: String): String {
        val body = Base64.getEncoder().encodeToString(der).chunked(64).joinToString("\n")
        return "-----BEGIN $label-----\n$body\n-----END $label-----\n"
    }

    private fun buildTimelinePdf(records: List<ChainRecord>): ByteArray {
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val doc = PdfDocument()
        var page = doc.startPage(pageInfo)
        var canvas = page.canvas
        val titlePaint = Paint().apply { textSize = 16f }
        val bodyPaint = Paint().apply { textSize = 11f }
        var y = 40f

        fun ensureSpace(needed: Float) {
            if (y + needed > 800f) {
                doc.finishPage(page)
                page = doc.startPage(pageInfo)
                canvas = page.canvas
                y = 40f
            }
        }

        canvas.drawText("Veila journal - verifiable timeline", 40f, y, titlePaint)
        y += 30f

        records.filter { it.refersTo == null }.forEach { r ->
            ensureSpace(80f)
            val deleted = records.any { it.refersTo == r.id && it.metadata["kind"] == "deleted" }
            val attached = records.firstOrNull { it.refersTo == r.id && it.metadata["kind"] == "timestamp" }?.timestamp
            canvas.drawText("${r.deviceTimeIso}  [${r.type}]  id=${r.id}", 40f, y, bodyPaint); y += 16f
            canvas.drawText(
                if (attached != null) "Time confirmed: ${attached.genTimeIso}" else "Waiting for time confirmation",
                40f, y, bodyPaint,
            ); y += 16f
            if (deleted) {
                canvas.drawText("Content removed on request. A signed deletion record is kept.", 40f, y, bodyPaint)
                y += 16f
            } else {
                r.metadata.filterKeys { it != "kind" }.forEach { (k, v) ->
                    ensureSpace(14f)
                    canvas.drawText("  $k: $v", 40f, y, bodyPaint); y += 14f
                }
            }
            canvas.drawText(
                "Shows this entry existed at the confirmed time and has not changed since.",
                40f, y, bodyPaint,
            ); y += 22f
        }

        doc.finishPage(page)
        val out = ByteArrayOutputStream()
        doc.writeTo(out)
        doc.close()
        return out.toByteArray()
    }

    private const val PASSPHRASE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789"

    /** Shown to the person exactly once - never stored, never included in the package itself. */
    fun generatePassphrase(length: Int = 20): String {
        val random = SecureRandom()
        return (1..length).map { PASSPHRASE_CHARS[random.nextInt(PASSPHRASE_CHARS.length)] }.joinToString("")
    }

    /** salt(16) + AesGcmCrypto's own iv(12) + ciphertext+tag - never the Keystore key. */
    fun encrypt(zipBytes: ByteArray, passphrase: String): ByteArray {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val keyBytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(passphrase.toCharArray(), salt, 200_000, 256))
            .encoded
        val crypto = AesGcmCrypto { SecretKeySpec(keyBytes, "AES") }
        return salt + crypto.encrypt(zipBytes)
    }
}
