package com.movesmooth.core.sample

import com.movesmooth.core.model.EpochMillis
import com.movesmooth.core.model.Leg
import com.movesmooth.core.model.Payment
import com.movesmooth.core.model.Place
import com.movesmooth.core.model.PriceRange
import com.movesmooth.core.model.TravelMode
import com.movesmooth.core.model.TripPlan
import com.movesmooth.core.model.TripRequest
import com.movesmooth.core.model.minutes
import com.movesmooth.core.planning.LegFactory
import com.movesmooth.core.planning.PlanBuilder
import com.movesmooth.core.planning.streetMetersTo
import com.movesmooth.core.port.RouteSource
import kotlin.math.roundToInt

/**
 * Builds door-to-door candidates as: local leg, rail (one or two lines), local leg.
 * Each local leg is tried on foot, by bus and by ride-hail. Ranking prunes the result.
 */
class SampleRouteSource(
    private val lines: List<SampleLine> = SampleNetwork.lines,
    private val builder: PlanBuilder = PlanBuilder(),
) : RouteSource {

    override suspend fun candidates(request: TripRequest): List<TripPlan> {
        val direct = directModes(request).map { listOf(it) }
        val viaRail = railChains(request).flatMap { rail ->
            val first = localLegs(request, request.origin, rail.boardAt)
            val last = localLegs(request, rail.alightAt, request.destination)
            first.flatMap { f -> last.map { l -> listOf(f) + rail.legs + l } }
        }
        return (direct + viaRail).mapNotNull { builder.build(request, it) }
    }

    private fun directModes(request: TripRequest): List<LegFactory> = buildList {
        addAll(localLegs(request, request.origin, request.destination, anyDistance = true))
        if (TravelMode.DRIVE in request.preferences.allowedModes) add(drive(request.origin, request.destination))
    }

    private class RailChain(val boardAt: Place, val alightAt: Place, val legs: List<LegFactory>)

    private fun railChains(request: TripRequest): List<RailChain> {
        val usable = lines.filter { it.mode in request.preferences.allowedModes }
        val oneLine = usable.flatMap { line ->
            pairs(near(line, request.origin), near(line, request.destination)) { a, b ->
                RailChain(a.place, b.place, listOf(ride(line, a, b)))
            }
        }
        val twoLines = usable.flatMap { a ->
            usable.filter { it !== a }.flatMap { b -> viaTransfer(request, a, b) }
        }
        return oneLine + twoLines
    }

    private fun viaTransfer(request: TripRequest, a: SampleLine, b: SampleLine): List<RailChain> {
        val (outOf, into) = a.stations.flatMap { x -> b.stations.map { y -> x to y } }
            .minBy { (x, y) -> x.place.point.metersTo(y.place.point) }
        if (outOf.place.point.metersTo(into.place.point) > MAX_TRANSFER_METERS) return emptyList()
        return pairs(near(a, request.origin), near(b, request.destination)) { start, end ->
            if (start == outOf || end == into) null
            else RailChain(start.place, end.place, listOf(ride(a, start, outOf), ride(b, into, end)))
        }
    }

    private fun near(line: SampleLine, place: Place) =
        line.stations.sortedBy { it.place.point.metersTo(place.point) }.take(2)

    private fun <T : Any> pairs(a: List<Station>, b: List<Station>, make: (Station, Station) -> T?): List<T> =
        a.flatMap { x -> b.mapNotNull { y -> if (x == y) null else make(x, y) } }

    private fun ride(line: SampleLine, from: Station, to: Station) =
        LegFactory { readyAt -> line.legFrom(from, to, readyAt) }

    private fun localLegs(request: TripRequest, from: Place, to: Place, anyDistance: Boolean = false): List<LegFactory> {
        val meters = from.point.streetMetersTo(to.point)
        val allowed = request.preferences.allowedModes
        return buildList {
            val walk = walk(from, to, meters)
            // A walk of a minute or two is always fine, even with walking switched off.
            val canWalk = TravelMode.WALK in allowed || meters < SHORT_WALK_METERS
            if (canWalk && walkMinutes(meters) <= request.preferences.maxWalkMinutes) add(walk)
            if (meters < SHORT_WALK_METERS) return@buildList
            if (TravelMode.RIDE_HAIL in allowed && (anyDistance || meters < MAX_LOCAL_RIDE_METERS)) add(rideHail(from, to, meters))
            if (TravelMode.BUS in allowed && meters in 800..MAX_BUS_METERS) add(bus(from, to, meters))
        }
    }

    // Speeds and prices below are planning estimates, not quotes from any provider.

    private fun walk(from: Place, to: Place, meters: Int) =
        simple(TravelMode.WALK, from, to, meters, walkMinutes(meters))

    private fun walkMinutes(meters: Int) = atLeastOne(meters / 80.0)

    private fun rideHail(from: Place, to: Place, meters: Int): LegFactory {
        val drive = driveMinutes(meters)
        val estimate = 350 + meters / 1609.0 * 165 + drive * 32
        val price = PriceRange((maxOf(800.0, estimate * 0.85)).roundToDollar(), (maxOf(1100.0, estimate * 1.25)).roundToDollar())
        // Waiting for the car counts as part of the leg, so nobody is told to leave too late.
        return simple(TravelMode.RIDE_HAIL, from, to, meters, PICKUP_WAIT_MINUTES + drive, price, Payment.IN_RIDE_APP)
    }

    private fun bus(from: Place, to: Place, meters: Int) = simple(
        TravelMode.BUS, from, to, meters,
        minutes = 10 + atLeastOne(meters / 250.0),
        price = PriceRange.fixed(285),
        payment = Payment.TAP_ON,
        line = "Local bus",
        isFrequent = true,
    )

    private fun drive(from: Place, to: Place): LegFactory {
        val meters = from.point.streetMetersTo(to.point)
        val fuel = (meters / 1609.0 * 20).roundToInt()
        return simple(TravelMode.DRIVE, from, to, meters, driveMinutes(meters) + 8, PriceRange(fuel, fuel + 2000))
    }

    /** City speeds for short hops, rising toward freeway speeds for long ones. */
    private fun driveMinutes(meters: Int): Int {
        val km = meters / 1000.0
        val kmh = (22 + km * 1.1).coerceAtMost(68.0)
        return atLeastOne(km / kmh * 60)
    }

    private fun simple(
        mode: TravelMode, from: Place, to: Place, meters: Int, minutes: Int,
        price: PriceRange = PriceRange.FREE, payment: Payment = Payment.NONE, line: String? = null, isFrequent: Boolean = false,
    ) = LegFactory { readyAt: EpochMillis ->
        Leg("", mode, from, to, readyAt, readyAt + minutes.minutes, price, payment, line, null, meters, isFrequent, isSampleData = true)
    }

    private fun atLeastOne(value: Double) = value.roundToInt().coerceAtLeast(1)
    private fun Double.roundToDollar() = (this / 100).roundToInt() * 100

    private companion object {
        const val SHORT_WALK_METERS = 200
        const val MAX_TRANSFER_METERS = 250.0
        const val MAX_LOCAL_RIDE_METERS = 16_000
        const val MAX_BUS_METERS = 8_000
        const val PICKUP_WAIT_MINUTES = 5
    }
}
