package com.movesmooth.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.DirectionsSubway
import androidx.compose.material.icons.rounded.LocalTaxi
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.movesmooth.app.ui.theme.color
import com.movesmooth.core.model.Leg
import com.movesmooth.core.model.TravelMode
import com.movesmooth.core.model.TripPlan
import com.movesmooth.core.text.asDuration
import com.movesmooth.core.text.asText
import com.movesmooth.core.text.asTime
import com.movesmooth.core.text.label
import com.movesmooth.core.text.paymentHint
import com.movesmooth.core.text.title

val TravelMode.icon: ImageVector
    get() = when (this) {
        TravelMode.WALK -> Icons.AutoMirrored.Rounded.DirectionsWalk
        TravelMode.RIDE_HAIL -> Icons.Rounded.LocalTaxi
        TravelMode.TRAIN -> Icons.Rounded.Train
        TravelMode.METRO -> Icons.Rounded.DirectionsSubway
        TravelMode.BUS -> Icons.Rounded.DirectionsBus
        TravelMode.DRIVE -> Icons.Rounded.DirectionsCar
    }

@Composable
fun ScreenHeader(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
        }
        Text(
            title,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text,
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp).semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
fun Panel(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surface,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    val tappable = if (onClick != null) Modifier.clip(shape).clickable(onClick = onClick) else Modifier
    Surface(modifier = modifier.fillMaxWidth().then(tappable), shape = shape, color = color) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

/** The whole trip as one line, each part coloured by mode and sized by how long it takes. */
@Composable
fun TripStrip(plan: TripPlan, modifier: Modifier = Modifier) {
    val spoken = "Route: " + plan.legs.joinToString(", then ") { "${it.mode.label} ${it.durationMinutes} minutes" }
    Row(
        modifier = modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (leg in plan.legs) {
            // A floor keeps short walks wide enough to show their icon.
            Column(
                modifier = Modifier.weight(leg.durationMinutes.coerceAtLeast(plan.durationMinutes / 7 + 1).toFloat()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(leg.mode.icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = leg.mode.color())
                Box(
                    modifier = Modifier.padding(top = 4.dp).fillMaxWidth().height(6.dp)
                        .background(leg.mode.color(), RoundedCornerShape(3.dp)),
                )
            }
        }
    }
}

@Composable
fun LegRow(leg: Leg, rideApp: String, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            modifier = Modifier.size(36.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(leg.mode.icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = leg.mode.color())
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(leg.title(rideApp), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            val facts = listOfNotNull(
                leg.durationMinutes.asDuration(),
                leg.price.asText().takeUnless { leg.price.isFree },
                leg.headsign,
            )
            Text(facts.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            leg.paymentHint()?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(leg.departAt.asTime(), style = MaterialTheme.typography.bodyMedium)
    }
}

/** Says where the times come from, so nobody mistakes sample times for real ones. */
@Composable
fun DataNote(isSample: Boolean, modifier: Modifier = Modifier) {
    Text(
        if (isSample) "Sample times and estimated prices. To see real ones, add a Google Maps key in Settings."
        else "Routes and times from Google Maps. Ride prices and some fares are estimates. Live delays aren't connected yet.",
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
