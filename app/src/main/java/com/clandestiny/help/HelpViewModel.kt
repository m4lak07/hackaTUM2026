package com.clandestiny.help

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.clandestiny.core.Coordinates
import com.clandestiny.core.LocationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/** Help locations bundled from OpenStreetMap. Works fully offline. */
class HelpViewModel(private val app: Application) : AndroidViewModel(app) {
    var attribution by mutableStateOf("")
        private set
    var fetched by mutableStateOf("")
        private set
    var places by mutableStateOf<List<PlaceWithDistance>>(emptyList())
        private set
    var myLocation by mutableStateOf<Coordinates?>(null)
        private set
    var locating by mutableStateOf(false)
        private set
    var selected by mutableStateOf<HelpPlace?>(null)
        private set

    fun select(place: HelpPlace?) { selected = place }

    private var raw: List<HelpPlace> = emptyList()

    init {
        viewModelScope.launch {
            val data = withContext(Dispatchers.IO) {
                HelpData.parse(app.assets.open("help_locations.json").bufferedReader().use { it.readText() })
            }
            attribution = data.attribution
            fetched = data.fetched
            raw = data.places
            resort()
            refreshLocation()
        }
    }

    fun hasLocationPermission(): Boolean = LocationHelper.hasPermission(app)

    /** Re-sorts by distance if a location can be found; the list stays usable either way. */
    fun refreshLocation() {
        if (!hasLocationPermission() || locating) return
        locating = true
        viewModelScope.launch {
            LocationHelper.current(app)?.let { myLocation = it }
            locating = false
            resort()
        }
    }

    private fun resort() {
        places = sortPlaces(raw, myLocation?.lat, myLocation?.lon)
    }

    fun dialIntent(place: HelpPlace): Intent? =
        place.phone?.let { Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(it))) }

    /** Opens the phone's maps app at the place, from where the user can start navigation. */
    fun mapsIntent(place: HelpPlace): Intent {
        val lat = String.format(Locale.US, "%.6f", place.lat)
        val lon = String.format(Locale.US, "%.6f", place.lon)
        return Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lon?q=$lat,$lon(" + Uri.encode(place.name) + ")"))
    }
}

fun formatDistance(meters: Double): String =
    if (meters < 1000) "${(meters / 10).toInt() * 10} m" else String.format(Locale.getDefault(), "%.1f km", meters / 1000)
