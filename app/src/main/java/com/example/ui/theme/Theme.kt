package com.example.ui.theme

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

val LocalUltronThemeSpec = compositionLocalOf { UltronThemeLibrary.ARC_REACTOR_CYAN }

val LocalUltronThemeTokens = compositionLocalOf {
    val s = UltronThemeLibrary.ARC_REACTOR_CYAN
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
        shadowElevation = 4.dp,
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
        if (spec.isLightTheme) Color.White else Color(0xFF05080F),
        primary
    )
    val onSecondary = UltronThemeSpec.ensureReadableOn(
        if (spec.isLightTheme) Color.White else Color(0xFFE8F1FF),
        secondary
    )
    return if (spec.isLightTheme) {
        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primary.copy(alpha = 0.08f),
            onPrimaryContainer = textPrimary,
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = surface,
            onSecondaryContainer = textPrimary,
            tertiary = accent,
            onTertiary = Color(0xFF0B1220),
            background = bg,
            onBackground = textPrimary,
            surface = surface,
            onSurface = textPrimary,
            surfaceVariant = surfaceHigh,
            onSurfaceVariant = textSecondary,
            outline = border,
            outlineVariant = primary.copy(alpha = 0.45f),
            error = Color(0xFFC82828),
            onError = Color.White
        )
    } else {
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primary.copy(alpha = 0.12f),
            onPrimaryContainer = textPrimary,
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = surfaceHigh,
            onSecondaryContainer = textPrimary,
            tertiary = accent,
            onTertiary = Color(0xFF05080F),
            background = bg,
            onBackground = textPrimary,
            surface = surface,
            onSurface = textPrimary,
            surfaceVariant = surfaceHigh,
            onSurfaceVariant = textSecondary,
            outline = border,
            outlineVariant = primary.copy(alpha = 0.45f),
            error = UltronCrimson,
            onError = Color.White
        )
    }
}

private fun buildScaledTypography(
    scale: Float,
    weightLevel: Int,
    fontId: String = "FLUENT_INTER"
): Typography {
    val s = scale.coerceIn(0.85f, 1.25f)
    val bodyWeight = FontWeight.Normal
    val headingWeight = FontWeight.SemiBold
    val mediumWeight = FontWeight.Medium
    val base = typographyForPreset(DesktopFontPreset.fromId(fontId))
    // Strictly 3 weights max (Normal / Medium / SemiBold), +0.5sp small-caps labels, no glowing/all-caps body
    return base.copy(
        displayLarge = base.displayLarge.copy(fontSize = (30f * s).sp, lineHeight = (36f * s).sp, fontWeight = headingWeight),
        displayMedium = base.displayMedium.copy(fontSize = (26f * s).sp, lineHeight = (32f * s).sp, fontWeight = headingWeight),
        headlineLarge = base.headlineLarge.copy(fontSize = (24f * s).sp, lineHeight = (30f * s).sp, fontWeight = headingWeight),
        headlineMedium = base.headlineMedium.copy(fontSize = (20f * s).sp, lineHeight = (26f * s).sp, fontWeight = headingWeight),
        headlineSmall = base.headlineSmall.copy(fontSize = (20f * s).sp, lineHeight = (26f * s).sp, fontWeight = mediumWeight),
        titleLarge = base.titleLarge.copy(fontSize = (18f * s).sp, lineHeight = (24f * s).sp, fontWeight = headingWeight),
        titleMedium = base.titleMedium.copy(fontSize = (15f * s).sp, lineHeight = (21f * s).sp, fontWeight = mediumWeight),
        titleSmall = base.titleSmall.copy(fontSize = (14f * s).sp, lineHeight = (20f * s).sp, fontWeight = mediumWeight),
        bodyLarge = base.bodyLarge.copy(fontSize = (15f * s).sp, lineHeight = (22f * s).sp, fontWeight = bodyWeight),
        bodyMedium = base.bodyMedium.copy(fontSize = (14f * s).sp, lineHeight = (20f * s).sp, fontWeight = bodyWeight),
        bodySmall = base.bodySmall.copy(fontSize = (12f * s).sp, lineHeight = (17f * s).sp, fontWeight = bodyWeight),
        labelLarge = base.labelLarge.copy(fontSize = (13f * s).sp, lineHeight = (18f * s).sp, fontWeight = mediumWeight, letterSpacing = 0.5.sp),
        labelMedium = base.labelMedium.copy(fontSize = (12f * s).sp, lineHeight = (16f * s).sp, fontWeight = mediumWeight, letterSpacing = 0.5.sp),
        labelSmall = base.labelSmall.copy(fontSize = (11f * s).sp, lineHeight = (14f * s).sp, fontWeight = mediumWeight, letterSpacing = 0.5.sp)
    )
}

