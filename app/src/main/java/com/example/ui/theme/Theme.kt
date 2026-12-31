package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val LocalUltronThemeSpec = compositionLocalOf { UltronThemeLibrary.ULTRON_SIGNATURE }

val LocalUltronThemeTokens = compositionLocalOf {
    val s = UltronThemeLibrary.ULTRON_SIGNATURE
    UltronThemeTokens(
        spec = s,
        primary = s.primaryColor,
        secondary = s.secondaryColor,
        accent = s.accentColor,
        background = s.backgroundColor,
        secondaryBg = s.secondaryBgColor,
        surface = s.surfaceColor,
        surfaceElevated = s.surfaceElevatedColor,
        textPrimary = s.textPrimaryColor,
        textSecondary = s.textSecondaryColor,
        textMuted = s.textMutedColor,
        border = s.borderColor,
        glow = s.glowColor,
        reactorCore = s.reactorCoreColor,
        reactorRing = s.reactorRingColor,
        isLight = s.isLightTheme,
        material = s.material,
        cornerRadius = s.cornerRadiusDp.dp,
        borderThickness = s.borderThicknessDp.dp,
        uiSpacing = s.uiSpacingDp.dp,
        shadowElevation = (s.shadowIntensity * 14f).dp,
        surfaceOpacity = s.surfaceOpacity,
        windowOpacity = s.windowTransparency,
        taskbarOpacity = s.taskbarOpacity,
        glowIntensity = s.glowIntensity,
        particleDensity = s.particleDensity,
        iconScale = s.iconScale
    )
}

private fun buildColorScheme(
    spec: UltronThemeSpec,
    primary: Color,
    secondary: Color,
    accent: Color,
    bg: Color,
    surface: Color,
    surfaceHigh: Color,
    textPrimary: Color,
    textSecondary: Color,
    border: Color
): ColorScheme {
    val onPrimary = UltronThemeSpec.ensureReadableOn(
        if (spec.isLightTheme) Color.White else Color(0xFF04080E),
        primary
    )
    val onSecondary = UltronThemeSpec.ensureReadableOn(
        if (spec.isLightTheme) Color.White else Color(0xFFF3F8FF),
        secondary
    )
    return if (spec.isLightTheme) {
        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = surfaceHigh,
            onPrimaryContainer = textPrimary,
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = surface,
            onSecondaryContainer = textPrimary,
            tertiary = accent,
            onTertiary = Color(0xFF0E1722),
            background = bg,
            onBackground = textPrimary,
            surface = surface,
            onSurface = textPrimary,
            surfaceVariant = surfaceHigh,
            onSurfaceVariant = textSecondary,
            outline = border,
            outlineVariant = primary.copy(alpha = 0.65f),
            error = Color(0xFFD32F2F),
            onError = Color.White
        )
    } else {
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primary.copy(alpha = 0.22f),
            onPrimaryContainer = textPrimary,
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = surfaceHigh,
            onSecondaryContainer = textPrimary,
            tertiary = accent,
            onTertiary = Color(0xFF04080E),
            background = bg,
            onBackground = textPrimary,
            surface = surface,
            onSurface = textPrimary,
            surfaceVariant = surfaceHigh,
            onSurfaceVariant = textSecondary,
            outline = border,
            outlineVariant = primary.copy(alpha = 0.72f),
            error = UltronCrimson,
            onError = Color.White
        )
    }
}

private fun buildScaledTypography(
    scale: Float,
    weightLevel: Int,
    fontId: String = "ULTRON_SCIFI"
): Typography {
    val s = scale.coerceIn(0.85f, 1.20f)
    val bodyWeight = when (weightLevel) {
        0 -> FontWeight.Light
        2 -> FontWeight.Medium
        else -> FontWeight.Normal
    }
    val headingWeight = when (weightLevel) {
        0 -> FontWeight.Medium
        2 -> FontWeight.Bold
        else -> FontWeight.SemiBold
    }
    val base = typographyForPreset(DesktopFontPreset.fromId(fontId))
    return base.copy(
        displayLarge = base.displayLarge.copy(fontSize = (base.displayLarge.fontSize.value * s).sp, fontWeight = headingWeight),
        displayMedium = base.displayMedium.copy(fontSize = (base.displayMedium.fontSize.value * s).sp, fontWeight = headingWeight),
        headlineLarge = base.headlineLarge.copy(fontSize = (base.headlineLarge.fontSize.value * s).sp, fontWeight = headingWeight),
        headlineMedium = base.headlineMedium.copy(fontSize = (base.headlineMedium.fontSize.value * s).sp, fontWeight = headingWeight),
        titleLarge = base.titleLarge.copy(fontSize = (base.titleLarge.fontSize.value * s).sp, fontWeight = headingWeight),
        titleMedium = base.titleMedium.copy(fontSize = (base.titleMedium.fontSize.value * s).sp, fontWeight = headingWeight),
        titleSmall = base.titleSmall.copy(fontSize = (base.titleSmall.fontSize.value * s).sp, fontWeight = headingWeight),
        bodyLarge = base.bodyLarge.copy(fontSize = (base.bodyLarge.fontSize.value * s).sp, fontWeight = bodyWeight),
        bodyMedium = base.bodyMedium.copy(fontSize = (base.bodyMedium.fontSize.value * s).sp, fontWeight = bodyWeight),
        bodySmall = base.bodySmall.copy(fontSize = (base.bodySmall.fontSize.value * s).sp, fontWeight = bodyWeight),
        labelLarge = base.labelLarge.copy(fontSize = (base.labelLarge.fontSize.value * s).sp, fontWeight = headingWeight),
        labelMedium = base.labelMedium.copy(fontSize = (base.labelMedium.fontSize.value * s).sp, fontWeight = bodyWeight),
        labelSmall = base.labelSmall.copy(fontSize = (base.labelSmall.fontSize.value * s).sp, fontWeight = bodyWeight)
    )
}

