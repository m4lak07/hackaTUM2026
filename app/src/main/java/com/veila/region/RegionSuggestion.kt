package com.veila.region

import com.veila.help.distanceMeters

/** The region whose anchor city is closest to the given coordinates. */
fun nearestRegion(lat: Double, lon: Double): Region =
    Region.entries.minBy { distanceMeters(lat, lon, it.anchorLat, it.anchorLon) }

/** A manual choice always wins; a suggestion only ever fills in when nothing is chosen yet. */
fun resolveRegion(manual: Region?, suggested: Region?): Region? = manual ?: suggested
