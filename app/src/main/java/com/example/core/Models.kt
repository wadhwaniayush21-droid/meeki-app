package com.example.core

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class OledExpression(
    val code: String,
    val label: String,
    val moodTag: String,
    val durationSec: Int
) {
    HAPPY("HAPPY", "Happy", "Bright", 5),
    PET("PET", "Pet", "Sparkle", 6),
    LOVE("LOVE", "Love", "Warm", 6),
    WINK("WINK", "Wink", "Playful", 4),
    PLAY("PLAY", "Play", "Cheeky", 5),
    CURIOUS("CURIOUS", "Curious", "Wonder", 5),
    SURPRISE("SURPRISE", "Surprise", "Alert", 4),
    SHY("SHY", "Shy", "Blush", 5),
    GIGGLE("GIGGLE", "Giggle", "Joy", 5),
    STARRY("STARRY", "Starry", "Dazzled", 6),
    SMUG("SMUG", "Smug", "Confident", 5),
    DIZZY("DIZZY", "Dizzy", "Spin", 4),
    YAWN("YAWN", "Yawn", "Tired", 6),
    GRUMPY("GRUMPY", "Grumpy", "Feisty", 4),
    COOL("COOL", "Cool", "Shades", 6),
    EXCITED("EXCITED", "Excited", "Hyped", 5),
    THINK("THINK", "Think", "Focus", 5),
    SLEEPY("SLEEPY", "Sleepy", "Drift", 8)
}

enum class KeychainMode(
    val index: Int,
    val label: String,
    val subtitle: String
) {
    CLOCK(0, "Clock", "Time & Pet"),
    WEATHER(1, "Weather", "Live Temp"),
    MUSIC(2, "Music", "Now Playing"),
    FOCUS(3, "Focus", "Pomodoro"),
    GAME(4, "Game", "Mini Pet")
}

enum class ConnectionStatus {
    DISCONNECTED,
    SCANNING,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
    DEMO
}

data class ScannedBleDevice(
    val name: String,
    val address: String,
    val rssi: Int,
    val matchesKeychainService: Boolean,
    val isBonded: Boolean = false
)

data class NowPlayingState(
    val playing: Boolean = false,
    val title: String = "Midnight Signal",
    val artist: String = "Demo Track",
    val sourceApp: String = ""
)

data class WeatherState(
    val city: String = AppConstants.DEFAULT_WEATHER_CITY,
    val tempC: Int = 28,
    val condition: String = "Clear",
    val lastUpdatedMillis: Long = 0L,
    val isLoading: Boolean = false,
    val error: String? = null
)

data class TelemetryState(
    val connectionStatus: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val connectedDeviceName: String = "",
    val connectedDeviceAddress: String = "",
    val rssi: Int? = null,
    val batteryPercent: Int? = null,
    val chipTempC: Int? = null,
    val focusSessions: Int = 0,
    val timeSynced: Boolean = false,
    val weatherSynced: Boolean = false,
    val musicSynced: Boolean = false,
    val hidConnected: Boolean = false,
    val demoAwake: Boolean = false,
    val activeMode: KeychainMode = KeychainMode.CLOCK,
    val activeExpression: OledExpression = OledExpression.HAPPY,
    val isIdleAutoRotate: Boolean = true,
    val findActive: Boolean = false,
    val callBannerText: String? = null,
    val lastStatMillis: Long = 0L,
    val lastSyncMillis: Long = 0L
)

enum class BleLogLevel { TX, RX, SYS, ERR }

data class BleLogEntry(
    val id: Long,
    val timestamp: String,
    val level: BleLogLevel,
    val message: String
)

data class MirroredApp(
    val packageName: String,
    val label: String,
    val category: String,
    val defaultEnabled: Boolean
)

data class ReminderItem(
    val id: String,
    val text: String,
    val triggerAtMillis: Long,
    val fired: Boolean = false
)

enum class NfcTagType(
    val label: String,
    val shortCode: String,
    val actionHint: String
) {
    LINK("Web Link", "URL", "Opens URL"),
    UPI("UPI Pay", "UPI", "Pay via UPI"),
    PHONE("Phone Call", "CALL", "Dials #"),
    NOTE("Quick Note", "NOTE", "Shows text"),
    CONTACT("Contact Card", "VCF", "Saves info")
}

data class NfcTagDraft(
    val type: NfcTagType = NfcTagType.LINK,
    val primaryValue: String = "",
    val secondaryValue: String = "",
    val tertiaryValue: String = "",
    val lastWrittenMillis: Long = 0L
)

data class KeychainSettings(
    val guestMode: Boolean = false,
    val onboardingComplete: Boolean = false,
    val savedDeviceAddress: String = "",
    val savedDeviceName: String = "",
    val autoReconnect: Boolean = true,
    val autoSyncWeather: Boolean = true,
    val autoSyncMusic: Boolean = true,
    val mediaKeyFallback: Boolean = false,
    val darkTheme: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val demoModeEnabled: Boolean = false,
    val weatherCity: String = AppConstants.DEFAULT_WEATHER_CITY,
    val emergencyPhone: String = "",
    val quietHoursEnabled: Boolean = false,
    val quietStartMinutes: Int = AppConstants.DEFAULT_QUIET_START_MINUTES,
    val quietEndMinutes: Int = AppConstants.DEFAULT_QUIET_END_MINUTES,
    val enabledPackages: Set<String> = AppConstants.DEFAULT_ENABLED_PACKAGES,
    val petCountToday: Int = 0,
    val petCountDate: String = "",
    val focusSessions: Int = 0,
    val lastConnectedMillis: Long = 0L,
    val lastSeenLat: Double? = null,
    val lastSeenLon: Double? = null,
    val lastSeenMillis: Long = 0L,
    val lastSeenAccuracyMeters: Float? = null,
    val reminders: List<ReminderItem> = emptyList(),
    val silentModeEnabled: Boolean = false,
    val silentUntilMillis: Long = 0L,
    val previousRingerMode: Int = 2, // AudioManager.RINGER_MODE_NORMAL
    val lowBatteryAlertEnabled: Boolean = true,
    val disconnectAlertEnabled: Boolean = true,
    val lastNfcDraft: NfcTagDraft = NfcTagDraft()
)

@Keep
@IgnoreExtraProperties
data class UserProfileFirestore(
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val emergencyPhone: String = "",
    val weatherCity: String = AppConstants.DEFAULT_WEATHER_CITY,
    val quietHoursEnabled: Boolean = false,
    val quietStartMinutes: Int = AppConstants.DEFAULT_QUIET_START_MINUTES,
    val quietEndMinutes: Int = AppConstants.DEFAULT_QUIET_END_MINUTES,
    val enabledPackages: List<String> = AppConstants.DEFAULT_ENABLED_PACKAGES.toList(),
    val petCountToday: Int = 0,
    val petCountDate: String = "",
    val focusSessions: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class PermissionSnapshot(
    val bluetoothGranted: Boolean = false,
    val notificationsGranted: Boolean = false,
    val batteryUnrestricted: Boolean = false,
    val notificationListenerGranted: Boolean = false,
    val phoneStateGranted: Boolean = false,
    val callLogGranted: Boolean = false,
    val contactsGranted: Boolean = false,
    val locationGranted: Boolean = false,
    val preciseLocationGranted: Boolean = false,
    val dndPolicyGranted: Boolean = false
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
