package com.veila.help

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.veila.R
import com.veila.core.Coordinates
import com.veila.ui.AppScaffold
import com.veila.ui.BigBackButton
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.Marker

/** Only the nearest places get a pin, so the map stays readable. */
const val MAP_MAX_PINS = 50

/** OpenStreetMap view of the help places. Needs internet for tiles; the list does not. */
@Composable
fun HelpMapScreen(
    screenTitle: String,
    places: List<PlaceWithDistance>,
    myLocation: Coordinates?,
    fetched: String,
    selected: HelpPlace?,
    onSelect: (HelpPlace) -> Unit,
    onNavigate: (HelpPlace) -> Unit,
    onBack: () -> Unit,
    onQuickExit: () -> Unit,
) {
    val context = LocalContext.current
    val mapView = remember {
        Configuration.getInstance().apply {
            userAgentValue = context.packageName
            osmdroidBasePath = context.cacheDir
            osmdroidTileCache = context.cacheDir.resolve("tiles")
        }
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(16.0)
        }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer); mapView.onDetach() }
    }
    val youAreHere = stringResource(R.string.map_you_are_here)

    AppScaffold(screenTitle, onQuickExit) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            BigBackButton(stringResource(R.string.help_back_to_list), onBack)
        }
        Box(Modifier.fillMaxSize().clipToBounds()) {
            AndroidView(
                factory = { mapView },
                modifier = Modifier.fillMaxSize(),
                update = { map ->
                    map.overlays.clear()
                    // Required attribution for OpenStreetMap data.
                    map.overlays.add(CopyrightOverlay(map.context).apply { setAlignBottom(false); setAlignRight(true) })
                    places.take(MAP_MAX_PINS).forEach { item ->
                        map.overlays.add(Marker(map).apply {
                            position = GeoPoint(item.place.lat, item.place.lon)
                            title = item.place.nameEn?.let { "${item.place.name} · $it" } ?: item.place.name
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                            setOnMarkerClickListener { _, _ -> onSelect(item.place); true }
                        })
                    }
                    myLocation?.let {
                        map.overlays.add(Marker(map).apply {
                            position = GeoPoint(it.lat, it.lon)
                            title = youAreHere
                            icon = map.context.getDrawable(android.R.drawable.ic_menu_mylocation)
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                        })
                    }
                    val center = myLocation?.let { GeoPoint(it.lat, it.lon) }
                        ?: places.firstOrNull()?.let { GeoPoint(it.place.lat, it.place.lon) }
                    if (center != null && map.tag == null) {
                        map.controller.setCenter(center)
                        map.tag = "centered"
                    }
                    map.invalidate()
                },
            )
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(12.dp)) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (selected == null) {
                            Text(stringResource(R.string.map_hint, MAP_MAX_PINS), style = MaterialTheme.typography.bodySmall)
                            Text(
                                stringResource(R.string.help_fetched, fetched) + " · " + stringResource(R.string.help_not_verified),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        } else {
                            Text(selected.name, style = MaterialTheme.typography.titleMedium)
                            selected.nameEn?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                            Text(placeTypeLabel(selected.type), color = MaterialTheme.colorScheme.primary)
                            selected.address?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                            selected.openingHours?.let { Text(openingHoursText(it), style = MaterialTheme.typography.bodySmall) }
                            Button(onClick = { onNavigate(selected) }, modifier = Modifier.fillMaxWidth()) {
                                Text(stringResource(R.string.map_navigate))
                            }
                        }
                    }
                }
            }
        }
        }
    }
}
