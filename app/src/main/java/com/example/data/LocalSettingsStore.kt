package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.AppConstants
import com.example.core.BleProtocol
import com.example.core.KeychainSettings
import com.example.core.NfcTagDraft
import com.example.core.NfcTagType
import com.example.core.ReminderItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.Calendar

private val Context.keychainDataStore: DataStore<Preferences> by preferencesDataStore(name = "keychain_prefs")

class LocalSettingsStore(private val context: Context) {

    private object Keys {
        val GUEST_MODE = booleanPreferencesKey("guest_mode")
        val ONBOARDING_COMPLETE = booleanPreferencesKey("onboarding_complete")
        val SAVED_DEVICE_ADDRESS = stringPreferencesKey("saved_device_address")
        val SAVED_DEVICE_NAME = stringPreferencesKey("saved_device_name")
        val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val AUTO_SYNC_WEATHER = booleanPreferencesKey("auto_sync_weather")
        val AUTO_SYNC_MUSIC = booleanPreferencesKey("auto_sync_music")
        val MEDIA_KEY_FALLBACK = booleanPreferencesKey("media_key_fallback")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val DEMO_MODE = booleanPreferencesKey("demo_mode")
        val WEATHER_CITY = stringPreferencesKey("weather_city")
        val EMERGENCY_PHONE = stringPreferencesKey("emergency_phone")
        val QUIET_HOURS_ENABLED = booleanPreferencesKey("quiet_hours_enabled")
        val QUIET_START_MINUTES = intPreferencesKey("quiet_start_minutes")
        val QUIET_END_MINUTES = intPreferencesKey("quiet_end_minutes")
        val ENABLED_PACKAGES = stringSetPreferencesKey("enabled_packages")
        val PET_COUNT_TODAY = intPreferencesKey("pet_count_today")
        val PET_COUNT_DATE = stringPreferencesKey("pet_count_date")
        val FOCUS_SESSIONS = intPreferencesKey("focus_sessions")
        val LAST_CONNECTED_MILLIS = longPreferencesKey("last_connected_millis")
        val LAST_SEEN_LAT = doublePreferencesKey("last_seen_lat")
        val LAST_SEEN_LON = doublePreferencesKey("last_seen_lon")
        val LAST_SEEN_MILLIS = longPreferencesKey("last_seen_millis")
        val LAST_SEEN_ACCURACY = floatPreferencesKey("last_seen_accuracy")
        val REMINDERS_JSON = stringPreferencesKey("reminders_json")
        val SILENT_MODE_ENABLED = booleanPreferencesKey("silent_mode_enabled")
        val SILENT_UNTIL_MILLIS = longPreferencesKey("silent_until_millis")
        val PREVIOUS_RINGER_MODE = intPreferencesKey("previous_ringer_mode")
        val LOW_BATTERY_ALERT_ENABLED = booleanPreferencesKey("low_battery_alert_enabled")
        val DISCONNECT_ALERT_ENABLED = booleanPreferencesKey("disconnect_alert_enabled")
        val LAST_NFC_DRAFT_JSON = stringPreferencesKey("last_nfc_draft_json")
    }

