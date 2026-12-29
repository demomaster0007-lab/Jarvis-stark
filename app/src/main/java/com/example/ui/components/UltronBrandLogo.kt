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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.engine.VoiceCoreState
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisIce
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisVoid
import com.example.ui.theme.LocalUltronMotionConfig
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.UltronCrimson
import com.example.ui.theme.UltronDesignTokens
import kotlinx.coroutines.delay

enum class UltronLogoState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    EXECUTING,
    WARNING,
    OFFLINE;

    companion object {
        fun fromVoiceCore(state: VoiceCoreState, isOnline: Boolean = true): UltronLogoState = when {
            !isOnline -> OFFLINE
            state == VoiceCoreState.LISTENING -> LISTENING
            state == VoiceCoreState.THINKING -> THINKING
            state == VoiceCoreState.SPEAKING -> SPEAKING
            state == VoiceCoreState.ERROR -> WARNING
            else -> IDLE
        }
    }
}

enum class UltronLogoVariant {
    DARK,
    LIGHT,
    MONOCHROME
}

/**
 * Original precision-engineered ULTRON AI brand emblem with vector geometry,
 * subtle circuit engravings, titanium bevels, state-reactive cyan optics, and
 * optional high-res metallic studio artwork lockup.
 */
@Composable
fun UltronBrandEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    state: UltronLogoState = UltronLogoState.IDLE,
    variant: UltronLogoVariant = UltronLogoVariant.DARK,
    primaryColor: Color = JarvisCyan,
    alertColor: Color = UltronCrimson,
    useStudioRender: Boolean = false
) {
    val motion = LocalUltronMotionConfig.current
    val activeOpticsTarget = when (state) {
        UltronLogoState.LISTENING -> JarvisEmerald
        UltronLogoState.THINKING -> primaryColor
        UltronLogoState.SPEAKING -> JarvisArcWhite
        UltronLogoState.EXECUTING -> primaryColor
        UltronLogoState.WARNING -> alertColor
        UltronLogoState.OFFLINE -> Color(0xFF5D6B7C)
        UltronLogoState.IDLE -> primaryColor
    }
    val opticsColor by animateColorAsState(
        targetValue = activeOpticsTarget,
        animationSpec = tween(motion.durationMs(240)),
        label = "ultron_logo_optics"
    )
    val shouldAnimate = motion.allowInfiniteAmbient && state != UltronLogoState.OFFLINE && state != UltronLogoState.IDLE
    val pulse: Float
    val ringSpin: Float
    if (shouldAnimate) {
        val t = rememberInfiniteTransition(label = "ultron_logo_state")
        val pVal by t.animateFloat(
            initialValue = 0.55f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when (state) {
                        UltronLogoState.SPEAKING -> 620
                        UltronLogoState.THINKING -> 950
                        UltronLogoState.EXECUTING -> 820
                        UltronLogoState.WARNING -> 1100
                        else -> 1500
                    },
                    easing = FastOutSlowInEasing
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "logo_pulse"
        )
        val rVal by t.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4800, easing = LinearEasing)
            ),
            label = "logo_ring"
        )
        pulse = pVal
        ringSpin = rVal
    } else {
        pulse = if (state == UltronLogoState.OFFLINE) 0.4f else 0.85f
        ringSpin = 0f
    }

    if (useStudioRender && variant == UltronLogoVariant.DARK) {
        val previewPainter = if (LocalInspectionMode.current) {
            painterResource(id = R.drawable.img_ultron_brand_emblem_1798533541405)
        } else null
        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape((size.value * 0.22f).dp))
                .alpha(if (state == UltronLogoState.OFFLINE) 0.62f else 1f),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = R.drawable.img_ultron_brand_emblem_1798533541405,
                contentDescription = "ULTRON AI Emblem",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (state != UltronLogoState.IDLE) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val r = this.size.minDimension * 0.48f
                    if (state == UltronLogoState.THINKING || state == UltronLogoState.EXECUTING) {
                        rotate(ringSpin, pivot = center) {
                            drawArc(
                                color = opticsColor.copy(alpha = 0.72f * pulse),
                                startAngle = 0f,
                                sweepAngle = 82f,
                                useCenter = false,
                                topLeft = Offset(center.x - r, center.y - r),
                                size = androidx.compose.ui.geometry.Size(r * 2f, r * 2f),
                                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                    } else if (state == UltronLogoState.LISTENING || state == UltronLogoState.WARNING) {
                        drawCircle(
                            color = opticsColor.copy(alpha = 0.48f * pulse),
                            radius = r,
                            center = center,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                }
            }
        }
        return
    }

    val shieldFillTop = when (variant) {
        UltronLogoVariant.DARK -> Color(0xFF1A2533)
        UltronLogoVariant.LIGHT -> Color(0xFFEBF1F8)
        UltronLogoVariant.MONOCHROME -> Color.Transparent
    }
    val shieldFillBottom = when (variant) {
        UltronLogoVariant.DARK -> Color(0xFF0A1019)
        UltronLogoVariant.LIGHT -> Color(0xFFD2DCE8)
        UltronLogoVariant.MONOCHROME -> Color.Transparent
    }
    val strokeColor = when (variant) {
        UltronLogoVariant.DARK -> Color(0xFFC2D1E0)
        UltronLogoVariant.LIGHT -> Color(0xFF1A2533)
        UltronLogoVariant.MONOCHROME -> primaryColor
    }
    val crownColor = when {
        variant == UltronLogoVariant.MONOCHROME -> primaryColor
        state == UltronLogoState.WARNING -> alertColor
        state == UltronLogoState.OFFLINE -> Color(0xFF637082)
        else -> alertColor
    }
    val eyeDrawColor = when {
        variant == UltronLogoVariant.MONOCHROME -> primaryColor
        variant == UltronLogoVariant.LIGHT -> if (state == UltronLogoState.WARNING) alertColor else Color(0xFF007EA8)
        else -> opticsColor
    }

    val shieldPath = remember { Path() }
    val innerPath = remember { Path() }
    val crownPath = remember { Path() }
    val diamondPath = remember { Path() }
    val leftEyePath = remember { Path() }
    val rightEyePath = remember { Path() }
    val nosePath = remember { Path() }

    Canvas(
        modifier = modifier
            .size(size)
            .alpha(if (state == UltronLogoState.OFFLINE) 0.6f else 1f)
    ) {
        val w = this.size.width
        val h = this.size.height
        fun px(x: Float) = x / 48f * w
        fun py(y: Float) = y / 48f * h
        val sw = (w / 48f).coerceAtLeast(0.75f)

        // Optional state energy arc
        if (state == UltronLogoState.THINKING || state == UltronLogoState.EXECUTING) {
            rotate(ringSpin, pivot = center) {
                drawArc(
                    color = eyeDrawColor.copy(alpha = 0.72f * pulse),
                    startAngle = 0f,
                    sweepAngle = 76f,
                    useCenter = false,
                    topLeft = Offset(px(1.5f), py(1.5f)),
                    size = androidx.compose.ui.geometry.Size(px(45f), py(45f)),
                    style = Stroke(width = 1.6f * sw, cap = StrokeCap.Round)
                )
            }
        } else if (state == UltronLogoState.LISTENING || state == UltronLogoState.SPEAKING) {
            drawCircle(
                color = eyeDrawColor.copy(alpha = 0.28f * pulse),
                radius = px(22.5f),
                center = center,
                style = Stroke(width = 1.2f * sw)
            )
        }

        shieldPath.reset()
        shieldPath.moveTo(px(24f), py(3f))
        shieldPath.lineTo(px(40f), py(9f))
        shieldPath.lineTo(px(40f), py(25f))
        shieldPath.cubicTo(px(40f), py(34.5f), px(32.5f), py(41.2f), px(24f), py(45f))
        shieldPath.cubicTo(px(15.5f), py(41.2f), px(8f), py(34.5f), px(8f), py(25f))
        shieldPath.lineTo(px(8f), py(9f))
        shieldPath.close()

        if (variant != UltronLogoVariant.MONOCHROME) {
            drawPath(
                shieldPath,
                brush = Brush.verticalGradient(listOf(shieldFillTop, shieldFillBottom))
            )
        }
        drawPath(
            shieldPath,
            color = strokeColor,
            style = Stroke(width = 1.7f * sw, join = StrokeJoin.Round)
        )

        innerPath.reset()
        innerPath.moveTo(px(24f), py(6.6f))
        innerPath.lineTo(px(36.4f), py(11.2f))
        innerPath.lineTo(px(36.4f), py(24.4f))
        innerPath.cubicTo(px(36.4f), py(32f), px(30.8f), py(37.6f), px(24f), py(41f))
        innerPath.cubicTo(px(17.2f), py(37.6f), px(11.6f), py(32f), px(11.6f), py(24.4f))
        innerPath.lineTo(px(11.6f), py(11.2f))
        innerPath.close()
        drawPath(
            innerPath,
            color = eyeDrawColor.copy(alpha = if (variant == UltronLogoVariant.MONOCHROME) 0.35f else 0.48f),
            style = Stroke(width = 0.85f * sw, join = StrokeJoin.Round)
        )

        // Crown bevel plate
        if (variant != UltronLogoVariant.MONOCHROME) {
            crownPath.reset()
            crownPath.moveTo(px(18f), py(9.6f))
            crownPath.lineTo(px(24f), py(7f))
            crownPath.lineTo(px(30f), py(9.6f))
            crownPath.lineTo(px(27.4f), py(17f))
            crownPath.lineTo(px(24f), py(19f))
            crownPath.lineTo(px(20.6f), py(17f))
            crownPath.close()
            drawPath(
                crownPath,
                color = if (variant == UltronLogoVariant.LIGHT) Color(0xFFBDCAD9) else Color(0xFF283342)
            )
        }

        // Restrained crimson crown micro-diamond
        diamondPath.reset()
        diamondPath.moveTo(px(24f), py(9.8f))
        diamondPath.lineTo(px(26.2f), py(13.4f))
        diamondPath.lineTo(px(24f), py(16.8f))
        diamondPath.lineTo(px(21.8f), py(13.4f))
        diamondPath.close()
        drawPath(diamondPath, color = crownColor.copy(alpha = (0.72f + 0.28f * pulse).coerceIn(0f, 1f)))

        // Subtle geometric circuit traces
        val traceColor = strokeColor.copy(alpha = 0.42f)
        drawLine(traceColor, Offset(px(14f), py(16f)), Offset(px(17.5f), py(17.8f)), 0.75f * sw, StrokeCap.Round)
        drawLine(traceColor, Offset(px(34f), py(16f)), Offset(px(30.5f), py(17.8f)), 0.75f * sw, StrokeCap.Round)
        drawLine(traceColor, Offset(px(14.5f), py(29f)), Offset(px(17.5f), py(32f)), 0.75f * sw, StrokeCap.Round)
        drawLine(traceColor, Offset(px(33.5f), py(29f)), Offset(px(30.5f), py(32f)), 0.75f * sw, StrokeCap.Round)

        // Glowing precision visor slit eyes
        leftEyePath.reset()
        leftEyePath.moveTo(px(14.6f), py(22f))
        leftEyePath.lineTo(px(21.3f), py(23.6f))
        leftEyePath.lineTo(px(19.8f), py(25.4f))
        leftEyePath.lineTo(px(15.2f), py(24.2f))
        leftEyePath.close()

        rightEyePath.reset()
        rightEyePath.moveTo(px(33.4f), py(22f))
        rightEyePath.lineTo(px(26.7f), py(23.6f))
        rightEyePath.lineTo(px(28.2f), py(25.4f))
        rightEyePath.lineTo(px(32.8f), py(24.2f))
        rightEyePath.close()

        val eyeAlpha = (0.68f + 0.32f * pulse).coerceIn(0.35f, 1f)
        drawPath(leftEyePath, color = eyeDrawColor.copy(alpha = eyeAlpha))
        drawPath(rightEyePath, color = eyeDrawColor.copy(alpha = eyeAlpha))

        // Nasal bridge crest
        nosePath.reset()
        nosePath.moveTo(px(24f), py(20.6f))
        nosePath.lineTo(px(25.5f), py(28.4f))
        nosePath.lineTo(px(24f), py(30f))
        nosePath.lineTo(px(22.5f), py(28.4f))
        nosePath.close()
        drawPath(nosePath, color = strokeColor.copy(alpha = 0.78f))

        // Precision jaw line
        drawLine(strokeColor, Offset(px(19.6f), py(31.6f)), Offset(px(28.4f), py(31.6f)), 1.2f * sw, StrokeCap.Round)
        drawLine(strokeColor.copy(alpha = 0.72f), Offset(px(20.8f), py(35.8f)), Offset(px(24f), py(37.8f)), 1.0f * sw, StrokeCap.Round)
        drawLine(strokeColor.copy(alpha = 0.72f), Offset(px(27.2f), py(35.8f)), Offset(px(24f), py(37.8f)), 1.0f * sw, StrokeCap.Round)
    }
}

