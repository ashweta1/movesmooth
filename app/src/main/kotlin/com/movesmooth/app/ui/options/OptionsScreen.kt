package com.movesmooth.app.ui.options

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.movesmooth.app.ui.PlannerState
import com.movesmooth.app.ui.common.Panel
import com.movesmooth.app.ui.common.SampleDataNote
import com.movesmooth.app.ui.common.ScreenHeader
import com.movesmooth.app.ui.common.TripStrip
import com.movesmooth.app.ui.common.asDayAndTime
import com.movesmooth.app.ui.common.asDuration
import com.movesmooth.app.ui.common.asText
import com.movesmooth.app.ui.common.asTime
import com.movesmooth.app.ui.common.changesText
import com.movesmooth.app.ui.common.label
import com.movesmooth.core.model.RankedPlan
import com.movesmooth.core.model.TripPlan

@Composable
fun OptionsScreen(state: PlannerState, now: Long, onBack: () -> Unit, onSelect: (TripPlan) -> Unit) {
    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(state.toText, onBack)
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.options.any { it.plan.hasSampleData }) SampleDataNote()
            state.options.forEach { option -> OptionCard(option, now) { onSelect(option.plan) } }
        }
    }
}

@Composable
private fun OptionCard(option: RankedPlan, now: Long, onClick: () -> Unit) {
    val plan = option.plan
    Panel(onClick = onClick) {
        if (option.tags.isNotEmpty()) {
            Text(
                option.tags.joinToString(" · ") { it.label },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Text(plan.durationMinutes.asDuration(), modifier = Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(plan.price.asText(), style = MaterialTheme.typography.headlineSmall)
        }
        TripStrip(plan, modifier = Modifier.padding(vertical = 8.dp))
        Text(
            "Leave ${plan.leaveAt.asDayAndTime(now)}, arrive ${plan.arriveAt.asTime()}",
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            changesText(plan.changes) + if (plan.walkMinutes > 0) " · ${plan.walkMinutes} min walking" else "",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
