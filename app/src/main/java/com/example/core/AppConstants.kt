package com.example.core

import java.util.UUID

/**
 * Single source of truth for brand identity and ESP32-C3 BLE GATT constants.
 */
object AppConstants {
    const val APP_NAME = "meeki"
    const val PREVIOUS_DEVICE_NAME = "Keychain"
    const val LEGACY_DEVICE_NAME = "MIMO"

    val SERVICE_UUID: UUID = UUID.fromString("7b8a0001-1234-5678-1234-56789abcdef0")
    val RX_CHAR_UUID: UUID = UUID.fromString("7b8a0002-1234-5678-1234-56789abcdef0")
    val TX_CHAR_UUID: UUID = UUID.fromString("7b8a0003-1234-5678-1234-56789abcdef0")
    val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    const val BLE_MTU_TARGET = 185
    const val BLE_MAX_PACKET_BYTES = 159

    const val NOTIFICATION_CHANNEL_ID = "keychain_connection_channel"
    const val NOTIFICATION_ID_FOREGROUND = 1001
    const val NOTIFICATION_CHANNEL_REMINDERS = "keychain_reminders_channel"
    const val NOTIFICATION_CHANNEL_ALERTS = "meeki_alerts_channel"
    const val NOTIFICATION_CHANNEL_FIND_PHONE = "meeki_find_phone_channel"
    const val NOTIFICATION_ID_LOW_BATTERY = 1002
    const val NOTIFICATION_ID_DISCONNECT = 1003
    const val NOTIFICATION_ID_FIND_PHONE = 1004
    const val NOTIFICATION_ID_SILENT_STATUS = 1005
    const val LOW_BATTERY_THRESHOLD_PCT = 20
    const val LOW_BATTERY_RESET_PCT = 30
    const val DISCONNECT_ALERT_GRACE_MS = 10_000L
    const val NTAG213_USABLE_BYTES = 137

    const val WEATHER_SYNC_INTERVAL_MS = 30L * 60L * 1000L

    /** Pre-selected notification mirroring apps per user preference: WhatsApp, SMS, Instagram. */
    val DEFAULT_MIRRORED_APPS: List<MirroredApp> = listOf(
        MirroredApp("com.whatsapp", "WhatsApp", "Messaging", defaultEnabled = true),
        MirroredApp("com.whatsapp.w4b", "WhatsApp Business", "Messaging", defaultEnabled = false),
        MirroredApp("com.google.android.apps.messaging", "Messages (SMS)", "SMS", defaultEnabled = true),
        MirroredApp("com.android.mms", "SMS / MMS", "SMS", defaultEnabled = true),
        MirroredApp("com.instagram.android", "Instagram", "Social", defaultEnabled = true),
        MirroredApp("org.telegram.messenger", "Telegram", "Messaging", defaultEnabled = false),
        MirroredApp("com.google.android.gm", "Gmail", "Email", defaultEnabled = false)
    )

    val DEFAULT_ENABLED_PACKAGES: Set<String> = DEFAULT_MIRRORED_APPS
        .filter { it.defaultEnabled }
        .map { it.packageName }
        .toSet()

    const val DEFAULT_WEATHER_CITY = "Mumbai"
    const val DEFAULT_QUIET_START_MINUTES = 23 * 60 // 11:00 PM
    const val DEFAULT_QUIET_END_MINUTES = 7 * 60    // 07:00 AM
}
