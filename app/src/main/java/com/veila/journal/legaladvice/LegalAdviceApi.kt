package com.veila.journal.legaladvice

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyFactory
import java.security.PublicKey
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

/** Why a call to the case server failed, so the screen can say something useful. */
enum class ApiFailure { OFFLINE, NO_LAWYER_KEY, RATE_LIMITED, FAILED }

class LegalAdviceApiException(val failure: ApiFailure, message: String? = null) : Exception(message)

@Serializable
data class LawyerKey(val keyId: String, val spkiBase64: String) {
    fun publicKey(): PublicKey =
        KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(spkiBase64)))
}

/**
 * The app's only connection to the case server: three Supabase database functions (see
 * web/supabase/cases.sql), called with the publishable key. The app has no table access; it can
 * fetch the lawyer's public key, upload an already-encrypted case, and fetch an encrypted reply
 * with the case's secret. Nothing readable ever leaves the phone through here.
 */
class LegalAdviceApi(private val baseUrl: String, private val publishableKey: String) {
    val isConfigured: Boolean
        get() = baseUrl.startsWith("https://") && publishableKey.isNotBlank()

    private val json = Json { ignoreUnknownKeys = true }

    fun lawyerPublicKey(): LawyerKey {
        val rows = rpc("lawyer_public_key", JsonObject(emptyMap())).jsonArray
        val row = rows.firstOrNull()?.jsonObject ?: throw LegalAdviceApiException(ApiFailure.NO_LAWYER_KEY)
        return LawyerKey(row["key_id"]!!.jsonPrimitive.content, row["spki"]!!.jsonPrimitive.content)
    }

    /** Uploads ciphertext only; returns the case code the server assigned. */
    fun submitCase(sealed: LegalAdviceEnvelope.Sealed, keyId: String, secretHashHex: String): String {
        val body = JsonObject(
            mapOf(
                "p_ciphertext" to JsonPrimitive(sealed.ciphertextBase64),
                "p_wrapped_key" to JsonPrimitive(sealed.wrappedKeyBase64),
                "p_key_id" to JsonPrimitive(keyId),
                "p_secret_hash" to JsonPrimitive(secretHashHex),
            )
        )
        return rpc("submit_case", body).jsonPrimitive.content
    }

    /** The encrypted reply, or null when there is none yet (or code/secret don't match). */
    fun replyCiphertext(caseCode: String, secret: String): String? {
        val body = JsonObject(mapOf("p_case_code" to JsonPrimitive(caseCode), "p_secret" to JsonPrimitive(secret)))
        val rows = rpc("get_reply", body) as? JsonArray ?: return null
        return rows.firstOrNull()?.jsonObject?.get("reply_ciphertext")?.jsonPrimitive?.content
    }

    private fun rpc(name: String, body: JsonObject): kotlinx.serialization.json.JsonElement {
        if (!isConfigured) throw LegalAdviceApiException(ApiFailure.FAILED, "not configured")
        val conn = try {
            (URL("${baseUrl.trimEnd('/')}/rest/v1/rpc/$name").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 20_000
                doOutput = true
                setRequestProperty("apikey", publishableKey)
                setRequestProperty("Authorization", "Bearer $publishableKey")
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
            }
        } catch (e: IOException) {
            throw LegalAdviceApiException(ApiFailure.OFFLINE, e.message)
        }
        try {
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw LegalAdviceApiException(
                    if (text.contains("rate limit")) ApiFailure.RATE_LIMITED else ApiFailure.FAILED,
                    "HTTP $code",
                )
            }
            return json.parseToJsonElement(text)
        } catch (e: IOException) {
            throw LegalAdviceApiException(ApiFailure.OFFLINE, e.message)
        } finally {
            conn.disconnect()
        }
    }
}
