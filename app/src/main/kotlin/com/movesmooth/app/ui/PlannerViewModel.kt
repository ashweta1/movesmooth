package com.movesmooth.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.movesmooth.app.AppContainer
import com.movesmooth.core.model.Place
import com.movesmooth.core.model.RankedPlan
import com.movesmooth.core.model.TripPlan
import com.movesmooth.core.model.TripRequest
import com.movesmooth.core.model.TripTime
import com.movesmooth.core.port.RouteException
import com.movesmooth.core.port.RouteProblem
import com.movesmooth.core.sample.SampleNetwork
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class PlaceField { FROM, TO }

data class PlannerState(
    val fromText: String = "",
    val toText: String = "",
    val from: Place? = null,
    val to: Place? = null,
    val editing: PlaceField? = null,
    val suggestions: List<Place> = SampleNetwork.places,
    /** Null means leave now. */
    val arriveBy: Long? = null,
    val isLocating: Boolean = false,
    val isPlanning: Boolean = false,
    val options: List<RankedPlan> = emptyList(),
    val selected: TripPlan? = null,
    val message: String? = null,
) {
    val canPlan: Boolean get() = from != null && to != null && !isPlanning
}

/** State for choosing where to go and picking an option. */
class PlannerViewModel(private val container: AppContainer) : ViewModel() {
    private val mutable = MutableStateFlow(PlannerState())
    val state: StateFlow<PlannerState> = mutable.asStateFlow()
    private var searchJob: Job? = null

    fun edit(field: PlaceField, text: String) {
        mutable.update {
            when (field) {
                PlaceField.FROM -> it.copy(fromText = text, from = null, editing = field, message = null)
                PlaceField.TO -> it.copy(toText = text, to = null, editing = field, message = null)
            }
        }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(300) // Wait for a pause in typing.
            val found = if (text.isBlank()) SampleNetwork.places else container.places.search(text, mutable.value.from?.point)
            mutable.update { it.copy(suggestions = found) }
        }
    }

    fun focus(field: PlaceField) = mutable.update {
        if (it.editing == field) it else it.copy(editing = field, suggestions = SampleNetwork.places)
    }

    fun choose(place: Place) {
        searchJob?.cancel()
        mutable.update {
            // With no field focused, a tap on a suggestion means "take me there".
            if (it.editing == PlaceField.FROM) it.copy(from = place, fromText = place.name, editing = null, suggestions = SampleNetwork.places)
            else it.copy(to = place, toText = place.name, editing = null, suggestions = SampleNetwork.places)
        }
    }

    fun useCurrentLocation() {
        if (mutable.value.isLocating) return
        mutable.update { it.copy(isLocating = true, message = null) }
        viewModelScope.launch {
            val point = container.location.current()
            val place = point?.let { container.places.describe(it) }
            mutable.update {
                if (place == null) it.copy(isLocating = false, message = "Couldn't find your location. Type a starting address instead.")
                else it.copy(isLocating = false, from = place, fromText = place.name, editing = null)
            }
        }
    }

    fun locationRefused() = mutable.update { it.copy(message = "Without location, type a starting address.") }

    fun setArriveBy(time: Long?) = mutable.update { it.copy(arriveBy = time, message = null) }

    fun findOptions(onFound: () -> Unit) {
        val s = mutable.value
        val from = s.from ?: return
        val to = s.to ?: return
        plan(from, to, s.arriveBy, onFound)
    }

    /** Fresh options from where the traveller is now, for when a trip goes wrong. */
    fun replan(onFound: () -> Unit) {
        val session = container.tracker.session.value ?: return
        viewModelScope.launch {
            val here = session.lastLocation ?: container.location.current()
            val from = here?.let { container.places.describe(it) } ?: session.currentLeg.from
            plan(from, session.plan.destination, arriveBy = null, onFound)
        }
    }

    private fun plan(from: Place, to: Place, arriveBy: Long?, onFound: () -> Unit) {
        mutable.update { it.copy(isPlanning = true, message = null) }
        viewModelScope.launch {
            val now = container.clock.now()
            val request = TripRequest(
                origin = from,
                destination = to,
                time = arriveBy?.let { TripTime.ArriveBy(it) } ?: TripTime.LeaveAt(now),
                now = now,
                preferences = container.settings.current.value.preferences,
            )
            val options = try {
                container.planner.options(request)
            } catch (e: RouteException) {
                mutable.update { it.copy(isPlanning = false, message = e.asMessage()) }
                return@launch
            }
            mutable.update {
                it.copy(
                    isPlanning = false,
                    options = options,
                    from = from, fromText = from.name, to = to, toText = to.name,
                    message = if (options.isEmpty()) noOptionsMessage(arriveBy) else null,
                )
            }
            if (options.isNotEmpty()) onFound()
        }
    }

    private fun noOptionsMessage(arriveBy: Long?) =
        if (arriveBy != null) "Nothing gets you there by then. Try a later time or allow more ways to travel."
        else "No way to get there with these settings. Allow more ways to travel."

    private fun RouteException.asMessage(): String = when (problem) {
        RouteProblem.OFFLINE -> "Can't reach Google Maps. Check your connection and try again."
        RouteProblem.KEY_REJECTED -> "Google didn't accept the request. Check your key in Settings." +
            serviceMessage?.let { " Google says: $it" }.orEmpty()
        RouteProblem.LIMIT_REACHED -> "You've reached your Google request limit. Try again later."
        RouteProblem.UNAVAILABLE -> "Google Maps isn't answering right now. Try again in a minute."
    }

    fun select(plan: TripPlan) = mutable.update { it.copy(selected = plan) }

    fun startTrip() {
        mutable.value.selected?.let { container.tracker.start(it) }
    }
}
