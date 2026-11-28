package com.veila.legal

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * One region's legal information, loaded from legal/<code>.json. Every field defaults to
 * empty/null so a region with nothing drafted yet still decodes - "leave unknown fields empty",
 * never invented.
 */
@Serializable
data class LegalInfo(
    val whatToRecord: String = "",
    val admissibility: String = "",
    val steps: List<String> = emptyList(),
    val caveats: String = "",
    val sourceUrl: String? = null,
    val checkedOn: String? = null,
) {
    /** True when nothing has been drafted at all - the strongest warning applies. */
    val isEmpty: Boolean
        get() = whatToRecord.isBlank() && admissibility.isBlank() && caveats.isBlank() && steps.isEmpty()
}

private val json = Json { ignoreUnknownKeys = true }

/** Pure parsing, no Context/assets - unit-testable with literal JSON strings. */
fun parseLegalInfo(text: String): LegalInfo = json.decodeFromString(text)
