package com.example.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.R
import com.example.core.AppConstants
import com.example.data.LocalSettingsStore
import com.example.util.PermissionHelper
import com.example.widget.MeekiWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

data class SilentToggleResult(
    val silentNow: Boolean,
    val dndAccessMissing: Boolean,
    val untilMillis: Long
)

/**
 * Coordinates Silent/Normal Mode for BOTH the phone ringer and meeki keychain alerts.
 * Note: Find Me / Find Keys is strictly excluded from Silent Mode and always rings.
 */
object SilentModeController {
    private const val ALARM_REQUEST_CODE = 4401

    suspend fun toggle(context: Context): SilentToggleResult {
        val store = LocalSettingsStore(context)
        val settings = store.current()
        return if (store.isSilentActive(settings)) {
            disable(context, notifyUser = false)
            SilentToggleResult(silentNow = false, dndAccessMissing = false, untilMillis = 0L)
        } else {
            enableFor(context, durationMs = 0L)
        }
    }

    suspend fun enableFor(context: Context, durationMs: Long): SilentToggleResult {
        val store = LocalSettingsStore(context)
        val existing = store.current()
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val hasDnd = PermissionHelper.hasDndPolicyAccess(context)

        val previousRinger = if (!store.isSilentActive(existing) && audio != null) {
            when (audio.ringerMode) {
                AudioManager.RINGER_MODE_VIBRATE -> AudioManager.RINGER_MODE_VIBRATE
                AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_NORMAL
                else -> existing.previousRingerMode
            }
        } else {
            existing.previousRingerMode
        }

        if (hasDnd && audio != null) {
            try {
                audio.ringerMode = AudioManager.RINGER_MODE_SILENT
            } catch (_: SecurityException) {
                // Fallback safely — keychain alerts are still muted
            }
        }

        val untilMillis = if (durationMs > 0L) System.currentTimeMillis() + durationMs else 0L
        store.setSilentModeState(
            enabled = true,
            untilMillis = untilMillis,
            previousRingerMode = previousRinger
        )

        if (untilMillis > 0L) {
            scheduleAutoUnmute(context, untilMillis)
        } else {
            cancelAutoUnmute(context)
        }

        MeekiWidgetProvider.refreshAll(context)
        return SilentToggleResult(
            silentNow = true,
            dndAccessMissing = !hasDnd,
            untilMillis = untilMillis
        )
    }

    suspend fun disable(context: Context, notifyUser: Boolean = false) {
        val store = LocalSettingsStore(context)
        val existing = store.current()
        cancelAutoUnmute(context)

        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (PermissionHelper.hasDndPolicyAccess(context) && audio != null) {
            try {
                val restoreMode = when (existing.previousRingerMode) {
                    AudioManager.RINGER_MODE_VIBRATE -> AudioManager.RINGER_MODE_VIBRATE
                    else -> AudioManager.RINGER_MODE_NORMAL
                }
                audio.ringerMode = restoreMode
            } catch (_: SecurityException) {
                // Safe ignore
            }
        }

        store.setSilentModeState(enabled = false, untilMillis = 0L)
        MeekiWidgetProvider.refreshAll(context)

        if (notifyUser && PermissionHelper.hasNotificationPermission(context)) {
            val notification = NotificationCompat.Builder(context, AppConstants.NOTIFICATION_CHANNEL_ALERTS)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("${AppConstants.APP_NAME} is back to Normal Mode")
                .setContentText("Your Silent Mode timer ended. Phone ringer and alerts are restored.")
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()
            try {
                NotificationManagerCompat.from(context)
                    .notify(AppConstants.NOTIFICATION_ID_SILENT_STATUS, notification)
            } catch (_: SecurityException) {
            }
        }
    }

    suspend fun ensureExpirySynced(context: Context) {
        val store = LocalSettingsStore(context)
        val current = store.current()
        if (current.silentModeEnabled && current.silentUntilMillis > 0L &&
            System.currentTimeMillis() >= current.silentUntilMillis
        ) {
            disable(context, notifyUser = false)
        }
    }

    suspend fun rescheduleIfActive(context: Context) {
        val store = LocalSettingsStore(context)
        val current = store.current()
        if (!current.silentModeEnabled) return
        if (current.silentUntilMillis > 0L) {
            if (System.currentTimeMillis() >= current.silentUntilMillis) {
                disable(context, notifyUser = false)
            } else {
                scheduleAutoUnmute(context, current.silentUntilMillis)
            }
        }
    }

    private fun scheduleAutoUnmute(context: Context, triggerAtMillis: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pending = buildPendingIntent(context)
        try {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
        } catch (_: SecurityException) {
            // Safe fallback — ensureExpirySynced() handles recovery on resume/check
        }
    }

    private fun cancelAutoUnmute(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        am.cancel(buildPendingIntent(context))
    }

    private fun buildPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, SilentModeReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class SilentModeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                SilentModeController.disable(context, notifyUser = true)
            } finally {
                pending.finish()
            }
        }
    }
}
