package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorContainerCyan = androidx.compose.ui.graphics.Color(0xFF0A2E3D)

private val JarvisColorScheme = darkColorScheme(
    primary = JarvisCyan,
    onPrimary = JarvisVoid,
    primaryContainer = ColorContainerCyan,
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

private val JarvisShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun JarvisTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = JarvisColorScheme,
        typography = JarvisTypography,
        shapes = JarvisShapes,
        content = content
    )
}
