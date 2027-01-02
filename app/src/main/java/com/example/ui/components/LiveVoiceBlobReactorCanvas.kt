package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.engine.VoiceCoreState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val BlobBlue = Color(0xFF2F80FF)
private val BlobElectric = Color(0xFF4BA3FF)
private val BlobIndigo = Color(0xFF635BFF)
private val BlobViolet = Color(0xFF9B4DFF)
private val ReactorCyan = Color(0xFF6CF6FF)
private val ReactorWhite = Color(0xFFF3FDFF)

/**
 * Pure helper to format the greeting headline on the Live Voice screen.
 * Examples:
 *  - "Rahul" -> "Hi Rahul Ji, let's talk"
 *  - "sir" -> "Hi Sir Ji, let's talk"
 *  - "Amina Ji" -> "Hi Amina Ji, let's talk"
 *  - "" -> "Hi there, let's talk"
 */
fun formatLiveVoiceGreeting(preferredName: String): String {
    val cleaned = preferredName.trim().replace(Regex("\\s+"), " ")
    if (cleaned.isBlank()) return "Hi there, let's talk"
    val titled = cleaned.split(" ").joinToString(" ") { part ->
        part.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }
    return if (titled.endsWith(" Ji", ignoreCase = true) || titled.equals("Ji", ignoreCase = true)) {
        "Hi $titled, let's talk"
    } else {
        "Hi $titled Ji, let's talk"
    }
}

/**
 * Google Search Live-style horizontal cluster of 5 soft glowing blue→violet blobs/pills,
 * each with a bright miniature arc reactor (white-cyan core, concentric rings, thin energy spokes)
 * visibly glowing through the blob and pulsing smoothly with live mic RMS or assistant audio level.
 *
 * Renders a calm static version when [reducedMotion] is true.
 */
@Composable
fun LiveVoiceBlobReactorCanvas(
    coreState: VoiceCoreState,
    audioLevel: Float,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val smoothedLevel by animateFloatAsState(
        targetValue = audioLevel.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = if (reducedMotion) 200 else 80),
        label = "live_voice_rms"
    )

    val phase: Float
    val rotationDeg: Float
    if (reducedMotion) {
        phase = 0.6f
        rotationDeg = 0f
    } else {
        val transition = rememberInfiniteTransition(label = "live_voice_reactor")
        val animatedPhase by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "blob_phase"
        )
        val animatedRot by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 9000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "reactor_rot"
        )
        phase = animatedPhase
        rotationDeg = animatedRot
    }

    val activityBoost = when (coreState) {
        VoiceCoreState.LISTENING -> 0.25f + smoothedLevel * 0.95f
        VoiceCoreState.SPEAKING -> 0.30f + smoothedLevel * 1.0f
        VoiceCoreState.THINKING -> 0.42f
        VoiceCoreState.ERROR -> 0.15f
        VoiceCoreState.IDLE -> 0.08f + smoothedLevel * 0.3f
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val blobCount = 5
        val baseSpacing = (w * 0.165f).coerceAtMost(h * 0.62f)
        val baseBlobWidth = (baseSpacing * 0.72f).coerceIn(24f, 92f)
        val baseBlobHeight = (h * 0.24f).coerceIn(36f, 118f)

        // Wide soft ambient blue->violet glow behind the entire cluster
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    BlobBlue.copy(alpha = (0.18f + activityBoost * 0.16f).coerceIn(0f, 0.45f)),
                    BlobViolet.copy(alpha = (0.12f + activityBoost * 0.12f).coerceIn(0f, 0.32f)),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = minOf(w * 0.52f, h * 0.72f)
            ),
            center = Offset(cx, cy),
            radius = minOf(w * 0.52f, h * 0.72f)
        )

        val profileWeights = floatArrayOf(0.66f, 0.92f, 1.18f, 0.92f, 0.66f)
        val phaseOffsets = floatArrayOf(0.0f, 1.1f, 2.2f, 3.3f, 4.4f)

        for (i in 0 until blobCount) {
            val idxFromCenter = i - (blobCount - 1) / 2f
            val wave = if (reducedMotion) 0.15f else sin(phase + phaseOffsets[i])
            val secondaryWave = if (reducedMotion) 0f else cos(phase * 1.6f + i * 0.9f)

            val centerX = cx + idxFromCenter * baseSpacing + secondaryWave * (if (reducedMotion) 0f else 5f * activityBoost)
            val centerY = cy + wave * (if (reducedMotion) 0f else (8f + 16f * activityBoost))

            val heightMultiplier = profileWeights[i] * (0.86f + activityBoost * (0.72f + 0.34f * wave))
            val blobW = baseBlobWidth * (0.94f + 0.12f * profileWeights[i] + activityBoost * 0.16f)
            val blobH = (baseBlobHeight * heightMultiplier).coerceIn(blobW * 1.05f, h * 0.86f)
            val corner = blobW * 0.5f

            val colorProgress = i.toFloat() / (blobCount - 1).coerceAtLeast(1)
            val topColor = lerpColor(BlobElectric, BlobViolet, colorProgress)
            val bottomColor = lerpColor(BlobBlue, BlobIndigo, colorProgress)

            // 1. Soft outer halo behind blob (fakes smooth GPU blur at 60-120fps)
            val haloPad = blobW * (0.34f + activityBoost * 0.18f)
            drawRoundRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        topColor.copy(alpha = (0.34f + activityBoost * 0.24f).coerceIn(0f, 0.68f)),
                        bottomColor.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = Offset(centerX, centerY),
                    radius = maxOf(blobW, blobH) * 0.85f
                ),
                topLeft = Offset(centerX - blobW * 0.5f - haloPad, centerY - blobH * 0.5f - haloPad),
                size = Size(blobW + haloPad * 2f, blobH + haloPad * 2f),
                cornerRadius = CornerRadius(corner + haloPad, corner + haloPad)
            )

            // 2. Miniature glowing Arc Reactor centered inside/behind the blob
            val reactorRadius = (blobW * 0.36f).coerceIn(10f, 34f) * (0.92f + activityBoost * 0.18f)
            val spinDir = if (i % 2 == 0) 1f else -1f
            drawMiniArcReactor(
                center = Offset(centerX, centerY),
                radius = reactorRadius,
                rotationDeg = rotationDeg * spinDir + i * 24f,
                energy = (0.48f + activityBoost * 0.52f).coerceIn(0.3f, 1.0f),
                accentTint = if (coreState == VoiceCoreState.ERROR) Color(0xFFFF6B81) else ReactorCyan
            )

            // 3. Translucent soft glowing blue->violet pill blob layered around the reactor so reactor glows through
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        topColor.copy(alpha = 0.62f),
                        lerpColor(topColor, ReactorCyan, 0.22f).copy(alpha = 0.34f),
                        bottomColor.copy(alpha = 0.68f)
                    ),
                    startY = centerY - blobH * 0.5f,
                    endY = centerY + blobH * 0.5f
                ),
                topLeft = Offset(centerX - blobW * 0.5f, centerY - blobH * 0.5f),
                size = Size(blobW, blobH),
                cornerRadius = CornerRadius(corner, corner)
            )

            // 4. Re-stamp bright white-cyan arc reactor core spark right through the center for unmistakable glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ReactorWhite.copy(alpha = (0.78f + activityBoost * 0.22f).coerceIn(0f, 1f)),
                        ReactorCyan.copy(alpha = (0.48f + activityBoost * 0.30f).coerceIn(0f, 0.85f)),
                        Color.Transparent
                    ),
                    center = Offset(centerX, centerY),
                    radius = reactorRadius * 0.72f
                ),
                center = Offset(centerX, centerY),
                radius = reactorRadius * 0.72f
            )
        }
    }
}

