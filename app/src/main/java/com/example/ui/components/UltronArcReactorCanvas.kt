package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.example.engine.ArcReactorConfig
import com.example.engine.ArcReactorCustomShape
import com.example.engine.ArcReactorDesign
import com.example.engine.ArcReactorPowerState
import com.example.ui.theme.LocalUltronMotionConfig
import com.example.ui.theme.UltronCrimson
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val REACTOR_DEG_TO_RAD = (PI / 180.0).toFloat()

/**
 * Returns a concise human-readable label for the 9-stage cinematic reactor activation sequence.
 */
fun reactorActivationStageLabel(progress: Float): String = when {
    progress < 0.11f -> "Stage 1/9 • Dormant Core"
    progress < 0.22f -> "Stage 2/9 • Indicator Dots"
    progress < 0.36f -> "Stage 3/9 • Inner Rings Online"
    progress < 0.50f -> "Stage 4/9 • Outer Housing Locked"
    progress < 0.64f -> "Stage 5/9 • Circuit Conduits"
    progress < 0.76f -> "Stage 6/9 • Core Ignition"
    progress < 0.88f -> "Stage 7/9 • Energy Pulse Wave"
    progress < 0.99f -> "Stage 8/9 • Stabilizing Output"
    else -> "Stage 9/9 • Continuous Idle"
}

