package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.engine.ArcReactorConfig
import com.example.engine.ArcReactorCustomShape
import com.example.engine.ArcReactorDesign
import com.example.engine.ArcReactorPowerState
import com.example.ui.theme.LocalUltronMotionConfig
import com.example.ui.theme.UltronDesignTokens
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private const val REACTOR_DEG_TO_RAD = (PI / 180.0).toFloat()

private val ReactorCoreWhiteCyan = Color(0xFFEAFBFF)
private val ReactorRingIceCyan = Color(0xFF8FE9FF)
private val ReactorAccentBlue = Color(0xFF4F8CFF)
private val ReactorDangerRed = Color(0xFFFF5A5A)

/**
 * 9-stage activation sequence readout for the Arc Reactor Studio replay button.
 */
fun reactorActivationStageLabel(progress: Float): String = when {
    progress < 0.11f -> "Stage 1/9 • Dormant Core"
    progress < 0.22f -> "Stage 2/9 • Core Ignition"
    progress < 0.34f -> "Stage 3/9 • Inner Rings Online"
    progress < 0.46f -> "Stage 4/9 • Outer Bezel Lock"
    progress < 0.58f -> "Stage 5/9 • Radial Ticks Sync"
    progress < 0.70f -> "Stage 6/9 • Segmented Ring Spin"
    progress < 0.82f -> "Stage 7/9 • Flux Stabilization"
    progress < 0.94f -> "Stage 8/9 • Harmonic Calibration"
    else -> "Stage 9/9 • Continuous Idle"
}

private enum class ReactorGeometryStyle {
    CLASSIC_CIRCULAR,
    MECHANICAL,
    HEXAGONAL,
    HOLOGRAPHIC,
    PLASMA_CORE,
    ULTRON_MECHANICAL
}

private fun resolveGeometryStyle(design: ArcReactorDesign): ReactorGeometryStyle = when (design) {
    ArcReactorDesign.CLASSIC_CIRCULAR, ArcReactorDesign.QUANTUM -> ReactorGeometryStyle.CLASSIC_CIRCULAR
    ArcReactorDesign.MARK_PRECISION, ArcReactorDesign.NANO -> ReactorGeometryStyle.MECHANICAL
    ArcReactorDesign.HEXAGONAL, ArcReactorDesign.CYBER -> ReactorGeometryStyle.HEXAGONAL
    ArcReactorDesign.HOLOGRAPHIC, ArcReactorDesign.CUSTOM -> ReactorGeometryStyle.HOLOGRAPHIC
    ArcReactorDesign.PLASMA -> ReactorGeometryStyle.PLASMA_CORE
    ArcReactorDesign.ULTRON_SIGNATURE -> ReactorGeometryStyle.ULTRON_MECHANICAL
}

/**
 * Shared film-accurate GPU Canvas renderer supporting 6 distinct Arc Reactor geometries:
 * Classic Circular, Mechanical, Hexagonal, Multi-layer Holographic, Plasma Core, and Ultron Mechanical.
 * Respects calm 50–120s rotation, low-alpha glow (0.15–0.35), and smoothed audio brightness/tick speed.
 */
