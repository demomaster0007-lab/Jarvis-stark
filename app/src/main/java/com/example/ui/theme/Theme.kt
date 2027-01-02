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
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import android.app.Activity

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
    val s = scale.coerceIn(0.85f, 1.25f)
    val bodyWeight = when (weightLevel) {
        0 -> FontWeight.Light
        2 -> FontWeight.Medium
        else -> FontWeight.Normal
    }
    val headingWeight = when (weightLevel) {
        0 -> FontWeight.SemiBold
        else -> FontWeight.Bold
    }
    val base = typographyForPreset(DesktopFontPreset.fromId(fontId))
    // Unified flagship scale: title 20sp bold, body 14sp, caption 12sp
    return base.copy(
        displayLarge = base.displayLarge.copy(fontSize = (34f * s).sp, lineHeight = (40f * s).sp, fontWeight = headingWeight),
        displayMedium = base.displayMedium.copy(fontSize = (28f * s).sp, lineHeight = (34f * s).sp, fontWeight = headingWeight),
        headlineLarge = base.headlineLarge.copy(fontSize = (24f * s).sp, lineHeight = (30f * s).sp, fontWeight = headingWeight),
        headlineMedium = base.headlineMedium.copy(fontSize = (20f * s).sp, lineHeight = (26f * s).sp, fontWeight = FontWeight.Bold),
        titleLarge = base.titleLarge.copy(fontSize = (20f * s).sp, lineHeight = (26f * s).sp, fontWeight = FontWeight.Bold),
        titleMedium = base.titleMedium.copy(fontSize = (16f * s).sp, lineHeight = (22f * s).sp, fontWeight = FontWeight.SemiBold),
        titleSmall = base.titleSmall.copy(fontSize = (14f * s).sp, lineHeight = (20f * s).sp, fontWeight = FontWeight.SemiBold),
        bodyLarge = base.bodyLarge.copy(fontSize = (15f * s).sp, lineHeight = (22f * s).sp, fontWeight = bodyWeight),
        bodyMedium = base.bodyMedium.copy(fontSize = (14f * s).sp, lineHeight = (20f * s).sp, fontWeight = bodyWeight),
        bodySmall = base.bodySmall.copy(fontSize = (12f * s).sp, lineHeight = (17f * s).sp, fontWeight = bodyWeight),
        labelLarge = base.labelLarge.copy(fontSize = (13f * s).sp, lineHeight = (18f * s).sp, fontWeight = FontWeight.SemiBold),
        labelMedium = base.labelMedium.copy(fontSize = (12f * s).sp, lineHeight = (16f * s).sp, fontWeight = FontWeight.Medium),
        labelSmall = base.labelSmall.copy(fontSize = (11f * s).sp, lineHeight = (14f * s).sp, fontWeight = bodyWeight)
    )
}

