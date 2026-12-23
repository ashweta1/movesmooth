package com.movesmooth.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.movesmooth.app.AppContainer
import com.movesmooth.app.ui.home.HomeScreen
import com.movesmooth.app.ui.options.DetailScreen
import com.movesmooth.app.ui.options.OptionsScreen
import com.movesmooth.app.ui.settings.SettingsScreen
import com.movesmooth.app.ui.trip.TripScreen

@Composable
fun MoveSmoothRoot(container: AppContainer) {
    val navigator = viewModel { Navigator() }
    val planner = viewModel { PlannerViewModel(container) }
    val state by planner.state.collectAsStateWithLifecycle()
    val settings by container.settings.current.collectAsStateWithLifecycle()
    val session by container.tracker.session.collectAsStateWithLifecycle()

    // Opening the app during a trip should land on the trip.
    LaunchedEffect(Unit) {
        if (container.tracker.session.value != null) navigator.resetTo(Screen.TRIP)
    }
    BackHandler(enabled = navigator.canGoBack) { navigator.back() }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { insets ->
        Box(modifier = Modifier.fillMaxSize().padding(insets).padding(horizontal = 16.dp)) {
            when (navigator.current) {
                Screen.HOME -> HomeScreen(
                    state = state,
                    settings = settings,
                    activeTrip = session,
                    planner = planner,
                    onSettingsChange = container.settings::update,
                    onFind = { planner.findOptions { navigator.open(Screen.OPTIONS) } },
                    onOpenTrip = { navigator.open(Screen.TRIP) },
                    onOpenSettings = { navigator.open(Screen.SETTINGS) },
                )
                Screen.OPTIONS -> OptionsScreen(
                    state = state,
                    now = container.clock.now(),
                    onBack = navigator::back,
                    onSelect = { planner.select(it); navigator.open(Screen.DETAIL) },
                )
                Screen.DETAIL -> DetailScreen(
                    plan = state.selected,
                    now = container.clock.now(),
                    rideApp = settings.rideApp.displayName,
                    replacesTrip = session != null,
                    onBack = navigator::back,
                    onStart = { planner.startTrip(); navigator.resetTo(Screen.TRIP) },
                )
                Screen.TRIP -> TripScreen(
                    container = container,
                    session = session,
                    rideApp = settings.rideApp.displayName,
                    isPlanning = state.isPlanning,
                    message = state.message,
                    onReplan = { planner.replan { navigator.open(Screen.OPTIONS) } },
                    onClose = { navigator.resetTo(Screen.HOME) },
                )
                Screen.SETTINGS -> SettingsScreen(
                    settings = settings,
                    onChange = container.settings::update,
                    onBack = navigator::back,
                )
            }
        }
    }
}
