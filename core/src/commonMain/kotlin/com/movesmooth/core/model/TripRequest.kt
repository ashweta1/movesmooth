package com.movesmooth.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class Priority { BALANCED, FASTEST, CHEAPEST, EASIEST }

@Serializable
data class TravelPreferences(
    val allowedModes: Set<TravelMode> = TravelMode.entries.toSet() - TravelMode.DRIVE,
    val priority: Priority = Priority.BALANCED,
    /** Longest single walk the traveller accepts. */
    val maxWalkMinutes: Int = 20,
)

sealed interface TripTime {
    data class LeaveAt(val at: EpochMillis) : TripTime
    data class ArriveBy(val at: EpochMillis) : TripTime
}

data class TripRequest(
    val origin: Place,
    val destination: Place,
    val time: TripTime,
    val now: EpochMillis,
    val preferences: TravelPreferences,
)

/** Why an option is worth looking at. */
enum class PlanTag { BEST_BALANCE, FASTEST, CHEAPEST, EASIEST }

data class RankedPlan(val plan: TripPlan, val tags: Set<PlanTag>)
