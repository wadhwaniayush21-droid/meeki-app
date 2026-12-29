package com.example.service

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.core.AppConstants
import com.example.util.PermissionHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Plays an audible alarm-stream ring + vibration for reverse "Find Phone" events from meeki.
 * Always bypasses Silent Mode so you can never lose your phone because Silent Mode was left on.
 */
object FindPhoneAlertManager {
    private val scope = CoroutineScope(Dispatchers.Main)
    private var ringtone: Ringtone? = null
    private var autoStopJob: Job? = null

    fun startRinging(context: Context) {
        val appContext = context.applicationContext
        stopRinging(appContext)

        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            val rt = RingtoneManager.getRingtone(appContext, uri)
            if (rt != null) {
                rt.audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    rt.isLooping = true
                }
                rt.play()
                ringtone = rt
            }
        } catch (_: Exception) {
            // Safe fallback if no ringtone is configured
        }

        vibratePattern(appContext)
        postFindPhoneNotification(appContext)

        autoStopJob = scope.launch {
            delay(25_000L)
            stopRinging(appContext)
        }
    }

    fun stopRinging(context: Context) {
        autoStopJob?.cancel()
        autoStopJob = null
        try {
            ringtone?.stop()
        } catch (_: Exception) {
        }
        ringtone = null
        cancelVibration(context)
        try {
            NotificationManagerCompat.from(context).cancel(AppConstants.NOTIFICATION_ID_FIND_PHONE)
        } catch (_: Exception) {
        }
    }

    private fun vibratePattern(context: Context) {
        try {
            val pattern = longArrayOf(0, 500, 250, 500, 250)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
            } else {
                @Suppress("DEPRECATION")
                val v = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v?.vibrate(VibrationEffect.createWaveform(pattern, 0))
                } else {
                    @Suppress("DEPRECATION")
                    v?.vibrate(pattern, 0)
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun cancelVibration(context: Context) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.cancel()
            } else {
                @Suppress("DEPRECATION")
                val v = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                v?.cancel()
            }
        } catch (_: Exception) {
        }
    }

    private fun postFindPhoneNotification(context: Context) {
        if (!PermissionHelper.hasNotificationPermission(context)) return
        val openPending = PendingIntent.getActivity(
            context,
            4501,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopPending = PendingIntent.getBroadcast(
            context,
            4502,
            Intent(context, FindPhoneStopReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, AppConstants.NOTIFICATION_CHANNEL_FIND_PHONE)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Find Phone from ${AppConstants.APP_NAME}")
            .setContentText("Your keychain is ringing this phone (overrides Silent Mode).")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .setContentIntent(openPending)
            .addAction(0, "Stop Ringing", stopPending)
            .setDeleteIntent(stopPending)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(AppConstants.NOTIFICATION_ID_FIND_PHONE, notification)
        } catch (_: SecurityException) {
        }
    }
}

class FindPhoneStopReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        FindPhoneAlertManager.stopRinging(context)
    }
}
