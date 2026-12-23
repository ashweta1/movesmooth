package com.movesmooth.app.data

import android.content.Context
import com.movesmooth.core.booking.RideProviderId
import com.movesmooth.core.model.TravelPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class AppSettings(
    val preferences: TravelPreferences = TravelPreferences(),
    val rideApp: RideProviderId = RideProviderId.UBER,
    /** The traveller's own key. Kept only on this phone, never in the code or the build. */
    val googleKey: String = "",
)

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val state = MutableStateFlow(load())
    val current: StateFlow<AppSettings> = state.asStateFlow()

    fun update(change: (AppSettings) -> AppSettings) {
        val next = change(state.value)
        state.value = next
        prefs.edit().putString(KEY, json.encodeToString(AppSettings.serializer(), next)).apply()
    }

    private fun load(): AppSettings = prefs.getString(KEY, null)
        ?.let { runCatching { json.decodeFromString(AppSettings.serializer(), it) }.getOrNull() }
        ?: AppSettings()

    private companion object {
        const val KEY = "app_settings"
    }
}
