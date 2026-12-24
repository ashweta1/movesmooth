package com.movesmooth.core.tracking

import com.movesmooth.core.model.EpochMillis
import com.movesmooth.core.model.GeoPoint
import com.movesmooth.core.model.Leg
import com.movesmooth.core.model.TripPlan
import kotlinx.serialization.Serializable

@Serializable
enum class Stage {
    /** Still at the starting point, waiting for the time to go. */
    BEFORE_LEAVING,

    /** At the pickup point, stop or platform for the current leg. */
    WAITING,

    /** On the move in the current leg. */
    MOVING,
    ARRIVED,
}

@Serializable
enum class ReplanReason { CANCELLED, MISSED_CONNECTION, MISSED_DEPARTURE }

/** Everything about a trip in progress. Immutable: [TripEngine] returns a new one for each event. */
@Serializable
data class TripSession(
    val plan: TripPlan,
    val stage: Stage = Stage.BEFORE_LEAVING,
    val legIndex: Int = 0,
    /** Minutes late, by leg id, from the latest live data. */
    val delays: Map<String, Int> = emptyMap(),
    val cancelledLegIds: Set<String> = emptySet(),
    val replanReason: ReplanReason? = null,
    val lastLocation: GeoPoint? = null,
    val updatedAt: EpochMillis = 0,
) {
    val currentLeg: Leg get() = plan.legs[legIndex]
    val nextLeg: Leg? get() = plan.legs.getOrNull(legIndex + 1)
    val remainingLegs: List<Leg> get() = plan.legs.drop(legIndex + 1)
}

sealed interface TripEvent {
    val at: EpochMillis

    data class Tick(override val at: EpochMillis) : TripEvent
    data class Moved(override val at: EpochMillis, val point: GeoPoint) : TripEvent

    /** The traveller pressed the main button: "I've left", "I'm on board", "I've arrived". */
    data class StepDone(override val at: EpochMillis) : TripEvent
    data class Live(override val at: EpochMillis, val update: LiveUpdate) : TripEvent
}

sealed interface LiveUpdate {
    val legId: String

    /** Total lateness against the original timetable, not an increment. */
    data class Delay(override val legId: String, val minutes: Int) : LiveUpdate
    data class Cancelled(override val legId: String) : LiveUpdate
}
