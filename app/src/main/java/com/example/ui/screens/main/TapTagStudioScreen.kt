package com.example.ui.screens.main

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.nfc.NfcAdapter
import android.nfc.Tag
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CurrencyRupee
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Nfc
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.TextSnippet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.AppConstants
import com.example.core.KeychainSettings
import com.example.core.NfcTagDraft
import com.example.core.NfcTagType
import com.example.nfc.NfcOpResult
import com.example.nfc.NfcTagManager
import com.example.ui.components.AmbientGlowBackground
import com.example.ui.components.HardwareCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LocalKeychainColors
import com.example.util.PermissionHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class NfcRadarMode { WRITE, INSPECT, CLEAR }

/**
 * Original meeki Tap Tag Studio UI for customizing the NFC sticker on the back of the keychain.
 * Framed as the back-shell twin of the Home OLED preview card, with a visual action carousel,
 * byte-capacity meter, quick presets, and an animated tap-radar bottom sheet.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TapTagStudioScreen(
    settings: KeychainSettings,
    onSaveDraft: (NfcTagDraft) -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val ext = LocalKeychainColors.current

    var nfcSupported by remember { mutableStateOf(PermissionHelper.isNfcSupported(context)) }
    var nfcEnabled by remember { mutableStateOf(PermissionHelper.isNfcEnabled(context)) }

    var draft by remember(settings.lastNfcDraft.lastWrittenMillis) {
        mutableStateOf(settings.lastNfcDraft)
    }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var previewDialogContent by remember { mutableStateOf<String?>(null) }

    var radarMode by remember { mutableStateOf<NfcRadarMode?>(null) }
    var radarStatusText by remember { mutableStateOf("") }
    var radarResult by remember { mutableStateOf<NfcOpResult?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                nfcSupported = PermissionHelper.isNfcSupported(context)
                nfcEnabled = PermissionHelper.isNfcEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Bind real foreground NFC Reader Mode strictly while the Radar sheet is open
    DisposableEffect(radarMode, activity, nfcSupported, nfcEnabled) {
        val mode = radarMode
        val adapter = if (nfcSupported && nfcEnabled) NfcAdapter.getDefaultAdapter(context) else null
        if (mode != null && activity != null && adapter != null) {
            val callback = NfcAdapter.ReaderCallback { tag: Tag ->
                scope.launch {
                    val op = withContext(Dispatchers.IO) {
                        when (mode) {
                            NfcRadarMode.WRITE -> {
                                val msg = NfcTagManager.encodeMessage(draft)
                                NfcTagManager.writeTag(tag, msg)
                            }
                            NfcRadarMode.INSPECT -> NfcTagManager.readTag(tag)
                            NfcRadarMode.CLEAR -> NfcTagManager.clearTag(tag)
                        }
                    }
                    radarResult = op
                    when (op) {
                        is NfcOpResult.WriteSuccess -> {
                            if (settings.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (mode == NfcRadarMode.WRITE) {
                                val saved = draft.copy(lastWrittenMillis = System.currentTimeMillis())
                                draft = saved
                                onSaveDraft(saved)
                                radarStatusText = if (op.verified) {
                                    "Saved & verified (${op.bytesWritten} B)!"
                                } else {
                                    "Saved to ${AppConstants.APP_NAME} (${op.bytesWritten} B)!"
                                }
                            } else {
                                radarStatusText = "Tap Tag cleared cleanly."
                            }
                        }
                        is NfcOpResult.ReadSuccess -> {
                            if (settings.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            radarStatusText = op.summary
                        }
                        is NfcOpResult.Error -> {
                            radarStatusText = op.message
                        }
                    }
                }
            }
            val flags = NfcAdapter.FLAG_READER_NFC_A or
                NfcAdapter.FLAG_READER_NFC_B or
                NfcAdapter.FLAG_READER_NFC_F or
                NfcAdapter.FLAG_READER_NFC_V
            try {
                adapter.enableReaderMode(activity, callback, flags, null)
            } catch (_: Exception) {
            }
            onDispose {
                try {
                    adapter.disableReaderMode(activity)
                } catch (_: Exception) {
                }
            }
        } else {
            onDispose { }
        }
    }

    val estimatedBytes = remember(draft) { NfcTagManager.estimateByteSize(draft) }
    val byteProgress = (estimatedBytes.toFloat() / AppConstants.NTAG213_USABLE_BYTES).coerceIn(0f, 1f)
    val overLimit = estimatedBytes > AppConstants.NTAG213_USABLE_BYTES
    val nearLimit = estimatedBytes > (AppConstants.NTAG213_USABLE_BYTES * 0.8f)

    fun tick() {
        if (settings.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun startRadar(mode: NfcRadarMode) {
        if (mode == NfcRadarMode.WRITE) {
            val err = NfcTagManager.validate(draft)
            validationError = err
            if (err != null) return
        }
        radarResult = null
        radarStatusText = when (mode) {
            NfcRadarMode.WRITE -> "Hold the top-back of your phone to the back of ${AppConstants.APP_NAME}..."
            NfcRadarMode.INSPECT -> "Hold your phone near ${AppConstants.APP_NAME} to inspect what's stored..."
            NfcRadarMode.CLEAR -> "Hold your phone near ${AppConstants.APP_NAME} to clear the Tap Tag..."
        }
        radarMode = mode
    }

    AmbientGlowBackground(showSparkles = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            // Top bar with original studio identity + Inspect / Clear tools
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("tap_tag_back_button")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back"
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tap Tag Studio",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Back-of-${AppConstants.APP_NAME} NFC customizer",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = {
                        tick()
                        startRadar(NfcRadarMode.INSPECT)
                    },
                    modifier = Modifier.testTag("tap_tag_inspect_button")
                ) {
                    Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Inspect")
                }
                IconButton(
                    onClick = {
                        tick()
                        showClearConfirm = true
                    },
                    modifier = Modifier.testTag("tap_tag_clear_button")
                ) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = "Clear Tap Tag",
                        tint = ext.alert
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .align(Alignment.CenterHorizontally),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // NFC availability status banner (when missing or turned off)
                if (!nfcSupported || !nfcEnabled) {
                    item {
                        HardwareCard(borderColor = ext.warning.copy(alpha = 0.55f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Nfc,
                                    contentDescription = null,
                                    tint = ext.warning,
                                    modifier = Modifier.size(24.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (!nfcSupported) "No NFC radio detected" else "NFC is turned off",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (!nfcSupported) {
                                            "You can still design, validate, and save your Tap Tag draft here."
                                        } else {
                                            "Turn on NFC to program or inspect the sticker on ${AppConstants.APP_NAME}."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (nfcSupported && !nfcEnabled) {
                                    OutlinedButton(
                                        onClick = { PermissionHelper.openNfcSettings(context) },
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Enable")
                                    }
                                }
                            }
                        }
                    }
                }

                // Hero Back-of-meeki Live Tag Preview Card
                item {
                    HardwareCard(
                        borderColor = if (overLimit) ext.alert.copy(alpha = 0.65f)
                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.48f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Nfc,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "BACK OF ${AppConstants.APP_NAME.uppercase(Locale.US)}  ·  PREVIEW",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusBadge(
                                text = draft.type.shortCode,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = ext.surfaceElevated,
                            border = BorderStroke(1.dp, ext.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = NfcTagManager.previewSummary(draft),
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Estimated NDEF size",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "$estimatedBytes / ${AppConstants.NTAG213_USABLE_BYTES} B (NTAG213)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = when {
                                                overLimit -> ext.alert
                                                nearLimit -> ext.warning
                                                else -> ext.connected
                                            }
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { byteProgress },
                                        color = when {
                                            overLimit -> ext.alert
                                            nearLimit -> ext.warning
                                            else -> MaterialTheme.colorScheme.primary
                                        },
                                        trackColor = ext.border.copy(alpha = 0.5f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                    )
                                }
                            }
                        }
                    }
                }

                // Original Action Carousel ("What happens on tap?")
                item {
                    SectionHeader(
                        title = "What happens on tap?",
                        subtitle = "Pick the action someone's phone runs when tapped to ${AppConstants.APP_NAME}."
                    )
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(NfcTagType.entries) { type ->
                            val selected = draft.type == type
                            val border by animateColorAsState(
                                if (selected) MaterialTheme.colorScheme.primary else ext.border,
                                label = "nfc_type_border"
                            )
                            Surface(
                                onClick = {
                                    tick()
                                    validationError = null
                                    draft = if (draft.type == type) draft else NfcTagDraft(
                                        type = type,
                                        lastWrittenMillis = draft.lastWrittenMillis
                                    )
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, border),
                                modifier = Modifier
                                    .width(122.dp)
                                    .heightIn(min = 84.dp)
                                    .testTag("nfc_type_${type.name.lowercase(Locale.US)}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = nfcTypeIcon(type),
                                        contentDescription = type.label,
                                        tint = if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = type.label,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = type.actionHint,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Guided Content & Quick Presets
                item {
                    HardwareCard {
                        SectionHeader(title = "Content & Quick Presets")
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AssistChip(
                                onClick = {
                                    tick()
                                    validationError = null
                                    draft = draft.copy(
                                        type = NfcTagType.LINK,
                                        primaryValue = "https://instagram.com/",
                                        secondaryValue = "",
                                        tertiaryValue = ""
                                    )
                                },
                                label = { Text("Instagram") }
                            )
                            AssistChip(
                                onClick = {
                                    tick()
                                    validationError = null
                                    draft = draft.copy(
                                        type = NfcTagType.PHONE,
                                        primaryValue = settings.emergencyPhone.ifBlank { "+91" },
                                        secondaryValue = "",
                                        tertiaryValue = ""
                                    )
                                },
                                label = { Text("Emergency #") }
                            )
                            AssistChip(
                                onClick = {
                                    tick()
                                    validationError = null
                                    val phonePart = settings.emergencyPhone.takeIf { it.isNotBlank() }?.let { " Call $it" } ?: ""
                                    draft = draft.copy(
                                        type = NfcTagType.NOTE,
                                        primaryValue = "If found, please return this ${AppConstants.APP_NAME}.$phonePart",
                                        secondaryValue = "",
                                        tertiaryValue = ""
                                    )
                                },
                                label = { Text("Lost Note") }
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        when (draft.type) {
                            NfcTagType.LINK -> {
                                OutlinedTextField(
                                    value = draft.primaryValue,
                                    onValueChange = {
                                        validationError = null
                                        draft = draft.copy(primaryValue = it.take(120))
                                    },
                                    label = { Text("Website or profile URL") },
                                    placeholder = { Text("instagram.com/yourhandle") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("nfc_primary_input")
                                )
                            }
                            NfcTagType.UPI -> {
                                OutlinedTextField(
                                    value = draft.primaryValue,
                                    onValueChange = {
                                        validationError = null
                                        draft = draft.copy(primaryValue = it.take(80))
                                    },
                                    label = { Text("UPI ID (e.g. name@okaxis)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("nfc_primary_input")
                                )
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = draft.secondaryValue,
                                    onValueChange = { draft = draft.copy(secondaryValue = it.take(40)) },
                                    label = { Text("Payee name (optional)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            NfcTagType.PHONE -> {
                                OutlinedTextField(
                                    value = draft.primaryValue,
                                    onValueChange = {
                                        validationError = null
                                        draft = draft.copy(primaryValue = it.take(24))
                                    },
                                    label = { Text("Phone number") },
                                    placeholder = { Text("+919876543210") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("nfc_primary_input")
                                )
                            }
                            NfcTagType.NOTE -> {
                                OutlinedTextField(
                                    value = draft.primaryValue,
                                    onValueChange = {
                                        validationError = null
                                        draft = draft.copy(primaryValue = it.take(120))
                                    },
                                    label = { Text("Message shown when tapped") },
                                    minLines = 2,
                                    maxLines = 4,
                                    modifier = Modifier.fillMaxWidth().testTag("nfc_primary_input")
                                )
                            }
                            NfcTagType.CONTACT -> {
                                OutlinedTextField(
                                    value = draft.primaryValue,
                                    onValueChange = {
                                        validationError = null
                                        draft = draft.copy(primaryValue = it.take(40))
                                    },
                                    label = { Text("Full name") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("nfc_primary_input")
                                )
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = draft.secondaryValue,
                                    onValueChange = { draft = draft.copy(secondaryValue = it.take(24)) },
                                    label = { Text("Phone number") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = draft.tertiaryValue,
                                    onValueChange = { draft = draft.copy(tertiaryValue = it.take(64)) },
                                    label = { Text("Email or link (optional)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        AnimatedVisibility(visible = validationError != null) {
                            Text(
                                text = validationError.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.alert,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }

                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    tick()
                                    val err = NfcTagManager.validate(draft)
                                    validationError = err
                                    if (err != null) return@OutlinedButton
                                    val intent = NfcTagManager.buildPreviewIntent(draft)
                                    if (intent != null) {
                                        try {
                                            context.startActivity(intent)
                                        } catch (_: Exception) {
                                            onShowMessage("No app available to preview this action")
                                        }
                                    } else {
                                        previewDialogContent = if (draft.type == NfcTagType.CONTACT) {
                                            NfcTagManager.buildVCard(
                                                draft.primaryValue,
                                                draft.secondaryValue,
                                                draft.tertiaryValue
                                            )
                                        } else {
                                            draft.primaryValue.trim()
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("nfc_test_preview_button")
                            ) {
                                Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Test")
                            }
                            Button(
                                onClick = {
                                    tick()
                                    startRadar(NfcRadarMode.WRITE)
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("nfc_program_button")
                            ) {
                                Icon(Icons.Outlined.Nfc, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Program Tap Tag")
                            }
                        }
                    }
                }

                // Last-written status & safety note
                item {
                    HardwareCard {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 2.dp).size(18.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = if (settings.lastNfcDraft.lastWrittenMillis > 0L) {
                                        "Last programmed ${formatTimestamp(settings.lastNfcDraft.lastWrittenMillis)}"
                                    } else {
                                        "Safety & privacy tip"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Anyone who taps the back of ${AppConstants.APP_NAME} can read public tag data, and nearby phones can update an unlocked sticker. For UPI tags, remind payers to confirm your payee name before paying.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    // Animated Tap Radar Bottom Sheet
    val activeRadarMode = radarMode
    if (activeRadarMode != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val pulse by rememberInfiniteTransition(label = "nfc_radar").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1500), RepeatMode.Restart),
            label = "nfc_pulse"
        )
        val primaryColor = MaterialTheme.colorScheme.primary
        val currentResult = radarResult

        ModalBottomSheet(
            onDismissRequest = { radarMode = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier.size(148.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = this.center
                        val maxR = size.minDimension / 2f
                        if (currentResult == null) {
                            listOf(0f, 0.33f, 0.66f).forEach { offset ->
                                val phase = (pulse + offset) % 1f
                                drawCircle(
                                    color = primaryColor.copy(alpha = (1f - phase) * 0.45f),
                                    radius = maxR * (0.28f + phase * 0.72f),
                                    center = center,
                                    style = Stroke(width = 3.dp.toPx())
                                )
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = when (currentResult) {
                            is NfcOpResult.WriteSuccess, is NfcOpResult.ReadSuccess -> ext.connected.copy(alpha = 0.2f)
                            is NfcOpResult.Error -> ext.alert.copy(alpha = 0.2f)
                            null -> MaterialTheme.colorScheme.primaryContainer
                        },
                        modifier = Modifier.size(72.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = when (currentResult) {
                                    is NfcOpResult.WriteSuccess, is NfcOpResult.ReadSuccess -> Icons.Outlined.CheckCircle
                                    is NfcOpResult.Error -> Icons.Outlined.Info
                                    null -> Icons.Outlined.Nfc
                                },
                                contentDescription = null,
                                tint = when (currentResult) {
                                    is NfcOpResult.WriteSuccess, is NfcOpResult.ReadSuccess -> ext.connected
                                    is NfcOpResult.Error -> ext.alert
                                    null -> MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                }

                Text(
                    text = when {
                        currentResult is NfcOpResult.WriteSuccess -> "All set!"
                        currentResult is NfcOpResult.ReadSuccess -> "Tag inspected"
                        currentResult is NfcOpResult.Error -> "Try again"
                        activeRadarMode == NfcRadarMode.WRITE -> "Ready to write"
                        activeRadarMode == NfcRadarMode.INSPECT -> "Ready to inspect"
                        else -> "Ready to clear"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = radarStatusText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (currentResult is NfcOpResult.ReadSuccess) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ext.surfaceElevated,
                        border = BorderStroke(1.dp, ext.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${currentResult.tagType}  ·  ${currentResult.bytesUsed}/${currentResult.maxBytes} B  ·  ${if (currentResult.isWritable) "Writable" else "Read-only"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (currentResult.rawPayload.isNotBlank()) {
                                Text(
                                    text = currentResult.rawPayload,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                if ((!nfcSupported || !nfcEnabled) && currentResult == null) {
                    OutlinedButton(
                        onClick = {
                            if (activeRadarMode == NfcRadarMode.WRITE) {
                                val saved = draft.copy(lastWrittenMillis = System.currentTimeMillis())
                                draft = saved
                                onSaveDraft(saved)
                                radarResult = NfcOpResult.WriteSuccess(
                                    bytesWritten = estimatedBytes,
                                    maxBytes = AppConstants.NTAG213_USABLE_BYTES,
                                    verified = true
                                )
                                radarStatusText = "Draft saved locally (simulated tap — no NFC radio active)."
                            } else if (activeRadarMode == NfcRadarMode.INSPECT) {
                                radarResult = NfcOpResult.ReadSuccess(
                                    summary = "Simulated preview of your saved draft",
                                    rawPayload = NfcTagManager.previewSummary(draft),
                                    tagType = "Simulated NTAG213",
                                    bytesUsed = estimatedBytes,
                                    maxBytes = AppConstants.NTAG213_USABLE_BYTES,
                                    isWritable = true
                                )
                                radarStatusText = "Simulated inspection"
                            } else {
                                radarResult = NfcOpResult.WriteSuccess(0, AppConstants.NTAG213_USABLE_BYTES, true)
                                radarStatusText = "Simulated tag clear complete."
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text("Simulate Tap")
                    }
                }

                Button(
                    onClick = { radarMode = null },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(if (currentResult != null) "Done" else "Cancel")
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear Tap Tag?") },
            text = { Text("This erases the NDEF link or note stored on the NFC sticker on the back of ${AppConstants.APP_NAME}.") },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirm = false
                        startRadar(NfcRadarMode.CLEAR)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.alert)
                ) {
                    Text("Clear Tag")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (previewDialogContent != null) {
        AlertDialog(
            onDismissRequest = { previewDialogContent = null },
            title = { Text(if (draft.type == NfcTagType.CONTACT) "Contact Card Preview" else "Tag Note Preview") },
            text = { Text(previewDialogContent.orEmpty()) },
            confirmButton = {
                Button(onClick = { previewDialogContent = null }) { Text("Close") }
            }
        )
    }
}

private fun nfcTypeIcon(type: NfcTagType): ImageVector = when (type) {
    NfcTagType.LINK -> Icons.Outlined.Link
    NfcTagType.UPI -> Icons.Outlined.CurrencyRupee
    NfcTagType.PHONE -> Icons.Outlined.Call
    NfcTagType.NOTE -> Icons.Outlined.TextSnippet
    NfcTagType.CONTACT -> Icons.Outlined.Badge
}

private fun formatTimestamp(millis: Long): String {
    return SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(millis))
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