/**
 * Real GPU-accelerated procedural renderer for all 10 original Arc Reactor designs,
 * 9 live power states, and a 9-stage cinematic activation sequence.
 * Respects reduced-motion and low-power settings.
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
    val speedMult = (config.rotationSpeed * powerState.speedMultiplier).coerceIn(0.15f, 4.0f)
    val pulseMult = (config.pulseSpeed * powerState.speedMultiplier).coerceIn(0.2f, 3.5f)

    // 9-stage cinematic activation progress (1f = fully online continuous idle)
    val activationAnim = remember { Animatable(1f) }
    LaunchedEffect(activationKey, motion.allowInfiniteAmbient) {
        if (activationKey > 0 && motion.allowInfiniteAmbient && powerState != ArcReactorPowerState.OFFLINE) {
            activationAnim.snapTo(0f)
            activationAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 2200, easing = FastOutSlowInEasing)
            )
        } else {
            activationAnim.snapTo(1f)
        }
    }
    val activation = activationAnim.value
    LaunchedEffect(activation) {
        onActivationProgress?.invoke(activation)
    }

    val phaseA: Float
    val phaseB: Float
    val pulse: Float
    val wave: Float
    if (shouldAnimate) {
        val transition = rememberInfiniteTransition(label = "ultronArcReactor")
        val a by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                tween(durationMillis = (9000f / speedMult).toInt().coerceIn(1400, 18000), easing = LinearEasing)
            ),
            label = "reactorSpinA"
        )
        val b by transition.animateFloat(
            initialValue = 360f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                tween(durationMillis = (12500f / speedMult).toInt().coerceIn(2000, 22000), easing = LinearEasing)
            ),
            label = "reactorSpinB"
        )
        val p by transition.animateFloat(
            initialValue = 0.84f,
            targetValue = 1.16f,
            animationSpec = infiniteRepeatable(
                tween(durationMillis = (1300f / pulseMult).toInt().coerceIn(260, 2600), easing = FastOutSlowInEasing),
                RepeatMode.Reverse
            ),
            label = "reactorPulse"
        )
        val w by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                tween(durationMillis = (1800f / pulseMult).toInt().coerceIn(450, 3200), easing = LinearEasing)
            ),
            label = "reactorWave"
        )
        phaseA = a
        phaseB = b
        pulse = p
        wave = w
    } else {
        phaseA = 18f
        phaseB = -12f
        pulse = 1f
        wave = 0.35f
    }

    val rawCore = when (powerState) {
        ArcReactorPowerState.WARNING -> UltronCrimson
        ArcReactorPowerState.OFFLINE -> Color(0xFF455A64)
        else -> config.coreColor
    }
    val rawRing = when (powerState) {
        ArcReactorPowerState.WARNING -> Color(0xFFFF6D00)
        ArcReactorPowerState.OFFLINE -> Color(0xFF263238)
        else -> config.ringColor
    }
    val coreColor by animateColorAsState(rawCore, tween(280), label = "reactorCoreColor")
    val ringColor by animateColorAsState(rawRing, tween(280), label = "reactorRingColor")
    val clampedAudio = audioLevel.coerceIn(0f, 1f)
    val glow = (config.glowIntensity * powerState.glowMultiplier + clampedAudio * 0.4f).coerceIn(0.15f, 1.8f)

    // Pre-allocated deterministic particle seeds to prevent GC inside onDraw
    val particleSeeds = remember {
        val rng = java.util.Random(1337)
        Array(20) {
            floatArrayOf(
                rng.nextFloat() * 360f,
                0.38f + rng.nextFloat() * 0.56f,
                0.5f + rng.nextFloat() * 1.4f,
                1.2f + rng.nextFloat() * 2.0f
            )
        }
    }

    // Stage multipliers derived from 9-stage activation progress
    val dotsStage = ((activation - 0.10f) / 0.14f).coerceIn(0f, 1f)
    val ringStage = ((activation - 0.22f) / 0.30f).coerceIn(0.08f, 1f)
    val coreStage = ((activation - 0.58f) / 0.20f).coerceIn(0.12f, 1f)
    val flareStage = ((activation - 0.72f) / 0.24f).coerceIn(0f, 1f)
    val burstProgress = if (activation in 0.72f..0.94f) (activation - 0.72f) / 0.22f else -1f

    Canvas(modifier = modifier) {
        val c = center
        val r = size.minDimension * 0.46f
        if (r <= 2f) return@Canvas

        // Stage 1: Dark metallic housing backdrop
        if (config.backgroundAlpha > 0.01f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF0A1420).copy(alpha = config.backgroundAlpha),
                        Color(0xFF03080F).copy(alpha = config.backgroundAlpha * 0.92f),
                        Color.Transparent
                    ),
                    center = c,
                    radius = r * 1.08f
                ),
                radius = r * 1.08f,
                center = c
            )
        }

        // Ambient core glow halo scaled by activation core ignition
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    coreColor.copy(alpha = (0.34f * glow * coreStage).coerceIn(0f, 0.76f)),
                    ringColor.copy(alpha = (0.16f * glow * ringStage).coerceIn(0f, 0.44f)),
                    Color.Transparent
                ),
                center = c,
                radius = r * (1.02f + clampedAudio * 0.14f)
            ),
            radius = r * (1.02f + clampedAudio * 0.14f),
            center = c
        )

        // Stage 2: Micro indicator dots around outer titanium bezel
        if (dotsStage > 0.02f) {
            val totalDots = 12
            val litDots = (totalDots * dotsStage).toInt().coerceAtLeast(1)
            for (i in 0 until litDots) {
                val ang = (-90f + i * (360f / totalDots)) * REACTOR_DEG_TO_RAD
                val dotPos = Offset(c.x + r * 0.99f * cos(ang), c.y + r * 0.99f * sin(ang))
                drawCircle(
                    color = coreColor.copy(alpha = (0.78f * dotsStage).coerceIn(0f, 0.9f)),
                    radius = 1.6.dp.toPx(),
                    center = dotPos,
                    blendMode = BlendMode.Plus
                )
            }
        }

        // Stages 3-5: Dispatch distinct architectural geometry per design
        val effectiveGlow = glow * ringStage
        when (config.design) {
            ArcReactorDesign.CLASSIC_CIRCULAR -> drawClassicArc(c, r, phaseA, phaseB, coreColor, ringColor, effectiveGlow)
            ArcReactorDesign.MARK_PRECISION -> drawMarkPrecision(c, r, phaseA, phaseB, coreColor, ringColor, effectiveGlow)
            ArcReactorDesign.HEXAGONAL -> drawPolygonReactor(c, r, 6, phaseA, phaseB, coreColor, ringColor, effectiveGlow)
            ArcReactorDesign.QUANTUM -> drawQuantumGyro(c, r, phaseA, phaseB, coreColor, ringColor, effectiveGlow)
            ArcReactorDesign.PLASMA -> drawPlasmaCore(c, r, phaseA, phaseB, wave, coreColor, ringColor, effectiveGlow)
            ArcReactorDesign.CYBER -> drawCyberCircuit(c, r, phaseA, phaseB, coreColor, ringColor, effectiveGlow)
            ArcReactorDesign.NANO -> drawNanoMatrix(c, r, phaseA, phaseB, coreColor, ringColor, effectiveGlow)
            ArcReactorDesign.HOLOGRAPHIC -> drawHolographicReactor(c, r, phaseA, phaseB, wave, coreColor, ringColor, effectiveGlow)
            ArcReactorDesign.ULTRON_SIGNATURE -> drawUltronSignature(c, r, phaseA, phaseB, coreColor, ringColor, effectiveGlow)
            ArcReactorDesign.CUSTOM -> when (config.customShape) {
                ArcReactorCustomShape.CIRCULAR -> drawClassicArc(c, r, phaseA, phaseB, coreColor, ringColor, effectiveGlow)
                ArcReactorCustomShape.HEX -> drawPolygonReactor(c, r, 6, phaseA, phaseB, coreColor, ringColor, effectiveGlow)
                ArcReactorCustomShape.DIAMOND -> drawPolygonReactor(c, r, 4, phaseA, phaseB, coreColor, ringColor, effectiveGlow)
                ArcReactorCustomShape.HYBRID -> drawUltronSignature(c, r, phaseA, phaseB, coreColor, ringColor, effectiveGlow)
            }
        }

        // Metallic specular bezel sheen sweep (volumetric studio depth)
        if (motion.allowParticlesAndScan && powerState != ArcReactorPowerState.OFFLINE) {
            rotate(phaseA * 0.45f, c) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0f to Color.Transparent,
                        0.08f to Color.White.copy(alpha = 0.22f * ringStage),
                        0.16f to Color.Transparent
                    ),
                    startAngle = 0f,
                    sweepAngle = 60f,
                    useCenter = false,
                    topLeft = Offset(c.x - r * 0.94f, c.y - r * 0.94f),
                    size = Size(r * 1.88f, r * 1.88f),
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round),
                    blendMode = BlendMode.Plus
                )
            }
        }

        // Stage 7: High-energy activation shockwave burst
        if (burstProgress >= 0f) {
            drawCircle(
                color = Color.White.copy(alpha = (1f - burstProgress) * 0.72f),
                radius = r * (0.2f + burstProgress * 0.88f),
                center = c,
                style = Stroke(width = (3.4f * (1f - burstProgress * 0.6f)).dp.toPx()),
                blendMode = BlendMode.Plus
            )
        }

        // Expanding outward energy wave (gated by motion & active state)
        if (shouldAnimate && activation > 0.78f && powerState != ArcReactorPowerState.STANDBY) {
            val waveR = r * (0.28f + wave * 0.68f)
            val waveAlpha = ((1f - wave) * 0.42f * glow).coerceIn(0f, 0.55f)
            drawCircle(
                color = coreColor.copy(alpha = waveAlpha),
                radius = waveR,
                center = c,
                style = Stroke(width = 1.6.dp.toPx())
            )
        }

        // Travelling light particles
        if (motion.allowParticlesAndScan && config.particleIntensity > 0.05f && powerState != ArcReactorPowerState.OFFLINE && activation > 0.4f) {
            val count = (particleSeeds.size * config.particleIntensity).toInt().coerceIn(0, particleSeeds.size)
            for (i in 0 until count) {
                val seed = particleSeeds[i]
                val ang = (seed[0] + phaseA * seed[2]) * REACTOR_DEG_TO_RAD
                val pr = r * seed[1]
                drawCircle(
                    color = if (i % 3 == 0) Color.White.copy(alpha = 0.72f * ringStage) else coreColor.copy(alpha = 0.7f * ringStage),
                    radius = (seed[3] * 0.55f).dp.toPx(),
                    center = Offset(c.x + pr * cos(ang), c.y + pr * sin(ang)),
                    blendMode = BlendMode.Plus
                )
            }
        }

        // Subtle electrical arcs around the core
        if (shouldAnimate && config.electricArcIntensity > 0.05f && activation > 0.5f) {
            val arcCount = (4 * config.electricArcIntensity).toInt().coerceIn(1, 5)
            for (i in 0 until arcCount) {
                val baseAng = (phaseA * 1.8f + i * (360f / arcCount)) * REACTOR_DEG_TO_RAD
                val r1 = r * 0.28f
                val r2 = r * 0.44f
                val r3 = r * 0.58f
                val jitter = sin((phaseB + i * 73f) * REACTOR_DEG_TO_RAD) * 0.22f
                val p1 = Offset(c.x + r1 * cos(baseAng), c.y + r1 * sin(baseAng))
                val p2 = Offset(c.x + r2 * cos(baseAng + jitter), c.y + r2 * sin(baseAng + jitter))
                val p3 = Offset(c.x + r3 * cos(baseAng - jitter * 0.5f), c.y + r3 * sin(baseAng - jitter * 0.5f))
                val alpha = (0.45f * config.electricArcIntensity * glow * coreStage).coerceIn(0.1f, 0.85f)
                drawLine(Color.White.copy(alpha = alpha), p1, p2, 1.3.dp.toPx(), StrokeCap.Round, blendMode = BlendMode.Plus)
                drawLine(coreColor.copy(alpha = alpha), p2, p3, 1.0.dp.toPx(), StrokeCap.Round, blendMode = BlendMode.Plus)
            }
        }

        // Stages 6-9: Brilliant central plasma nucleus (pulsed by power state & live audio)
        val coreR = r * (0.21f * pulse + clampedAudio * 0.05f).coerceIn(0.14f, 0.34f) * (0.45f + 0.55f * coreStage)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = (0.95f * glow * coreStage).coerceIn(0.18f, 1f)),
                    coreColor.copy(alpha = (0.85f * glow * coreStage).coerceIn(0.14f, 0.96f)),
                    ringColor.copy(alpha = (0.35f * glow * coreStage).coerceIn(0.08f, 0.65f)),
                    Color.Transparent
                ),
                center = c,
                radius = coreR * 1.65f
            ),
            radius = coreR * 1.65f,
            center = c
        )
        drawCircle(
            color = Color.White.copy(alpha = if (powerState == ArcReactorPowerState.OFFLINE) 0.22f else (0.92f * coreStage).coerceIn(0.2f, 0.98f)),
            radius = coreR * 0.48f,
            center = c
        )

        // Subtle optical anamorphic lens-flare cross (when particles/scan enabled or high glow)
        if (motion.allowParticlesAndScan && flareStage > 0.05f && powerState != ArcReactorPowerState.OFFLINE) {
            val flareAlpha = (0.26f * flareStage * glow.coerceAtMost(1.3f)).coerceIn(0f, 0.42f)
            val spanX = r * 0.86f
            val spanY = r * 0.44f
            drawLine(
                brush = Brush.horizontalGradient(
                    listOf(Color.Transparent, coreColor.copy(alpha = flareAlpha), Color.White.copy(alpha = flareAlpha * 1.3f), coreColor.copy(alpha = flareAlpha), Color.Transparent),
                    startX = c.x - spanX,
                    endX = c.x + spanX
                ),
                start = Offset(c.x - spanX, c.y),
                end = Offset(c.x + spanX, c.y),
                strokeWidth = 1.6.dp.toPx(),
                blendMode = BlendMode.Plus
            )
            drawLine(
                brush = Brush.verticalGradient(
                    listOf(Color.Transparent, coreColor.copy(alpha = flareAlpha * 0.8f), Color.Transparent),
                    startY = c.y - spanY,
                    endY = c.y + spanY
                ),
                start = Offset(c.x, c.y - spanY),
                end = Offset(c.x, c.y + spanY),
                strokeWidth = 1.1.dp.toPx(),
                blendMode = BlendMode.Plus
            )
        }
    }
}

private fun DrawScope.drawClassicArc(
    c: Offset,
    r: Float,
    phaseA: Float,
    phaseB: Float,
    core: Color,
    ring: Color,
    glow: Float
) {
    // Metallic outer housing bezel
    drawCircle(Color(0xFF455A64).copy(alpha = 0.85f), r * 0.95f, c, style = Stroke(3.dp.toPx()))
    drawCircle(ring.copy(alpha = 0.72f), r * 0.86f, c, style = Stroke(1.8.dp.toPx()))
    // 10 classic coil segments
    rotate(phaseA * 0.3f, c) {
        for (i in 0 until 10) {
            val a = i * 36f
            drawArc(
                color = if (i % 2 == 0) core.copy(alpha = (0.82f * glow).coerceAtMost(1f)) else Color(0xFF78909C),
                startAngle = a + 4f,
                sweepAngle = 24f,
                useCenter = false,
                topLeft = Offset(c.x - r * 0.74f, c.y - r * 0.74f),
                size = Size(r * 1.48f, r * 1.48f),
                style = Stroke(5.dp.toPx(), cap = StrokeCap.Butt)
            )
        }
    }
    // Counter-rotating inner ring
    rotate(phaseB * 0.6f, c) {
        for (i in 0 until 3) {
            drawArc(
                color = core.copy(alpha = 0.85f),
                startAngle = i * 120f,
                sweepAngle = 70f,
                useCenter = false,
                topLeft = Offset(c.x - r * 0.48f, c.y - r * 0.48f),
                size = Size(r * 0.96f, r * 0.96f),
                style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}

private fun DrawScope.drawMarkPrecision(
    c: Offset,
    r: Float,
    phaseA: Float,
    phaseB: Float,
    core: Color,
    ring: Color,
    glow: Float
) {
    drawCircle(ring.copy(alpha = 0.45f), r * 0.96f, c, style = Stroke(1.5.dp.toPx()))
    rotate(phaseA * 0.5f, c) {
        for (i in 0 until 10) {
            val ang = (i * 36f) * REACTOR_DEG_TO_RAD
            val p1 = Offset(c.x + r * 0.34f * cos(ang), c.y + r * 0.34f * sin(ang))
            val p2 = Offset(c.x + r * 0.88f * cos(ang), c.y + r * 0.88f * sin(ang))
            drawLine(core.copy(alpha = (0.78f * glow).coerceAtMost(1f)), p1, p2, 3.2.dp.toPx(), StrokeCap.Round)
            drawLine(Color(0xFF90A4AE).copy(alpha = 0.7f), p1, p2, 1.dp.toPx())
        }
    }
    rotate(phaseB, c) {
        drawCircle(core.copy(alpha = 0.85f), r * 0.56f, c, style = Stroke(2.dp.toPx()))
        for (i in 0 until 5) {
            val ang = (i * 72f) * REACTOR_DEG_TO_RAD
            drawCircle(Color.White, 2.2.dp.toPx(), Offset(c.x + r * 0.56f * cos(ang), c.y + r * 0.56f * sin(ang)))
        }
    }
}

private fun DrawScope.drawPolygonReactor(
    c: Offset,
    r: Float,
    sides: Int,
    phaseA: Float,
    phaseB: Float,
    core: Color,
    ring: Color,
    glow: Float
) {
    val outer = buildPolygonPath(c, r * 0.92f, sides)
    val mid = buildPolygonPath(c, r * 0.66f, sides)
    val inner = buildPolygonPath(c, r * 0.38f, 3)

    rotate(phaseA * 0.25f, c) {
        drawPath(outer, Color(0xFF607D8B).copy(alpha = 0.8f), style = Stroke(3.dp.toPx()))
        drawPath(outer, ring.copy(alpha = (0.7f * glow).coerceAtMost(1f)), style = Stroke(1.5.dp.toPx()))
    }
    rotate(phaseB * 0.55f, c) {
        drawPath(mid, core.copy(alpha = (0.9f * glow).coerceAtMost(1f)), style = Stroke(2.5.dp.toPx()))
    }
    rotate(phaseA, c) {
        drawPath(inner, Color.White.copy(alpha = 0.9f), style = Stroke(2.dp.toPx()))
    }
}

private fun DrawScope.drawQuantumGyro(
    c: Offset,
    r: Float,
    phaseA: Float,
    phaseB: Float,
    core: Color,
    ring: Color,
    glow: Float
) {
    val rx = r * 0.94f
    val ry = r * 0.38f
    for (i in 0 until 3) {
        rotate(phaseA * (if (i % 2 == 0) 1f else -1f) + i * 60f, c) {
            drawOval(
                color = if (i == 0) core.copy(alpha = (0.9f * glow).coerceAtMost(1f)) else ring.copy(alpha = 0.78f),
                topLeft = Offset(c.x - rx, c.y - ry),
                size = Size(rx * 2f, ry * 2f),
                style = Stroke(2.2.dp.toPx())
            )
            drawCircle(
                color = Color.White,
                radius = 2.6.dp.toPx(),
                center = Offset(c.x + rx * cos(phaseB * REACTOR_DEG_TO_RAD), c.y + ry * sin(phaseB * REACTOR_DEG_TO_RAD))
            )
        }
    }
}

private fun DrawScope.drawPlasmaCore(
    c: Offset,
    r: Float,
    phaseA: Float,
    phaseB: Float,
    wave: Float,
    core: Color,
    ring: Color,
    glow: Float
) {
    for (i in 0 until 3) {
        val ratio = ((wave + i * 0.33f) % 1f)
        drawCircle(
            color = core.copy(alpha = ((1f - ratio) * 0.65f * glow).coerceIn(0f, 0.8f)),
            radius = r * (0.28f + ratio * 0.68f),
            center = c,
            style = Stroke(2.4.dp.toPx())
        )
    }
    rotate(phaseA * 1.1f, c) {
        for (i in 0 until 6) {
            drawArc(
                color = if (i % 2 == 0) Color.White.copy(alpha = 0.85f) else ring.copy(alpha = 0.82f),
                startAngle = i * 60f + phaseB * 0.3f,
                sweepAngle = 32f,
                useCenter = false,
                topLeft = Offset(c.x - r * 0.76f, c.y - r * 0.76f),
                size = Size(r * 1.52f, r * 1.52f),
                style = Stroke(3.2.dp.toPx(), cap = StrokeCap.Round),
                blendMode = BlendMode.Plus
            )
        }
    }
}

private fun DrawScope.drawCyberCircuit(
    c: Offset,
    r: Float,
    phaseA: Float,
    phaseB: Float,
    core: Color,
    ring: Color,
    glow: Float
) {
    drawPath(buildPolygonPath(c, r * 0.94f, 8), Color(0xFF455A64), style = Stroke(2.6.dp.toPx()))
    rotate(phaseA * 0.35f, c) {
        for (i in 0 until 8) {
            val ang = (i * 45f) * REACTOR_DEG_TO_RAD
            val p1 = Offset(c.x + r * 0.4f * cos(ang), c.y + r * 0.4f * sin(ang))
            val p2 = Offset(c.x + r * 0.72f * cos(ang), c.y + r * 0.72f * sin(ang))
            val p3 = Offset(c.x + r * 0.84f * cos(ang + 0.2f), c.y + r * 0.84f * sin(ang + 0.2f))
            drawLine(ring.copy(alpha = 0.8f), p1, p2, 1.8.dp.toPx())
            drawLine(core.copy(alpha = (0.9f * glow).coerceAtMost(1f)), p2, p3, 1.8.dp.toPx())
            drawCircle(core, 2.dp.toPx(), p3)
        }
    }
    rotate(phaseB * 0.7f, c) {
        drawPath(buildPolygonPath(c, r * 0.52f, 8), core.copy(alpha = 0.78f), style = Stroke(1.8.dp.toPx()))
    }
}

private fun DrawScope.drawNanoMatrix(
    c: Offset,
    r: Float,
    phaseA: Float,
    phaseB: Float,
    core: Color,
    ring: Color,
    glow: Float
) {
    rotate(phaseA * 0.6f, c) {
        for (i in 0 until 12) {
            val ang = (i * 30f) * REACTOR_DEG_TO_RAD
            val pos = Offset(c.x + r * 0.74f * cos(ang), c.y + r * 0.74f * sin(ang))
            drawCircle(if (i % 2 == 0) core.copy(alpha = 0.88f) else ring.copy(alpha = 0.72f), r * 0.11f, pos, style = Stroke(1.8.dp.toPx()))
            drawCircle(Color.White.copy(alpha = 0.8f), 1.6.dp.toPx(), pos)
        }
    }
    rotate(phaseB * 0.9f, c) {
        for (i in 0 until 6) {
            drawArc(
                color = core.copy(alpha = (0.88f * glow).coerceAtMost(1f)),
                startAngle = i * 60f,
                sweepAngle = 22f,
                useCenter = false,
                topLeft = Offset(c.x - r * 0.45f, c.y - r * 0.45f),
                size = Size(r * 0.90f, r * 0.90f),
                style = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}

private fun DrawScope.drawHolographicReactor(
    c: Offset,
    r: Float,
    phaseA: Float,
    phaseB: Float,
    wave: Float,
    core: Color,
    ring: Color,
    glow: Float
) {
    rotate(phaseA, c) {
        drawArc(
            brush = Brush.sweepGradient(0f to Color.Transparent, 0.25f to core.copy(alpha = 0.4f), 0.35f to Color.Transparent),
            startAngle = 0f,
            sweepAngle = 110f,
            useCenter = true,
            topLeft = Offset(c.x - r * 0.92f, c.y - r * 0.92f),
            size = Size(r * 1.84f, r * 1.84f),
            blendMode = BlendMode.Plus
        )
    }
    drawCircle(ring.copy(alpha = 0.45f), r * 0.92f, c, style = Stroke(1.2.dp.toPx()))
    rotate(phaseB * 0.5f, c) {
        for (deg in 0 until 360 step 15) {
            val rad = deg * REACTOR_DEG_TO_RAD
            val major = deg % 45 == 0
            val p1 = Offset(c.x + r * (if (major) 0.72f else 0.80f) * cos(rad), c.y + r * (if (major) 0.72f else 0.80f) * sin(rad))
            val p2 = Offset(c.x + r * 0.88f * cos(rad), c.y + r * 0.88f * sin(rad))
            drawLine(core.copy(alpha = if (major) 0.9f else 0.4f), p1, p2, if (major) 2.dp.toPx() else 1.dp.toPx())
        }
    }
    drawCircle(core.copy(alpha = (0.38f + wave * 0.3f) * glow.coerceAtMost(1.2f)), r * 0.52f, c, style = Stroke(1.4.dp.toPx()))
}

private fun DrawScope.drawUltronSignature(
    c: Offset,
    r: Float,
    phaseA: Float,
    phaseB: Float,
    core: Color,
    ring: Color,
    glow: Float
) {
    // Original chamfered titanium armor frame + dual crimson harmonic arcs
    drawPath(buildPolygonPath(c, r * 0.94f, 6), Color(0xFF37474F).copy(alpha = 0.92f), style = Stroke(3.6.dp.toPx()))
    drawPath(buildPolygonPath(c, r * 0.88f, 6), core.copy(alpha = (0.8f * glow).coerceAtMost(1f)), style = Stroke(1.4.dp.toPx()))

    rotate(phaseA * 0.65f, c) {
        for (i in 0 until 3) {
            drawArc(
                color = core.copy(alpha = (0.88f * glow).coerceAtMost(1f)),
                startAngle = i * 120f + 12f,
                sweepAngle = 64f,
                useCenter = false,
                topLeft = Offset(c.x - r * 0.70f, c.y - r * 0.70f),
                size = Size(r * 1.40f, r * 1.40f),
                style = Stroke(2.6.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
    rotate(phaseB * 0.95f, c) {
        for (i in 0 until 2) {
            drawArc(
                color = ring.copy(alpha = (0.86f * glow).coerceAtMost(1f)),
                startAngle = i * 180f + 30f,
                sweepAngle = 52f,
                useCenter = false,
                topLeft = Offset(c.x - r * 0.48f, c.y - r * 0.48f),
                size = Size(r * 0.96f, r * 0.96f),
                style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
    // Signature twin crown chevron ticks
    val crownY = c.y - r * 0.62f
    drawLine(ring.copy(alpha = 0.95f), Offset(c.x - r * 0.16f, crownY + r * 0.08f), Offset(c.x, crownY - r * 0.08f), 2.2.dp.toPx(), StrokeCap.Round)
    drawLine(ring.copy(alpha = 0.95f), Offset(c.x + r * 0.16f, crownY + r * 0.08f), Offset(c.x, crownY - r * 0.08f), 2.2.dp.toPx(), StrokeCap.Round)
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
