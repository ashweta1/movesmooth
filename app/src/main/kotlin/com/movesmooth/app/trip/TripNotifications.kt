package com.movesmooth.app.trip

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.movesmooth.app.MainActivity
import com.movesmooth.app.R
import com.movesmooth.app.ui.common.detail
import com.movesmooth.app.ui.common.headline
import com.movesmooth.app.ui.common.message
import com.movesmooth.core.tracking.Guide
import com.movesmooth.core.tracking.ReplanReason
import com.movesmooth.core.tracking.TripSession

object TripNotifications {
    const val ONGOING_ID = 1
    private const val ALERT_ID = 2
    private const val CHANNEL_ONGOING = "trip_ongoing"
    private const val CHANNEL_ALERTS = "trip_alerts"

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ONGOING, "Trip progress", NotificationManager.IMPORTANCE_LOW),
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ALERTS, "Leave, get off and disruption alerts", NotificationManager.IMPORTANCE_HIGH),
        )
    }

    /** The quiet notification that stays up and always shows the next action. */
    fun ongoing(context: Context, session: TripSession, now: Long): Notification {
        val guidance = Guide.guidanceFor(session, now)
        return builder(context, CHANNEL_ONGOING, guidance.headline(session), guidance.detail(session))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    fun update(context: Context, session: TripSession, now: Long) =
        notify(context, ONGOING_ID, ongoing(context, session, now))

    fun alertToLeave(context: Context, session: TripSession, now: Long) = alertGuidance(context, session, now)

    fun alertGuidance(context: Context, session: TripSession, now: Long) {
        val guidance = Guide.guidanceFor(session, now)
        alert(context, guidance.headline(session), guidance.detail(session))
    }

    fun alertReplan(context: Context, reason: ReplanReason) =
        alert(context, reason.message(), "Tap to see new options from where you are.")

    fun clearAlert(context: Context) =
        context.getSystemService(NotificationManager::class.java).cancel(ALERT_ID)

    private fun alert(context: Context, title: String, text: String) =
        notify(context, ALERT_ID, builder(context, CHANNEL_ALERTS, title, text).setAutoCancel(true).build())

    private fun builder(context: Context, channel: String, title: String, text: String): NotificationCompat.Builder {
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
    }

    private fun notify(context: Context, id: Int, notification: Notification) {
        val allowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (allowed) context.getSystemService(NotificationManager::class.java).notify(id, notification)
    }
}
