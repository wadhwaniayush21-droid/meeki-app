package com.example.ui.screens.main

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AppConstants
import com.example.core.ConnectionStatus
import com.example.core.KeychainMode
import com.example.core.KeychainSettings
import com.example.core.TelemetryState
import com.example.ui.components.ConnectionPill
import com.example.ui.components.HardwareCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.TelemetryChip
import com.example.ui.oled.OledFaceDisplay
import com.example.ui.theme.LocalKeychainColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    telemetry: TelemetryState,
    settings: KeychainSettings,
    onOpenDevicePicker: () -> Unit,
    onFindKeys: () -> Unit,
    onSyncNow: () -> Unit,
    onToggleDemoAwake: (Boolean) -> Unit,
    onSleepDevice: () -> Unit,
    onSelectMode: (KeychainMode) -> Unit,
    onSimulatePet: () -> Unit,
    onOpenMaps: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val ext = LocalKeychainColors.current
    var showSleepDialog by remember { mutableStateOf(false) }

    val pulseAlpha by rememberInfiniteTransition(label = "find_banner").animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 550),
            repeatMode = RepeatMode.Reverse
        ),
        label = "find_alpha"
    )

    fun tick() {
        if (settings.hapticsEnabled) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 600.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header row: APP_NAME, battery %, connection pill
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    com.example.ui.components.MascotBadge(size = 44.dp, ringWidth = 2.dp)
                    Column {
                        Text(
                            text = AppConstants.APP_NAME,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (telemetry.batteryPercent != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BatteryChargingFull,
                                    contentDescription = "Battery level",
                                    tint = if (telemetry.batteryPercent <= 20) ext.alert else ext.connected,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${telemetry.batteryPercent}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                ConnectionPill(
                    status = telemetry.connectionStatus,
                    onClick = {
                        tick()
                        onOpenDevicePicker()
                    }
                )
            }
        }

        // Flashing Find Keys active banner
        item {
            AnimatedVisibility(visible = telemetry.findActive) {
                Surface(
                    onClick = {
                        tick()
                        onFindKeys()
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = ext.alert.copy(alpha = 0.16f * pulseAlpha + 0.08f),
                    border = BorderStroke(1.dp, ext.alert.copy(alpha = pulseAlpha)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("find_active_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = "Searching",
                            tint = ext.alert
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Searching for ${AppConstants.APP_NAME}...",
                                style = MaterialTheme.typography.titleMedium,
                                color = ext.alert
                            )
                            Text(
                                text = "${AppConstants.APP_NAME} is buzzing. Tap here to stop.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Hero OLED preview card + STAT telemetry chips
        item {
            HardwareCard(
                borderColor = if (telemetry.connectionStatus == ConnectionStatus.DEMO) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                } else ext.border
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (telemetry.isIdleAutoRotate) {
                            "${telemetry.activeMode.label}  ·  Auto-Rotate"
                        } else {
                            "${telemetry.activeMode.label}  ·  ${telemetry.activeExpression.label}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (telemetry.demoAwake) {
                        StatusBadge("DEMO AWAKE", MaterialTheme.colorScheme.primary)
                    } else if (telemetry.connectionStatus == ConnectionStatus.DEMO) {
                        StatusBadge("SIMULATED", MaterialTheme.colorScheme.primary)
                    }
                }

                Spacer(Modifier.height(14.dp))
                OledFaceDisplay(
                    expression = telemetry.activeExpression,
                    fullAnimate = true,
                    accentRim = if (telemetry.findActive) ext.alert else null,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(16.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TelemetryChip(
                        label = "BAT",
                        value = telemetry.batteryPercent?.let { "$it%" } ?: "--",
                        tint = if ((telemetry.batteryPercent ?: 100) <= 20) ext.alert else ext.connected,
                        active = telemetry.batteryPercent != null
                    )
                    TelemetryChip(
                        label = "TMP",
                        value = telemetry.chipTempC?.let { "${it}C" } ?: "--",
                        tint = if ((telemetry.chipTempC ?: 0) >= 60) ext.warning else MaterialTheme.colorScheme.onSurface,
                        active = telemetry.chipTempC != null
                    )
                    TelemetryChip(
                        label = "SESS",
                        value = "${telemetry.focusSessions}",
                        active = telemetry.focusSessions > 0,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    TelemetryChip(
                        label = "TIME",
                        value = if (telemetry.timeSynced) "SYNC" else "WAIT",
                        tint = if (telemetry.timeSynced) ext.connected else MaterialTheme.colorScheme.onSurfaceVariant,
                        active = telemetry.timeSynced
                    )
                    TelemetryChip(
                        label = "WX",
                        value = if (telemetry.weatherSynced) "SYNC" else "WAIT",
                        tint = if (telemetry.weatherSynced) ext.connected else MaterialTheme.colorScheme.onSurfaceVariant,
                        active = telemetry.weatherSynced
                    )
                    TelemetryChip(
                        label = "HID",
                        value = if (telemetry.hidConnected) "PAIRED" else "OFF",
                        tint = if (telemetry.hidConnected) ext.connected else MaterialTheme.colorScheme.onSurfaceVariant,
                        active = telemetry.hidConnected
                    )
                }
            }
        }

        // Quick Action Row
        item {
            SectionHeader(title = "Quick Actions")
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickActionPill(
                    icon = Icons.Outlined.Search,
                    label = if (telemetry.findActive) "Stop" else "Find Keys",
                    active = telemetry.findActive,
                    activeColor = ext.alert,
                    onClick = {
                        tick()
                        onFindKeys()
                    },
                    modifier = Modifier.weight(1f).testTag("quick_find_button")
                )
                QuickActionPill(
                    icon = Icons.Outlined.CloudSync,
                    label = "Sync Now",
                    active = false,
                    onClick = {
                        tick()
                        onSyncNow()
                    },
                    modifier = Modifier.weight(1f).testTag("quick_sync_button")
                )
                QuickActionPill(
                    icon = Icons.Outlined.Visibility,
                    label = "Awake",
                    active = telemetry.demoAwake,
                    activeColor = MaterialTheme.colorScheme.primary,
                    onClick = {
                        tick()
                        onToggleDemoAwake(!telemetry.demoAwake)
                    },
                    modifier = Modifier.weight(1f).testTag("quick_demo_awake_button")
                )
                QuickActionPill(
                    icon = Icons.Outlined.Bedtime,
                    label = "Sleep",
                    active = false,
                    onClick = {
                        tick()
                        showSleepDialog = true
                    },
                    modifier = Modifier.weight(1f).testTag("quick_sleep_button")
                )
            }
        }

        // 5-Mode Carousel Switcher
        item {
            SectionHeader(
                title = "Device Mode",
                subtitle = "Mirrors the 5 physical screens on your ${AppConstants.APP_NAME}."
            )
            Spacer(Modifier.height(10.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(KeychainMode.entries) { mode ->
                    val selected = telemetry.activeMode == mode
                    val border by animateColorAsState(
                        if (selected) MaterialTheme.colorScheme.primary else ext.border,
                        label = "mode_border"
                    )
                    Surface(
                        onClick = {
                            tick()
                            onSelectMode(mode)
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, border),
                        modifier = Modifier
                            .width(126.dp)
                            .heightIn(min = 84.dp)
                            .testTag("mode_card_${mode.index}")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = modeIcon(mode),
                                contentDescription = mode.label,
                                tint = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "MODE:${mode.index}  ${mode.subtitle}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Activity / Pet Stats & Last Seen card
        item {
            HardwareCard {
                SectionHeader(
                    title = "Pet & Activity",
                    trailing = if (telemetry.connectionStatus == ConnectionStatus.DEMO) {
                        {
                            TextButton(
                                onClick = {
                                    tick()
                                    onSimulatePet()
                                },
                                modifier = Modifier.testTag("simulate_pet_button")
                            ) {
                                Text("Pet Now")
                            }
                        }
                    } else null
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatTile(
                        icon = Icons.Outlined.Pets,
                        label = "Pets Today",
                        value = "${settings.petCountToday}",
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        icon = Icons.Outlined.Timer,
                        label = "Focus Done",
                        value = "${maxOf(settings.focusSessions, telemetry.focusSessions)}",
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ext.surfaceElevated,
                    border = BorderStroke(1.dp, ext.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LocationOn,
                                contentDescription = "Last seen",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = if (settings.lastConnectedMillis > 0L) {
                                        "Last connected ${formatTime(settings.lastConnectedMillis)}"
                                    } else {
                                        "No previous connection yet"
                                    },
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (settings.lastSeenLat != null && settings.lastSeenLon != null) {
                                        String.format(Locale.US, "%.4f, %.4f", settings.lastSeenLat, settings.lastSeenLon)
                                    } else {
                                        "Last-seen pin saves on disconnect with Location"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (settings.lastSeenLat != null && settings.lastSeenLon != null) {
                            OutlinedButton(
                                onClick = onOpenMaps,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("open_maps_button")
                            ) {
                                Text("Maps")
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showSleepDialog) {
        AlertDialog(
            onDismissRequest = { showSleepDialog = false },
            title = { Text("Put ${AppConstants.APP_NAME} to sleep?") },
            text = { Text("The OLED display will turn off to save battery until you press the physical button on the keychain.") },
            confirmButton = {
                Button(
                    onClick = {
                        showSleepDialog = false
                        onSleepDevice()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text("Sleep")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSleepDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun QuickActionPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalKeychainColors.current
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 70.dp),
        shape = RoundedCornerShape(16.dp),
        color = if (active) activeColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (active) activeColor.copy(alpha = 0.55f) else ext.border)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) activeColor else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (active) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun StatTile(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val ext = LocalKeychainColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = ext.surfaceElevated,
        border = BorderStroke(1.dp, ext.border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun modeIcon(mode: KeychainMode): ImageVector = when (mode) {
    KeychainMode.CLOCK -> Icons.Outlined.Schedule
    KeychainMode.WEATHER -> Icons.Outlined.WbSunny
    KeychainMode.MUSIC -> Icons.Outlined.MusicNote
    KeychainMode.FOCUS -> Icons.Outlined.Timer
    KeychainMode.GAME -> Icons.Outlined.SportsEsports
}

private fun formatTime(millis: Long): String {
    return SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(millis))
}
