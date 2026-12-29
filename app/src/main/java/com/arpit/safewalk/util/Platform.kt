package com.arpit.safewalk.util

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.net.Uri
import android.os.Build
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

object Perms {
    fun granted(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun fineLocation(context: Context): Boolean = granted(context, Manifest.permission.ACCESS_FINE_LOCATION)

    fun sms(context: Context): Boolean = granted(context, Manifest.permission.SEND_SMS)

    fun notifications(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 || granted(context, Manifest.permission.POST_NOTIFICATIONS)

    fun fullScreenAlerts(context: Context): Boolean =
        Build.VERSION.SDK_INT < 34 ||
            context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

    fun exactAlarms(context: Context): Boolean =
        Build.VERSION.SDK_INT < 31 ||
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
}

object SmsSender {
    data class SendReport(val sent: Int, val failed: Int, val permissionMissing: Boolean)

    fun hasPermission(context: Context): Boolean = Perms.sms(context)

    /** Sends one text to each number. Never throws. */
    @SuppressLint("MissingPermission")
    fun send(context: Context, numbers: List<String>, text: String): SendReport {
        if (!hasPermission(context)) return SendReport(0, numbers.size, permissionMissing = true)
        val sms: SmsManager = try {
            if (Build.VERSION.SDK_INT >= 31) {
                context.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }
        } catch (e: Exception) {
            return SendReport(0, numbers.size, permissionMissing = false)
        }
        var sent = 0
        var failed = 0
        val parts = sms.divideMessage(text)
        numbers.map { it.trim() }.filter { it.isNotEmpty() }.distinct().forEach { number ->
            try {
                if (parts.size > 1) {
                    sms.sendMultipartTextMessage(number, null, parts, null, null)
                } else {
                    sms.sendTextMessage(number, null, text, null, null)
                }
                sent++
            } catch (e: Exception) {
                failed++
            }
        }
        return SendReport(sent, failed, permissionMissing = false)
    }

    /** Opens the messaging app with the text ready. The member taps send. */
    fun fallbackIntent(numbers: List<String>, text: String): Intent {
        val to = numbers.map { it.trim() }.filter { it.isNotEmpty() }.joinToString(";")
        return Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$to")).putExtra("sms_body", text)
    }
}

object Intents {
    fun dial(number: String): Intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number"))
}

object LocationUtil {
    /** Last known fix from the fused provider, or null. Needs location permission. */
    @SuppressLint("MissingPermission")
    suspend fun lastKnown(context: Context): Location? = suspendCancellableCoroutine { cont ->
        if (!Perms.fineLocation(context)) {
            cont.resume(null)
            return@suspendCancellableCoroutine
        }
        try {
            LocationServices.getFusedLocationProviderClient(context).lastLocation
                .addOnSuccessListener { loc -> cont.resume(loc) }
                .addOnFailureListener { cont.resume(null) }
        } catch (e: SecurityException) {
            cont.resume(null)
        }
    }
}

object CrashStore {
    private const val FILE_NAME = "last_crash.txt"

    fun save(context: Context, trace: String) {
        try {
            context.openFileOutput(FILE_NAME, Context.MODE_PRIVATE).use { it.write(trace.toByteArray()) }
        } catch (e: Exception) {
            // Nothing else we can do here.
        }
    }

    fun read(context: Context): String? = try {
        context.openFileInput(FILE_NAME).use { it.readBytes().toString(Charsets.UTF_8) }
    } catch (e: Exception) {
        null
    }

    fun clear(context: Context) {
        context.deleteFile(FILE_NAME)
    }
}
