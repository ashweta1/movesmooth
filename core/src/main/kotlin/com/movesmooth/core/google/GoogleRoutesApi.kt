package com.movesmooth.core.google

import com.movesmooth.core.model.EpochMillis
import com.movesmooth.core.model.GeoPoint
import com.movesmooth.core.model.Rfc3339
import com.movesmooth.core.model.TravelMode
import com.movesmooth.core.port.HttpClient
import com.movesmooth.core.port.RouteException
import com.movesmooth.core.port.RouteProblem
import kotlin.math.roundToInt
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

internal data class RoadRoute(val meters: Int, val minutes: Int)

internal data class TransitRoute(val steps: List<TransitStep>, val fareCents: Int?)

internal sealed interface TransitStep {
    data class Walk(val seconds: Int, val meters: Int) : TransitStep
    data class Ride(
        val mode: TravelMode,
        val from: Stop,
        val to: Stop,
        val departAt: EpochMillis,
        val arriveAt: EpochMillis,
        val agency: String,
        val lineName: String,
        val headsign: String?,
        val meters: Int,
    ) : TransitStep
}

internal data class Stop(val name: String, val point: GeoPoint)

internal sealed interface When {
    data class Depart(val at: EpochMillis) : When
    data class Arrive(val at: EpochMillis) : When
}

/**
 * The two Google Routes calls the planner needs.
 * Format: https://developers.google.com/maps/documentation/routes/transit-route
 */
internal class GoogleRoutesApi(private val http: HttpClient, private val apiKey: String) {

    suspend fun transit(from: GeoPoint, to: GeoPoint, time: When, modes: Set<TravelMode>): List<TransitRoute> {
        val allowed = googleModes(modes)
        if (allowed.isEmpty()) return emptyList()
        val body = buildJsonObject {
            endpoints(from, to)
            put("travelMode", "TRANSIT")
            put("computeAlternativeRoutes", true)
            when (time) {
                is When.Depart -> put("departureTime", Rfc3339.format(time.at))
                is When.Arrive -> put("arrivalTime", Rfc3339.format(time.at))
            }
            if (allowed.size < ALL_GOOGLE_MODES) {
                putJsonObject("transitPreferences") {
                    putJsonArray("allowedTravelModes") { allowed.forEach { add(JsonPrimitive(it)) } }
                }
            }
        }
        return call(body, TRANSIT_FIELDS).mapNotNull(::parseTransit)
    }

    /** Driving uses current traffic. Walking has no traffic setting. */
    suspend fun road(from: GeoPoint, to: GeoPoint, walking: Boolean = false): RoadRoute? {
        val body = buildJsonObject {
            endpoints(from, to)
            put("travelMode", if (walking) "WALK" else "DRIVE")
            if (!walking) put("routingPreference", "TRAFFIC_AWARE")
        }
        val route = call(body, "routes.duration,routes.distanceMeters").firstOrNull() ?: return null
        val seconds = route.text("duration")?.asSeconds() ?: return null
        return RoadRoute(route.int("distanceMeters"), (seconds / 60.0).roundToInt().coerceAtLeast(1))
    }

    private suspend fun call(body: JsonObject, fields: String): List<JsonObject> {
        val response = http.postJson(
            URL,
            mapOf("X-Goog-Api-Key" to apiKey, "X-Goog-FieldMask" to fields),
            body.toString(),
        )
        when (response.code) {
            200 -> Unit
            // Google answers 400 for a malformed key and 403 for one without access or billing.
            400, 401, 403 -> throw RouteException(RouteProblem.KEY_REJECTED, googleMessage(response.body))
            429 -> throw RouteException(RouteProblem.LIMIT_REACHED, googleMessage(response.body))
            else -> throw RouteException(RouteProblem.UNAVAILABLE, googleMessage(response.body))
        }
        val root = runCatching { Json.parseToJsonElement(response.body) as JsonObject }.getOrNull()
            ?: throw RouteException(RouteProblem.UNAVAILABLE, null)
        return root.array("routes") // Absent when there is no route.
    }

    private fun googleMessage(body: String): String? = runCatching {
        (Json.parseToJsonElement(body) as JsonObject).obj("error")?.text("message")
    }.getOrNull()

