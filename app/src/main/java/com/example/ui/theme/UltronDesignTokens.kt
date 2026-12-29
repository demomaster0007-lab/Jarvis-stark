package com.example.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Centralized spacing, corner radii, border widths, icon scale, elevation, and motion tokens
 * shared across every ULTRON AI surface for pixel-consistent desktop OS craftsmanship.
 */
object UltronDesignTokens {
    // 4/8dp spatial rhythm
    val Space2: Dp = 2.dp
    val Space4: Dp = 4.dp
    val Space6: Dp = 6.dp
    val Space8: Dp = 8.dp
    val Space12: Dp = 12.dp
    val Space16: Dp = 16.dp
    val Space20: Dp = 20.dp
    val Space24: Dp = 24.dp

    // Corner radii
    val RadiusXs: Dp = 6.dp
    val RadiusSm: Dp = 10.dp
    val RadiusMd: Dp = 12.dp
    val RadiusLg: Dp = 14.dp
    val RadiusXl: Dp = 18.dp

    // Metallic border thicknesses
    val BorderHairline: Dp = 0.75.dp
    val BorderStandard: Dp = 1.dp
    val BorderActive: Dp = 1.4.dp
    val BorderFocusedWindow: Dp = 1.75.dp

    // Icon proportions
    val IconXs: Dp = 14.dp
    val IconSm: Dp = 16.dp
    val IconMd: Dp = 20.dp
    val IconLg: Dp = 24.dp

    // Minimum accessible touch target
    val TouchTargetMin: Dp = 48.dp

    // Elevation tiers
    val ElevationFlat: Dp = 0.dp
    val ElevationPanel: Dp = 6.dp
    val ElevationWindow: Dp = 12.dp
    val ElevationFocusedWindow: Dp = 18.dp

    // Motion easing curves
    val EasePrecision = CubicBezierEasing(0.20f, 0.0f, 0.0f, 1.0f)
    val EaseAccelerate = CubicBezierEasing(0.30f, 0.0f, 0.80f, 0.15f)
    val EaseDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)

    // Standard durations (ms)
    const val DurationMicro = 110
    const val DurationFast = 180
    const val DurationNormal = 260
    const val DurationWindow = 220
    const val DurationStartupIntro = 1150
}

enum class UltronAnimationIntensity(val label: String, val multiplier: Float) {
    MINIMAL("Minimal", 0.0f),
    BALANCED("Balanced", 0.75f),
    CINEMATIC("Cinematic", 1.0f);

    companion object {
        fun fromId(raw: String): UltronAnimationIntensity = when (raw.uppercase()) {
            "MINIMAL" -> MINIMAL
            "CINEMATIC", "FULL" -> CINEMATIC
            else -> BALANCED
        }
    }
}

@Immutable
data class UltronMotionConfig(
    val intensity: UltronAnimationIntensity = UltronAnimationIntensity.BALANCED,
    val reducedMotion: Boolean = false,
    val thermalThrottled: Boolean = false,
    val highContrast: Boolean = false,
    val uiScale: Float = 1.0f,
    val soundEffectsEnabled: Boolean = false
) {
    val allowInfiniteAmbient: Boolean
        get() = !reducedMotion && !thermalThrottled && intensity != UltronAnimationIntensity.MINIMAL

    val allowParticlesAndScan: Boolean
        get() = !reducedMotion && !thermalThrottled && intensity == UltronAnimationIntensity.CINEMATIC

    val allowMicroScale: Boolean
        get() = !reducedMotion && intensity != UltronAnimationIntensity.MINIMAL

    val allowStartupReveal: Boolean
        get() = !reducedMotion && intensity != UltronAnimationIntensity.MINIMAL

    fun durationMs(baseMs: Int): Int {
        if (reducedMotion || intensity == UltronAnimationIntensity.MINIMAL) return 0
        val factor = if (thermalThrottled) 0.5f else intensity.multiplier
        return (baseMs * factor).toInt().coerceAtLeast(80)
    }

    fun crispSpring() = spring<Float>(
        dampingRatio = if (intensity == UltronAnimationIntensity.CINEMATIC) 0.76f else Spring.DampingRatioNoBouncy,
        stiffness = if (reducedMotion) Spring.StiffnessHigh else Spring.StiffnessMediumLow
    )

    fun smoothTween(baseMs: Int = UltronDesignTokens.DurationNormal) = tween<Float>(
        durationMillis = durationMs(baseMs),
        easing = UltronDesignTokens.EasePrecision
    )
}

val LocalUltronMotionConfig = compositionLocalOf { UltronMotionConfig() }

/**
 * Tactile press/hover micro-interaction using GPU graphicsLayer only (zero layout pass jitter).
 */
fun Modifier.ultronInteractiveScale(
    pressedScale: Float = 0.96f,
    hoveredScale: Float = 1.02f,
    interactionSource: MutableInteractionSource? = null
): Modifier = composed {
    val motion = LocalUltronMotionConfig.current
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val hovered by source.collectIsHoveredAsState()
    val targetScale = when {
        !motion.allowMicroScale -> 1f
        pressed -> pressedScale
        hovered -> hoveredScale
        else -> 1f
    }
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = motion.crispSpring(),
        label = "ultron_press_scale"
    )
    this
        .hoverable(source)
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
}

/**
 * Non-interfering hover visual tracker for desktop mouse / DeX pointer support.
 */
fun Modifier.ultronPointerFeedback(onTap: () -> Unit): Modifier = composed {
    this.pointerInput(Unit) {
        detectTapGestures(onTap = { onTap() })
    }
}
