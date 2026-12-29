package com.arpit.safewalk.walk

import android.content.Context
import com.arpit.safewalk.core.WalkOutcome
import com.arpit.safewalk.core.WalkTimer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Everything the walk screens need. Kept in memory and saved to WalkStore. */
data class LiveState(
    val timer: WalkTimer? = null,
    val note: String = "",
    val shareWanted: Boolean = false,
    val shareStarted: Boolean = false,
    val lastAutoUpdateAt: Long = 0L,
    val lat: Double? = null,
    val lon: Double? = null,
    val accuracyM: Float? = null,
    val speedMps: Float? = null,
    val distanceM: Double = 0.0,
    val lastOutcome: WalkOutcome? = null,
    val notice: String? = null,
)

/** Shared state between the walk service and the screens. */
object WalkRuntime {
    private val _state = MutableStateFlow(LiveState())
    val state: StateFlow<LiveState> = _state.asStateFlow()

    /** Long-running background work (saving history, sending texts) that must outlive the service. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var context: Context? = null

    /** Called once from the Application class. Restores a walk that was running before a restart. */
    fun init(appContext: Context) {
        if (context != null) return
        context = appContext
        WalkStore.load(appContext)?.let { _state.value = it }
    }

    fun current(): LiveState = _state.value

    fun begin(timer: WalkTimer, note: String, shareWanted: Boolean) {
        _state.value = LiveState(timer = timer, note = note, shareWanted = shareWanted, lastAutoUpdateAt = timer.startedAt)
        persist()
    }

    fun setTimer(timer: WalkTimer?) {
        _state.update { it.copy(timer = timer) }
        persist()
    }

    fun onFix(lat: Double, lon: Double, accuracyM: Float?, speedMps: Float?, distanceM: Double) {
        _state.update {
            it.copy(lat = lat, lon = lon, accuracyM = accuracyM, speedMps = speedMps, distanceM = distanceM)
        }
        persist()
    }

    fun markShared(at: Long) {
        _state.update { it.copy(shareStarted = true, lastAutoUpdateAt = at) }
        persist()
    }

    fun markAutoUpdated(at: Long) {
        _state.update { it.copy(lastAutoUpdateAt = at) }
        persist()
    }

    fun notice(text: String?) {
        _state.update { it.copy(notice = text) }
    }

    /** Ends the walk and keeps its outcome for the confirmation card. */
    fun end(outcome: WalkOutcome) {
        _state.update { it.copy(timer = null, lastOutcome = outcome) }
        persist()
    }

    fun clearResult() {
        _state.update { it.copy(lastOutcome = null, notice = null) }
    }

    private fun persist() {
        val c = context ?: return
        WalkStore.save(c, _state.value)
    }
}
