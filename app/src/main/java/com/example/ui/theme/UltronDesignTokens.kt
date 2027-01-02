package com.example.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Centralized spacing, corner radii, border widths, elevation, and restrained Material motion tokens
 * shared across every ULTRON surface. Zero bounce, overshoot, or elastic easing.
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

    // Corner radii (14–18dp cards)
    val RadiusXs: Dp = 6.dp
    val RadiusSm: Dp = 10.dp
    val RadiusMd: Dp = 14.dp
    val RadiusLg: Dp = 16.dp
    val RadiusXl: Dp = 18.dp

    // Hairline border thicknesses (1dp standard)
    val BorderHairline: Dp = 0.75.dp
    val BorderStandard: Dp = 1.dp
    val BorderActive: Dp = 1.dp
    val BorderFocusedWindow: Dp = 1.dp

    // Icon proportions (24dp grid, 1.5–2dp stroke)
    val IconXs: Dp = 14.dp
    val IconSm: Dp = 16.dp
    val IconMd: Dp = 20.dp
    val IconLg: Dp = 24.dp

    // Minimum accessible touch target
    val TouchTargetMin: Dp = 48.dp

    // Soft elevation tiers (2–6dp cards)
    val ElevationFlat: Dp = 0.dp
    val ElevationPanel: Dp = 4.dp
    val ElevationWindow: Dp = 6.dp
    val ElevationFocusedWindow: Dp = 6.dp

    // Standard Material easing curves (no bounce / overshoot / elastic)
    val EasePrecision = CubicBezierEasing(0.20f, 0.0f, 0.0f, 1.0f)
    val EaseEnter = LinearOutSlowInEasing
    val EaseStandard = FastOutSlowInEasing
    val EaseAccelerate = CubicBezierEasing(0.30f, 0.0f, 0.80f, 0.15f)
    val EaseDecelerate = LinearOutSlowInEasing

    // Standard durations (ms): micro 100–150, normal 180–260, large 280–360
    const val DurationMicro = 120
    const val DurationFast = 180
    const val DurationThemeFade = 200
    const val DurationNormal = 220
    const val DurationWindow = 240
    const val DurationLarge = 320
    const val DurationReducedFade = 120
    const val DurationStaggerStep = 40
    const val DurationStartupIntro = 360

    // Energy pulses (1.5–4 s) and calm reactor ring rotation (50–120 s per revolution)
    const val DurationPulseMin = 1500
    const val DurationPulseMax = 4000
    const val DurationReactorOrbitMin = 50_000
    const val DurationReactorOrbitMax = 120_000

    // Restrained interaction & low-alpha glow bounds
    const val PressScale = 0.98f
    const val GlowAlphaMin = 0.15f
    const val GlowAlphaMax = 0.35f

    fun clampGlowAlpha(raw: Float): Float = raw.coerceIn(GlowAlphaMin, GlowAlphaMax)

    fun reactorOrbitMs(speedMultiplier: Float): Int {
        val safeSpeed = speedMultiplier.coerceIn(0.4f, 2.0f)
        return (78_000f / safeSpeed).toInt().coerceIn(DurationReactorOrbitMin, DurationReactorOrbitMax)
    }
}

enum class UltronAnimationIntensity(val label: String, val multiplier: Float) {
    MINIMAL("Minimal", 0.0f),
    BALANCED("Balanced", 1.0f),
    CINEMATIC("Cinematic", 1.0f);

    companion object {
        fun fromId(raw: String): UltronAnimationIntensity = when (raw.uppercase()) {
            "MINIMAL", "OFF" -> MINIMAL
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
        get() = false // Disabled globally for clean, restrained film-accurate HUD (zero random movement)

    val allowMicroScale: Boolean
        get() = !reducedMotion && intensity != UltronAnimationIntensity.MINIMAL

    val allowStartupReveal: Boolean
        get() = !reducedMotion && intensity != UltronAnimationIntensity.MINIMAL

    fun durationMs(baseMs: Int): Int {
        if (intensity == UltronAnimationIntensity.MINIMAL) return 0
        if (reducedMotion) return UltronDesignTokens.DurationReducedFade
        return baseMs.coerceIn(100, 360)
    }

    /** Non-bouncy precision tween replacing spring bounce everywhere. */
    fun crispSpring() = tween<Float>(
        durationMillis = durationMs(UltronDesignTokens.DurationMicro),
        easing = UltronDesignTokens.EasePrecision
    )

    fun smoothTween(baseMs: Int = UltronDesignTokens.DurationNormal) = tween<Float>(
        durationMillis = durationMs(baseMs),
        easing = UltronDesignTokens.EaseStandard
    )

    fun enterTween(baseMs: Int = UltronDesignTokens.DurationNormal) = tween<Float>(
        durationMillis = durationMs(baseMs),
        easing = UltronDesignTokens.EaseEnter
    )
}

val LocalUltronMotionConfig = compositionLocalOf { UltronMotionConfig() }

/**
 * Tactile restrained press micro-interaction using GPU graphicsLayer only (scale 0.98–1.0, never > 1.0).
 */
fun Modifier.ultronInteractiveScale(
    pressedScale: Float = 0.98f,
    hoveredScale: Float = 1.0f,
    interactionSource: MutableInteractionSource? = null
): Modifier = composed {
    val motion = LocalUltronMotionConfig.current
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val hovered by source.collectIsHoveredAsState()
    val clampedPressed = pressedScale.coerceIn(0.98f, 1.0f)
    val targetScale = when {
        !motion.allowMicroScale -> 1f
        pressed -> clampedPressed
        hovered -> hoveredScale.coerceIn(0.98f, 1.0f)
        else -> 1f
    }
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = tween(
            durationMillis = motion.durationMs(UltronDesignTokens.DurationMicro),
            easing = UltronDesignTokens.EaseStandard
        ),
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
 * Restrained staggered list entrance: 40ms step, same LinearOutSlowInEasing direction (10dp rise + fade).
 * When reduce-motion is enabled, performs a 120ms cross-fade only with zero translation.
 */
fun Modifier.ultronStaggeredEnter(index: Int, maxStaggerItems: Int = 8): Modifier = composed {
    val motion = LocalUltronMotionConfig.current
    var visible by remember { mutableStateOf(false) }
    val delayMs = if (motion.reducedMotion || motion.intensity == UltronAnimationIntensity.MINIMAL) {
        0L
    } else {
        (index.coerceIn(0, maxStaggerItems) * UltronDesignTokens.DurationStaggerStep).toLong()
    }
    LaunchedEffect(index) {
        if (delayMs > 0L) delay(delayMs)
        visible = true
    }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(
            durationMillis = motion.durationMs(UltronDesignTokens.DurationNormal),
            easing = UltronDesignTokens.EaseEnter
        ),
        label = "stagger_alpha"
    )
    val translationYDp by animateFloatAsState(
        targetValue = if (visible || motion.reducedMotion) 0f else 10f,
        animationSpec = tween(
            durationMillis = motion.durationMs(UltronDesignTokens.DurationNormal),
            easing = UltronDesignTokens.EaseEnter
        ),
        label = "stagger_y"
    )
    this.graphicsLayer {
        this.alpha = alpha
        this.translationY = translationYDp * density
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
