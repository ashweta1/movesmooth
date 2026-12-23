package com.movesmooth.core

import com.movesmooth.core.booking.Handoff
import com.movesmooth.core.booking.UberHandoffProvider
import com.movesmooth.core.tracking.TripEngine
import com.movesmooth.core.tracking.TripSession
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BookingTest {
    @Test fun `uber link fills in the drop-off and escapes it`() {
        val link = UberHandoffProvider("abc").handoff(rideTrainWalk().legs[0]) as Handoff.Link
        assertTrue(link.url.startsWith("https://m.uber.com/ul/?client_id=abc&action=setPickup&pickup=my_location&"))
        assertTrue("dropoff[nickname]=Palo%20Alto%20Station" in link.url)
        assertTrue("dropoff[formatted_address]=Caltrain%2C%20Palo%20Alto" in link.url)
    }
}

class SessionStorageTest {
    @Test fun `a trip survives being saved and loaded`() {
        val session = TripEngine().start(rideTrainWalk(), NOW)
        val json = Json.encodeToString(TripSession.serializer(), session)
        assertEquals(session, Json.decodeFromString(TripSession.serializer(), json))
    }
}
