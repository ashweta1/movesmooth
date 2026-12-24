package com.movesmooth.core.model

import kotlinx.serialization.Serializable
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

@Serializable
data class GeoPoint(val lat: Double, val lng: Double) {

    /** Straight-line distance in metres (haversine). */
    fun metersTo(other: GeoPoint): Double {
        val dLat = (other.lat - lat).toRadians()
        val dLng = (other.lng - lng).toRadians()
        val a = sin(dLat / 2).pow(2) +
            cos(lat.toRadians()) * cos(other.lat.toRadians()) * sin(dLng / 2).pow(2)
        return 2 * EARTH_RADIUS_M * asin(sqrt(a))
    }

    private fun Double.toRadians() = this * PI / 180

    private companion object {
        const val EARTH_RADIUS_M = 6_371_000.0
    }
}

@Serializable
data class Place(
    val name: String,
    val address: String,
    val point: GeoPoint,
)
