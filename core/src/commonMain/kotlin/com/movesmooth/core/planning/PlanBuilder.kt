package com.movesmooth.core.planning

import com.movesmooth.core.model.EpochMillis
import com.movesmooth.core.model.GeoPoint
import com.movesmooth.core.model.Leg
import com.movesmooth.core.model.TripPlan
import com.movesmooth.core.model.TripRequest
import com.movesmooth.core.model.TripTime
import com.movesmooth.core.model.minutes

/** Turns a time you are ready into a timed leg. Null means no service from then on. */
fun interface LegFactory {
    fun legFrom(readyAt: EpochMillis): Leg?
}

/** Strings legs together in time, leaving as late as possible without missing anything. */
class PlanBuilder(private val transferBufferMinutes: Int = 4) {

    fun build(request: TripRequest, chain: List<LegFactory>): TripPlan? = when (val time = request.time) {
        is TripTime.LeaveAt -> forward(request, chain, maxOf(time.at, request.now))
        is TripTime.ArriveBy -> latestArrivingBy(request, chain, time.at)
    }

    private fun latestArrivingBy(request: TripRequest, chain: List<LegFactory>, deadline: EpochMillis): TripPlan? {
        var start = deadline - 10.minutes
        while (start >= request.now && start >= deadline - MAX_LOOKBACK_MINUTES.minutes) {
            val plan = forward(request, chain, start)
            if (plan != null && plan.arriveAt <= deadline) return plan
            start -= 5.minutes
        }
        return null
    }

    private fun forward(request: TripRequest, chain: List<LegFactory>, startAt: EpochMillis): TripPlan? {
        val legs = mutableListOf<Leg>()
        var readyAt = startAt
        for (factory in chain) {
            val leg = factory.legFrom(readyAt) ?: return null
            legs += leg.copy(id = "leg-${legs.size}")
            readyAt = leg.arriveAt + bufferAfter(leg)
        }
        if (legs.isEmpty()) return null
        val timed = leaveLater(legs)
        return TripPlan(
            id = timed.joinToString(">") { "${it.mode}:${it.line.orEmpty()}:${it.from.name}" } + "@${timed.first().departAt}",
            origin = request.origin,
            destination = request.destination,
            legs = timed,
        )
    }

    /** Moves the flexible legs before the first timetabled one later, so waiting happens at home. */
    private fun leaveLater(legs: List<Leg>): List<Leg> {
        val firstTimed = legs.indexOfFirst { it.hasTimetable }
        if (firstTimed <= 0) return legs
        val lastFlexible = legs[firstTimed - 1]
        val slack = legs[firstTimed].departAt - transferBufferMinutes.minutes - lastFlexible.arriveAt
        if (slack <= 0) return legs
        return legs.mapIndexed { i, leg -> if (i < firstTimed) leg.shiftedBy(slack) else leg }
    }

    private fun bufferAfter(leg: Leg): Long = when {
        leg.mode.isTransit -> 2.minutes
        else -> transferBufferMinutes.minutes
    }

    private companion object {
        const val MAX_LOOKBACK_MINUTES = 360
    }
}

/** Street distance is roughly a third longer than the straight line. */
internal fun GeoPoint.streetMetersTo(other: GeoPoint): Int = (metersTo(other) * 1.3).toInt()
