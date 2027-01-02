package com.example.ui.components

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
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.ui.theme.LocalUltronThemeTokens

/**
 * Consistent flagship Top App Bar: Back button + 20sp Bold Title (+ optional subtitle) + Right action icon.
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
                tint = tokens.primary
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
                    color = tokens.textSecondary,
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
 * Interactive card with 0.98 scale press animation, ripple, and light haptic feedback.
 * Honors animationLevel == "OFF" and hapticsEnabled.
 */
@Composable
fun UltronScaleCard(
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    borderColor: Color = Color.Unspecified,
    containerColor: Color = Color.Unspecified,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = LocalUltronThemeTokens.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val animOff = tokens.animationLevel.equals("OFF", true)
    val scale by animateFloatAsState(
        targetValue = if (!animOff && pressed && onClick != null) 0.98f else 1.0f,
        animationSpec = tween(durationMillis = if (animOff) 0 else 120),
        label = "ultron_card_scale"
    )
    val shape = RoundedCornerShape(tokens.cornerRadius)
    val resolvedBg = if (containerColor == Color.Unspecified) {
        tokens.surface.copy(alpha = if (tokens.glassBlurEnabled) tokens.surfaceOpacity.coerceIn(0.65f, 1f) else 1f)
    } else containerColor
    val resolvedBorder = if (borderColor == Color.Unspecified) tokens.border else borderColor

    Surface(
        shape = shape,
        color = resolvedBg,
        border = BorderStroke(tokens.borderThickness, resolvedBorder),
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null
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
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = tokens.primary,
        modifier = modifier.padding(start = 6.dp, top = 12.dp, bottom = 4.dp)
    )
}

/**
 * Consistent Settings row: Icon + Title + Subtitle + Optional Badge + Chevron (48dp+ min touch target).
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
    iconTint: Color = Color.Unspecified
) {
    val tokens = LocalUltronThemeTokens.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val animOff = tokens.animationLevel.equals("OFF", true)
    val scale by animateFloatAsState(
        targetValue = if (!animOff && pressed) 0.98f else 1.0f,
        animationSpec = tween(durationMillis = if (animOff) 0 else 110),
        label = "settings_row_scale"
    )
    val resolvedIconTint = if (iconTint == Color.Unspecified) tokens.primary else iconTint
    val resolvedBadgeColor = if (badgeColor == Color.Unspecified) tokens.primary else badgeColor

    Surface(
        shape = RoundedCornerShape(tokens.cornerRadius),
        color = tokens.surface.copy(alpha = if (tokens.glassBlurEnabled) tokens.surfaceOpacity.coerceIn(0.68f, 1f) else 1f),
        border = BorderStroke(tokens.borderThickness, tokens.border),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(interactionSource = interactionSource, indication = null) {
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
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(resolvedIconTint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = resolvedIconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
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
            if (!badgeText.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = resolvedBadgeColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, resolvedBadgeColor.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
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
                .size(64.dp)
                .clip(CircleShape)
                .background(tokens.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tokens.primary,
                modifier = Modifier.size(30.dp)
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
                shape = RoundedCornerShape(tokens.cornerRadius),
                colors = ButtonDefaults.buttonColors(
                    containerColor = tokens.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(actionLabel, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
            }
        }
    }
}

@Composable
fun UltronErrorState(
    message: String,
    onRetry: () -> Unit,
    retryLabel: String = "Abar chesta koro",
    modifier: Modifier = Modifier
) {
    val tokens = LocalUltronThemeTokens.current
    Surface(
        shape = RoundedCornerShape(tokens.cornerRadius),
        color = MaterialTheme.colorScheme.error.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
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
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textPrimary,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.18f),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clickable(onClick = onRetry)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                    Text(retryLabel, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

/**
 * Shimmer skeleton placeholder instead of spinning progress bars.
 */
@Composable
fun UltronShimmerList(
    count: Int = 3,
    modifier: Modifier = Modifier
) {
    val tokens = LocalUltronThemeTokens.current
    val animOff = tokens.animationLevel.equals("OFF", true)
    val shift = if (animOff) {
        0.5f
    } else {
        val transition = rememberInfiniteTransition(label = "ultron_shimmer")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
            label = "shimmer_shift"
        )
        value
    }
    val base = tokens.surfaceElevated.copy(alpha = 0.55f)
    val highlight = tokens.primary.copy(alpha = 0.16f)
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
                    .clip(RoundedCornerShape(tokens.cornerRadius))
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
            Surface(
                shape = RoundedCornerShape(tokens.cornerRadius.coerceAtMost(14.dp)),
                color = if (selected) tokens.primary.copy(alpha = 0.20f) else tokens.surfaceElevated.copy(alpha = 0.65f),
                border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) tokens.primary else tokens.border),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clickable {
                        if (tokens.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(id)
                    }
                    .testTag("${testTagPrefix}_${id.lowercase()}")
            ) {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
                        color = if (selected) tokens.primary else tokens.textSecondary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
