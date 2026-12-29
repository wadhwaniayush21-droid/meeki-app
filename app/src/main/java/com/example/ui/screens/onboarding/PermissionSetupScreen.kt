package com.example.ui.screens.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.AppConstants
import com.example.core.PermissionSnapshot
import com.example.ui.components.AmbientGlowBackground
import com.example.ui.components.HardwareCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LocalKeychainColors
import com.example.util.PermissionHelper

@Composable
fun PermissionSetupScreen(
    permissions: PermissionSnapshot,
    isBluetoothHardwareAvailable: Boolean,
    showBackButton: Boolean = false,
    onRefreshPermissions: () -> Unit,
    onContinueToConnect: () -> Unit,
    onUseDemoInstead: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var batteryGuideExpanded by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val btLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { onRefreshPermissions() }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { onRefreshPermissions() }

    val phoneLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { onRefreshPermissions() }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { onRefreshPermissions() }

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
                IconButton(onClick = onBack, modifier = Modifier.testTag("permissions_back_button")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back"
                    )
                }
                Spacer(Modifier.width(4.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Setup & Keep-Alive",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Grant access so ${AppConstants.APP_NAME} stays connected cleanly.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PermissionRowCard(
                    icon = Icons.Outlined.Bluetooth,
                    title = "Nearby Bluetooth Devices",
                    badgeText = if (permissions.bluetoothGranted) "Granted" else "Required",
                    badgeColor = if (permissions.bluetoothGranted) ext.connected else ext.alert,
                    description = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        "Uses Bluetooth Scan (never for location) & Connect to discover and talk to your ${AppConstants.APP_NAME}."
                    } else {
                        "Required on Android 11 and below to scan for your ${AppConstants.APP_NAME} over Bluetooth LE."
                    },
                    granted = permissions.bluetoothGranted,
                    actionLabel = "Grant Bluetooth",
                    onAction = { btLauncher.launch(PermissionHelper.requiredBluetoothPermissions()) }
                )
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                item {
                    PermissionRowCard(
                        icon = Icons.Outlined.Notifications,
                        title = "Post Notifications",
                        badgeText = if (permissions.notificationsGranted) "Granted" else "Required",
                        badgeColor = if (permissions.notificationsGranted) ext.connected else ext.warning,
                        description = "Shows the quiet connection status bar so Android keeps the BLE link alive in the background.",
                        granted = permissions.notificationsGranted,
                        actionLabel = "Allow",
                        onAction = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                    )
                }
            }

            item {
                HardwareCard(
                    borderColor = if (permissions.batteryUnrestricted) ext.connected.copy(alpha = 0.45f) else ext.border
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.BatteryChargingFull,
                            contentDescription = null,
                            tint = if (permissions.batteryUnrestricted) ext.connected else ext.warning,
                            modifier = Modifier.padding(top = 2.dp).size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Unrestricted Background",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                StatusBadge(
                                    text = if (permissions.batteryUnrestricted) "Granted" else "Recommended",
                                    color = if (permissions.batteryUnrestricted) ext.connected else ext.warning
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Exempts ${AppConstants.APP_NAME} from battery sleep so auto-reconnect and weather sync stay reliable.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (!permissions.batteryUnrestricted) {
                                    OutlinedButton(
                                        onClick = { PermissionHelper.openBatteryOptimizationSettings(context) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.testTag("grant_battery_button")
                                    ) {
                                        Text("Open Battery Settings")
                                    }
                                }
                                TextButton(
                                    onClick = { batteryGuideExpanded = !batteryGuideExpanded },
                                    modifier = Modifier.testTag("brand_battery_guide_toggle")
                                ) {
                                    Text("Brand Guide")
                                    Icon(
                                        imageVector = if (batteryGuideExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            AnimatedVisibility(visible = batteryGuideExpanded) {
                                Column(
                                    modifier = Modifier
                                        .padding(top = 8.dp)
                                        .fillMaxWidth()
                                        .background(ext.surfaceElevated, RoundedCornerShape(12.dp))
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    GuideLine("Xiaomi / MIUI / HyperOS", "Enable Autostart & set Battery Saver to No restrictions.")
                                    GuideLine("Samsung One UI", "App Info -> Battery -> choose Unrestricted.")
                                    GuideLine("OnePlus / Oppo / Realme", "Allow background activity & enable Auto-launch.")
                                    GuideLine("Vivo / FuntouchOS", "High background power consumption -> Allow.")
                                }
                            }
                        }
                    }
                }
            }

            item {
                PermissionRowCard(
                    icon = Icons.Outlined.NotificationsActive,
                    title = "Notification Access",
                    badgeText = if (permissions.notificationListenerGranted) "Granted" else "Action Needed",
                    badgeColor = if (permissions.notificationListenerGranted) ext.connected else ext.warning,
                    description = "Reads filtered WhatsApp/SMS/Instagram alerts and Spotify/YouTube song titles directly on-device.",
                    granted = permissions.notificationListenerGranted,
                    actionLabel = "Open Access Settings",
                    onAction = { PermissionHelper.openNotificationListenerSettings(context) }
                )
            }

            item {
                PermissionRowCard(
                    icon = Icons.Outlined.Call,
                    title = "Phone / Caller ID",
                    badgeText = if (permissions.phoneStateGranted) "Granted" else "Optional",
                    badgeColor = if (permissions.phoneStateGranted) ext.connected else MaterialTheme.colorScheme.onSurfaceVariant,
                    description = "Shows incoming call alerts on your OLED. Optional Call Log & Contacts lookup resolves the caller name locally.",
                    granted = permissions.phoneStateGranted,
                    actionLabel = "Enable Caller ID",
                    onAction = {
                        phoneLauncher.launch(
                            arrayOf(
                                Manifest.permission.READ_PHONE_STATE,
                                Manifest.permission.READ_CALL_LOG,
                                Manifest.permission.READ_CONTACTS
                            )
                        )
                    }
                )
            }

            item {
                PermissionRowCard(
                    icon = Icons.Outlined.LocationOn,
                    title = "Precise Location",
                    badgeText = when {
                        permissions.preciseLocationGranted -> "Precise"
                        permissions.locationGranted -> "Approximate"
                        else -> "Optional"
                    },
                    badgeColor = when {
                        permissions.preciseLocationGranted -> ext.connected
                        permissions.locationGranted -> ext.warning
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    description = "Saves street-level Last Seen disconnect pins and optional GPS weather while in use. Background location is never requested.",
                    granted = permissions.preciseLocationGranted,
                    actionLabel = if (permissions.locationGranted) "Enable Precise" else "Allow Location",
                    onAction = {
                        locationLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                )
            }

            item {
                PermissionRowCard(
                    icon = Icons.Outlined.NotificationsOff,
                    title = "Do Not Disturb Access",
                    badgeText = if (permissions.dndPolicyGranted) "Granted" else "Optional",
                    badgeColor = if (permissions.dndPolicyGranted) ext.connected else MaterialTheme.colorScheme.onSurfaceVariant,
                    description = "Lets the Home Silent Mode button mute your phone ringer along with ${AppConstants.APP_NAME} alerts. Find Me always rings.",
                    granted = permissions.dndPolicyGranted,
                    actionLabel = "Allow DND Access",
                    onAction = { PermissionHelper.openDndPolicySettings(context) }
                )
            }

            item { Spacer(Modifier.height(12.dp)) }
        }

        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, ext.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onContinueToConnect,
                    enabled = permissions.bluetoothGranted || !isBluetoothHardwareAvailable,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("continue_to_connect_button")
                ) {
                    Text(
                        text = if (isBluetoothHardwareAvailable) "Continue to Connect" else "Continue to Discovery",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                if (!permissions.bluetoothGranted) {
                    TextButton(
                        onClick = onUseDemoInstead,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .testTag("skip_to_demo_button")
                    ) {
                        Text(
                            text = "No keychain handy? Try Demo Mode",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun PermissionRowCard(
    icon: ImageVector,
    title: String,
    badgeText: String,
    badgeColor: Color,
    description: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    val ext = LocalKeychainColors.current
    HardwareCard(
        borderColor = if (granted) ext.connected.copy(alpha = 0.45f) else ext.border
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else icon,
                contentDescription = null,
                tint = if (granted) ext.connected else MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    StatusBadge(text = badgeText, color = badgeColor)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!granted) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onAction,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(text = actionLabel)
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideLine(brand: String, tip: String) {
    Column {
        Text(
            text = brand,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = tip,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