internal fun DrawScope.drawPrecisionArcReactor(
    center: Offset,
    radius: Float,
    ringRotationDeg: Float,
    audioLevel: Float,
    pulsePhase: Float,
    coreColor: Color,
    ringColor: Color,
    accentColor: Color,
    powerScale: Float = 1f,
    polygonSides: Int = 0,
    design: ArcReactorDesign = ArcReactorDesign.CLASSIC_CIRCULAR,
    coreBrightness: Float = 0.90f,
    glowScale: Float = 0.24f,
    showParticles: Boolean = false,
    particleIntensity: Float = 0.5f
) {
    if (radius <= 2f) return
    val style = if (polygonSides == 6) ReactorGeometryStyle.HEXAGONAL else resolveGeometryStyle(design)
    val clampedAudio = audioLevel.coerceIn(0f, 1f)
    val clampedGlow = UltronDesignTokens.clampGlowAlpha(glowScale)
    val bright = coreBrightness.coerceIn(0.35f, 1.2f)
    val energy = ((0.68f + clampedAudio * 0.32f + pulsePhase * 0.08f) * powerScale).coerceIn(0.22f, 1.0f)
    val isMini = radius < 28.dp.toPx()

    // Soft low-alpha radial ambient glow (no cheap neon blobs)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                coreColor.copy(alpha = (clampedGlow * energy).coerceIn(0.06f, 0.35f)),
                ringColor.copy(alpha = (clampedGlow * 0.45f * energy).coerceIn(0.02f, 0.16f)),
                Color.Transparent
            ),
            center = center,
            radius = radius * 1.12f
        ),
        radius = radius * 1.12f,
        center = center
    )

    // Deep subtle inner plate so bright core contrasts cleanly on light or dark themes
    drawCircle(
        color = Color(0xFF060B14).copy(alpha = 0.55f),
        radius = radius * 0.96f,
        center = center
    )

    val thinStroke = if (isMini) 1.dp.toPx() else 1.2.dp.toPx()
    val midStroke = if (isMini) 1.3.dp.toPx() else 1.7.dp.toPx()

    when (style) {
        ReactorGeometryStyle.CLASSIC_CIRCULAR -> {
            drawCircle(accentColor.copy(alpha = 0.48f * energy), radius * 0.96f, center, style = Stroke(thinStroke))
            drawCircle(ringColor.copy(alpha = 0.72f * energy), radius * 0.80f, center, style = Stroke(midStroke))
            drawCircle(ringColor.copy(alpha = 0.42f * energy), radius * 0.62f, center, style = Stroke(thinStroke))
            drawRadialTicks(center, radius * 0.83f, radius * 0.90f, if (isMini) 12 else 36, ringRotationDeg * 0.25f, accentColor, energy)
            drawSegmentedRing(center, radius * 0.71f, 3, 74f, ringRotationDeg, ringColor, midStroke, energy)
        }

        ReactorGeometryStyle.MECHANICAL -> {
            // 10 machined emitter wedges + outer bolted bezel
            drawCircle(accentColor.copy(alpha = 0.60f * energy), radius * 0.96f, center, style = Stroke(midStroke))
            drawCircle(ringColor.copy(alpha = 0.50f * energy), radius * 0.72f, center, style = Stroke(thinStroke))
            rotate(degrees = ringRotationDeg * 0.6f, pivot = center) {
                val wedgeCount = if (isMini) 6 else 10
                val step = 360f / wedgeCount
                for (i in 0 until wedgeCount) {
                    val ang = i * step * REACTOR_DEG_TO_RAD
                    val cosA = cos(ang)
                    val sinA = sin(ang)
                    val innerR = radius * 0.46f
                    val outerR = radius * 0.91f
                    drawLine(
                        color = ringColor.copy(alpha = 0.72f * energy),
                        start = Offset(center.x + innerR * cosA, center.y + innerR * sinA),
                        end = Offset(center.x + outerR * cosA, center.y + outerR * sinA),
                        strokeWidth = if (isMini) 1.5.dp.toPx() else 2.2.dp.toPx(),
                        cap = StrokeCap.Butt
                    )
                    // Micro notch bevel between wedges
                    val midAng = (i * step + step * 0.5f) * REACTOR_DEG_TO_RAD
                    drawCircle(
                        color = accentColor.copy(alpha = 0.55f * energy),
                        radius = if (isMini) 1.2.dp.toPx() else 1.8.dp.toPx(),
                        center = Offset(center.x + radius * 0.84f * cos(midAng), center.y + radius * 0.84f * sin(midAng))
                    )
                }
            }
            drawSegmentedRing(center, radius * 0.59f, 5, 42f, -ringRotationDeg, coreColor, thinStroke, energy)
        }

        ReactorGeometryStyle.HEXAGONAL -> {
            val sides = if (polygonSides >= 4) polygonSides else 6
            val outerHex = buildPolygonPath(center, radius * 0.95f, sides)
            val midHex = buildPolygonPath(center, radius * 0.76f, sides)
            val innerHex = buildPolygonPath(center, radius * 0.52f, sides)
            drawPath(outerHex, accentColor.copy(alpha = 0.65f * energy), style = Stroke(midStroke))
            rotate(degrees = ringRotationDeg * 0.35f, pivot = center) {
                drawPath(midHex, ringColor.copy(alpha = 0.75f * energy), style = Stroke(thinStroke))
            }
            drawPath(innerHex, coreColor.copy(alpha = 0.62f * energy), style = Stroke(thinStroke))
            drawRadialTicks(center, radius * 0.82f, radius * 0.88f, if (isMini) 6 else 18, 0f, accentColor, energy)
            drawSegmentedRing(center, radius * 0.64f, 6, 30f, -ringRotationDeg * 0.8f, ringColor, midStroke, energy)
        }

        ReactorGeometryStyle.HOLOGRAPHIC -> {
            // 4 layered dashed & segmented telemetry rings with fine compass hairlines
            val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
            drawCircle(accentColor.copy(alpha = 0.44f * energy), radius * 0.96f, center, style = Stroke(thinStroke, pathEffect = dash))
            drawSegmentedRing(center, radius * 0.84f, 4, 52f, ringRotationDeg, ringColor, midStroke, energy)
            drawSegmentedRing(center, radius * 0.68f, 3, 68f, -ringRotationDeg * 0.75f, accentColor, thinStroke, energy)
            drawCircle(coreColor.copy(alpha = 0.52f * energy), radius * 0.50f, center, style = Stroke(thinStroke))
            // Cardinal compass ticks
            if (!isMini) {
                for (i in 0 until 4) {
                    val ang = (i * 90f) * REACTOR_DEG_TO_RAD
                    drawLine(
                        color = ringColor.copy(alpha = 0.45f * energy),
                        start = Offset(center.x + radius * 0.34f * cos(ang), center.y + radius * 0.34f * sin(ang)),
                        end = Offset(center.x + radius * 0.98f * cos(ang), center.y + radius * 0.98f * sin(ang)),
                        strokeWidth = 0.85.dp.toPx()
                    )
                }
            }
            // Subtle telemetry sweep arc
            rotate(degrees = ringRotationDeg * 1.4f, pivot = center) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0f to Color.Transparent,
                        0.12f to ringColor.copy(alpha = 0.24f * energy),
                        0.22f to Color.Transparent,
                        1f to Color.Transparent,
                        center = center
                    ),
                    startAngle = 0f,
                    sweepAngle = 72f,
                    useCenter = true,
                    topLeft = Offset(center.x - radius * 0.84f, center.y - radius * 0.84f),
                    size = Size(radius * 1.68f, radius * 1.68f)
                )
            }
        }

        ReactorGeometryStyle.PLASMA_CORE -> {
            // Layered radial plasma waves + restrained smooth orbiting energy rings
            val waveR = radius * (0.58f + pulsePhase * 0.16f + clampedAudio * 0.08f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreColor.copy(alpha = (0.30f * energy).coerceIn(0.08f, 0.34f)),
                        ringColor.copy(alpha = (0.20f * energy).coerceIn(0.04f, 0.24f)),
                        Color.Transparent
                    ),
                    center = center,
                    radius = waveR * 1.25f
                ),
                radius = waveR * 1.25f,
                center = center
            )
            drawCircle(accentColor.copy(alpha = 0.56f * energy), radius * 0.94f, center, style = Stroke(thinStroke))
            drawCircle(ringColor.copy(alpha = 0.72f * energy), waveR, center, style = Stroke(midStroke))
            drawSegmentedRing(center, radius * 0.78f, 2, 118f, ringRotationDeg, ringColor, midStroke, energy)
            drawSegmentedRing(center, radius * 0.63f, 2, 102f, -ringRotationDeg * 1.15f, coreColor, thinStroke, energy)
        }

        ReactorGeometryStyle.ULTRON_MECHANICAL -> {
            // Sharp angular split crown + dual electric-blue / crimson opposing blades
            val crown = buildPolygonPath(center, radius * 0.96f, 8)
            drawPath(crown, accentColor.copy(alpha = 0.68f * energy), style = Stroke(midStroke))
            drawCircle(ringColor.copy(alpha = 0.48f * energy), radius * 0.84f, center, style = Stroke(thinStroke))
            rotate(degrees = ringRotationDeg * 0.55f, pivot = center) {
                for (i in 0 until 6) {
                    val baseDeg = i * 60f
                    drawArc(
                        color = if (i % 2 == 0) coreColor.copy(alpha = 0.78f * energy) else accentColor.copy(alpha = 0.68f * energy),
                        startAngle = baseDeg,
                        sweepAngle = 36f,
                        useCenter = false,
                        topLeft = Offset(center.x - radius * 0.74f, center.y - radius * 0.74f),
                        size = Size(radius * 1.48f, radius * 1.48f),
                        style = Stroke(width = if (isMini) 1.5.dp.toPx() else 2.2.dp.toPx(), cap = StrokeCap.Butt)
                    )
                }
            }
            drawRadialTicks(center, radius * 0.48f, radius * 0.58f, if (isMini) 8 else 24, -ringRotationDeg * 0.4f, coreColor, energy)
            drawCircle(ringColor.copy(alpha = 0.62f * energy), radius * 0.42f, center, style = Stroke(thinStroke))
        }
    }

    // Optional calm orbital particles (strictly restrained low-alpha dots)
    if (showParticles && !isMini && particleIntensity > 0.05f) {
        val count = (6 + (particleIntensity * 10f).roundToInt()).coerceAtMost(16)
        rotate(degrees = ringRotationDeg * 0.9f, pivot = center) {
            for (i in 0 until count) {
                val ang = (i * (360f / count)) * REACTOR_DEG_TO_RAD
                val orbitR = radius * (0.66f + (i % 3) * 0.11f)
                drawCircle(
                    color = (if (i % 2 == 0) ringColor else coreColor).copy(alpha = (0.35f * particleIntensity * energy).coerceIn(0.08f, 0.35f)),
                    radius = (1.1f + (i % 2) * 0.6f).dp.toPx(),
                    center = Offset(center.x + orbitR * cos(ang), center.y + orbitR * sin(ang))
                )
            }
        }
    }

    // Crisp bright core with soft depth gradient
    val coreR = radius * (0.24f + clampedAudio * 0.03f).coerceIn(0.21f, 0.30f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                coreColor.copy(alpha = (clampedGlow * bright * energy).coerceIn(0.10f, 0.35f)),
                ringColor.copy(alpha = (0.14f * energy).coerceIn(0.02f, 0.18f)),
                Color.Transparent
            ),
            center = center,
            radius = coreR * 1.85f
        ),
        radius = coreR * 1.85f,
        center = center
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                coreColor.copy(alpha = (0.94f * bright * powerScale).coerceIn(0.32f, 1f)),
                ringColor.copy(alpha = (0.68f * powerScale).coerceIn(0.20f, 0.85f))
            ),
            center = center,
            radius = coreR
        ),
        radius = coreR,
        center = center
    )
}

