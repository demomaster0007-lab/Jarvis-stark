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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalUltronMotionConfig
import com.example.ui.theme.LocalUltronThemeTokens
import com.example.ui.theme.UltronDesignTokens

/**
 * Restrained holographic Top App Bar: crisp back arrow, semibold title, optional right action.
 */
@Composable
fun UltronTopBar(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    rightIcon: ImageVector? = null,
    rightContentDescription: String? = null,
    onRightClick: (() -> Unit)? = null,
    rightTestTag: String? = null
) {
    val tokens = LocalUltronThemeTokens.current
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = {
                if (tokens.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onBack()
            },
            modifier = Modifier.testTag("ultron_topbar_back")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = tokens.textPrimary
            )
        }
        Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = tokens.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (rightIcon != null && onRightClick != null) {
            IconButton(
                onClick = {
                    if (tokens.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onRightClick()
                },
                modifier = if (rightTestTag != null) Modifier.testTag(rightTestTag) else Modifier
            ) {
                Icon(
                    imageVector = rightIcon,
                    contentDescription = rightContentDescription ?: title,
                    tint = tokens.primary
                )
            }
        } else {
            Spacer(Modifier.width(12.dp))
        }
    }
}

/**
 * Film-accurate dark glass card:
 *  - 14–18dp radius, 1dp hairline border at 8–12% white, soft elevation 2–6dp
 *  - Press: scale 0.98 + border alpha +0.08, 120ms, clipped ripple, zero bounce
 *  - Selected: 1dp accent border + 8% accent fill + 2dp left accent bar
 *  - Hovered: same as selected at lower alpha
 */
@Composable
fun UltronScaleCard(
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    borderColor: Color = Color.Unspecified,
    containerColor: Color = Color.Unspecified,
    selected: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = LocalUltronThemeTokens.current
    val motion = LocalUltronMotionConfig.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val hovered by interactionSource.collectIsHoveredAsState()
    val animOff = tokens.animationLevel.equals("OFF", true) || motion.reducedMotion
    val microMs = if (animOff) UltronDesignTokens.DurationReducedFade else UltronDesignTokens.DurationMicro

    val scale by animateFloatAsState(
        targetValue = if (!animOff && pressed && onClick != null) 0.98f else 1.0f,
        animationSpec = tween(durationMillis = microMs, easing = FastOutSlowInEasing),
        label = "ultron_card_scale"
    )
    val shape = RoundedCornerShape(tokens.cornerRadius.coerceIn(14.dp, 18.dp))

    val baseBorder = when {
        borderColor != Color.Unspecified -> borderColor
        selected -> tokens.primary.copy(alpha = 0.85f)
        hovered -> tokens.primary.copy(alpha = 0.42f)
        else -> tokens.borderSubtleHairline
    }
    val targetBorder = if (pressed && onClick != null) {
        baseBorder.copy(alpha = (baseBorder.alpha + 0.08f).coerceAtMost(1f))
    } else baseBorder
    val animatedBorder by animateColorAsState(
        targetValue = targetBorder,
        animationSpec = tween(durationMillis = microMs, easing = FastOutSlowInEasing),
        label = "card_border"
    )

    val resolvedBg = when {
        containerColor != Color.Unspecified -> containerColor
        selected -> tokens.primary.copy(alpha = 0.08f)
        hovered -> tokens.primary.copy(alpha = 0.04f)
        else -> tokens.surface.copy(alpha = if (tokens.glassBlurEnabled) tokens.surfaceOpacity.coerceIn(0.84f, 0.96f) else 1f)
    }

    val leftAccentBarColor = if (selected) tokens.primary else Color.Transparent

    Surface(
        shape = shape,
        color = resolvedBg,
        shadowElevation = if (tokens.isLight) 2.dp else 4.dp,
        border = BorderStroke(1.dp, animatedBorder),
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .drawWithContent {
                drawContent()
                if (selected) {
                    val barW = 2.dp.toPx()
                    drawRect(
                        color = leftAccentBarColor,
                        topLeft = Offset.Zero,
                        size = Size(barW, size.height)
                    )
                }
            }
            .hoverable(interactionSource)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = ripple(bounded = true, color = tokens.primary.copy(alpha = 0.18f))
                    ) {
                        if (tokens.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    }
                } else Modifier
            )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            content = content
        )
    }
}

@Composable
fun UltronSettingsSectionHeader(
    title: String,
    modifier: Modifier = Modifier
) {
    val tokens = LocalUltronThemeTokens.current
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.5.sp
        ),
        color = tokens.textMuted,
        modifier = modifier.padding(start = 6.dp, top = 12.dp, bottom = 4.dp)
    )
}

/**
 * Clean restrained Settings row: single-stroke icon, title, muted subtitle, optional badge, chevron.
 * Press scale 0.98 + hairline border brighten, 120ms, clipped ripple, 48dp+ touch target.
 */