    val settingsFlow: Flow<KeychainSettings> = context.keychainDataStore.data
        .catch { ex ->
            if (ex is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw ex
        }
        .map { prefs ->
            val today = BleProtocol.todayIsoDate()
            val storedDate = prefs[Keys.PET_COUNT_DATE] ?: today
            val petCount = if (storedDate == today) prefs[Keys.PET_COUNT_TODAY] ?: 0 else 0
            KeychainSettings(
                guestMode = prefs[Keys.GUEST_MODE] ?: false,
                onboardingComplete = prefs[Keys.ONBOARDING_COMPLETE] ?: false,
                savedDeviceAddress = prefs[Keys.SAVED_DEVICE_ADDRESS] ?: "",
                savedDeviceName = prefs[Keys.SAVED_DEVICE_NAME] ?: "",
                autoReconnect = prefs[Keys.AUTO_RECONNECT] ?: true,
                autoSyncWeather = prefs[Keys.AUTO_SYNC_WEATHER] ?: true,
                autoSyncMusic = prefs[Keys.AUTO_SYNC_MUSIC] ?: true,
                mediaKeyFallback = prefs[Keys.MEDIA_KEY_FALLBACK] ?: false,
                darkTheme = prefs[Keys.DARK_THEME] ?: true,
                hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
                demoModeEnabled = prefs[Keys.DEMO_MODE] ?: false,
                weatherCity = prefs[Keys.WEATHER_CITY] ?: AppConstants.DEFAULT_WEATHER_CITY,
                emergencyPhone = prefs[Keys.EMERGENCY_PHONE] ?: "",
                quietHoursEnabled = prefs[Keys.QUIET_HOURS_ENABLED] ?: false,
                quietStartMinutes = prefs[Keys.QUIET_START_MINUTES] ?: AppConstants.DEFAULT_QUIET_START_MINUTES,
                quietEndMinutes = prefs[Keys.QUIET_END_MINUTES] ?: AppConstants.DEFAULT_QUIET_END_MINUTES,
                enabledPackages = prefs[Keys.ENABLED_PACKAGES] ?: AppConstants.DEFAULT_ENABLED_PACKAGES,
                petCountToday = petCount,
                petCountDate = today,
                focusSessions = prefs[Keys.FOCUS_SESSIONS] ?: 0,
                lastConnectedMillis = prefs[Keys.LAST_CONNECTED_MILLIS] ?: 0L,
                lastSeenLat = prefs[Keys.LAST_SEEN_LAT],
                lastSeenLon = prefs[Keys.LAST_SEEN_LON],
                lastSeenMillis = prefs[Keys.LAST_SEEN_MILLIS] ?: 0L,
                lastSeenAccuracyMeters = prefs[Keys.LAST_SEEN_ACCURACY],
                reminders = decodeReminders(prefs[Keys.REMINDERS_JSON]),
                silentModeEnabled = prefs[Keys.SILENT_MODE_ENABLED] ?: false,
                silentUntilMillis = prefs[Keys.SILENT_UNTIL_MILLIS] ?: 0L,
                previousRingerMode = prefs[Keys.PREVIOUS_RINGER_MODE] ?: 2,
                lowBatteryAlertEnabled = prefs[Keys.LOW_BATTERY_ALERT_ENABLED] ?: true,
                disconnectAlertEnabled = prefs[Keys.DISCONNECT_ALERT_ENABLED] ?: true,
                lastNfcDraft = decodeNfcDraft(prefs[Keys.LAST_NFC_DRAFT_JSON])
            )
        }

    suspend fun current(): KeychainSettings = settingsFlow.first()

    suspend fun setGuestMode(enabled: Boolean) {
        context.keychainDataStore.edit { it[Keys.GUEST_MODE] = enabled }
    }

    suspend fun setOnboardingComplete(complete: Boolean) {
        context.keychainDataStore.edit { it[Keys.ONBOARDING_COMPLETE] = complete }
    }

    suspend fun saveDevice(address: String, name: String) {
        context.keychainDataStore.edit {
            it[Keys.SAVED_DEVICE_ADDRESS] = address
            it[Keys.SAVED_DEVICE_NAME] = name
            it[Keys.LAST_CONNECTED_MILLIS] = System.currentTimeMillis()
        }
    }

    suspend fun forgetDevice() {
        context.keychainDataStore.edit {
            it.remove(Keys.SAVED_DEVICE_ADDRESS)
            it.remove(Keys.SAVED_DEVICE_NAME)
        }
    }

    suspend fun setAutoReconnect(enabled: Boolean) {
        context.keychainDataStore.edit { it[Keys.AUTO_RECONNECT] = enabled }
    }

    suspend fun setAutoSyncWeather(enabled: Boolean) {
        context.keychainDataStore.edit { it[Keys.AUTO_SYNC_WEATHER] = enabled }
    }

    suspend fun setAutoSyncMusic(enabled: Boolean) {
        context.keychainDataStore.edit { it[Keys.AUTO_SYNC_MUSIC] = enabled }
    }

    suspend fun setMediaKeyFallback(enabled: Boolean) {
        context.keychainDataStore.edit { it[Keys.MEDIA_KEY_FALLBACK] = enabled }
    }

    suspend fun setDarkTheme(dark: Boolean) {
        context.keychainDataStore.edit { it[Keys.DARK_THEME] = dark }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.keychainDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setDemoMode(enabled: Boolean) {
        context.keychainDataStore.edit { it[Keys.DEMO_MODE] = enabled }
    }

    suspend fun setWeatherCity(city: String) {
        context.keychainDataStore.edit { it[Keys.WEATHER_CITY] = city.trim().take(64) }
    }

    suspend fun setEmergencyPhone(phone: String) {
        context.keychainDataStore.edit { it[Keys.EMERGENCY_PHONE] = phone.trim().take(32) }
    }

    suspend fun setQuietHours(enabled: Boolean, startMinutes: Int, endMinutes: Int) {
        context.keychainDataStore.edit {
            it[Keys.QUIET_HOURS_ENABLED] = enabled
            it[Keys.QUIET_START_MINUTES] = startMinutes.coerceIn(0, 1439)
            it[Keys.QUIET_END_MINUTES] = endMinutes.coerceIn(0, 1439)
        }
    }

    suspend fun setEnabledPackages(packages: Set<String>) {
        context.keychainDataStore.edit { it[Keys.ENABLED_PACKAGES] = packages }
    }

    suspend fun incrementPetCount(): Int {
        val today = BleProtocol.todayIsoDate()
        var newCount = 1
        context.keychainDataStore.edit { prefs ->
            val storedDate = prefs[Keys.PET_COUNT_DATE] ?: today
            val current = if (storedDate == today) prefs[Keys.PET_COUNT_TODAY] ?: 0 else 0
            newCount = (current + 1).coerceAtMost(100000)
            prefs[Keys.PET_COUNT_TODAY] = newCount
            prefs[Keys.PET_COUNT_DATE] = today
        }
        return newCount
    }

    suspend fun setFocusSessions(sessions: Int) {
        context.keychainDataStore.edit { it[Keys.FOCUS_SESSIONS] = sessions.coerceIn(0, 100000) }
    }

    suspend fun saveLastSeenLocation(
        lat: Double,
        lon: Double,
        accuracyMeters: Float? = null,
        timestampMillis: Long = System.currentTimeMillis()
    ) {
        context.keychainDataStore.edit {
            it[Keys.LAST_SEEN_LAT] = lat
            it[Keys.LAST_SEEN_LON] = lon
            it[Keys.LAST_SEEN_MILLIS] = timestampMillis
            if (accuracyMeters != null && accuracyMeters.isFinite() && accuracyMeters >= 0f) {
                it[Keys.LAST_SEEN_ACCURACY] = accuracyMeters
            } else {
                it.remove(Keys.LAST_SEEN_ACCURACY)
            }
        }
    }

    suspend fun saveLastConnectedNow() {
        context.keychainDataStore.edit { it[Keys.LAST_CONNECTED_MILLIS] = System.currentTimeMillis() }
    }

    suspend fun saveReminders(reminders: List<ReminderItem>) {
        context.keychainDataStore.edit { it[Keys.REMINDERS_JSON] = encodeReminders(reminders) }
    }

    suspend fun setSilentModeState(
        enabled: Boolean,
        untilMillis: Long,
        previousRingerMode: Int? = null
    ) {
        context.keychainDataStore.edit { prefs ->
            prefs[Keys.SILENT_MODE_ENABLED] = enabled
            prefs[Keys.SILENT_UNTIL_MILLIS] = if (enabled) untilMillis.coerceAtLeast(0L) else 0L
            if (previousRingerMode != null) {
                prefs[Keys.PREVIOUS_RINGER_MODE] = previousRingerMode
            }
        }
    }

    suspend fun setLowBatteryAlertEnabled(enabled: Boolean) {
        context.keychainDataStore.edit { it[Keys.LOW_BATTERY_ALERT_ENABLED] = enabled }
    }

    suspend fun setDisconnectAlertEnabled(enabled: Boolean) {
        context.keychainDataStore.edit { it[Keys.DISCONNECT_ALERT_ENABLED] = enabled }
    }

    suspend fun saveNfcDraft(draft: NfcTagDraft) {
        context.keychainDataStore.edit { it[Keys.LAST_NFC_DRAFT_JSON] = encodeNfcDraft(draft) }
    }

    suspend fun mergeFromCloud(
        emergencyPhone: String,
        weatherCity: String,
        quietHoursEnabled: Boolean,
        quietStartMinutes: Int,
        quietEndMinutes: Int,
        enabledPackages: Set<String>,
        petCountToday: Int,
        petCountDate: String,
        focusSessions: Int
    ) {
        val today = BleProtocol.todayIsoDate()
        context.keychainDataStore.edit { prefs ->
            if (emergencyPhone.isNotBlank()) prefs[Keys.EMERGENCY_PHONE] = emergencyPhone
            if (weatherCity.isNotBlank()) prefs[Keys.WEATHER_CITY] = weatherCity
            prefs[Keys.QUIET_HOURS_ENABLED] = quietHoursEnabled
            prefs[Keys.QUIET_START_MINUTES] = quietStartMinutes.coerceIn(0, 1439)
            prefs[Keys.QUIET_END_MINUTES] = quietEndMinutes.coerceIn(0, 1439)
            prefs[Keys.ENABLED_PACKAGES] = enabledPackages
            if (petCountDate == today) {
                val localCount = if (prefs[Keys.PET_COUNT_DATE] == today) prefs[Keys.PET_COUNT_TODAY] ?: 0 else 0
                prefs[Keys.PET_COUNT_TODAY] = maxOf(localCount, petCountToday)
                prefs[Keys.PET_COUNT_DATE] = today
            }
            prefs[Keys.FOCUS_SESSIONS] = maxOf(prefs[Keys.FOCUS_SESSIONS] ?: 0, focusSessions)
        }
    }

    fun isInQuietHours(settings: KeychainSettings): Boolean {
        if (!settings.quietHoursEnabled) return false
        val cal = Calendar.getInstance()
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val start = settings.quietStartMinutes
        val end = settings.quietEndMinutes
        return if (start <= end) {
            nowMin in start until end
        } else {
            nowMin >= start || nowMin < end
        }
    }

    fun isSilentActive(settings: KeychainSettings, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!settings.silentModeEnabled) return false
        if (settings.silentUntilMillis > 0L && nowMillis >= settings.silentUntilMillis) return false
        return true
    }

    fun isKeychainMuted(settings: KeychainSettings): Boolean {
        return isSilentActive(settings) || isInQuietHours(settings)
    }

    private fun encodeNfcDraft(draft: NfcTagDraft): String {
        return JSONObject().apply {
            put("type", draft.type.name)
            put("primary", draft.primaryValue)
            put("secondary", draft.secondaryValue)
            put("tertiary", draft.tertiaryValue)
            put("lastWrittenMillis", draft.lastWrittenMillis)
        }.toString()
    }

    private fun decodeNfcDraft(raw: String?): NfcTagDraft {
        if (raw.isNullOrBlank()) return NfcTagDraft()
        return try {
            val obj = JSONObject(raw)
            val typeName = obj.optString("type", NfcTagType.LINK.name)
            val type = NfcTagType.entries.firstOrNull { it.name == typeName } ?: NfcTagType.LINK
            NfcTagDraft(
                type = type,
                primaryValue = obj.optString("primary", ""),
                secondaryValue = obj.optString("secondary", ""),
                tertiaryValue = obj.optString("tertiary", ""),
                lastWrittenMillis = obj.optLong("lastWrittenMillis", 0L)
            )
        } catch (_: Exception) {
            NfcTagDraft()
        }
    }

    private fun encodeReminders(items: List<ReminderItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("text", item.text)
                    put("triggerAtMillis", item.triggerAtMillis)
                    put("fired", item.fired)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeReminders(raw: String?): List<ReminderItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val text = obj.optString("text")
                    val trigger = obj.optLong("triggerAtMillis", 0L)
                    val fired = obj.optBoolean("fired", false)
                    if (id.isNotBlank() && text.isNotBlank() && trigger > 0L) {
                        add(ReminderItem(id = id, text = text, triggerAtMillis = trigger, fired = fired))
                    }
                }
            }.sortedBy { it.triggerAtMillis }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
