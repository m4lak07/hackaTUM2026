package com.clandestiny.help

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class PlaceType { HOSPITAL, CLINIC, MEDICAL_CENTRE, DOCTOR, POLICE }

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

/** A verified phone or web contact. Must cite the page it was read from and when. */
@Serializable
data class HelpContact(
    val id: String,
    val categories: List<HelpCategory>,
    val name: String,
    val phone: String? = null,
    val url: String? = null,
    @SerialName("hours_en") val hoursEn: String? = null,
    @SerialName("hours_de") val hoursDe: String? = null,
    @SerialName("description_en") val descriptionEn: String,
    @SerialName("description_de") val descriptionDe: String,
    val source: String,
    val checked: String,
)

@Serializable
data class HelpContacts(val contacts: List<HelpContact>)

/** One place from OpenStreetMap. Null means OpenStreetMap has no value; nothing is filled in. */
@Serializable
data class HelpPlace(
    val id: String,
    val name: String,
    val type: PlaceType,
    val lat: Double,
    val lon: Double,
    val address: String? = null,
    val phone: String? = null,
    /** Raw OpenStreetMap opening_hours value, e.g. "Mo-Fr 08:00-16:00" or "24/7". */
    val openingHours: String? = null,
)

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
    fun parseContacts(text: String): HelpContacts = json.decodeFromString(HelpContacts.serializer(), text)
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
