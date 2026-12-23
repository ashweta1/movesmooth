package com.movesmooth.app.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.movesmooth.core.booking.Handoff
import com.movesmooth.core.model.Leg
import com.movesmooth.core.model.TravelMode

/** Opens other apps. Each function returns false if nothing on the phone could handle it. */
class ExternalApps(private val context: Context) {

    fun openRide(handoff: Handoff): Boolean = when (handoff) {
        is Handoff.Link -> openUrl(handoff.url)
        is Handoff.OpenApp -> openPackage(handoff.androidPackage) || openUrl(handoff.fallbackUrl)
    }

    /** Google Maps link format: https://developers.google.com/maps/documentation/urls/get-started */
    fun openDirections(leg: Leg): Boolean {
        val mode = when (leg.mode) {
            TravelMode.WALK -> "walking"
            TravelMode.RIDE_HAIL, TravelMode.DRIVE -> "driving"
            else -> "transit"
        }
        val to = leg.to.point
        return openUrl("https://www.google.com/maps/dir/?api=1&destination=${to.lat}%2C${to.lng}&travelmode=$mode")
    }

    fun openWallet(): Boolean = openPackage(GOOGLE_WALLET) || openUrl("https://wallet.google.com/")

    private fun openPackage(name: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(name) ?: return false
        return start(intent)
    }

    private fun openUrl(url: String) = start(Intent(Intent.ACTION_VIEW, Uri.parse(url)))

    private fun start(intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: ActivityNotFoundException) {
        false
    }

    private companion object {
        const val GOOGLE_WALLET = "com.google.android.apps.walletnfcrel"
    }
}
