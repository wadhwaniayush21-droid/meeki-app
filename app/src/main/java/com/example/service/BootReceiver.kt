package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.LocalSettingsStore
import com.example.util.PermissionHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Restarts KeychainForegroundService after device reboot if auto-reconnect is enabled
 * and required Bluetooth permissions are granted.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                SilentModeController.rescheduleIfActive(context)
                val settings = LocalSettingsStore(context).current()
                if (settings.autoReconnect &&
                    settings.savedDeviceAddress.isNotBlank() &&
                    PermissionHelper.hasBluetoothPermissions(context)
                ) {
                    KeychainForegroundService.startIfPermitted(context)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
