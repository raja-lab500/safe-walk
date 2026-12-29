package com.arpit.safewalk.walk

import android.content.Context
import com.arpit.safewalk.core.WalkPhase
import com.arpit.safewalk.core.WalkTimer

/** Saves the running walk so the alarm backup can pick it up after a restart. */
object WalkStore {
    private const val PREFS = "safewalk_walk"

    fun save(context: Context, s: LiveState) {
        val t = s.timer
        val e = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        if (t == null) {
            e.clear()
        } else {
            e.putString(K_PHASE, t.phase.name)
            e.putLong(K_STARTED, t.startedAt)
            e.putLong(K_ETA_END, t.etaEndsAt)
            e.putLong(K_CHECK_DEADLINE, t.checkDeadline)
            e.putInt(K_COUNTDOWN, t.countdownSec)
            e.putInt(K_EXTENSIONS, t.extensions)
            e.putString(K_NOTE, s.note)
            e.putBoolean(K_SHARE, s.shareWanted)
            e.putBoolean(K_SHARE_STARTED, s.shareStarted)
            e.putLong(K_LAST_AUTO, s.lastAutoUpdateAt)
            e.putFloat(K_DISTANCE, s.distanceM.toFloat())
        }
        e.apply()
    }

    /** Returns the saved walk as a state, or null when none is running. */
    fun load(context: Context): LiveState? {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val phase = p.getString(K_PHASE, null) ?: return null
        val timer = WalkTimer(
            phase = runCatching { WalkPhase.valueOf(phase) }.getOrDefault(WalkPhase.WALKING),
            startedAt = p.getLong(K_STARTED, 0L),
            etaEndsAt = p.getLong(K_ETA_END, 0L),
            checkDeadline = p.getLong(K_CHECK_DEADLINE, 0L),
            countdownSec = p.getInt(K_COUNTDOWN, 60),
            extensions = p.getInt(K_EXTENSIONS, 0),
        )
        return LiveState(
            timer = timer,
            note = p.getString(K_NOTE, "").orEmpty(),
            shareWanted = p.getBoolean(K_SHARE, false),
            shareStarted = p.getBoolean(K_SHARE_STARTED, false),
            lastAutoUpdateAt = p.getLong(K_LAST_AUTO, 0L),
            distanceM = p.getFloat(K_DISTANCE, 0f).toDouble(),
        )
    }

    private const val K_PHASE = "phase"
    private const val K_STARTED = "started"
    private const val K_ETA_END = "eta_end"
    private const val K_CHECK_DEADLINE = "check_deadline"
    private const val K_COUNTDOWN = "countdown"
    private const val K_EXTENSIONS = "extensions"
    private const val K_NOTE = "note"
    private const val K_SHARE = "share"
    private const val K_SHARE_STARTED = "share_started"
    private const val K_LAST_AUTO = "last_auto"
    private const val K_DISTANCE = "distance"
}
