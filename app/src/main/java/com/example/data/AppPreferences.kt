package com.example.data

import android.content.Context

data class DrivingPreferences(
    val keepScreenOn: Boolean = false,
    val proximityAlertsEnabled: Boolean = true,
    val proximitySoundEnabled: Boolean = true,
    val highAccuracyGps: Boolean = true
)

class AppPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): DrivingPreferences = DrivingPreferences(
        keepScreenOn = prefs.getBoolean(KEY_KEEP_SCREEN_ON, false),
        proximityAlertsEnabled = prefs.getBoolean(KEY_PROXIMITY_ALERTS, true),
        proximitySoundEnabled = prefs.getBoolean(KEY_PROXIMITY_SOUND, true),
        highAccuracyGps = prefs.getBoolean(KEY_HIGH_ACCURACY_GPS, true)
    )

    fun setKeepScreenOn(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_KEEP_SCREEN_ON, enabled).apply()
    }

    fun setProximityAlertsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PROXIMITY_ALERTS, enabled).apply()
    }

    fun setProximitySoundEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PROXIMITY_SOUND, enabled).apply()
    }

    fun setHighAccuracyGps(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HIGH_ACCURACY_GPS, enabled).apply()
    }

    fun getLastAppOpenAdMillis(): Long = prefs.getLong(KEY_LAST_APP_OPEN_AD_MS, 0L)

    fun setLastAppOpenAdMillis(millis: Long) {
        prefs.edit().putLong(KEY_LAST_APP_OPEN_AD_MS, millis).apply()
    }

    private companion object {
        const val PREFS_NAME = "radar_obrenovac_prefs"
        const val KEY_KEEP_SCREEN_ON = "keep_screen_on_v1"
        const val KEY_PROXIMITY_ALERTS = "proximity_alerts_v1"
        const val KEY_PROXIMITY_SOUND = "proximity_sound_v1"
        const val KEY_HIGH_ACCURACY_GPS = "high_accuracy_gps_v1"
        const val KEY_LAST_APP_OPEN_AD_MS = "last_app_open_ad_ms_v1"
    }
}
