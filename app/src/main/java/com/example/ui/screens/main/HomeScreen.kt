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
import androidx.compose.material.icons.rounded.Battery2Bar
import androidx.compose.material.icons.rounded.Battery4Bar
import androidx.compose.material.icons.rounded.Battery6Bar
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryFull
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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.text.style.TextOverflow
import com.example.core.AppConstants
import com.example.core.ConnectionStatus
import com.example.core.KeychainMode
import com.example.core.KeychainSettings
import com.example.core.NowPlayingState
import com.example.core.TelemetryState
import com.example.core.WeatherState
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
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    telemetry: TelemetryState,
    settings: KeychainSettings,
    weather: WeatherState,
    nowPlaying: NowPlayingState,
    onOpenDevicePicker: () -> Unit,
    onFindKeys: () -> Unit,
    onSyncNow: () -> Unit,
    onToggleDemoAwake: (Boolean) -> Unit,
    onSleepDevice: () -> Unit,
    onSelectMode: (KeychainMode) -> Unit,
    onSimulatePet: () -> Unit,
    onOpenMaps: () -> Unit,
    onToggleSilentMode: () -> Unit,
    onEnableSilentFor: (Long, String) -> Unit,
    onRefreshWeather: () -> Unit,
    onMusicToggle: () -> Unit,
    onMusicNext: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val ext = LocalKeychainColors.current
    var showSleepDialog by remember { mutableStateOf(false) }
    var showSilentTimerSheet by remember { mutableStateOf(false) }
    val silentActive = settings.silentModeEnabled &&
        (settings.silentUntilMillis == 0L || System.currentTimeMillis() < settings.silentUntilMillis)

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
                                    imageVector = batteryIcon(telemetry.batteryPercent),
                                    contentDescription = "Battery level ${telemetry.batteryPercent}%",
                                    tint = when {
                                        telemetry.batteryPercent <= 20 -> ext.alert
                                        telemetry.batteryPercent <= 40 -> ext.warning
                                        else -> ext.connected
                                    },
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

        // Live Weather & Music Status Strip
        item {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val sideBySide = maxWidth >= 330.dp
                if (sideBySide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        WeatherStripCard(
                            weather = weather,
                            onRefresh = {
                                tick()
                                onRefreshWeather()
                            },
                            modifier = Modifier.weight(1f)
                        )
                        MusicStripCard(
                            nowPlaying = nowPlaying,
                            onToggle = {
                                tick()
                                onMusicToggle()
                            },
                            onNext = {
                                tick()
                                onMusicNext()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        WeatherStripCard(
                            weather = weather,
                            onRefresh = {
                                tick()
                                onRefreshWeather()
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        MusicStripCard(
                            nowPlaying = nowPlaying,
                            onToggle = {
                                tick()
                                onMusicToggle()
                            },
                            onNext = {
                                tick()
                                onMusicNext()
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Quick Controls: Prominent Silent/Normal Mode pill + 4 quick pills
        item {
            SectionHeader(title = "Quick Controls")
            Spacer(Modifier.height(10.dp))
            val silentBorder by animateColorAsState(
                if (silentActive) ext.alert.copy(alpha = 0.72f) else ext.border,
                label = "silent_border"
            )
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (silentActive) ext.alert.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, silentBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .combinedClickable(
                        onClick = {
                            tick()
                            onToggleSilentMode()
                        },
                        onLongClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            showSilentTimerSheet = true
                        }
                    )
                    .testTag("home_silent_toggle")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (silentActive) ext.alert.copy(alpha = 0.2f)
                        else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.size(40.dp)
                    ) {
                        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (silentActive) Icons.Outlined.NotificationsOff
                                else Icons.Outlined.NotificationsActive,
                                contentDescription = if (silentActive) "Silent Mode active" else "Normal Mode active",
                                tint = if (silentActive) ext.alert else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (silentActive) "Silent Mode" else "Normal Mode",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (silentActive) ext.alert else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (silentActive) {
                                if (settings.silentUntilMillis > 0L) {
                                    "Until ${formatClock(settings.silentUntilMillis)} · Find Me still rings"
                                } else {
                                    "Phone & ${AppConstants.APP_NAME} muted · Find Me still rings"
                                }
                            } else {
                                "Tap to mute phone & ${AppConstants.APP_NAME} · Hold for timer"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    StatusBadge(
                        text = if (silentActive) "SILENT" else "TIMER",
                        color = if (silentActive) ext.alert else MaterialTheme.colorScheme.primary
                    )
                }
            }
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
                                val hasPin = settings.lastSeenLat != null && settings.lastSeenLon != null
                                val accuracy = settings.lastSeenAccuracyMeters
                                val isApprox = accuracy != null && accuracy > 100f
                                Text(
                                    text = when {
                                        hasPin && settings.lastSeenMillis > 0L ->
                                            "Last disconnected ${formatTime(settings.lastSeenMillis)}"
                                        settings.lastConnectedMillis > 0L ->
                                            "Last connected ${formatTime(settings.lastConnectedMillis)}"
                                        else ->
                                            "No previous connection yet"
                                    },
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (hasPin) {
                                        val coords = String.format(
                                            Locale.US,
                                            "%.5f, %.5f",
                                            settings.lastSeenLat,
                                            settings.lastSeenLon
                                        )
                                        val accLabel = accuracy?.let { " · ${formatAccuracy(it)}" } ?: ""
                                        "$coords$accLabel"
                                    } else {
                                        "Last-seen pin saves on disconnect with Location"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hasPin && isApprox) ext.warning else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (hasPin && isApprox) {
                                    Text(
                                        text = "Enable Precise Location for street-level pins",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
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

    if (showSilentTimerSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val presets = listOf(
            30L * 60_000L to "30 min",
            60L * 60_000L to "1 hour",
            2L * 60L * 60_000L to "2 hours",
            4L * 60L * 60_000L to "4 hours",
            0L to "Until I turn off"
        )
        ModalBottomSheet(
            onDismissRequest = { showSilentTimerSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Silent Mode Timer",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Mutes both phone ringer and ${AppConstants.APP_NAME} alerts. Find Me / Find Keys always rings, even in Silent Mode.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                presets.forEach { (durationMs, label) ->
                    OutlinedButton(
                        onClick = {
                            showSilentTimerSheet = false
                            tick()
                            onEnableSilentFor(durationMs, label)
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text(label, style = MaterialTheme.typography.titleMedium)
                    }
                }
                if (silentActive) {
                    TextButton(
                        onClick = {
                            showSilentTimerSheet = false
                            tick()
                            onToggleSilentMode()
                        },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text("Turn off Silent Mode now", color = ext.connected)
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun WeatherStripCard(
    weather: WeatherState,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalKeychainColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.border),
        modifier = modifier.heightIn(min = 76.dp)
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.WbSunny,
                contentDescription = "Weather",
                tint = ext.warning,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (weather.lastUpdatedMillis > 0L) "${weather.tempC}C · ${weather.city}" else "${weather.city}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (weather.isLoading) "Updating..." else if (weather.lastUpdatedMillis > 0L) weather.condition else "Tap refresh to sync",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onRefresh,
                enabled = !weather.isLoading,
                modifier = Modifier.testTag("home_weather_refresh_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = "Refresh weather",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun MusicStripCard(
    nowPlaying: NowPlayingState,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalKeychainColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.border),
        modifier = modifier.heightIn(min = 76.dp)
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 2.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = nowPlaying.title.ifBlank { "Nothing playing" },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = nowPlaying.artist.ifBlank { "Media ready" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onToggle,
                modifier = Modifier.testTag("home_music_toggle_button")
            ) {
                Icon(
                    imageVector = if (nowPlaying.playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    contentDescription = if (nowPlaying.playing) "Pause" else "Play",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = onNext,
                modifier = Modifier.testTag("home_music_next_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.SkipNext,
                    contentDescription = "Next track",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

private fun formatClock(millis: Long): String {
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(millis))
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

private fun batteryIcon(percent: Int): ImageVector = when {
    percent <= 15 -> Icons.Rounded.BatteryAlert
    percent <= 30 -> Icons.Rounded.Battery2Bar
    percent <= 55 -> Icons.Rounded.Battery4Bar
    percent <= 80 -> Icons.Rounded.Battery6Bar
    else -> Icons.Rounded.BatteryFull
}

private fun formatAccuracy(meters: Float): String {
    return if (meters <= 100f) {
        "±${meters.roundToInt()}m"
    } else if (meters < 1000f) {
        "~${meters.roundToInt()}m (Approx)"
    } else {
        "~${String.format(Locale.US, "%.1f", meters / 1000f)} km (Approx)"
    }
}

private fun formatTime(millis: Long): String {
    return SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(millis))
}
