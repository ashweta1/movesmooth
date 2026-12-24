package com.movesmooth.core.sample

import com.movesmooth.core.model.TripPlan
import com.movesmooth.core.port.LiveFeed
import com.movesmooth.core.tracking.LiveUpdate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.filter

/**
 * Stands in for a real delay feed. Nothing happens until someone presses one of the
 * "Try it" buttons on the trip screen, which lets the delay handling be seen and tested.
 */
class SampleLiveFeed : LiveFeed {
    private val events = MutableSharedFlow<LiveUpdate>(extraBufferCapacity = 8)

    override fun updates(plan: TripPlan): Flow<LiveUpdate> {
        val legIds = plan.legs.map { it.id }.toSet()
        return events.filter { it.legId in legIds }
    }

    fun send(update: LiveUpdate) {
        events.tryEmit(update)
    }
}
