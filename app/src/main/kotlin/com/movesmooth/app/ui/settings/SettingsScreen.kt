package com.movesmooth.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.movesmooth.app.data.AppSettings
import com.movesmooth.app.ui.common.Panel
import com.movesmooth.app.ui.common.ScreenHeader
import com.movesmooth.app.ui.common.SectionTitle
import com.movesmooth.core.booking.RideProviderId

@Composable
fun SettingsScreen(settings: AppSettings, onChange: ((AppSettings) -> AppSettings) -> Unit, onBack: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().imePadding()) {
        ScreenHeader("Settings", onBack)
        Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            SectionTitle("Google Maps key")
            OutlinedTextField(
                value = settings.googleKey,
                onValueChange = { text -> onChange { it.copy(googleKey = text.trim()) } },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Key") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            )
            Text(
                if (settings.googleKey.isBlank()) "Without a key, the app shows sample times."
                else "Using real routes and timetables. The key stays on this phone.",
                modifier = Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            SectionTitle("Ride app")
            Panel {
                RideProviderId.entries.forEach { provider ->
                    val selected = settings.rideApp == provider
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .selectable(selected = selected, role = Role.RadioButton, onClick = { onChange { it.copy(rideApp = provider) } }),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RadioButton(selected = selected, onClick = null)
                        Text(provider.displayName, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            Text(
                "You confirm and pay in the ride app. Move Smooth never sees your payment details.",
                modifier = Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            SectionTitle("Longest walk")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 10, 20, 30).forEach { minutes ->
                    FilterChip(
                        selected = settings.preferences.maxWalkMinutes == minutes,
                        onClick = { onChange { it.copy(preferences = it.preferences.copy(maxWalkMinutes = minutes)) } },
                        label = { Text("$minutes min") },
                    )
                }
            }
        }
    }
}
