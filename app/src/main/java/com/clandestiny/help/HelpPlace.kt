package com.clandestiny.help

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Only public bodies are listed. No private businesses. */
enum class PlaceType { POLICE, SCHOOL, PUBLIC_OFFICE, PUBLIC_SUPPORT }

@Serializable
data class HelpPlace(
    val id: String,
    val name: String,
    val type: PlaceType,
    val address: String,
    val lat: Double,
    val lon: Double,
    val open24h: Boolean = false,
    /** Opening hours in OpenStreetMap style, e.g. "Mo-Fr 08:00-16:00". */
    val hours: String = "",
    val verified: Boolean = false,
    /** Where the data came from, and when it was last checked (ISO date). Required for real entries. */
    val source: String? = null,
    val checked: String? = null,
)

@Serializable
data class HelpDataset(val sample: Boolean = false, val note: String = "", val places: List<HelpPlace>)

object HelpData {
    private val json = Json { ignoreUnknownKeys = true }
    fun parse(text: String): HelpDataset = json.decodeFromString(HelpDataset.serializer(), text)
}

/** Great-circle distance in metres. */
fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val r = 6_371_000.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
    return 2 * r * asin(sqrt(a))
}

data class PlaceWithDistance(val place: HelpPlace, val meters: Double?)

/** Nearest first when a location is known; otherwise by name. */
fun sortPlaces(places: List<HelpPlace>, lat: Double?, lon: Double?): List<PlaceWithDistance> =
    if (lat == null || lon == null) places.sortedBy { it.name }.map { PlaceWithDistance(it, null) }
    else places.map { PlaceWithDistance(it, distanceMeters(lat, lon, it.lat, it.lon)) }.sortedBy { it.meters }
