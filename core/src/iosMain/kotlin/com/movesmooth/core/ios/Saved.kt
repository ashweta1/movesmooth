package com.movesmooth.core.ios

import com.movesmooth.core.model.TravelPreferences
import com.movesmooth.core.tracking.TripSession
import kotlinx.serialization.json.Json

/** Turns core types into text for storage. Swift can't call the generated serializers itself. */
object Saved {
    private val json = Json { ignoreUnknownKeys = true }

    fun defaultPreferences() = TravelPreferences()

    fun encodeSession(session: TripSession): String = json.encodeToString(TripSession.serializer(), session)

    /** Null when the text came from an incompatible older version. */
    fun decodeSession(text: String): TripSession? =
        runCatching { json.decodeFromString(TripSession.serializer(), text) }.getOrNull()

    fun encodePreferences(preferences: TravelPreferences): String =
        json.encodeToString(TravelPreferences.serializer(), preferences)

    fun decodePreferences(text: String): TravelPreferences? =
        runCatching { json.decodeFromString(TravelPreferences.serializer(), text) }.getOrNull()
}
