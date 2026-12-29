package com.example.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.R
import com.example.ble.KeychainBleManager
import com.example.core.AppConstants
import com.example.core.BleProtocol
import com.example.core.ReminderItem
import com.example.data.LocalSettingsStore
import com.example.util.PermissionHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object ReminderScheduler {
    const val EXTRA_REMINDER_ID = "extra_reminder_id"
    const val EXTRA_REMINDER_TEXT = "extra_reminder_text"

    fun schedule(context: Context, item: ReminderItem) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pending = buildPendingIntent(context, item.id, item.text)
        try {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                item.triggerAtMillis,
                pending
            )
        } catch (_: SecurityException) {
            // Fallback gracefully
        }
    }

    fun cancel(context: Context, reminderId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pending = buildPendingIntent(context, reminderId, "")
        alarmManager.cancel(pending)
    }

    private fun buildPendingIntent(context: Context, id: String, text: String): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_REMINDER_ID, id)
            putExtra(EXTRA_REMINDER_TEXT, text)
        }
        return PendingIntent.getBroadcast(
            context,
            id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val id = intent?.getStringExtra(ReminderScheduler.EXTRA_REMINDER_ID).orEmpty()
        val text = intent?.getStringExtra(ReminderScheduler.EXTRA_REMINDER_TEXT).orEmpty()
        if (text.isBlank()) return

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val store = LocalSettingsStore(context)
                val settings = store.current()
                val silent = store.isSilentActive(settings)
                if (!silent) {
                    val bleManager = KeychainBleManager.getInstance(context)
                    bleManager.sendCommand(BleProtocol.remindCommand(text))
                }

                if (PermissionHelper.hasNotificationPermission(context)) {
                    val notification = NotificationCompat.Builder(context, AppConstants.NOTIFICATION_CHANNEL_REMINDERS)
                        .setSmallIcon(R.mipmap.ic_launcher)
                        .setContentTitle("${AppConstants.APP_NAME} Reminder")
                        .setContentText(text)
                        .setSilent(silent)
                        .setAutoCancel(true)
                        .build()
                    try {
                        NotificationManagerCompat.from(context).notify(id.hashCode(), notification)
                    } catch (_: SecurityException) {
                    }
                }

                val updated = settings.reminders.map {
                    if (it.id == id) it.copy(fired = true) else it
                }
                store.saveReminders(updated)
            } finally {
                pending.finish()
            }
        }
    }
}
