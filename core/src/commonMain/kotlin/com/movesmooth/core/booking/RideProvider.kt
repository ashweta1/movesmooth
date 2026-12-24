package com.movesmooth.core.booking

import com.movesmooth.core.model.Leg
import com.movesmooth.core.model.PriceRange
import kotlinx.serialization.Serializable

@Serializable
enum class RideProviderId(val displayName: String) { UBER("Uber"), WAYMO("Waymo") }

/**
 * A company that can move the traveller on a RIDE_HAIL leg.
 *
 * Today both providers only support [handoff]. A provider that later allows booking
 * returns true from [canBookInApp] and implements [book]; the screens already branch on it.
 */
interface RideProvider {
    val id: RideProviderId
    val canBookInApp: Boolean

    /** Where to send the traveller to finish booking in the provider's own app. */
    fun handoff(leg: Leg): Handoff

    /** Call only after the traveller has said yes to [quote]. */
    suspend fun book(leg: Leg, quote: RideQuote): BookingResult =
        BookingResult.Failed("${id.displayName} can't be booked inside Move Smooth yet")
}

data class RideQuote(val quoteId: String, val price: PriceRange, val pickupMinutes: Int)

sealed interface Handoff {
    /** A link that opens the app, or the website if the app is missing. */
    data class Link(val url: String) : Handoff

    /** The provider documents no link, so the best we can do is open the app. */
    data class OpenApp(val androidPackage: String, val fallbackUrl: String) : Handoff
}

sealed interface BookingResult {
    data class Booked(val bookingId: String, val pickupMinutes: Int) : BookingResult
    data class Failed(val reason: String) : BookingResult
}