private fun DrawScope.drawRadialTicks(
    center: Offset,
    innerR: Float,
    outerR: Float,
    count: Int,
    rotationDeg: Float,
    color: Color,
    energy: Float
) {
    rotate(degrees = rotationDeg, pivot = center) {
        val step = 360f / count.coerceAtLeast(1)
        for (i in 0 until count) {
            val ang = i * step * REACTOR_DEG_TO_RAD
            val isMajor = i % 3 == 0
            drawLine(
                color = color.copy(alpha = (if (isMajor) 0.56f else 0.24f) * energy),
                start = Offset(center.x + innerR * cos(ang), center.y + innerR * sin(ang)),
                end = Offset(center.x + (if (isMajor) outerR else (innerR + outerR) * 0.5f) * cos(ang), center.y + (if (isMajor) outerR else (innerR + outerR) * 0.5f) * sin(ang)),
                strokeWidth = if (isMajor) 1.15.dp.toPx() else 0.75.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

private fun DrawScope.drawSegmentedRing(
    center: Offset,
    ringRadius: Float,
    segments: Int,
    sweepDeg: Float,
    rotationDeg: Float,
    color: Color,
    strokeWidth: Float,
    energy: Float
) {
    rotate(degrees = rotationDeg, pivot = center) {
        val step = 360f / segments.coerceAtLeast(1)
        val topLeft = Offset(center.x - ringRadius, center.y - ringRadius)
        val size = Size(ringRadius * 2f, ringRadius * 2f)
        for (i in 0 until segments) {
            drawArc(
                color = color.copy(alpha = (0.68f - (i % 2) * 0.14f) * energy),
                startAngle = i * step,
                sweepAngle = sweepDeg.coerceAtMost(step - 8f),
                useCenter = false,
                topLeft = topLeft,
                size = size,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
            )
        }
    }
}

/**
 * Professional GPU-accelerated renderer for all Arc Reactor designs & power states.
 * Calm 50–120s rotation, 120ms smoothed audio brightness & tick reactivity, 200ms state color fade.
 */
@Composable
fun UltronArcReactorCanvas(
    config: ArcReactorConfig,
    powerState: ArcReactorPowerState,
    audioLevel: Float = 0f,
    activationKey: Int = 0,
    onActivationProgress: ((Float) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val motion = LocalUltronMotionConfig.current
    val shouldAnimate = motion.allowInfiniteAmbient && powerState != ArcReactorPowerState.OFFLINE

    val smoothedAudio by animateFloatAsState(
        targetValue = audioLevel.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = UltronDesignTokens.DurationMicro, easing = FastOutSlowInEasing),
        label = "reactor_audio_lerp"
    )

    val activationAnim = remember { Animatable(1f) }
    LaunchedEffect(activationKey, motion.allowInfiniteAmbient) {
        if (activationKey > 0 && motion.allowInfiniteAmbient && powerState != ArcReactorPowerState.OFFLINE) {
            activationAnim.snapTo(0.2f)
            activationAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = UltronDesignTokens.DurationLarge, easing = FastOutSlowInEasing)
            )
        } else {
            activationAnim.snapTo(1f)
        }
    }
    val activation = activationAnim.value
    LaunchedEffect(activation) {
        onActivationProgress?.invoke(activation)
    }

    val ringRotationDeg: Float
    val pulsePhase: Float
    if (shouldAnimate) {
        val transition = rememberInfiniteTransition(label = "precisionArcReactor")
        val speedFactor = (config.rotationSpeed * when (powerState) {
            ArcReactorPowerState.ACTIVE, ArcReactorPowerState.EXECUTING, ArcReactorPowerState.HIGH_ACTIVITY -> 1.15f
            ArcReactorPowerState.LISTENING, ArcReactorPowerState.THINKING, ArcReactorPowerState.SPEAKING -> 1.05f
            else -> 0.72f
        })
        val rotMs = UltronDesignTokens.reactorOrbitMs(speedFactor)
        val pulseMs = (3200f / config.pulseSpeed.coerceIn(0.6f, 1.8f))
            .toInt()
            .coerceIn(UltronDesignTokens.DurationPulseMin, UltronDesignTokens.DurationPulseMax)
        val r by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(durationMillis = rotMs, easing = LinearEasing)),
            label = "reactorSlowRot"
        )
        val p by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = pulseMs, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "reactorBreath"
        )
        ringRotationDeg = r + smoothedAudio * 14f
        pulsePhase = p
    } else {
        ringRotationDeg = 0f
        pulsePhase = 0f
    }

    val isDanger = powerState == ArcReactorPowerState.WARNING
    val isOffline = powerState == ArcReactorPowerState.OFFLINE
    val rawCore = when {
        isDanger -> ReactorDangerRed
        isOffline -> Color(0xFF4A5869)
        else -> config.coreColor.takeIf { it.alpha > 0.1f } ?: ReactorCoreWhiteCyan
    }
    val rawRing = when {
        isDanger -> ReactorDangerRed.copy(alpha = 0.85f)
        isOffline -> Color(0xFF3E4C5C)
        else -> config.ringColor.takeIf { it.alpha > 0.1f } ?: ReactorRingIceCyan
    }
    val rawAccent = when {
        isDanger -> ReactorDangerRed
        isOffline -> Color(0xFF3E4C5C)
        else -> ReactorAccentBlue
    }

    val fadeMs = if (motion.reducedMotion) UltronDesignTokens.DurationReducedFade else UltronDesignTokens.DurationThemeFade
    val coreColor by animateColorAsState(rawCore, tween(fadeMs, easing = FastOutSlowInEasing), label = "rc_core")
    val ringColor by animateColorAsState(rawRing, tween(fadeMs, easing = FastOutSlowInEasing), label = "rc_ring")
    val accentColor by animateColorAsState(rawAccent, tween(fadeMs, easing = FastOutSlowInEasing), label = "rc_accent")

    val polygonSides = when (config.design) {
        ArcReactorDesign.HEXAGONAL -> 6
        ArcReactorDesign.CYBER -> 8
        ArcReactorDesign.CUSTOM -> when (config.customShape) {
            ArcReactorCustomShape.HEX -> 6
            ArcReactorCustomShape.DIAMOND -> 4
            else -> 0
        }
        else -> 0
    }

    Canvas(
        modifier = modifier.offset {
            IntOffset(
                x = config.offsetXDp.dp.toPx().roundToInt(),
                y = config.offsetYDp.dp.toPx().roundToInt()
            )
        }
    ) {
        val r = size.minDimension * 0.46f
        drawPrecisionArcReactor(
            center = center,
            radius = r,
            ringRotationDeg = ringRotationDeg,
            audioLevel = smoothedAudio,
            pulsePhase = pulsePhase,
            coreColor = coreColor,
            ringColor = ringColor,
            accentColor = accentColor,
            powerScale = if (isOffline) 0.45f else activation,
            polygonSides = polygonSides,
            design = config.design,
            coreBrightness = config.coreBrightness,
            glowScale = config.glowIntensity * 0.28f,
            showParticles = config.showParticles,
            particleIntensity = config.particleIntensity
        )
    }
}

private fun buildPolygonPath(center: Offset, radius: Float, sides: Int): Path {
    val path = Path()
    for (i in 0 until sides) {
        val ang = (-90f + i * (360f / sides)) * REACTOR_DEG_TO_RAD
        val x = center.x + radius * cos(ang)
        val y = center.y + radius * sin(ang)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}
