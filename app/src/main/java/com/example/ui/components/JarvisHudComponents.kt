package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import android.os.Build
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.engine.VoiceCoreState
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisBorderBright
import com.example.ui.theme.JarvisBorderSubtle
import com.example.ui.theme.JarvisCoral
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisGlass
import com.example.ui.theme.JarvisGlassStrong
import com.example.ui.theme.JarvisGlassTop
import com.example.ui.theme.JarvisIce
import com.example.ui.theme.JarvisSpecular
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.JarvisVoid
import com.example.ui.theme.LocalUltronMotionConfig
import com.example.ui.theme.LocalUltronThemeTokens
import com.example.ui.theme.ThemeMaterial
import com.example.ui.theme.UltronCrimson
import com.example.ui.theme.WallpaperFitMode
import com.example.ui.theme.WallpaperPreset
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun HudBackdrop(
    visualEffects: String = "FULL",
    content: @Composable BoxScope.() -> Unit
) {
    val motion = LocalUltronMotionConfig.current
    val tokens = LocalUltronThemeTokens.current
    val spec = tokens.spec
    val animSpeed = spec.animationSpeed.coerceIn(0.2f, 2.2f)
    val animOff = tokens.animationLevel.equals("OFF", true) || motion.reducedMotion
    val animateBg = !animOff && visualEffects == "FULL" && (tokens.animationLevel.equals("FULL", true) || motion.allowParticlesAndScan)
    val scanShift = if (animateBg) {
        val t = rememberInfiniteTransition(label = "hud_bg")
        val v by t.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween((9000f / animSpeed).toInt().coerceIn(2800, 18000), easing = LinearEasing)),
            label = "scan_line"
        )
        v
    } else 0.35f

    val bgBrush = when (tokens.backgroundStyle.uppercase()) {
        "SOLID" -> Brush.verticalGradient(listOf(tokens.background, tokens.background))
        else -> Brush.verticalGradient(listOf(tokens.background, tokens.secondaryBg, tokens.background))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
    ) {
        if (visualEffects != "MINIMAL") {
            val showPhotoWallpaper = tokens.backgroundStyle.equals("PHOTO", true) ||
                (tokens.backgroundStyle.equals("GRADIENT", true) && spec.wallpaperPreset == WallpaperPreset.CUSTOM_URI)
            val wallpaperModel: Any? = if (!showPhotoWallpaper) null else when (spec.wallpaperPreset) {
                WallpaperPreset.COCKPIT_HUD -> R.drawable.img_ultron_cockpit_bg_1798528984419
                WallpaperPreset.QUANTUM_NEBULA -> R.drawable.img_wallpaper_quantum_nebula_1798535960317
                WallpaperPreset.OBSIDIAN_METAL -> R.drawable.img_wallpaper_obsidian_metal_1798535961935
                WallpaperPreset.HOLO_EARTH -> R.drawable.img_ultron_holo_earth_1798528984637
                WallpaperPreset.CUSTOM_URI -> spec.customWallpaperUri.takeIf { it.isNotBlank() }
                    ?: R.drawable.img_ultron_cockpit_bg_1798528984419
                else -> R.drawable.img_wallpaper_quantum_nebula_1798535960317
            }
            if (wallpaperModel != null) {
                val previewPainter = if (LocalInspectionMode.current && wallpaperModel is Int) {
                    painterResource(id = wallpaperModel)
                } else null
                val contentScale = when (spec.wallpaperFit) {
                    WallpaperFitMode.FIT -> ContentScale.Fit
                    WallpaperFitMode.STRETCH -> ContentScale.FillBounds
                    WallpaperFitMode.FILL_CROP -> ContentScale.Crop
                }
                val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && spec.wallpaperBlur > 0.02f) {
                    Modifier.blur((spec.wallpaperBlur * 16f).dp)
                } else {
                    Modifier
                }
                AsyncImage(
                    model = wallpaperModel,
                    contentDescription = null,
                    placeholder = previewPainter,
                    error = previewPainter,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(blurModifier)
                        .alpha((if (visualEffects == "FULL") spec.wallpaperBrightness else spec.wallpaperBrightness * 0.6f).coerceIn(0.08f, 1f)),
                    contentScale = contentScale
                )
            }

            Canvas(modifier = Modifier.fillMaxSize()) {
                // Dark/light veil overlay controlling readability over wallpapers
                val overlayAlpha = spec.wallpaperOverlayAlpha.coerceIn(0f, 0.94f)
                if (overlayAlpha > 0.01f) {
                    drawRect(color = tokens.background.copy(alpha = overlayAlpha))
                }

                // Procedural surface texture for non-image wallpaper presets
                when (spec.wallpaperPreset) {
                    WallpaperPreset.PROCEDURAL_CARBON -> {
                        val gap = 14.dp.toPx()
                        var x = -size.height
                        while (x < size.width + size.height) {
                            drawLine(Color.White.copy(alpha = 0.032f), Offset(x, 0f), Offset(x + size.height, size.height), 1.2f)
                            drawLine(Color.Black.copy(alpha = 0.25f), Offset(x + gap * 0.5f, 0f), Offset(x + size.height + gap * 0.5f, size.height), 1.2f)
                            x += gap
                        }
                    }
                    WallpaperPreset.PROCEDURAL_ARCTIC -> {
                        drawRect(
                            brush = Brush.radialGradient(
                                listOf(tokens.accent.copy(alpha = 0.14f), Color.Transparent),
                                center = Offset(size.width * 0.8f, size.height * 0.15f),
                                radius = size.maxDimension * 0.7f
                            )
                        )
                    }
                    else -> Unit
                }

                val center = Offset(size.width / 2f, size.height * 0.34f)
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            tokens.glow.copy(alpha = (0.14f * tokens.glowIntensity).coerceIn(0f, 0.32f)),
                            tokens.secondary.copy(alpha = (0.04f * tokens.glowIntensity).coerceIn(0f, 0.16f)),
                            Color.Transparent
                        ),
                        center = center,
                        radius = size.maxDimension * 0.72f
                    )
                )
                // Theme-matched precision top edge horizon line
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(
                            tokens.secondary.copy(alpha = 0.55f),
                            tokens.primary.copy(alpha = 0.78f),
                            tokens.primary.copy(alpha = 0.25f),
                            tokens.primary.copy(alpha = 0.78f),
                            tokens.secondary.copy(alpha = 0.55f)
                        )
                    ),
                    start = Offset(0f, 1.5.dp.toPx()),
                    end = Offset(size.width, 1.5.dp.toPx()),
                    strokeWidth = 2.dp.toPx()
                )
                if (tokens.backgroundStyle.equals("GRID", true) ||
                    (visualEffects == "FULL" && spec.wallpaperPreset == WallpaperPreset.NEURAL_GRID && !tokens.backgroundStyle.equals("SOLID", true))
                ) {
                    val step = 36.dp.toPx()
                    val gridAlpha = if (tokens.isLight) 0.08f else 0.065f
                    var x = 0f
                    while (x < size.width) {
                        drawLine(tokens.primary.copy(alpha = gridAlpha), Offset(x, 0f), Offset(x, size.height), 1f)
                        x += step
                    }
                    var y = 0f
                    while (y < size.height) {
                        drawLine(tokens.primary.copy(alpha = gridAlpha), Offset(0f, y), Offset(size.width, y), 1f)
                        y += step
                    }
                }
                if (visualEffects == "FULL" && motion.allowParticlesAndScan && !tokens.isLight) {
                    val scanY = size.height * scanShift
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                tokens.glow.copy(alpha = (0.06f * tokens.glowIntensity).coerceIn(0.01f, 0.14f)),
                                Color.Transparent
                            ),
                            startY = scanY - 36.dp.toPx(),
                            endY = scanY + 36.dp.toPx()
                        )
                    )
                }
            }
        }
        content()
    }
}

