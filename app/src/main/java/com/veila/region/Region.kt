package com.veila.region

/**
 * A jurisdiction the entry screens show as "place". [code] (not the Kotlin identifier) is the
 * single string used everywhere external: Settings persistence, asset file names
 * (legal/US-IL.json, help_locations_US-IL.json) and tests - it matches CLAUDE1.md's file naming
 * exactly, including the hyphen Kotlin identifiers can't contain.
 */
enum class Region(val code: String, val displayName: String, val anchorLat: Double, val anchorLon: Double) {
    DE("DE", "Germany (Munich)", 48.1374, 11.5755),
    NL("NL", "Netherlands (Amsterdam)", 52.3676, 4.9041),
    IN("IN", "India (Mumbai)", 19.0760, 72.8777),
    KR("KR", "South Korea (Seoul)", 37.5665, 126.9780),
    US_IL("US-IL", "United States – Illinois (Chicago)", 41.8781, -87.6298),
}

fun regionOfCode(code: String?): Region? = Region.entries.firstOrNull { it.code == code }
