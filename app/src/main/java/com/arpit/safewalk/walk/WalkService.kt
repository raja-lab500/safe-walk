package com.arpit.safewalk.walk

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.arpit.safewalk.core.EtaRules
import com.arpit.safewalk.core.Fmt
import com.arpit.safewalk.core.Geo
import com.arpit.safewalk.core.DistanceTracker
import com.arpit.safewalk.core.SmsText
import com.arpit.safewalk.core.WalkMachine
import com.arpit.safewalk.core.WalkOutcome
import com.arpit.safewalk.core.WalkPhase
import com.arpit.safewalk.core.WalkTimer
import com.arpit.safewalk.data.AppDatabase
import com.arpit.safewalk.data.SettingsStore
import com.arpit.safewalk.data.WalkRecord
import com.arpit.safewalk.util.LocationUtil
import com.arpit.safewalk.util.Perms
import com.arpit.safewalk.util.SmsSender
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Runs the walk. The service owns the timer (primary), location fixes, the
 * check-in alert and the texts. WalkAlarms wakes it at each deadline as a backup.
 */
class WalkService : Service() {

    companion object {
        const val ACTION_START = "com.arpit.safewalk.action.START"
        const val ACTION_SAFE = "com.arpit.safewalk.action.SAFE"
        const val ACTION_EXTEND = "com.arpit.safewalk.action.EXTEND"
        const val ACTION_TICK = "com.arpit.safewalk.action.TICK"
        const val EXTRA_ETA = "eta"
        const val EXTRA_COUNTDOWN = "countdown"
        const val EXTRA_NOTE = "note"
        const val EXTRA_SHARE = "share"

        fun startWalk(context: Context, etaMin: Int, countdownSec: Int, note: String, share: Boolean) {
            val i = Intent(context, WalkService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_ETA, etaMin)
                .putExtra(EXTRA_COUNTDOWN, countdownSec)
                .putExtra(EXTRA_NOTE, note)
                .putExtra(EXTRA_SHARE, share)
            ContextCompat.startForegroundService(context, i)
        }

        fun safeIntent(context: Context): Intent =
            Intent(context, WalkService::class.java).setAction(ACTION_SAFE)

        fun extendIntent(context: Context): Intent =
            Intent(context, WalkService::class.java).setAction(ACTION_EXTEND)

        fun tickIntent(context: Context): Intent =
            Intent(context, WalkService::class.java).setAction(ACTION_TICK)

        fun extend(context: Context) {
            ContextCompat.startForegroundService(context, extendIntent(context))
        }

        fun imSafe(context: Context) {
            ContextCompat.startForegroundService(context, safeIntent(context))
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val tracker = DistanceTracker()
    private var tickerJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var fused: FusedLocationProviderClient? = null
    private var locationStarted = false
    private var checkNotified = false
    private var autoMinutes = 0
    private var tickCount = 0L

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            for (loc in result.locations) {
                val acc = if (loc.hasAccuracy()) loc.accuracy else null
                // Poor fixes are ignored for position and distance.
                if (acc != null && acc > Geo.MAX_TRUSTED_ACCURACY_M) continue
                val total = tracker.add(loc.latitude, loc.longitude, acc)
                val speed = if (loc.hasSpeed()) loc.speed else null
                WalkRuntime.onFix(loc.latitude, loc.longitude, acc, speed, total)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Notif.ensureChannels(this)
        WalkRuntime.init(applicationContext)
        startInForeground()

        when (intent?.action) {
            ACTION_START -> startWalk(
                eta = intent.getIntExtra(EXTRA_ETA, 0),
                countdown = intent.getIntExtra(EXTRA_COUNTDOWN, EtaRules.DEFAULT_COUNTDOWN),
                note = intent.getStringExtra(EXTRA_NOTE).orEmpty(),
                share = intent.getBooleanExtra(EXTRA_SHARE, true),
            )
            ACTION_SAFE -> finishWalk(WalkOutcome.SAFE)
            ACTION_EXTEND -> extendWalk()
            ACTION_TICK -> tick()
        }

        if (WalkRuntime.current().timer != null) {
            ensureRunning()
        } else {
            teardown()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        cleanup()
        scope.cancel()
        super.onDestroy()
    }

    private fun startWalk(eta: Int, countdown: Int, note: String, share: Boolean) {
        if (WalkRuntime.current().timer != null) return
        if (!EtaRules.isValid(eta)) return
        val timer = WalkMachine.start(System.currentTimeMillis(), eta, countdown)
        checkNotified = false
        WalkRuntime.begin(timer, note.take(200), share)
        WalkAlarms.schedule(this, WalkMachine.nextDeadline(timer))
    }

    private fun ensureRunning() {
        val settings = SettingsStore(this).read()
        autoMinutes = settings.autoUpdateMin
        if (!locationStarted) {
            tracker.seed(WalkRuntime.current().distanceM)
            startLocation()
        }
        if (tickerJob?.isActive != true) {
            tickerJob = scope.launch {
                while (isActive) {
                    tick()
                    delay(1000L)
                }
            }
        }
        if (wakeLock == null) acquireWake()
    }

    @SuppressLint("MissingPermission")
    private fun startLocation() {
        locationStarted = true
        if (!Perms.fineLocation(this)) return
        try {
            val client = LocationServices.getFusedLocationProviderClient(this)
            fused = client
            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 10_000L).build()
            client.requestLocationUpdates(request, locationCallback, Looper.getMainLooper())
        } catch (e: SecurityException) {
            WalkRuntime.notice("Location is off, so the map link may be missing.")
        }
    }

    private fun acquireWake() {
        val pm = getSystemService(PowerManager::class.java)
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SafeWalk:walk").apply {
            setReferenceCounted(false)
            acquire(4L * 60 * 60 * 1000L)
        }
    }

    private fun tick() {
        val st = WalkRuntime.current()
        val before = st.timer
        if (before == null) {
            teardown()
            return
        }
        val now = System.currentTimeMillis()
        val t = WalkMachine.tick(before, now)
        if (t != before) {
            WalkRuntime.setTimer(t)
            WalkAlarms.schedule(this, WalkMachine.nextDeadline(t))
        }
        when (t.phase) {
            WalkPhase.ALERTED -> {
                sendOverdueAlert()
                return
            }
            WalkPhase.CHECKING -> if (!checkNotified) {
                checkNotified = true
                onCheckStarted(t)
            }
            WalkPhase.WALKING -> Unit
        }

        if (st.shareWanted && !st.shareStarted && (st.lat != null || now - t.startedAt >= 45_000L)) {
            WalkRuntime.markShared(now)
            val etaMin = ((t.etaEndsAt - t.startedAt) / 60_000L).toInt()
            broadcast({ name, link -> SmsText.startShare(name, etaMin, st.note, link) }) { report ->
                notifyResult("Start message sent", report)
            }
        }

        if (t.phase == WalkPhase.WALKING &&
            WalkMachine.autoUpdateDue(t, WalkRuntime.current().lastAutoUpdateAt, now, autoMinutes)
        ) {
            WalkRuntime.markAutoUpdated(now)
            val left = WalkMachine.minutesLeft(t, now)
            broadcast({ name, link -> SmsText.autoUpdate(name, left, link) }) { report ->
                notifyResult("Update sent", report)
            }
        }

        if (tickCount++ % 15L == 0L) refreshStatus(t)
    }

    private fun extendWalk() {
        val before = WalkRuntime.current().timer ?: return
        val t = WalkMachine.extend(before, System.currentTimeMillis())
        if (t == before) return
        checkNotified = false
        WalkRuntime.setTimer(t)
        WalkRuntime.notice("Walk extended by ${EtaRules.EXTEND_MIN} minutes.")
        WalkAlarms.schedule(this, WalkMachine.nextDeadline(t))
        Notif.cancel(this, Notif.ID_CHECK)
        refreshStatus(t)
    }

    private fun onCheckStarted(t: WalkTimer) {
        Notif.post(this, Notif.ID_CHECK, Notif.checkIn(this, t.countdownSec))
        vibrate()
    }

    private fun sendOverdueAlert() {
        broadcast({ name, link -> SmsText.overdueAlert(name, link) }) { report ->
            notifyResult("Alert", report)
        }
        finishWalk(WalkOutcome.ALERT_SENT)
        teardown()
    }

    private fun finishWalk(outcome: WalkOutcome) {
        val st = WalkRuntime.current()
        val t = st.timer ?: return
        val now = System.currentTimeMillis()
        val record = WalkRecord(
            startedAt = t.startedAt,
            durationMs = now - t.startedAt,
            distanceMeters = st.distanceM,
            outcome = outcome.name,
            note = st.note,
        )
        WalkRuntime.end(outcome)
        WalkAlarms.cancel(this)
        Notif.cancel(this, Notif.ID_CHECK)
        val app = applicationContext
        WalkRuntime.appScope.launch { AppDatabase.get(app).walkDao().insert(record) }
    }

    /** Builds the text from the saved name and the best location, then texts every trusted contact. */
    private fun broadcast(
        build: (name: String, link: String?) -> String,
        after: (SmsSender.SendReport) -> Unit,
    ) {
        val app = applicationContext
        WalkRuntime.appScope.launch {
            val name = SettingsStore(app).read().userName
            val phones = AppDatabase.get(app).contactDao().getAll().map { it.phone }
            val link = currentLink(app)
            val report = SmsSender.send(app, phones, build(name, link))
            after(report)
        }
    }

    private suspend fun currentLink(app: Context): String? {
        val s = WalkRuntime.current()
        val lat = s.lat
        val lon = s.lon
        if (lat != null && lon != null) return Geo.mapsLink(lat, lon)
        val loc = LocationUtil.lastKnown(app) ?: return null
        return Geo.mapsLink(loc.latitude, loc.longitude)
    }

    private fun notifyResult(label: String, report: SmsSender.SendReport) {
        val app = applicationContext
        val text = when {
            report.permissionMissing -> "Texts were not sent because SMS permission is off."
            report.sent == 0 -> "No text could be sent. Check your contacts and SMS permission."
            report.failed > 0 -> "Sent to ${report.sent}, failed for ${report.failed}."
            else -> "Sent to ${report.sent} contact${if (report.sent == 1) "" else "s"}."
        }
        Notif.post(app, Notif.ID_ALERT, Notif.simple(app, label, text))
        WalkRuntime.notice(text)
    }

    private fun startInForeground() {
        val t = WalkRuntime.current().timer
        val text = t?.let { statusText(it) } ?: "Walk ended"
        val n = Notif.status(this, "Safe Walk", text)
        try {
            ServiceCompat.startForeground(this, Notif.ID_STATUS, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } catch (e: SecurityException) {
            ServiceCompat.startForeground(this, Notif.ID_STATUS, n, 0)
        }
    }

    private fun refreshStatus(t: WalkTimer) {
        Notif.post(this, Notif.ID_STATUS, Notif.status(this, "Safe Walk running", statusText(t)))
    }

    private fun statusText(t: WalkTimer): String = when (t.phase) {
        WalkPhase.WALKING -> "About ${Fmt.eta(WalkMachine.minutesLeft(t, System.currentTimeMillis()))} left"
        WalkPhase.CHECKING -> "Checking in: please tap I'm safe"
        WalkPhase.ALERTED -> "Alert sent"
    }

    private fun vibrate() {
        try {
            val v: Vibrator = if (Build.VERSION.SDK_INT >= 31) {
                getSystemService(VibratorManager::class.java).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Vibrator::class.java)
            }
            v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 600, 300, 600, 300, 600), -1))
        } catch (e: Exception) {
            // Vibration is optional; the sound and notification still alert.
        }
    }

    private fun cleanup() {
        tickerJob?.cancel()
        tickerJob = null
        fused?.removeLocationUpdates(locationCallback)
        fused = null
        locationStarted = false
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    /** Stops the service when no walk is running. Safe to call more than once. */
    private fun teardown() {
        cleanup()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }
}