@Composable
fun ArcCoreCanvas(
    state: VoiceCoreState,
    audioLevel: Float,
    modifier: Modifier = Modifier,
    visualEffects: String = "FULL"
) {
    val primaryTarget = when (state) {
        VoiceCoreState.LISTENING -> JarvisEmerald
        VoiceCoreState.THINKING -> UltronCrimson
        VoiceCoreState.SPEAKING -> JarvisIce
        VoiceCoreState.ERROR -> JarvisCoral
        VoiceCoreState.IDLE -> JarvisCyan
    }
    val secondaryTarget = when (state) {
        VoiceCoreState.LISTENING -> Color(0xFF8CFFDF)
        VoiceCoreState.THINKING -> JarvisIce
        VoiceCoreState.SPEAKING -> JarvisArcWhite
        VoiceCoreState.ERROR -> Color(0xFFFF9AA7)
        VoiceCoreState.IDLE -> Color(0xFFFFE3A0)
    }

    val motion = LocalUltronMotionConfig.current
    val corePrimary by animateColorAsState(primaryTarget, tween(motion.durationMs(320)), label = "core_primary")
    val coreSecondary by animateColorAsState(secondaryTarget, tween(motion.durationMs(320)), label = "core_secondary")

    val shouldAnimate = motion.allowInfiniteAmbient && visualEffects != "MINIMAL"
    val turn: Float
    val pulse: Float
    val sweepDeg: Float
    if (shouldAnimate) {
        val infinite = rememberInfiniteTransition(label = "ultron_core")
        val tVal by infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                tween(
                    durationMillis = when (state) {
                        VoiceCoreState.THINKING -> 4800
                        VoiceCoreState.SPEAKING -> 7200
                        VoiceCoreState.LISTENING -> 9000
                        else -> 18000
                    },
                    easing = LinearEasing
                )
            ),
            label = "core_turn"
        )
        val pVal by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                tween(
                    durationMillis = when (state) {
                        VoiceCoreState.THINKING -> 900
                        VoiceCoreState.LISTENING -> 1200
                        VoiceCoreState.SPEAKING -> 750
                        else -> 2400
                    },
                    easing = FastOutSlowInEasing
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "core_pulse"
        )
        val sVal by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing)),
            label = "core_sweep"
        )
        turn = tVal
        pulse = pVal
        sweepDeg = sVal
    } else {
        turn = 0f
        pulse = 0.5f
        sweepDeg = 0f
    }

    val arcs = remember {
        val r = java.util.Random(7)
        List(160) {
            floatArrayOf(
                r.nextFloat() * 2.8f - 1.4f,
                r.nextFloat() * 6.283f,
                0.18f + r.nextFloat() * 0.85f,
                0.44f + r.nextFloat() * 0.56f,
                (r.nextInt(5) - 2).let { if (it == 0) 1 else it }.toFloat()
            )
        }
    }

    Canvas(modifier = modifier) {
        val c = center
        val activeBoost = when (state) {
            VoiceCoreState.LISTENING -> audioLevel.coerceIn(0f, 1f) * 0.16f + pulse * 0.04f
            VoiceCoreState.SPEAKING -> (0.06f + audioLevel.coerceIn(0f, 1f) * 0.12f) * (0.6f + pulse * 0.4f)
            VoiceCoreState.THINKING -> 0.05f + pulse * 0.05f
            else -> pulse * 0.025f
        }
        val radius = size.minDimension * 0.42f * (1f + activeBoost)
        val plus = BlendMode.Plus

        // Ambient holographic aura
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    corePrimary.copy(alpha = 0.34f + pulse * 0.10f),
                    corePrimary.copy(alpha = 0.08f),
                    Color.Transparent
                ),
                center = c,
                radius = radius * 1.24f
            ),
            radius = radius * 1.24f,
            center = c
        )

        // Outer holographic HUD compass ring + degree ticks
        val outerRingR = radius * 1.07f
        drawCircle(
            color = corePrimary.copy(alpha = 0.28f),
            radius = outerRingR,
            center = c,
            style = Stroke(width = 1.5.dp.toPx())
        )
        if (visualEffects != "MINIMAL") {
            rotate(degrees = sweepDeg * 0.25f, pivot = c) {
                for (deg in 0 until 360 step 15) {
                    val rad = Math.toRadians(deg.toDouble())
                    val tickLen = if (deg % 45 == 0) 8.dp.toPx() else 4.dp.toPx()
                    val p1 = Offset(
                        c.x + (outerRingR - tickLen) * cos(rad).toFloat(),
                        c.y + (outerRingR - tickLen) * sin(rad).toFloat()
                    )
                    val p2 = Offset(
                        c.x + outerRingR * cos(rad).toFloat(),
                        c.y + outerRingR * sin(rad).toFloat()
                    )
                    drawLine(
                        color = if (deg % 45 == 0) coreSecondary.copy(alpha = 0.65f) else corePrimary.copy(alpha = 0.3f),
                        start = p1,
                        end = p2,
                        strokeWidth = if (deg % 45 == 0) 2.dp.toPx() else 1.dp.toPx()
                    )
                }
            }
        }

        // Counter-rotating segmented arc brackets
        val bracketArcSize = Size(radius * 1.88f, radius * 1.88f)
        val bracketTopLeft = Offset(c.x - bracketArcSize.width / 2f, c.y - bracketArcSize.height / 2f)
        for (idx in 0 until 3) {
            drawArc(
                color = coreSecondary.copy(alpha = 0.55f),
                startAngle = sweepDeg + idx * 120f,
                sweepAngle = if (state == VoiceCoreState.THINKING) 72f else 54f,
                useCenter = false,
                topLeft = bracketTopLeft,
                size = bracketArcSize,
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // Reactive acoustic pulse ring when listening/speaking
        if (state == VoiceCoreState.LISTENING || state == VoiceCoreState.SPEAKING) {
            val rippleR = radius * (0.72f + pulse * 0.38f)
            drawCircle(
                color = corePrimary.copy(alpha = (1f - pulse) * 0.45f),
                radius = rippleR,
                center = c,
                style = Stroke(width = 2.dp.toPx())
            )
        }

        // 3D Spherical holographic arc lattice (zero per-frame Pair allocations)
        val count = when {
            visualEffects == "MINIMAL" || !motion.allowInfiniteAmbient -> arcs.size / 4
            visualEffects == "FULL" && motion.allowParticlesAndScan -> arcs.size
            else -> arcs.size / 2
        }
        val segments = if (visualEffects == "MINIMAL") 5 else 8
        for (i in 0 until count) {
            val arc = arcs[i]
            val lat = arc[0]
            val cosLat = cos(lat)
            val sinLat = sin(lat)
            val arcLen = arc[2]
            val k = arc[3]
            val start = arc[1] + turn * arc[4]
            val yBase = sinLat * k
            var lastX = c.x + (cosLat * sin(start) * k) * radius
            var lastY = c.y + (yBase * 0.93f - cosLat * cos(start) * k * 0.36f) * radius
            val lineColor = if (i % 4 == 0) coreSecondary else corePrimary
            val strokeW = if (i % 9 == 0) 3.6f else 1.5f
            for (n in 1..segments) {
                val lon = start + arcLen * n / segments.toFloat()
                val cosLon = cos(lon)
                val sinLon = sin(lon)
                val z = cosLat * cosLon * k
                val nx = c.x + (cosLat * sinLon * k) * radius
                val ny = c.y + (yBase * 0.93f - z * 0.36f) * radius
                val z2 = yBase * 0.36f + z * 0.93f
                val alpha = (0.42f + z2 * 0.42f).coerceIn(0.12f, 0.92f)
                drawLine(
                    color = lineColor,
                    start = Offset(lastX, lastY),
                    end = Offset(nx, ny),
                    strokeWidth = strokeW,
                    alpha = alpha,
                    blendMode = plus
                )
                if (n == segments && visualEffects != "MINIMAL") {
                    drawCircle(coreSecondary, 2.3f, Offset(nx, ny), alpha = alpha, blendMode = plus)
                }
                if (n == segments / 2 && i % 7 == 0 && visualEffects == "FULL" && motion.allowParticlesAndScan) {
                    val midLon = start + arcLen / 2f
                    val ik = k * 0.42f
                    val ix = c.x + (cosLat * sin(midLon) * ik) * radius
                    val iy = c.y + (sinLat * ik * 0.93f - cosLat * cos(midLon) * ik * 0.36f) * radius
                    drawLine(
                        color = corePrimary,
                        start = Offset(nx, ny),
                        end = Offset(ix, iy),
                        strokeWidth = 1f,
                        alpha = alpha * 0.55f,
                        blendMode = plus
                    )
                }
                lastX = nx
                lastY = ny
            }
        }

        // Inner reactor concentric rings & luminous Ultron core nucleus
        for (k in 1..3) {
            drawCircle(
                color = corePrimary.copy(alpha = 0.55f - k * 0.08f),
                radius = radius * (0.11f * k),
                center = c,
                style = Stroke(width = 1.8.dp.toPx())
            )
        }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White, coreSecondary, corePrimary.copy(alpha = 0.6f), Color.Transparent),
                center = c,
                radius = radius * (0.20f + pulse * 0.04f)
            ),
            radius = radius * (0.20f + pulse * 0.04f),
            center = c
        )
    }
}

