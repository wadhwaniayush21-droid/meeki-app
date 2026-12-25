package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class KeychainExtendedColors(
    val border: Color,
    val connected: Color,
    val warning: Color,
    val alert: Color,
    val surfaceElevated: Color,
    val glowCore: Color,
    val glowSoft: Color,
    val blush: Color,
    val isDark: Boolean
)

val LocalKeychainColors = staticCompositionLocalOf {
    KeychainExtendedColors(
        border = ObsidianBorder,
        connected = ConnectedGreen,
        warning = WarningAmber,
        alert = AlertCoral,
        surfaceElevated = ObsidianSurfaceElevated,
        glowCore = VioletGlowCore,
        glowSoft = VioletGlowSoft,
        blush = SoftBlushPink,
        isDark = true
    )
}

private val DarkColors = darkColorScheme(
    primary = ElectricAccent,
    onPrimary = Color(0xFF1A0836),
    primaryContainer = ElectricAccentDim,
    onPrimaryContainer = Color(0xFFF1E6FF),
    secondary = ConnectedGreen,
    onSecondary = Color(0xFF04261B),
    tertiary = WarningAmber,
    onTertiary = Color(0xFF2B1C00),
    error = AlertCoral,
    onError = Color(0xFF2C060F),
    background = ObsidianBackground,
    onBackground = OffWhiteText,
    surface = ObsidianSurface,
    onSurface = OffWhiteText,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = MutedText,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorder
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF8348F5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEBDDFF),
    onPrimaryContainer = Color(0xFF2D0D68),
    secondary = Color(0xFF0D9468),
    onSecondary = Color.White,
    tertiary = Color(0xFFB47800),
    onTertiary = Color.White,
    error = Color(0xFFDC2650),
    onError = Color.White,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = LightTextMuted,
    outline = LightBorder,
    outlineVariant = LightBorder
)

val KeychainShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun KeychainTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val extended = if (darkTheme) {
        KeychainExtendedColors(
            border = ObsidianBorder,
            connected = ConnectedGreen,
            warning = WarningAmber,
            alert = AlertCoral,
            surfaceElevated = ObsidianSurfaceElevated,
            glowCore = VioletGlowCore,
            glowSoft = VioletGlowSoft,
            blush = SoftBlushPink,
            isDark = true
        )
    } else {
        KeychainExtendedColors(
            border = LightBorder,
            connected = Color(0xFF0D9468),
            warning = Color(0xFFB47800),
            alert = Color(0xFFDC2650),
            surfaceElevated = LightSurfaceElevated,
            glowCore = Color(0xFFD6BAFF),
            glowSoft = Color(0xFFEEE4FF),
            blush = Color(0xFFC27AFF),
            isDark = false
        )
    }

    CompositionLocalProvider(LocalKeychainColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = KeychainTypography,
            shapes = KeychainShapes,
            content = content
        )
    }
}
