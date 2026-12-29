package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ble.KeychainBleManager
import com.example.ble.KeychainHapticEvent
import com.example.core.AppConstants
import com.example.core.BleLogEntry
import com.example.core.BleProtocol
import com.example.core.ConnectionStatus
import com.example.core.KeychainMode
import com.example.core.KeychainSettings
import com.example.core.NfcTagDraft
import com.example.core.NowPlayingState
import com.example.core.OledExpression
import com.example.core.PermissionSnapshot
import com.example.core.ReminderItem
import com.example.core.ScannedBleDevice
import com.example.core.TelemetryState
import com.example.core.WeatherState
import com.example.data.FirestoreProfileRepository
import com.example.data.LocalSettingsStore
import com.example.service.KeychainForegroundService
import com.example.core.SafeFirebase
import com.example.service.ReminderScheduler
import com.example.service.SilentModeController
import com.example.util.PermissionHelper
import com.example.widget.MeekiWidgetProvider
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class KeychainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    val settingsStore = LocalSettingsStore(appContext)
    val bleManager = KeychainBleManager.getInstance(appContext)
    private val profileRepo: FirestoreProfileRepository? by lazy {
        try {
            if (SafeFirebase.tryInitialize(appContext)) FirestoreProfileRepository(appContext) else null
        } catch (_: Throwable) {
            null
        }
    }

    val settings: StateFlow<KeychainSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), KeychainSettings())

    val telemetry: StateFlow<TelemetryState> = bleManager.telemetry
    val weather: StateFlow<WeatherState> = bleManager.weather
    val nowPlaying: StateFlow<NowPlayingState> = bleManager.nowPlaying
    val scannedDevices: StateFlow<List<ScannedBleDevice>> = bleManager.scannedDevices
    val isScanning: StateFlow<Boolean> = bleManager.isScanning
    val bleLogs: StateFlow<List<BleLogEntry>> = bleManager.logs
    val hapticEvents: SharedFlow<KeychainHapticEvent> = bleManager.hapticEvents

    private val _permissions = MutableStateFlow(PermissionHelper.snapshot(appContext))
    val permissions: StateFlow<PermissionSnapshot> = _permissions.asStateFlow()

    private val _snackbar = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbar: SharedFlow<String> = _snackbar.asSharedFlow()

    private val _dndPromptEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val dndPromptEvents: SharedFlow<String> = _dndPromptEvents.asSharedFlow()

    private val _isBluetoothHardwareAvailable = MutableStateFlow(PermissionHelper.isBluetoothHardwareAvailable(appContext))
    val isBluetoothHardwareAvailable: StateFlow<Boolean> = _isBluetoothHardwareAvailable.asStateFlow()

    private val _isBluetoothEnabled = MutableStateFlow(PermissionHelper.isBluetoothEnabled(appContext))
    val isBluetoothEnabled: StateFlow<Boolean> = _isBluetoothEnabled.asStateFlow()

    init {
        refreshPermissions()
        refreshBluetoothState()
        viewModelScope.launch {
            bleManager.userErrors.collect { err ->
                _snackbar.tryEmit(err)
            }
        }
        viewModelScope.launch {
            val saved = settingsStore.current()
            if (saved.demoModeEnabled) {
                bleManager.enableDemoMode()
            } else if (saved.autoReconnect && saved.savedDeviceAddress.isNotBlank() &&
                PermissionHelper.hasBluetoothPermissions(appContext)
            ) {
                KeychainForegroundService.startIfPermitted(appContext)
                bleManager.tryAutoReconnect()
            }
        }
        viewModelScope.launch {
            bleManager.telemetry.collect { state ->
                if (state.connectionStatus == ConnectionStatus.CONNECTED) {
                    KeychainForegroundService.startIfPermitted(appContext)
                }
                MeekiWidgetProvider.refreshAll(appContext)
            }
        }
    }

    fun refreshPermissions() {
        _permissions.value = PermissionHelper.snapshot(appContext)
        refreshBluetoothState()
        viewModelScope.launch {
            SilentModeController.ensureExpirySynced(appContext)
        }
    }

    fun refreshBluetoothState() {
        _isBluetoothHardwareAvailable.value = PermissionHelper.isBluetoothHardwareAvailable(appContext)
        _isBluetoothEnabled.value = PermissionHelper.isBluetoothEnabled(appContext)
    }

    fun syncCloudProfileIfSignedIn(uid: String? = SafeFirebase.authOrNull(appContext)?.currentUser?.uid) {
        if (uid.isNullOrBlank()) return
        val repo = profileRepo ?: return
        viewModelScope.launch {
            repo.observeProfile(uid).collect { remote ->
                if (remote != null) {
                    settingsStore.mergeFromCloud(
                        emergencyPhone = remote.emergencyPhone,
                        weatherCity = remote.weatherCity,
                        quietHoursEnabled = remote.quietHoursEnabled,
                        quietStartMinutes = remote.quietStartMinutes,
                        quietEndMinutes = remote.quietEndMinutes,
                        enabledPackages = remote.enabledPackages.toSet().ifEmpty { AppConstants.DEFAULT_ENABLED_PACKAGES },
                        petCountToday = remote.petCountToday,
                        petCountDate = remote.petCountDate,
                        focusSessions = remote.focusSessions
                    )
                } else {
                    repo.upsertProfile(settingsStore.current())
                }
            }
        }
    }

    private fun pushCloudBackup() {
        if (SafeFirebase.authOrNull(appContext)?.currentUser == null) return
        val repo = profileRepo ?: return
        viewModelScope.launch {
            repo.upsertProfile(settingsStore.current())
        }
    }

    fun emitMessage(text: String) {
        _snackbar.tryEmit(text)
    }

    fun continueAsGuest() {
        viewModelScope.launch {
            settingsStore.setGuestMode(true)
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            settingsStore.setOnboardingComplete(true)
        }
    }

    fun startBleScan(showAll: Boolean) {
        refreshPermissions()
        bleManager.startScan(includeAllDevices = showAll)
    }

    fun stopBleScan() {
        bleManager.stopScan()
    }

    fun connectDevice(device: ScannedBleDevice) {
        bleManager.connect(device.address, device.name)
        KeychainForegroundService.startIfPermitted(appContext)
    }

    fun enableDemoMode() {
        bleManager.enableDemoMode()
        emitMessage("Demo mode enabled — simulating ${AppConstants.APP_NAME}")
    }

    fun disableDemoMode() {
        bleManager.disableDemoMode()
        emitMessage("Demo mode turned off")
    }

    fun forgetDevice() {
        bleManager.disconnect()
        bleManager.disableDemoMode()
        viewModelScope.launch {
            settingsStore.forgetDevice()
            emitMessage("Forgot saved ${AppConstants.APP_NAME}")
        }
    }

    fun sendExpression(expression: OledExpression) {
        bleManager.sendCommand(BleProtocol.expressionCommand(expression))
    }

    fun sendIdleAutoRotate() {
        bleManager.sendCommand(BleProtocol.idleCommand())
        emitMessage("Auto-rotate enabled on ${AppConstants.APP_NAME}")
    }

    fun sendMode(mode: KeychainMode) {
        bleManager.sendCommand(BleProtocol.modeCommand(mode))
    }

    fun triggerFindKeys() {
        if (telemetry.value.findActive) {
            bleManager.clearFindAlert()
            emitMessage("Find alert stopped")
        } else {
            bleManager.sendCommand(BleProtocol.findCommand())
            emitMessage("Buzzing ${AppConstants.APP_NAME}... (always rings)")
        }
        MeekiWidgetProvider.refreshAll(appContext)
    }

    fun toggleSilentMode() {
        viewModelScope.launch {
            val res = SilentModeController.toggle(appContext)
            if (res.silentNow) {
                if (res.dndAccessMissing) {
                    _dndPromptEvents.tryEmit("${AppConstants.APP_NAME} muted. Allow DND Access to mute phone ringer too.")
                } else {
                    emitMessage("Silent Mode on — phone & ${AppConstants.APP_NAME} muted (Find Me still rings)")
                }
            } else {
                emitMessage("Normal Mode restored")
            }
        }
    }

    fun enableSilentFor(durationMs: Long, label: String) {
        viewModelScope.launch {
            val res = SilentModeController.enableFor(appContext, durationMs)
            if (res.dndAccessMissing) {
                _dndPromptEvents.tryEmit("${AppConstants.APP_NAME} muted ($label). Allow DND Access for phone ringer.")
            } else {
                val msg = if (durationMs > 0L) {
                    "Silent Mode for $label — Find Me still rings"
                } else {
                    "Silent Mode on until turned off — Find Me still rings"
                }
                emitMessage(msg)
            }
        }
    }

    fun syncNow() {
        bleManager.performInitialSync()
        emitMessage("Synced clock, weather, and music")
    }

    fun toggleDemoAwake(awake: Boolean) {
        bleManager.sendCommand(BleProtocol.demoAwakeCommand(awake))
    }

    fun sleepDevice() {
        bleManager.sendCommand(BleProtocol.sleepCommand())
        emitMessage("Sleep command sent")
    }

    fun sendRawCommand(raw: String) {
        val clean = BleProtocol.enforcePacketLimit(raw)
        if (clean.isBlank()) return
        bleManager.sendCommand(clean)
    }

    fun fetchWeatherByCity(city: String) {
        viewModelScope.launch {
            val res = bleManager.fetchAndPushWeather(city)
            res.fold(
                onSuccess = {
                    emitMessage("Weather updated: ${it.city} ${it.tempC}C ${it.condition}")
                    pushCloudBackup()
                },
                onFailure = { emitMessage(it.message ?: "Weather fetch failed") }
            )
        }
    }

    fun fetchWeatherByGps() {
        viewModelScope.launch {
            val res = bleManager.fetchWeatherByGps()
            res.fold(
                onSuccess = { emitMessage("GPS weather synced: ${it.tempC}C ${it.condition}") },
                onFailure = { emitMessage(it.message ?: "GPS weather unavailable") }
            )
        }
    }

    fun pushManualWeather(city: String, tempC: Int, condition: String) {
        bleManager.pushManualWeather(city, tempC, condition)
        viewModelScope.launch { settingsStore.setWeatherCity(city) }
        pushCloudBackup()
        emitMessage("Pushed manual weather to OLED")
    }

    fun pushCurrentTime() {
        bleManager.sendCommand(BleProtocol.timeCommand())
        emitMessage("Clock synced")
    }

    fun pushMusicNow(playing: Boolean, title: String, artist: String) {
        bleManager.updateNowPlayingFromMedia(playing, title, artist, "manual")
        bleManager.sendCommand(BleProtocol.musicCommand(playing, title, artist))
        emitMessage("Track pushed to OLED")
    }

    fun sendCustomMessage(sender: String, body: String) {
        if (body.isBlank()) return
        bleManager.sendCommand(BleProtocol.messageCommand(sender, body))
        emitMessage("Message sent to OLED")
    }

    fun simulateTestCall(name: String, number: String) {
        bleManager.sendCommand(BleProtocol.callCommand(name, number))
        emitMessage("Test incoming call sent")
    }

    fun endTestCall() {
        bleManager.sendCommand(BleProtocol.callEndCommand())
        emitMessage("Call ended on OLED")
    }

    fun sendInstantReminder(text: String) {
        if (text.isBlank()) return
        bleManager.sendCommand(BleProtocol.remindCommand(text))
        emitMessage("Reminder sent to OLED")
    }

    fun scheduleReminder(text: String, triggerAtMillis: Long) {
        if (text.isBlank()) return
        val item = ReminderItem(
            id = UUID.randomUUID().toString(),
            text = BleProtocol.sanitizeAscii(text).take(100),
            triggerAtMillis = triggerAtMillis
        )
        ReminderScheduler.schedule(appContext, item)
        viewModelScope.launch {
            val updated = (settingsStore.current().reminders + item).sortedBy { it.triggerAtMillis }
            settingsStore.saveReminders(updated)
            emitMessage("Reminder scheduled")
        }
    }

    fun deleteReminder(item: ReminderItem) {
        ReminderScheduler.cancel(appContext, item.id)
        viewModelScope.launch {
            val updated = settingsStore.current().reminders.filterNot { it.id == item.id }
            settingsStore.saveReminders(updated)
        }
    }

    fun saveEmergencyPhone(phone: String) {
        val clean = BleProtocol.sanitizeAscii(phone).replace(" ", "")
        viewModelScope.launch {
            settingsStore.setEmergencyPhone(clean)
            if (clean.isNotBlank()) {
                bleManager.sendCommand(BleProtocol.phoneCommand(clean))
            }
            pushCloudBackup()
            emitMessage("Owner phone saved & pushed")
        }
    }

    fun togglePackageEnabled(packageName: String, enabled: Boolean) {
        viewModelScope.launch {
            val current = settingsStore.current().enabledPackages.toMutableSet()
            if (enabled) current.add(packageName) else current.remove(packageName)
            settingsStore.setEnabledPackages(current)
            pushCloudBackup()
        }
    }

    fun updateQuietHours(enabled: Boolean, startMinutes: Int, endMinutes: Int) {
        viewModelScope.launch {
            settingsStore.setQuietHours(enabled, startMinutes, endMinutes)
            pushCloudBackup()
        }
    }

    fun setAutoReconnect(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setAutoReconnect(enabled) }
    }

    fun setAutoSyncWeather(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setAutoSyncWeather(enabled) }
    }

    fun setAutoSyncMusic(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setAutoSyncMusic(enabled) }
    }

    fun setMediaKeyFallback(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setMediaKeyFallback(enabled) }
    }

    fun setDarkTheme(dark: Boolean) {
        viewModelScope.launch { settingsStore.setDarkTheme(dark) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setHapticsEnabled(enabled) }
    }

    fun setLowBatteryAlertEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setLowBatteryAlertEnabled(enabled) }
    }

    fun setDisconnectAlertEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setDisconnectAlertEnabled(enabled) }
    }

    fun saveNfcDraft(draft: NfcTagDraft) {
        viewModelScope.launch { settingsStore.saveNfcDraft(draft) }
    }

    fun openLastSeenInMaps() {
        val lat = settings.value.lastSeenLat ?: return
        val lon = settings.value.lastSeenLon ?: return
        val uri = Uri.parse("geo:$lat,$lon?q=$lat,$lon(${AppConstants.APP_NAME})")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            appContext.startActivity(intent)
        } catch (_: Exception) {
            emitMessage("No maps app found")
        }
    }

    fun simulatePetTap() {
        bleManager.simulatePetInteraction()
        emitMessage("Petted ${AppConstants.APP_NAME}!")
    }

    fun resetGuestSession() {
        viewModelScope.launch {
            settingsStore.setGuestMode(false)
        }
    }
}
