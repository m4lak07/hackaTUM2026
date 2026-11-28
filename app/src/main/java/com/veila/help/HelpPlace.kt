package com.veila.help

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Clinics include medical centres. No doctors' practices; dental and veterinary places are excluded at fetch time. */
enum class PlaceType { HOSPITAL, CLINIC, POLICE }

/** What the user picks on the help start screen. */
enum class HelpCategory(val showsPlaces: Boolean) {
    POLICE(showsPlaces = true),
    MEDICAL(showsPlaces = true),
    /** Shelter addresses are kept secret for safety: phone contacts only, never places. */
    SHELTERS(showsPlaces = false),
    SUPPORT(showsPlaces = false),
}

val PlaceType.category: HelpCategory
    get() = if (this == PlaceType.POLICE) HelpCategory.POLICE else HelpCategory.MEDICAL

/** One place from OpenStreetMap. Null means OpenStreetMap has no value; nothing is filled in. */
@Serializable
data class HelpPlace(
    /** Name as written locally (may be Korean, Devanagari, ...). */
    val name: String,
    /** OpenStreetMap's English name, only when it differs from [name]. */
    val nameEn: String? = null,
    val type: PlaceType,
    val lat: Double,
    val lon: Double,
    val address: String? = null,
    val phone: String? = null,
    /** Raw OpenStreetMap opening_hours value, e.g. "Mo-Fr 08:00-16:00" or "24/7". */
    val openingHours: String? = null,
    /** OpenStreetMap element, e.g. "node/123". */
    val sourceId: String,
) {
    val id: String get() = sourceId
}

@Serializable
data class HelpDataset(
    val source: String,
    val attribution: String,
    val fetched: String,
    val verified: Boolean = false,
    val places: List<HelpPlace>,
)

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
