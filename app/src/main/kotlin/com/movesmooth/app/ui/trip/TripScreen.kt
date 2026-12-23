package com.movesmooth.app.ui.trip

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.movesmooth.app.AppContainer
import com.movesmooth.app.BuildConfig
import com.movesmooth.app.data.ExternalApps
import com.movesmooth.app.trip.TripService
import com.movesmooth.app.ui.common.LegRow
import com.movesmooth.app.ui.common.Panel
import com.movesmooth.app.ui.common.SampleDataNote
import com.movesmooth.app.ui.common.SectionTitle
import com.movesmooth.app.ui.common.asTime
import com.movesmooth.app.ui.common.confirmLabel
import com.movesmooth.app.ui.common.detail
import com.movesmooth.app.ui.common.headline
import com.movesmooth.app.ui.common.icon
import com.movesmooth.app.ui.common.message
import com.movesmooth.core.tracking.Guidance
import com.movesmooth.core.tracking.Guide
import com.movesmooth.core.tracking.LiveUpdate
import com.movesmooth.core.tracking.PrimaryAction
import com.movesmooth.core.tracking.Stage
import com.movesmooth.core.tracking.TripSession
import com.movesmooth.core.tracking.Urgency

@Composable
fun TripScreen(
    container: AppContainer,
    session: TripSession?,
    rideApp: String,
    isPlanning: Boolean,
    message: String?,
    onReplan: () -> Unit,
    onClose: () -> Unit,
) {
    if (session == null) {
        LaunchedEffect(Unit) { onClose() }
        return
    }
    val context = LocalContext.current
    val tracker = container.tracker
    LaunchedEffect(session.plan.id) {
        TripService.startIfNeeded(context)
        tracker.followLive()
    }

    val endTrip = { tracker.stop(); onClose() }
    // session.updatedAt moves with every tick, which is what keeps the countdown fresh.
    val guidance = Guide.guidanceFor(session, session.updatedAt)

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(session.plan.destination.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
                if (session.stage != Stage.ARRIVED) {
                    Text("Arriving around ${session.plan.arriveAt.asTime()}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (session.stage != Stage.ARRIVED) TextButton(onClick = endTrip) { Text("End trip") }
        }

        Alerts(session, isPlanning, message, onReplan)

        NextStep(
            guidance = guidance,
            session = session,
            rideApp = rideApp,
            onAction = { action ->
                val apps = ExternalApps(context)
                val opened = when (action) {
                    PrimaryAction.ORDER_RIDE -> apps.openRide(container.rideProvider().handoff(session.currentLeg))
                    PrimaryAction.OPEN_DIRECTIONS -> apps.openDirections(session.currentLeg)
                    PrimaryAction.OPEN_WALLET -> apps.openWallet()
                }
                if (!opened) Toast.makeText(context, "No app on this phone can open that", Toast.LENGTH_LONG).show()
            },
            onConfirm = { if (session.stage == Stage.ARRIVED) endTrip() else tracker.stepDone() },
        )

        if (session.remainingLegs.isNotEmpty()) {
            SectionTitle("Then")
            Panel {
                session.remainingLegs.forEachIndexed { i, leg ->
                    if (i > 0) HorizontalDivider()
                    LegRow(leg, rideApp)
                }
            }
        }
        if (session.plan.hasSampleData) SampleDataNote()
        if (BuildConfig.DEBUG) TryDisruptions(session, container)
    }
}

@Composable
private fun Alerts(session: TripSession, isPlanning: Boolean, message: String?, onReplan: () -> Unit) {
    val reason = session.replanReason
    val late = session.plan.legs.drop(session.legIndex).firstOrNull { (session.delays[it.id] ?: 0) > 0 }
    if (reason == null && late == null) return

    Panel(modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive }, color = MaterialTheme.colorScheme.errorContainer) {
        val ink = MaterialTheme.colorScheme.onErrorContainer
        if (late != null) {
            Text("${late.line} is ${session.delays[late.id]} min late", color = ink, fontWeight = FontWeight.SemiBold)
            if (reason == null) Text("Your times are updated.", color = ink)
        }
        if (reason != null) {
            Text(reason.message(), color = ink, fontWeight = FontWeight.SemiBold)
            Button(onClick = onReplan, enabled = !isPlanning, modifier = Modifier.padding(top = 8.dp)) {
                Text(if (isPlanning) "Finding options…" else "See new options")
            }
            message?.let { Text(it, color = ink) }
        }
    }
}

/** The heart of the app: one thing to do, one button to help, one button to say it's done. */
@Composable
private fun NextStep(
    guidance: Guidance,
    session: TripSession,
    rideApp: String,
    onAction: (PrimaryAction) -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val urgent = guidance.urgency == Urgency.NOW
    val background = if (urgent) colors.primary else colors.surface
    val ink = if (urgent) colors.onPrimary else colors.onSurface

    Panel(color = background) {
        Icon(session.currentLeg.mode.icon, contentDescription = null, modifier = Modifier.size(40.dp), tint = ink)
        Text(
            guidance.headline(session),
            modifier = Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = ink,
        )
        Text(guidance.detail(session), modifier = Modifier.padding(top = 4.dp, bottom = 16.dp), style = MaterialTheme.typography.bodyLarge, color = ink)
    }
    guidance.action?.let { action ->
        Button(onClick = { onAction(action) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(action.label(rideApp))
        }
    }
    OutlinedButton(onClick = onConfirm, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
        Text(session.confirmLabel())
    }
}

private fun PrimaryAction.label(rideApp: String) = when (this) {
    PrimaryAction.ORDER_RIDE -> "Open $rideApp"
    PrimaryAction.OPEN_DIRECTIONS -> "Directions"
    PrimaryAction.OPEN_WALLET -> "Open wallet to tap"
}

/** Debug builds only. Lets you see how the app reacts before a live feed is connected. */
@Composable
private fun TryDisruptions(session: TripSession, container: AppContainer) {
    val open = session.plan.legs.drop(session.legIndex + if (session.stage == Stage.MOVING) 1 else 0)
    val target = open.firstOrNull { it.hasTimetable } ?: return
    SectionTitle("Try it (test builds only)")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { container.liveFeed.send(LiveUpdate.Delay(target.id, 12)) }) { Text("12 min late") }
        OutlinedButton(onClick = { container.liveFeed.send(LiveUpdate.Cancelled(target.id)) }) { Text("Cancelled") }
    }
}
