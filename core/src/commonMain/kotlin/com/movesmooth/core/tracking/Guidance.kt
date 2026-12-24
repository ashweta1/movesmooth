package com.movesmooth.core.tracking

import com.movesmooth.core.model.EpochMillis
import com.movesmooth.core.model.Leg
import com.movesmooth.core.model.Payment
import com.movesmooth.core.model.TravelMode
import com.movesmooth.core.model.minutesUntil

/** What to do now. The app turns this into words; keeping it as data lets iOS and tests share it. */
data class Guidance(
    val instruction: Instruction,
    val urgency: Urgency,
    /** The time that matters for this step: leave by, departs at, or arrives at. */
    val keyTime: EpochMillis,
    val minutesLeft: Int,
    val action: PrimaryAction?,
)

enum class Instruction {
    GET_READY, LEAVE_NOW, WALK, ORDER_RIDE, IN_RIDE, WAIT_FOR_TRANSIT, STAY_ON_BOARD, GET_OFF_NEXT, DRIVE, ARRIVED
}

enum class Urgency { CALM, SOON, NOW }

/** The helpful thing the app can open for this step. Moving on is always a separate button. */
enum class PrimaryAction { ORDER_RIDE, OPEN_DIRECTIONS, OPEN_WALLET }

object Guide {
    private const val SOON_MINUTES = 10
    private const val GET_OFF_MINUTES = 3
    private const val GET_OFF_METERS = 2_500.0
    private const val GET_OFF_SHARE = 0.25

    fun guidanceFor(session: TripSession, now: EpochMillis): Guidance {
        val leg = session.currentLeg
        return when (session.stage) {
            Stage.ARRIVED -> Guidance(Instruction.ARRIVED, Urgency.CALM, session.updatedAt, 0, null)
            Stage.BEFORE_LEAVING -> {
                val left = now.minutesUntil(session.plan.leaveAt)
                val instruction = when {
                    left > 0 -> Instruction.GET_READY
                    leg.mode == TravelMode.RIDE_HAIL -> Instruction.ORDER_RIDE
                    else -> Instruction.LEAVE_NOW
                }
                Guidance(instruction, urgency(left), session.plan.leaveAt, left, actionFor(session))
            }
            Stage.WAITING -> {
                val left = now.minutesUntil(leg.departAt)
                val instruction = when {
                    leg.mode == TravelMode.RIDE_HAIL -> Instruction.ORDER_RIDE
                    leg.mode.isTransit -> Instruction.WAIT_FOR_TRANSIT
                    else -> moving(leg.mode)
                }
                Guidance(instruction, urgency(left), leg.departAt, left, actionFor(session))
            }
            Stage.MOVING -> {
                val left = now.minutesUntil(leg.arriveAt)
                val almostThere = left <= GET_OFF_MINUTES || (session.metersToLegEnd() ?: Double.MAX_VALUE) <= getOffRadius(leg)
                val instruction = if (leg.mode.isTransit && almostThere) Instruction.GET_OFF_NEXT else moving(leg.mode)
                val urgency = if (instruction == Instruction.GET_OFF_NEXT) Urgency.NOW else Urgency.CALM
                Guidance(instruction, urgency, leg.arriveAt, left, if (leg.mode == TravelMode.WALK || leg.mode == TravelMode.DRIVE) PrimaryAction.OPEN_DIRECTIONS else null)
            }
        }
    }

    /** Short hops get a smaller radius, or the warning would show for the whole ride. */
    private fun getOffRadius(leg: Leg) = minOf(GET_OFF_METERS, leg.from.point.metersTo(leg.to.point) * GET_OFF_SHARE)

    private fun moving(mode: TravelMode) = when (mode) {
        TravelMode.WALK -> Instruction.WALK
        TravelMode.RIDE_HAIL -> Instruction.IN_RIDE
        TravelMode.DRIVE -> Instruction.DRIVE
        else -> Instruction.STAY_ON_BOARD
    }

    private fun actionFor(session: TripSession): PrimaryAction {
        val leg = session.currentLeg
        return when {
            leg.mode == TravelMode.RIDE_HAIL -> PrimaryAction.ORDER_RIDE
            leg.isFrequent -> PrimaryAction.OPEN_DIRECTIONS
            leg.payment == Payment.TAP_ON || leg.payment == Payment.TAP_ON_AND_OFF -> PrimaryAction.OPEN_WALLET
            else -> PrimaryAction.OPEN_DIRECTIONS
        }
    }

    private fun urgency(minutesLeft: Int) = when {
        minutesLeft <= 1 -> Urgency.NOW
        minutesLeft <= SOON_MINUTES -> Urgency.SOON
        else -> Urgency.CALM
    }
}
