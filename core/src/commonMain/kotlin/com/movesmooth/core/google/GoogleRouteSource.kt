package com.movesmooth.core.google

import com.movesmooth.core.model.EpochMillis
import com.movesmooth.core.model.Leg
import com.movesmooth.core.model.Payment
import com.movesmooth.core.model.Place
import com.movesmooth.core.model.PriceRange
import com.movesmooth.core.model.TravelMode
import com.movesmooth.core.model.TripPlan
import com.movesmooth.core.model.TripRequest
import com.movesmooth.core.model.TripTime
import com.movesmooth.core.model.minutes
import com.movesmooth.core.planning.RideEstimate
import com.movesmooth.core.port.HttpClient
import com.movesmooth.core.port.RouteSource
import com.movesmooth.core.sample.SampleNetwork
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * Real timetables, streets and traffic from Google.
 *
 * Google plans one mode at a time and won't suggest "a ride to the station, then the train".
 * So this asks for transit and driving separately and joins them at the stations Google picked.
 * A search makes at most seven calls.
 */
class GoogleRouteSource(http: HttpClient, apiKey: String) : RouteSource {
    private val api = GoogleRoutesApi(http, apiKey)

    override suspend fun candidates(request: TripRequest): List<TripPlan> = coroutineScope {
        val modes = request.preferences.allowedModes
        val from = request.origin
        val to = request.destination
        val time = when (val t = request.time) {
            is TripTime.LeaveAt -> When.Depart(maxOf(t.at, request.now))
            is TripTime.ArriveBy -> When.Arrive(t.at)
        }
        val wantsCar = TravelMode.RIDE_HAIL in modes || TravelMode.DRIVE in modes

        // If the main call fails the search fails, with the reason. Extras below may fail quietly.
        val direct = async { api.transit(from.point, to.point, time, modes) }
        val road = async { if (wantsCar) api.road(from.point, to.point) else null }
        val onFoot = async {
            val near = from.point.metersTo(to.point) < request.preferences.maxWalkMinutes * METERS_PER_WALK_MINUTE
            if (TravelMode.WALK in modes && near) optional { api.road(from.point, to.point, walking = true) } else null
        }

        val transit = direct.await().map { it.toLegs(from, to) }
        val viaRide = if (TravelMode.RIDE_HAIL in modes) rideToRail(request, transit, time) else emptyList()
        val withTails = if (TravelMode.RIDE_HAIL in modes) rideFromRail(to, transit + viaRide) else emptyList()

        val chains = buildList {
            addAll(transit)
            addAll(viaRide)
            addAll(withTails)
            road.await()?.let {
                if (TravelMode.RIDE_HAIL in modes) add(listOf(rideLeg(from, to, it)))
                if (TravelMode.DRIVE in modes) add(listOf(driveLeg(from, to, it)))
            }
            onFoot.await()?.let { add(listOf(walkLeg(from, to, it.minutes, it.meters))) }
        }
        chains.filter { it.fits(request) }.mapNotNull { schedule(request, it) }
    }

    /** Swaps everything before the first train for a ride, which often catches an earlier train. */
    private suspend fun rideToRail(request: TripRequest, found: List<List<Leg>>, time: When): List<List<Leg>> {
        val station = found.firstNotNullOfOrNull { legs -> legs.firstOrNull { it.isRail }?.from } ?: nearestKnownStation(request)
        if (station == null || station.point.metersTo(request.origin.point) < RIDE_WORTH_METERS) return emptyList()
        val road = optional { api.road(request.origin.point, station.point) } ?: return emptyList()
        val ride = rideLeg(request.origin, station, road)
        val onward = when (time) {
            is When.Arrive -> time
            is When.Depart -> When.Depart(time.at + (ride.durationMinutes + STATION_BUFFER_MINUTES).minutes)
        }
        val routes = optional { api.transit(station.point, request.destination.point, onward, request.preferences.allowedModes) }
        return routes.orEmpty().map { it.toLegs(station, request.destination) }.mapNotNull { legs ->
            val firstRail = legs.indexOfFirst { it.isRail }
            // Only when the train leaves from this station. The short walk to the platform is dropped.
            val boardsHere = firstRail in 0..1 && legs.take(firstRail).all { it.mode == TravelMode.WALK && it.durationMinutes <= 5 }
            if (boardsHere) listOf(ride) + legs.drop(firstRail) else null
        }
    }