@Composable
fun JarvisTheme(
    hudTheme: String = "CYAN",
    themeSpec: UltronThemeSpec? = null,
    desktopFontId: String = "ULTRON_SCIFI",
    content: @Composable () -> Unit
) {
    val activeSpec = remember(hudTheme, themeSpec) {
        themeSpec ?: UltronThemeLibrary.resolveById(hudTheme)
    }
    val motion = LocalUltronMotionConfig.current
    val transitionMs = if (motion.reducedMotion) 0 else 320

    val primary by animateColorAsState(activeSpec.primaryColor, tween(transitionMs), label = "t_primary")
    val secondary by animateColorAsState(activeSpec.secondaryColor, tween(transitionMs), label = "t_secondary")
    val accent by animateColorAsState(activeSpec.accentColor, tween(transitionMs), label = "t_accent")
    val bg by animateColorAsState(activeSpec.backgroundColor, tween(transitionMs), label = "t_bg")
    val secondaryBg by animateColorAsState(activeSpec.secondaryBgColor, tween(transitionMs), label = "t_bg2")
    val surface by animateColorAsState(activeSpec.surfaceColor, tween(transitionMs), label = "t_surface")
    val surfaceHigh by animateColorAsState(activeSpec.surfaceElevatedColor, tween(transitionMs), label = "t_surface_hi")
    val textPrimary by animateColorAsState(activeSpec.textPrimaryColor, tween(transitionMs), label = "t_txt1")
    val textSecondary by animateColorAsState(activeSpec.textSecondaryColor, tween(transitionMs), label = "t_txt2")
    val textMuted by animateColorAsState(activeSpec.textMutedColor, tween(transitionMs), label = "t_txt3")
    val border by animateColorAsState(activeSpec.borderColor, tween(transitionMs), label = "t_border")
    val glow by animateColorAsState(activeSpec.glowColor, tween(transitionMs), label = "t_glow")
    val reactorCore by animateColorAsState(activeSpec.reactorCoreColor, tween(transitionMs), label = "t_rcore")
    val reactorRing by animateColorAsState(activeSpec.reactorRingColor, tween(transitionMs), label = "t_rring")

    val tokens = remember(
        activeSpec, primary, secondary, accent, bg, secondaryBg, surface, surfaceHigh,
        textPrimary, textSecondary, textMuted, border, glow, reactorCore, reactorRing
    ) {
        UltronThemeTokens(
            spec = activeSpec,
            primary = primary,
            secondary = secondary,
            accent = accent,
            background = bg,
            secondaryBg = secondaryBg,
            surface = surface,
            surfaceElevated = surfaceHigh,
            textPrimary = UltronThemeSpec.ensureReadableOn(textPrimary, bg),
            textSecondary = UltronThemeSpec.ensureReadableOn(textSecondary, surface),
            textMuted = textMuted,
            border = border,
            glow = glow,
            reactorCore = reactorCore,
            reactorRing = reactorRing,
            isLight = activeSpec.isLightTheme,
            material = activeSpec.material,
            cornerRadius = activeSpec.cornerRadiusDp.dp,
            borderThickness = activeSpec.borderThicknessDp.dp,
            uiSpacing = activeSpec.uiSpacingDp.dp,
            shadowElevation = (activeSpec.shadowIntensity * 14f).dp,
            surfaceOpacity = activeSpec.surfaceOpacity,
            windowOpacity = activeSpec.windowTransparency,
            taskbarOpacity = activeSpec.taskbarOpacity,
            glowIntensity = activeSpec.glowIntensity,
            particleDensity = activeSpec.particleDensity,
            iconScale = activeSpec.iconScale
        )
    }

    val colorScheme = remember(
        activeSpec, primary, secondary, accent, bg, surface, surfaceHigh, textPrimary, textSecondary, border
    ) {
        buildColorScheme(activeSpec, primary, secondary, accent, bg, surface, surfaceHigh, textPrimary, textSecondary, border)
    }
    val shapes = remember(activeSpec.cornerRadiusDp) {
        val r = activeSpec.cornerRadiusDp.coerceIn(4f, 24f)
        Shapes(
            small = RoundedCornerShape((r * 0.55f).dp),
            medium = RoundedCornerShape(r.dp),
            large = RoundedCornerShape((r * 1.25f).dp),
            extraLarge = RoundedCornerShape((r * 1.6f).dp)
        )
    }
    val typography = remember(activeSpec.fontScale, activeSpec.fontWeightLevel, desktopFontId) {
        buildScaledTypography(activeSpec.fontScale, activeSpec.fontWeightLevel, desktopFontId)
    }

    CompositionLocalProvider(
        LocalUltronThemeSpec provides activeSpec,
        LocalUltronThemeTokens provides tokens
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = shapes,
            content = content
        )
    }
}
