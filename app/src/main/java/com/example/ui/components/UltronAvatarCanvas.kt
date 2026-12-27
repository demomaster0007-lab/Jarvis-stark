package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.engine.VoiceCoreState
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisCoral
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisElectricBlue
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisIce
import com.example.ui.theme.UltronCrimson
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Original 3D-style holographic cybernetic AI avatar rendered procedurally via Jetpack Compose Canvas.
 * Supports masculine/feminine angular wireframe geometry, periodic eye blinks, voice-reactive
 * vocalizer lattice, and state-driven telemetry expressions (never cartoon imagery).
 */
@Composable
fun UltronAvatarCanvas(
    state: VoiceCoreState,
    audioLevel: Float,
    feminineProfile: Boolean,
    accentPrimary: Color = JarvisCyan,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "ultronAvatar")
    val orbitDeg by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(14000, easing = LinearEasing)),
        label = "avatarOrbit"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            tween(if (state == VoiceCoreState.THINKING) 520 else 1700, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "avatarPulse"
    )
    val blinkClock by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3800, easing = LinearEasing)),
        label = "avatarBlink"
    )

    val stateAccent = when (state) {
        VoiceCoreState.LISTENING -> JarvisEmerald
        VoiceCoreState.THINKING -> UltronCrimson
        VoiceCoreState.SPEAKING -> JarvisIce
        VoiceCoreState.ERROR -> JarvisCoral
        VoiceCoreState.IDLE -> accentPrimary
    }

    val clampedVoice = audioLevel.coerceIn(0f, 1f)
    // Natural periodic blink during [0.94..0.99] of blink cycle
    val eyeOpen = if (blinkClock > 0.94f && blinkClock < 0.99f) 0.16f else 1f
    val headTiltDeg = when (state) {
        VoiceCoreState.LISTENING -> -3f
        VoiceCoreState.THINKING -> 2.5f
        else -> 0f
    }

    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = size.minDimension * 0.43f

        // Background holographic depth projection field
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(stateAccent.copy(alpha = 0.24f), JarvisElectricBlue.copy(alpha = 0.06f), Color.Transparent),
                center = Offset(cx, cy),
                radius = r * 1.32f
            ),
            radius = r * 1.32f,
            center = Offset(cx, cy)
        )

        // Outer gyroscopic halo rings
        rotate(orbitDeg, pivot = Offset(cx, cy)) {
            drawArc(
                color = stateAccent.copy(alpha = 0.65f),
                startAngle = 15f,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = Offset(cx - r * 1.05f, cy - r * 1.05f),
                size = androidx.compose.ui.geometry.Size(r * 2.1f, r * 2.1f),
                style = Stroke(width = 2.4f, cap = StrokeCap.Round)
            )
            drawArc(
                color = JarvisElectricBlue.copy(alpha = 0.45f),
                startAngle = 195f,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = Offset(cx - r * 1.05f, cy - r * 1.05f),
                size = androidx.compose.ui.geometry.Size(r * 2.1f, r * 2.1f),
                style = Stroke(width = 2.4f, cap = StrokeCap.Round)
            )
        }

        // Geometric 3D wireframe visage (tilted subtly by state)
        rotate(headTiltDeg, pivot = Offset(cx, cy)) {
            val jawWidth = if (feminineProfile) r * 0.38f else r * 0.48f
            val cheekWidth = if (feminineProfile) r * 0.72f else r * 0.78f
            val templeWidth = if (feminineProfile) r * 0.64f else r * 0.70f

            val outerHead = Path().apply {
                moveTo(cx, cy - r * 0.86f)
                lineTo(cx + templeWidth, cy - r * 0.48f)
                lineTo(cx + cheekWidth, cy + r * 0.04f)
                lineTo(cx + jawWidth, cy + r * 0.64f)
                lineTo(cx, cy + r * 0.86f)
                lineTo(cx - jawWidth, cy + r * 0.64f)
                lineTo(cx - cheekWidth, cy + r * 0.04f)
                lineTo(cx - templeWidth, cy - r * 0.48f)
                close()
            }

            // Semi-translucent holographic fill
            drawPath(
                path = outerHead,
                brush = Brush.verticalGradient(
                    colors = listOf(stateAccent.copy(alpha = 0.16f), JarvisElectricBlue.copy(alpha = 0.05f))
                )
            )
            drawPath(outerHead, color = stateAccent.copy(alpha = 0.85f), style = Stroke(width = 2.6f))

            // Internal 3D facet ridge lines (brow, nose bridge, cheek struts)
            val facetStroke = Stroke(width = 1.4f)
            val meshColor = stateAccent.copy(alpha = 0.42f)
            // Center vertical crest
            drawLine(meshColor, Offset(cx, cy - r * 0.86f), Offset(cx, cy + r * 0.86f), strokeWidth = 1.3f)
            // Brow plate ridge
            drawLine(meshColor, Offset(cx - templeWidth, cy - r * 0.48f), Offset(cx, cy - r * 0.24f), strokeWidth = 1.5f)
            drawLine(meshColor, Offset(cx + templeWidth, cy - r * 0.48f), Offset(cx, cy - r * 0.24f), strokeWidth = 1.5f)
            // Cheekbone triangulation
            drawLine(meshColor, Offset(cx - cheekWidth, cy + r * 0.04f), Offset(cx, cy + r * 0.18f), strokeWidth = 1.4f)
            drawLine(meshColor, Offset(cx + cheekWidth, cy + r * 0.04f), Offset(cx, cy + r * 0.18f), strokeWidth = 1.4f)

            // Crown neural node
            drawCircle(
                color = JarvisArcWhite.copy(alpha = 0.85f),
                radius = r * 0.05f * pulse,
                center = Offset(cx, cy - r * 0.56f)
            )

            // Cybernetic Optic Visor / Eyes
            val eyeY = cy - r * 0.14f
            val eyeOffsetX = r * 0.30f
            val eyeHalfW = r * 0.15f
            val eyeHalfH = (if (feminineProfile) r * 0.075f else r * 0.06f) * eyeOpen

            listOf(-1f, 1f).forEach { side ->
                val ex = cx + side * eyeOffsetX
                val eyePath = Path().apply {
                    moveTo(ex - eyeHalfW, eyeY - side * r * 0.02f)
                    lineTo(ex, eyeY - eyeHalfH)
                    lineTo(ex + eyeHalfW, eyeY + side * r * 0.02f)
                    lineTo(ex, eyeY + eyeHalfH)
                    close()
                }
                drawPath(eyePath, color = stateAccent.copy(alpha = 0.35f))
                drawPath(eyePath, color = JarvisArcWhite, style = facetStroke)
                if (eyeOpen > 0.4f) {
                    drawCircle(
                        color = stateAccent,
                        radius = r * 0.042f * pulse,
                        center = Offset(ex, eyeY)
                    )
                }
            }

            // Voice-synchronized neural vocalizer lattice (mouth array)
            val mouthY = cy + r * 0.42f
            val barCount = 9
            val mouthSpan = r * 0.56f
            val stepX = mouthSpan / (barCount - 1)
            val startX = cx - mouthSpan / 2f
            val dynamicAmp = when (state) {
                VoiceCoreState.SPEAKING -> 0.45f + clampedVoice * 0.55f
                VoiceCoreState.LISTENING -> 0.25f + clampedVoice * 0.60f
                VoiceCoreState.THINKING -> 0.28f + 0.18f * abs(sin(Math.toRadians(orbitDeg * 3.0))).toFloat()
                else -> 0.12f
            }

            for (i in 0 until barCount) {
                val distFromCenter = abs(i - barCount / 2) / (barCount / 2f)
                val envelope = (1f - distFromCenter * 0.65f)
                val wave = 0.65f + 0.35f * cos(Math.toRadians((orbitDeg * 4.0 + i * 38.0))).toFloat()
                val h = (r * 0.03f + r * 0.14f * dynamicAmp * envelope * wave).coerceAtLeast(3f)
                val x = startX + i * stepX
                drawLine(
                    color = if (state == VoiceCoreState.SPEAKING || state == VoiceCoreState.LISTENING) JarvisArcWhite else stateAccent,
                    start = Offset(x, mouthY - h),
                    end = Offset(x, mouthY + h),
                    strokeWidth = 3.2f,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}
