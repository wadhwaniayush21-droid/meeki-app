package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.example.core.AppConstants

class KeychainApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            val connectionChannel = NotificationChannel(
                AppConstants.NOTIFICATION_CHANNEL_ID,
                "${AppConstants.APP_NAME} Connection",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps the live Bluetooth link to your ${AppConstants.APP_NAME} active."
                setShowBadge(false)
            }
            val reminderChannel = NotificationChannel(
                AppConstants.NOTIFICATION_CHANNEL_REMINDERS,
                "${AppConstants.APP_NAME} Reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Scheduled reminders pushed to your ${AppConstants.APP_NAME} OLED."
            }
            manager.createNotificationChannel(connectionChannel)
            manager.createNotificationChannel(reminderChannel)
        }
    }
}
