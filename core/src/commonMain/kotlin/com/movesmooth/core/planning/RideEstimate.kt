package com.movesmooth.core.planning

import com.movesmooth.core.model.PriceRange
import kotlin.math.roundToInt

/** Move Smooth's own rough price for a ride. Not a quote and not based on any provider's data. */
object RideEstimate {
    const val PICKUP_WAIT_MINUTES = 5

    fun price(meters: Int, driveMinutes: Int): PriceRange {
        val estimate = 350 + meters / 1609.0 * 165 + driveMinutes * 32
        return PriceRange(maxOf(800.0, estimate * 0.85).toWholeDollars(), maxOf(1100.0, estimate * 1.25).toWholeDollars())
    }

    private fun Double.toWholeDollars() = (this / 100).roundToInt() * 100
}
