package com.arpit.safewalk.vm

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.arpit.safewalk.core.Geo
import com.arpit.safewalk.core.SmsText
import com.arpit.safewalk.core.WalkOutcome
import com.arpit.safewalk.data.AppDatabase
import com.arpit.safewalk.data.AppSettings
import com.arpit.safewalk.data.SettingsStore
import com.arpit.safewalk.data.TrustedContact
import com.arpit.safewalk.data.WalkRecord
import com.arpit.safewalk.util.LocationUtil
import com.arpit.safewalk.util.SmsSender
import com.arpit.safewalk.walk.WalkRuntime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Result of an SOS press, shown on the SOS done screen. */
data class SosReport(
    val recipients: List<TrustedContact>,
    val sent: Int,
    val failed: Int,
    val permissionMissing: Boolean,
    val text: String,
    val hadLocation: Boolean,
)

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val db = AppDatabase.get(app)
    private val settingsStore = SettingsStore(app)

    val contacts: StateFlow<List<TrustedContact>> = db.contactDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val walks: StateFlow<List<WalkRecord>> = db.walkDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _settings = MutableStateFlow(settingsStore.read())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _sos = MutableStateFlow<SosReport?>(null)
    val sos: StateFlow<SosReport?> = _sos.asStateFlow()

    val live = WalkRuntime.state

    fun saveContact(id: Long, name: String, phone: String) {
        viewModelScope.launch {
            val cleanName = name.trim().take(40)
            if (id == 0L) {
                db.contactDao().insert(TrustedContact(name = cleanName, phone = phone))
            } else {
                db.contactDao().update(TrustedContact(id = id, name = cleanName, phone = phone))
            }
        }
    }

    fun deleteContact(contact: TrustedContact) {
        viewModelScope.launch { db.contactDao().delete(contact) }
    }

    fun setUserName(value: String) {
        settingsStore.setUserName(value)
        _settings.value = settingsStore.read()
    }

    fun setAutoUpdate(minutes: Int) {
        settingsStore.setAutoUpdate(minutes)
        _settings.value = settingsStore.read()
    }

    fun setCountdown(seconds: Int) {
        settingsStore.setCountdown(seconds)
        _settings.value = settingsStore.read()
    }

    /** Texts every trusted contact with the last known location, and logs it in history. */
    fun triggerSos() {
        _sos.value = null
        viewModelScope.launch {
            val app = getApplication<Application>()
            val list = db.contactDao().getAll()
            val state = WalkRuntime.current()
            val lat: Double?
            val lon: Double?
            if (state.lat != null && state.lon != null) {
                lat = state.lat
                lon = state.lon
            } else {
                val loc = LocationUtil.lastKnown(app)
                lat = loc?.latitude
                lon = loc?.longitude
            }
            val link = if (lat != null && lon != null) Geo.mapsLink(lat, lon) else null
            val name = settingsStore.read().userName
            val text = SmsText.sos(name, link)
            val now = System.currentTimeMillis()
            val report = withContext(Dispatchers.IO) {
                SmsSender.send(app, list.map { it.phone }, text)
            }
            db.walkDao().insert(
                WalkRecord(startedAt = now, durationMs = 0L, distanceMeters = 0.0, outcome = WalkOutcome.SOS.name),
            )
            _sos.value = SosReport(
                recipients = list,
                sent = report.sent,
                failed = report.failed,
                permissionMissing = report.permissionMissing,
                text = text,
                hadLocation = link != null,
            )
        }
    }
}
