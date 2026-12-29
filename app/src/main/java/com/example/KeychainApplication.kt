package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import android.util.Log
import com.example.core.AppConstants
import com.example.core.SafeFirebase

class KeychainApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        SafeFirebase.tryInitialize(this)
        try {
            createNotificationChannels()
        } catch (t: Throwable) {
            Log.w("KeychainApp", "Could not create notification channels: ${t.message}")
        }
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
            val alertsChannel = NotificationChannel(
                AppConstants.NOTIFICATION_CHANNEL_ALERTS,
                "${AppConstants.APP_NAME} Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Low-battery, disconnect, and Silent Mode timer alerts."
            }
            val findPhoneChannel = NotificationChannel(
                AppConstants.NOTIFICATION_CHANNEL_FIND_PHONE,
                "${AppConstants.APP_NAME} Find Phone",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "High-priority Find Phone alerts that bypass Silent Mode."
                enableVibration(true)
                setBypassDnd(true)
            }
            manager.createNotificationChannel(connectionChannel)
            manager.createNotificationChannel(reminderChannel)
            manager.createNotificationChannel(alertsChannel)
            manager.createNotificationChannel(findPhoneChannel)
        }
    }
}
