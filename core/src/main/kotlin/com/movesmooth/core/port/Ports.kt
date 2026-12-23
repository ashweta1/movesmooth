package com.movesmooth.core.port

import com.movesmooth.core.model.EpochMillis
import com.movesmooth.core.model.GeoPoint
import com.movesmooth.core.model.Place
import com.movesmooth.core.model.TripPlan
import com.movesmooth.core.model.TripRequest
import com.movesmooth.core.tracking.LiveUpdate
import com.movesmooth.core.tracking.TripSession
import kotlinx.coroutines.flow.Flow

/*
 * Everything the core needs from the outside world. The app module supplies the
 * implementations, so real services can replace the sample ones without touching
 * planning, tracking or the screens.
 */

interface Clock {
    fun now(): EpochMillis
}

interface PlaceSearch {
    suspend fun search(query: String, near: GeoPoint?): List<Place>
    suspend fun describe(point: GeoPoint): Place
}

/** Produces door-to-door candidates. Ranking happens elsewhere. */
interface RouteSource {
    suspend fun candidates(request: TripRequest): List<TripPlan>
}

/** Why no plan could be fetched. The app turns each one into words. */
enum class RouteProblem { OFFLINE, KEY_REJECTED, LIMIT_REACHED, UNAVAILABLE }

class RouteException(val problem: RouteProblem, val serviceMessage: String?) : Exception(serviceMessage ?: problem.name)

interface HttpClient {
    /** Throws [RouteException] with [RouteProblem.OFFLINE] when the server can't be reached. */
    suspend fun postJson(url: String, headers: Map<String, String>, body: String): HttpResponse
}

class HttpResponse(val code: Int, val body: String)

/** Delays and cancellations for the transit legs of a plan. */
interface LiveFeed {
    fun updates(plan: TripPlan): Flow<LiveUpdate>
}

interface LocationSource {
    fun locations(): Flow<GeoPoint>
    suspend fun current(): GeoPoint?
}

/** Keeps the active trip across app restarts. */
interface TripStore {
    fun load(): TripSession?
    fun save(session: TripSession?)
}
