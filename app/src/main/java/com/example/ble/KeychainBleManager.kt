package com.example.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.ParcelUuid
import android.os.SystemClock
import android.view.KeyEvent
import com.example.core.AppConstants
import com.example.core.BleLogEntry
import com.example.core.BleLogLevel
import com.example.core.BleProtocol
import com.example.core.ConnectionStatus
import com.example.core.KeychainMode
import com.example.core.NowPlayingState
import com.example.core.OledExpression
import com.example.core.ScannedBleDevice
import com.example.core.TelemetryState
import com.example.core.WeatherState
import com.example.data.LocalSettingsStore
import com.example.data.WeatherRepository
import com.example.util.PermissionHelper
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicLong

sealed interface KeychainHapticEvent {
    data object Petted : KeychainHapticEvent
    data object Connected : KeychainHapticEvent
    data object Alert : KeychainHapticEvent
}

/**
 * Process-wide BLE singleton owning BluetoothGatt, sequential Write-With-Response Channel queue,
 * MTU 185 negotiation, CCCD confirmation, GATT 133 bounded retry, and Demo Simulator mode.
 */
class KeychainBleManager private constructor(
    private val appContext: Context,
    private val settingsStore: LocalSettingsStore,
    private val weatherRepository: WeatherRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val bluetoothManager: BluetoothManager? =
        appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    private val _telemetry = MutableStateFlow(TelemetryState())
    val telemetry: StateFlow<TelemetryState> = _telemetry.asStateFlow()

    private val _weather = MutableStateFlow(WeatherState())
    val weather: StateFlow<WeatherState> = _weather.asStateFlow()

    private val _nowPlaying = MutableStateFlow(NowPlayingState())
    val nowPlaying: StateFlow<NowPlayingState> = _nowPlaying.asStateFlow()

    private val _scannedDevices = MutableStateFlow<List<ScannedBleDevice>>(emptyList())
    val scannedDevices: StateFlow<List<ScannedBleDevice>> = _scannedDevices.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _logs = MutableStateFlow<List<BleLogEntry>>(emptyList())
    val logs: StateFlow<List<BleLogEntry>> = _logs.asStateFlow()

    private val _hapticEvents = MutableSharedFlow<KeychainHapticEvent>(extraBufferCapacity = 8)
    val hapticEvents: SharedFlow<KeychainHapticEvent> = _hapticEvents.asSharedFlow()

    private val logIdGen = AtomicLong(1L)
    private val writeChannel = Channel<String>(capacity = Channel.UNLIMITED)

    private var gatt: BluetoothGatt? = null
    private var rxCharacteristic: BluetoothGattCharacteristic? = null
    private var txCharacteristic: BluetoothGattCharacteristic? = null
    private var activeWriteDeferred: CompletableDeferred<Boolean>? = null
    private var readyToWrite = false
    private var userRequestedDisconnect = false
    private var retryAttempt = 0
    private var reconnectJob: Job? = null
    private var scanStopJob: Job? = null
    private var demoPulseJob: Job? = null
    private var activeScanCallback: ScanCallback? = null
    private var showAllDevices = false
    private var lastTargetAddress: String? = null
    private var lastTargetName: String? = null

    init {
        scope.launch {
            for (cmd in writeChannel) {
                executeSerializedWrite(cmd)
            }
        }
        scope.launch {
            val saved = settingsStore.current()
            _weather.update { it.copy(city = saved.weatherCity) }
            _telemetry.update { it.copy(focusSessions = saved.focusSessions) }
        }
    }

    fun appendLog(level: BleLogLevel, message: String) {
        val entry = BleLogEntry(
            id = logIdGen.getAndIncrement(),
            timestamp = BleProtocol.formatClockLog(),
            level = level,
            message = message
        )
        _logs.update { current -> (current + entry).takeLast(140) }
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }

    fun enableDemoMode() {
        stopScan()
        disconnectInternal(userInitiated = true, keepDemo = true)
        scope.launch { settingsStore.setDemoMode(true) }
        _telemetry.update {
            it.copy(
                connectionStatus = ConnectionStatus.DEMO,
                connectedDeviceName = "${AppConstants.APP_NAME} (Demo)",
                connectedDeviceAddress = "DE:MO:C3:00:00:01",
                rssi = -48,
                batteryPercent = 87,
                chipTempC = 36,
                focusSessions = maxOf(it.focusSessions, 3),
                timeSynced = true,
                weatherSynced = true,
                musicSynced = true,
                hidConnected = true,
                demoAwake = false,
                activeMode = KeychainMode.CLOCK,
                activeExpression = OledExpression.HAPPY,
                isIdleAutoRotate = true,
                findActive = false,
                lastStatMillis = System.currentTimeMillis(),
                lastSyncMillis = System.currentTimeMillis()
            )
        }
        appendLog(BleLogLevel.SYS, "Demo mode active — simulating ESP32-C3 keychain")
        appendLog(BleLogLevel.RX, "HELLO")
        appendLog(BleLogLevel.RX, "STAT:BAT=87,TMP=36C,SESS=3,TIME=1,WX=1,MUS=1,HID=1,DEMO=0")
        _hapticEvents.tryEmit(KeychainHapticEvent.Connected)
        startDemoHeartbeat()
    }

    fun disableDemoMode() {
        demoPulseJob?.cancel()
        demoPulseJob = null
        scope.launch { settingsStore.setDemoMode(false) }
        if (_telemetry.value.connectionStatus == ConnectionStatus.DEMO) {
            _telemetry.update {
                TelemetryState(
                    connectionStatus = ConnectionStatus.DISCONNECTED,
                    focusSessions = it.focusSessions,
                    activeExpression = it.activeExpression
                )
            }
            appendLog(BleLogLevel.SYS, "Demo mode disabled")
        }
    }

    private fun startDemoHeartbeat() {
        demoPulseJob?.cancel()
        demoPulseJob = scope.launch {
            while (_telemetry.value.connectionStatus == ConnectionStatus.DEMO) {
                delay(45_000L)
                if (_telemetry.value.connectionStatus != ConnectionStatus.DEMO) break
                val nextTemp = (34..39).random()
                val currentBat = (_telemetry.value.batteryPercent ?: 87).coerceAtLeast(15)
                val demoStat = "STAT:BAT=$currentBat,TMP=${nextTemp}C,SESS=${_telemetry.value.focusSessions},TIME=1,WX=1,MUS=${if (_nowPlaying.value.playing) 1 else 0},HID=1,DEMO=${if (_telemetry.value.demoAwake) 1 else 0}"
                handleIncomingLine(demoStat)
            }
        }
    }

    fun simulateIncomingNotification(sender: String, text: String) {
        val cmd = BleProtocol.messageCommand(sender, text)
        sendCommand(cmd)
        appendLog(BleLogLevel.SYS, "Simulated notification pushed to OLED")
    }

    fun simulatePetInteraction() {
        handleIncomingLine("EVT:PETTED")
    }

    @SuppressLint("MissingPermission")
    fun startScan(includeAllDevices: Boolean = showAllDevices) {
        showAllDevices = includeAllDevices
        if (!PermissionHelper.hasBluetoothScanPermission(appContext)) {
            appendLog(BleLogLevel.ERR, "Bluetooth scan permission missing")
            return
        }
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled) {
            appendLog(BleLogLevel.ERR, "Bluetooth adapter unavailable or disabled")
            return
        }
        val scanner = adapter.bluetoothLeScanner
        if (scanner == null) {
            appendLog(BleLogLevel.ERR, "BLE scanner unavailable")
            return
        }

        stopScan()
        _scannedDevices.value = emptyList()
        _isScanning.value = true
        if (_telemetry.value.connectionStatus == ConnectionStatus.DISCONNECTED) {
            _telemetry.update { it.copy(connectionStatus = ConnectionStatus.SCANNING) }
        }

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                handleScanResult(result)
            }

            override fun onBatchScanResults(results: MutableList<ScanResult>) {
                results.forEach { handleScanResult(it) }
            }

            override fun onScanFailed(errorCode: Int) {
                _isScanning.value = false
                appendLog(BleLogLevel.ERR, "BLE scan failed (code=$errorCode)")
                if (_telemetry.value.connectionStatus == ConnectionStatus.SCANNING) {
                    _telemetry.update { it.copy(connectionStatus = ConnectionStatus.DISCONNECTED) }
                }
            }
        }
        activeScanCallback = callback

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        try {
            if (includeAllDevices) {
                scanner.startScan(null, settings, callback)
                appendLog(BleLogLevel.SYS, "Scanning all nearby BLE devices...")
            } else {
                val serviceFilter = ScanFilter.Builder()
                    .setServiceUuid(ParcelUuid(AppConstants.SERVICE_UUID))
                    .build()
                scanner.startScan(listOf(serviceFilter), settings, callback)
                appendLog(BleLogLevel.SYS, "Scanning for ${AppConstants.APP_NAME} service UUID...")
            }
        } catch (se: SecurityException) {
            _isScanning.value = false
            appendLog(BleLogLevel.ERR, "Scan blocked by permission: ${se.message}")
            return
        }

        scanStopJob?.cancel()
        scanStopJob = scope.launch {
            delay(15_000L)
            stopScan()
        }
    }

    @SuppressLint("MissingPermission")
    private fun handleScanResult(result: ScanResult) {
        val device = result.device ?: return
        val address = device.address ?: return
        val name = try {
            if (PermissionHelper.hasBluetoothConnectPermission(appContext)) {
                result.scanRecord?.deviceName ?: device.name ?: "Unknown BLE"
            } else {
                result.scanRecord?.deviceName ?: "BLE Device"
            }
        } catch (_: SecurityException) {
            "BLE Device"
        }
        val uuids = result.scanRecord?.serviceUuids.orEmpty()
        val matchesService = uuids.any { it.uuid == AppConstants.SERVICE_UUID }
        val matchesName = name.contains(AppConstants.APP_NAME, ignoreCase = true) ||
            name.contains(AppConstants.LEGACY_DEVICE_NAME, ignoreCase = true)

        if (!showAllDevices && !matchesService && !matchesName) return

        val entry = ScannedBleDevice(
            name = name,
            address = address,
            rssi = result.rssi,
            matchesKeychainService = matchesService || matchesName
        )
        _scannedDevices.update { current ->
            (current.filterNot { it.address == address } + entry)
                .sortedWith(
                    compareByDescending<ScannedBleDevice> { it.matchesKeychainService }
                        .thenByDescending { it.rssi }
                )
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        scanStopJob?.cancel()
        scanStopJob = null
        val cb = activeScanCallback ?: return
        activeScanCallback = null
        _isScanning.value = false
        try {
            if (PermissionHelper.hasBluetoothScanPermission(appContext)) {
                bluetoothAdapter?.bluetoothLeScanner?.stopScan(cb)
            }
        } catch (_: Exception) {
            // Safe ignore during shutdown
        }
        if (_telemetry.value.connectionStatus == ConnectionStatus.SCANNING) {
            _telemetry.update { it.copy(connectionStatus = ConnectionStatus.DISCONNECTED) }
        }
    }

    @SuppressLint("MissingPermission")
    fun connect(address: String, displayName: String? = null) {
        if (address.isBlank()) return
        if (!PermissionHelper.hasBluetoothConnectPermission(appContext)) {
            appendLog(BleLogLevel.ERR, "BLUETOOTH_CONNECT permission required")
            return
        }
        val adapter = bluetoothAdapter ?: run {
            appendLog(BleLogLevel.ERR, "Bluetooth hardware unavailable")
            return
        }
        demoPulseJob?.cancel()
        stopScan()
        userRequestedDisconnect = false
        lastTargetAddress = address
        lastTargetName = displayName ?: lastTargetName ?: AppConstants.APP_NAME
        retryAttempt = 0
        reconnectJob?.cancel()
        scope.launch { settingsStore.setDemoMode(false) }

        val device = try {
            adapter.getRemoteDevice(address)
        } catch (e: IllegalArgumentException) {
            appendLog(BleLogLevel.ERR, "Invalid MAC address: $address")
            return
        }

        openGatt(device)
    }

    fun tryAutoReconnect() {
        scope.launch {
            val settings = settingsStore.current()
            if (settings.demoModeEnabled) {
                if (_telemetry.value.connectionStatus != ConnectionStatus.DEMO) {
                    enableDemoMode()
                }
                return@launch
            }
            if (!settings.autoReconnect || settings.savedDeviceAddress.isBlank()) return@launch
            if (!PermissionHelper.hasBluetoothConnectPermission(appContext)) return@launch
            if (_telemetry.value.connectionStatus == ConnectionStatus.CONNECTED ||
                _telemetry.value.connectionStatus == ConnectionStatus.CONNECTING
            ) return@launch
            connect(settings.savedDeviceAddress, settings.savedDeviceName.ifBlank { AppConstants.APP_NAME })
        }
    }

    @SuppressLint("MissingPermission")
    private fun openGatt(device: BluetoothDevice) {
        closeGattCleanly()
        readyToWrite = false
        _telemetry.update {
            it.copy(
                connectionStatus = if (retryAttempt == 0) ConnectionStatus.CONNECTING else ConnectionStatus.RECONNECTING,
                connectedDeviceName = lastTargetName ?: AppConstants.APP_NAME,
                connectedDeviceAddress = device.address
            )
        }
        appendLog(BleLogLevel.SYS, "Connecting to ${device.address} (attempt ${retryAttempt + 1})")
        try {
            gatt = device.connectGatt(
                appContext,
                false,
                gattCallback,
                BluetoothDevice.TRANSPORT_LE
            )
        } catch (se: SecurityException) {
            appendLog(BleLogLevel.ERR, "connectGatt blocked: ${se.message}")
            _telemetry.update { it.copy(connectionStatus = ConnectionStatus.DISCONNECTED) }
        }
    }

    fun disconnect() {
        disconnectInternal(userInitiated = true, keepDemo = false)
    }

    private fun disconnectInternal(userInitiated: Boolean, keepDemo: Boolean) {
        userRequestedDisconnect = userInitiated
        reconnectJob?.cancel()
        reconnectJob = null
        readyToWrite = false
        activeWriteDeferred?.complete(false)
        activeWriteDeferred = null
        closeGattCleanly()
        if (!keepDemo) {
            demoPulseJob?.cancel()
            _telemetry.update {
                it.copy(
                    connectionStatus = ConnectionStatus.DISCONNECTED,
                    findActive = false,
                    callBannerText = null
                )
            }
        }
        if (userInitiated && !keepDemo) {
            appendLog(BleLogLevel.SYS, "Disconnected by user")
        }
    }

    @SuppressLint("MissingPermission")
    private fun closeGattCleanly() {
        val currentGatt = gatt ?: return
        gatt = null
        rxCharacteristic = null
        txCharacteristic = null
        try {
            currentGatt.disconnect()
        } catch (_: Exception) {
        }
        try {
            currentGatt.close()
        } catch (_: Exception) {
        }
    }

    private fun scheduleReconnect(reason: String) {
        if (userRequestedDisconnect) return
        val address = lastTargetAddress ?: return
        if (retryAttempt >= 5) {
            appendLog(BleLogLevel.ERR, "Auto-reconnect paused after $retryAttempt attempts ($reason)")
            _telemetry.update { it.copy(connectionStatus = ConnectionStatus.DISCONNECTED) }
            return
        }
        val backoffMs = (1500L shl retryAttempt).coerceAtMost(20_000L)
        retryAttempt += 1
        _telemetry.update { it.copy(connectionStatus = ConnectionStatus.RECONNECTING) }
        appendLog(BleLogLevel.SYS, "$reason — retrying in ${backoffMs / 1000}s")
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            delay(backoffMs)
            if (userRequestedDisconnect) return@launch
            if (!PermissionHelper.hasBluetoothConnectPermission(appContext)) return@launch
            val device = try {
                bluetoothAdapter?.getRemoteDevice(address)
            } catch (_: Exception) {
                null
            } ?: return@launch
            openGatt(device)
        }
    }

    private fun saveLastSeenOnDisconnect() {
        val coords = PermissionHelper.getBestLastKnownLocation(appContext)
        scope.launch {
            if (coords != null) {
                settingsStore.saveLastSeenLocation(coords.first, coords.second)
                appendLog(BleLogLevel.SYS, "Saved last-seen coordinates on disconnect")
            }
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                retryAttempt = 0
                appendLog(BleLogLevel.SYS, "GATT connected — discovering services...")
                scope.launch {
                    settingsStore.saveDevice(
                        address = gatt.device.address,
                        name = lastTargetName ?: AppConstants.APP_NAME
                    )
                }
                try {
                    gatt.discoverServices()
                } catch (se: SecurityException) {
                    appendLog(BleLogLevel.ERR, "discoverServices blocked: ${se.message}")
                }
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED || status != BluetoothGatt.GATT_SUCCESS) {
                readyToWrite = false
                activeWriteDeferred?.complete(false)
                activeWriteDeferred = null
                closeGattCleanly()
                if (!userRequestedDisconnect) {
                    saveLastSeenOnDisconnect()
                    val reason = if (status == 133) "GATT error 133" else "Disconnected (status=$status)"
                    scheduleReconnect(reason)
                } else {
                    _telemetry.update { it.copy(connectionStatus = ConnectionStatus.DISCONNECTED) }
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                appendLog(BleLogLevel.ERR, "Service discovery failed (status=$status)")
                scheduleReconnect("Service discovery failed")
                return
            }
            val service = gatt.getService(AppConstants.SERVICE_UUID)
            if (service == null) {
                appendLog(BleLogLevel.ERR, "Keychain GATT service UUID not found on device")
                disconnectInternal(userInitiated = true, keepDemo = false)
                return
            }
            rxCharacteristic = service.getCharacteristic(AppConstants.RX_CHAR_UUID)
            txCharacteristic = service.getCharacteristic(AppConstants.TX_CHAR_UUID)
            if (rxCharacteristic == null || txCharacteristic == null) {
                appendLog(BleLogLevel.ERR, "RX/TX characteristics missing")
                disconnectInternal(userInitiated = true, keepDemo = false)
                return
            }
            appendLog(BleLogLevel.SYS, "Requesting MTU ${AppConstants.BLE_MTU_TARGET}...")
            try {
                if (!gatt.requestMtu(AppConstants.BLE_MTU_TARGET)) {
                    enableTxNotifications(gatt)
                }
            } catch (se: SecurityException) {
                appendLog(BleLogLevel.ERR, "requestMtu blocked: ${se.message}")
            }
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            appendLog(BleLogLevel.SYS, "MTU negotiated: $mtu (status=$status)")
            enableTxNotifications(gatt)
        }

        @SuppressLint("MissingPermission")
        override fun onDescriptorWrite(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int
        ) {
            if (descriptor.uuid == AppConstants.CCCD_UUID) {
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    readyToWrite = true
                    _telemetry.update {
                        it.copy(
                            connectionStatus = ConnectionStatus.CONNECTED,
                            connectedDeviceName = lastTargetName ?: AppConstants.APP_NAME,
                            connectedDeviceAddress = gatt.device.address
                        )
                    }
                    _hapticEvents.tryEmit(KeychainHapticEvent.Connected)
                    appendLog(BleLogLevel.SYS, "Notifications enabled — link ready")
                    performInitialSync()
                } else {
                    appendLog(BleLogLevel.ERR, "CCCD write failed (status=$status)")
                }
            }
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            activeWriteDeferred?.complete(status == BluetoothGatt.GATT_SUCCESS)
            activeWriteDeferred = null
            if (status != BluetoothGatt.GATT_SUCCESS) {
                appendLog(BleLogLevel.ERR, "Write failed (status=$status)")
            }
        }

        // Android 13+ (API 33+) callback signature
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            if (characteristic.uuid == AppConstants.TX_CHAR_UUID) {
                val text = value.toString(Charsets.UTF_8).trim()
                if (text.isNotEmpty()) handleIncomingLine(text)
            }
        }

        // Legacy Android 12 and below callback signature
        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU &&
                characteristic.uuid == AppConstants.TX_CHAR_UUID
            ) {
                @Suppress("DEPRECATION")
                val bytes = characteristic.value ?: return
                val text = bytes.toString(Charsets.UTF_8).trim()
                if (text.isNotEmpty()) handleIncomingLine(text)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun enableTxNotifications(gatt: BluetoothGatt) {
        val tx = txCharacteristic ?: return
        try {
            gatt.setCharacteristicNotification(tx, true)
            val cccd = tx.getDescriptor(AppConstants.CCCD_UUID)
            if (cccd == null) {
                readyToWrite = true
                _telemetry.update { it.copy(connectionStatus = ConnectionStatus.CONNECTED) }
                performInitialSync()
                return
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                gatt.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
            } else {
                @Suppress("DEPRECATION")
                cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                @Suppress("DEPRECATION")
                gatt.writeDescriptor(cccd)
            }
        } catch (se: SecurityException) {
            appendLog(BleLogLevel.ERR, "Enable notify failed: ${se.message}")
        }
    }

    fun sendCommand(rawCommand: String) {
        val clean = BleProtocol.enforcePacketLimit(rawCommand)
        if (clean.isBlank()) return
        updateOptimisticState(clean)
        if (_telemetry.value.connectionStatus == ConnectionStatus.DEMO) {
            appendLog(BleLogLevel.TX, clean)
            handleDemoCommandResponse(clean)
            return
        }
        writeChannel.trySend(clean)
    }

    private fun updateOptimisticState(cmd: String) {
        when {
            cmd == "FIND" -> _telemetry.update { it.copy(findActive = true) }
            cmd == "DEMO:1" -> _telemetry.update { it.copy(demoAwake = true) }
            cmd == "DEMO:0" -> _telemetry.update { it.copy(demoAwake = false) }
            cmd == "CMD:IDLE" -> _telemetry.update { it.copy(isIdleAutoRotate = true) }
            cmd.startsWith("MODE:") -> {
                val idx = cmd.removePrefix("MODE:").toIntOrNull()
                val mode = KeychainMode.entries.firstOrNull { it.index == idx }
                if (mode != null) _telemetry.update { it.copy(activeMode = mode) }
            }
            cmd.startsWith("CMD:") -> {
                val code = cmd.removePrefix("CMD:")
                val expr = OledExpression.entries.firstOrNull { it.code == code }
                if (expr != null) {
                    _telemetry.update { it.copy(activeExpression = expr, isIdleAutoRotate = false) }
                }
            }
            cmd == "CALL_END" -> _telemetry.update { it.copy(callBannerText = null) }
            cmd.startsWith("CALL:") -> {
                val info = cmd.removePrefix("CALL:").replace("|", " · ")
                _telemetry.update { it.copy(callBannerText = "Incoming: $info") }
            }
            cmd.startsWith("TIME:") -> _telemetry.update {
                it.copy(timeSynced = true, lastSyncMillis = System.currentTimeMillis())
            }
            cmd.startsWith("WX:") -> _telemetry.update {
                it.copy(weatherSynced = true, lastSyncMillis = System.currentTimeMillis())
            }
            cmd.startsWith("MUSIC:") -> _telemetry.update {
                it.copy(musicSynced = true, lastSyncMillis = System.currentTimeMillis())
            }
        }
    }

    private fun handleDemoCommandResponse(cmd: String) {
        scope.launch {
            delay(180L)
            when {
                cmd == "STATUS" -> {
                    val t = _telemetry.value
                    val stat = "STAT:BAT=${t.batteryPercent ?: 87},TMP=${t.chipTempC ?: 36}C,SESS=${t.focusSessions},TIME=1,WX=1,MUS=${if (_nowPlaying.value.playing) 1 else 0},HID=1,DEMO=${if (t.demoAwake) 1 else 0}"
                    handleIncomingLine(stat)
                }
                cmd == "SLEEP" -> {
                    appendLog(BleLogLevel.RX, "ACK:SLEEP")
                }
                cmd == "FIND" -> {
                    delay(4500L)
                    if (_telemetry.value.findActive) handleIncomingLine("EVT:FOUND")
                }
                cmd.startsWith("CALL:") -> {
                    handleIncomingLine("EVT:RINGING")
                }
                cmd == "CALL_END" -> {
                    handleIncomingLine("EVT:ACK")
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun executeSerializedWrite(cmd: String) {
        val currentGatt = gatt
        val rx = rxCharacteristic
        if (currentGatt == null || rx == null || !readyToWrite) {
            appendLog(BleLogLevel.ERR, "Skipped TX (not connected): $cmd")
            return
        }
        val payload = cmd.toByteArray(Charsets.US_ASCII)
        val deferred = CompletableDeferred<Boolean>()
        activeWriteDeferred = deferred
        appendLog(BleLogLevel.TX, cmd)
        try {
            val started = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                currentGatt.writeCharacteristic(
                    rx,
                    payload,
                    BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                ) == android.bluetooth.BluetoothStatusCodes.SUCCESS
            } else {
                @Suppress("DEPRECATION")
                rx.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                @Suppress("DEPRECATION")
                rx.value = payload
                @Suppress("DEPRECATION")
                currentGatt.writeCharacteristic(rx)
            }
            if (!started) {
                activeWriteDeferred = null
                appendLog(BleLogLevel.ERR, "writeCharacteristic rejected: $cmd")
                return
            }
            val ok = withTimeoutOrNull(3500L) { deferred.await() } ?: false
            if (!ok) {
                activeWriteDeferred = null
                appendLog(BleLogLevel.ERR, "Write timeout/fail: $cmd")
            }
        } catch (se: SecurityException) {
            activeWriteDeferred = null
            appendLog(BleLogLevel.ERR, "TX blocked: ${se.message}")
        }
        delay(25L) // Small inter-packet breathing room for ESP32-C3 BLE stack
    }

    private fun handleIncomingLine(raw: String) {
        val line = raw.trim()
        appendLog(BleLogLevel.RX, line)
        when {
            line == "HELLO" -> performInitialSync()
            line == "EVT:SYNC_TIME" -> sendCommand(BleProtocol.timeCommand())
            line == "EVT:SYNC_WX" -> scope.launch { fetchAndPushWeather() }
            line == "EVT:PETTED" -> {
                scope.launch { settingsStore.incrementPetCount() }
                _telemetry.update { it.copy(activeExpression = OledExpression.PET, isIdleAutoRotate = false) }
                _hapticEvents.tryEmit(KeychainHapticEvent.Petted)
            }
            line == "EVT:FOUND" -> {
                _telemetry.update { it.copy(findActive = false) }
                _hapticEvents.tryEmit(KeychainHapticEvent.Alert)
            }
            line == "EVT:RINGING" -> _telemetry.update {
                it.copy(callBannerText = it.callBannerText ?: "Keychain ringing...")
            }
            line == "EVT:MUTE" -> _telemetry.update { it.copy(callBannerText = "Call muted from keychain") }
            line == "EVT:ACK" || line == "EVT:TIMEOUT" -> _telemetry.update { it.copy(callBannerText = null) }
            line == "EVT:MUSIC_PLAY" -> {
                _nowPlaying.update { it.copy(playing = true) }
                maybeDispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY)
            }
            line == "EVT:MUSIC_PAUSE" -> {
                _nowPlaying.update { it.copy(playing = false) }
                maybeDispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PAUSE)
            }
            line == "EVT:MUSIC_NEXT" -> maybeDispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
            line == "EVT:MUSIC_PREV" -> maybeDispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            line.startsWith("BATT:") -> {
                BleProtocol.parseBattery(line)?.let { pct ->
                    _telemetry.update { it.copy(batteryPercent = pct) }
                }
            }
            line.startsWith("STAT:") -> {
                BleProtocol.parseStat(line)?.let { parsed ->
                    _telemetry.update { cur ->
                        cur.copy(
                            batteryPercent = parsed.battery ?: cur.batteryPercent,
                            chipTempC = parsed.tempC ?: cur.chipTempC,
                            focusSessions = parsed.sessions ?: cur.focusSessions,
                            timeSynced = parsed.timeSynced ?: cur.timeSynced,
                            weatherSynced = parsed.weatherSynced ?: cur.weatherSynced,
                            musicSynced = parsed.musicSynced ?: cur.musicSynced,
                            hidConnected = parsed.hidConnected ?: cur.hidConnected,
                            demoAwake = parsed.demoAwake ?: cur.demoAwake,
                            lastStatMillis = System.currentTimeMillis()
                        )
                    }
                    parsed.sessions?.let { sess ->
                        scope.launch { settingsStore.setFocusSessions(sess) }
                    }
                }
            }
        }
    }

    private fun maybeDispatchMediaKey(keyCode: Int) {
        scope.launch {
            val settings = settingsStore.current()
            if (!settings.mediaKeyFallback) return@launch
            val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return@launch
            val eventTime = SystemClock.uptimeMillis()
            audioManager.dispatchMediaKeyEvent(KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, keyCode, 0))
            audioManager.dispatchMediaKeyEvent(KeyEvent(eventTime, eventTime, KeyEvent.ACTION_UP, keyCode, 0))
            appendLog(BleLogLevel.SYS, "Dispatched media-key fallback ($keyCode)")
        }
    }

    fun performInitialSync() {
        sendCommand(BleProtocol.timeCommand())
        scope.launch {
            val settings = settingsStore.current()
            if (settings.autoSyncWeather) {
                fetchAndPushWeather(settings.weatherCity)
            }
            if (settings.autoSyncMusic) {
                val np = _nowPlaying.value
                sendCommand(BleProtocol.musicCommand(np.playing, np.title, np.artist))
            }
            sendCommand(BleProtocol.statusCommand())
        }
    }

    suspend fun fetchAndPushWeather(cityOverride: String? = null): Result<WeatherState> {
        val targetCity = (cityOverride ?: settingsStore.current().weatherCity)
            .ifBlank { AppConstants.DEFAULT_WEATHER_CITY }
        _weather.update { it.copy(isLoading = true, error = null) }
        val result = weatherRepository.fetchByCity(targetCity)
        return result.fold(
            onSuccess = { wx ->
                val state = WeatherState(
                    city = wx.city,
                    tempC = wx.tempC,
                    condition = wx.condition,
                    lastUpdatedMillis = System.currentTimeMillis(),
                    isLoading = false,
                    error = null
                )
                _weather.value = state
                settingsStore.setWeatherCity(wx.city)
                sendCommand(BleProtocol.weatherCommand(wx.city, wx.tempC, wx.condition))
                Result.success(state)
            },
            onFailure = { err ->
                _weather.update { it.copy(isLoading = false, error = err.message ?: "Weather fetch failed") }
                appendLog(BleLogLevel.ERR, "Weather error: ${err.message}")
                Result.failure(err)
            }
        )
    }

    suspend fun fetchWeatherByGps(): Result<WeatherState> {
        val coords = PermissionHelper.getBestLastKnownLocation(appContext)
            ?: return Result.failure(IllegalStateException("Location unavailable. Enable Location permission."))
        _weather.update { it.copy(isLoading = true, error = null) }
        val result = weatherRepository.fetchByCoordinates(coords.first, coords.second, "GPS")
        return result.fold(
            onSuccess = { wx ->
                val state = WeatherState(
                    city = wx.city,
                    tempC = wx.tempC,
                    condition = wx.condition,
                    lastUpdatedMillis = System.currentTimeMillis(),
                    isLoading = false,
                    error = null
                )
                _weather.value = state
                sendCommand(BleProtocol.weatherCommand(wx.city, wx.tempC, wx.condition))
                Result.success(state)
            },
            onFailure = { err ->
                _weather.update { it.copy(isLoading = false, error = err.message ?: "GPS weather failed") }
                Result.failure(err)
            }
        )
    }

    fun pushManualWeather(city: String, tempC: Int, condition: String) {
        _weather.value = WeatherState(
            city = city.ifBlank { "City" },
            tempC = tempC,
            condition = condition.ifBlank { "Clear" },
            lastUpdatedMillis = System.currentTimeMillis(),
            isLoading = false
        )
        sendCommand(BleProtocol.weatherCommand(city, tempC, condition))
    }

    fun updateNowPlayingFromMedia(playing: Boolean, title: String, artist: String, sourceApp: String) {
        val previous = _nowPlaying.value
        val updated = NowPlayingState(playing = playing, title = title, artist = artist, sourceApp = sourceApp)
        _nowPlaying.value = updated
        if (updated != previous && isLinkReady()) {
            scope.launch {
                if (settingsStore.current().autoSyncMusic) {
                    sendCommand(BleProtocol.musicCommand(playing, title, artist))
                }
            }
        }
    }

    fun toggleMusicPlayback() {
        val next = !_nowPlaying.value.playing
        _nowPlaying.update { it.copy(playing = next) }
        sendCommand(BleProtocol.musicToggleCommand())
        dispatchPhoneMediaKey(
            if (next) KeyEvent.KEYCODE_MEDIA_PLAY else KeyEvent.KEYCODE_MEDIA_PAUSE
        )
    }

    fun dispatchPhoneMediaKey(keyCode: Int) {
        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val eventTime = SystemClock.uptimeMillis()
        audioManager.dispatchMediaKeyEvent(KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, keyCode, 0))
        audioManager.dispatchMediaKeyEvent(KeyEvent(eventTime, eventTime, KeyEvent.ACTION_UP, keyCode, 0))
        appendLog(BleLogLevel.SYS, "Sent local media transport key ($keyCode)")
    }

    fun clearFindAlert() {
        _telemetry.update { it.copy(findActive = false) }
    }

    fun isLinkReady(): Boolean {
        val s = _telemetry.value.connectionStatus
        return s == ConnectionStatus.CONNECTED || s == ConnectionStatus.DEMO
    }

    companion object {
        @Volatile
        private var instance: KeychainBleManager? = null

        fun getInstance(context: Context): KeychainBleManager {
            return instance ?: synchronized(this) {
                instance ?: KeychainBleManager(
                    context.applicationContext,
                    LocalSettingsStore(context.applicationContext),
                    WeatherRepository()
                ).also { instance = it }
            }
        }
    }
}
