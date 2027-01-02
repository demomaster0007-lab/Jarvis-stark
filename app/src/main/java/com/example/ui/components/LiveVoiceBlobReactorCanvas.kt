package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.ui.graphics.Color
import com.example.engine.VoiceCoreState
import com.example.ui.theme.UltronDesignTokens

// Film-accurate Voice Arc Reactor colors
private val VoiceCoreWhiteCyan = Color(0xFFEAFBFF)
private val VoiceRingCyan = Color(0xFF8FE9FF)
private val VoiceAccentBlue = Color(0xFF4F8CFF)
private val VoiceDangerRed = Color(0xFFFF5A5A)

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
 * Film-accurate holographic Arc Reactor for the Live Voice screen (280–320 dp recommended):
 *  - Bright white-cyan core (#EAFBFF), 3–4 hairline concentric rings (#8FE9FF), accent (#4F8CFF)
 *  - One slow rotating segmented ring (0.5–1.2 rev/min) + calibrated radial ticks
 *  - Smooth 120ms audio-level lerp driving ring brightness and subtle tick rotation
 *  - 200ms cross-fade between IDLE, LISTENING, SPEAKING, THINKING, and ERROR states
 *  - Zero cartoon bouncing blobs or neon haze; respects [reducedMotion] (120ms cross-fade only)
 */
@Composable
fun LiveVoiceBlobReactorCanvas(
    coreState: VoiceCoreState,
    audioLevel: Float,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    // 120ms smooth lerp on live mic/speech level — never jumps
    val smoothedLevel by animateFloatAsState(
        targetValue = audioLevel.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
        label = "live_voice_audio_lerp"
    )

    val ringRotationDeg: Float
    val pulsePhase: Float
    if (reducedMotion) {
        ringRotationDeg = 0f
        pulsePhase = 0.5f
    } else {
        val transition = rememberInfiniteTransition(label = "live_voice_reactor")
        // Slow smooth 0.8–1.1 rev/min rotation
        val baseRot by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 60000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "voice_reactor_slow_rot"
        )
        val breath by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "voice_reactor_breath"
        )
        ringRotationDeg = baseRot + smoothedLevel * 20f
        pulsePhase = breath
    }

    val fadeMs = if (reducedMotion) UltronDesignTokens.DurationReducedFade else UltronDesignTokens.DurationThemeFade
    val targetCore = when (coreState) {
        VoiceCoreState.ERROR -> VoiceDangerRed
        else -> VoiceCoreWhiteCyan
    }
    val targetRing = when (coreState) {
        VoiceCoreState.ERROR -> VoiceDangerRed.copy(alpha = 0.85f)
        VoiceCoreState.LISTENING -> VoiceRingCyan
        VoiceCoreState.SPEAKING -> VoiceCoreWhiteCyan.copy(alpha = 0.92f)
        VoiceCoreState.THINKING -> VoiceAccentBlue
        VoiceCoreState.IDLE -> VoiceRingCyan.copy(alpha = 0.78f)
    }
    val targetAccent = when (coreState) {
        VoiceCoreState.ERROR -> VoiceDangerRed
        else -> VoiceAccentBlue
    }

    val coreColor by animateColorAsState(targetCore, tween(fadeMs, easing = FastOutSlowInEasing), label = "vc_core")
    val ringColor by animateColorAsState(targetRing, tween(fadeMs, easing = FastOutSlowInEasing), label = "vc_ring")
    val accentColor by animateColorAsState(targetAccent, tween(fadeMs, easing = FastOutSlowInEasing), label = "vc_accent")

    val statePower = when (coreState) {
        VoiceCoreState.SPEAKING -> (0.86f + smoothedLevel * 0.14f).coerceIn(0.86f, 1.0f)
        VoiceCoreState.LISTENING -> (0.80f + smoothedLevel * 0.20f).coerceIn(0.80f, 1.0f)
        VoiceCoreState.THINKING -> 0.84f
        VoiceCoreState.ERROR -> 0.90f
        VoiceCoreState.IDLE -> 0.72f
    }

    Canvas(modifier = modifier) {
        val r = size.minDimension * 0.45f
        drawPrecisionArcReactor(
            center = center,
            radius = r,
            ringRotationDeg = ringRotationDeg,
            audioLevel = smoothedLevel,
            pulsePhase = pulsePhase,
            coreColor = coreColor,
            ringColor = ringColor,
            accentColor = accentColor,
            powerScale = statePower,
            polygonSides = 0
        )
    }
}