@Composable
fun LiveWaveformCanvas(
    audioLevel: Float,
    isActive: Boolean,
    accentColor: Color = JarvisCyan,
    modifier: Modifier = Modifier
) {
    val motion = LocalUltronMotionConfig.current
    val phase = if (isActive && motion.allowInfiniteAmbient) {
        val infinite = rememberInfiniteTransition(label = "waveform")
        val p by infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(820, easing = LinearEasing)),
            label = "wave_phase"
        )
        p
    } else 0f
    Canvas(modifier = modifier) {
        val barCount = 34
        val gap = 4.dp.toPx()
        val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(2f)
        val centerY = size.height / 2f
        val maxAmp = size.height * 0.45f

        for (i in 0 until barCount) {
            val norm = (i.toFloat() / barCount) * 2f - 1f
            val envelope = (1f - norm * norm).coerceAtLeast(0.14f)
            val amp = if (isActive) {
                val base = 0.22f + audioLevel.coerceIn(0f, 1f) * 0.78f
                val wave = if (motion.allowInfiniteAmbient) {
                    0.42f + 0.58f * abs(sin(phase + i * 0.44f))
                } else {
                    0.65f
                }
                maxAmp * envelope * base * wave
            } else {
                maxAmp * envelope * 0.08f
            }
            val x = i * (barWidth + gap)
            drawRoundRect(
                color = accentColor.copy(alpha = if (isActive) 0.48f + envelope * 0.48f else 0.22f),
                topLeft = Offset(x, centerY - amp),
                size = Size(barWidth, (amp * 2f).coerceAtLeast(2.dp.toPx())),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun HolographicPedestalCanvas(
    audioLevel: Float,
    isActive: Boolean,
    primaryColor: Color = JarvisCyan,
    accentColor: Color = UltronCrimson,
    modifier: Modifier = Modifier
) {
    val motion = LocalUltronMotionConfig.current
    val shimmer = if (isActive && motion.allowInfiniteAmbient) {
        val infinite = rememberInfiniteTransition(label = "holoPedestal")
        val s by infinite.animateFloat(
            initialValue = 0.72f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "pedestalPulse"
        )
        s
    } else 0.88f
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h * 0.70f
        val levelBoost = if (isActive) 0.18f + audioLevel.coerceIn(0f, 1f) * 0.32f else 0.10f

        // Subtle glowing holographic cityscape silhouette rising from emitter platform
        val barHeights = floatArrayOf(
            0.22f, 0.42f, 0.28f, 0.56f, 0.34f, 0.72f, 0.46f, 0.85f, 0.52f, 0.94f,
            0.60f, 0.78f, 0.44f, 0.68f, 0.36f, 0.54f, 0.26f, 0.40f, 0.20f
        )
        val citySpan = w * 0.62f
        val startX = cx - citySpan / 2f
        val slotW = citySpan / barHeights.size
        barHeights.forEachIndexed { idx, frac ->
            val bh = h * 0.58f * frac * (0.94f + 0.06f * shimmer)
            val bx = startX + idx * slotW + slotW * 0.12f
            val bw = (slotW * 0.74f).coerceAtLeast(2f)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(primaryColor.copy(alpha = 0.65f * shimmer), primaryColor.copy(alpha = 0.06f)),
                    startY = cy - bh,
                    endY = cy
                ),
                topLeft = Offset(bx, cy - bh),
                size = Size(bw, bh)
            )
            drawLine(
                color = JarvisArcWhite.copy(alpha = 0.6f * shimmer),
                start = Offset(bx, cy - bh),
                end = Offset(bx + bw, cy - bh),
                strokeWidth = 1.dp.toPx()
            )
        }

        // Projection emitter glow disc
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryColor.copy(alpha = (0.44f + levelBoost) * shimmer),
                    accentColor.copy(alpha = 0.22f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = w * 0.46f
            ),
            topLeft = Offset(w * 0.04f, cy - h * 0.28f),
            size = Size(w * 0.92f, h * 0.56f)
        )
        // Outer metallic cyan ellipse ring
        drawOval(
            color = primaryColor.copy(alpha = 0.85f * shimmer),
            topLeft = Offset(w * 0.08f, cy - h * 0.22f),
            size = Size(w * 0.84f, h * 0.44f),
            style = Stroke(width = 2.dp.toPx())
        )
        // Inner crimson diagnostic arc
        drawOval(
            color = accentColor.copy(alpha = 0.78f),
            topLeft = Offset(w * 0.20f, cy - h * 0.14f),
            size = Size(w * 0.60f, h * 0.28f),
            style = Stroke(width = 1.5.dp.toPx())
        )
        // Horizon emitter beam line
        drawLine(
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, primaryColor, Color.White, primaryColor, Color.Transparent)
            ),
            start = Offset(w * 0.02f, cy),
            end = Offset(w * 0.98f, cy),
            strokeWidth = 1.8.dp.toPx()
        )
    }
}

