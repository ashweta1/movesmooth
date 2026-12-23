package com.movesmooth.app.trip

import com.movesmooth.core.model.TripPlan
import com.movesmooth.core.port.Clock
import com.movesmooth.core.port.LiveFeed
import com.movesmooth.core.port.LocationSource
import com.movesmooth.core.port.TripStore
import com.movesmooth.core.tracking.LiveUpdate
import com.movesmooth.core.tracking.Stage
import com.movesmooth.core.tracking.TripEngine
import com.movesmooth.core.tracking.TripEvent
import com.movesmooth.core.tracking.TripSession
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Holds the one active trip and feeds events into [TripEngine]. The screens only read [session]. */
class TripTracker(
    private val store: TripStore,
    private val location: LocationSource,
    private val liveFeed: LiveFeed,
    private val clock: Clock,
    private val alarms: LeaveAlarms,
) {
    private val engine = TripEngine()
    private val state = MutableStateFlow(store.load())
    val session: StateFlow<TripSession?> = state.asStateFlow()

    @Synchronized
    fun start(plan: TripPlan) = change(engine.start(plan, clock.now()))

    @Synchronized
    fun stop() = change(null)

    fun stepDone() = dispatch(TripEvent.StepDone(clock.now()))

    fun tick() = dispatch(TripEvent.Tick(clock.now()))

    /**
     * Clock and live updates, until cancelled. Both the trip screen and [TripService] run this.
     * Running it twice is harmless: ticks are cheap and a delay is a total, not an increment.
     */
    suspend fun followLive() = coroutineScope {
        val plan = state.value?.plan ?: return@coroutineScope
        launch { liveFeed.updates(plan).collect { apply(it) } }
        while (true) {
            tick()
            delay(TICK_MS)
        }
    }

    /** Everything in [followLive] plus the traveller's position. Needs [TripService] to outlive the screen. */
    suspend fun track(): Unit = coroutineScope {
        launch { location.locations().collect { dispatch(TripEvent.Moved(clock.now(), it)) } }
        followLive()
    }

    private fun apply(update: LiveUpdate) = dispatch(TripEvent.Live(clock.now(), update))

    @Synchronized
    private fun dispatch(event: TripEvent) {
        val before = state.value ?: return
        change(engine.reduce(before, event))
    }

    private fun change(next: TripSession?) {
        val before = state.value
        state.value = next
        if (next?.forStorage() != before?.forStorage()) store.save(next)

        val leaveAt = next?.takeIf { it.stage == Stage.BEFORE_LEAVING }?.plan?.leaveAt
        val previousLeaveAt = before?.takeIf { it.stage == Stage.BEFORE_LEAVING }?.plan?.leaveAt
        if (leaveAt != previousLeaveAt) alarms.set(leaveAt, clock.now())
    }

    /** Position and clock changes alone are not worth a write to disk every few seconds. */
    private fun TripSession.forStorage() = copy(lastLocation = null, updatedAt = 0)

    private companion object {
        const val TICK_MS = 15_000L
    }
}
