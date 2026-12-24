package com.movesmooth.core.sample

import com.movesmooth.core.model.EpochMillis
import com.movesmooth.core.model.GeoPoint
import com.movesmooth.core.model.Leg
import com.movesmooth.core.model.MINUTE_MS
import com.movesmooth.core.model.Payment
import com.movesmooth.core.model.Place
import com.movesmooth.core.model.PriceRange
import com.movesmooth.core.model.TravelMode
import com.movesmooth.core.model.minutes
import kotlin.math.abs

/**
 * A cut-down Bay Area rail network so the app works with no API keys.
 *
 * Stations are real with approximate coordinates. Departure times are INVENTED from a fixed
 * interval. Every leg built here is marked as sample data and the app labels it.
 */
data class Station(val place: Place, val minutesFromStart: Int, val fareZone: Int = 0)

class SampleLine(
    val name: String,
    val mode: TravelMode,
    /** Ordered from the northern end to the southern end. */
    val stations: List<Station>,
    private val headwayMinutes: Int,
    private val northSign: String,
    private val southSign: String,
    private val fareCents: (from: Station, to: Station, at: EpochMillis) -> Int,
) {
    fun legFrom(from: Station, to: Station, readyAt: EpochMillis): Leg {
        val northbound = to.minutesFromStart < from.minutesFromStart
        val offset = if (northbound) stations.last().minutesFromStart - from.minutesFromStart else from.minutesFromStart
        val departAt = nextDeparture(readyAt, offset)
        return Leg(
            id = "",
            mode = mode,
            from = from.place,
            to = to.place,
            departAt = departAt,
            arriveAt = departAt + abs(to.minutesFromStart - from.minutesFromStart).minutes,
            price = PriceRange.fixed(fareCents(from, to, departAt)),
            payment = Payment.TAP_ON_AND_OFF,
            line = name,
            headsign = if (northbound) northSign else southSign,
            distanceMeters = from.place.point.metersTo(to.place.point).toInt(),
            isSampleData = true,
        )
    }

    /** The fare between the stations closest to two points. */
    fun fareNear(from: GeoPoint, to: GeoPoint, at: EpochMillis): Int {
        fun closest(point: GeoPoint) = stations.minBy { it.place.point.metersTo(point) }
        return fareCents(closest(from), closest(to), at)
    }

    private fun nextDeparture(readyAt: EpochMillis, offsetMinutes: Int): EpochMillis {
        val interval = headwayMinutes * MINUTE_MS
        val phase = (offsetMinutes % headwayMinutes) * MINUTE_MS
        val runs = (readyAt - phase + interval - 1).floorDiv(interval)
        return runs * interval + phase
    }
}

object SampleNetwork {

    private fun station(name: String, lat: Double, lng: Double, minute: Int, zone: Int = 0, operator: String = "Caltrain") =
        Station(Place("$name Station", "$operator, $name", GeoPoint(lat, lng)), minute, zone)

    /** Adult one-way fares by number of zones. Source: caltrain.com/fares, read December 2026. */
    private val caltrainFares2026 = listOf(400, 625, 850, 1075, 1300, 1525)
    private val caltrainFares2027 = listOf(400, 650, 900, 1150, 1400, 1650)
    private const val START_OF_2027: EpochMillis = 1_798_790_400_000L // midnight in San Francisco

    val caltrain = SampleLine(
        name = "Caltrain",
        mode = TravelMode.TRAIN,
        stations = listOf(
            station("San Francisco", 37.7764, -122.3943, 0, 1),
            station("22nd Street", 37.7573, -122.3925, 5, 1),
            station("South San Francisco", 37.6556, -122.4050, 14, 1),
            station("San Bruno", 37.6311, -122.4118, 18, 1),
            station("Millbrae", 37.5999, -122.3866, 22, 2),
            station("Burlingame", 37.5795, -122.3449, 27, 2),
            station("San Mateo", 37.5681, -122.3240, 30, 2),
            station("Hillsdale", 37.5427, -122.3017, 34, 2),
            station("San Carlos", 37.5077, -122.2600, 40, 2),
            station("Redwood City", 37.4854, -122.2317, 45, 2),
            station("Menlo Park", 37.4546, -122.1823, 50, 3),
            station("Palo Alto", 37.4434, -122.1651, 53, 3),
            station("California Avenue", 37.4293, -122.1419, 57, 3),
            station("San Antonio", 37.4072, -122.1071, 61, 3),
            station("Mountain View", 37.3945, -122.0763, 65, 3),
            station("Sunnyvale", 37.3784, -122.0308, 70, 3),
            station("Santa Clara", 37.3532, -121.9366, 78, 4),
            station("San Jose Diridon", 37.3299, -121.9025, 85, 4),
        ),
        headwayMinutes = 30,
        northSign = "Northbound to San Francisco",
        southSign = "Southbound to San Jose",
        fareCents = { a, b, at ->
            val fares = if (at < START_OF_2027) caltrainFares2026 else caltrainFares2027
            fares[abs(a.fareZone - b.fareZone)]
        },
    )

    /** The stretch of BART that meets Caltrain at Millbrae. Fares here are rough estimates. */
    val bart = SampleLine(
        name = "BART",
        mode = TravelMode.METRO,
        stations = listOf(
            station("Embarcadero", 37.7929, -122.3971, 0, operator = "BART"),
            station("Powell Street", 37.7844, -122.4080, 3, operator = "BART"),
            station("Civic Center", 37.7796, -122.4139, 5, operator = "BART"),
            station("16th Street Mission", 37.7651, -122.4197, 8, operator = "BART"),
            station("24th Street Mission", 37.7522, -122.4184, 10, operator = "BART"),
            station("Glen Park", 37.7331, -122.4338, 13, operator = "BART"),
            station("Balboa Park", 37.7215, -122.4475, 16, operator = "BART"),
            station("Daly City", 37.7061, -122.4690, 20, operator = "BART"),
            station("San Bruno BART", 37.6378, -122.4161, 31, operator = "BART"),
            station("Millbrae BART", 37.5999, -122.3868, 37, operator = "BART"),
        ),
        headwayMinutes = 20,
        northSign = "Northbound to San Francisco",
        southSign = "Southbound to Millbrae",
        fareCents = { a, b, _ -> 250 + abs(a.minutesFromStart - b.minutesFromStart) * 10 },
    )

    val lines = listOf(caltrain, bart)

    /** Shown before the traveller types anything, and used when address lookup is unavailable. */
    val places = listOf(
        Place("Dandelion Chocolate, Valencia", "740 Valencia St, San Francisco, CA", GeoPoint(37.7610, -122.4218)),
        Place("Dandelion Chocolate, 16th St Factory", "2600 16th St, San Francisco, CA", GeoPoint(37.7659, -122.4111)),
        Place("Ferry Building", "1 Ferry Building, San Francisco, CA", GeoPoint(37.7955, -122.3937)),
        Place("Oracle Park", "24 Willie Mays Plaza, San Francisco, CA", GeoPoint(37.7786, -122.3893)),
        Place("SFMOMA", "151 3rd St, San Francisco, CA", GeoPoint(37.7857, -122.4011)),
        Place("Stanford Shopping Center", "660 Stanford Shopping Center, Palo Alto, CA", GeoPoint(37.4433, -122.1716)),
        Place("Downtown Mountain View", "200 Castro St, Mountain View, CA", GeoPoint(37.3937, -122.0790)),
        Place("SAP Center", "525 W Santa Clara St, San Jose, CA", GeoPoint(37.3328, -121.9012)),
    )
}
