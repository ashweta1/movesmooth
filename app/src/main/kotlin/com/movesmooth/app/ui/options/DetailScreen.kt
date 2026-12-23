package com.movesmooth.app.ui.options

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.movesmooth.app.ui.common.LegRow
import com.movesmooth.app.ui.common.Panel
import com.movesmooth.app.ui.common.SampleDataNote
import com.movesmooth.app.ui.common.ScreenHeader
import com.movesmooth.app.ui.common.TripStrip
import com.movesmooth.app.ui.common.asDayAndTime
import com.movesmooth.app.ui.common.asDuration
import com.movesmooth.app.ui.common.asText
import com.movesmooth.app.ui.common.asTime
import com.movesmooth.core.model.TripPlan

@Composable
fun DetailScreen(
    plan: TripPlan?,
    now: Long,
    rideApp: String,
    replacesTrip: Boolean,
    onBack: () -> Unit,
    onStart: () -> Unit,
) {
    if (plan == null) return
    // Tracking works without these, just less well, so the trip starts whatever the answer.
    val askPermissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { onStart() }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader("Your plan", onBack)
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Panel {
                Text("Leave ${plan.leaveAt.asDayAndTime(now)}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Arrive ${plan.arriveAt.asTime()} · ${plan.durationMinutes.asDuration()} · ${plan.price.asText()}")
                TripStrip(plan, modifier = Modifier.padding(top = 12.dp))
            }
            Panel {
                plan.legs.forEachIndexed { i, leg ->
                    if (i > 0) HorizontalDivider()
                    LegRow(leg, rideApp)
                }
            }
            if (plan.hasSampleData) SampleDataNote()
        }
        Button(
            onClick = { askPermissions.launch(tripPermissions()) },
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp).heightIn(min = 52.dp),
        ) {
            Text(if (replacesTrip) "Switch to this plan" else "Track this trip")
        }
    }
}

/** Android skips the question for anything already granted. */
private fun tripPermissions(): Array<String> = buildList {
    add(Manifest.permission.ACCESS_FINE_LOCATION)
    add(Manifest.permission.ACCESS_COARSE_LOCATION)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
}.toTypedArray()
