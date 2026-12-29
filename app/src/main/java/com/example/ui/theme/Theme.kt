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
    "JARVIS_BLUE" -> darkColorScheme(
        primary = Color(0xFF3DA5FF),
        onPrimary = JarvisVoid,
        primaryContainer = Color(0xFF0A2847),
        onPrimaryContainer = JarvisArcWhite,
        secondary = Color(0xFF7CE8FF),
        onSecondary = JarvisVoid,
        secondaryContainer = Color(0xFF102033),
        onSecondaryContainer = JarvisTextPrimary,
        tertiary = JarvisAmber,
        onTertiary = JarvisVoid,
        background = Color(0xFF020710),
        onBackground = JarvisTextPrimary,
        surface = Color(0xFF0B1626),
        onSurface = JarvisTextPrimary,
        surfaceVariant = Color(0xFF102033),
        onSurfaceVariant = JarvisTextSecondary,
        outline = Color(0x423DA5FF),
        outlineVariant = Color(0xB83DA5FF),
        error = UltronCrimson,
        onError = JarvisArcWhite
    )
    "IRON_GOLD" -> darkColorScheme(
        primary = Color(0xFFFFC145),
        onPrimary = JarvisVoid,
        primaryContainer = Color(0xFF3B120C),
        onPrimaryContainer = JarvisArcWhite,
        secondary = Color(0xFFE53935),
        onSecondary = JarvisArcWhite,
        secondaryContainer = Color(0xFF28100E),
        onSecondaryContainer = JarvisTextPrimary,
        tertiary = JarvisCyan,
        onTertiary = JarvisVoid,
        background = Color(0xFF090505),
        onBackground = JarvisTextPrimary,
        surface = Color(0xFF1B1010),
        onSurface = JarvisTextPrimary,
        surfaceVariant = Color(0xFF281715),
        onSurfaceVariant = Color(0xFFE3C8B8),
        outline = Color(0x42FFC145),
        outlineVariant = Color(0xB8FFC145),
        error = UltronCrimson,
        onError = JarvisArcWhite
    )
    "CYBERPUNK" -> darkColorScheme(
        primary = Color(0xFF00F0FF),
        onPrimary = JarvisVoid,
        primaryContainer = Color(0xFF290935),
        onPrimaryContainer = JarvisArcWhite,
        secondary = Color(0xFFFF2A85),
        onSecondary = JarvisArcWhite,
        secondaryContainer = Color(0xFF1C0F29),
        onSecondaryContainer = JarvisTextPrimary,
        tertiary = Color(0xFFFFE047),
        onTertiary = JarvisVoid,
        background = Color(0xFF06040D),
        onBackground = JarvisTextPrimary,
        surface = Color(0xFF120C21),
        onSurface = JarvisTextPrimary,
        surfaceVariant = Color(0xFF1B1330),
        onSurfaceVariant = Color(0xFFD0C2E6),
        outline = Color(0x42FF2A85),
        outlineVariant = Color(0xB800F0FF),
        error = Color(0xFFFF2A85),
        onError = JarvisArcWhite
    )
    "TITANIUM" -> darkColorScheme(
        primary = Color(0xFF8AA4BF),
        onPrimary = JarvisVoid,
        primaryContainer = Color(0xFF1D242C),
        onPrimaryContainer = JarvisArcWhite,
        secondary = Color(0xFF5CE1E6),
        onSecondary = JarvisVoid,
        secondaryContainer = Color(0xFF181D24),
        onSecondaryContainer = JarvisTextPrimary,
        tertiary = JarvisEmerald,
        onTertiary = JarvisVoid,
        background = Color(0xFF090B0E),
        onBackground = JarvisTextPrimary,
        surface = Color(0xFF14181D),
        onSurface = JarvisTextPrimary,
        surfaceVariant = Color(0xFF1E242B),
        onSurfaceVariant = Color(0xFFB5C0CB),
        outline = Color(0x428AA4BF),
        outlineVariant = Color(0xB88AA4BF),
        error = UltronCrimson,
        onError = JarvisArcWhite
    )
    "HOLO_SILVER" -> darkColorScheme(
        primary = Color(0xFFD8E9F7),
        onPrimary = JarvisVoid,
        primaryContainer = Color(0xFF1E2C38),
        onPrimaryContainer = JarvisArcWhite,
        secondary = Color(0xFF7FD8FF),
        onSecondary = JarvisVoid,
        secondaryContainer = Color(0xFF17222D),
        onSecondaryContainer = JarvisTextPrimary,
        tertiary = JarvisEmerald,
        onTertiary = JarvisVoid,
        background = Color(0xFF050A10),
        onBackground = JarvisTextPrimary,
        surface = Color(0xFF111A23),
        onSurface = JarvisTextPrimary,
        surfaceVariant = Color(0xFF192633),
        onSurfaceVariant = Color(0xFFC6D5E3),
        outline = Color(0x42D8E9F7),
        outlineVariant = Color(0xB8D8E9F7),
        error = UltronCrimson,
        onError = JarvisArcWhite
    )
    "MINIMAL_HUD" -> darkColorScheme(
        primary = Color(0xFFE6EDF5),
        onPrimary = JarvisVoid,
        primaryContainer = Color(0xFF1D2228),
        onPrimaryContainer = JarvisArcWhite,
        secondary = Color(0xFF6BA8C7),
        onSecondary = JarvisVoid,
        secondaryContainer = Color(0xFF171B20),
        onSecondaryContainer = JarvisTextPrimary,
        tertiary = JarvisEmerald,
        onTertiary = JarvisVoid,
        background = Color(0xFF080A0D),
        onBackground = JarvisTextPrimary,
        surface = Color(0xFF12151A),
        onSurface = JarvisTextPrimary,
        surfaceVariant = Color(0xFF1A1F26),
        onSurfaceVariant = Color(0xFFACB6C2),
        outline = Color(0x36FFFFFF),
        outlineVariant = Color(0x70FFFFFF),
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