@Composable
fun UltronWordmark(
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 19.sp,
    primaryColor: Color = JarvisCyan,
    variant: UltronLogoVariant = UltronLogoVariant.DARK
) {
    val mainColor = when (variant) {
        UltronLogoVariant.DARK -> JarvisArcWhite
        UltronLogoVariant.LIGHT -> Color(0xFF0D141F)
        UltronLogoVariant.MONOCHROME -> primaryColor
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "ULTRON",
            fontFamily = RajdhaniFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = fontSize,
            letterSpacing = 2.2.sp,
            color = mainColor,
            maxLines = 1
        )
        Text(
            text = "AI",
            fontFamily = RajdhaniFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = fontSize,
            letterSpacing = 1.6.sp,
            color = if (variant == UltronLogoVariant.LIGHT) Color(0xFF007EA8) else primaryColor,
            maxLines = 1
        )
    }
}

@Composable
fun UltronFullLogo(
    modifier: Modifier = Modifier,
    emblemSize: Dp = 32.dp,
    fontSize: TextUnit = 18.sp,
    subtitle: String? = null,
    state: UltronLogoState = UltronLogoState.IDLE,
    variant: UltronLogoVariant = UltronLogoVariant.DARK,
    primaryColor: Color = JarvisCyan,
    useStudioRender: Boolean = false
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        UltronBrandEmblem(
            size = emblemSize,
            state = state,
            variant = variant,
            primaryColor = primaryColor,
            useStudioRender = useStudioRender
        )
        Column(verticalArrangement = Arrangement.Center) {
            UltronWordmark(
                fontSize = fontSize,
                primaryColor = primaryColor,
                variant = variant
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.6.sp),
                    color = if (variant == UltronLogoVariant.LIGHT) Color(0xFF425266) else JarvisIce.copy(alpha = 0.85f),
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * 7-stage choreographed startup reveal sequence:
 * 1) Dark screen -> 2) Energy lines -> 3) Outer geometry -> 4) Inner metallic render ->
 * 5) Optics illumination -> 6) ULTRON AI wordmark reveal -> 7) Completion pulse.
 * Automatically switches to a crisp static presentation when reducedMotion or MINIMAL is active.
 */
