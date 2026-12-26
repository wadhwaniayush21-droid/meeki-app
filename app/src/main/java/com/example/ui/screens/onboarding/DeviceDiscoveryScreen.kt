package com.example.ui.screens.onboarding

import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.BluetoothDisabled
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.AppConstants
import com.example.core.ScannedBleDevice
import com.example.ui.components.AmbientGlowBackground
import com.example.ui.components.HardwareCard
import com.example.ui.components.SignalBars
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LocalKeychainColors
import com.example.util.PermissionHelper

@Composable
fun DeviceDiscoveryScreen(
    devices: List<ScannedBleDevice>,
    isScanning: Boolean,
    isBluetoothHardwareAvailable: Boolean,
    isBluetoothEnabled: Boolean,
    bluetoothPermissionGranted: Boolean,
    hapticsEnabled: Boolean,
    showBackButton: Boolean = false,
    onStartScan: (showAll: Boolean) -> Unit,
    onStopScan: () -> Unit,
    onConnectDevice: (ScannedBleDevice) -> Unit,
    onTryDemoMode: () -> Unit,
    onRefreshBluetoothState: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    var showAllDevices by remember { mutableStateOf(false) }

    val btPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        onRefreshBluetoothState()
        if (PermissionHelper.hasBluetoothScanPermission(context) && PermissionHelper.isBluetoothEnabled(context)) {
            onStartScan(showAllDevices)
        }
    }

    val enableBtLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        onRefreshBluetoothState()
    }

    // Keep Bluetooth state fresh when returning from Settings or toggling Quick Settings.
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshBluetoothState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == BluetoothAdapter.ACTION_STATE_CHANGED) {
                    onRefreshBluetoothState()
                }
            }
        }
        val filter = IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED)
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Exception) {
            }
            onStopScan()
        }
    }

    LaunchedEffect(showAllDevices, isBluetoothHardwareAvailable, isBluetoothEnabled, bluetoothPermissionGranted) {
        if (isBluetoothHardwareAvailable && isBluetoothEnabled && bluetoothPermissionGranted) {
            onStartScan(showAllDevices)
        }
    }

    val ext = LocalKeychainColors.current

    AmbientGlowBackground(showSparkles = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showBackButton && onBack != null) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("discovery_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Find ${AppConstants.APP_NAME}",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Matches service UUID, \"${AppConstants.APP_NAME}\" / \"${AppConstants.PREVIOUS_DEVICE_NAME}\" / \"${AppConstants.LEGACY_DEVICE_NAME}\", or paired devices",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isBluetoothHardwareAvailable && isBluetoothEnabled && bluetoothPermissionGranted) {
                    IconButton(
                        onClick = { if (isScanning) onStopScan() else onStartScan(showAllDevices) },
                        modifier = Modifier.testTag("rescan_button")
                    ) {
                        Icon(
                            imageVector = if (isScanning) Icons.Rounded.Stop else Icons.Outlined.Refresh,
                            contentDescription = if (isScanning) "Stop scanning" else "Rescan BLE devices"
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 16.dp)
            ) {
                // Animated radar header
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, ext.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 20.dp, horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        RadarPulse(isScanning = isScanning && isBluetoothEnabled && bluetoothPermissionGranted)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = when {
                                !isBluetoothHardwareAvailable -> "Bluetooth hardware not detected on this device"
                                !bluetoothPermissionGranted -> "Allow Nearby Bluetooth Devices to scan & connect"
                                !isBluetoothEnabled -> "Bluetooth is turned off"
                                isScanning -> "Listening for nearby ${AppConstants.APP_NAME}..."
                                else -> "Tap refresh to scan again"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (isBluetoothHardwareAvailable && (!bluetoothPermissionGranted || !isBluetoothEnabled)) {
                            Spacer(Modifier.height(12.dp))
                            if (!bluetoothPermissionGranted) {
                                Button(
                                    onClick = { btPermLauncher.launch(PermissionHelper.requiredBluetoothPermissions()) },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.testTag("grant_bt_discovery_button")
                                ) {
                                    Icon(Icons.Outlined.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Grant Bluetooth Permission")
                                }
                            } else if (!isBluetoothEnabled) {
                                Button(
                                    onClick = {
                                        try {
                                            enableBtLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                                        } catch (_: Exception) {
                                            PermissionHelper.openBluetoothSettings(context)
                                        }
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.testTag("turn_on_bt_button")
                                ) {
                                    Icon(Icons.Outlined.BluetoothDisabled, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Turn on Bluetooth")
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = showAllDevices,
                                onClick = { showAllDevices = !showAllDevices },
                                label = { Text("Show all BLE") },
                                modifier = Modifier.testTag("show_all_ble_chip")
                            )
                            AssistChip(
                                onClick = {
                                    if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onTryDemoMode()
                                },
                                label = { Text("Try Demo Mode") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                                modifier = Modifier.testTag("try_demo_mode_chip")
                            )
                        }
                    }
                }

                if (!isBluetoothHardwareAvailable) {
                    Spacer(Modifier.height(12.dp))
                    HardwareCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Preview without hardware",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Launch Demo Mode for simulated telemetry, notifications, and all 18 live OLED faces.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            IconButton(
                                onClick = onTryDemoMode,
                                modifier = Modifier.testTag("demo_card_launch_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Start Demo Mode",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (devices.isEmpty()) {
                        item {
                            HardwareCard {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Bluetooth,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = if (isScanning) "Searching..." else "No keychains found yet",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Wake your ESP32-C3 keychain, keep it nearby, or toggle \"Show all BLE\".",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(devices, key = { it.address }) { device ->
                            HardwareCard(
                                borderColor = if (device.matchesKeychainService) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                } else ext.border,
                                onClick = {
                                    if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onConnectDevice(device)
                                }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    SignalBars(rssi = if (device.rssi == 0) -60 else device.rssi)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = device.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (device.matchesKeychainService) {
                                                StatusBadge("Match", ext.connected)
                                            }
                                            if (device.isBonded) {
                                                StatusBadge("Paired", MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                        Text(
                                            text = if (device.rssi == 0) device.address
                                            else "${device.address}  ·  ${device.rssi} dBm",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = "Connect",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    item {
                        OutlinedButton(
                            onClick = { PermissionHelper.openBluetoothSettings(context) },
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, ext.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("pair_hid_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Headphones,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Pair Media Remote (HID) in Bluetooth Settings")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RadarPulse(isScanning: Boolean) {
    val infinite = rememberInfiniteTransition(label = "radar")
    val progress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radar_wave"
    )
    val accent = MaterialTheme.colorScheme.primary

    Box(modifier = Modifier.size(72.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val maxR = size.minDimension / 2f
            if (isScanning) {
                drawCircle(
                    color = accent.copy(alpha = (1f - progress) * 0.45f),
                    radius = 12f + (maxR - 12f) * progress,
                    style = Stroke(width = 2.5f)
                )
                val second = (progress + 0.5f) % 1f
                drawCircle(
                    color = accent.copy(alpha = (1f - second) * 0.35f),
                    radius = 12f + (maxR - 12f) * second,
                    style = Stroke(width = 2f)
                )
            } else {
                drawCircle(
                    color = accent.copy(alpha = 0.25f),
                    radius = maxR * 0.8f,
                    style = Stroke(width = 2f)
                )
            }
        }
        Icon(
            imageVector = Icons.Outlined.Bluetooth,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(26.dp)
        )
    }
}
