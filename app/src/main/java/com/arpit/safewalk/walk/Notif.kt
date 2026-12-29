package com.arpit.safewalk.walk

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.arpit.safewalk.MainActivity
import com.arpit.safewalk.R

/** Notification channels, builders and ids for the walk. */
object Notif {
    const val CH_STATUS = "walk_status"
    const val CH_CHECK = "check_in"
    const val CH_ALERTS = "alerts"

    const val ID_STATUS = 1001
    const val ID_CHECK = 1002
    const val ID_ALERT = 1003

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_STATUS, "Walk status", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shows while a walk is running"
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_CHECK, "Are you safe?", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Asks you to check in when the walk time is up"
                enableVibration(false) // the service vibrates with its own pattern
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_ALERTS, "Alerts and messages", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Confirms when texts were sent"
            },
        )
    }

    fun openAppPending(context: Context, route: String?): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(MainActivity.EXTRA_ROUTE, route)
        return PendingIntent.getActivity(context, 10, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun safePending(context: Context): PendingIntent =
        PendingIntent.getService(
            context, 11, WalkService.safeIntent(context),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun extendPending(context: Context): PendingIntent =
        PendingIntent.getService(
            context, 12, WalkService.extendIntent(context),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    fun status(context: Context, title: String, text: String): android.app.Notification =
        NotificationCompat.Builder(context, CH_STATUS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openAppPending(context, "live_walk"))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, "I'm safe", safePending(context))
            .build()

    fun checkIn(context: Context, countdownSec: Int): android.app.Notification {
        val fullScreen = PendingIntent.getActivity(
            context, 13, CheckInActivity.intent(context),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(context, CH_CHECK)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Are you safe?")
            .setContentText("Tap to check in. You have $countdownSec seconds before alerts go out.")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(false)
            .setOngoing(true)
            .setFullScreenIntent(fullScreen, true)
            .setContentIntent(fullScreen)
            .addAction(0, "I'm safe", safePending(context))
            .addAction(0, "Extend 10 min", extendPending(context))
            .build()
    }

    fun post(context: Context, id: Int, notification: android.app.Notification) {
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    fun cancel(context: Context, id: Int) {
        NotificationManagerCompat.from(context).cancel(id)
    }

    fun simple(context: Context, title: String, text: String): android.app.Notification =
        NotificationCompat.Builder(context, CH_ALERTS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openAppPending(context, "history"))
            .setAutoCancel(true)
            .build()
}
