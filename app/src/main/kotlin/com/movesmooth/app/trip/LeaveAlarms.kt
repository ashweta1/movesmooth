package com.movesmooth.app.trip

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.movesmooth.app.container
import com.movesmooth.core.model.minutes
import com.movesmooth.core.tracking.Stage

/** System alarms for "10 minutes" and "leave now". They fire even if the app has been closed. */
class LeaveAlarms(private val context: Context) {
    private val manager = context.getSystemService(AlarmManager::class.java)

    fun set(leaveAt: Long?, now: Long) {
        schedule(REQUEST_SOON, leaveAt?.minus(10.minutes), now)
        schedule(REQUEST_NOW, leaveAt, now)
    }

    private fun schedule(requestCode: Int, at: Long?, now: Long) {
        val intent = PendingIntent.getBroadcast(
            context, requestCode, Intent(context, LeaveAlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        manager.cancel(intent)
        if (at == null || at <= now) return
        // Exact alarms need a permission the traveller can switch off. The fallback may be a few minutes late.
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()
        if (exact) manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
        else manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
    }

    private companion object {
        const val REQUEST_SOON = 1
        const val REQUEST_NOW = 2
    }
}

class LeaveAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val session = context.container.tracker.session.value ?: return
        if (session.stage != Stage.BEFORE_LEAVING) return
        TripNotifications.alertToLeave(context, session, context.container.clock.now())
    }
}

/** Alarms are lost when the phone restarts, so set them again. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val session = context.container.tracker.session.value ?: return
        if (session.stage == Stage.BEFORE_LEAVING) {
            LeaveAlarms(context).set(session.plan.leaveAt, context.container.clock.now())
        }
    }
}
