package com.veila.wording

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Grep-style audit over strings.xml for the legal-advice feature: it must never claim "100%
 * secure", "anonymous" or "highest confidentiality" (brief §4), and "legal advice" must stay
 * reserved for the feature's own name and the real lawyer's actual answer screen - everywhere
 * else in the flow says "legal information" instead (brief §5).
 */
class WordingBanListTest {
    private val stringsXml = File("src/main/res/values/strings.xml").readText()

    @Test fun neverClaimsAbsoluteSecurityOrAnonymity() {
        val lower = stringsXml.lowercase()
        assertFalse(lower.contains("100% secure"))
        assertFalse(lower.contains("anonymous"))
        assertFalse(lower.contains("highest confidentiality"))
    }

    @Test fun demoBannerExistsAndIsNonBlank() {
        assertTrue(extract("legal_advice_demo_banner").isNotBlank())
    }

    @Test fun placeholderAnswerIsLabelledAsNotRealLegalAdvice() {
        val banner = extract("legal_advice_answer_placeholder_banner")
        assertTrue(banner.contains("PLACEHOLDER"))
        assertTrue(banner.contains("not legal advice"))
    }

    /**
     * Every legal_advice_* string must either be naming the feature itself (titles, the Home
     * tile, "not available" copy - the way the brief itself calls the whole feature "Get legal
     * advice"), explicitly say "not legal advice" (the same negated pattern already used
     * elsewhere in this app, e.g. chain_meaning_note/safety_notice), or not mention "legal
     * advice" at all - it must never claim some *content* IS legal advice on its own.
     */
    @Test fun legalAdviceWordingStaysOutOfEveryScreenExceptTheAnswer() {
        val namesTheFeatureItself = setOf("legal_advice", "legal_advice_status_title", "legal_advice_unavailable_body")
        val stringTag = Regex("""<string name="(legal_advice[a-zA-Z0-9_]*)">(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
        for (match in stringTag.findAll(stringsXml)) {
            val (name, value) = match.destructured
            if (name in namesTheFeatureItself) continue
            val mentionsLegalAdvice = value.contains("legal advice", ignoreCase = true)
            val negated = value.contains("not legal advice", ignoreCase = true)
            assertFalse(
                "\"$name\" claims \"legal advice\" without the required \"not\": $value",
                mentionsLegalAdvice && !negated,
            )
        }
    }

    /** No lawyer name or firm may be invented (brief §6) - the demo values must read as a
     *  bracketed placeholder, not a plausible real name. */
    @Test fun demoLawyerIdentityIsMarkedAsNotReal() {
        assertTrue(extract("legal_advice_sample_lawyer_name").contains("DEMO"))
        assertTrue(extract("legal_advice_sample_bar_chamber").contains("DEMO"))
    }

    private fun extract(name: String): String {
        val match = Regex("""<string name="$name">(.*?)</string>""", RegexOption.DOT_MATCHES_ALL).find(stringsXml)
        return match?.groupValues?.get(1).orEmpty()
    }
}
