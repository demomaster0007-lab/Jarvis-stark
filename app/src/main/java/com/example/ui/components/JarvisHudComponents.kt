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
    val spin = rememberInfiniteTransition(label = "holo_core")
    val turn by spin.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(if (state == VoiceCoreState.THINKING) 6000 else 20000, easing = LinearEasing)),
        label = "turn"
    )
    val arcs = remember {
        val r = java.util.Random(7)
        List(170) {
            floatArrayOf(
                r.nextFloat() * 2.8f - 1.4f,
                r.nextFloat() * 6.283f,
                0.15f + r.nextFloat() * 0.9f,
                0.45f + r.nextFloat() * 0.6f,
                (r.nextInt(5) - 2).toFloat()
            )
        }
    }
    Canvas(modifier = modifier) {
        val c = center
        val radius = size.minDimension * 0.43f * (1f + audioLevel.coerceIn(0f, 1f) * 0.12f)
        val gold = Color(0xFFFF9D1E)
        val light = Color(0xFFFFE3A0)
        val plus = androidx.compose.ui.graphics.BlendMode.Plus
        drawCircle(Brush.radialGradient(listOf(gold.copy(alpha = 0.35f), Color.Transparent), c, radius * 1.15f), radius * 1.15f, c)
        fun point(lat: Float, lon: Float, k: Float): Pair<Offset, Float> {
            val x = cos(lat) * sin(lon) * k
            val y = sin(lat) * k
            val z = cos(lat) * cos(lon) * k
            val y2 = y * 0.93f - z * 0.36f
            val z2 = y * 0.36f + z * 0.93f
            return Offset(c.x + x * radius, c.y + y2 * radius) to z2
        }
        val count = if (visualEffects == "FULL") arcs.size else arcs.size / 2
        for (i in 0 until count) {
            val arc = arcs[i]
            val start = arc[1] + turn * arc[4]
            var last = point(arc[0], start, arc[3])
            for (n in 1..8) {
                val next = point(arc[0], start + arc[2] * n / 8f, arc[3])
                val alpha = (0.45f + next.second * 0.4f).coerceIn(0.1f, 0.9f)
                drawLine(if (i % 4 == 0) light else gold, last.first, next.first, if (i % 9 == 0) 4f else 1.6f, alpha = alpha, blendMode = plus)
                if (n == 8) drawCircle(light, 2.4f, next.first, alpha = alpha, blendMode = plus)
                if (n == 4 && i % 6 == 0) drawLine(gold, next.first, point(arc[0], start + arc[2] / 2f, arc[3] * 0.45f).first, 1f, alpha = alpha * 0.6f, blendMode = plus)
                last = next
            }
        }
        for (k in 1..3) drawCircle(gold.copy(alpha = 0.55f), radius * 0.1f * k, c, style = Stroke(2f))
        drawCircle(Brush.radialGradient(listOf(Color.White, gold, Color.Transparent), c, radius * 0.22f), radius * 0.22f, c)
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
