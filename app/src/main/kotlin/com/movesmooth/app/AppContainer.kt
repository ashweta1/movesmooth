package com.movesmooth.app

import android.content.Context
import com.movesmooth.app.data.AndroidLocationSource
import com.movesmooth.app.data.AndroidPlaceSearch
import com.movesmooth.app.data.PrefsTripStore
import com.movesmooth.app.data.SettingsStore
import com.movesmooth.app.data.SystemClock
import com.movesmooth.app.data.UrlConnectionHttp
import com.movesmooth.app.trip.LeaveAlarms
import com.movesmooth.app.trip.TripTracker
import com.movesmooth.core.booking.RideProvider
import com.movesmooth.core.booking.UberHandoffProvider
import com.movesmooth.core.booking.WaymoHandoffProvider
import com.movesmooth.core.planning.TripSearch
import com.movesmooth.core.port.Clock
import com.movesmooth.core.port.LocationSource
import com.movesmooth.core.port.PlaceSearch
import com.movesmooth.core.sample.SampleLiveFeed

/**
 * The one place where interfaces meet implementations.
 *
 * Delays are still simulated. To connect a real feed, replace [liveFeed] here.
 */
class AppContainer(context: Context) {
    private val app = context.applicationContext

    val clock: Clock = SystemClock
    val settings = SettingsStore(app)
    val location: LocationSource = AndroidLocationSource(app)
    val places: PlaceSearch = AndroidPlaceSearch(app)

    val search = TripSearch(UrlConnectionHttp())
    val liveFeed = SampleLiveFeed()

    private val rideProviders: List<RideProvider> =
        listOf(UberHandoffProvider(BuildConfig.UBER_CLIENT_ID), WaymoHandoffProvider())

    /**
     * Only the provider chosen in Settings is ever used or shown on a trip. Uber's API terms
     * bar showing it next to competitors, so don't turn this into a side-by-side comparison.
     */
    fun rideProvider(): RideProvider = rideProviders.first { it.id == settings.current.value.rideApp }

    val tracker = TripTracker(
        store = PrefsTripStore(app),
        location = location,
        liveFeed = liveFeed,
        clock = clock,
        alarms = LeaveAlarms(app),
    )
}
