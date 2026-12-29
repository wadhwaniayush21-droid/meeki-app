package com.example.ui.screens.main

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GpsFixed
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Nfc
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PhoneInTalk
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.AppConstants
import com.example.core.BleProtocol
import com.example.core.KeychainMode
import com.example.core.KeychainSettings
import com.example.core.NowPlayingState
import com.example.core.ReminderItem
import com.example.core.TelemetryState
import com.example.core.WeatherState
import com.example.ui.components.HardwareCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LocalKeychainColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeaturesScreen(
    telemetry: TelemetryState,
    settings: KeychainSettings,
    weather: WeatherState,
    nowPlaying: NowPlayingState,
    onAutoSyncWeatherChange: (Boolean) -> Unit,
    onFetchWeatherCity: (String) -> Unit,
    onFetchWeatherGps: () -> Unit,
    onPushManualWeather: (String, Int, String) -> Unit,
    onSyncTimeNow: () -> Unit,
    onMusicToggle: () -> Unit,
    onMusicNext: () -> Unit,
    onMusicPrev: () -> Unit,
    onPushMusicNow: (Boolean, String, String) -> Unit,
    onAutoSyncMusicChange: (Boolean) -> Unit,
    onMediaKeyFallbackChange: (Boolean) -> Unit,
    onSendMessage: (String, String) -> Unit,
    onTestCall: (String, String) -> Unit,
    onEndCall: () -> Unit,
    onTogglePackage: (String, Boolean) -> Unit,
    onUpdateQuietHours: (Boolean, Int, Int) -> Unit,
    onSendInstantReminder: (String) -> Unit,
    onScheduleReminder: (String, Long) -> Unit,
    onDeleteReminder: (ReminderItem) -> Unit,
    onOpenFocusMode: () -> Unit,
    onSaveOwnerPhone: (String) -> Unit,
    onFindKeychain: () -> Unit,
    onOpenTapTag: () -> Unit
) {
    val ext = LocalKeychainColors.current

    var cityInput by remember(settings.weatherCity) { mutableStateOf(settings.weatherCity) }
    var manualTemp by remember(weather.tempC) { mutableStateOf(weather.tempC.toString()) }
    var manualCond by remember(weather.condition) { mutableStateOf(weather.condition) }

    var msgSender by remember { mutableStateOf("Alex") }
    var msgBody by remember { mutableStateOf("") }
    var callName by remember { mutableStateOf("Mom") }
    var callNumber by remember { mutableStateOf("+919876543210") }

    var reminderText by remember { mutableStateOf("") }
    var reminderDelayMin by remember { mutableIntStateOf(15) }

    var ownerPhone by remember(settings.emergencyPhone) { mutableStateOf(settings.emergencyPhone) }

    val msgPreview = BleProtocol.messageCommand(msgSender, msgBody)
    val msgBytes = BleProtocol.byteCount(msgPreview)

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
                    text = "Features",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Sync weather, music, alerts, reminders, and lost-mode info.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 0. Back-of-meeki NFC Tap Tag Studio
        item {
            HardwareCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) {
                SectionHeader(
                    title = "Tap Tag Studio (NFC)",
                    subtitle = "Customize the NFC sticker on the back of ${AppConstants.APP_NAME}",
                    trailing = {
                        StatusBadge("NFC", MaterialTheme.colorScheme.primary)
                    }
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Write a Web Link, UPI ID, Phone Call, Quick Note, or Contact Card — no app needed for whoever taps it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onOpenTapTag,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("open_tap_tag_button")
                ) {
                    Icon(Icons.Outlined.Nfc, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Open Tap Tag Studio")
                }
            }
        }

        // 1. Time & Live Weather Sync
        item {
            HardwareCard {
                SectionHeader(
                    title = "Time & Weather Sync",
                    subtitle = "${weather.city}  ·  ${weather.tempC}C  ·  ${weather.condition}",
                    trailing = {
                        IconButton(onClick = onSyncTimeNow, modifier = Modifier.testTag("sync_clock_button")) {
                            Icon(Icons.Outlined.Schedule, contentDescription = "Sync clock now", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Auto-sync every 30 min & on HELLO",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Switch(
                        checked = settings.autoSyncWeather,
                        onCheckedChange = onAutoSyncWeatherChange,
                        modifier = Modifier.testTag("auto_sync_weather_switch")
                    )
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = cityInput,
                    onValueChange = { cityInput = it },
                    label = { Text("City") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("weather_city_input")
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onFetchWeatherCity(cityInput) },
                        enabled = !weather.isLoading,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("fetch_weather_button")
                    ) {
                        if (weather.isLoading) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            Icon(Icons.Outlined.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Fetch Live")
                        }
                    }
                    OutlinedButton(
                        onClick = onFetchWeatherGps,
                        enabled = !weather.isLoading,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("fetch_weather_gps_button")
                    ) {
                        Icon(Icons.Outlined.GpsFixed, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("GPS")
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = manualTemp,
                        onValueChange = { manualTemp = it.filter { ch -> ch.isDigit() || ch == '-' }.take(4) },
                        label = { Text("Temp C") },
                        singleLine = true,
                        modifier = Modifier.weight(0.4f)
                    )
                    OutlinedTextField(
                        value = manualCond,
                        onValueChange = { manualCond = it.take(18) },
                        label = { Text("Condition") },
                        singleLine = true,
                        modifier = Modifier.weight(0.6f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        onPushManualWeather(
                            cityInput,
                            manualTemp.toIntOrNull() ?: weather.tempC,
                            manualCond
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("push_manual_weather_button")
                ) {
                    Text("Push Weather Now (ASCII safe)")
                }
                if (weather.error != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = weather.error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.alert
                    )
                }
            }
        }

        // 2. Music Controller & Now Playing
        item {
            HardwareCard {
                SectionHeader(
                    title = "Music Controller",
                    subtitle = if (nowPlaying.sourceApp.isNotBlank()) "Source: ${nowPlaying.sourceApp}" else "Spotify, YouTube, YouTube Music",
                    trailing = {
                        StatusBadge(
                            text = if (nowPlaying.playing) "PLAYING" else "PAUSED",
                            color = if (nowPlaying.playing) ext.connected else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MusicNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = nowPlaying.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = nowPlaying.artist,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onMusicPrev, modifier = Modifier.testTag("music_prev_button")) {
                        Icon(Icons.Outlined.SkipPrevious, contentDescription = "Previous track")
                    }
                    Button(
                        onClick = onMusicToggle,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("music_play_pause_button")
                    ) {
                        Icon(
                            imageVector = if (nowPlaying.playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = if (nowPlaying.playing) "Pause" else "Play"
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (nowPlaying.playing) "Pause" else "Play")
                    }
                    IconButton(onClick = onMusicNext, modifier = Modifier.testTag("music_next_button")) {
                        Icon(Icons.Outlined.SkipNext, contentDescription = "Next track")
                    }
                }
                OutlinedButton(
                    onClick = { onPushMusicNow(nowPlaying.playing, nowPlaying.title, nowPlaying.artist) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("push_music_button")
                ) {
                    Text("Push Track to OLED")
                }
                Spacer(Modifier.height(8.dp))
                ToggleRow(
                    title = "Auto-sync song title & artist",
                    checked = settings.autoSyncMusic,
                    onCheckedChange = onAutoSyncMusicChange
                )
                ToggleRow(
                    title = "App media-key fallback",
                    subtitle = "Leave OFF when Bluetooth HID remote is paired to avoid double-toggling Play/Pause.",
                    checked = settings.mediaKeyFallback,
                    onCheckedChange = onMediaKeyFallbackChange
                )
            }
        }

        // 3. Quick Message, Call Tester, App Filters & Quiet Hours
        item {
            HardwareCard {
                SectionHeader(
                    title = "Messages & Call Tester",
                    subtitle = "Send live alerts or preview incoming calls on OLED"
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = msgSender,
                    onValueChange = { msgSender = it.take(32) },
                    label = { Text("Sender") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = msgBody,
                    onValueChange = { msgBody = it.take(120) },
                    label = { Text("Message text") },
                    supportingText = {
                        Text(
                            text = "$msgBytes/${AppConstants.BLE_MAX_PACKET_BYTES}B (ASCII)",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (msgBytes > AppConstants.BLE_MAX_PACKET_BYTES - 10) ext.warning
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    modifier = Modifier.fillMaxWidth().testTag("msg_body_input")
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("On my way", "Call me back", "Busy right now").forEach { preset ->
                        AssistChip(
                            onClick = { msgBody = preset },
                            label = { Text(preset) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        onSendMessage(msgSender, msgBody)
                        msgBody = ""
                    },
                    enabled = msgBody.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("send_msg_button")
                ) {
                    Icon(Icons.Outlined.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Send to OLED")
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp), color = ext.border)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = callName,
                        onValueChange = { callName = it.take(30) },
                        label = { Text("Caller") },
                        singleLine = true,
                        modifier = Modifier.weight(0.5f)
                    )
                    OutlinedTextField(
                        value = callNumber,
                        onValueChange = { callNumber = it.take(20) },
                        label = { Text("Number") },
                        singleLine = true,
                        modifier = Modifier.weight(0.5f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onTestCall(callName, callNumber) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("test_call_button")
                    ) {
                        Icon(Icons.Outlined.PhoneInTalk, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Test Call")
                    }
                    OutlinedButton(
                        onClick = onEndCall,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("end_call_button")
                    ) {
                        Icon(Icons.Outlined.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Call End")
                    }
                }
                if (telemetry.callBannerText != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = telemetry.callBannerText,
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.warning
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp), color = ext.border)

                Text(
                    text = "App Notification Mirroring",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(6.dp))
                AppConstants.DEFAULT_MIRRORED_APPS.forEach { app ->
                    val checked = settings.enabledPackages.contains(app.packageName)
                    ToggleRow(
                        title = app.label,
                        subtitle = app.category,
                        checked = checked,
                        onCheckedChange = { onTogglePackage(app.packageName, it) }
                    )
                }

                Spacer(Modifier.height(8.dp))
                ToggleRow(
                    title = "Quiet Hours",
                    subtitle = "${formatMinutes(settings.quietStartMinutes)} – ${formatMinutes(settings.quietEndMinutes)}",
                    checked = settings.quietHoursEnabled,
                    onCheckedChange = { enabled ->
                        onUpdateQuietHours(enabled, settings.quietStartMinutes, settings.quietEndMinutes)
                    }
                )
                if (settings.quietHoursEnabled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val nextStart = (settings.quietStartMinutes + 60) % 1440
                                onUpdateQuietHours(true, nextStart, settings.quietEndMinutes)
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Start +1h") }
                        OutlinedButton(
                            onClick = {
                                val nextEnd = (settings.quietEndMinutes + 60) % 1440
                                onUpdateQuietHours(true, settings.quietStartMinutes, nextEnd)
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("End +1h") }
                    }
                }
            }
        }

        // 4. Reminders
        item {
            HardwareCard {
                SectionHeader(
                    title = "Reminders",
                    subtitle = "Send immediately or schedule via AlarmManager"
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = reminderText,
                    onValueChange = { reminderText = it.take(100) },
                    label = { Text("Reminder text") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("reminder_input")
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 15, 30, 60).forEach { min ->
                        AssistChip(
                            onClick = { reminderDelayMin = min },
                            label = { Text("In ${min}m") },
                            border = if (reminderDelayMin == min) {
                                BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                            } else null
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            onSendInstantReminder(reminderText)
                            reminderText = ""
                        },
                        enabled = reminderText.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("send_reminder_now_button")
                    ) {
                        Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Send Now")
                    }
                    Button(
                        onClick = {
                            onScheduleReminder(
                                reminderText,
                                System.currentTimeMillis() + reminderDelayMin * 60_000L
                            )
                            reminderText = ""
                        },
                        enabled = reminderText.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("schedule_reminder_button")
                    ) {
                        Icon(Icons.Outlined.Alarm, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Schedule")
                    }
                }
                if (settings.reminders.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    settings.reminders.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.text,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (item.fired) MaterialTheme.colorScheme.onSurfaceVariant
                                    else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${formatDueTime(item.triggerAtMillis)}${if (item.fired) " · Sent" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onDeleteReminder(item) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete reminder")
                            }
                        }
                    }
                }
            }
        }

        // 5. Focus (Pomodoro) Remote
        item {
            HardwareCard {
                SectionHeader(
                    title = "Focus Remote",
                    subtitle = "Synced Pomodoro sessions: ${maxOf(telemetry.focusSessions, settings.focusSessions)}",
                    trailing = {
                        StatusBadge("MODE:${KeychainMode.FOCUS.index}", MaterialTheme.colorScheme.primary)
                    }
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Tip: Turn on Android Do Not Disturb while focusing so your phone stays as quiet as your keychain.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onOpenFocusMode,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("open_focus_mode_button")
                ) {
                    Icon(Icons.Outlined.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open Focus Mode on ${AppConstants.APP_NAME}")
                }
            }
        }

        // 6. Lost & Found (Owner Info)
        item {
            HardwareCard {
                SectionHeader(
                    title = "Lost & Found",
                    subtitle = "Saved locally and pushed to keychain NVS via CMD:PHONE"
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = ownerPhone,
                    onValueChange = { ownerPhone = it.take(32) },
                    label = { Text("Emergency Phone (e.g. +91...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("owner_phone_input")
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onSaveOwnerPhone(ownerPhone) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("save_owner_phone_button")
                    ) {
                        Text("Save & Push")
                    }
                    Button(
                        onClick = onFindKeychain,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (telemetry.findActive) ext.alert else MaterialTheme.colorScheme.primary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("lost_find_button")
                    ) {
                        Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (telemetry.findActive) "Stop Buzz" else "Find My ${AppConstants.APP_NAME}")
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun formatMinutes(minutes: Int): String {
    val h = (minutes / 60) % 24
    val m = minutes % 60
    return String.format(Locale.US, "%02d:%02d", h, m)
}

private fun formatDueTime(millis: Long): String {
    return SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(millis))
}
