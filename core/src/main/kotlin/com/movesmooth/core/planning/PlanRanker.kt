package com.movesmooth.core.planning

import com.movesmooth.core.model.PlanTag
import com.movesmooth.core.model.Priority
import com.movesmooth.core.model.RankedPlan
import com.movesmooth.core.model.TripPlan
import com.movesmooth.core.model.TripRequest
import com.movesmooth.core.model.TripTime
import com.movesmooth.core.model.minutesUntil

/**
 * Scores every plan in one currency, "effective minutes", then keeps a short varied list.
 * Lower is better. Weights live in [Weights] so they are easy to tune.
 */
class PlanRanker(private val maxOptions: Int = 4) {

    data class Weights(
        /** How many dollars an hour of travel time is worth. */
        val dollarsPerHour: Double,
        val minutesPerChange: Double,
        /** Extra cost of a minute on foot, on top of the minute itself. */
        val walkPenalty: Double,
    )

    fun rank(request: TripRequest, candidates: List<TripPlan>): List<RankedPlan> {
        val usable = candidates.distinctBy { it.id }.filterNot { plan ->
            candidates.any { other -> other.dominates(plan, request) }
        }
        if (usable.isEmpty()) return emptyList()

        fun bestFor(priority: Priority) = usable.minBy { score(it, request, WEIGHTS.getValue(priority)) }
        val tagged = linkedMapOf<TripPlan, MutableSet<PlanTag>>()
        fun tag(plan: TripPlan, tag: PlanTag) = tagged.getOrPut(plan) { mutableSetOf() }.add(tag)

        tag(bestFor(Priority.BALANCED), PlanTag.BEST_BALANCE)
        tag(usable.minBy { minutes(it, request) }, PlanTag.FASTEST)
        tag(usable.minBy { it.price.midCents }, PlanTag.CHEAPEST)
        tag(bestFor(Priority.EASIEST), PlanTag.EASIEST)

        val weights = WEIGHTS.getValue(request.preferences.priority)
        // Fill the remaining slots with plans that travel differently, not near copies.
        val shapes = tagged.keys.map { it.shape() }.toMutableSet()
        val filler = usable.sortedBy { score(it, request, weights) }.filter { shapes.add(it.shape()) }
        return (tagged.keys + filler)
            .take(maxOptions)
            .sortedWith(compareByDescending<TripPlan> { leadTag(request.preferences.priority) in tagged[it].orEmpty() }
                .thenBy { score(it, request, weights) })
            .map { RankedPlan(it, tagged[it].orEmpty()) }
    }

    internal fun score(plan: TripPlan, request: TripRequest, w: Weights): Double {
        val costAsMinutes = plan.price.midCents / 100.0 / w.dollarsPerHour * 60
        return minutes(plan, request) + costAsMinutes +
            plan.changes * w.minutesPerChange + plan.walkMinutes * w.walkPenalty
    }

    /** Leaving now, what matters is when you arrive, so waiting at home counts too. */
    private fun minutes(plan: TripPlan, request: TripRequest): Int = when (val t = request.time) {
        is TripTime.LeaveAt -> t.at.minutesUntil(plan.arriveAt)
        is TripTime.ArriveBy -> plan.leaveAt.minutesUntil(t.at)
    }

    /** At least as good on every measure and strictly better on one. */
    private fun TripPlan.dominates(other: TripPlan, request: TripRequest): Boolean {
        val mine = listOf(minutes(this, request), price.midCents, changes, walkMinutes)
        val theirs = listOf(minutes(other, request), other.price.midCents, other.changes, other.walkMinutes)
        return mine.zip(theirs).all { (a, b) -> a <= b } && mine != theirs
    }

    private fun TripPlan.shape() = legs.map { it.mode }

    private fun leadTag(priority: Priority) = when (priority) {
        Priority.BALANCED -> PlanTag.BEST_BALANCE
        Priority.FASTEST -> PlanTag.FASTEST
        Priority.CHEAPEST -> PlanTag.CHEAPEST
        Priority.EASIEST -> PlanTag.EASIEST
    }

    companion object {
        val WEIGHTS = mapOf(
            Priority.BALANCED to Weights(dollarsPerHour = 30.0, minutesPerChange = 6.0, walkPenalty = 0.5),
            Priority.FASTEST to Weights(dollarsPerHour = 120.0, minutesPerChange = 2.0, walkPenalty = 0.1),
            Priority.CHEAPEST to Weights(dollarsPerHour = 6.0, minutesPerChange = 3.0, walkPenalty = 0.2),
            Priority.EASIEST to Weights(dollarsPerHour = 90.0, minutesPerChange = 20.0, walkPenalty = 1.0),
        )
    }
}
