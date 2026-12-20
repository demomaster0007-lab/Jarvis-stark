package com.example.ui.components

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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.engine.VoiceCoreState
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisBorderSubtle
import com.example.ui.theme.JarvisCoral
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisGlass
import com.example.ui.theme.JarvisIce
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.JarvisVoid
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun HudBackdrop(
    visualEffects: String = "FULL",
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(JarvisVoid)
    ) {
        if (visualEffects != "MINIMAL") {
            Image(
                painter = painterResource(id = R.drawable.jarvis_hud_backdrop_1797771686090),
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (visualEffects == "FULL") 0.55f else 0.30f),
                contentScale = ContentScale.Crop
            )
            // Subtle atmospheric grid & radial vignette
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height * 0.30f)
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            JarvisCyan.copy(alpha = 0.08f),
                            JarvisVoid.copy(alpha = 0.35f),
                            JarvisVoid.copy(alpha = 0.85f)
                        ),
                        center = center,
                        radius = size.maxDimension * 0.65f
                    )
                )
                if (visualEffects == "FULL") {
                    val step = 52.dp.toPx()
                    var x = 0f
                    while (x < size.width) {
                        drawLine(
                            color = JarvisCyan.copy(alpha = 0.028f),
                            start = Offset(x, 0f),
                            end = Offset(x, size.height),
                            strokeWidth = 1f
                        )
                        x += step
                    }
                    var y = 0f
                    while (y < size.height) {
                        drawLine(
                            color = JarvisCyan.copy(alpha = 0.028f),
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1f
                        )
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
    val infinite = rememberInfiniteTransition(label = "jarvis_core")
    val slowAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(if (state == VoiceCoreState.THINKING) 5000 else 18000, easing = LinearEasing)),
        label = "outer_rot"
    )
    val midAngle by infinite.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(if (state == VoiceCoreState.THINKING) 3200 else 11000, easing = LinearEasing)),
        label = "mid_rot"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            tween(if (state == VoiceCoreState.LISTENING || state == VoiceCoreState.SPEAKING) 550 else 1900),
            RepeatMode.Reverse
        ),
        label = "core_pulse"
    )

    val primaryColor = when (state) {
        VoiceCoreState.IDLE -> JarvisCyan
        VoiceCoreState.LISTENING -> JarvisEmerald
        VoiceCoreState.THINKING -> JarvisArcWhite
        VoiceCoreState.SPEAKING -> JarvisIce
        VoiceCoreState.ERROR -> JarvisCoral
    }
    val secondaryColor = when (state) {
        VoiceCoreState.LISTENING -> JarvisCyan
        VoiceCoreState.THINKING -> JarvisCyan
        VoiceCoreState.ERROR -> JarvisAmber
        else -> JarvisIce
    }
    val particleSeeds = remember {
        List(18) { i -> Triple(i * 20f, 0.72f + (i % 4) * 0.085f, 1.5f + (i % 3) * 0.7f) }
    }

    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val center = Offset(cx, cy)
        val radius = (size.minDimension / 2f) * 0.92f
        val dynamicBoost = (audioLevel.coerceIn(0f, 1f) * 0.14f)

        // Deep holographic aura
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryColor.copy(alpha = 0.28f + dynamicBoost),
                    secondaryColor.copy(alpha = 0.10f),
                    Color.Transparent
                ),
                center = center,
                radius = radius * (1.05f + dynamicBoost * 0.5f)
            ),
            radius = radius * 1.08f,
            center = center
        )

        // Outer degree tick ring
        val tickCount = if (visualEffects == "MINIMAL") 24 else 60
        for (i in 0 until tickCount) {
            val angleDeg = (i * (360f / tickCount)) + slowAngle * 0.35f
            val angleRad = Math.toRadians(angleDeg.toDouble())
            val isMajor = i % 5 == 0
            val rInner = radius * if (isMajor) 0.87f else 0.915f
            val rOuter = radius * 0.96f
            drawLine(
                color = primaryColor.copy(alpha = if (isMajor) 0.72f else 0.25f),
                start = Offset(cx + cos(angleRad).toFloat() * rInner, cy + sin(angleRad).toFloat() * rInner),
                end = Offset(cx + cos(angleRad).toFloat() * rOuter, cy + sin(angleRad).toFloat() * rOuter),
                strokeWidth = if (isMajor) 2.6f else 1.2f,
                cap = StrokeCap.Round
            )
        }

        // Segmented outer power arcs
        val outerArcRadius = radius * 0.81f
        val outerTopLeft = Offset(cx - outerArcRadius, cy - outerArcRadius)
        val outerSize = Size(outerArcRadius * 2f, outerArcRadius * 2f)
        for (seg in 0 until 3) {
            drawArc(
                color = primaryColor.copy(alpha = 0.78f),
                startAngle = slowAngle + seg * 120f,
                sweepAngle = 72f,
                useCenter = false,
                topLeft = outerTopLeft,
                size = outerSize,
                style = Stroke(width = radius * 0.032f, cap = StrokeCap.Round)
            )
        }

        // Counter-rotating dashed orbital ring
        val midRadius = radius * 0.66f
        val midTopLeft = Offset(cx - midRadius, cy - midRadius)
        val midSize = Size(midRadius * 2f, midRadius * 2f)
        for (seg in 0 until 6) {
            drawArc(
                color = secondaryColor.copy(alpha = if (seg % 2 == 0) 0.85f else 0.32f),
                startAngle = midAngle + seg * 60f,
                sweepAngle = 36f,
                useCenter = false,
                topLeft = midTopLeft,
                size = midSize,
                style = Stroke(width = radius * 0.022f, cap = StrokeCap.Butt)
            )
        }

        // Dynamic harmonic waveform ring
        val waveRadiusBase = radius * (0.49f + dynamicBoost * 0.35f) * (0.97f + (pulse - 1f) * 0.3f)
        val waveBars = 36
        for (i in 0 until waveBars) {
            val a = Math.toRadians((i * (360f / waveBars) - slowAngle * 0.5f).toDouble())
            val waveFactor = when (state) {
                VoiceCoreState.LISTENING, VoiceCoreState.SPEAKING ->
                    (0.35f + audioLevel * 0.9f) * kotlin.math.abs(sin(a * 4 + slowAngle * 0.08)).toFloat()
                VoiceCoreState.THINKING ->
                    0.4f * kotlin.math.abs(sin(a * 3 - midAngle * 0.1)).toFloat()
                else -> 0.14f
            }
            val startR = waveRadiusBase
            val endR = waveRadiusBase + radius * (0.04f + waveFactor * 0.12f)
            drawLine(
                color = primaryColor.copy(alpha = 0.62f + waveFactor * 0.3f),
                start = Offset(cx + cos(a).toFloat() * startR, cy + sin(a).toFloat() * startR),
                end = Offset(cx + cos(a).toFloat() * endR, cy + sin(a).toFloat() * endR),
                strokeWidth = radius * 0.015f,
                cap = StrokeCap.Round
            )
        }

        // Radar scan sweep when thinking or listening
        if (state == VoiceCoreState.THINKING || state == VoiceCoreState.LISTENING) {
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(Color.Transparent, primaryColor.copy(alpha = 0.42f), Color.Transparent),
                    center = center
                ),
                startAngle = slowAngle * 2.2f,
                sweepAngle = 90f,
                useCenter = true,
                topLeft = Offset(cx - midRadius, cy - midRadius),
                size = midSize
            )
        }

        // Orbiting telemetry particles
        if (visualEffects == "FULL") {
            particleSeeds.forEach { (baseAngle, rFactor, pSize) ->
                val a = Math.toRadians((baseAngle + slowAngle * 0.7f).toDouble())
                val pr = radius * rFactor
                drawCircle(
                    color = primaryColor.copy(alpha = 0.45f),
                    radius = pSize.dp.toPx() * 0.55f,
                    center = Offset(cx + cos(a).toFloat() * pr, cy + sin(a).toFloat() * pr)
                )
            }
        }

        // Inner crystalline containment ring
        drawCircle(
            color = primaryColor.copy(alpha = 0.85f),
            radius = radius * 0.36f,
            center = center,
            style = Stroke(width = 2.4f)
        )

        // Glowing nucleus
        val coreR = radius * 0.25f * pulse * (1f + dynamicBoost * 0.55f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White,
                    JarvisArcWhite.copy(alpha = 0.92f),
                    primaryColor.copy(alpha = 0.82f),
                    Color.Transparent
                ),
                center = center,
                radius = coreR * 1.45f
            ),
            radius = coreR * 1.45f,
            center = center
        )

        // Precision crosshairs
        val ch = radius * 0.14f
        drawLine(JarvisArcWhite.copy(alpha = 0.55f), Offset(cx - ch, cy), Offset(cx + ch, cy), 1.5f)
        drawLine(JarvisArcWhite.copy(alpha = 0.55f), Offset(cx, cy - ch), Offset(cx, cy + ch), 1.5f)
    }
}

