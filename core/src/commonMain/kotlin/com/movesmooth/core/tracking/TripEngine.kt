package com.movesmooth.core.tracking

import com.movesmooth.core.model.EpochMillis
import com.movesmooth.core.model.Leg
import com.movesmooth.core.model.TravelMode
import com.movesmooth.core.model.TripPlan
import com.movesmooth.core.model.minutes

/**
 * The rules for moving through a trip. A pure function of (session, event), with no timers,
 * GPS or Android in it, so every rule can be unit tested and shared with iOS.
 */
class TripEngine {

    fun start(plan: TripPlan, now: EpochMillis) = TripSession(plan = plan, updatedAt = now)

    fun reduce(session: TripSession, event: TripEvent): TripSession {
        if (session.stage == Stage.ARRIVED) return session
        val next = when (event) {
            is TripEvent.Tick -> session
            is TripEvent.Moved -> onMoved(session, event)
            is TripEvent.StepDone -> stepDone(session, event.at)
            is TripEvent.Live -> onLive(session, event)
        }
        return checkDeparture(next, event.at).copy(updatedAt = event.at)
    }

    private fun onMoved(session: TripSession, event: TripEvent.Moved): TripSession {
        val leg = session.currentLeg
        val here = event.point
        val toEnd = here.metersTo(leg.to.point)
        val fromStart = here.metersTo(leg.from.point)
        val located = session.copy(lastLocation = here)
        return when (session.stage) {
            Stage.BEFORE_LEAVING, Stage.WAITING ->
                // Must have left the start and be closer to the end than the start is, so GPS
                // drift or a stroll in the wrong direction does not start the step.
                if (fromStart > departRadius(leg) && toEnd < leg.from.point.metersTo(leg.to.point)) {
                    moving(located, event.at)
                } else {
                    located
                }
            Stage.MOVING -> if (toEnd <= arriveRadius(leg)) finishLeg(located, event.at) else located
            Stage.ARRIVED -> located
        }
    }

    private fun stepDone(session: TripSession, now: EpochMillis): TripSession = when (session.stage) {
        Stage.BEFORE_LEAVING, Stage.WAITING -> moving(session, now)
        Stage.MOVING -> finishLeg(session, now)
        Stage.ARRIVED -> session
    }

    /** Setting off. Flexible legs re-time from now, so a late start shows up straight away. */
    private fun moving(session: TripSession, now: EpochMillis): TripSession {
        val leg = session.currentLeg
        val moved = session.copy(stage = Stage.MOVING)
        // Boarding settles any doubt about this leg, whatever the feed said.
        if (leg.hasTimetable) return retime(moved, session.legIndex, 0)
        return retime(moved, session.legIndex, now - leg.departAt)
    }

    private fun finishLeg(session: TripSession, now: EpochMillis): TripSession {
        val nextLeg = session.nextLeg ?: return session.copy(stage = Stage.ARRIVED, replanReason = null)
        val advanced = session.copy(
            legIndex = session.legIndex + 1,
            // A walk needs no waiting, so go straight into it.
            stage = if (nextLeg.mode == TravelMode.WALK) Stage.MOVING else Stage.WAITING,
        )
        if (nextLeg.hasTimetable) return retime(advanced, advanced.legIndex, 0)
        return retime(advanced, advanced.legIndex, now - nextLeg.departAt)
    }

    private fun onLive(session: TripSession, event: TripEvent.Live): TripSession {
        val index = session.plan.legs.indexOfFirst { it.id == event.update.legId }
        if (index < session.legIndex) return session
        return when (val update = event.update) {
            is LiveUpdate.Cancelled ->
                retime(session.copy(cancelledLegIds = session.cancelledLegIds + update.legId), session.legIndex, 0)
            is LiveUpdate.Delay -> onDelay(session, index, update.minutes)
        }
    }

