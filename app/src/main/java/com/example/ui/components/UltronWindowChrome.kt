package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Minimize
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.engine.UltronFloatingWindowState
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisBorderBright
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisGlassStrong
import com.example.ui.theme.JarvisIce
import com.example.ui.theme.JarvisObsidian
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.UltronCrimson
import kotlin.math.roundToInt

/**
 * Full-featured desktop window chrome with:
 * - True 4-corner AND 4-edge diagonal/axis resizing (using rememberUpdatedState to prevent jump/stale closure bugs)
 * - Smooth drag & drop with edge snap detection (LEFT / RIGHT / MAX)
 * - Double-tap title bar to maximize / restore
 * - Always-on-top pin toggle
 * - Adjustable opacity slider
 * - Split-screen Left/Right quick snap buttons
 * - Minimize, Maximize/Restore, Close with >= 48.dp touch targets
 */
@Composable
fun UltronDesktopWindowFrame(
    windowState: UltronFloatingWindowState,
    areaWidthPx: Float,
    areaHeightPx: Float,
    areaWidthDp: Int,
    areaHeightDp: Int,
    accentColor: Color = JarvisCyan,
    onFocus: () -> Unit,
    onMove: (Float, Float) -> Unit,
    onResize: (Int, Int) -> Unit,
    onSetBounds: (Float, Float, Int, Int) -> Unit = { nx, ny, nw, nh ->
        onMove(nx, ny)
        onResize(nw, nh)
    },
    onSnap: (String) -> Unit = {},
    onToggleAlwaysOnTop: () -> Unit = {},
    onOpacityChange: (Float) -> Unit = {},
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val density = LocalDensity.current
    var showOpacityBar by remember { mutableStateOf(false) }

    val minW = windowState.type.minWidthDp.coerceAtMost((areaWidthDp - 8).coerceAtLeast(180))
    val minH = windowState.type.minHeightDp.coerceAtMost((areaHeightDp - 8).coerceAtLeast(150))
    val maxW = (areaWidthDp - 4).coerceAtLeast(minW)
    val maxH = (areaHeightDp - 4).coerceAtLeast(minH)

    val effectiveW = when {
        windowState.isMaximized || windowState.snapMode == "MAX" -> (areaWidthDp - 6).coerceAtLeast(minW)
        windowState.snapMode == "LEFT" || windowState.snapMode == "RIGHT" -> ((areaWidthDp - 12) / 2).coerceAtLeast(minW)
        else -> windowState.widthDp.coerceIn(minW, maxW)
    }
    val effectiveH = when {
        windowState.isMaximized || windowState.snapMode == "MAX" ||
            windowState.snapMode == "LEFT" || windowState.snapMode == "RIGHT" -> (areaHeightDp - 6).coerceAtLeast(minH)
        else -> windowState.heightDp.coerceIn(minH, maxH)
    }

    val winWpx = with(density) { effectiveW.dp.toPx() }
    val winHpx = with(density) { effectiveH.dp.toPx() }

    val clampedX = when {
        windowState.isMaximized || windowState.snapMode == "MAX" || windowState.snapMode == "LEFT" -> with(density) { 3.dp.toPx() }
        windowState.snapMode == "RIGHT" -> (areaWidthPx - winWpx - with(density) { 3.dp.toPx() }).coerceAtLeast(0f)
        else -> windowState.xPx.coerceIn(0f, (areaWidthPx - winWpx).coerceAtLeast(0f))
    }
    val clampedY = when {
        windowState.isMaximized || windowState.snapMode == "MAX" ||
            windowState.snapMode == "LEFT" || windowState.snapMode == "RIGHT" -> with(density) { 3.dp.toPx() }
        else -> windowState.yPx.coerceIn(0f, (areaHeightPx - winHpx).coerceAtLeast(0f))
    }

    // Fresh references inside pointerInput closures so drag/resize never jump or stutter
    val latestX by rememberUpdatedState(clampedX)
    val latestY by rememberUpdatedState(clampedY)
    val latestW by rememberUpdatedState(effectiveW)
    val latestH by rememberUpdatedState(effectiveH)
    val latestAreaWpx by rememberUpdatedState(areaWidthPx)
    val latestAreaHpx by rememberUpdatedState(areaHeightPx)
    val latestAreaWdp by rememberUpdatedState(areaWidthDp)
    val latestAreaHdp by rememberUpdatedState(areaHeightDp)
    val latestOnMove by rememberUpdatedState(onMove)
    val latestOnSetBounds by rememberUpdatedState(onSetBounds)
    val latestOnSnap by rememberUpdatedState(onSnap)
    val latestOnFocus by rememberUpdatedState(onFocus)
    val latestOnToggleMax by rememberUpdatedState(onToggleMaximize)
    val latestMaximized by rememberUpdatedState(windowState.isMaximized || windowState.snapMode != "NONE")

    fun applyResize(leftDeltaPx: Float, topDeltaPx: Float, rightDeltaPx: Float, bottomDeltaPx: Float) {
        val densityScale = density.density
        var x = latestX
        var y = latestY
        var wDp = latestW.toFloat()
        var hDp = latestH.toFloat()

        if (rightDeltaPx != 0f) {
            wDp = (wDp + rightDeltaPx / densityScale).coerceIn(minW.toFloat(), latestAreaWdp.toFloat() - x / densityScale)
        }
        if (leftDeltaPx != 0f) {
            val proposedW = (wDp - leftDeltaPx / densityScale).coerceIn(minW.toFloat(), latestAreaWdp.toFloat())
            val actualDeltaWpx = (wDp - proposedW) * densityScale
            val nextX = (x + actualDeltaWpx).coerceAtLeast(0f)
            if (nextX != x || proposedW != wDp) {
                x = nextX
                wDp = proposedW.coerceAtMost(latestAreaWdp.toFloat() - x / densityScale)
            }
        }
        if (bottomDeltaPx != 0f) {
            hDp = (hDp + bottomDeltaPx / densityScale).coerceIn(minH.toFloat(), latestAreaHdp.toFloat() - y / densityScale)
        }
        if (topDeltaPx != 0f) {
            val proposedH = (hDp - topDeltaPx / densityScale).coerceIn(minH.toFloat(), latestAreaHdp.toFloat())
            val actualDeltaHpx = (hDp - proposedH) * densityScale
            val nextY = (y + actualDeltaHpx).coerceAtLeast(0f)
            if (nextY != y || proposedH != hDp) {
                y = nextY
                hDp = proposedH.coerceAtMost(latestAreaHdp.toFloat() - y / densityScale)
            }
        }
        latestOnSetBounds(
            x.coerceIn(0f, (latestAreaWpx - wDp * densityScale).coerceAtLeast(0f)),
            y.coerceIn(0f, (latestAreaHpx - hDp * densityScale).coerceAtLeast(0f)),
            wDp.roundToInt().coerceIn(minW, maxW),
            hDp.roundToInt().coerceIn(minH, maxH)
        )
    }

    val effectiveZ = if (windowState.alwaysOnTop) windowState.zOrder + 500f else windowState.zOrder
    val alphaBg = windowState.opacity.coerceIn(0.45f, 1f)

    Surface(
        modifier = Modifier
            .zIndex(effectiveZ)
            .offset { IntOffset(clampedX.roundToInt(), clampedY.roundToInt()) }
            .width(effectiveW.dp)
            .height(effectiveH.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onFocus
            )
            .testTag("floating_win_${windowState.type.name}"),
        shape = RoundedCornerShape(12.dp),
        color = JarvisGlassStrong.copy(alpha = alphaBg),
        border = BorderStroke(
            width = if (windowState.alwaysOnTop) 1.8.dp else 1.25.dp,
            brush = Brush.linearGradient(
                listOf(accentColor.copy(alpha = 0.92f), JarvisBorderBright.copy(alpha = 0.5f), UltronCrimson.copy(alpha = 0.32f))
            )
        ),
        shadowElevation = 14.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Draggable & Double-Tap-to-Maximize Titlebar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(accentColor.copy(alpha = 0.24f), JarvisObsidian.copy(alpha = 0.85f), accentColor.copy(alpha = 0.14f))
                            )
                        )
                        .pointerInput(windowState.type) {
                            detectTapGestures(
                                onTap = { latestOnFocus() },
                                onDoubleTap = { latestOnToggleMax() }
                            )
                        }
                        .pointerInput(windowState.type) {
                            detectDragGestures(
                                onDragStart = {
                                    latestOnFocus()
                                    if (latestMaximized) latestOnSnap("NONE")
                                },
                                onDragEnd = {
                                    val snapMargin = 20f
                                    when {
                                        latestX <= snapMargin -> latestOnSnap("LEFT")
                                        latestX + latestW * density.density >= latestAreaWpx - snapMargin -> latestOnSnap("RIGHT")
                                        latestY <= 6f -> latestOnSnap("MAX")
                                    }
                                },
                                onDrag = { change, drag ->
                                    change.consume()
                                    val wPx = latestW * density.density
                                    val hPx = latestH * density.density
                                    val nx = (latestX + drag.x).coerceIn(0f, (latestAreaWpx - wPx).coerceAtLeast(0f))
                                    val ny = (latestY + drag.y).coerceIn(0f, (latestAreaHpx - hPx).coerceAtLeast(0f))
                                    latestOnMove(nx, ny)
                                }
                            )
                        }
                        .padding(start = 8.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            Icons.Default.DragHandle,
                            contentDescription = "Drag window",
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = windowState.type.title.uppercase(),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = JarvisArcWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { onToggleAlwaysOnTop() },
                            modifier = Modifier.testTag("win_pin_${windowState.type.name}")
                        ) {
                            Icon(
                                Icons.Default.PushPin,
                                contentDescription = if (windowState.alwaysOnTop) "Unpin window" else "Always on top",
                                tint = if (windowState.alwaysOnTop) JarvisEmerald else JarvisTextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(
                            onClick = { showOpacityBar = !showOpacityBar },
                            modifier = Modifier.testTag("win_opacity_${windowState.type.name}")
                        ) {
                            Icon(
                                Icons.Default.Opacity,
                                contentDescription = "Window transparency",
                                tint = if (showOpacityBar) JarvisCyan else JarvisIce,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                val nextSnap = when (windowState.snapMode) {
                                    "LEFT" -> "RIGHT"
                                    "RIGHT" -> "NONE"
                                    else -> "LEFT"
                                }
                                onSnap(nextSnap)
                            },
                            modifier = Modifier.testTag("win_snap_${windowState.type.name}")
                        ) {
                            Icon(
                                Icons.Default.VerticalSplit,
                                contentDescription = "Split screen snap",
                                tint = if (windowState.snapMode == "LEFT" || windowState.snapMode == "RIGHT") JarvisCyan else JarvisIce,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(
                            onClick = onMinimize,
                            modifier = Modifier.testTag("win_min_${windowState.type.name}")
                        ) {
                            Icon(Icons.Default.Minimize, contentDescription = "Minimize window", tint = JarvisIce, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = onToggleMaximize,
                            modifier = Modifier.testTag("win_max_${windowState.type.name}")
                        ) {
                            Icon(
                                if (windowState.isMaximized || windowState.snapMode == "MAX") Icons.Default.CloseFullscreen else Icons.Default.OpenInFull,
                                contentDescription = if (windowState.isMaximized) "Restore window size" else "Maximize window",
                                tint = JarvisIce,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.testTag("win_close_${windowState.type.name}")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close window", tint = UltronCrimson, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // Optional Adjustable Transparency Bar
                AnimatedVisibility(visible = showOpacityBar) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(JarvisObsidian.copy(alpha = 0.88f))
                            .padding(horizontal = 10.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("OPACITY", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                        Slider(
                            value = windowState.opacity,
                            onValueChange = onOpacityChange,
                            valueRange = 0.50f..1.0f,
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(thumbColor = accentColor, activeTrackColor = accentColor)
                        )
                        Text("${(windowState.opacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                    }
                }

                // Window Body
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    content = content
                )
            }

            // ALL 4 EDGES + ALL 4 CORNERS RESIZE HIT ZONES (active when not maximized)
            if (!windowState.isMaximized && windowState.snapMode != "MAX") {
                val edgeThick = 14.dp
                val cornerSize = 24.dp
                val topCornerSize = 10.dp

                // Left Edge
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .width(edgeThick)
                        .fillMaxHeight()
                        .padding(vertical = cornerSize)
                        .pointerInput(windowState.type) {
                            detectDragGestures(
                                onDragStart = { latestOnFocus() },
                                onDrag = { c, d -> c.consume(); applyResize(leftDeltaPx = d.x, 0f, 0f, 0f) }
                            )
                        }
                        .testTag("win_resize_left_${windowState.type.name}")
                )
                // Right Edge
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(edgeThick)
                        .fillMaxHeight()
                        .padding(vertical = cornerSize)
                        .pointerInput(windowState.type) {
                            detectDragGestures(
                                onDragStart = { latestOnFocus() },
                                onDrag = { c, d -> c.consume(); applyResize(0f, 0f, rightDeltaPx = d.x, 0f) }
                            )
                        }
                        .testTag("win_resize_right_${windowState.type.name}")
                )
                // Bottom Edge
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(edgeThick)
                        .padding(horizontal = cornerSize)
                        .pointerInput(windowState.type) {
                            detectDragGestures(
                                onDragStart = { latestOnFocus() },
                                onDrag = { c, d -> c.consume(); applyResize(0f, 0f, 0f, bottomDeltaPx = d.y) }
                            )
                        }
                        .testTag("win_resize_bottom_${windowState.type.name}")
                )
                // Top Edge (narrow band above title bar center so it doesn't interfere with drag)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(6.dp)
                        .padding(horizontal = cornerSize)
                        .pointerInput(windowState.type) {
                            detectDragGestures(
                                onDragStart = { latestOnFocus() },
                                onDrag = { c, d -> c.consume(); applyResize(0f, topDeltaPx = d.y, 0f, 0f) }
                            )
                        }
                        .testTag("win_resize_top_${windowState.type.name}")
                )

                // Top-Left Corner (compact so it never steals titlebar tap/drag)
                ResizeCornerGrip(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .size(topCornerSize)
                        .pointerInput(windowState.type) {
                            detectDragGestures(
                                onDragStart = { latestOnFocus() },
                                onDrag = { c, d -> c.consume(); applyResize(leftDeltaPx = d.x, topDeltaPx = d.y, 0f, 0f) }
                            )
                        }
                        .testTag("win_resize_tl_${windowState.type.name}"),
                    accentColor = accentColor,
                    alignment = Alignment.TopStart
                )
                // Top-Right Corner (compact so it never blocks the Close button at 24.dp, 24.dp)
                ResizeCornerGrip(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(topCornerSize)
                        .pointerInput(windowState.type) {
                            detectDragGestures(
                                onDragStart = { latestOnFocus() },
                                onDrag = { c, d -> c.consume(); applyResize(0f, topDeltaPx = d.y, rightDeltaPx = d.x, 0f) }
                            )
                        }
                        .testTag("win_resize_tr_${windowState.type.name}"),
                    accentColor = accentColor,
                    alignment = Alignment.TopEnd
                )
                // Bottom-Left Corner
                ResizeCornerGrip(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .size(cornerSize)
                        .pointerInput(windowState.type) {
                            detectDragGestures(
                                onDragStart = { latestOnFocus() },
                                onDrag = { c, d -> c.consume(); applyResize(leftDeltaPx = d.x, 0f, 0f, bottomDeltaPx = d.y) }
                            )
                        }
                        .testTag("win_resize_bl_${windowState.type.name}"),
                    accentColor = accentColor,
                    alignment = Alignment.BottomStart
                )
                // Bottom-Right Corner
                ResizeCornerGrip(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(cornerSize)
                        .pointerInput(windowState.type) {
                            detectDragGestures(
                                onDragStart = { latestOnFocus() },
                                onDrag = { c, d -> c.consume(); applyResize(0f, 0f, rightDeltaPx = d.x, bottomDeltaPx = d.y) }
                            )
                        }
                        .testTag("win_resize_br_${windowState.type.name}"),
                    accentColor = accentColor,
                    alignment = Alignment.BottomEnd
                )
            }
        }
    }
}

@Composable
private fun ResizeCornerGrip(
    modifier: Modifier,
    accentColor: Color,
    alignment: Alignment
) {
    Box(modifier = modifier, contentAlignment = alignment) {
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = accentColor.copy(alpha = 0.25f),
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.72f)),
            modifier = Modifier.padding(2.dp)
        ) {
            Spacer(Modifier.size(8.dp))
        }
    }
}

fun formatMediaMs(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSec = ms / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%d:%02d".format(mins, secs)
}
