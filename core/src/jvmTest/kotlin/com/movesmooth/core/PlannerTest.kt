package com.movesmooth.core

import com.movesmooth.core.model.*
import com.movesmooth.core.planning.TripPlanner
import com.movesmooth.core.sample.SampleRouteSource
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlannerTest {
    private val planner = TripPlanner(SampleRouteSource())
    private fun options(r: TripRequest) = runBlocking { planner.options(r) }

    @Test fun `dandelion trip offers a direct ride and at least one rail option`() {
        val plans = options(request()).map { it.plan }
        assertTrue(plans.size in 2..4)
        assertTrue(plans.any { p -> p.legs.size == 1 && p.legs[0].mode == TravelMode.RIDE_HAIL })
        assertTrue(plans.any { p -> p.legs.any { it.mode == TravelMode.TRAIN } })
    }

    @Test fun `legs never overlap and never go back in time`() {
        for (plan in runBlocking { SampleRouteSource().candidates(request()) }) {
            assertTrue(plan.leaveAt >= NOW)
            plan.legs.zipWithNext { a, b -> assertTrue("${plan.id}", b.departAt >= a.arriveAt) }
        }
    }

    @Test fun `modes that are switched off never appear`() {
        val modes = setOf(TravelMode.WALK, TravelMode.TRAIN, TravelMode.BUS)
        val used = options(request(modes = modes)).flatMap { it.plan.legs }.map { it.mode }.toSet()
        assertTrue(used.isNotEmpty())
        assertTrue(modes.containsAll(used))
        val withoutDriving = options(request()).flatMap { it.plan.legs }
        assertFalse(withoutDriving.any { it.mode == TravelMode.DRIVE })
    }

    @Test fun `arrive by is honoured`() {
        val deadline = NOW + 180.minutes
        val plans = options(request(time = TripTime.ArriveBy(deadline))).map { it.plan }
        assertTrue(plans.isNotEmpty())
        plans.forEach { assertTrue(it.arriveAt <= deadline && it.leaveAt >= NOW) }
    }

    @Test fun `impossible deadline gives no options`() {
        assertTrue(options(request(time = TripTime.ArriveBy(NOW + 5.minutes))).isEmpty())
    }

    @Test fun `chosen priority comes first and carries its tag`() {
        val byPriority = mapOf(
            Priority.FASTEST to PlanTag.FASTEST, Priority.CHEAPEST to PlanTag.CHEAPEST,
            Priority.EASIEST to PlanTag.EASIEST, Priority.BALANCED to PlanTag.BEST_BALANCE,
        )
        for ((priority, tag) in byPriority) {
            assertTrue("$priority", tag in options(request(priority = priority)).first().tags)
        }
        val plans = options(request(priority = Priority.CHEAPEST))
        assertEquals(plans.minOf { it.plan.price.midCents }, plans.first().plan.price.midCents)
    }

    @Test fun `waiting happens at home, not on the platform`() {
        val railPlans = options(request()).map { it.plan }.filter { p -> p.legs.any { it.hasTimetable } }
        for (plan in railPlans) {
            val i = plan.legs.indexOfFirst { it.hasTimetable }
            if (i > 0) assertTrue(plan.legs[i - 1].arriveAt.minutesUntil(plan.legs[i].departAt) <= 5)
        }
    }

    @Test fun `caltrain fare goes up in 2027`() {
        val stations = com.movesmooth.core.sample.SampleNetwork.caltrain
        val paloAlto = stations.stations.first { it.place.name.startsWith("Palo Alto") }
        val sf = stations.stations.first()
        assertEquals(850, stations.legFrom(paloAlto, sf, NOW).price.lowCents)
        assertEquals(900, stations.legFrom(paloAlto, sf, NOW + (14 * 24 * 60).minutes).price.lowCents)
    }
}
