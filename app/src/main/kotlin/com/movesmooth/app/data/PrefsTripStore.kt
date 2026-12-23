package com.movesmooth.app.data

import android.content.Context
import com.movesmooth.core.port.TripStore
import com.movesmooth.core.tracking.TripSession
import kotlinx.serialization.json.Json

class PrefsTripStore(context: Context) : TripStore {
    private val prefs = context.getSharedPreferences("trip", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    /** A trip saved by an incompatible older version is dropped rather than crashing the app. */
    override fun load(): TripSession? = prefs.getString(KEY, null)
        ?.let { runCatching { json.decodeFromString(TripSession.serializer(), it) }.getOrNull() }

    override fun save(session: TripSession?) {
        val value = session?.let { json.encodeToString(TripSession.serializer(), it) }
        prefs.edit().putString(KEY, value).apply()
    }

    private companion object {
        const val KEY = "active_trip"
    }
}
