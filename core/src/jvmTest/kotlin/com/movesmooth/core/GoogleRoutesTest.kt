package com.movesmooth.core

import com.movesmooth.core.google.GoogleRouteSource
import com.movesmooth.core.model.*
import com.movesmooth.core.port.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Answers like Google does, using the response format in Google's documentation. */
private class FakeGoogle(private val code: Int = 200, private val transitFromHome: Boolean = true) : HttpClient {
    val bodies = mutableListOf<String>()

    override suspend fun postJson(url: String, headers: Map<String, String>, body: String): HttpResponse {
        bodies += body
        check(headers["X-Goog-Api-Key"] == "test-key" && !headers["X-Goog-FieldMask"].isNullOrBlank())
        if (code != 200) return HttpResponse(code, """{"error":{"message":"API key not valid"}}""")
        val answer = when {
            "\"DRIVE\"" in body -> """{"routes":[{"distanceMeters":4000,"duration":"600s"}]}"""
            "\"latitude\":37.43," in body -> if (transitFromHome) fromHome() else "{}"
            else -> fromStation()
        }
        return HttpResponse(200, answer)
    }

    private fun at(min: Int) = Rfc3339.format(NOW + min.minutes)
    private fun walk(seconds: Int) = """{"travelMode":"WALK","staticDuration":"${seconds}s","distanceMeters":${seconds}}"""
    private fun ride(a: String, aLat: Double, b: String, bLat: Double, dep: Int, arr: Int, agency: String, line: String, type: String) =
        """{"travelMode":"TRANSIT","distanceMeters":9000,"staticDuration":"900s","transitDetails":{"headsign":"San Francisco","stopDetails":{
           "departureStop":{"name":"$a","location":{"latLng":{"latitude":$aLat,"longitude":-122.16}}},
           "arrivalStop":{"name":"$b","location":{"latLng":{"latitude":$bLat,"longitude":-122.3925}}},
           "departureTime":"${at(dep)}","arrivalTime":"${at(arr)}"},
           "transitLine":{"agencies":[{"name":"$agency"}],"name":"$line","nameShort":"$line","vehicle":{"type":"$type"}}}}"""
    private fun train(dep: Int, arr: Int) = ride("Palo Alto", 37.4434, "22nd Street", 37.7573, dep, arr, "Caltrain", "Local", "HEAVY_RAIL")
    private val muni = ride("22nd St", 37.7573, "Valencia St", 37.7610, 80, 95, "San Francisco Municipal Transportation Agency", "48", "BUS")
    private fun route(vararg steps: String) = """{"routes":[{"legs":[{"steps":[${steps.joinToString(",")}]}]}]}"""

    private fun fromHome() = route(
        walk(120), walk(180),
        ride("Home stop", 37.43, "Palo Alto", 37.4434, 10, 25, "SamTrans", "ECR", "BUS"),
        train(35, 75), walk(60), muni, walk(120),
    )
    private fun fromStation() = route(walk(30), train(25, 65), muni, walk(120))
}

class GoogleRoutesTest {
    private fun plans(http: HttpClient, r: TripRequest = request()) =
        runBlocking { GoogleRouteSource(http, "test-key").candidates(r) }

    @Test fun `timestamps round trip`() {
        assertEquals("2026-12-23T17:00:00Z", Rfc3339.format(NOW))
        for (text in listOf("2024-02-29T23:59:59Z", "2027-01-01T00:00:00Z", "1970-01-01T00:00:00Z")) {
            assertEquals(text, Rfc3339.format(Rfc3339.parse(text)!!))
        }
        assertEquals(NOW, Rfc3339.parse("2026-12-23T17:00:00.123Z"))
        assertNull(Rfc3339.parse("tomorrow"))
    }

    @Test fun `google transit becomes a timed plan`() {
        val plan = plans(FakeGoogle(), request(modes = setOf(TravelMode.WALK, TravelMode.BUS, TravelMode.TRAIN))).single()
        assertEquals(
            listOf(TravelMode.WALK, TravelMode.BUS, TravelMode.TRAIN, TravelMode.WALK, TravelMode.BUS, TravelMode.WALK),
            plan.legs.map { it.mode },
        )
        assertEquals("walk pieces are joined", 5, plan.legs[0].durationMinutes)
        assertEquals("four minutes in hand", NOW + 1.minutes, plan.leaveAt)
        assertEquals(NOW + 97.minutes, plan.arriveAt)
        assertEquals("Caltrain" to 850, plan.legs[2].line to plan.legs[2].price.lowCents)
        assertEquals("Bus 48", plan.legs[4].line)
        assertFalse(plan.hasSampleData)
    }

    @Test fun `rides are joined to trains at both ends`() {
        val all = plans(FakeGoogle())
        val shapes = all.map { p -> p.legs.map { it.mode } }
        assertTrue(listOf(TravelMode.RIDE_HAIL) in shapes)
        val rideTrainRide = all.first { p -> p.legs.map { it.mode } == listOf(TravelMode.RIDE_HAIL, TravelMode.TRAIN, TravelMode.RIDE_HAIL) }
        assertEquals("catches the earlier train", NOW + 25.minutes, rideTrainRide.legs[1].departAt)
        assertEquals(NOW + 6.minutes, rideTrainRide.leaveAt)
        assertEquals(NOW + 82.minutes, rideTrainRide.arriveAt)
        for (p in all) p.legs.zipWithNext { a, b -> assertTrue(b.departAt >= a.arriveAt) }
    }

    @Test fun `still suggests a ride to the train when no bus serves home`() {
        val inTheHills = HOME.copy(point = GeoPoint(37.43, -122.18))
        val all = plans(FakeGoogle(transitFromHome = false), request(from = inTheHills))
        assertTrue(all.any { p -> p.legs.map { it.mode }.take(2) == listOf(TravelMode.RIDE_HAIL, TravelMode.TRAIN) })
    }

    @Test fun `stays within seven calls and never sends both times`() {
        val google = FakeGoogle()
        plans(google, request(time = TripTime.ArriveBy(NOW + 120.minutes)))
        assertTrue("${google.bodies.size}", google.bodies.size <= 7)
        assertTrue(google.bodies.any { "arrivalTime" in it })
        assertFalse(google.bodies.any { "departureTime" in it })
    }

    @Test fun `a rejected key is reported, not hidden behind sample data`() {
        val problem = runCatching { plans(FakeGoogle(code = 403)) }.exceptionOrNull() as RouteException
        assertEquals(RouteProblem.KEY_REJECTED, problem.problem)
        assertEquals("API key not valid", problem.serviceMessage)
    }
}
