package com.example.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.ble.KeychainBleManager
import com.example.core.AppConstants
import com.example.core.BleProtocol
import com.example.core.ConnectionStatus
import com.example.data.LocalSettingsStore
import com.example.util.PermissionHelper
import com.example.widget.MeekiWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Android 14/15/16 compliant foreground service (`connectedDevice`) holding the live BLE link,
 * auto-reconnecting when dropped, and syncing Time & Open-Meteo Weather every 30 minutes.
 */
class KeychainForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var bleManager: KeychainBleManager
    private lateinit var settingsStore: LocalSettingsStore
    private var periodicSyncJob: Job? = null
    private var disconnectAlertJob: Job? = null
    private var lastStatus: ConnectionStatus = ConnectionStatus.DISCONNECTED
    private var lowBatteryAlertSent: Boolean = false

    override fun onCreate() {
        super.onCreate()
        bleManager = KeychainBleManager.getInstance(this)
        settingsStore = LocalSettingsStore(this)
        startInForeground(buildStatusNotification("Ready to connect"))

        serviceScope.launch {
            bleManager.telemetry.collectLatest { state ->
                val settings = settingsStore.current()
                val silent = settingsStore.isSilentActive(settings)
                val silentSuffix = if (silent) " · Silent" else ""
                val text = when (state.connectionStatus) {
                    ConnectionStatus.CONNECTED -> {
                        val bat = state.batteryPercent?.let { " · $it%" } ?: ""
                        "Connected to ${state.connectedDeviceName.ifBlank { AppConstants.APP_NAME }}$bat$silentSuffix"
                    }
                    ConnectionStatus.DEMO -> "Demo mode active · ${state.batteryPercent ?: 87}%$silentSuffix"
                    ConnectionStatus.RECONNECTING -> "Reconnecting to ${AppConstants.APP_NAME}...$silentSuffix"
                    ConnectionStatus.CONNECTING -> "Connecting to ${AppConstants.APP_NAME}...$silentSuffix"
                    ConnectionStatus.SCANNING -> "Scanning for ${AppConstants.APP_NAME}...$silentSuffix"
                    ConnectionStatus.DISCONNECTED -> "Disconnected · Waiting for ${AppConstants.APP_NAME}$silentSuffix"
                }
                val manager = getSystemService(android.app.NotificationManager::class.java)
                manager?.notify(AppConstants.NOTIFICATION_ID_FOREGROUND, buildStatusNotification(text))

                evaluateBatteryAlert(state.batteryPercent, settings.lowBatteryAlertEnabled, silent)
                evaluateDisconnectAlert(state.connectionStatus, settings.disconnectAlertEnabled, silent)
                lastStatus = state.connectionStatus
                MeekiWidgetProvider.refreshAll(this@KeychainForegroundService)
            }
        }

        periodicSyncJob = serviceScope.launch {
            while (true) {
                delay(AppConstants.WEATHER_SYNC_INTERVAL_MS)
                if (bleManager.isLinkReady()) {
                    bleManager.sendCommand(BleProtocol.timeCommand())
                    if (settingsStore.current().autoSyncWeather) {
                        bleManager.fetchAndPushWeather()
                    }
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                bleManager.disconnect()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_SYNC_NOW -> {
                bleManager.performInitialSync()
            }
            else -> {
                bleManager.tryAutoReconnect()
            }
        }
        return START_STICKY
    }

    private fun startInForeground(notification: Notification) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    AppConstants.NOTIFICATION_ID_FOREGROUND,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                )
            } else {
                startForeground(AppConstants.NOTIFICATION_ID_FOREGROUND, notification)
            }
        } catch (_: Exception) {
            stopSelf()
        }
    }

    private fun buildStatusNotification(contentText: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingOpen = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val syncIntent = Intent(this, KeychainForegroundService::class.java).apply {
            action = ACTION_SYNC_NOW
        }
        val pendingSync = PendingIntent.getService(
            this,
            1,
            syncIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, AppConstants.NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(AppConstants.APP_NAME)
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pendingOpen)
            .addAction(0, "Sync", pendingSync)
            .build()
    }

    private fun evaluateBatteryAlert(batteryPercent: Int?, enabled: Boolean, silent: Boolean) {
        if (batteryPercent == null) return
        if (batteryPercent > AppConstants.LOW_BATTERY_RESET_PCT) {
            lowBatteryAlertSent = false
            return
        }
        if (!enabled || lowBatteryAlertSent) return
        if (batteryPercent <= AppConstants.LOW_BATTERY_THRESHOLD_PCT) {
            lowBatteryAlertSent = true
            postAlertNotification(
                notificationId = AppConstants.NOTIFICATION_ID_LOW_BATTERY,
                title = "${AppConstants.APP_NAME} battery low ($batteryPercent%)",
                text = "Charge your keychain soon to keep alerts and Find Keys ready.",
                silent = silent
            )
        }
    }

    private fun evaluateDisconnectAlert(
        newStatus: ConnectionStatus,
        enabled: Boolean,
        silent: Boolean
    ) {
        if (newStatus == ConnectionStatus.CONNECTED || newStatus == ConnectionStatus.DEMO) {
            disconnectAlertJob?.cancel()
            disconnectAlertJob = null
            if (lastStatus != ConnectionStatus.CONNECTED && lastStatus != ConnectionStatus.DEMO) {
                try {
                    getSystemService(android.app.NotificationManager::class.java)
                        ?.cancel(AppConstants.NOTIFICATION_ID_DISCONNECT)
                } catch (_: Exception) {
                }
            }
            return
        }

        val droppedUnexpectedly = lastStatus == ConnectionStatus.CONNECTED &&
            (newStatus == ConnectionStatus.RECONNECTING || newStatus == ConnectionStatus.DISCONNECTED) &&
            !bleManager.isUserInitiatedDisconnect()

        if (droppedUnexpectedly && enabled && disconnectAlertJob == null) {
            disconnectAlertJob = serviceScope.launch {
                delay(AppConstants.DISCONNECT_ALERT_GRACE_MS)
                val current = bleManager.telemetry.value.connectionStatus
                if (current != ConnectionStatus.CONNECTED && current != ConnectionStatus.DEMO &&
                    !bleManager.isUserInitiatedDisconnect()
                ) {
                    val saved = settingsStore.current()
                    val isSilentNow = settingsStore.isSilentActive(saved)
                    val lastSeenText = if (saved.lastSeenLat != null && saved.lastSeenLon != null) {
                        val stamp = saved.lastSeenMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
                        val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(stamp))
                        val accSuffix = saved.lastSeenAccuracyMeters?.let { acc ->
                            when {
                                acc <= 100f -> " (±${acc.roundToInt()}m)"
                                acc < 1000f -> " (~${acc.roundToInt()}m approx)"
                                else -> " (~${String.format(Locale.US, "%.1f", acc / 1000f)} km approx)"
                            }
                        } ?: ""
                        "Last seen near ${String.format(Locale.US, "%.5f, %.5f", saved.lastSeenLat, saved.lastSeenLon)}$accSuffix at $time."
                    } else {
                        "Tap to reconnect or check your keys."
                    }
                    postAlertNotification(
                        notificationId = AppConstants.NOTIFICATION_ID_DISCONNECT,
                        title = "${AppConstants.APP_NAME} disconnected",
                        text = lastSeenText,
                        silent = isSilentNow || silent
                    )
                }
                disconnectAlertJob = null
            }
        }
    }

    private fun postAlertNotification(
        notificationId: Int,
        title: String,
        text: String,
        silent: Boolean
    ) {
        if (!PermissionHelper.hasNotificationPermission(this)) return
        val openPending = PendingIntent.getActivity(
            this,
            notificationId,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, AppConstants.NOTIFICATION_CHANNEL_ALERTS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setSilent(silent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openPending)
            .build()
        try {
            getSystemService(android.app.NotificationManager::class.java)
                ?.notify(notificationId, notification)
        } catch (_: SecurityException) {
        }
    }

    override fun onDestroy() {
        disconnectAlertJob?.cancel()
        periodicSyncJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.example.action.START_KEYCHAIN_SERVICE"
        const val ACTION_STOP = "com.example.action.STOP_KEYCHAIN_SERVICE"
        const val ACTION_SYNC_NOW = "com.example.action.SYNC_KEYCHAIN_NOW"

        fun startIfPermitted(context: Context) {
            if (!PermissionHelper.hasBluetoothConnectPermission(context)) return
            val intent = Intent(context, KeychainForegroundService::class.java).apply {
                action = ACTION_START
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (_: Exception) {
                // Guard against Android 12+ background start restrictions
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, KeychainForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {
                // Safe ignore
            }
        }
    }
}
