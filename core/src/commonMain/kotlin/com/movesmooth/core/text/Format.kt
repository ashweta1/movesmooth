package com.movesmooth.core.text

import com.movesmooth.core.model.EpochMillis
import com.movesmooth.core.model.PlanTag
import com.movesmooth.core.model.PriceRange
import com.movesmooth.core.model.Priority
import com.movesmooth.core.model.TravelMode

/** "9:05 AM" or "09:05", following the phone's own setting. */
expect fun EpochMillis.asTime(): String

internal expect fun isSameDay(a: EpochMillis, b: EpochMillis): Boolean

/** "9:05 AM", or "Tomorrow 9:05 AM" when it is not today. */
fun EpochMillis.asDayAndTime(now: EpochMillis): String =
    if (isSameDay(this, now)) asTime() else "Tomorrow ${asTime()}"

fun Int.asDuration(): String = when {
    this < 60 -> "$this min"
    this % 60 == 0 -> "${this / 60} hr"
    else -> "${this / 60} hr ${this % 60} min"
}

fun PriceRange.asText(): String = when {
    isFree -> "Free"
    isFixed -> dollars(lowCents)
    else -> "${dollars(lowCents)}–${dollars(highCents)}"
}

private fun dollars(cents: Int): String =
    if (cents % 100 == 0) "$${cents / 100}" else "$${cents / 100}.${(cents % 100).toString().padStart(2, '0')}"

fun changesText(changes: Int): String = when (changes) {
    0 -> "No changes"
    1 -> "1 change"
    else -> "$changes changes"
}

val TravelMode.label: String
    get() = when (this) {
        TravelMode.WALK -> "Walk"
        TravelMode.RIDE_HAIL -> "Ride"
        TravelMode.TRAIN -> "Train"
        TravelMode.METRO -> "BART & metro"
        TravelMode.BUS -> "Bus"
        TravelMode.DRIVE -> "Own car"
    }

val Priority.label: String
    get() = when (this) {
        Priority.BALANCED -> "Best balance"
        Priority.FASTEST -> "Fastest"
        Priority.CHEAPEST -> "Cheapest"
        Priority.EASIEST -> "Easiest"
    }

val PlanTag.label: String
    get() = when (this) {
        PlanTag.BEST_BALANCE -> "Best balance"
        PlanTag.FASTEST -> "Fastest"
        PlanTag.CHEAPEST -> "Cheapest"
        PlanTag.EASIEST -> "Easiest"
    }
