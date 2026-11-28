package com.veila.help

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.veila.core.Coordinates
import com.veila.core.LocationHelper
import com.veila.region.Region
import com.veila.region.RegionNumber
import com.veila.region.RegionNumbers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/** A region number ready to show as a Help contact. */
data class ContactUi(val id: String, val name: String, val phone: String?, val description: String)

/** Help by category: bundled OpenStreetMap places for the chosen region, plus its phone numbers.
 *  Works fully offline. */
class HelpViewModel(private val app: Application) : AndroidViewModel(app) {
    var attribution by mutableStateOf("")
        private set
    var fetched by mutableStateOf("")
        private set
    var category by mutableStateOf(HelpCategory.POLICE)
        private set
    /** Places of the current category, nearest first when location is known. */
    var places by mutableStateOf<List<PlaceWithDistance>>(emptyList())
        private set
    var contacts by mutableStateOf<List<ContactUi>>(emptyList())
        private set
    var myLocation by mutableStateOf<Coordinates?>(null)
        private set
    var locating by mutableStateOf(false)
        private set
    var selected by mutableStateOf<HelpPlace?>(null)
        private set
    /** The user's sort choice. Distance order needs a known location; until then places stay A-Z. */
    var sortMode by mutableStateOf(SortMode.DISTANCE)
        private set

    /** True when the list is actually in distance order right now. */
    val sortedByDistance: Boolean get() = sortMode == SortMode.DISTANCE && myLocation != null

    fun sortByName() {
        sortMode = SortMode.NAME
        refresh()
    }

    /** Distance order; the screen asks for location permission first if needed. */
    fun sortByDistance() {
        sortMode = SortMode.DISTANCE
        refresh()
        refreshLocation()
    }

    private var allPlaces: List<HelpPlace> = emptyList()
    private var allNumbers: List<RegionNumber> = emptyList()
    private var loadedRegion: Region? = null

    /** Loads this region's OSM places and phone numbers, once per region. */
    fun load(region: Region?) {
        if (region == null || region == loadedRegion) return
        loadedRegion = region
        viewModelScope.launch {
            val data = withContext(Dispatchers.IO) { HelpData.parse(asset("help_locations_${region.code}.json")) }
            attribution = data.attribution
            fetched = data.fetched
            allPlaces = data.places
            allNumbers = RegionNumbers.of(region)
            refresh()
            refreshLocation()
        }
    }

    private fun asset(name: String) = app.assets.open(name).bufferedReader().use { it.readText() }

    fun open(c: HelpCategory) {
        category = c
        selected = null
        refresh()
        if (c.showsPlaces) refreshLocation()
    }

    fun select(place: HelpPlace?) { selected = place }

    fun hasLocationPermission(): Boolean = LocationHelper.hasPermission(app)

    /** Re-sorts by distance if a location can be found; the list stays usable either way. */
    fun refreshLocation() {
        if (!hasLocationPermission() || locating) return
        locating = true
        viewModelScope.launch {
            LocationHelper.current(app)?.let { myLocation = it }
            locating = false
            refresh()
        }
    }

    private fun refresh() {
        val c = category
        // Distances are shown whenever the location is known, even in A-Z order.
        val withDistance = sortPlaces(allPlaces.filter { it.type.category == c }, myLocation?.lat, myLocation?.lon)
        places = when {
            !c.showsPlaces -> emptyList()
            sortMode == SortMode.NAME -> withDistance.sortedBy { it.place.name }
            else -> withDistance
        }
        contacts = allNumbers.filter { c in it.categories }.map { ContactUi(it.label, it.label, it.number, it.note ?: "") }
    }

    fun dialIntent(phone: String): Intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(phone)))

    fun webIntent(url: String): Intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))

    /** Opens the phone's maps app at the place, from where the user can start navigation. */
    fun mapsIntent(place: HelpPlace): Intent {
        val lat = String.format(Locale.US, "%.6f", place.lat)
        val lon = String.format(Locale.US, "%.6f", place.lon)
        return Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lon?q=$lat,$lon(" + Uri.encode(place.name) + ")"))
    }
}

fun formatDistance(meters: Double): String =
    if (meters < 1000) "${(meters / 10).toInt() * 10} m" else String.format(Locale.getDefault(), "%.1f km", meters / 1000)

enum class SortMode { NAME, DISTANCE }
