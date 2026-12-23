package com.movesmooth.app.ui.common

import com.movesmooth.core.model.EpochMillis
import com.movesmooth.core.model.PlanTag
import com.movesmooth.core.model.PriceRange
import com.movesmooth.core.model.Priority
import com.movesmooth.core.model.TravelMode
import java.text.DateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

fun EpochMillis.asTime(): String = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(this))

/** "9:05 AM", or "Tomorrow 9:05 AM" when it is not today. */
fun EpochMillis.asDayAndTime(now: EpochMillis): String {
    val day = Calendar.getInstance().also { it.timeInMillis = this }.get(Calendar.DAY_OF_YEAR)
    val today = Calendar.getInstance().also { it.timeInMillis = now }.get(Calendar.DAY_OF_YEAR)
    return if (day == today) asTime() else "Tomorrow ${asTime()}"
}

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
    if (cents % 100 == 0) "$${cents / 100}" else String.format(Locale.US, "$%.2f", cents / 100.0)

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
