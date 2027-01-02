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
                // Subtle hairline top horizon edge
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            tokens.primary.copy(alpha = 0.28f),
                            tokens.glow.copy(alpha = 0.16f),
                            tokens.primary.copy(alpha = 0.28f),
                            Color.Transparent
                        )
                    ),
                    start = Offset(0f, 1.dp.toPx()),
                    end = Offset(size.width, 1.dp.toPx()),
                    strokeWidth = 1.dp.toPx()
                )
                if (tokens.backgroundStyle.equals("GRID", true) ||
                    (visualEffects == "FULL" && spec.wallpaperPreset == WallpaperPreset.NEURAL_GRID && !tokens.backgroundStyle.equals("SOLID", true))
                ) {
                    val step = 36.dp.toPx()
                    val gridAlpha = if (tokens.isLight) 0.06f else 0.045f
                    var x = 0f
                    while (x < size.width) {
                        drawLine(tokens.textPrimary.copy(alpha = gridAlpha), Offset(x, 0f), Offset(x, size.height), 1f)
                        x += step
                    }
                    var y = 0f
                    while (y < size.height) {
                        drawLine(tokens.textPrimary.copy(alpha = gridAlpha), Offset(0f, y), Offset(size.width, y), 1f)
                        y += step
                    }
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
    val motion = LocalUltronMotionConfig.current
    val smoothedAudio by androidx.compose.animation.core.animateFloatAsState(
        targetValue = audioLevel.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
        label = "arc_core_audio"
    )
    val shouldAnimate = motion.allowInfiniteAmbient && visualEffects != "MINIMAL"
    val rotDeg: Float
    val pulse: Float
    if (shouldAnimate) {
        val infinite = rememberInfiniteTransition(label = "ultron_core")
        val r by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(60000, easing = LinearEasing)),
            label = "core_slow_rot"
        )
        val p by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(2800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "core_breath"
        )
        rotDeg = r + smoothedAudio * 18f
        pulse = p
    } else {
        rotDeg = 0f
        pulse = 0.5f
    }

    val fadeMs = if (motion.reducedMotion) 120 else 200
    val coreTarget = if (state == VoiceCoreState.ERROR) Color(0xFFFF5A5A) else Color(0xFFEAFBFF)
    val ringTarget = when (state) {
        VoiceCoreState.ERROR -> Color(0xFFFF5A5A)
        VoiceCoreState.THINKING -> Color(0xFF4F8CFF)
        else -> Color(0xFF8FE9FF)
    }
    val accentTarget = if (state == VoiceCoreState.ERROR) Color(0xFFFF5A5A) else Color(0xFF4F8CFF)
    val coreColor by animateColorAsState(coreTarget, tween(fadeMs, easing = FastOutSlowInEasing), label = "ac_core")
    val ringColor by animateColorAsState(ringTarget, tween(fadeMs, easing = FastOutSlowInEasing), label = "ac_ring")
    val accentColor by animateColorAsState(accentTarget, tween(fadeMs, easing = FastOutSlowInEasing), label = "ac_accent")

    Canvas(modifier = modifier) {
        drawPrecisionArcReactor(
            center = center,
            radius = size.minDimension * 0.44f,
            ringRotationDeg = rotDeg,
            audioLevel = smoothedAudio,
            pulsePhase = pulse,
            coreColor = coreColor,
            ringColor = ringColor,
            accentColor = accentColor,
            powerScale = if (state == VoiceCoreState.IDLE) 0.78f else 1f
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
    val resolvedBorder = if (borderColor == Color.Unspecified) tokens.borderSubtleHairline else borderColor
    val shape = RoundedCornerShape(tokens.cornerRadius.coerceIn(14.dp, 18.dp))
    val topAlpha = if (tokens.glassBlurEnabled) tokens.surfaceOpacity.coerceIn(0.84f, 0.96f) else 1f
    val botAlpha = if (tokens.glassBlurEnabled) (tokens.surfaceOpacity * 0.95f).coerceIn(0.82f, 0.96f) else 1f
    val topColor = tokens.surfaceElevated.copy(alpha = topAlpha)
    val botColor = tokens.surface.copy(alpha = botAlpha)

    Surface(
        shape = shape,
        color = Color.Transparent,
        shadowElevation = if (tokens.isLight) 2.dp else 4.dp,
        border = BorderStroke(1.dp, resolvedBorder),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .background(brush = Brush.verticalGradient(colors = listOf(topColor, botColor)))
                .padding(tokens.uiSpacing)
        ) {
            Column(content = content)
        }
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
                val stroke = 2.5.dp.toPx()
                val inset = stroke / 2f + 4.dp.toPx()
                val arcSize = Size(this.size.width - inset * 2f, this.size.height - inset * 2f)
                val topLeft = Offset(inset, inset)
                drawArc(
                    color = tokens.textPrimary.copy(alpha = 0.12f),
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
