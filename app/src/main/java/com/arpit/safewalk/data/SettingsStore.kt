package com.arpit.safewalk.data

import android.content.Context
import com.arpit.safewalk.core.EtaRules

data class AppSettings(
    val userName: String = "",
    val autoUpdateMin: Int = 0,
    val countdownSec: Int = EtaRules.DEFAULT_COUNTDOWN,
)

/** Plain settings kept in SharedPreferences. Nothing secret is stored here. */
class SettingsStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("safewalk_settings", Context.MODE_PRIVATE)

    fun read(): AppSettings = AppSettings(
        userName = prefs.getString(KEY_NAME, "").orEmpty(),
        autoUpdateMin = EtaRules.clampAutoUpdate(prefs.getInt(KEY_AUTO, 0)),
        countdownSec = EtaRules.clampCountdown(prefs.getInt(KEY_COUNTDOWN, EtaRules.DEFAULT_COUNTDOWN)),
    )

    fun setUserName(value: String) {
        prefs.edit().putString(KEY_NAME, value.take(40)).apply()
    }

    fun setAutoUpdate(minutes: Int) {
        prefs.edit().putInt(KEY_AUTO, EtaRules.clampAutoUpdate(minutes)).apply()
    }

    fun setCountdown(seconds: Int) {
        prefs.edit().putInt(KEY_COUNTDOWN, EtaRules.clampCountdown(seconds)).apply()
    }

    private companion object {
        const val KEY_NAME = "user_name"
        const val KEY_AUTO = "auto_update_min"
        const val KEY_COUNTDOWN = "countdown_sec"
    }
}