@Composable
fun HudGlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color = Color.Unspecified,
    cornerAccent: Color = Color.Unspecified,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = LocalUltronThemeTokens.current
    val resolvedBorder = if (borderColor == Color.Unspecified) tokens.border else borderColor
    val resolvedAccent = if (cornerAccent == Color.Unspecified) tokens.primary else cornerAccent
    val shape = RoundedCornerShape(tokens.cornerRadius)
    val topAlpha = if (tokens.glassBlurEnabled) tokens.surfaceOpacity.coerceIn(0.45f, 1f) else 1f
    val botAlpha = if (tokens.glassBlurEnabled) (tokens.surfaceOpacity * 0.94f).coerceIn(0.42f, 1f) else 1f
    val topColor = tokens.surfaceElevated.copy(alpha = topAlpha)
    val botColor = tokens.surface.copy(alpha = botAlpha)

    Box(
        modifier = modifier
            .clip(shape)
            .background(brush = Brush.verticalGradient(colors = listOf(topColor, botColor)))
            .border(tokens.borderThickness, resolvedBorder, shape)
            .drawBehind {
                // Material-specific subtle finish (zero heavy bitmap overhead)
                when (tokens.material) {
                    ThemeMaterial.CARBON_FIBRE -> {
                        val gap = 10.dp.toPx()
                        var x = -size.height
                        while (x < size.width + size.height) {
                            drawLine(Color.White.copy(alpha = 0.025f), Offset(x, 0f), Offset(x + size.height, size.height), 1f)
                            x += gap
                        }
                    }
                    ThemeMaterial.BRUSHED_TITANIUM, ThemeMaterial.DARK_GUNMETAL -> {
                        val step = 6.dp.toPx()
                        var y = 0f
                        while (y < size.height) {
                            drawLine(Color.White.copy(alpha = if (tokens.isLight) 0.06f else 0.018f), Offset(0f, y), Offset(size.width, y), 0.7f)
                            y += step
                        }
                    }
                    ThemeMaterial.FROSTED_GLASS, ThemeMaterial.HOLOGRAPHIC_GLASS -> {
                        drawRect(
                            brush = Brush.linearGradient(
                                listOf(Color.White.copy(alpha = 0.08f), Color.Transparent, tokens.glow.copy(alpha = 0.05f))
                            )
                        )
                    }
                    else -> Unit
                }
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(Color.Transparent, resolvedAccent.copy(alpha = 0.55f), Color.Transparent)
                    ),
                    start = Offset(12.dp.toPx(), 1f),
                    end = Offset(size.width - 12.dp.toPx(), 1f),
                    strokeWidth = 1.5f
                )
                val tick = 9.dp.toPx()
                val stroke = 1.8.dp.toPx()
                val accent = resolvedAccent.copy(alpha = (0.78f * tokens.glowIntensity.coerceIn(0.35f, 1.2f)).coerceAtMost(1f))
                drawLine(accent, Offset(0f, 0f), Offset(tick, 0f), stroke)
                drawLine(accent, Offset(0f, 0f), Offset(0f, tick), stroke)
                drawLine(accent, Offset(size.width, 0f), Offset(size.width - tick, 0f), stroke)
                drawLine(accent, Offset(size.width, 0f), Offset(size.width, tick), stroke)
                drawLine(accent, Offset(0f, size.height), Offset(tick, size.height), stroke)
                drawLine(accent, Offset(0f, size.height), Offset(0f, size.height - tick), stroke)
                drawLine(accent, Offset(size.width, size.height), Offset(size.width - tick, size.height), stroke)
                drawLine(accent, Offset(size.width, size.height), Offset(size.width, size.height - tick), stroke)
            }
            .padding(tokens.uiSpacing)
    ) {
        Column(content = content)
    }
}

