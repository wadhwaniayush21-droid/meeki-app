package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AppConstants
import com.example.core.ConnectionStatus
import com.example.ui.theme.LocalKeychainColors

/**
 * Dreamy midnight-plum radial halo backdrop with gentle lavender 4-point sparkles
 * echoing the companion mascot art.
 */
@Composable
fun AmbientGlowBackground(
    modifier: Modifier = Modifier,
    showSparkles: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val bg = MaterialTheme.colorScheme.background
    val ext = LocalKeychainColors.current
    val sparkleColor = ext.blush

    val twinkle = if (showSparkles) {
        val infinite = rememberInfiniteTransition(label = "bg_sparkles")
        infinite.animateFloat(
            initialValue = 0.25f,
            targetValue = 0.85f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2800, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "sparkle_alpha"
        ).value
    } else 0f

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
            .drawBehind {
                val glowRadius = size.maxDimension * 0.62f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            ext.glowCore.copy(alpha = if (ext.isDark) 0.42f else 0.35f),
                            ext.glowSoft.copy(alpha = if (ext.isDark) 0.18f else 0.16f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.12f),
                        radius = glowRadius
                    ),
                    radius = glowRadius,
                    center = Offset(size.width * 0.5f, size.height * 0.12f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            ext.glowCore.copy(alpha = if (ext.isDark) 0.22f else 0.18f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.90f, size.height * 0.85f),
                        radius = size.maxDimension * 0.45f
                    ),
                    radius = size.maxDimension * 0.45f,
                    center = Offset(size.width * 0.90f, size.height * 0.85f)
                )

                if (showSparkles) {
                    drawTinyStar(
                        cx = size.width * 0.14f,
                        cy = size.height * 0.14f,
                        r = 10f,
                        color = sparkleColor.copy(alpha = twinkle * 0.65f)
                    )
                    drawTinyStar(
                        cx = size.width * 0.86f,
                        cy = size.height * 0.18f,
                        r = 13f,
                        color = sparkleColor.copy(alpha = (1.1f - twinkle) * 0.70f)
                    )
                    drawTinyStar(
                        cx = size.width * 0.82f,
                        cy = size.height * 0.56f,
                        r = 8f,
                        color = sparkleColor.copy(alpha = twinkle * 0.45f)
                    )
                }
            },
        content = content
    )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTinyStar(
    cx: Float,
    cy: Float,
    r: Float,
    color: Color
) {
    val inner = r * 0.28f
    val path = Path().apply {
        moveTo(cx, cy - r)
        lineTo(cx + inner, cy - inner)
        lineTo(cx + r, cy)
        lineTo(cx + inner, cy + inner)
        lineTo(cx, cy + r)
        lineTo(cx - inner, cy + inner)
        lineTo(cx - r, cy)
        lineTo(cx - inner, cy - inner)
        close()
    }
    drawPath(path, color = color)
}

/** Circular mascot emblem using the user's plush violet companion art inside a glowing rim. */
@Composable
fun MascotBadge(
    size: Dp,
    modifier: Modifier = Modifier,
    ringWidth: Dp = 2.dp
) {
    val primary = MaterialTheme.colorScheme.primary
    val blush = LocalKeychainColors.current.blush

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .border(
                width = ringWidth,
                brush = Brush.linearGradient(listOf(primary, blush, primary.copy(alpha = 0.7f))),
                shape = CircleShape
            )
            .padding(ringWidth)
            .clip(CircleShape)
    ) {
        Image(
            painter = painterResource(id = R.drawable.mascot_badge),
            contentDescription = "${AppConstants.APP_NAME} companion mascot",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun HardwareCard(
    modifier: Modifier = Modifier,
    borderColor: Color = LocalKeychainColors.current.border,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = LocalKeychainColors.current.isDark
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .let { if (onClick != null) it.clickable(onClick = onClick) else it },
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.90f else 0.96f),
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            content = content
        )
    }
}

@Composable
fun ConnectionPill(
    status: ConnectionStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalKeychainColors.current
    val (label, dotColor) = when (status) {
        ConnectionStatus.CONNECTED -> "Connected" to ext.connected
        ConnectionStatus.DEMO -> "Demo" to MaterialTheme.colorScheme.primary
        ConnectionStatus.CONNECTING -> "Connecting" to ext.warning
        ConnectionStatus.RECONNECTING -> "Reconnecting" to ext.warning
        ConnectionStatus.SCANNING -> "Scanning" to MaterialTheme.colorScheme.primary
        ConnectionStatus.DISCONNECTED -> "Offline" to ext.alert
    }
    val animatedDot by animateColorAsState(dotColor, label = "status_dot")

    Surface(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag("connection_pill"),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        border = BorderStroke(1.2.dp, animatedDot.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(animatedDot)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun TelemetryChip(
    label: String,
    value: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    active: Boolean = false,
    modifier: Modifier = Modifier
) {
    val ext = LocalKeychainColors.current
    val borderColor = if (active) tint.copy(alpha = 0.55f) else ext.border
    val bgColor = if (active) tint.copy(alpha = 0.14f) else ext.surfaceElevated

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = tint
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

@Composable
fun SignalBars(rssi: Int, modifier: Modifier = Modifier) {
    val bars = when {
        rssi >= -55 -> 4
        rssi >= -68 -> 3
        rssi >= -80 -> 2
        else -> 1
    }
    val activeColor = when (bars) {
        4, 3 -> LocalKeychainColors.current.connected
        2 -> LocalKeychainColors.current.warning
        else -> LocalKeychainColors.current.alert
    }
    val inactiveColor = LocalKeychainColors.current.border

    Canvas(modifier = modifier.size(width = 20.dp, height = 16.dp)) {
        val barWidth = size.width / 5.5f
        val gap = (size.width - barWidth * 4) / 3f
        for (i in 0 until 4) {
            val hFraction = 0.3f + i * 0.23f
            val h = size.height * hFraction
            val left = i * (barWidth + gap)
            drawRoundRect(
                color = if (i < bars) activeColor else inactiveColor,
                topLeft = Offset(left, size.height - h),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(3f, 3f)
            )
        }
    }
}

@Composable
fun StatusBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = color
        )
    }
}
