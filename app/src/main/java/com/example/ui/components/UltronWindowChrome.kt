package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.engine.UltronFloatingWindowState
import com.example.engine.WindowSnapZone
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisBorderBright
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisGlassStrong
import com.example.ui.theme.JarvisIce
import com.example.ui.theme.JarvisObsidian
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.LocalUltronMotionConfig
import com.example.ui.theme.LocalUltronThemeTokens
import com.example.ui.theme.UltronCrimson
import com.example.ui.theme.UltronDesignTokens
import kotlin.math.roundToInt

/**
 * Zero-lag 60-120fps desktop window chrome:
 * - Local gesture state during active drag/resize (zero ViewModel round-trip stutter)
 * - Free positioning to ANY corner/edge (auto-snap disabled by default unless user enables it)
 * - Full 10-zone snap menu (Left, Right, Top, Bottom, 4 Quadrants, Center, Fullscreen, Free)
 * - 8 working resize hit zones (4 edges + 4 corners), top corners compact so Close is NEVER blocked
 * - Separate independent Close (X), Minimize (-), Maximize/Restore, Pin, Opacity & Snap controls
 */
@Composable
fun UltronDesktopWindowFrame(
    windowState: UltronFloatingWindowState,
    areaWidthPx: Float,
    areaHeightPx: Float,
    areaWidthDp: Int,
    areaHeightDp: Int,
    accentColor: Color = JarvisCyan,
    autoSnapEnabled: Boolean = false,
    onFocus: () -> Unit,
    onMove: (Float, Float) -> Unit,
    onResize: (Int, Int) -> Unit,
    onSetBounds: (Float, Float, Int, Int) -> Unit = { nx, ny, nw, nh ->
        onMove(nx, ny)
        onResize(nw, nh)
    },
    onSnap: (String) -> Unit = {},
    onCenter: () -> Unit = {},
    onToggleAlwaysOnTop: () -> Unit = {},
    onOpacityChange: (Float) -> Unit = {},
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val density = LocalDensity.current
    val scale = density.density.coerceAtLeast(1f)
    var showOpacityBar by remember(windowState.windowId) { mutableStateOf(false) }
    var showSnapMenu by remember(windowState.windowId) { mutableStateOf(false) }

    val minW = windowState.type.minWidthDp.coerceAtMost((areaWidthDp - 8).coerceAtLeast(180))
    val minH = windowState.type.minHeightDp.coerceAtMost((areaHeightDp - 8).coerceAtLeast(140))
    val maxW = (areaWidthDp - 4).coerceAtLeast(minW)
    val maxH = (areaHeightDp - 4).coerceAtLeast(minH)
    val marginPx = with(density) { 3.dp.toPx() }
    val halfW = ((areaWidthDp - 10) / 2).coerceAtLeast(minW)
    val halfH = ((areaHeightDp - 10) / 2).coerceAtLeast(minH)

    // Compute canonical snapped or free target geometry
    val targetWdp: Float
    val targetHdp: Float
    val targetXpx: Float
    val targetYpx: Float
    when (windowState.snapZone) {
        WindowSnapZone.MAX -> {
            targetWdp = (areaWidthDp - 6).coerceAtLeast(minW).toFloat()
            targetHdp = (areaHeightDp - 6).coerceAtLeast(minH).toFloat()
            targetXpx = marginPx
            targetYpx = marginPx
        }
        WindowSnapZone.LEFT -> {
            targetWdp = halfW.toFloat()
            targetHdp = (areaHeightDp - 6).coerceAtLeast(minH).toFloat()
            targetXpx = marginPx
            targetYpx = marginPx
        }
        WindowSnapZone.RIGHT -> {
            targetWdp = halfW.toFloat()
            targetHdp = (areaHeightDp - 6).coerceAtLeast(minH).toFloat()
            targetXpx = (areaWidthPx - targetWdp * scale - marginPx).coerceAtLeast(0f)
            targetYpx = marginPx
        }
        WindowSnapZone.TOP -> {
            targetWdp = (areaWidthDp - 6).coerceAtLeast(minW).toFloat()
            targetHdp = halfH.toFloat()
            targetXpx = marginPx
            targetYpx = marginPx
        }
        WindowSnapZone.BOTTOM -> {
            targetWdp = (areaWidthDp - 6).coerceAtLeast(minW).toFloat()
            targetHdp = halfH.toFloat()
            targetXpx = marginPx
            targetYpx = (areaHeightPx - targetHdp * scale - marginPx).coerceAtLeast(0f)
        }
        WindowSnapZone.TOP_LEFT -> {
            targetWdp = halfW.toFloat(); targetHdp = halfH.toFloat()
            targetXpx = marginPx; targetYpx = marginPx
        }
        WindowSnapZone.TOP_RIGHT -> {
            targetWdp = halfW.toFloat(); targetHdp = halfH.toFloat()
            targetXpx = (areaWidthPx - targetWdp * scale - marginPx).coerceAtLeast(0f)
            targetYpx = marginPx
        }
        WindowSnapZone.BOTTOM_LEFT -> {
            targetWdp = halfW.toFloat(); targetHdp = halfH.toFloat()
            targetXpx = marginPx
            targetYpx = (areaHeightPx - targetHdp * scale - marginPx).coerceAtLeast(0f)
        }
        WindowSnapZone.BOTTOM_RIGHT -> {
            targetWdp = halfW.toFloat(); targetHdp = halfH.toFloat()
            targetXpx = (areaWidthPx - targetWdp * scale - marginPx).coerceAtLeast(0f)
            targetYpx = (areaHeightPx - targetHdp * scale - marginPx).coerceAtLeast(0f)
        }
        WindowSnapZone.NONE -> {
            targetWdp = windowState.widthDp.coerceIn(minW, maxW).toFloat()
            targetHdp = windowState.heightDp.coerceIn(minH, maxH).toFloat()
            targetXpx = windowState.xPx.coerceIn(0f, (areaWidthPx - targetWdp * scale).coerceAtLeast(0f))
            targetYpx = windowState.yPx.coerceIn(0f, (areaHeightPx - targetHdp * scale).coerceAtLeast(0f))
        }
    }

    // Local gesture-owned geometry for smooth 60-120fps tracking without frame drops
    var liveX by remember(windowState.windowId) { mutableFloatStateOf(targetXpx) }
    var liveY by remember(windowState.windowId) { mutableFloatStateOf(targetYpx) }
    var liveWdp by remember(windowState.windowId) { mutableFloatStateOf(targetWdp) }
    var liveHdp by remember(windowState.windowId) { mutableFloatStateOf(targetHdp) }
    var isGesturing by remember(windowState.windowId) { mutableStateOf(false) }

    LaunchedEffect(targetXpx, targetYpx, targetWdp, targetHdp, isGesturing) {
        if (!isGesturing) {
            liveX = targetXpx
            liveY = targetYpx
            liveWdp = targetWdp
            liveHdp = targetHdp
        }
    }

    val latestAreaWpx by rememberUpdatedState(areaWidthPx)
    val latestAreaHpx by rememberUpdatedState(areaHeightPx)
    val latestAreaWdp by rememberUpdatedState(areaWidthDp)
    val latestAreaHdp by rememberUpdatedState(areaHeightDp)
    val latestAutoSnap by rememberUpdatedState(autoSnapEnabled)
    val latestScale by rememberUpdatedState(scale)
    val latestOnSetBounds by rememberUpdatedState(onSetBounds)
    val latestOnSnap by rememberUpdatedState(onSnap)
    val latestOnFocus by rememberUpdatedState(onFocus)
    val latestOnToggleMax by rememberUpdatedState(onToggleMaximize)
    val latestSnapped by rememberUpdatedState(windowState.snapZone != WindowSnapZone.NONE)

    fun commitLiveBounds() {
        latestOnSetBounds(
            liveX.coerceIn(0f, (latestAreaWpx - liveWdp * latestScale).coerceAtLeast(0f)),
            liveY.coerceIn(0f, (latestAreaHpx - liveHdp * latestScale).coerceAtLeast(0f)),
            liveWdp.roundToInt().coerceIn(minW, maxW),
            liveHdp.roundToInt().coerceIn(minH, maxH)
        )
    }

    fun applyLiveResize(leftDeltaPx: Float, topDeltaPx: Float, rightDeltaPx: Float, bottomDeltaPx: Float) {
        val sc = latestScale
        var x = liveX
        var y = liveY
        var wDp = liveWdp
        var hDp = liveHdp

        if (rightDeltaPx != 0f) {
            wDp = (wDp + rightDeltaPx / sc).coerceIn(minW.toFloat(), (latestAreaWdp - x / sc).coerceAtLeast(minW.toFloat()))
        }
        if (leftDeltaPx != 0f) {
            val proposedW = (wDp - leftDeltaPx / sc).coerceIn(minW.toFloat(), latestAreaWdp.toFloat())
            val actualDeltaPx = (wDp - proposedW) * sc
            val nextX = (x + actualDeltaPx).coerceAtLeast(0f)
            x = nextX
            wDp = proposedW.coerceAtMost((latestAreaWdp - x / sc).coerceAtLeast(minW.toFloat()))
        }
        if (bottomDeltaPx != 0f) {
            hDp = (hDp + bottomDeltaPx / sc).coerceIn(minH.toFloat(), (latestAreaHdp - y / sc).coerceAtLeast(minH.toFloat()))
        }
        if (topDeltaPx != 0f) {
            val proposedH = (hDp - topDeltaPx / sc).coerceIn(minH.toFloat(), latestAreaHdp.toFloat())
            val actualDeltaPx = (hDp - proposedH) * sc
            val nextY = (y + actualDeltaPx).coerceAtLeast(0f)
            y = nextY
            hDp = proposedH.coerceAtMost((latestAreaHdp - y / sc).coerceAtLeast(minH.toFloat()))
        }
        liveX = x.coerceIn(0f, (latestAreaWpx - wDp * sc).coerceAtLeast(0f))
        liveY = y.coerceIn(0f, (latestAreaHpx - hDp * sc).coerceAtLeast(0f))
        liveWdp = wDp.coerceIn(minW.toFloat(), maxW.toFloat())
        liveHdp = hDp.coerceIn(minH.toFloat(), maxH.toFloat())
    }

    val themeTokens = LocalUltronThemeTokens.current
    val resolvedAccent = if (accentColor == JarvisCyan) themeTokens.primary else accentColor
    val effectiveZ = if (windowState.alwaysOnTop) windowState.zOrder + 500f else windowState.zOrder
    val alphaBg = (windowState.opacity * themeTokens.windowOpacity).coerceIn(0.45f, 1f)
    val motion = LocalUltronMotionConfig.current
    var mounted by remember(windowState.windowId) { mutableStateOf(!motion.allowMicroScale) }
    LaunchedEffect(windowState.windowId) { mounted = true }
    val enterScale by animateFloatAsState(
        targetValue = if (mounted) 1f else 0.98f,
        animationSpec = motion.enterTween(UltronDesignTokens.DurationWindow),
        label = "win_enter_scale"
    )
    val enterAlpha by animateFloatAsState(
        targetValue = if (mounted) 1f else 0f,
        animationSpec = motion.smoothTween(UltronDesignTokens.DurationWindow),
        label = "win_enter_alpha"
    )

    val handlePadDp = if (windowState.snapZone == WindowSnapZone.MAX) 0.dp else 12.dp
    val handlePadPx = with(density) { handlePadDp.toPx() }

    Box(
        modifier = Modifier
            .zIndex(effectiveZ)
            .offset { IntOffset((liveX - handlePadPx).roundToInt(), (liveY - handlePadPx).roundToInt()) }
            .width(liveWdp.dp + handlePadDp * 2)
            .height(liveHdp.dp + handlePadDp * 2)
            .graphicsLayer {
                scaleX = enterScale
                scaleY = enterScale
                alpha = enterAlpha
            }
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(handlePadDp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onFocus
                )
                .testTag("floating_win_${windowState.type.name}"),
            shape = RoundedCornerShape(themeTokens.cornerRadius.coerceIn(14.dp, 18.dp)),
        color = themeTokens.surface.copy(alpha = alphaBg),
        border = BorderStroke(
            width = 1.dp,
            color = if (windowState.isFocused || windowState.alwaysOnTop) {
                resolvedAccent.copy(alpha = 0.55f)
            } else {
                themeTokens.borderSubtleHairline
            }
        ),
        shadowElevation = if (windowState.isFocused) 6.dp else 3.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Draggable & Double-Tap-to-Maximize Titlebar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .background(themeTokens.surfaceElevated.copy(alpha = 0.94f))
                        .pointerInput(windowState.windowId) {
                            detectTapGestures(
                                onTap = { latestOnFocus() },
                                onDoubleTap = { latestOnToggleMax() }
                            )
                        }
                        .pointerInput(windowState.windowId) {
                            detectDragGestures(
                                onDragStart = {
                                    isGesturing = true
                                    latestOnFocus()
                                    if (latestSnapped) latestOnSnap(WindowSnapZone.NONE.name)
                                },
                                onDragEnd = {
                                    isGesturing = false
                                    if (latestAutoSnap) {
                                        val edge = 18f
                                        val nearLeft = liveX <= edge
                                        val nearRight = liveX + liveWdp * latestScale >= latestAreaWpx - edge
                                        val nearTop = liveY <= edge
                                        val nearBottom = liveY + liveHdp * latestScale >= latestAreaHpx - edge
                                        when {
                                            nearTop && nearLeft -> latestOnSnap(WindowSnapZone.TOP_LEFT.name)
                                            nearTop && nearRight -> latestOnSnap(WindowSnapZone.TOP_RIGHT.name)
                                            nearBottom && nearLeft -> latestOnSnap(WindowSnapZone.BOTTOM_LEFT.name)
                                            nearBottom && nearRight -> latestOnSnap(WindowSnapZone.BOTTOM_RIGHT.name)
                                            nearLeft -> latestOnSnap(WindowSnapZone.LEFT.name)
                                            nearRight -> latestOnSnap(WindowSnapZone.RIGHT.name)
                                            nearTop -> latestOnSnap(WindowSnapZone.MAX.name)
                                            else -> commitLiveBounds()
                                        }
                                    } else {
                                        // Free positioning: keep window EXACTLY where user dropped it!
                                        commitLiveBounds()
                                    }
                                },
                                onDragCancel = {
                                    isGesturing = false
                                    commitLiveBounds()
                                },
                                onDrag = { change, drag ->
                                    change.consume()
                                    val wPx = liveWdp * latestScale
                                    val hPx = liveHdp * latestScale
                                    liveX = (liveX + drag.x).coerceIn(0f, (latestAreaWpx - wPx).coerceAtLeast(0f))
                                    liveY = (liveY + drag.y).coerceIn(0f, (latestAreaHpx - hPx).coerceAtLeast(0f))
                                }
                            )
                        }
                        .padding(start = 8.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        UltronBrandEmblem(
                            size = 18.dp,
                            primaryColor = accentColor,
                            state = if (windowState.isFocused) UltronLogoState.EXECUTING else UltronLogoState.IDLE
                        )
                        Icon(
                            Icons.Default.DragHandle,
                            contentDescription = "Drag window",
                            tint = accentColor.copy(alpha = 0.72f),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = windowState.title.uppercase(),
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
                        Box {
                            IconButton(
                                onClick = {
                                    // Direct snap cycle if compact test / single tap; long choices via menu button
                                    val nextSnap = when (windowState.snapZone) {
                                        WindowSnapZone.LEFT -> WindowSnapZone.RIGHT.name
                                        WindowSnapZone.RIGHT -> WindowSnapZone.NONE.name
                                        else -> WindowSnapZone.LEFT.name
                                    }
                                    onSnap(nextSnap)
                                },
                                modifier = Modifier.testTag("win_snap_${windowState.type.name}")
                            ) {
                                Icon(
                                    Icons.Default.VerticalSplit,
                                    contentDescription = "Snap window layout",
                                    tint = if (windowState.snapZone != WindowSnapZone.NONE) JarvisCyan else JarvisIce,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = showSnapMenu,
                                onDismissRequest = { showSnapMenu = false },
                                containerColor = JarvisObsidian
                            ) {
                                listOf(
                                    WindowSnapZone.LEFT to "Left Half",
                                    WindowSnapZone.RIGHT to "Right Half",
                                    WindowSnapZone.TOP to "Top Half",
                                    WindowSnapZone.BOTTOM to "Bottom Half",
                                    WindowSnapZone.TOP_LEFT to "Top-Left Quadrant",
                                    WindowSnapZone.TOP_RIGHT to "Top-Right Quadrant",
                                    WindowSnapZone.BOTTOM_LEFT to "Bottom-Left Quadrant",
                                    WindowSnapZone.BOTTOM_RIGHT to "Bottom-Right Quadrant",
                                    WindowSnapZone.MAX to "Fullscreen",
                                    WindowSnapZone.NONE to "Free Float"
                                ).forEach { (zone, label) ->
                                    DropdownMenuItem(
                                        text = { Text(label, color = JarvisArcWhite) },
                                        onClick = {
                                            showSnapMenu = false
                                            onSnap(zone.name)
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Center Window", color = JarvisCyan) },
                                    onClick = {
                                        showSnapMenu = false
                                        onCenter()
                                    }
                                )
                            }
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
                                if (windowState.isMaximized || windowState.snapZone == WindowSnapZone.MAX) Icons.Default.CloseFullscreen else Icons.Default.OpenInFull,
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

                // Adjustable Transparency + Quick Snap Strip
                AnimatedVisibility(visible = showOpacityBar) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(JarvisObsidian.copy(alpha = 0.92f))
                            .padding(horizontal = 10.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("ALPHA", style = MaterialTheme.typography.labelSmall, color = JarvisTextMuted)
                        Slider(
                            value = windowState.opacity,
                            onValueChange = onOpacityChange,
                            valueRange = 0.45f..1f,
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(thumbColor = accentColor, activeTrackColor = accentColor)
                        )
                        Text("${(windowState.opacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = accentColor.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .height(48.dp)
                                .clickable { showSnapMenu = true }
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                                Text("ZONES", style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(JarvisObsidian.copy(alpha = 0.88f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("SIZE", style = MaterialTheme.typography.labelSmall, color = JarvisTextMuted)
                        listOf(
                            Triple("S", (areaWidthDp * 0.62f).roundToInt(), (areaHeightDp * 0.44f).roundToInt()),
                            Triple("M", (areaWidthDp * 0.80f).roundToInt(), (areaHeightDp * 0.58f).roundToInt()),
                            Triple("L", (areaWidthDp * 0.92f).roundToInt(), (areaHeightDp * 0.72f).roundToInt())
                        ).forEach { (label, pw, ph) ->
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = accentColor.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .height(48.dp)
                                    .clickable {
                                        if (windowState.snapZone != WindowSnapZone.NONE) onSnap(WindowSnapZone.NONE.name)
                                        onResize(pw.coerceIn(minW, maxW), ph.coerceIn(minH, maxH))
                                    }
                                    .testTag("win_preset_${label.lowercase()}_${windowState.type.name}")
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                    Text(label, style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                                }
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            "In-app HUD • external apps open via freeform/intent",
                            style = MaterialTheme.typography.labelSmall,
                            color = JarvisTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(accentColor.copy(alpha = 0.35f))
                )

                // Main Window Body
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    content = content
                )
            }
            }
        }

        // ALL 8 RESIZE HIT ZONES (4 edges x 20dp + 4 corners x 26dp); dragging while MAX restores window first
        if (true) {
            val edgeThick = 20.dp
            val cornerSize = 26.dp

            // Left Edge
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(edgeThick)
                    .fillMaxHeight()
                    .padding(vertical = cornerSize)
                    .semantics { contentDescription = "Resize left edge" }
                    .pointerInput(windowState.windowId) {
                        detectDragGestures(
                            onDragStart = { isGesturing = true; latestOnFocus(); if (latestSnapped) latestOnSnap("NONE") },
                            onDragEnd = { isGesturing = false; commitLiveBounds() },
                            onDragCancel = { isGesturing = false; commitLiveBounds() },
                            onDrag = { c, d -> c.consume(); applyLiveResize(d.x, 0f, 0f, 0f) }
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
                    .semantics { contentDescription = "Resize right edge" }
                    .pointerInput(windowState.windowId) {
                        detectDragGestures(
                            onDragStart = { isGesturing = true; latestOnFocus(); if (latestSnapped) latestOnSnap("NONE") },
                            onDragEnd = { isGesturing = false; commitLiveBounds() },
                            onDragCancel = { isGesturing = false; commitLiveBounds() },
                            onDrag = { c, d -> c.consume(); applyLiveResize(0f, 0f, d.x, 0f) }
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
                    .semantics { contentDescription = "Resize bottom edge" }
                    .pointerInput(windowState.windowId) {
                        detectDragGestures(
                            onDragStart = { isGesturing = true; latestOnFocus(); if (latestSnapped) latestOnSnap("NONE") },
                            onDragEnd = { isGesturing = false; commitLiveBounds() },
                            onDragCancel = { isGesturing = false; commitLiveBounds() },
                            onDrag = { c, d -> c.consume(); applyLiveResize(0f, 0f, 0f, d.y) }
                        )
                    }
                    .testTag("win_resize_bottom_${windowState.type.name}")
            )
            // Top Edge (positioned in outer padding strip so titlebar remains fully draggable)
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(edgeThick)
                    .padding(horizontal = cornerSize)
                    .semantics { contentDescription = "Resize top edge" }
                    .pointerInput(windowState.windowId) {
                        detectDragGestures(
                            onDragStart = { isGesturing = true; latestOnFocus(); if (latestSnapped) latestOnSnap("NONE") },
                            onDragEnd = { isGesturing = false; commitLiveBounds() },
                            onDragCancel = { isGesturing = false; commitLiveBounds() },
                            onDrag = { c, d -> c.consume(); applyLiveResize(0f, d.y, 0f, 0f) }
                        )
                    }
                    .testTag("win_resize_top_${windowState.type.name}")
            )

            // Top-Left Corner
            ResizeCornerGrip(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .size(cornerSize)
                    .semantics { contentDescription = "Resize top-left corner" }
                    .pointerInput(windowState.windowId) {
                        detectDragGestures(
                            onDragStart = { isGesturing = true; latestOnFocus(); if (latestSnapped) latestOnSnap("NONE") },
                            onDragEnd = { isGesturing = false; commitLiveBounds() },
                            onDragCancel = { isGesturing = false; commitLiveBounds() },
                            onDrag = { c, d -> c.consume(); applyLiveResize(d.x, d.y, 0f, 0f) }
                        )
                    }
                    .testTag("win_resize_tl_${windowState.type.name}"),
                accentColor = resolvedAccent,
                alignment = Alignment.TopStart
            )
            // Top-Right Corner
            ResizeCornerGrip(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(cornerSize)
                    .semantics { contentDescription = "Resize top-right corner" }
                    .pointerInput(windowState.windowId) {
                        detectDragGestures(
                            onDragStart = { isGesturing = true; latestOnFocus(); if (latestSnapped) latestOnSnap("NONE") },
                            onDragEnd = { isGesturing = false; commitLiveBounds() },
                            onDragCancel = { isGesturing = false; commitLiveBounds() },
                            onDrag = { c, d -> c.consume(); applyLiveResize(0f, d.y, d.x, 0f) }
                        )
                    }
                    .testTag("win_resize_tr_${windowState.type.name}"),
                accentColor = resolvedAccent,
                alignment = Alignment.TopEnd
            )
            // Bottom-Left Corner
            ResizeCornerGrip(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .size(cornerSize)
                    .semantics { contentDescription = "Resize bottom-left corner" }
                    .pointerInput(windowState.windowId) {
                        detectDragGestures(
                            onDragStart = { isGesturing = true; latestOnFocus(); if (latestSnapped) latestOnSnap("NONE") },
                            onDragEnd = { isGesturing = false; commitLiveBounds() },
                            onDragCancel = { isGesturing = false; commitLiveBounds() },
                            onDrag = { c, d -> c.consume(); applyLiveResize(d.x, 0f, 0f, d.y) }
                        )
                    }
                    .testTag("win_resize_bl_${windowState.type.name}"),
                accentColor = resolvedAccent,
                alignment = Alignment.BottomStart
            )
            // Bottom-Right Corner
            ResizeCornerGrip(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(cornerSize)
                    .semantics { contentDescription = "Resize bottom-right corner" }
                    .pointerInput(windowState.windowId) {
                        detectDragGestures(
                            onDragStart = { isGesturing = true; latestOnFocus(); if (latestSnapped) latestOnSnap("NONE") },
                            onDragEnd = { isGesturing = false; commitLiveBounds() },
                            onDragCancel = { isGesturing = false; commitLiveBounds() },
                            onDrag = { c, d -> c.consume(); applyLiveResize(0f, 0f, d.x, d.y) }
                        )
                    }
                    .testTag("win_resize_br_${windowState.type.name}"),
                accentColor = resolvedAccent,
                alignment = Alignment.BottomEnd
            )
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
            shape = RoundedCornerShape(3.dp),
            color = accentColor.copy(alpha = 0.25f),
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.72f)),
            modifier = Modifier.padding(1.dp)
        ) {
            Spacer(Modifier.size(7.dp))
        }
    }
}
