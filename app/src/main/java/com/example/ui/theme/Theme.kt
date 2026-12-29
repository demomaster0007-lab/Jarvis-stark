package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private fun schemeForHudTheme(hudTheme: String) = when (hudTheme.uppercase()) {
    "CRIMSON" -> darkColorScheme(
        primary = UltronCrimson,
        onPrimary = JarvisVoid,
        primaryContainer = Color(0xFF3A0912),
        onPrimaryContainer = JarvisArcWhite,
        secondary = JarvisCyan,
        onSecondary = JarvisVoid,
        secondaryContainer = JarvisSurfaceHigh,
        onSecondaryContainer = JarvisTextPrimary,
        tertiary = JarvisEmerald,
        onTertiary = JarvisVoid,
        background = JarvisVoid,
        onBackground = JarvisTextPrimary,
        surface = JarvisTitanium,
        onSurface = JarvisTextPrimary,
        surfaceVariant = JarvisTitanium,
        onSurfaceVariant = JarvisTextSecondary,
        outline = Color(0x42FF263D),
        outlineVariant = Color(0xB8FF263D),
        error = UltronCrimson,
        onError = JarvisArcWhite
    )
    "AMBER" -> darkColorScheme(
        primary = JarvisAmber,
        onPrimary = JarvisVoid,
        primaryContainer = Color(0xFF3B2608),
        onPrimaryContainer = JarvisArcWhite,
        secondary = JarvisCyan,
        onSecondary = JarvisVoid,
        secondaryContainer = JarvisSurfaceHigh,
        onSecondaryContainer = JarvisTextPrimary,
        tertiary = JarvisEmerald,
        onTertiary = JarvisVoid,
        background = JarvisVoid,
        onBackground = JarvisTextPrimary,
        surface = JarvisTitanium,
        onSurface = JarvisTextPrimary,
        surfaceVariant = JarvisTitanium,
        onSurfaceVariant = JarvisTextSecondary,
        outline = Color(0x42FFB74D),
        outlineVariant = Color(0xB8FFB74D),
        error = UltronCrimson,
        onError = JarvisArcWhite
    )
    "EMERALD" -> darkColorScheme(
        primary = JarvisEmerald,
        onPrimary = JarvisVoid,
        primaryContainer = Color(0xFF063227),
        onPrimaryContainer = JarvisArcWhite,
        secondary = JarvisCyan,
        onSecondary = JarvisVoid,
        secondaryContainer = JarvisSurfaceHigh,
        onSecondaryContainer = JarvisTextPrimary,
        tertiary = UltronCrimson,
        onTertiary = JarvisArcWhite,
        background = JarvisVoid,
        onBackground = JarvisTextPrimary,
        surface = JarvisTitanium,
        onSurface = JarvisTextPrimary,
        surfaceVariant = JarvisTitanium,
        onSurfaceVariant = JarvisTextSecondary,
        outline = Color(0x4200E6A8),
        outlineVariant = Color(0xB800E6A8),
        error = UltronCrimson,
        onError = JarvisArcWhite
    )
    else -> darkColorScheme( // Default "CYAN" ULTRON Signature Electric Cyan + Crimson + Titanium
        primary = JarvisCyan,
        onPrimary = JarvisVoid,
        primaryContainer = Color(0xFF082E3E),
        onPrimaryContainer = JarvisArcWhite,
        secondary = UltronCrimson,
        onSecondary = JarvisArcWhite,
        secondaryContainer = JarvisTitanium,
        onSecondaryContainer = JarvisTextPrimary,
        tertiary = JarvisEmerald,
        onTertiary = JarvisVoid,
        background = JarvisVoid,
        onBackground = JarvisTextPrimary,
        surface = JarvisTitanium,
        onSurface = JarvisTextPrimary,
        surfaceVariant = JarvisTitanium,
        onSurfaceVariant = JarvisTextSecondary,
        outline = JarvisBorderSubtle,
        outlineVariant = JarvisBorderBright,
        error = UltronCrimson,
        onError = JarvisArcWhite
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
    hudTheme: String = "CYAN",
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = schemeForHudTheme(hudTheme),
        typography = JarvisTypography,
        shapes = JarvisShapes,
        content = content
    )
}
