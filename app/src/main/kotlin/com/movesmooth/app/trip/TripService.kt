package com.movesmooth.app.trip

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.movesmooth.app.container
import com.movesmooth.app.data.hasLocationPermission
import com.movesmooth.core.model.minutesUntil
import com.movesmooth.core.tracking.Guide
import com.movesmooth.core.tracking.Instruction
import com.movesmooth.core.tracking.Stage
import com.movesmooth.core.tracking.TripSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** Keeps tracking and the notification alive while the screen is off. */
class TripService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var job: Job? = null
    private var lastInstruction: Instruction? = null
    private var lastReplanAlert = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val session = container.tracker.session.value
        if (session == null || !hasLocationPermission()) {
            stopSelf()
            return START_NOT_STICKY
        }
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
        ServiceCompat.startForeground(
            this, TripNotifications.ONGOING_ID, TripNotifications.ongoing(this, session, container.clock.now()), type,
        )
        if (job == null) job = scope.launch { run() }
        return START_NOT_STICKY
    }

    private suspend fun run() {
        val tracker = container.tracker
        // Restart tracking when the traveller switches to a different plan mid-trip.
        scope.launch {
            tracker.session.distinctUntilChangedBy { it?.plan?.id }.collectLatest { if (it != null) tracker.track() }
        }
        tracker.session.collect { session ->
            if (session == null || session.stage == Stage.ARRIVED) finish(session) else show(session)
        }
    }

    private fun show(session: TripSession) {
        val now = container.clock.now()
        TripNotifications.update(this, session, now)

        val instruction = Guide.guidanceFor(session, now).instruction
        if (instruction == Instruction.GET_OFF_NEXT && lastInstruction != instruction) {
            TripNotifications.alertGuidance(this, session, now)
        }
        lastInstruction = instruction

        val replan = session.replanReason
        if (replan != null && !lastReplanAlert) TripNotifications.alertReplan(this, replan)
        lastReplanAlert = replan != null
    }

    private fun finish(session: TripSession?) {
        if (session != null) TripNotifications.alertGuidance(this, session, container.clock.now())
        else TripNotifications.clearAlert(this)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        /** Tracking uses battery, so it waits until shortly before it is time to leave. */
        private const val START_BEFORE_MINUTES = 60

        /** Call only while the app is on screen. Does nothing when there is no trip to track yet. */
        fun startIfNeeded(context: Context) {
            val session = context.container.tracker.session.value ?: return
            if (session.stage == Stage.ARRIVED || !context.hasLocationPermission()) return
            val minutesToGo = context.container.clock.now().minutesUntil(session.plan.leaveAt)
            if (session.stage == Stage.BEFORE_LEAVING && minutesToGo > START_BEFORE_MINUTES) return
            ContextCompat.startForegroundService(context, Intent(context, TripService::class.java))
        }
    }
}
