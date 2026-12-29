package com.example.ui.screens.main

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Nfc
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.core.AppConstants
import com.example.core.BleLogEntry
import com.example.core.BleLogLevel
import com.example.core.BleProtocol
import com.example.core.ConnectionStatus
import com.example.core.KeychainSettings
import com.example.core.TelemetryState
import com.example.ui.components.HardwareCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LocalKeychainColors
import com.example.ui.theme.OledBlack
import com.example.util.PermissionHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(
    isSignedIn: Boolean,
    userDisplayName: String?,
    userEmail: String?,
    telemetry: TelemetryState,
    settings: KeychainSettings,
    logs: List<BleLogEntry>,
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onOpenDevicePicker: () -> Unit,
    onOpenPermissions: () -> Unit,
    onForgetDevice: () -> Unit,
    onToggleAutoReconnect: (Boolean) -> Unit,
    onToggleDemoMode: (Boolean) -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onSendRawCommand: (String) -> Unit,
    onClearLogs: () -> Unit,
    onCopiedToast: () -> Unit,
    onToggleLowBatteryAlert: (Boolean) -> Unit,
    onToggleDisconnectAlert: (Boolean) -> Unit,
    onOpenTapTag: () -> Unit,
    onAddWidgetResult: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val ext = LocalKeychainColors.current

    var consoleExpanded by remember { mutableStateOf(false) }
    var rawCommand by remember { mutableStateOf("STATUS") }
    val rawBytes = BleProtocol.byteCount(rawCommand)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 600.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Account, connection health, theme, and BLE diagnostics.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Account card
        item {
            HardwareCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AccountCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isSignedIn) userDisplayName ?: "Google Account" else "Guest / Local Mode",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isSignedIn) userEmail ?: "Cloud sync active" else "Stored offline on this device",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isSignedIn) {
                        OutlinedButton(
                            onClick = onSignOutClick,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Text("Sign Out")
                        }
                    } else {
                        Button(
                            onClick = onSignInClick,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("settings_sign_in_button")
                        ) {
                            Text("Sign In")
                        }
                    }
                }
            }
        }

        // Connection settings
        item {
            HardwareCard {
                SectionHeader(title = "Connection")
                Spacer(Modifier.height(8.dp))
                SettingSwitchRow(
                    title = "Auto-reconnect",
                    subtitle = "Reconnect automatically when ${AppConstants.APP_NAME} is nearby",
                    checked = settings.autoReconnect,
                    onCheckedChange = onToggleAutoReconnect
                )
                SettingSwitchRow(
                    title = "Demo / Simulated Device Mode",
                    subtitle = "Simulate telemetry & faces without physical hardware",
                    checked = telemetry.connectionStatus == ConnectionStatus.DEMO,
                    onCheckedChange = onToggleDemoMode
                )
                Spacer(Modifier.height(8.dp))
                ActionRowButton(
                    icon = Icons.Outlined.Bluetooth,
                    label = "Switch / Scan ${AppConstants.APP_NAME}",
                    onClick = onOpenDevicePicker,
                    modifier = Modifier.testTag("settings_switch_device_button")
                )
                Spacer(Modifier.height(8.dp))
                ActionRowButton(
                    icon = Icons.Outlined.Headphones,
                    label = "System Bluetooth Settings (HID Pairing)",
                    onClick = { PermissionHelper.openBluetoothSettings(context) },
                    modifier = Modifier.testTag("settings_bluetooth_hid_button")
                )
                Spacer(Modifier.height(8.dp))
                ActionRowButton(
                    icon = Icons.Outlined.Security,
                    label = "Permission Health Checklist",
                    onClick = onOpenPermissions,
                    modifier = Modifier.testTag("settings_permissions_button")
                )
                if (settings.savedDeviceAddress.isNotBlank() || telemetry.connectionStatus == ConnectionStatus.DEMO) {
                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        onClick = onForgetDevice,
                        modifier = Modifier.testTag("forget_device_button")
                    ) {
                        Text(
                            text = "Forget Saved ${AppConstants.APP_NAME}",
                            color = ext.alert
                        )
                    }
                }
            }
        }

        // Appearance
        item {
            HardwareCard {
                SectionHeader(title = "Appearance & Feel")
                Spacer(Modifier.height(8.dp))
                SettingSwitchRow(
                    title = "Dark Theme (Midnight Plum)",
                    subtitle = "Switch off for soft lavender light mode",
                    checked = settings.darkTheme,
                    onCheckedChange = onToggleDarkTheme
                )
                SettingSwitchRow(
                    title = "Haptic Feedback",
                    subtitle = "Subtle ticks on face taps, modes, and Connect/Find",
                    checked = settings.hapticsEnabled,
                    onCheckedChange = onToggleHaptics
                )
            }
        }

        // Phone Alerts & Quick Extras
        item {
            HardwareCard {
                SectionHeader(title = "Phone Alerts & Shortcuts")
                Spacer(Modifier.height(8.dp))
                SettingSwitchRow(
                    title = "Low-battery alert (≤ ${AppConstants.LOW_BATTERY_THRESHOLD_PCT}%)",
                    subtitle = "Alerts once per charge cycle (resets above ${AppConstants.LOW_BATTERY_RESET_PCT}%)",
                    checked = settings.lowBatteryAlertEnabled,
                    onCheckedChange = onToggleLowBatteryAlert
                )
                SettingSwitchRow(
                    title = "Unexpected disconnect alert",
                    subtitle = "Waits 10s before notifying so brief pocket dips don't spam",
                    checked = settings.disconnectAlertEnabled,
                    onCheckedChange = onToggleDisconnectAlert
                )
                Spacer(Modifier.height(8.dp))
                ActionRowButton(
                    icon = Icons.Outlined.NotificationsOff,
                    label = if (PermissionHelper.hasDndPolicyAccess(context)) {
                        "Do Not Disturb Access (Enabled)"
                    } else {
                        "Allow Do Not Disturb Access (Phone Ringer)"
                    },
                    onClick = { PermissionHelper.openDndPolicySettings(context) },
                    modifier = Modifier.testTag("settings_dnd_access_button")
                )
                Spacer(Modifier.height(8.dp))
                ActionRowButton(
                    icon = Icons.Outlined.Nfc,
                    label = "Tap Tag Studio (NFC Sticker)",
                    onClick = onOpenTapTag,
                    modifier = Modifier.testTag("settings_tap_tag_button")
                )
                Spacer(Modifier.height(8.dp))
                ActionRowButton(
                    icon = Icons.Outlined.Widgets,
                    label = "Add Home Screen Widget",
                    onClick = {
                        val pinned = com.example.widget.MeekiWidgetProvider.requestPinWidget(context)
                        onAddWidgetResult(pinned)
                    },
                    modifier = Modifier.testTag("settings_add_widget_button")
                )
            }
        }

        // Hardware / Firmware telemetry info
        item {
            HardwareCard {
                SectionHeader(
                    title = "Hardware & Firmware",
                    trailing = {
                        Icon(
                            imageVector = Icons.Outlined.Memory,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                )
                Spacer(Modifier.height(10.dp))
                InfoRow("Die Temp", telemetry.chipTempC?.let { "${it}C" } ?: "Not reported")
                InfoRow("Battery", telemetry.batteryPercent?.let { "$it%" } ?: "Not reported")
                InfoRow("HID Remote", if (telemetry.hidConnected) "Paired" else "Not paired")
                InfoRow(
                    "Last Sync",
                    if (telemetry.lastSyncMillis > 0L) {
                        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(telemetry.lastSyncMillis))
                    } else "Pending"
                )
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ext.surfaceElevated,
                    border = BorderStroke(1.dp, ext.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = ext.connected,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Normal ESP32-C3 die temp is 30–55C. Disable Demo Awake after filming to maximize battery life.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Collapsible Developer BLE Console
        item {
            HardwareCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Terminal,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Developer BLE Console",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = { consoleExpanded = !consoleExpanded },
                        modifier = Modifier.testTag("toggle_ble_console_button")
                    ) {
                        Icon(
                            imageVector = if (consoleExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = "Toggle BLE console"
                        )
                    }
                }

                AnimatedVisibility(visible = consoleExpanded) {
                    Column(modifier = Modifier.padding(top = 10.dp)) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = rawCommand,
                                onValueChange = { rawCommand = it },
                                label = { Text("Raw command") },
                                singleLine = true,
                                supportingText = {
                                    Text(
                                        text = "$rawBytes/${AppConstants.BLE_MAX_PACKET_BYTES}B",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (rawBytes > AppConstants.BLE_MAX_PACKET_BYTES) ext.alert
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                modifier = Modifier.weight(1f).testTag("console_command_input")
                            )
                            Button(
                                onClick = { onSendRawCommand(rawCommand) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.padding(top = 6.dp).height(50.dp).testTag("console_send_button")
                            ) {
                                Icon(Icons.Outlined.Send, contentDescription = "Send", modifier = Modifier.size(18.dp))
                            }
                        }

                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = {
                                    val text = logs.joinToString("\n") { "[${it.timestamp}] ${it.level.name}: ${it.message}" }
                                    clipboard.setText(AnnotatedString(text))
                                    onCopiedToast()
                                }
                            ) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Copy")
                            }
                            TextButton(onClick = onClearLogs) {
                                Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Clear")
                            }
                        }

                        val logScrollState = rememberScrollState()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 260.dp)
                                .background(OledBlack, RoundedCornerShape(12.dp))
                                .verticalScroll(logScrollState)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (logs.isEmpty()) {
                                Text(
                                    text = "No BLE packets logged yet.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                logs.takeLast(40).forEach { entry ->
                                    val color = when (entry.level) {
                                        BleLogLevel.TX -> MaterialTheme.colorScheme.primary
                                        BleLogLevel.RX -> ext.connected
                                        BleLogLevel.SYS -> MaterialTheme.colorScheme.onSurfaceVariant
                                        BleLogLevel.ERR -> ext.alert
                                    }
                                    Text(
                                        text = "${entry.timestamp} ${entry.level.name}> ${entry.message}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = color
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ActionRowButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, LocalKeychainColors.current.border),
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
    HorizontalDivider(color = LocalKeychainColors.current.border.copy(alpha = 0.45f))
}
