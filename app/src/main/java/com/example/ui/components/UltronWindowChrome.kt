package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.ui.theme.JarvisGlassStrong
import com.example.ui.theme.JarvisIce
import com.example.ui.theme.JarvisObsidian
import com.example.ui.theme.UltronCrimson
import kotlin.math.roundToInt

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
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val density = LocalDensity.current
    val effectiveW = if (windowState.isMaximized) {
        (areaWidthDp - 8).coerceAtLeast(280)
    } else {
        windowState.widthDp.coerceIn(260, (areaWidthDp - 8).coerceAtLeast(260))
    }
    val effectiveH = if (windowState.isMaximized) {
        (areaHeightDp - 8).coerceAtLeast(200)
    } else {
        windowState.heightDp.coerceIn(190, (areaHeightDp - 8).coerceAtLeast(190))
    }

    val winWpx = with(density) { effectiveW.dp.toPx() }
    val winHpx = with(density) { effectiveH.dp.toPx() }
    val clampedX = if (windowState.isMaximized) 4f else windowState.xPx.coerceIn(0f, (areaWidthPx - winWpx).coerceAtLeast(0f))
    val clampedY = if (windowState.isMaximized) 4f else windowState.yPx.coerceIn(0f, (areaHeightPx - winHpx).coerceAtLeast(0f))

    Surface(
        modifier = Modifier
            .zIndex(windowState.zOrder)
            .offset { IntOffset(clampedX.roundToInt(), clampedY.roundToInt()) }
            .width(effectiveW.dp)
            .height(effectiveH.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onFocus
            )
            .testTag("floating_win_${windowState.type.name}"),
        shape = RoundedCornerShape(14.dp),
        color = JarvisGlassStrong.copy(alpha = 0.96f),
        border = BorderStroke(1.3.dp, accentColor.copy(alpha = 0.72f)),
        shadowElevation = 12.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Draggable Titlebar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .background(accentColor.copy(alpha = 0.16f))
                        .pointerInput(windowState.type, windowState.isMaximized, areaWidthPx, areaHeightPx) {
                            if (!windowState.isMaximized) {
                                detectDragGestures(
                                    onDragStart = { onFocus() },
                                    onDrag = { change, drag ->
                                        change.consume()
                                        val nx = (windowState.xPx + drag.x).coerceIn(0f, (areaWidthPx - winWpx).coerceAtLeast(0f))
                                        val ny = (windowState.yPx + drag.y).coerceIn(0f, (areaHeightPx - winHpx).coerceAtLeast(0f))
                                        onMove(nx, ny)
                                    }
                                )
                            }
                        }
                        .padding(start = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.DragHandle,
                            contentDescription = "Drag window",
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = windowState.type.title.uppercase(),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = JarvisArcWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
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
                                if (windowState.isMaximized) Icons.Default.CloseFullscreen else Icons.Default.OpenInFull,
                                contentDescription = if (windowState.isMaximized) "Restore window size" else "Maximize window",
                                tint = JarvisIce,
                                modifier = Modifier.size(18.dp)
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

                // Body
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(8.dp),
                    content = content
                )
            }

            // Corner Resize Handle when not maximized
            if (!windowState.isMaximized) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(48.dp)
                        .pointerInput(windowState.type, areaWidthDp, areaHeightDp) {
                            detectDragGestures(
                                onDragStart = { onFocus() },
                                onDrag = { change, drag ->
                                    change.consume()
                                    val dxDp = with(density) { drag.x.toDp().value }.roundToInt()
                                    val dyDp = with(density) { drag.y.toDp().value }.roundToInt()
                                    val nextW = (windowState.widthDp + dxDp).coerceIn(260, (areaWidthDp - 8).coerceAtLeast(260))
                                    val nextH = (windowState.heightDp + dyDp).coerceIn(190, (areaHeightDp - 8).coerceAtLeast(190))
                                    onResize(nextW, nextH)
                                }
                            )
                        },
                    contentAlignment = Alignment.BottomEnd
                ) {
                    Surface(
                        shape = RoundedCornerShape(topStart = 8.dp, bottomEnd = 12.dp),
                        color = accentColor.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, JarvisBorderBright),
                        modifier = Modifier.padding(4.dp)
                    ) {
                        Spacer(Modifier.size(12.dp))
                    }
                }
            }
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
