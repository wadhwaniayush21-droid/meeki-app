package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.ble.KeychainBleManager
import com.example.core.AppConstants
import com.example.core.BleProtocol
import com.example.core.ConnectionStatus
import com.example.data.LocalSettingsStore
import com.example.service.SilentModeController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Native Android Home Screen Widget for meeki (`Silent`, `Find Keys`, `Sync Now`).
 * Styled in the midnight plum-violet mascot palette with zero extra library dependencies.
 */
class MeekiWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateIds(context, appWidgetManager, appWidgetIds)
            } finally {
                pending.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action !in setOf(ACTION_TOGGLE_SILENT, ACTION_FIND_KEYS, ACTION_SYNC_NOW)) return

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val ble = KeychainBleManager.getInstance(context)
                when (action) {
                    ACTION_TOGGLE_SILENT -> {
                        SilentModeController.toggle(context)
                    }
                    ACTION_FIND_KEYS -> {
                        // Find Me / Find Keys always rings, bypassing Silent Mode completely.
                        if (ble.telemetry.value.findActive) {
                            ble.clearFindAlert()
                        } else {
                            ble.sendCommand(BleProtocol.findCommand())
                        }
                    }
                    ACTION_SYNC_NOW -> {
                        ble.performInitialSync()
                    }
                }
                refreshAll(context)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE_SILENT = "com.example.widget.ACTION_TOGGLE_SILENT"
        const val ACTION_FIND_KEYS = "com.example.widget.ACTION_FIND_KEYS"
        const val ACTION_SYNC_NOW = "com.example.widget.ACTION_SYNC_NOW"

        fun refreshAll(context: Context) {
            try {
                val manager = AppWidgetManager.getInstance(context)
                val component = ComponentName(context, MeekiWidgetProvider::class.java)
                val ids = manager.getAppWidgetIds(component)
                if (ids.isEmpty()) return
                CoroutineScope(Dispatchers.IO).launch {
                    updateIds(context, manager, ids)
                }
            } catch (_: Exception) {
            }
        }

        fun requestPinWidget(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
            return try {
                val manager = AppWidgetManager.getInstance(context)
                if (!manager.isRequestPinAppWidgetSupported) return false
                val provider = ComponentName(context, MeekiWidgetProvider::class.java)
                manager.requestPinAppWidget(provider, null, null)
            } catch (_: Exception) {
                false
            }
        }

        private suspend fun updateIds(
            context: Context,
            manager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val store = LocalSettingsStore(context)
            val settings = store.current()
            val silent = store.isSilentActive(settings)
            val telemetry = KeychainBleManager.getInstance(context).telemetry.value

            val (statusLabel, dotRes) = when (telemetry.connectionStatus) {
                ConnectionStatus.CONNECTED -> "Connected" to R.drawable.bg_widget_dot_connected
                ConnectionStatus.DEMO -> "Demo Mode" to R.drawable.bg_widget_dot_demo
                ConnectionStatus.CONNECTING -> "Connecting" to R.drawable.bg_widget_dot_demo
                ConnectionStatus.RECONNECTING -> "Reconnecting" to R.drawable.bg_widget_dot_demo
                ConnectionStatus.SCANNING -> "Scanning" to R.drawable.bg_widget_dot_demo
                ConnectionStatus.DISCONNECTED -> "Disconnected" to R.drawable.bg_widget_dot_disconnected
            }

            val batteryText = telemetry.batteryPercent?.let { "$it%" } ?: "--%"

            val openIntent = PendingIntent.getActivity(
                context,
                6000,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val silentPending = actionPendingIntent(context, ACTION_TOGGLE_SILENT, 6001)
            val findPending = actionPendingIntent(context, ACTION_FIND_KEYS, 6002)
            val syncPending = actionPendingIntent(context, ACTION_SYNC_NOW, 6003)

            for (id in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_meeki).apply {
                    setTextViewText(R.id.widget_title, AppConstants.APP_NAME)
                    setTextViewText(R.id.widget_status_text, if (silent) "$statusLabel · Silent" else statusLabel)
                    setImageViewResource(R.id.widget_status_dot, dotRes)
                    setTextViewText(R.id.widget_battery_text, batteryText)

                    setTextViewText(R.id.widget_btn_silent, if (silent) "Silent" else "Normal")
                    setInt(
                        R.id.widget_btn_silent,
                        "setBackgroundResource",
                        if (silent) R.drawable.bg_widget_btn_silent else R.drawable.bg_widget_btn
                    )
                    setTextColor(
                        R.id.widget_btn_silent,
                        if (silent) Color.parseColor("#FF7A99") else Color.parseColor("#FAF6FF")
                    )

                    setTextViewText(
                        R.id.widget_btn_find,
                        if (telemetry.findActive) "Stop Buzz" else "Find Keys"
                    )
                    setInt(
                        R.id.widget_btn_find,
                        "setBackgroundResource",
                        if (telemetry.findActive) R.drawable.bg_widget_btn_find else R.drawable.bg_widget_btn
                    )
                    setTextColor(
                        R.id.widget_btn_find,
                        if (telemetry.findActive) Color.parseColor("#E0A6FF") else Color.parseColor("#FAF6FF")
                    )

                    setOnClickPendingIntent(R.id.widget_header, openIntent)
                    setOnClickPendingIntent(R.id.widget_btn_silent, silentPending)
                    setOnClickPendingIntent(R.id.widget_btn_find, findPending)
                    setOnClickPendingIntent(R.id.widget_btn_sync, syncPending)
                }
                manager.updateAppWidget(id, views)
            }
        }

        private fun actionPendingIntent(context: Context, action: String, requestCode: Int): PendingIntent {
            val intent = Intent(context, MeekiWidgetProvider::class.java).apply {
                this.action = action
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
