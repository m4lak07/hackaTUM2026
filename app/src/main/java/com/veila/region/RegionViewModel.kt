package com.veila.region

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.veila.core.Settings

/** The chosen place and the 18+ photo confirmation. Shared across every entry screen. */
class RegionViewModel(app: Application) : AndroidViewModel(app) {
    private val settings = Settings(app)

    var region by mutableStateOf(regionOfCode(settings.regionName))
        private set
    var adultConfirmed by mutableStateOf(settings.adultConfirmed)
        private set

    fun choose(id: Region) {
        settings.regionName = id.code
        region = id
    }

    fun confirmAdult(yes: Boolean) {
        settings.adultConfirmed = yes
        adultConfirmed = yes
    }
}
