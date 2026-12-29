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
import androidx.compose.ui.draw.scale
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
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisIce
import com.example.ui.theme.JarvisVoid
import com.example.ui.theme.LocalUltronMotionConfig
import com.example.ui.theme.UltronCrimson
import kotlin.math.cos
import kotlin.math.sin

private const val DEG_TO_RAD = (Math.PI / 180.0).toFloat()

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
    avatarStyle: String = if (feminineProfile) "AVATAR_FEMALE" else "AVATAR_ULTRON_3D",
    eyeColorId: String = "CYAN",
    customAvatarUri: String = "",
    avatarScale: Float = 1f,
    modifier: Modifier = Modifier
) {
    val motion = LocalUltronMotionConfig.current
    val animateAvatar = motion.allowInfiniteAmbient && visualEffects != "MINIMAL"
    val orbitDeg: Float
    val counterOrbitDeg: Float
    val sweepDeg: Float
    val pulse: Float
    val blinkClock: Float
    if (animateAvatar) {
        val transition = rememberInfiniteTransition(label = "ultronAvatarHolo")
        val o by transition.animateFloat(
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
        val co by transition.animateFloat(
            initialValue = 360f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(tween(22000, easing = LinearEasing)),
            label = "avatarCounterOrbit"
        )
        val sw by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(3800, easing = LinearEasing)),
            label = "scanSweep"
        )
        val p by transition.animateFloat(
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
        val b by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing)),
            label = "avatarBlink"
        )
        orbitDeg = o
        counterOrbitDeg = co
        sweepDeg = sw
        pulse = p
        blinkClock = b
    } else {
        orbitDeg = 0f
        counterOrbitDeg = 0f
        sweepDeg = 0f
        pulse = 1.0f
        blinkClock = 0f
    }

    val baseEyeColor = when (eyeColorId.uppercase()) {
        "CRIMSON", "RED" -> UltronCrimson
        "EMERALD", "GREEN" -> JarvisEmerald
        "AMBER", "GOLD", "YELLOW" -> JarvisAmber
        "ICE", "WHITE" -> JarvisArcWhite
        "PURPLE", "VIOLET" -> Color(0xFFB388FF)
        else -> accentPrimary
    }

    val eyeTargetColor = when (state) {
        VoiceCoreState.LISTENING -> if (eyeColorId.uppercase() == "CYAN") JarvisEmerald else baseEyeColor
        VoiceCoreState.THINKING -> UltronCrimson
        VoiceCoreState.SPEAKING -> JarvisArcWhite
        VoiceCoreState.ERROR -> UltronCrimson
        VoiceCoreState.IDLE -> baseEyeColor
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
    val eyeBrushCacheKey = remember(eyeGlow) {
        Triple(eyeGlow, Color.White, Color.Transparent)
    }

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

    val fallbackDrawable = when (avatarStyle.uppercase()) {
        "AVATAR_FEMALE" -> R.drawable.img_ultron_avatar_female_1798521781819
        "AVATAR_MALE" -> R.drawable.img_ultron_avatar_male_1798521781095
        "AVATAR_ANDROID" -> R.drawable.ultron_avatar_android_1798532011269
        "AVATAR_HOLO" -> R.drawable.ultron_avatar_holo_1798532010553
        else -> R.drawable.img_ultron_avatar_3d_1798528984119
    }
    val imageModel: Any = if (avatarStyle.equals("CUSTOM", ignoreCase = true) && customAvatarUri.isNotBlank()) {
        customAvatarUri
    } else {
        fallbackDrawable
    }
    val previewPainter = if (LocalInspectionMode.current) painterResource(fallbackDrawable) else null
    val isCustom = avatarStyle.equals("CUSTOM", ignoreCase = true) && customAvatarUri.isNotBlank()

    Box(
        modifier = modifier.scale(avatarScale.coerceIn(0.75f, 1.25f)),
        contentAlignment = Alignment.Center
    ) {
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
                model = imageModel,
                contentDescription = "ULTRON $avatarStyle AI core",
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

            // Reactive glowing eyes overlay aligned per portrait style (skip on arbitrary custom photo)
            if (!isCustom) {
                val (eyeYFactor, eyeXFactor) = when (avatarStyle.uppercase()) {
                    "AVATAR_FEMALE" -> 0.175f to 0.155f
                    "AVATAR_MALE" -> 0.19f to 0.145f
                    "AVATAR_ANDROID" -> 0.195f to 0.148f
                    "AVATAR_HOLO" -> 0.195f to 0.145f
                    else -> 0.21f to 0.145f
                }
                val eyeY = c.y - r * eyeYFactor
                val eyeXOffset = r * eyeXFactor
                val eyeIntensity = when (state) {
                    VoiceCoreState.SPEAKING -> 0.62f + clampedVoice * 0.36f
                    VoiceCoreState.LISTENING -> 0.56f + clampedVoice * 0.40f
                    VoiceCoreState.THINKING -> 0.68f + (pulse - 0.88f)
                    else -> 0.40f + (pulse - 0.88f) * 0.55f
                }.coerceIn(0.22f, 0.98f)

                val eyeR = r * 0.145f * eyeOpen
                val eyeBrushColors = listOf(
                    eyeBrushCacheKey.second.copy(alpha = eyeIntensity * 0.72f),
                    eyeBrushCacheKey.first.copy(alpha = eyeIntensity * 0.65f),
                    eyeBrushCacheKey.third
                )
                for (sideIdx in 0..1) {
                    val side = if (sideIdx == 0) -1f else 1f
                    val ex = c.x + side * eyeXOffset
                    val eyeCenter = Offset(ex, eyeY)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = eyeBrushColors,
                            center = eyeCenter,
                            radius = eyeR
                        ),
                        radius = eyeR,
                        center = eyeCenter,
                        blendMode = BlendMode.Plus
                    )
                }
            }

            // Rotating radial scanner sweep wedge
            if (visualEffects != "MINIMAL" && motion.allowParticlesAndScan) {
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
            if (visualEffects == "FULL" && motion.allowParticlesAndScan) {
                for (idx in particles.indices) {
                    val p = particles[idx]
                    val angleRad = (p[0] + orbitDeg * p[2]) * DEG_TO_RAD
                    val pr = outerR * p[1]
                    val px = c.x + pr * cos(angleRad)
                    val py = c.y + pr * sin(angleRad)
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
 * Unified brand emblem entrypoint: delegates to the new original ULTRON AI metallic
 * shield emblem so every existing header, dock, and screen stays brand-consistent.
 */
@Composable
fun UltronHexEmblemCanvas(
    modifier: Modifier = Modifier,
    primaryColor: Color = JarvisCyan,
    accentColor: Color = UltronCrimson,
    state: UltronLogoState = UltronLogoState.IDLE
) {
    UltronBrandEmblem(
        modifier = modifier,
        state = state,
        primaryColor = primaryColor,
        alertColor = accentColor
    )
}
