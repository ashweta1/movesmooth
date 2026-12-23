package com.movesmooth.core

import com.movesmooth.core.model.*
import com.movesmooth.core.tracking.*
import com.movesmooth.core.tracking.TripEvent.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TripEngineTest {
    private val engine = TripEngine()
    private val plan = rideTrainWalk()
    private val start = engine.start(plan, NOW - 30.minutes)
    private fun TripSession.on(vararg events: TripEvent) = events.fold(this) { s, e -> engine.reduce(s, e) }
    private fun at(min: Int) = NOW + min.minutes
    private fun GeoPoint.nudged(dLat: Double) = GeoPoint(lat + dLat, lng)

    @Test fun `manual button walks through the whole trip`() {
        var s = start.on(StepDone(at(0)))
        assertEquals(Stage.MOVING, s.stage)
        s = s.on(StepDone(at(15)))
        assertEquals(Stage.WAITING to 1, s.stage to s.legIndex)
        s = s.on(StepDone(at(20)), StepDone(at(60)))
        assertEquals("walks start straight away", Stage.MOVING to 2, s.stage to s.legIndex)
        assertEquals(Stage.ARRIVED, s.on(StepDone(at(70))).stage)
    }

    @Test fun `location alone moves the trip forward`() {
        val board = plan.legs[1].from.point
        val alight = plan.legs[1].to.point
        val halfway = GeoPoint((board.lat + alight.lat) / 2, (board.lng + alight.lng) / 2)
        val towardStation = GeoPoint((HOME.point.lat + board.lat) / 2, (HOME.point.lng + board.lng) / 2)
        var s = start.on(Moved(at(3), towardStation))
        assertEquals(Stage.MOVING, s.stage)
        s = s.on(Moved(at(14), board))
        assertEquals(Stage.WAITING to 1, s.stage to s.legIndex)
        s = s.on(Moved(at(30), halfway))
        assertEquals(Stage.MOVING, s.stage)
        s = s.on(Moved(at(59), alight))
        assertEquals(2, s.legIndex)
        assertEquals(Stage.ARRIVED, s.on(Moved(at(70), DANDELION.point)).stage)
    }

    @Test fun `gps drift at home does not start the trip`() {
        assertEquals(Stage.BEFORE_LEAVING, start.on(Moved(at(-5), HOME.point.nudged(0.0005))).stage)
    }

    @Test fun `walking away from the station does not start the trip`() {
        assertEquals(Stage.BEFORE_LEAVING, start.on(Moved(at(-5), HOME.point.nudged(-0.02))).stage)
    }

    @Test fun `late first train lets you leave later but keeps three minutes in hand`() {
        val s = start.on(Live(at(-20), LiveUpdate.Delay("train", 10)))
        assertEquals(at(7), s.plan.leaveAt)
        assertEquals(at(30), s.plan.legs[1].departAt)
        assertEquals(at(82), s.plan.arriveAt)
    }

    @Test fun `delay is a total, and clearing it restores the plan`() {
        val once = start.on(Live(at(-20), LiveUpdate.Delay("train", 10)))
        assertEquals(once.plan, once.on(Live(at(-19), LiveUpdate.Delay("train", 10))).plan)
        assertEquals(plan, once.on(Live(at(-18), LiveUpdate.Delay("train", 0))).plan)
    }

    @Test fun `leaving home too late warns about the train`() {
        assertNull(start.on(Tick(at(2))).replanReason)
        assertEquals(ReplanReason.MISSED_CONNECTION, start.on(Tick(at(10))).replanReason)
    }

    @Test fun `still on the platform after departure means it was missed`() {
        val waiting = start.on(StepDone(at(0)), StepDone(at(15)))
        assertNull(waiting.on(Tick(at(22))).replanReason)
        assertEquals(ReplanReason.MISSED_DEPARTURE, waiting.on(Tick(at(26))).replanReason)
    }

    @Test fun `cancellation sticks until you are on board`() {
        val cancelled = start.on(Live(at(-5), LiveUpdate.Cancelled("train")), StepDone(at(0)), Tick(at(1)))
        assertEquals(ReplanReason.CANCELLED, cancelled.replanReason)
        assertNull(cancelled.on(StepDone(at(15)), StepDone(at(20))).replanReason)
    }

    @Test fun `late train that breaks the next connection asks for a new plan`() {
        val second = plan.legs[2].copy(id = "bart", mode = TravelMode.METRO, line = "BART")
        val twoTrains = plan.copy(legs = plan.legs.take(2) + second)
        val s = engine.start(twoTrains, NOW).on(Live(at(1), LiveUpdate.Delay("train", 9)))
        assertEquals(ReplanReason.MISSED_CONNECTION, s.replanReason)
    }

    @Test fun `guidance follows the trip`() {
        fun TripSession.now(min: Int) = Guide.guidanceFor(this, at(min))
        assertEquals(Instruction.GET_READY, start.now(-20).instruction)
        assertEquals(20, start.now(-20).minutesLeft)
        assertEquals(Instruction.ORDER_RIDE, start.now(0).instruction)
        val platform = start.on(StepDone(at(0)), StepDone(at(15)))
        assertEquals(Instruction.WAIT_FOR_TRANSIT, platform.now(16).instruction)
        assertEquals(PrimaryAction.OPEN_WALLET, platform.now(16).action)
        val onBoard = platform.on(StepDone(at(20)))
        assertEquals(Instruction.STAY_ON_BOARD, onBoard.now(30).instruction)
        assertEquals(Instruction.GET_OFF_NEXT, onBoard.now(58).instruction)
    }
}
