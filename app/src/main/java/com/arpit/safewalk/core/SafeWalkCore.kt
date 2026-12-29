package com.arpit.safewalk.core

import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private const val MINUTE_MS = 60_000L
private const val SECOND_MS = 1_000L

/** Geographic helpers. Pure Kotlin so they run in plain JVM tests. */
object Geo {
    private const val EARTH_RADIUS_M = 6_371_000.0
    const val MAX_TRUSTED_ACCURACY_M = 50f
    const val MIN_STEP_M = 3.0

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * EARTH_RADIUS_M * asin(min(1.0, sqrt(a)))
    }

    fun mapsLink(lat: Double, lon: Double): String =
        String.format(Locale.US, "https://maps.google.com/?q=%.6f,%.6f", lat, lon)
}

/** Adds up walked distance from GPS fixes, ignoring poor fixes and jitter. */
class DistanceTracker {
    var total: Double = 0.0
        private set
    private var lastLat: Double? = null
    private var lastLon: Double? = null

    fun reset() {
        total = 0.0
        lastLat = null
        lastLon = null
    }

    /** Starts again from a saved total, used when a walk is restored. */
    fun seed(meters: Double) {
        total = meters
        lastLat = null
        lastLon = null
    }

    fun add(lat: Double, lon: Double, accuracyM: Float?): Double {
        if (accuracyM != null && accuracyM > Geo.MAX_TRUSTED_ACCURACY_M) return total
        val pLat = lastLat
        val pLon = lastLon
        if (pLat == null || pLon == null) {
            lastLat = lat
            lastLon = lon
            return total
        }
        val step = Geo.haversineMeters(pLat, pLon, lat, lon)
        if (step < Geo.MIN_STEP_M) return total
        total += step
        lastLat = lat
        lastLon = lon
        return total
    }
}

/** Text formatting for the screens. */
object Fmt {
    /** mm:ss, rounded up so the last visible second is 00:01. */
    fun countdown(ms: Long): String {
        val total = max(0L, (ms + 999) / 1000)
        return String.format(Locale.US, "%02d:%02d", total / 60, total % 60)
    }

    /** Short duration such as "42 s", "12 min", "1h 05m". */
    fun duration(ms: Long): String {
        val totalSec = max(0L, ms / 1000)
        val totalMin = totalSec / 60
        return when {
            totalMin >= 60 -> "${totalMin / 60}h ${String.format(Locale.US, "%02dm", totalMin % 60)}"
            totalMin >= 1 -> "$totalMin min"
            else -> "$totalSec s"
        }
    }

    fun distance(meters: Double): String = when {
        meters < 1000 -> "${meters.roundToInt()} m"
        else -> String.format(Locale.US, "%.2f km", meters / 1000.0)
    }

    fun speedKmh(mps: Float?): String =
        if (mps == null || mps < 0f) "--" else String.format(Locale.US, "%.1f km/h", mps * 3.6f)

    fun coords(lat: Double?, lon: Double?): String =
        if (lat == null || lon == null) "Waiting for GPS" else String.format(Locale.US, "%.5f, %.5f", lat, lon)

    fun accuracy(m: Float?): String = if (m == null) "--" else "±${m.roundToInt()} m"

    /** "5 min", "1 h", "1 h 30 min". */
    fun eta(minutes: Int): String {
        if (minutes < 60) return "$minutes min"
        val h = minutes / 60
        val m = minutes % 60
        return if (m == 0) "$h h" else "$h h $m min"
    }
}

object EtaRules {
    const val MIN_MIN = 5
    const val MAX_MIN = 120
    const val EXTEND_MIN = 10
    val PRESETS = listOf(5, 10, 15, 20, 30, 45, 60, 90, 120)
    val COUNTDOWN_OPTIONS = listOf(30, 60, 90)
    val AUTO_UPDATE_OPTIONS = listOf(0, 5, 10, 15)
    const val DEFAULT_COUNTDOWN = 60

    fun isValid(minutes: Int): Boolean = minutes in MIN_MIN..MAX_MIN

    fun parseCustom(text: String): Int? = text.trim().toIntOrNull()?.takeIf { isValid(it) }

    fun clampCountdown(sec: Int): Int = if (sec in COUNTDOWN_OPTIONS) sec else DEFAULT_COUNTDOWN

    fun clampAutoUpdate(min: Int): Int = if (min in AUTO_UPDATE_OPTIONS) min else 0
}

object Phones {
    /** Keeps digits and a leading plus, drops spaces and dashes. */
    fun clean(raw: String): String {
        val trimmed = raw.trim()
        val plus = if (trimmed.startsWith("+")) "+" else ""
        return plus + trimmed.filter { it.isDigit() }
    }

    fun isValid(raw: String): Boolean {
        val digits = clean(raw).removePrefix("+")
        return digits.length in 7..15 && digits.all { it.isDigit() }
    }
}

enum class WalkOutcome(val label: String) {
    SAFE("Safe"),
    ALERT_SENT("Alert sent"),
    SOS("SOS sent");

    companion object {
        fun fromName(name: String): WalkOutcome? = values().firstOrNull { it.name == name }
    }
}

