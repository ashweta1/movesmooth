package com.movesmooth.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class TravelMode {
    WALK, RIDE_HAIL, TRAIN, METRO, BUS, DRIVE;

    val isTransit: Boolean get() = this == TRAIN || this == METRO || this == BUS
}

/** How the traveller pays for a leg. Drives the hint and the button shown in the app. */
@Serializable
enum class Payment { NONE, TAP_ON_AND_OFF, TAP_ON, IN_RIDE_APP }

/** One continuous move by one mode, from one place to another. */
@Serializable
data class Leg(
    val id: String,
    val mode: TravelMode,
    val from: Place,
    val to: Place,
    val departAt: EpochMillis,
    val arriveAt: EpochMillis,
    val price: PriceRange = PriceRange.FREE,
    val payment: Payment = Payment.NONE,
    /** "Caltrain Local", "BART". Null for walking, driving and ride-hail. */
    val line: String? = null,
    /** Direction shown on the platform sign, such as "Northbound to San Francisco". */
    val headsign: String? = null,
    val distanceMeters: Int = 0,
    /** Runs often enough to just turn up, so the times are typical rather than a set departure. */
    val isFrequent: Boolean = false,
    /** True when times come from built-in sample data, not a published or live timetable. */
    val isSampleData: Boolean = false,
) {
    val durationMinutes: Int get() = departAt.minutesUntil(arriveAt)

    /** True when the vehicle leaves at a set time, with or without the traveller. */
    val hasTimetable: Boolean get() = mode.isTransit && !isFrequent

    fun shiftedBy(ms: Long): Leg = copy(departAt = departAt + ms, arriveAt = arriveAt + ms)
}

@Serializable
data class TripPlan(
    val id: String,
    val origin: Place,
    val destination: Place,
    val legs: List<Leg>,
) {
    init {
        require(legs.isNotEmpty()) { "A plan needs at least one leg" }
    }

    val leaveAt: EpochMillis get() = legs.first().departAt
    val arriveAt: EpochMillis get() = legs.last().arriveAt
    val durationMinutes: Int get() = leaveAt.minutesUntil(arriveAt)
    val price: PriceRange get() = legs.fold(PriceRange.FREE) { sum, leg -> sum + leg.price }
    val walkMinutes: Int get() = legs.filter { it.mode == TravelMode.WALK }.sumOf { it.durationMinutes }

    /** Vehicles boarded after the first. Walking between them is not a change. */
    val changes: Int get() = (legs.count { it.mode != TravelMode.WALK } - 1).coerceAtLeast(0)
    val hasSampleData: Boolean get() = legs.any { it.isSampleData }
}
