package com.veila.legal

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The three topics every place shows, always in this order. */
enum class LegalTopic { AUDIO, PHOTO, MEDICAL }

/**
 * A link to the page a section's text is based on. [verified] is false when the page could not
 * be opened or did not support the text when checked; the app then says "not yet verified".
 */
@Serializable
data class LegalSource(val url: String, val verified: Boolean = false)

/** One topic for one place. Text is plain, in English and a German draft. */
@Serializable
data class LegalSection(
    val topic: LegalTopic,
    val statusEn: String,
    val statusDe: String,
    val textEn: String,
    val textDe: String,
    /** True only when at least one source was opened and supports the whole text. */
    val verified: Boolean = false,
    val sources: List<LegalSource> = emptyList(),
)

/** A number for "Numbers that can help". [notYetVerified] marks a number whose source failed. */
@Serializable
data class LegalNumber(
    val labelEn: String,
    val labelDe: String,
    val number: String,
    val notYetVerified: Boolean = false,
)

/**
 * One place's legal information, loaded from legal/<code>.json. Missing fields decode to empty
 * defaults - never invented.
 */
@Serializable
data class LegalInfo(
    val lastChecked: String? = null,
    val lawyerReviewed: Boolean = false,
    val sections: List<LegalSection> = emptyList(),
    /** Null means "use the place's standard numbers" (RegionNumbers). */
    val numbers: List<LegalNumber>? = null,
) {
    /** True when nothing has been drafted at all - the strongest warning applies. */
    val isEmpty: Boolean get() = sections.isEmpty()

    fun section(topic: LegalTopic): LegalSection? = sections.firstOrNull { it.topic == topic }
}

private val json = Json { ignoreUnknownKeys = true }

/** Pure parsing, no Context/assets - unit-testable with literal JSON strings. */
fun parseLegalInfo(text: String): LegalInfo = json.decodeFromString(text)
