package com.movesmooth.core.text

import com.movesmooth.core.model.Leg
import com.movesmooth.core.model.Payment
import com.movesmooth.core.model.TravelMode
import com.movesmooth.core.tracking.Guidance
import com.movesmooth.core.tracking.Instruction
import com.movesmooth.core.tracking.ReplanReason
import com.movesmooth.core.tracking.Stage
import com.movesmooth.core.tracking.TripSession

/* All the words of the trip guide. Both apps use them, on the trip screen and in notifications. */

fun Guidance.headline(session: TripSession): String {
    val leg = session.currentLeg
    return when (instruction) {
        Instruction.GET_READY -> "Leave in ${minutesLeft.asDuration()}"
        Instruction.LEAVE_NOW -> "Leave now"
        Instruction.WALK -> "Walk to ${leg.to.name}"
        Instruction.ORDER_RIDE -> "Order your ride now"
        Instruction.IN_RIDE -> "Riding to ${leg.to.name}"
        Instruction.WAIT_FOR_TRANSIT -> when {
            leg.isFrequent -> "Catch the next bus"
            minutesLeft > 0 -> "${leg.line} in ${minutesLeft.asDuration()}"
            else -> "${leg.line} is due now"
        }
        Instruction.STAY_ON_BOARD -> "Stay on to ${leg.to.name}"
        Instruction.GET_OFF_NEXT -> "Get ready to get off"
        Instruction.DRIVE -> "Drive to ${leg.to.name}"
        Instruction.ARRIVED -> "You've arrived"
    }
}

fun Guidance.detail(session: TripSession): String {
    val leg = session.currentLeg
    return when (instruction) {
        Instruction.GET_READY -> "Be out the door by ${keyTime.asTime()}. First, ${leg.asFirstStep()}."
        Instruction.LEAVE_NOW -> "${leg.asFirstStep().replaceFirstChar { it.uppercase() }}."
        Instruction.WALK, Instruction.DRIVE, Instruction.IN_RIDE -> "You should be there around ${keyTime.asTime()}."
        Instruction.ORDER_RIDE -> "Go to ${leg.to.name}. About ${leg.durationMinutes.asDuration()} including the wait."
        Instruction.WAIT_FOR_TRANSIT -> listOfNotNull(
            leg.headsign,
            if (leg.isFrequent) null else "Leaves ${leg.from.name} at ${keyTime.asTime()}",
            leg.paymentHint(),
        ).joinToString(". ") + "."
        Instruction.STAY_ON_BOARD -> "Arrives around ${keyTime.asTime()}. We'll tell you when to get off."
        Instruction.GET_OFF_NEXT ->
            "Your stop is ${leg.to.name}." + if (leg.payment == Payment.TAP_ON_AND_OFF) " Remember to tap off." else ""
        Instruction.ARRIVED -> "Enjoy ${session.plan.destination.name}."
    }
}

/** The button that confirms the step, for when location hasn't noticed yet. */
fun TripSession.confirmLabel(): String = when (stage) {
    Stage.BEFORE_LEAVING -> if (currentLeg.mode == TravelMode.RIDE_HAIL) "I'm in the car" else "I've left"
    Stage.WAITING -> if (currentLeg.mode.isTransit) "I'm on board" else "I'm in the car"
    Stage.MOVING -> if (currentLeg.mode.isTransit) "I've got off" else "I'm here"
    Stage.ARRIVED -> "Finish"
}

fun ReplanReason.message(): String = when (this) {
    ReplanReason.CANCELLED -> "Part of your trip is cancelled"
    ReplanReason.MISSED_CONNECTION -> "You're likely to miss your connection"
    ReplanReason.MISSED_DEPARTURE -> "It looks like you missed this one"
}

fun Leg.title(rideApp: String): String = when (mode) {
    TravelMode.WALK -> "Walk to ${to.name}"
    TravelMode.RIDE_HAIL -> "$rideApp to ${to.name}"
    TravelMode.DRIVE -> "Drive to ${to.name}"
    else -> "$line to ${to.name}"
}

fun Leg.paymentHint(): String? = when (payment) {
    Payment.NONE -> null
    Payment.TAP_ON_AND_OFF -> "Tap your card or phone on, and off at the end"
    Payment.TAP_ON -> "Tap your card or phone when you board"
    Payment.IN_RIDE_APP -> "You confirm and pay in the ride app"
}

private fun Leg.asFirstStep(): String = when (mode) {
    TravelMode.WALK -> "walk to ${to.name}"
    TravelMode.RIDE_HAIL -> "order a ride to ${to.name}"
    TravelMode.DRIVE -> "drive to ${to.name}"
    else -> "catch the ${line.orEmpty().replaceFirstChar { it.lowercase() }.takeIf { isFrequent } ?: line} to ${to.name}"
}