@Composable
fun JarvisTheme(
    hudTheme: String = "ARC_REACTOR_CYAN",
    themeSpec: UltronThemeSpec? = null,
    desktopFontId: String = "FLUENT_INTER",
    themeMode: String = "DARK",
    fontSizePreset: String = "MEDIUM",
    animationLevel: String = "NORMAL",
    backgroundStyle: String = "GRADIENT",
    glassBlurEnabled: Boolean = true,
    hapticsEnabled: Boolean = true,
    panelStyle: String = "GLASS_TRANSLUCENT",
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val effectiveSpec = remember(hudTheme, themeSpec, themeMode, systemDark) {
        val base = themeSpec ?: UltronThemeLibrary.resolveById(hudTheme)
        when (themeMode.uppercase()) {
            "LIGHT" -> if (base.isLightTheme) base else UltronThemeLibrary.PRO_GRAPHITE_LIGHT.copy(
                cornerRadiusDp = base.cornerRadiusDp.coerceIn(14f, 18f)
            )
            "SYSTEM" -> if (!systemDark && !base.isLightTheme) UltronThemeLibrary.PRO_GRAPHITE_LIGHT.copy(
                cornerRadiusDp = base.cornerRadiusDp.coerceIn(14f, 18f)
            ) else if (systemDark && base.isLightTheme) UltronThemeLibrary.PRO_ARC_CYAN.copy(
                cornerRadiusDp = base.cornerRadiusDp.coerceIn(14f, 18f)
            ) else base
            else -> if (base.isLightTheme) UltronThemeLibrary.PRO_ARC_CYAN.copy(
                cornerRadiusDp = base.cornerRadiusDp.coerceIn(14f, 18f)
            ) else base
        }
    }
    val fontSizeScale = remember(fontSizePreset) {
        when (fontSizePreset.uppercase()) {
            "SMALL" -> 0.92f
            "LARGE" -> 1.12f
            else -> 1.0f
        }
    }
    val motion = LocalUltronMotionConfig.current
    // Strict 200ms cross-fade on theme switch (120ms when reduce-motion is enabled)
    val transitionMs = if (motion.reducedMotion || animationLevel.equals("OFF", true)) {
        UltronDesignTokens.DurationReducedFade
    } else {
        UltronDesignTokens.DurationThemeFade
    }
    val fadeSpec = tween<Color>(durationMillis = transitionMs, easing = FastOutSlowInEasing)

    val primary by animateColorAsState(effectiveSpec.primaryColor, fadeSpec, label = "t_primary")
    val secondary by animateColorAsState(effectiveSpec.secondaryColor, fadeSpec, label = "t_secondary")
    val accent by animateColorAsState(effectiveSpec.accentColor, fadeSpec, label = "t_accent")
    val bg by animateColorAsState(effectiveSpec.backgroundColor, fadeSpec, label = "t_bg")
    val secondaryBg by animateColorAsState(effectiveSpec.secondaryBgColor, fadeSpec, label = "t_bg2")
    val surface by animateColorAsState(effectiveSpec.surfaceColor, fadeSpec, label = "t_surface")
    val surfaceHigh by animateColorAsState(effectiveSpec.surfaceElevatedColor, fadeSpec, label = "t_surface_hi")
    val textPrimary by animateColorAsState(effectiveSpec.textPrimaryColor, fadeSpec, label = "t_txt1")
    val textSecondary by animateColorAsState(effectiveSpec.textSecondaryColor, fadeSpec, label = "t_txt2")
    val textMuted by animateColorAsState(effectiveSpec.textMutedColor, fadeSpec, label = "t_txt3")
    val border by animateColorAsState(effectiveSpec.borderColor, fadeSpec, label = "t_border")
    val glow by animateColorAsState(effectiveSpec.glowColor, fadeSpec, label = "t_glow")
    val reactorCore by animateColorAsState(effectiveSpec.reactorCoreColor, fadeSpec, label = "t_rcore")
    val reactorRing by animateColorAsState(effectiveSpec.reactorRingColor, fadeSpec, label = "t_rring")

    val realBlurAvailable = remember { isRealBlurSupported() }
    val resolvedPanelStyle = remember(panelStyle) { UltronPanelStyle.fromId(panelStyle) }

    val tokens = remember(
        effectiveSpec, primary, secondary, accent, bg, secondaryBg, surface, surfaceHigh,
        textPrimary, textSecondary, textMuted, border, glow, reactorCore, reactorRing,
        fontSizeScale, backgroundStyle, glassBlurEnabled, animationLevel, hapticsEnabled, themeMode,
        resolvedPanelStyle, realBlurAvailable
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
            textMuted = textMuted.copy(alpha = 0.60f),
            border = border,
            glow = glow,
            reactorCore = reactorCore,
            reactorRing = reactorRing,
            isLight = effectiveSpec.isLightTheme,
            material = effectiveSpec.material,
            cornerRadius = effectiveSpec.cornerRadiusDp.coerceIn(0f, 28f).dp,
            borderThickness = 1.dp,
            uiSpacing = effectiveSpec.uiSpacingDp.coerceIn(10f, 18f).dp,
            shadowElevation = (effectiveSpec.shadowIntensity * 6f).coerceIn(2f, 6f).dp,
            surfaceOpacity = if (glassBlurEnabled) effectiveSpec.surfaceOpacity.coerceIn(0.82f, 0.96f) else 1f,
            windowOpacity = effectiveSpec.windowTransparency.coerceIn(0.88f, 0.98f),
            taskbarOpacity = effectiveSpec.taskbarOpacity.coerceIn(0.90f, 0.98f),
            glowIntensity = effectiveSpec.glowIntensity.coerceIn(0.15f, 0.35f),
            particleDensity = 0f,
            iconScale = effectiveSpec.iconScale,
            fontSizeScale = fontSizeScale,
            backgroundStyle = backgroundStyle,
            glassBlurEnabled = glassBlurEnabled,
            animationLevel = animationLevel,
            hapticsEnabled = hapticsEnabled,
            themeMode = themeMode,
            panelStyle = resolvedPanelStyle,
            blurSupported = realBlurAvailable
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
            small = RoundedCornerShape((r * 0.6f).dp),
            medium = RoundedCornerShape(r.dp),
            large = RoundedCornerShape((r * 1.05f).coerceAtMost(24f).dp),
            extraLarge = RoundedCornerShape((r * 1.15f).coerceAtMost(28f).dp)
        )
    }
    val typography = remember(effectiveSpec.fontScale, fontSizeScale, effectiveSpec.fontWeightLevel, desktopFontId) {
        buildScaledTypography(effectiveSpec.fontScale * fontSizeScale, effectiveSpec.fontWeightLevel, desktopFontId)
    }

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