    private fun JsonObjectBuilder.endpoints(from: GeoPoint, to: GeoPoint) {
        for ((name, point) in listOf("origin" to from, "destination" to to)) {
            putJsonObject(name) {
                putJsonObject("location") {
                    putJsonObject("latLng") {
                        put("latitude", point.lat)
                        put("longitude", point.lng)
                    }
                }
            }
        }
    }

    private fun parseTransit(route: JsonObject): TransitRoute? {
        val steps = route.array("legs").flatMap { it.array("steps") }.map { step ->
            val details = step.obj("transitDetails")
            // A step we can't read makes the whole route unsafe to show.
            if (details == null) TransitStep.Walk(step.text("staticDuration")?.asSeconds() ?: 0, step.int("distanceMeters"))
            else parseRide(details, step.int("distanceMeters")) ?: return null
        }
        if (steps.none { it is TransitStep.Ride }) return null
        val fare = route.obj("travelAdvisory")?.obj("transitFare")?.takeIf { it.text("currencyCode") == "USD" }
        val cents = fare?.let { (it.text("units")?.toIntOrNull() ?: 0) * 100 + it.int("nanos") / 10_000_000 }
        return TransitRoute(steps, cents)
    }

    private fun parseRide(details: JsonObject, meters: Int): TransitStep.Ride? {
        val stops = details.obj("stopDetails") ?: return null
        val line = details.obj("transitLine")
        return TransitStep.Ride(
            mode = travelMode(line?.obj("vehicle")?.text("type")),
            from = stops.obj("departureStop")?.asStop() ?: return null,
            to = stops.obj("arrivalStop")?.asStop() ?: return null,
            departAt = stops.text("departureTime")?.let(Rfc3339::parse) ?: return null,
            arriveAt = stops.text("arrivalTime")?.let(Rfc3339::parse) ?: return null,
            agency = line?.array("agencies")?.firstOrNull()?.text("name").orEmpty(),
            lineName = line?.text("nameShort") ?: line?.text("name").orEmpty(),
            headsign = details.text("headsign"),
            meters = meters,
        )
    }

    private fun JsonObject.asStop(): Stop? {
        val at = obj("location")?.obj("latLng") ?: return null
        val lat = at.text("latitude")?.toDoubleOrNull() ?: return null
        val lng = at.text("longitude")?.toDoubleOrNull() ?: return null
        return Stop(text("name") ?: "Stop", GeoPoint(lat, lng))
    }

    private fun travelMode(vehicle: String?): TravelMode = when (vehicle) {
        "HEAVY_RAIL", "COMMUTER_TRAIN", "RAIL", "LONG_DISTANCE_TRAIN", "HIGH_SPEED_TRAIN" -> TravelMode.TRAIN
        "SUBWAY", "METRO_RAIL", "LIGHT_RAIL", "TRAM", "MONORAIL", "CABLE_CAR" -> TravelMode.METRO
        else -> TravelMode.BUS
    }

    private fun googleModes(modes: Set<TravelMode>): Set<String> = buildSet {
        if (TravelMode.TRAIN in modes) add("TRAIN")
        if (TravelMode.METRO in modes) { add("SUBWAY"); add("LIGHT_RAIL") }
        if (TravelMode.BUS in modes) add("BUS")
    }

    private companion object {
        const val URL = "https://routes.googleapis.com/directions/v2:computeRoutes"
        const val ALL_GOOGLE_MODES = 4
        const val TRANSIT_FIELDS = "routes.legs.steps.travelMode,routes.legs.steps.staticDuration," +
            "routes.legs.steps.distanceMeters,routes.legs.steps.transitDetails,routes.travelAdvisory.transitFare"
    }
}

private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject
private fun JsonObject.array(key: String): List<JsonObject> = (this[key] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
private fun JsonObject.text(key: String): String? = (this[key] as? JsonElement as? JsonPrimitive)?.contentOrNull
private fun JsonObject.int(key: String): Int = text(key)?.toDoubleOrNull()?.toInt() ?: 0

/** Durations arrive as "123s". */
private fun String.asSeconds(): Int? = removeSuffix("s").toDoubleOrNull()?.toInt()
