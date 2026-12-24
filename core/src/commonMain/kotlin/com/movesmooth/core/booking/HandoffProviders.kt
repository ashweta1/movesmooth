package com.movesmooth.core.booking

import com.movesmooth.core.model.Leg
import com.movesmooth.core.model.Place

/** Uses Uber's documented setPickup link: https://developer.uber.com/docs/deep-linking */
class UberHandoffProvider(private val clientId: String) : RideProvider {
    override val id = RideProviderId.UBER
    override val canBookInApp = false

    override fun handoff(leg: Leg): Handoff {
        val params = buildList {
            if (clientId.isNotBlank()) add("client_id" to clientId)
            add("action" to "setPickup")
            // Current location is more accurate than the planned pickup once the traveller is moving.
            add("pickup" to "my_location")
            addAll(leg.to.asParams("dropoff"))
        }
        return Handoff.Link("https://m.uber.com/ul/?" + params.joinToString("&") { (k, v) -> "$k=${encode(v)}" })
    }

    private fun Place.asParams(prefix: String) = listOf(
        "$prefix[latitude]" to point.lat.toString(),
        "$prefix[longitude]" to point.lng.toString(),
        "$prefix[nickname]" to name,
        "$prefix[formatted_address]" to address,
    )
}

/** Waymo publishes no booking link, so this opens the app and the traveller types the destination. */
class WaymoHandoffProvider : RideProvider {
    override val id = RideProviderId.WAYMO
    override val canBookInApp = false

    override fun handoff(leg: Leg): Handoff =
        Handoff.OpenApp(androidPackage = "com.waymo.carapp", fallbackUrl = "https://waymo.com/")
}

/** Percent-encodes everything except RFC 3986 unreserved characters. */
internal fun encode(value: String): String = buildString {
    for (byte in value.encodeToByteArray()) {
        val c = byte.toInt() and 0xFF
        val ch = c.toChar()
        if (ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9' || ch in "-._~") {
            append(ch)
        } else {
            append('%').append(HEX[c shr 4]).append(HEX[c and 0xF])
        }
    }
}

private const val HEX = "0123456789ABCDEF"