@Composable
fun LiveWaveformCanvas(
    audioLevel: Float,
    isActive: Boolean,
    accentColor: Color = JarvisCyan,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "waveform")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
        label = "wave_phase"
    )
    Canvas(modifier = modifier) {
        val barCount = 32
        val gap = 4.dp.toPx()
        val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(2f)
        val centerY = size.height / 2f
        val maxAmp = size.height * 0.44f

        for (i in 0 until barCount) {
            val norm = (i.toFloat() / barCount) * 2f - 1f
            val envelope = (1f - norm * norm).coerceAtLeast(0.12f)
            val amp = if (isActive) {
                val base = 0.2f + audioLevel.coerceIn(0f, 1f) * 0.8f
                val wave = 0.45f + 0.55f * kotlin.math.abs(sin(phase + i * 0.42f))
                maxAmp * envelope * base * wave
            } else {
                maxAmp * envelope * 0.08f
            }
            val x = i * (barWidth + gap)
            drawRoundRect(
                color = accentColor.copy(alpha = if (isActive) 0.45f + envelope * 0.5f else 0.22f),
                topLeft = Offset(x, centerY - amp),
                size = Size(barWidth, (amp * 2f).coerceAtLeast(2.dp.toPx())),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun HudGlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color = JarvisBorderSubtle,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(JarvisGlass)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .drawBehind {
                // Precision Stark corner brackets
                val tick = 10.dp.toPx()
                val stroke = 2.dp.toPx()
                val accent = JarvisCyan.copy(alpha = 0.65f)
                // Top-left
                drawLine(accent, Offset(0f, 0f), Offset(tick, 0f), stroke)
                drawLine(accent, Offset(0f, 0f), Offset(0f, tick), stroke)
                // Top-right
                drawLine(accent, Offset(size.width, 0f), Offset(size.width - tick, 0f), stroke)
                drawLine(accent, Offset(size.width, 0f), Offset(size.width, tick), stroke)
                // Bottom-left
                drawLine(accent, Offset(0f, size.height), Offset(tick, size.height), stroke)
                drawLine(accent, Offset(0f, size.height), Offset(0f, size.height - tick), stroke)
                // Bottom-right
                drawLine(accent, Offset(size.width, size.height), Offset(size.width - tick, size.height), stroke)
                drawLine(accent, Offset(size.width, size.height), Offset(size.width, size.height - tick), stroke)
            }
            .padding(14.dp)
    ) {
        Column(content = content)
    }
}

@Composable
fun TelemetryGauge(
    label: String,
    valueText: String,
    fraction: Float,
    accentColor: Color = JarvisCyan,
    size: Dp = 94.dp,
    modifier: Modifier = Modifier
) {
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
                    color = JarvisCyan.copy(alpha = 0.14f),
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                drawArc(
                    color = accentColor,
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
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp),
                color = JarvisArcWhite,
                maxLines = 1
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = JarvisTextSecondary,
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
        border = BorderStroke(1.dp, color.copy(alpha = 0.5f))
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("hud_back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Navigate back",
                tint = JarvisCyan
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.headlineMedium,
                color = JarvisArcWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = JarvisTextMuted,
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
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .width(14.dp)
                .height(2.dp)
                .background(JarvisCyan)
        )
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelLarge,
            color = JarvisIce
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(JarvisBorderSubtle)
        )
    }
}

@Composable
fun MetricRow(
    label: String,
    value: String,
    valueColor: Color = JarvisTextPrimary
) {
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
            color = JarvisTextSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
