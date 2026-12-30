package com.example.ui

import android.content.Context
import android.media.AudioManager
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.util.Log
import com.example.data.TrafficReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

data class ProximityAlertEvent(
    val report: TrafficReport,
    val distanceMeters: Double,
    val isNewReport: Boolean,
    val triggerId: Long = System.nanoTime()
)

object ProximityAlertSound {
    private const val TAG = "ProximityAlertSound"

    suspend fun playDiscreetChime(context: Context) {
        withContext(Dispatchers.IO) {
            try {
                val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 55)
                try {
                    tone.startTone(ToneGenerator.TONE_PROP_BEEP, 110)
                    delay(150L)
                    tone.startTone(ToneGenerator.TONE_PROP_ACK, 160)
                    delay(200L)
                } finally {
                    tone.release()
                }
            } catch (e: Exception) {
                Log.w(TAG, "ToneGenerator unavailable, trying default notification sound", e)
                try {
                    val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    RingtoneManager.getRingtone(context.applicationContext, uri)?.play()
                } catch (fallbackError: Exception) {
                    Log.w(TAG, "Could not play alert sound", fallbackError)
                }
            }
        }
    }
}
