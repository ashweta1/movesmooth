package com.movesmooth.app.ui.home

import android.Manifest
import android.app.TimePickerDialog
import android.content.Context
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.movesmooth.app.data.AppSettings
import com.movesmooth.app.data.hasLocationPermission
import com.movesmooth.app.ui.PlaceField
import com.movesmooth.app.ui.PlannerState
import com.movesmooth.app.ui.PlannerViewModel
import com.movesmooth.app.ui.common.Panel
import com.movesmooth.app.ui.common.SectionTitle
import com.movesmooth.app.ui.common.asTime
import com.movesmooth.app.ui.common.icon
import com.movesmooth.app.ui.common.label
import com.movesmooth.core.model.Place
import com.movesmooth.core.model.Priority
import com.movesmooth.core.model.TravelMode
import com.movesmooth.core.tracking.TripSession
import java.util.Calendar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    state: PlannerState,
    settings: AppSettings,
    activeTrip: TripSession?,
    planner: PlannerViewModel,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    onFind: () -> Unit,
    onOpenTrip: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) planner.useCurrentLocation() else planner.locationRefused()
    }
    val locate = {
        focus.clearFocus()
        if (context.hasLocationPermission()) planner.useCurrentLocation()
        else askLocation.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    Column(modifier = Modifier.fillMaxSize().imePadding()) {
        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Where to?",
                    modifier = Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                IconButton(onClick = onOpenSettings) { Icon(Icons.Rounded.Settings, contentDescription = "Settings") }
            }

            if (activeTrip != null) ActiveTripBanner(activeTrip, onOpenTrip)

            Panel {
                PlaceInput("From", state.fromText, onFocus = { planner.focus(PlaceField.FROM) }, onChange = { planner.edit(PlaceField.FROM, it) }) {
                    IconButton(onClick = locate, enabled = !state.isLocating) {
                        Icon(Icons.Rounded.MyLocation, contentDescription = "Use my current location")
                    }
                }
                PlaceInput("To", state.toText, onFocus = { planner.focus(PlaceField.TO) }, onChange = { planner.edit(PlaceField.TO, it) })
            }
            state.message?.let {
                Text(it, modifier = Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            // Suggestions stay out of the way once both ends are chosen.
            if (state.editing != null || state.to == null) {
                SectionTitle(if (state.editing == PlaceField.FROM) "Start from" else "Go to")
                Panel {
                    if (state.suggestions.isEmpty()) Text("No matches. Try a street address.")
                    state.suggestions.forEach { place -> SuggestionRow(place) { focus.clearFocus(); planner.choose(place) } }
                }
            }

            SectionTitle("When")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = state.arriveBy == null, onClick = { planner.setArriveBy(null) }, label = { Text("Leave now") })
                FilterChip(
                    selected = state.arriveBy != null,
                    onClick = { pickTime(context, planner::setArriveBy) },
                    label = { Text(state.arriveBy?.let { "Arrive by ${it.asTime()}" } ?: "Arrive by…") },
                )
            }

            SectionTitle("What matters most")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Priority.entries.forEach { priority ->
                    FilterChip(
                        selected = settings.preferences.priority == priority,
                        onClick = { onSettingsChange { it.copy(preferences = it.preferences.copy(priority = priority)) } },
                        label = { Text(priority.label) },
                    )
                }
            }

            SectionTitle("Ways to travel")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 16.dp)) {
                TravelMode.entries.forEach { mode ->
                    val on = mode in settings.preferences.allowedModes
                    FilterChip(
                        selected = on,
                        onClick = {
                            onSettingsChange {
                                val modes = it.preferences.allowedModes
                                it.copy(preferences = it.preferences.copy(allowedModes = if (on) modes - mode else modes + mode))
                            }
                        },
                        label = { Text(mode.label) },
                        leadingIcon = { Icon(mode.icon, contentDescription = null) },
                    )
                }
            }
        }

        Button(
            onClick = { focus.clearFocus(); onFind() },
            enabled = state.canPlan,
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp).heightIn(min = 52.dp),
        ) {
            Text(if (state.isPlanning) "Finding options…" else "Show options")
        }
    }
}

@Composable
private fun PlaceInput(
    label: String,
    text: String,
    onFocus: () -> Unit,
    onChange: (String) -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    OutlinedTextField(
        value = text,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).onFocusChanged { if (it.isFocused) onFocus() },
        label = { Text(label) },
        trailingIcon = trailing,
        singleLine = true,
    )
}

@Composable
private fun SuggestionRow(place: Place, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Place, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column {
            Text(place.name, style = MaterialTheme.typography.bodyLarge)
            Text(place.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ActiveTripBanner(session: TripSession, onOpen: () -> Unit) {
    Panel(
        modifier = Modifier.padding(bottom = 12.dp),
        onClick = onOpen,
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Text("On your way to ${session.plan.destination.name}", color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.SemiBold)
        Text("Tap to go back to your trip", color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

/** A time that has already gone today means tomorrow. */
private fun pickTime(context: Context, onPicked: (Long) -> Unit) {
    val now = Calendar.getInstance()
    TimePickerDialog(
        context,
        { _, hour, minute ->
            val picked = Calendar.getInstance()
            picked.set(Calendar.HOUR_OF_DAY, hour)
            picked.set(Calendar.MINUTE, minute)
            picked.set(Calendar.SECOND, 0)
            picked.set(Calendar.MILLISECOND, 0)
            if (picked.timeInMillis <= System.currentTimeMillis()) picked.add(Calendar.DAY_OF_YEAR, 1)
            onPicked(picked.timeInMillis)
        },
        (now.get(Calendar.HOUR_OF_DAY) + 2) % 24, 0, DateFormat.is24HourFormat(context),
    ).show()
}
