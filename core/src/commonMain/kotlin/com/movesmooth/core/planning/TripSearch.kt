package com.movesmooth.core.planning

import com.movesmooth.core.google.GoogleRouteSource
import com.movesmooth.core.model.RankedPlan
import com.movesmooth.core.model.TripRequest
import com.movesmooth.core.model.TripTime
import com.movesmooth.core.port.HttpClient
import com.movesmooth.core.port.RouteException
import com.movesmooth.core.port.RouteProblem
import com.movesmooth.core.sample.SampleRouteSource
import kotlin.coroutines.cancellation.CancellationException

/** Options to show, or a message saying why there are none. */
class SearchResult(val options: List<RankedPlan>, val message: String?)

/** What both apps call to search. Never throws: every problem comes back as a message to show. */
class TripSearch(private val http: HttpClient) {

    /** Real routes when there is a Google key, sample ones when it is blank. */
    suspend fun find(request: TripRequest, googleKey: String): SearchResult {
        val routes = if (googleKey.isBlank()) SampleRouteSource() else GoogleRouteSource(http, googleKey)
        return try {
            val options = TripPlanner(routes).options(request)
            SearchResult(options, if (options.isEmpty()) nothingFound(request) else null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: RouteException) {
            SearchResult(emptyList(), explain(e))
        } catch (e: Exception) {
            SearchResult(emptyList(), "Something went wrong while planning. Try again.")
        }
    }

    private fun nothingFound(request: TripRequest) =
        if (request.time is TripTime.ArriveBy) "Nothing gets you there by then. Try a later time or allow more ways to travel."
        else "No way to get there with these settings. Allow more ways to travel."

    private fun explain(e: RouteException): String = when (e.problem) {
        RouteProblem.OFFLINE -> "Can't reach Google Maps. Check your connection and try again."
        RouteProblem.KEY_REJECTED -> "Google didn't accept the request. Check your key in Settings." +
            e.serviceMessage?.let { " Google says: $it" }.orEmpty()
        RouteProblem.LIMIT_REACHED -> "You've reached your Google request limit. Try again later."
        RouteProblem.UNAVAILABLE -> "Google Maps isn't answering right now. Try again in a minute."
    }
}
