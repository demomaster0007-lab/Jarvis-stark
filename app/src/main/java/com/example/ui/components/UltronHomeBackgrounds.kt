package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalUltronMotionConfig
import com.example.ui.theme.LocalUltronThemeTokens
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * 6 quiet, restrained animated background choices for the Home screen.
 * GPU-drawn via Canvas at low alpha; automatically paused when reducedMotion is enabled.
 */
enum class UltronHomeBackgroundPreset(val id: String, val label: String) {
    QUIET_VOID("QUIET_VOID", "Void"),
    DEEP_GRADIENT("DEEP_GRADIENT", "Horizon"),
    HORIZON_GRID("HORIZON_GRID", "Grid"),
    SUBTLE_RADAR("SUBTLE_RADAR", "Telemetry"),
    STARFIELD_CALM("STARFIELD_CALM", "Starfield"),
    CARBON_WEAVE("CARBON_WEAVE", "Carbon");

    companion object {
        fun fromId(raw: String): UltronHomeBackgroundPreset =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: DEEP_GRADIENT
    }
}

@Composable
fun UltronQuietHomeBackground(
    presetId: String,
    brightness: Float,
    modifier: Modifier = Modifier
) {
    val tokens = LocalUltronThemeTokens.current
    val motion = LocalUltronMotionConfig.current
    val preset = remember(presetId) { UltronHomeBackgroundPreset.fromId(presetId) }
    val alphaScale = brightness.coerceIn(0.15f, 1.0f)

    val phase: Float
    if (motion.allowInfiniteAmbient && preset != UltronHomeBackgroundPreset.QUIET_VOID) {
        val transition = rememberInfiniteTransition(label = "quietHomeBg")
        val p by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 60_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "bgPhase"
        )
        phase = p
    } else {
        phase = 0f
    }

    val stars = remember {
        val r = Random(77)
        List(28) { Triple(r.nextFloat(), r.nextFloat(), 0.7f + r.nextFloat() * 1.1f) }
    }

    val primary = tokens.primary
    val secondary = tokens.secondary
    val baseBg = tokens.background

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(color = baseBg)

        when (preset) {
            UltronHomeBackgroundPreset.QUIET_VOID -> {
                // Intentionally calm matte dark void with ultra-subtle vignette
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(primary.copy(alpha = 0.04f * alphaScale), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.4f),
                        radius = size.maxDimension * 0.65f
                    )
                )
            }

            UltronHomeBackgroundPreset.DEEP_GRADIENT -> {
                val shift = sin(phase * Math.PI * 2.0).toFloat() * size.width * 0.05f
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primary.copy(alpha = 0.14f * alphaScale),
                            secondary.copy(alpha = 0.05f * alphaScale),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f + shift, size.height * 0.34f),
                        radius = size.maxDimension * 0.72f
                    )
                )
            }

            UltronHomeBackgroundPreset.HORIZON_GRID -> {
                val stepPx = 36.dp.toPx()
                val drift = (phase * stepPx) % stepPx
                val lineColor = primary.copy(alpha = 0.06f * alphaScale)
                var x = drift
                while (x < size.width) {
                    drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 0.75.dp.toPx())
                    x += stepPx
                }
                var y = drift
                while (y < size.height) {
                    drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 0.75.dp.toPx())
                    y += stepPx
                }
            }

            UltronHomeBackgroundPreset.SUBTLE_RADAR -> {
                val c = Offset(size.width * 0.5f, size.height * 0.38f)
                val maxR = size.minDimension * 0.68f
                for (i in 1..4) {
                    drawCircle(
                        color = primary.copy(alpha = (0.07f - i * 0.01f).coerceAtLeast(0.02f) * alphaScale),
                        radius = maxR * (i / 4f),
                        center = c,
                        style = Stroke(width = 0.8.dp.toPx())
                    )
                }
                rotate(degrees = phase * 360f, pivot = c) {
                    val ang = 0f
                    drawLine(
                        color = secondary.copy(alpha = 0.10f * alphaScale),
                        start = c,
                        end = Offset(c.x + maxR * cos(ang), c.y + maxR * sin(ang)),
                        strokeWidth = 1.dp.toPx()
                    )
                }
            }

            UltronHomeBackgroundPreset.STARFIELD_CALM -> {
                stars.forEachIndexed { idx, (fx, fy, rad) ->
                    val driftY = (fy + phase * (0.08f + (idx % 3) * 0.03f)) % 1f
                    drawCircle(
                        color = (if (idx % 2 == 0) Color.White else secondary).copy(alpha = (0.14f + (idx % 4) * 0.05f) * alphaScale),
                        radius = rad.dp.toPx(),
                        center = Offset(size.width * fx, size.height * driftY)
                    )
                }
            }

            UltronHomeBackgroundPreset.CARBON_WEAVE -> {
                val step = 18.dp.toPx()
                val strokeColor = tokens.textPrimary.copy(alpha = 0.035f * alphaScale)
                var d = -size.height
                while (d < size.width + size.height) {
                    drawLine(strokeColor, Offset(d, 0f), Offset(d + size.height, size.height), strokeWidth = 1.dp.toPx())
                    d += step
                }
            }
        }
    }
}
