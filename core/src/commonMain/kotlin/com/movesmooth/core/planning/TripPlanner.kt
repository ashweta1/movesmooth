package com.movesmooth.core.planning

import com.movesmooth.core.model.RankedPlan
import com.movesmooth.core.model.TripRequest
import com.movesmooth.core.port.RouteSource

/** The one entry point the app uses to get options. */
class TripPlanner(
    private val routes: RouteSource,
    private val ranker: PlanRanker = PlanRanker(),
) {
    suspend fun options(request: TripRequest): List<RankedPlan> =
        ranker.rank(request, routes.candidates(request))
}