    /** Swaps everything after the last train for a ride. */
    private suspend fun rideFromRail(destination: Place, found: List<List<Leg>>): List<List<Leg>> = coroutineScope {
        val railOnly = found.mapNotNull { legs ->
            val last = legs.indexOfLast { it.isRail }
            legs.take(last + 1).takeIf { last >= 0 && legs[last].to.point.metersTo(destination.point) > RIDE_WORTH_METERS }
        }
        val stops = railOnly.map { it.last().to }.distinctBy { it.name }.take(MAX_TAIL_STOPS)
        val rides = stops.map { stop -> async { optional { api.road(stop.point, destination.point) }?.let { stop.name to rideLeg(stop, destination, it) } } }
            .awaitAll().filterNotNull().toMap()
        railOnly.mapNotNull { legs -> rides[legs.last().to.name]?.let { legs + it } }
    }

    /** Google finds nothing when no bus reaches the station, which is when a ride helps most. */
    private fun nearestKnownStation(request: TripRequest): Place? {
        val origin = request.origin.point
        val nearest = SampleNetwork.lines.filter { it.mode in request.preferences.allowedModes }
            .flatMap { it.stations }.map { it.place }.minByOrNull { it.point.metersTo(origin) } ?: return null
        val worthIt = nearest.point.metersTo(origin) < MAX_STATION_METERS &&
            request.destination.point.metersTo(origin) > nearest.point.metersTo(origin) * 2
        return nearest.takeIf { worthIt }
    }

    private fun List<Leg>.fits(request: TripRequest): Boolean {
        val prefs = request.preferences
        val longestWalk = if (TravelMode.WALK in prefs.allowedModes) prefs.maxWalkMinutes else SHORT_WALK_MINUTES
        return all { leg ->
            if (leg.mode == TravelMode.WALK) leg.durationMinutes <= longestWalk else leg.mode in prefs.allowedModes
        }
    }

    /** Fits the walks and rides around the fixed train and bus times. Null if it can't be done. */
    private fun schedule(request: TripRequest, legs: List<Leg>): TripPlan? {
        val placed = legs.toMutableList()
        val firstTimed = legs.indexOfFirst { it.hasTimetable }
        if (firstTimed < 0) {
            val length = legs.sumOf { it.durationMinutes }.minutes
            var at = when (val t = request.time) {
                is TripTime.LeaveAt -> maxOf(t.at, request.now)
                is TripTime.ArriveBy -> t.at - length - STATION_BUFFER_MINUTES.minutes
            }
            for (i in legs.indices) { placed[i] = legs[i].startingAt(at); at = placed[i].arriveAt }
        } else {
            val lead = legs.take(firstTimed).sumOf { it.durationMinutes }.minutes
            val departs = legs[firstTimed].departAt
            val earliest = (request.time as? TripTime.LeaveAt)?.let { maxOf(it.at, request.now) } ?: request.now
            var at = maxOf(earliest, departs - lead - STATION_BUFFER_MINUTES.minutes)
            if (firstTimed > 0 && at + lead > departs) return null
            for (i in 0 until firstTimed) { placed[i] = legs[i].startingAt(at); at = placed[i].arriveAt }
            for (i in firstTimed + 1..legs.lastIndex) {
                val before = placed[i - 1]
                if (legs[i].hasTimetable) {
                    if (before.arriveAt > legs[i].departAt) return null
                } else {
                    val pause = if (legs[i].mode == TravelMode.RIDE_HAIL) 2.minutes else 0L
                    placed[i] = legs[i].startingAt(before.arriveAt + pause)
                }
            }
        }
        val deadline = (request.time as? TripTime.ArriveBy)?.at ?: Long.MAX_VALUE
        if (placed.first().departAt < request.now || placed.last().arriveAt > deadline) return null
        return TripPlan(
            id = placed.joinToString(">") { "${it.mode}:${it.line.orEmpty()}:${it.from.name}" } + "@${placed.first().departAt}",
            origin = request.origin,
            destination = request.destination,
            legs = placed.mapIndexed { i, leg -> leg.copy(id = "leg-$i") },
        )
    }