@Composable
fun UltronSettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeText: String? = null,
    badgeColor: Color = Color.Unspecified,
    iconTint: Color = Color.Unspecified,
    selected: Boolean = false
) {
    val tokens = LocalUltronThemeTokens.current
    val motion = LocalUltronMotionConfig.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val hovered by interactionSource.collectIsHoveredAsState()
    val animOff = tokens.animationLevel.equals("OFF", true) || motion.reducedMotion
    val microMs = if (animOff) UltronDesignTokens.DurationReducedFade else UltronDesignTokens.DurationMicro

    val scale by animateFloatAsState(
        targetValue = if (!animOff && pressed) 0.98f else 1.0f,
        animationSpec = tween(durationMillis = microMs, easing = FastOutSlowInEasing),
        label = "settings_row_scale"
    )
    val shape = RoundedCornerShape(tokens.cornerRadius.coerceIn(14.dp, 18.dp))
    val resolvedIconTint = if (iconTint == Color.Unspecified) tokens.primary else iconTint
    val resolvedBadgeColor = if (badgeColor == Color.Unspecified) tokens.primary else badgeColor

    val baseBorder = when {
        selected -> tokens.primary.copy(alpha = 0.85f)
        hovered -> tokens.primary.copy(alpha = 0.42f)
        else -> tokens.borderSubtleHairline
    }
    val borderColor = if (pressed) baseBorder.copy(alpha = (baseBorder.alpha + 0.08f).coerceAtMost(1f)) else baseBorder
    val bgColor = when {
        selected -> tokens.primary.copy(alpha = 0.08f)
        hovered -> tokens.primary.copy(alpha = 0.04f)
        else -> tokens.surface.copy(alpha = if (tokens.glassBlurEnabled) tokens.surfaceOpacity.coerceIn(0.84f, 0.96f) else 1f)
    }

    Surface(
        shape = shape,
        color = bgColor,
        shadowElevation = if (tokens.isLight) 2.dp else 3.dp,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .drawWithContent {
                drawContent()
                if (selected) {
                    drawRect(
                        color = tokens.primary,
                        topLeft = Offset.Zero,
                        size = Size(2.dp.toPx(), size.height)
                    )
                }
            }
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = tokens.primary.copy(alpha = 0.16f))
            ) {
                if (tokens.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(resolvedIconTint.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = resolvedIconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = tokens.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!badgeText.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = resolvedBadgeColor.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, resolvedBadgeColor.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = resolvedBadgeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        maxLines = 1
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = tokens.textMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun UltronEmptyState(
    icon: ImageVector,
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val tokens = LocalUltronThemeTokens.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(tokens.primary.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tokens.primary,
                modifier = Modifier.size(26.dp)
            )
        }
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.textSecondary,
            textAlign = TextAlign.Center
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(tokens.cornerRadius.coerceIn(12.dp, 16.dp)),
                colors = ButtonDefaults.buttonColors(
                    containerColor = tokens.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(actionLabel, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
            }
        }
    }
}

@Composable
fun UltronErrorState(
    message: String,
    onRetry: () -> Unit,
    retryLabel: String = "Retry",
    modifier: Modifier = Modifier
) {
    val tokens = LocalUltronThemeTokens.current
    Surface(
        shape = RoundedCornerShape(tokens.cornerRadius.coerceIn(14.dp, 18.dp)),
        color = tokens.error.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, tokens.error.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.ErrorOutline,
                contentDescription = "Error",
                tint = tokens.error,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textPrimary,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = tokens.error.copy(alpha = 0.14f),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clickable(onClick = onRetry)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = tokens.error, modifier = Modifier.size(16.dp))
                    Text(retryLabel, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = tokens.error)
                }
            }
        }
    }
}

/**
 * Restrained shimmer skeleton placeholder respecting reduce-motion.
 */
@Composable
fun UltronShimmerList(
    count: Int = 3,
    modifier: Modifier = Modifier
) {
    val tokens = LocalUltronThemeTokens.current
    val motion = LocalUltronMotionConfig.current
    val animOff = tokens.animationLevel.equals("OFF", true) || motion.reducedMotion
    val shift = if (animOff) {
        0.5f
    } else {
        val transition = rememberInfiniteTransition(label = "ultron_shimmer")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart),
            label = "shimmer_shift"
        )
        value
    }
    val base = tokens.surfaceElevated.copy(alpha = 0.50f)
    val highlight = tokens.textPrimary.copy(alpha = 0.08f)
    val brush = Brush.horizontalGradient(
        colors = listOf(base, highlight, base),
        startX = shift * 600f - 200f,
        endX = shift * 600f + 200f
    )
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(count) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(RoundedCornerShape(tokens.cornerRadius.coerceIn(14.dp, 18.dp)))
                    .background(brush)
            )
        }
    }
}

@Composable
fun UltronOptionChipRow(
    options: List<Pair<String, String>>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "option"
) {
    val tokens = LocalUltronThemeTokens.current
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { (id, label) ->
            val selected = selectedId.equals(id, ignoreCase = true)
            val shape = RoundedCornerShape(12.dp)
            Surface(
                shape = shape,
                color = if (selected) tokens.primary.copy(alpha = 0.08f) else tokens.surface.copy(alpha = 0.86f),
                border = BorderStroke(1.dp, if (selected) tokens.primary.copy(alpha = 0.85f) else tokens.borderSubtleHairline),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(shape)
                    .drawWithContent {
                        drawContent()
                        if (selected) {
                            drawRect(
                                color = tokens.primary,
                                topLeft = Offset.Zero,
                                size = Size(2.dp.toPx(), size.height)
                            )
                        }
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(bounded = true, color = tokens.primary.copy(alpha = 0.16f))
                    ) {
                        if (tokens.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(id)
                    }
                    .testTag("${testTagPrefix}_${id.lowercase()}")
            ) {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal),
                        color = if (selected) tokens.textPrimary else tokens.textSecondary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