@Composable
fun UltronStartupLogoReveal(
    primaryColor: Color = JarvisCyan,
    compactLandscape: Boolean = false,
    onComplete: () -> Unit,
    onSkip: () -> Unit
) {
    val motion = LocalUltronMotionConfig.current
    val progress = remember { Animatable(if (motion.allowStartupReveal) 0f else 1f) }

    LaunchedEffect(Unit) {
        if (motion.allowStartupReveal) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = motion.durationMs(UltronDesignTokens.DurationStartupIntro),
                    easing = UltronDesignTokens.EasePrecision
                )
            )
            delay(180L)
        } else {
            delay(280L)
        }
        onComplete()
    }

    val p = progress.value
    val lineAlpha = (p / 0.25f).coerceIn(0f, 1f)
    val emblemScale = 0.86f + 0.14f * ((p - 0.15f) / 0.45f).coerceIn(0f, 1f)
    val emblemAlpha = ((p - 0.15f) / 0.35f).coerceIn(0f, 1f)
    val wordmarkAlpha = ((p - 0.50f) / 0.30f).coerceIn(0f, 1f)
    val pulseRadiusFactor = if (p > 0.78f) ((p - 0.78f) / 0.22f).coerceIn(0f, 1f) else 0f
    val emblemSize = if (compactLandscape) 96.dp else 132.dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(JarvisVoid)
            .clickable(onClick = onSkip)
            .testTag("ultron_startup_logo_overlay"),
        contentAlignment = Alignment.Center
    ) {
        // Fine cyan energy lines + completion pulse ring
        Canvas(modifier = Modifier.fillMaxSize()) {
            val midY = size.height / 2f
            val span = size.width * 0.42f * lineAlpha
            drawLine(
                brush = Brush.horizontalGradient(
                    listOf(Color.Transparent, primaryColor.copy(alpha = 0.55f * lineAlpha), Color.Transparent)
                ),
                start = Offset(center.x - span, midY),
                end = Offset(center.x + span, midY),
                strokeWidth = 1.4.dp.toPx()
            )
            if (pulseRadiusFactor > 0f) {
                val r = (60.dp.toPx() + pulseRadiusFactor * 140.dp.toPx())
                drawCircle(
                    color = primaryColor.copy(alpha = (1f - pulseRadiusFactor) * 0.55f),
                    radius = r,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            UltronBrandEmblem(
                size = emblemSize,
                state = if (p > 0.48f) UltronLogoState.EXECUTING else UltronLogoState.IDLE,
                primaryColor = primaryColor,
                useStudioRender = true,
                modifier = Modifier.graphicsLayer {
                    scaleX = emblemScale
                    scaleY = emblemScale
                    alpha = emblemAlpha
                }
            )
            UltronWordmark(
                fontSize = if (compactLandscape) 24.sp else 32.sp,
                primaryColor = primaryColor,
                modifier = Modifier.graphicsLayer { alpha = wordmarkAlpha }
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "AUTONOMOUS INTELLIGENCE OPERATING SYSTEM • TAP TO SKIP",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                color = JarvisTextMuted,
                modifier = Modifier.graphicsLayer { alpha = wordmarkAlpha }
            )
        }
    }
}
