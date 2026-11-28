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

/** A contact ready to show, in the user's language. */
data class ContactUi(val id: String, val name: String, val phone: String?, val url: String?, val hours: String?, val description: String)

/** Help by category: bundled OpenStreetMap places plus verified contacts. Works fully offline. */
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

    private var allPlaces: List<HelpPlace> = emptyList()
    private var allContacts: List<HelpContact> = emptyList()

    init {
        viewModelScope.launch {
            val (data, contactData) = withContext(Dispatchers.IO) {
                HelpData.parse(asset("help_locations.json")) to HelpData.parseContacts(asset("help_contacts.json"))
            }
            attribution = data.attribution
            fetched = data.fetched
            allPlaces = data.places
            allContacts = contactData.contacts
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
        places = if (c.showsPlaces) sortPlaces(allPlaces.filter { it.type.category == c }, myLocation?.lat, myLocation?.lon)
        else emptyList()
        val german = Locale.getDefault().language == "de"
        contacts = allContacts.filter { c in it.categories }.map {
            ContactUi(
                it.id, it.name, it.phone, it.url,
                if (german) it.hoursDe else it.hoursEn,
                if (german) it.descriptionDe else it.descriptionEn,
            )
        }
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