    private fun TransitRoute.toLegs(origin: Place, destination: Place): List<Leg> {
        val rides = steps.filterIsInstance<TransitStep.Ride>()
        val legs = mutableListOf<Leg>()
        var walkSeconds = 0
        var walkMeters = 0
        var here = origin
        fun endWalk(at: Place) {
            // Google splits a walk at every turn, so join the pieces. Skip hops under a minute.
            if (walkSeconds >= 60) legs += walkLeg(here, at, (walkSeconds / 60.0).roundToInt(), walkMeters)
            walkSeconds = 0
            walkMeters = 0
        }
        for (step in steps) when (step) {
            is TransitStep.Walk -> { walkSeconds += step.seconds; walkMeters += step.meters }
            is TransitStep.Ride -> {
                val board = Place(step.from.name, step.from.name, step.from.point)
                val alight = Place(step.to.name, step.to.name, step.to.point)
                endWalk(board)
                legs += transitLeg(step, board, alight, fareCents.takeIf { rides.size == 1 })
                here = alight
            }
        }
        endWalk(destination)
        return legs
    }

    private fun transitLeg(ride: TransitStep.Ride, from: Place, to: Place, fareCents: Int?): Leg {
        val operator = Operator.of(ride.agency)
        return Leg(
            id = "", mode = ride.mode, from = from, to = to, departAt = ride.departAt, arriveAt = ride.arriveAt,
            price = PriceRange.fixed(fareCents ?: operator.estimateFare(ride)),
            payment = operator.payment,
            line = operator.lineName(ride),
            headsign = ride.headsign?.let { "Toward $it" },
            distanceMeters = ride.meters,
        )
    }

    private fun rideLeg(from: Place, to: Place, road: RoadRoute) = flexible(
        TravelMode.RIDE_HAIL, from, to, RideEstimate.PICKUP_WAIT_MINUTES + road.minutes, road.meters,
        RideEstimate.price(road.meters, road.minutes), Payment.IN_RIDE_APP,
    )

    private fun driveLeg(from: Place, to: Place, road: RoadRoute): Leg {
        val fuel = (road.meters / 1609.0 * 20).roundToInt()
        return flexible(TravelMode.DRIVE, from, to, road.minutes + PARKING_MINUTES, road.meters, PriceRange(fuel, fuel + 2000), Payment.NONE)
    }

    private fun walkLeg(from: Place, to: Place, minutes: Int, meters: Int) =
        flexible(TravelMode.WALK, from, to, minutes, meters, PriceRange.FREE, Payment.NONE)

    private fun flexible(mode: TravelMode, from: Place, to: Place, minutes: Int, meters: Int, price: PriceRange, payment: Payment) =
        Leg("", mode, from, to, 0, minutes.minutes, price, payment, distanceMeters = meters)

    private fun Leg.startingAt(at: EpochMillis) = shiftedBy(at - departAt)

    private val Leg.isRail get() = mode == TravelMode.TRAIN || mode == TravelMode.METRO

    private suspend fun <T> optional(call: suspend () -> T): T? = try {
        call()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    private companion object {
        const val STATION_BUFFER_MINUTES = 4
        const val SHORT_WALK_MINUTES = 5
        const val PARKING_MINUTES = 8
        const val METERS_PER_WALK_MINUTE = 80
        const val RIDE_WORTH_METERS = 800.0
        const val MAX_STATION_METERS = 16_000.0
        const val MAX_TAIL_STOPS = 2
    }
}

/** What Google leaves out: how you pay, and the fare when it can't work one out. */
private enum class Operator(val payment: Payment) {
    CALTRAIN(Payment.TAP_ON_AND_OFF), BART(Payment.TAP_ON_AND_OFF), LOCAL(Payment.TAP_ON), OTHER(Payment.NONE);

    fun lineName(ride: TransitStep.Ride): String = when {
        this == CALTRAIN -> "Caltrain"
        this == BART -> "BART"
        ride.mode == TravelMode.BUS -> "Bus ${ride.lineName}".trim()
        else -> ride.lineName.ifBlank { ride.agency.ifBlank { "Train" } }
    }

    fun estimateFare(ride: TransitStep.Ride): Int = when (this) {
        CALTRAIN -> SampleNetwork.caltrain.fareNear(ride.from.point, ride.to.point, ride.departAt)
        BART -> SampleNetwork.bart.fareNear(ride.from.point, ride.to.point, ride.departAt)
        else -> 285
    }

    companion object {
        private val LOCAL_NAMES = listOf("San Francisco Municipal", "SFMTA", "Muni", "SamTrans", "VTA", "AC Transit")

        fun of(agency: String): Operator = when {
            agency.contains("Caltrain", ignoreCase = true) -> CALTRAIN
            agency.contains("Bay Area Rapid Transit", ignoreCase = true) || agency == "BART" -> BART
            LOCAL_NAMES.any { agency.contains(it, ignoreCase = true) } -> LOCAL
            else -> OTHER
        }
    }
}