enum class WalkPhase { WALKING, CHECKING, ALERTED }

/**
 * State of a running walk. Times are epoch milliseconds.
 * WALKING -> CHECKING when the ETA ends, CHECKING -> ALERTED when the countdown runs out.
 * Answering "I'm safe" is handled by the service, which ends the walk.
 */
data class WalkTimer(
    val phase: WalkPhase,
    val startedAt: Long,
    val etaEndsAt: Long,
    val checkDeadline: Long,
    val countdownSec: Int,
    val extensions: Int = 0,
)

object WalkMachine {
    fun start(now: Long, etaMinutes: Int, countdownSec: Int): WalkTimer {
        require(EtaRules.isValid(etaMinutes)) { "ETA out of range" }
        return WalkTimer(
            phase = WalkPhase.WALKING,
            startedAt = now,
            etaEndsAt = now + etaMinutes * MINUTE_MS,
            checkDeadline = 0L,
            countdownSec = EtaRules.clampCountdown(countdownSec),
        )
    }

    fun tick(t: WalkTimer, now: Long): WalkTimer = when (t.phase) {
        WalkPhase.WALKING ->
            if (now >= t.etaEndsAt) {
                t.copy(phase = WalkPhase.CHECKING, checkDeadline = now + t.countdownSec * SECOND_MS)
            } else {
                t
            }
        WalkPhase.CHECKING -> if (now >= t.checkDeadline) t.copy(phase = WalkPhase.ALERTED) else t
        WalkPhase.ALERTED -> t
    }

    /** Adds [minutes] to the walk. From the check-in, the new ETA starts now. */
    fun extend(t: WalkTimer, now: Long, minutes: Int = EtaRules.EXTEND_MIN): WalkTimer {
        if (t.phase == WalkPhase.ALERTED) return t
        val base = if (t.phase == WalkPhase.CHECKING) now else t.etaEndsAt
        return t.copy(
            phase = WalkPhase.WALKING,
            etaEndsAt = base + minutes * MINUTE_MS,
            checkDeadline = 0L,
            extensions = t.extensions + 1,
        )
    }

    fun remainingEtaMs(t: WalkTimer, now: Long): Long = max(0L, t.etaEndsAt - now)

    fun remainingCheckMs(t: WalkTimer, now: Long): Long =
        if (t.phase == WalkPhase.CHECKING) max(0L, t.checkDeadline - now) else 0L

    /** Fraction of the walk time left, 0..1, for the ring. */
    fun progress(t: WalkTimer, now: Long): Float {
        val total = (t.etaEndsAt - t.startedAt).coerceAtLeast(1L)
        return (remainingEtaMs(t, now).toFloat() / total).coerceIn(0f, 1f)
    }

    /** Fraction of the check-in countdown left, 0..1. */
    fun checkProgress(t: WalkTimer, now: Long): Float {
        val total = (t.countdownSec * SECOND_MS).coerceAtLeast(1L)
        return (remainingCheckMs(t, now).toFloat() / total).coerceIn(0f, 1f)
    }

    /** The next moment the phase can change, used for the alarm backup. 0 when none. */
    fun nextDeadline(t: WalkTimer): Long = when (t.phase) {
        WalkPhase.WALKING -> t.etaEndsAt
        WalkPhase.CHECKING -> t.checkDeadline
        WalkPhase.ALERTED -> 0L
    }

    fun autoUpdateDue(t: WalkTimer, lastUpdateAt: Long, now: Long, intervalMin: Int): Boolean =
        t.phase == WalkPhase.WALKING && intervalMin > 0 && now - lastUpdateAt >= intervalMin * MINUTE_MS

    /** Minutes left for a text, rounded up. */
    fun minutesLeft(t: WalkTimer, now: Long): Int {
        val ms = remainingEtaMs(t, now)
        return ((ms + MINUTE_MS - 1) / MINUTE_MS).toInt()
    }
}

/** Message texts. Kept plain so they read well on any phone. */
object SmsText {
    fun displayName(raw: String): String = raw.trim().ifEmpty { "Safe Walk user" }

    fun startShare(name: String, etaMinutes: Int, note: String, link: String?): String {
        val parts = mutableListOf(
            "Safe Walk from ${displayName(name)}: I'm walking now and expect to arrive in about ${Fmt.eta(etaMinutes)}.",
        )
        note.trim().takeIf { it.isNotEmpty() }?.let { parts += "Note: $it" }
        parts += "Location: ${link ?: "not available yet"}"
        return parts.joinToString(" ")
    }

    fun autoUpdate(name: String, minutesLeft: Int, link: String?): String =
        "Safe Walk update from ${displayName(name)}: still walking, about $minutesLeft min left. " +
            "Location: ${link ?: "not available yet"}"

    fun overdueAlert(name: String, link: String?): String =
        "Safe Walk alert from ${displayName(name)}: no check-in after my walk timer ended. " +
            "Last known location: ${link ?: "not available"}"

    fun sos(name: String, link: String?): String =
        "Safe Walk SOS from ${displayName(name)}: I pressed SOS and need help. " +
            "Last known location: ${link ?: "not available"}"
}
