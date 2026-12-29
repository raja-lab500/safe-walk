package com.arpit.safewalk.walk

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.arpit.safewalk.util.Perms

/**
 * Backup timer. The service is the main timer; this wakes the app at the
 * next deadline (ETA end or check-in end) even if the service was stopped.
 */
object WalkAlarms {
    private const val REQUEST_CODE = 4411

    fun schedule(context: Context, atMillis: Long) {
        cancel(context)
        if (atMillis <= 0L) return
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = pending(context)
        if (Perms.exactAlarms(context)) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
        } else {
            // Exact alarms are off, so this may fire a little late.
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
        }
    }

    fun cancel(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(pending(context))
    }

    private fun pending(context: Context): PendingIntent {
        val intent = Intent(context, WalkAlarmReceiver::class.java).setAction(WalkService.ACTION_TICK)
        return PendingIntent.getBroadcast(
            context, REQUEST_CODE, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}

/** Fires at a walk deadline and hands the tick to the walk service. */
class WalkAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != WalkService.ACTION_TICK) return
        try {
            ContextCompat.startForegroundService(context, WalkService.tickIntent(context))
        } catch (e: Exception) {
            // The system refused to start the service. Tell the member to open the app.
            Notif.ensureChannels(context)
            Notif.post(
                context,
                Notif.ID_ALERT,
                Notif.simple(context, "Safe Walk needs you", "Open the app to check on your walk."),
            )
        }
    }
}