    private fun onDelay(session: TripSession, index: Int, minutesLate: Int): TripSession {
        val legId = session.plan.legs[index].id
        val changeMs = (minutesLate - (session.delays[legId] ?: 0)).minutes
        if (changeMs == 0L) return session
        val delayed = retime(session.copy(delays = session.delays + (legId to minutesLate)), index, changeMs)
        if (session.stage != Stage.BEFORE_LEAVING) return delayed

        // The first train is late, so there is time to spare at home. Late trains can make time
        // back up, so keep a few minutes in hand and never ask anyone to leave earlier than planned.
        val firstTimed = session.plan.legs.indexOfFirst { it.hasTimetable }
        if (index != firstTimed || firstTimed == 0) return delayed
        val before = usableDelay(session.delays[legId] ?: 0)
        val shift = (usableDelay(minutesLate) - before).minutes
        return delayed.withLegs { i, leg -> if (i < firstTimed) leg.shiftedBy(shift) else leg }
    }

    private fun usableDelay(minutesLate: Int) = (minutesLate - DELAY_SAFETY_MINUTES).coerceAtLeast(0)

    /**
     * Shifts leg [index] by [ms] and carries the effect forward: flexible legs follow on,
     * and a timetabled leg that can no longer be reached flags a missed connection.
     */
    private fun retime(session: TripSession, index: Int, ms: Long): TripSession {
        val legs = session.plan.legs.toMutableList()
        legs[index] = legs[index].shiftedBy(ms)
        var missed = false
        for (i in index + 1..legs.lastIndex) {
            val readyAt = legs[i - 1].arriveAt + MIN_CHANGE_MINUTES.minutes
            val leg = legs[i]
            if (!leg.hasTimetable) {
                legs[i] = leg.shiftedBy(readyAt - leg.departAt)
            } else if (leg.departAt < readyAt) {
                missed = true
                break
            }
        }
        val reason = when {
            session.hasCancelledLegAhead() -> ReplanReason.CANCELLED
            missed -> ReplanReason.MISSED_CONNECTION
            else -> null
        }
        return session.copy(plan = session.plan.copy(legs = legs), replanReason = reason)
    }

    private fun TripSession.hasCancelledLegAhead(): Boolean {
        val firstOpen = if (stage == Stage.MOVING) legIndex + 1 else legIndex
        return plan.legs.drop(firstOpen).any { it.id in cancelledLegIds }
    }

    /** Catches time passing with nothing happening, both at home and on the platform. */
    private fun checkDeparture(session: TripSession, now: EpochMillis): TripSession {
        val leg = session.currentLeg
        if (session.stage == Stage.BEFORE_LEAVING && !leg.hasTimetable && now > leg.departAt) {
            // If leaving right now would already miss the train, say so instead of sending them out.
            val projected = retime(session, session.legIndex, now - leg.departAt)
            return session.copy(replanReason = projected.replanReason)
        }
        val overdue = session.stage != Stage.MOVING && leg.hasTimetable &&
            now > leg.departAt + MISSED_AFTER_MINUTES.minutes
        return if (overdue && session.replanReason == null) session.copy(replanReason = ReplanReason.MISSED_DEPARTURE) else session
    }

    private fun TripSession.withLegs(change: (Int, Leg) -> Leg) =
        copy(plan = plan.copy(legs = plan.legs.mapIndexed(change)))

    private fun departRadius(leg: Leg) = if (leg.mode.isTransit) 400.0 else 120.0

    private fun arriveRadius(leg: Leg) = when (leg.mode) {
        TravelMode.WALK -> 60.0
        TravelMode.RIDE_HAIL, TravelMode.DRIVE -> 120.0
        else -> 200.0
    }

    companion object {
        const val DELAY_SAFETY_MINUTES = 3
        const val MIN_CHANGE_MINUTES = 2
        const val MISSED_AFTER_MINUTES = 5
    }
}

/** Straight-line metres left in the current leg, when the location is known. */
fun TripSession.metersToLegEnd(): Double? = lastLocation?.metersTo(currentLeg.to.point)
