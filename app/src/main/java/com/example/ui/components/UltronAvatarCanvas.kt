package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.engine.VoiceCoreState
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisIce
import com.example.ui.theme.JarvisVoid
import com.example.ui.theme.UltronCrimson
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Original 3D-sculpted humanoid AI bust framed inside multi-layered holographic rings,
 * sweeping scanner beams, orbiting particles, and state-reactive glowing eyes.
 */
@Composable
fun UltronAvatarCanvas(
    state: VoiceCoreState,
    audioLevel: Float,
    feminineProfile: Boolean,
    accentPrimary: Color = JarvisCyan,
    visualEffects: String = "FULL",
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "ultronAvatarHolo")
    val orbitDeg by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            tween(
                durationMillis = when (state) {
                    VoiceCoreState.THINKING -> 5500
                    VoiceCoreState.SPEAKING -> 8500
                    VoiceCoreState.LISTENING -> 9500
                    else -> 16000
                },
                easing = LinearEasing
            )
        ),
        label = "avatarOrbit"
    )
    val counterOrbitDeg by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(22000, easing = LinearEasing)),
        label = "avatarCounterOrbit"
    )
    val sweepDeg by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(3800, easing = LinearEasing)),
        label = "scanSweep"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            tween(
                durationMillis = if (state == VoiceCoreState.THINKING || state == VoiceCoreState.SPEAKING) 580 else 1700,
                easing = FastOutSlowInEasing
            ),
            RepeatMode.Reverse
        ),
        label = "avatarPulse"
    )
    val blinkClock by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing)),
        label = "avatarBlink"
    )

    val eyeTargetColor = when (state) {
        VoiceCoreState.LISTENING -> JarvisEmerald
        VoiceCoreState.THINKING -> UltronCrimson
        VoiceCoreState.SPEAKING -> JarvisArcWhite
        VoiceCoreState.ERROR -> UltronCrimson
        VoiceCoreState.IDLE -> accentPrimary
    }
    val ringTargetColor = when (state) {
        VoiceCoreState.THINKING -> UltronCrimson
        VoiceCoreState.ERROR -> UltronCrimson
        VoiceCoreState.LISTENING -> JarvisEmerald
        VoiceCoreState.SPEAKING -> JarvisIce
        VoiceCoreState.IDLE -> accentPrimary
    }

    val eyeGlow by animateColorAsState(eyeTargetColor, tween(260), label = "eyeGlow")
    val ringColor by animateColorAsState(ringTargetColor, tween(260), label = "ringColor")
    val clampedVoice = audioLevel.coerceIn(0f, 1f)
    val eyeOpen = if (blinkClock > 0.95f && blinkClock < 0.99f) 0.18f else 1f

    val particles = remember {
        val r = java.util.Random(42)
        List(18) {
            floatArrayOf(
                r.nextFloat() * 360f,         // base angle
                0.78f + r.nextFloat() * 0.24f, // radial multiplier
                0.5f + r.nextFloat() * 0.9f,   // speed multiplier
                1.5f + r.nextFloat() * 2.2f    // dot size
            )
        }
    }

    val drawableRes = if (feminineProfile) {
        R.drawable.img_ultron_avatar_female_1798521781819
    } else {
        R.drawable.img_ultron_avatar_3d_1798528984119
    }
    val previewPainter = if (LocalInspectionMode.current) painterResource(drawableRes) else null

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        // Inner sculpted 3D humanoid bust clipped cleanly inside the holographic viewport
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
                .clip(CircleShape)
                .background(JarvisVoid),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = drawableRes,
                contentDescription = if (feminineProfile) "ULTRON feminine 3D AI core" else "ULTRON humanoid 3D AI core",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Dynamic Holographic HUD Overlay: rotating rings, scanning beam, particles & eye luminance
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = center
            val r = size.minDimension * 0.45f
            val voiceExpansion = if (state == VoiceCoreState.LISTENING || state == VoiceCoreState.SPEAKING) {
                clampedVoice * r * 0.045f
            } else {
                0f
            }
            val outerR = r + voiceExpansion

            // Deep cyan/crimson ambient radial energy halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ringColor.copy(alpha = 0.04f),
                        ringColor.copy(alpha = 0.22f + clampedVoice * 0.14f),
                        UltronCrimson.copy(alpha = if (state == VoiceCoreState.THINKING) 0.16f else 0.06f),
                        Color.Transparent
                    ),
                    center = c,
                    radius = outerR * 1.18f
                ),
                radius = outerR * 1.18f,
                center = c
            )

            // Reactive glowing eyes overlay aligned with new 3D bust optics (blendMode Plus)
            val eyeY = c.y - r * if (feminineProfile) 0.175f else 0.21f
            val eyeXOffset = r * if (feminineProfile) 0.155f else 0.145f
            val eyeIntensity = when (state) {
                VoiceCoreState.SPEAKING -> 0.62f + clampedVoice * 0.36f
                VoiceCoreState.LISTENING -> 0.56f + clampedVoice * 0.40f
                VoiceCoreState.THINKING -> 0.68f + (pulse - 0.88f)
                else -> 0.40f + (pulse - 0.88f) * 0.55f
            }.coerceIn(0.22f, 0.98f)

            listOf(-1f, 1f).forEach { side ->
                val ex = c.x + side * eyeXOffset
                val eyeR = r * 0.145f * eyeOpen
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = eyeIntensity * 0.72f),
                            eyeGlow.copy(alpha = eyeIntensity * 0.65f),
                            Color.Transparent
                        ),
                        center = Offset(ex, eyeY),
                        radius = eyeR
                    ),
                    radius = eyeR,
                    center = Offset(ex, eyeY),
                    blendMode = BlendMode.Plus
                )
            }

            // Rotating radial scanner sweep wedge
            if (visualEffects != "MINIMAL") {
                rotate(sweepDeg, pivot = c) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            0.0f to Color.Transparent,
                            0.08f to ringColor.copy(alpha = 0.22f),
                            0.14f to Color.Transparent
                        ),
                        startAngle = 0f,
                        sweepAngle = 55f,
                        useCenter = true,
                        topLeft = Offset(c.x - outerR * 0.88f, c.y - outerR * 0.88f),
                        size = Size(outerR * 1.76f, outerR * 1.76f),
                        blendMode = BlendMode.Plus
                    )
                }
            }

            // Subtle circular frame masking bust edge into HUD titanium bezel
            drawCircle(
                color = JarvisVoid.copy(alpha = 0.7f),
                radius = r * 0.83f,
                center = c,
                style = Stroke(width = 5.dp.toPx())
            )
            drawCircle(
                color = ringColor.copy(alpha = 0.75f),
                radius = r * 0.82f,
                center = c,
                style = Stroke(width = 2.dp.toPx())
            )

            // Precision compass ring with degree ticks
            drawCircle(
                color = ringColor.copy(alpha = 0.28f),
                radius = outerR * 0.96f,
                center = c,
                style = Stroke(width = 1.4.dp.toPx())
            )
            if (visualEffects != "MINIMAL") {
                rotate(orbitDeg * 0.4f, pivot = c) {
                    for (deg in 0 until 360 step 10) {
                        val rad = Math.toRadians(deg.toDouble())
                        val major = deg % 30 == 0
                        val tickLen = if (major) 7.dp.toPx() else 3.dp.toPx()
                        val innerTickR = outerR * 0.96f - tickLen
                        val p1 = Offset(
                            c.x + innerTickR * cos(rad).toFloat(),
                            c.y + innerTickR * sin(rad).toFloat()
                        )
                        val p2 = Offset(
                            c.x + outerR * 0.96f * cos(rad).toFloat(),
                            c.y + outerR * 0.96f * sin(rad).toFloat()
                        )
                        drawLine(
                            color = if (major && deg % 90 == 0) UltronCrimson.copy(alpha = 0.85f)
                            else if (major) ringColor.copy(alpha = 0.72f)
                            else ringColor.copy(alpha = 0.28f),
                            start = p1,
                            end = p2,
                            strokeWidth = if (major) 2.dp.toPx() else 1.dp.toPx()
                        )
                    }
                }
            }

            // Counter-rotating segmented arc brackets (Cyan + Crimson accents)
            val arcOuter = Size(outerR * 2.04f, outerR * 2.04f)
            val arcOuterTopLeft = Offset(c.x - arcOuter.width / 2f, c.y - arcOuter.height / 2f)
            for (idx in 0 until 3) {
                drawArc(
                    color = ringColor.copy(alpha = 0.72f),
                    startAngle = orbitDeg + idx * 120f,
                    sweepAngle = 62f,
                    useCenter = false,
                    topLeft = arcOuterTopLeft,
                    size = arcOuter,
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            val arcCrimson = Size(outerR * 1.76f, outerR * 1.76f)
            val arcCrimsonTopLeft = Offset(c.x - arcCrimson.width / 2f, c.y - arcCrimson.height / 2f)
            for (idx in 0 until 2) {
                drawArc(
                    color = UltronCrimson.copy(alpha = if (state == VoiceCoreState.THINKING) 0.9f else 0.62f),
                    startAngle = counterOrbitDeg + idx * 180f + 25f,
                    sweepAngle = 44f,
                    useCenter = false,
                    topLeft = arcCrimsonTopLeft,
                    size = arcCrimson,
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Acoustic ripple ring during listening or speaking
            if (state == VoiceCoreState.LISTENING || state == VoiceCoreState.SPEAKING) {
                val rippleAlpha = ((1.15f - pulse) * 0.55f).coerceIn(0f, 0.55f)
                drawCircle(
                    color = eyeGlow.copy(alpha = rippleAlpha),
                    radius = outerR * (0.86f + (pulse - 0.88f) * 0.85f),
                    center = c,
                    style = Stroke(width = 2.dp.toPx())
                )
            }

            // Subtle orbiting energy particles
            if (visualEffects == "FULL") {
                particles.forEachIndexed { idx, p ->
                    val angleRad = Math.toRadians((p[0] + orbitDeg * p[2]).toDouble())
                    val pr = outerR * p[1]
                    val px = c.x + pr * cos(angleRad).toFloat()
                    val py = c.y + pr * sin(angleRad).toFloat()
                    drawCircle(
                        color = if (idx % 5 == 0) UltronCrimson.copy(alpha = 0.72f) else JarvisIce.copy(alpha = 0.68f),
                        radius = p[3].dp.toPx() * 0.45f,
                        center = Offset(px, py),
                        blendMode = BlendMode.Plus
                    )
                }
            }
        }
    }
}

/**
 * Original futuristic hexagonal AI shield emblem (zero copyrighted logos).
 */
@Composable
fun UltronHexEmblemCanvas(
    modifier: Modifier = Modifier,
    primaryColor: Color = JarvisCyan,
    accentColor: Color = UltronCrimson
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = size.minDimension * 0.42f

        val hex = Path().apply {
            for (i in 0 until 6) {
                val angle = Math.toRadians((i * 60 - 90).toDouble())
                val x = cx + r * cos(angle).toFloat()
                val y = cy + r * sin(angle).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        drawPath(hex, color = primaryColor.copy(alpha = 0.14f))
        drawPath(hex, color = primaryColor, style = Stroke(width = 1.8.dp.toPx()))

        // Inner geometric V-visor crest
        val crest = Path().apply {
            moveTo(cx - r * 0.46f, cy - r * 0.22f)
            lineTo(cx, cy + r * 0.42f)
            lineTo(cx + r * 0.46f, cy - r * 0.22f)
            moveTo(cx - r * 0.26f, cy - r * 0.22f)
            lineTo(cx, cy + r * 0.12f)
            lineTo(cx + r * 0.26f, cy - r * 0.22f)
        }
        drawPath(crest, color = JarvisArcWhite, style = Stroke(width = 1.7.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(color = accentColor, radius = r * 0.13f, center = Offset(cx, cy - r * 0.34f))
    }
}
