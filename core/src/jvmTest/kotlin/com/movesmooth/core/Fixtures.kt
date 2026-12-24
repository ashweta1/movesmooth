package com.movesmooth.core

import com.movesmooth.core.model.*
import com.movesmooth.core.sample.SampleNetwork

/** 9:00 on Wednesday 23 December 2026 in San Francisco. */
const val NOW: EpochMillis = 1_798_045_200_000L

val HOME = Place("Home", "Near Downtown Palo Alto", GeoPoint(37.4300, -122.1500))
val DANDELION = SampleNetwork.places.first()

fun request(
    time: TripTime = TripTime.LeaveAt(NOW),
    modes: Set<TravelMode> = TravelMode.entries.toSet() - TravelMode.DRIVE,
    priority: Priority = Priority.BALANCED,
    from: Place = HOME,
    to: Place = DANDELION,
) = TripRequest(from, to, time, NOW, TravelPreferences(modes, priority))

/** Ride 9:00-9:15, train 9:20-10:00, walk 10:02-10:12. */
fun rideTrainWalk(): TripPlan {
    val board = SampleNetwork.caltrain.stations.first { it.place.name.startsWith("Palo Alto") }.place
    val alight = SampleNetwork.caltrain.stations.first().place
    return TripPlan(
        "test", HOME, DANDELION,
        listOf(
            Leg("ride", TravelMode.RIDE_HAIL, HOME, board, NOW, NOW + 15.minutes, payment = Payment.IN_RIDE_APP),
            Leg("train", TravelMode.TRAIN, board, alight, NOW + 20.minutes, NOW + 60.minutes, payment = Payment.TAP_ON_AND_OFF, line = "Caltrain"),
            Leg("walk", TravelMode.WALK, alight, DANDELION, NOW + 62.minutes, NOW + 72.minutes),
        ),
    )
}
