package com.example.service

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.telephony.TelephonyManager
import com.example.ble.KeychainBleManager
import com.example.core.BleProtocol
import com.example.util.PermissionHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Sends `CALL:Name|Number` on incoming ringing calls and `CALL_END` when answered/ended.
 * Gracefully skips if phone-state permission has not been granted.
 */
class CallStateReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        if (!PermissionHelper.hasPhoneStatePermission(context)) return

        val bleManager = KeychainBleManager.getInstance(context)
        if (!bleManager.isLinkReady()) return

        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        when (state) {
            TelephonyManager.EXTRA_STATE_RINGING -> {
                val pending = goAsync()
                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                    try {
                        val store = com.example.data.LocalSettingsStore(context)
                        if (store.isKeychainMuted(store.current())) return@launch
                        @Suppress("DEPRECATION")
                        val number = if (PermissionHelper.hasCallLogPermission(context)) {
                            intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER).orEmpty()
                        } else {
                            ""
                        }
                        val name = if (number.isNotBlank() && PermissionHelper.hasContactsPermission(context)) {
                            lookupContactName(context, number)
                        } else {
                            "Incoming Call"
                        }
                        bleManager.sendCommand(BleProtocol.callCommand(name, number))
                    } finally {
                        pending.finish()
                    }
                }
            }
            TelephonyManager.EXTRA_STATE_OFFHOOK,
            TelephonyManager.EXTRA_STATE_IDLE -> {
                bleManager.sendCommand(BleProtocol.callEndCommand())
            }
        }
    }

    @SuppressLint("Range")
    private fun lookupContactName(context: Context, number: String): String {
        return try {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(number)
            )
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getString(0)?.takeIf { it.isNotBlank() } ?: "Caller"
                } else {
                    "Caller"
                }
            } ?: "Caller"
        } catch (_: Exception) {
            "Caller"
        }
    }
}
