package com.movesmooth.app.data

import android.content.Context
import android.location.Address
import android.location.Geocoder
import com.movesmooth.core.model.GeoPoint
import com.movesmooth.core.model.Place
import com.movesmooth.core.port.PlaceSearch
import com.movesmooth.core.sample.SampleNetwork
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Address lookup through the phone's built-in geocoder, with the sample places mixed in.
 * It handles addresses well and business names less well. A places service can replace it later.
 */
class AndroidPlaceSearch(private val context: Context) : PlaceSearch {

    override suspend fun search(query: String, near: GeoPoint?): List<Place> {
        val text = query.trim()
        if (text.length < 2) return emptyList()
        val known = SampleNetwork.places.filter { it.name.contains(text, ignoreCase = true) || it.address.contains(text, ignoreCase = true) }
        val found = geocode {
            // Results are limited to the Bay Area, because that is all the sample network covers.
            getFromLocationName(text, 5, 36.9, -123.1, 38.4, -121.5)
        }.map { it.toPlace() }
        return (known + found).distinctBy { it.name to it.address }.take(6)
    }

    override suspend fun describe(point: GeoPoint): Place {
        val address = geocode { getFromLocation(point.lat, point.lng, 1) }.firstOrNull()
        return Place("Current location", address?.line().orEmpty(), point)
    }

    @Suppress("DEPRECATION") // The replacement needs Android 13. This runs off the main thread, as required.
    private suspend fun geocode(call: Geocoder.() -> List<Address>?): List<Address> = withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) emptyList()
        else runCatching { Geocoder(context).call() }.getOrNull().orEmpty()
    }

    private fun Address.toPlace(): Place {
        val name = featureName?.takeIf { f -> f.any { it.isLetter() } }
            ?: listOfNotNull(subThoroughfare, thoroughfare).joinToString(" ").ifBlank { line() }
        return Place(name, line(), GeoPoint(latitude, longitude))
    }

    private fun Address.line(): String = if (maxAddressLineIndex >= 0) getAddressLine(0).orEmpty() else locality.orEmpty()
}
