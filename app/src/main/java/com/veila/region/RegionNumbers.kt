package com.veila.region

import com.veila.help.HelpCategory

/** One phone number for a place, exactly as given - never invented, never guessed. */
data class RegionNumber(
    val label: String,
    val number: String,
    val categories: Set<HelpCategory>,
    /** e.g. "Limited opening hours, not 24h"; "Not reachable from abroad". */
    val note: String? = null,
)

/** The exact numbers and order specified for each place. Feeds the Emergency screen and Help's
 *  police/medical/shelters/support contacts - the one source every region-driven number reads from. */
object RegionNumbers {
    fun of(region: Region): List<RegionNumber> = when (region) {
        Region.DE -> listOf(
            RegionNumber("Police", "110", setOf(HelpCategory.POLICE)),
            RegionNumber("Ambulance", "112", setOf(HelpCategory.MEDICAL)),
            RegionNumber("Non-urgent doctor", "116117", setOf(HelpCategory.MEDICAL)),
            RegionNumber("Violence against women, 24h", "116 016", setOf(HelpCategory.SUPPORT, HelpCategory.SHELTERS)),
            RegionNumber(
                "Munich Frauennotruf", "089 / 76 37 37", setOf(HelpCategory.SUPPORT, HelpCategory.SHELTERS),
                note = "Limited opening hours, not 24h",
            ),
        )
        Region.NL -> listOf(
            RegionNumber("Police and ambulance emergency", "112", setOf(HelpCategory.POLICE, HelpCategory.MEDICAL)),
            RegionNumber("Police, non-urgent", "0900-8844", setOf(HelpCategory.POLICE)),
            RegionNumber(
                "Sexual Assault Center, day and night", "0800-0188", setOf(HelpCategory.SUPPORT, HelpCategory.SHELTERS),
                note = "Not reachable from abroad",
            ),
        )
        Region.IN -> listOf(
            RegionNumber("Emergency, police and health", "112", setOf(HelpCategory.POLICE, HelpCategory.MEDICAL)),
            RegionNumber("Police", "100", setOf(HelpCategory.POLICE)),
            RegionNumber("Ambulance (Maharashtra)", "108", setOf(HelpCategory.MEDICAL)),
            RegionNumber("Women's helpline", "181", setOf(HelpCategory.SUPPORT, HelpCategory.SHELTERS)),
        )
        Region.KR -> listOf(
            RegionNumber("Police", "112", setOf(HelpCategory.POLICE)),
            RegionNumber("Ambulance", "119", setOf(HelpCategory.MEDICAL)),
            RegionNumber("Women's emergency line", "1366", setOf(HelpCategory.SUPPORT, HelpCategory.SHELTERS)),
        )
        Region.US_IL -> listOf(
            RegionNumber("Police and ambulance emergency", "911", setOf(HelpCategory.POLICE, HelpCategory.MEDICAL)),
            RegionNumber("Chicago Rape Crisis Hotline, 24h", "888-293-2080", setOf(HelpCategory.SUPPORT, HelpCategory.SHELTERS)),
            RegionNumber("Illinois Domestic Violence Hotline", "877-863-6338", setOf(HelpCategory.SUPPORT, HelpCategory.SHELTERS)),
        )
    }
}