@Composable
fun JarvisTheme(
    hudTheme: String = "CYAN",
    themeSpec: UltronThemeSpec? = null,
    desktopFontId: String = "ULTRON_SCIFI",
    themeMode: String = "DARK",
    fontSizePreset: String = "MEDIUM",
    animationLevel: String = "NORMAL",
    backgroundStyle: String = "GRADIENT",
    glassBlurEnabled: Boolean = true,
    hapticsEnabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val effectiveSpec = remember(hudTheme, themeSpec, themeMode, systemDark) {
        val base = themeSpec ?: UltronThemeLibrary.resolveById(hudTheme)
        when (themeMode.uppercase()) {
            "LIGHT" -> if (base.isLightTheme) base else UltronThemeLibrary.PAPER_LIGHT.copy(
                primaryHex = if (base.id == "STEALTH_MONO") 0xFF111827 else base.primaryHex,
                cornerRadiusDp = base.cornerRadiusDp
            )
            "SYSTEM" -> if (!systemDark && !base.isLightTheme) UltronThemeLibrary.PAPER_LIGHT.copy(
                cornerRadiusDp = base.cornerRadiusDp
            ) else if (systemDark && base.isLightTheme) UltronThemeLibrary.ULTRON_OBSIDIAN.copy(
                cornerRadiusDp = base.cornerRadiusDp
            ) else base
            else -> if (base.isLightTheme) UltronThemeLibrary.ULTRON_OBSIDIAN.copy(
                cornerRadiusDp = base.cornerRadiusDp
            ) else base
        }
    }
    val fontSizeScale = remember(fontSizePreset) {
        when (fontSizePreset.uppercase()) {
            "SMALL" -> 0.90f
            "LARGE" -> 1.15f
            else -> 1.0f
        }
    }
    val motion = LocalUltronMotionConfig.current
    val transitionMs = if (motion.reducedMotion || animationLevel.equals("OFF", true)) 0 else 240

    val primary by animateColorAsState(effectiveSpec.primaryColor, tween(transitionMs), label = "t_primary")
    val secondary by animateColorAsState(effectiveSpec.secondaryColor, tween(transitionMs), label = "t_secondary")
    val accent by animateColorAsState(effectiveSpec.accentColor, tween(transitionMs), label = "t_accent")
    val bg by animateColorAsState(effectiveSpec.backgroundColor, tween(transitionMs), label = "t_bg")
    val secondaryBg by animateColorAsState(effectiveSpec.secondaryBgColor, tween(transitionMs), label = "t_bg2")
    val surface by animateColorAsState(effectiveSpec.surfaceColor, tween(transitionMs), label = "t_surface")
    val surfaceHigh by animateColorAsState(effectiveSpec.surfaceElevatedColor, tween(transitionMs), label = "t_surface_hi")
    val textPrimary by animateColorAsState(effectiveSpec.textPrimaryColor, tween(transitionMs), label = "t_txt1")
    val textSecondary by animateColorAsState(effectiveSpec.textSecondaryColor, tween(transitionMs), label = "t_txt2")
    val textMuted by animateColorAsState(effectiveSpec.textMutedColor, tween(transitionMs), label = "t_txt3")
    val border by animateColorAsState(effectiveSpec.borderColor, tween(transitionMs), label = "t_border")
    val glow by animateColorAsState(effectiveSpec.glowColor, tween(transitionMs), label = "t_glow")
    val reactorCore by animateColorAsState(effectiveSpec.reactorCoreColor, tween(transitionMs), label = "t_rcore")
    val reactorRing by animateColorAsState(effectiveSpec.reactorRingColor, tween(transitionMs), label = "t_rring")

    val tokens = remember(
        effectiveSpec, primary, secondary, accent, bg, secondaryBg, surface, surfaceHigh,
        textPrimary, textSecondary, textMuted, border, glow, reactorCore, reactorRing,
        fontSizeScale, backgroundStyle, glassBlurEnabled, animationLevel, hapticsEnabled, themeMode
    ) {
        UltronThemeTokens(
            spec = effectiveSpec,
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
            isLight = effectiveSpec.isLightTheme,
            material = effectiveSpec.material,
            cornerRadius = effectiveSpec.cornerRadiusDp.coerceIn(0f, 28f).dp,
            borderThickness = effectiveSpec.borderThicknessDp.dp,
            uiSpacing = effectiveSpec.uiSpacingDp.dp,
            shadowElevation = (effectiveSpec.shadowIntensity * 14f).dp,
            surfaceOpacity = if (glassBlurEnabled) effectiveSpec.surfaceOpacity else effectiveSpec.surfaceOpacity.coerceAtLeast(0.94f),
            windowOpacity = effectiveSpec.windowTransparency,
            taskbarOpacity = effectiveSpec.taskbarOpacity,
            glowIntensity = effectiveSpec.glowIntensity,
            particleDensity = effectiveSpec.particleDensity,
            iconScale = effectiveSpec.iconScale,
            fontSizeScale = fontSizeScale,
            backgroundStyle = backgroundStyle,
            glassBlurEnabled = glassBlurEnabled,
            animationLevel = animationLevel,
            hapticsEnabled = hapticsEnabled,
            themeMode = themeMode
        )
    }

    val colorScheme = remember(
        effectiveSpec, primary, secondary, accent, bg, surface, surfaceHigh, textPrimary, textSecondary, border
    ) {
        buildColorScheme(effectiveSpec, primary, secondary, accent, bg, surface, surfaceHigh, textPrimary, textSecondary, border)
    }
    val shapes = remember(effectiveSpec.cornerRadiusDp) {
        val r = effectiveSpec.cornerRadiusDp.coerceIn(0f, 28f)
        Shapes(
            small = RoundedCornerShape((r * 0.55f).dp),
            medium = RoundedCornerShape(r.dp),
            large = RoundedCornerShape((r * 1.15f).coerceAtMost(28f).dp),
            extraLarge = RoundedCornerShape((r * 1.4f).coerceAtMost(32f).dp)
        )
    }
    val typography = remember(effectiveSpec.fontScale, fontSizeScale, effectiveSpec.fontWeightLevel, desktopFontId) {
        buildScaledTypography(effectiveSpec.fontScale * fontSizeScale, effectiveSpec.fontWeightLevel, desktopFontId)
    }

    // Keep system status bar & navigation bar icon contrast synced to active theme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = tokens.isLight
            controller.isAppearanceLightNavigationBars = tokens.isLight
        }
    }

    CompositionLocalProvider(
        LocalUltronThemeSpec provides effectiveSpec,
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
