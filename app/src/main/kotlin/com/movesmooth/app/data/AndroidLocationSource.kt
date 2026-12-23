package com.movesmooth.app.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import com.movesmooth.core.model.GeoPoint
import com.movesmooth.core.port.LocationSource
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

fun Context.hasLocationPermission(): Boolean =
    listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION).any {
        ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
    }

/** Uses Android's own location service, so the app needs no Google Play library. */
class AndroidLocationSource(private val context: Context) : LocationSource {
    private val manager = context.getSystemService(LocationManager::class.java)

    @SuppressLint("MissingPermission") // Checked by hasLocationPermission.
    override fun locations(): Flow<GeoPoint> = callbackFlow {
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                if (location.isUsable()) trySend(location.toPoint())
            }

            // Android 10 and older call these directly and crash if they are missing.
            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit

            @Deprecated("Only called on old Android versions")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        }
        if (context.hasLocationPermission()) {
            for (provider in usableProviders()) {
                manager.requestLocationUpdates(provider, INTERVAL_MS, MIN_MOVE_METERS, listener, Looper.getMainLooper())
            }
        }
        awaitClose { manager.removeUpdates(listener) }
    }

    @SuppressLint("MissingPermission")
    override suspend fun current(): GeoPoint? {
        if (!context.hasLocationPermission()) return null
        val recent = usableProviders().mapNotNull { manager.getLastKnownLocation(it) }.maxByOrNull { it.time }
        if (recent != null && System.currentTimeMillis() - recent.time < FRESH_MS) return recent.toPoint()
        return withTimeoutOrNull(FIX_TIMEOUT_MS) { locations().first() } ?: recent?.toPoint()
    }

    private fun usableProviders(): List<String> {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val wanted = if (fine) listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        else listOf(LocationManager.NETWORK_PROVIDER)
        return wanted.filter { it in manager.allProviders && manager.isProviderEnabled(it) }
    }

    /** Arrival is judged within about 60 m, so a vague fix would do more harm than good. */
    private fun Location.isUsable() = !hasAccuracy() || accuracy <= MAX_ERROR_METERS

    private fun Location.toPoint() = GeoPoint(latitude, longitude)

    private companion object {
        const val INTERVAL_MS = 10_000L
        const val MIN_MOVE_METERS = 15f
        const val MAX_ERROR_METERS = 150f
        const val FRESH_MS = 2 * 60_000L
        const val FIX_TIMEOUT_MS = 8_000L
    }
}
