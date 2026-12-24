package com.movesmooth.core.model

/**
 * Times are plain epoch milliseconds so this module has no dependency on java.time
 * and can move to Kotlin Multiplatform for iOS unchanged.
 */
typealias EpochMillis = Long

const val MINUTE_MS: Long = 60_000L

val Int.minutes: Long get() = this * MINUTE_MS

/** Whole minutes from this moment until [later], rounded up. Negative if [later] has passed. */
fun EpochMillis.minutesUntil(later: EpochMillis): Int {
    val diff = later - this
    return if (diff >= 0) ((diff + MINUTE_MS - 1) / MINUTE_MS).toInt() else -((-diff) / MINUTE_MS).toInt()
}