private fun DrawScope.drawMiniArcReactor(
    center: Offset,
    radius: Float,
    rotationDeg: Float,
    energy: Float,
    accentTint: Color
) {
    // Outer ring glow
    drawCircle(
        color = accentTint.copy(alpha = 0.42f * energy),
        radius = radius * 1.18f,
        center = center,
        style = Stroke(width = (radius * 0.10f).coerceAtLeast(1.2f))
    )
    // Primary concentric ring
    drawCircle(
        color = ReactorWhite.copy(alpha = 0.72f * energy),
        radius = radius * 0.88f,
        center = center,
        style = Stroke(width = (radius * 0.08f).coerceAtLeast(1.0f))
    )
    // Inner concentric ring
    drawCircle(
        color = accentTint.copy(alpha = 0.85f * energy),
        radius = radius * 0.54f,
        center = center,
        style = Stroke(width = (radius * 0.07f).coerceAtLeast(1.0f))
    )
    // 8 thin radial energy spokes
    val spokeCount = 8
    val rotRad = rotationDeg * PI / 180.0
    val spokeStroke = (radius * 0.055f).coerceAtLeast(0.8f)
    for (s in 0 until spokeCount) {
        val angle = rotRad + s * (2.0 * PI / spokeCount)
        val innerR = radius * 0.28f
        val outerR = radius * 1.06f
        val p1 = Offset(
            center.x + (cos(angle) * innerR).toFloat(),
            center.y + (sin(angle) * innerR).toFloat()
        )
        val p2 = Offset(
            center.x + (cos(angle) * outerR).toFloat(),
            center.y + (sin(angle) * outerR).toFloat()
        )
        drawLine(
            color = accentTint.copy(alpha = 0.78f * energy),
            start = p1,
            end = p2,
            strokeWidth = spokeStroke
        )
    }
    // Bright white-cyan core
    drawCircle(
        color = ReactorWhite.copy(alpha = 0.92f * energy),
        radius = radius * 0.28f,
        center = center
    )
}

private fun lerpColor(start: Color, end: Color, fraction: Float): Color {
    val t = fraction.coerceIn(0f, 1f)
    return Color(
        red = start.red + (end.red - start.red) * t,
        green = start.green + (end.green - start.green) * t,
        blue = start.blue + (end.blue - start.blue) * t,
        alpha = start.alpha + (end.alpha - start.alpha) * t
    )
}
