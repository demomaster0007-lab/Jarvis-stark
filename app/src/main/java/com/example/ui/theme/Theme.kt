package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private fun schemeForHudTheme(hudTheme: String) = when (hudTheme.uppercase()) {
    "CYAN" -> darkColorScheme(
        primary = Color(0xFF00E5FF),
        onPrimary = JarvisVoid,
        primaryContainer = Color(0xFF0A2E3D),
        onPrimaryContainer = JarvisArcWhite,
        secondary = Color(0xFF8BE9FD),
        onSecondary = JarvisVoid,
        secondaryContainer = JarvisSurfaceHigh,
        onSecondaryContainer = JarvisTextPrimary,
        tertiary = JarvisEmerald,
        onTertiary = JarvisVoid,
        background = JarvisVoid,
        onBackground = JarvisTextPrimary,
        surface = JarvisObsidian,
        onSurface = JarvisTextPrimary,
        surfaceVariant = JarvisGraphite,
        onSurfaceVariant = JarvisTextSecondary,
        outline = Color(0x3600E5FF),
        outlineVariant = Color(0x9900E5FF),
        error = JarvisCoral,
        onError = JarvisVoid
    )
    "CRIMSON" -> darkColorScheme(
        primary = UltronCrimson,
        onPrimary = JarvisVoid,
        primaryContainer = Color(0xFF3A0B14),
        onPrimaryContainer = JarvisArcWhite,
        secondary = Color(0xFFFF8A95),
        onSecondary = JarvisVoid,
        secondaryContainer = JarvisSurfaceHigh,
        onSecondaryContainer = JarvisTextPrimary,
        tertiary = JarvisAmber,
        onTertiary = JarvisVoid,
        background = JarvisVoid,
        onBackground = JarvisTextPrimary,
        surface = JarvisObsidian,
        onSurface = JarvisTextPrimary,
        surfaceVariant = JarvisGraphite,
        onSurfaceVariant = JarvisTextSecondary,
        outline = Color(0x36FF3B4E),
        outlineVariant = Color(0x99FF3B4E),
        error = JarvisCoral,
        onError = JarvisVoid
    )
    "EMERALD" -> darkColorScheme(
        primary = JarvisEmerald,
        onPrimary = JarvisVoid,
        primaryContainer = Color(0xFF073228),
        onPrimaryContainer = JarvisArcWhite,
        secondary = Color(0xFF7AF5D2),
        onSecondary = JarvisVoid,
        secondaryContainer = JarvisSurfaceHigh,
        onSecondaryContainer = JarvisTextPrimary,
        tertiary = JarvisElectricBlue,
        onTertiary = JarvisVoid,
        background = JarvisVoid,
        onBackground = JarvisTextPrimary,
        surface = JarvisObsidian,
        onSurface = JarvisTextPrimary,
        surfaceVariant = JarvisGraphite,
        onSurfaceVariant = JarvisTextSecondary,
        outline = Color(0x3600E6A8),
        outlineVariant = Color(0x9900E6A8),
        error = JarvisCoral,
        onError = JarvisVoid
    )
    else -> darkColorScheme(
        primary = JarvisCyan,
        onPrimary = JarvisVoid,
        primaryContainer = Color(0xFF3D2708),
        onPrimaryContainer = JarvisArcWhite,
        secondary = JarvisIce,
        onSecondary = JarvisVoid,
        secondaryContainer = JarvisSurfaceHigh,
        onSecondaryContainer = JarvisTextPrimary,
        tertiary = JarvisEmerald,
        onTertiary = JarvisVoid,
        background = JarvisVoid,
        onBackground = JarvisTextPrimary,
        surface = JarvisObsidian,
        onSurface = JarvisTextPrimary,
        surfaceVariant = JarvisGraphite,
        onSurfaceVariant = JarvisTextSecondary,
        outline = JarvisBorderSubtle,
        outlineVariant = JarvisBorderBright,
        error = JarvisCoral,
        onError = JarvisVoid
    )
}

private val JarvisShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun JarvisTheme(
    hudTheme: String = "AMBER",
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = schemeForHudTheme(hudTheme),
        typography = JarvisTypography,
        shapes = JarvisShapes,
        content = content
    )
}