@Composable
fun HudFloatingGlassPanel(
    title: String,
    subtitle: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = Color.Unspecified,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = LocalUltronThemeTokens.current
    val resolvedAccent = if (accentColor == Color.Unspecified) tokens.primary else accentColor
    val shape = RoundedCornerShape((tokens.cornerRadius.value + 4f).dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        tokens.surfaceElevated.copy(alpha = tokens.windowOpacity),
                        tokens.surface.copy(alpha = tokens.windowOpacity)
                    )
                )
            )
            .border((tokens.borderThickness.value + 0.2f).dp, resolvedAccent.copy(alpha = 0.65f), shape)
            .drawBehind {
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, resolvedAccent.copy(alpha = 0.85f), Color.Transparent)
                    ),
                    start = Offset(16.dp.toPx(), 1.5f),
                    end = Offset(size.width - 16.dp.toPx(), 1.5f),
                    strokeWidth = 2.dp.toPx()
                )
            }
            .padding(14.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title.uppercase(),
                        style = MaterialTheme.typography.titleLarge,
                        color = tokens.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("floating_panel_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close floating panel",
                        tint = tokens.primary
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
fun TelemetryGauge(
    label: String,
    valueText: String,
    fraction: Float,
    accentColor: Color = Color.Unspecified,
    size: Dp = 94.dp,
    modifier: Modifier = Modifier
) {
    val tokens = LocalUltronThemeTokens.current
    val resolvedAccent = if (accentColor == Color.Unspecified) tokens.primary else accentColor
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(size),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 7.dp.toPx()
                val inset = stroke / 2f + 2.dp.toPx()
                val arcSize = Size(this.size.width - inset * 2f, this.size.height - inset * 2f)
                val topLeft = Offset(inset, inset)
                drawArc(
                    color = resolvedAccent.copy(alpha = 0.16f),
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                drawArc(
                    color = resolvedAccent,
                    startAngle = 135f,
                    sweepAngle = 270f * fraction.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = tokens.textPrimary,
                maxLines = 1
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.bodySmall,
            color = tokens.textSecondary,
            maxLines = 1
        )
    }
}

@Composable
fun StatusPill(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun HudSubScreenHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    trailing: @Composable (() -> Unit)? = null
) {
    val tokens = LocalUltronThemeTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("hud_back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Navigate back",
                tint = tokens.primary
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = tokens.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailing != null) {
            trailing()
        } else {
            Spacer(Modifier.width(8.dp))
        }
    }
}

@Composable
fun SectionHeaderText(text: String, modifier: Modifier = Modifier) {
    val tokens = LocalUltronThemeTokens.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .width(12.dp)
                .height(2.dp)
                .background(tokens.primary)
        )
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = tokens.primary
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(tokens.border)
        )
    }
}

@Composable
fun MetricRow(
    label: String,
    value: String,
    valueColor: Color = Color.Unspecified
) {
    val tokens = LocalUltronThemeTokens.current
    val resolvedValueColor = if (valueColor == Color.Unspecified) tokens.textPrimary else valueColor
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.textSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = resolvedValueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
