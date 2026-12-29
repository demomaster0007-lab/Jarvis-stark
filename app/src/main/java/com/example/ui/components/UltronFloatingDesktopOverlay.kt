package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.UltronFloatingWindowType
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisBorderBright
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisElectricBlue
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisGlassStrong
import com.example.ui.theme.JarvisIce
import com.example.ui.theme.UltronCrimson
import com.example.viewmodel.JarvisViewModel

@Composable
fun UltronFloatingDesktopOverlay(
    viewModel: JarvisViewModel,
    onRequestPip: () -> Unit,
    onOpenFilesRoute: () -> Unit
) {
    val windowsMap by viewModel.floatingWindows.collectAsStateWithLifecycle()
    val audioState by viewModel.audioPlaybackState.collectAsStateWithLifecycle()
    val openVisible = windowsMap.values
        .filter { it.isOpen && !it.isMinimized }
        .sortedBy { if (it.alwaysOnTop) it.zOrder + 500f else it.zOrder }
    val minimized = windowsMap.values.filter { it.isOpen && it.isMinimized }

    val topMost = openVisible.lastOrNull()
    BackHandler(enabled = topMost != null) {
        topMost?.let { viewModel.minimizeFloatingWindow(it.type) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        if (openVisible.isNotEmpty()) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = if (minimized.isNotEmpty() || audioState.currentTrack != null) 54.dp else 4.dp)
            ) {
                val density = LocalDensity.current
                val areaWidthPx = with(density) { maxWidth.toPx() }
                val areaHeightPx = with(density) { maxHeight.toPx() }
                val areaWidthDp = maxWidth.value.toInt().coerceAtLeast(260)
                val areaHeightDp = maxHeight.value.toInt().coerceAtLeast(190)

                openVisible.forEach { win ->
                    val accent = accentForWindowType(win.type)
                    UltronDesktopWindowFrame(
                        windowState = win,
                        areaWidthPx = areaWidthPx,
                        areaHeightPx = areaHeightPx,
                        areaWidthDp = areaWidthDp,
                        areaHeightDp = areaHeightDp,
                        accentColor = accent,
                        onFocus = { viewModel.focusFloatingWindow(win.type) },
                        onMove = { nx, ny -> viewModel.moveFloatingWindow(win.type, nx, ny) },
                        onResize = { nw, nh -> viewModel.resizeFloatingWindow(win.type, nw, nh) },
                        onSetBounds = { nx, ny, nw, nh ->
                            viewModel.updateFloatingWindowBounds(win.type, nx, ny, nw, nh)
                        },
                        onSnap = { mode -> viewModel.snapFloatingWindow(win.type, mode) },
                        onToggleAlwaysOnTop = { viewModel.toggleFloatingWindowPin(win.type) },
                        onOpacityChange = { alpha -> viewModel.setFloatingWindowOpacity(win.type, alpha) },
                        onMinimize = { viewModel.minimizeFloatingWindow(win.type) },
                        onToggleMaximize = { viewModel.toggleMaximizeFloatingWindow(win.type) },
                        onClose = {
                            if (win.type == UltronFloatingWindowType.VIDEO_PLAYER) {
                                viewModel.mediaManager.stopVideo()
                            } else if (win.type == UltronFloatingWindowType.MEDIA_PLAYER) {
                                viewModel.mediaManager.stopAudio()
                            }
                            viewModel.closeFloatingWindow(win.type)
                        }
                    ) {
                        when (win.type) {
                            UltronFloatingWindowType.AI_MUSIC_STUDIO -> AiMusicStudioWindowBody(viewModel)
                            UltronFloatingWindowType.MEDIA_PLAYER -> MediaPlayerWindowBody(viewModel)
                            UltronFloatingWindowType.VIDEO_PLAYER -> VideoTheaterWindowBody(viewModel, onRequestPip)
                            UltronFloatingWindowType.UNIVERSAL_SEARCH -> UniversalSearchWindowBody(viewModel, onOpenFilesRoute)
                            UltronFloatingWindowType.WEB_BROWSER -> WebBrowserWindowBody(viewModel)
                            UltronFloatingWindowType.CALCULATOR -> CalculatorWindowBody()
                            UltronFloatingWindowType.TEXT_EDITOR -> TextEditorWindowBody(viewModel)
                            UltronFloatingWindowType.CLIPBOARD_MANAGER -> ClipboardManagerWindowBody(viewModel)
                            UltronFloatingWindowType.SYSTEM_INFO -> SystemInfoWindowBody(viewModel)
                            UltronFloatingWindowType.IMAGE_VIEWER -> ImageViewerWindowBody()
                        }
                    }
                }
            }
        }

        // Minimized / Active Background Media Pill Taskbar
        val showBackgroundAudioPill = audioState.currentTrack != null &&
            windowsMap[UltronFloatingWindowType.MEDIA_PLAYER]?.let { !it.isOpen || it.isMinimized } != false

        if (minimized.isNotEmpty() || showBackgroundAudioPill) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .testTag("floating_taskbar_pills"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showBackgroundAudioPill && audioState.currentTrack != null) {
                    val track = audioState.currentTrack!!
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = JarvisGlassStrong.copy(alpha = 0.96f),
                        border = BorderStroke(1.dp, JarvisEmerald.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .height(48.dp)
                            .clickable { viewModel.openFloatingWindow(UltronFloatingWindowType.MEDIA_PLAYER) }
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.MusicNote, contentDescription = null, tint = JarvisEmerald, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                track.title.take(18),
                                style = MaterialTheme.typography.labelSmall,
                                color = JarvisArcWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconButton(onClick = { viewModel.mediaManager.toggleAudioPlayPause() }) {
                                Icon(
                                    if (audioState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = "Play pause background audio",
                                    tint = JarvisEmerald,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                minimized.forEach { win ->
                    val accent = accentForWindowType(win.type)
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = JarvisGlassStrong.copy(alpha = 0.95f),
                        border = BorderStroke(1.dp, JarvisBorderBright),
                        modifier = Modifier
                            .height(48.dp)
                            .clickable { viewModel.openFloatingWindow(win.type) }
                            .testTag("taskbar_pill_${win.type.name}")
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(iconForWindowType(win.type), contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                win.type.title,
                                style = MaterialTheme.typography.labelSmall,
                                color = JarvisArcWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconButton(onClick = {
                                if (win.type == UltronFloatingWindowType.VIDEO_PLAYER) viewModel.mediaManager.stopVideo()
                                else if (win.type == UltronFloatingWindowType.MEDIA_PLAYER) viewModel.mediaManager.stopAudio()
                                viewModel.closeFloatingWindow(win.type)
                            }) {
                                Icon(Icons.Default.Close, contentDescription = "Close minimized window", tint = UltronCrimson, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun accentForWindowType(type: UltronFloatingWindowType): Color = when (type) {
    UltronFloatingWindowType.AI_MUSIC_STUDIO -> JarvisEmerald
    UltronFloatingWindowType.MEDIA_PLAYER -> JarvisCyan
    UltronFloatingWindowType.VIDEO_PLAYER -> UltronCrimson
    UltronFloatingWindowType.UNIVERSAL_SEARCH -> JarvisAmber
    UltronFloatingWindowType.WEB_BROWSER -> JarvisElectricBlue
    UltronFloatingWindowType.CALCULATOR -> JarvisIce
    UltronFloatingWindowType.TEXT_EDITOR -> JarvisEmerald
    UltronFloatingWindowType.CLIPBOARD_MANAGER -> JarvisAmber
    UltronFloatingWindowType.SYSTEM_INFO -> JarvisCyan
    UltronFloatingWindowType.IMAGE_VIEWER -> JarvisElectricBlue
}

private fun iconForWindowType(type: UltronFloatingWindowType) = when (type) {
    UltronFloatingWindowType.AI_MUSIC_STUDIO -> Icons.Default.LibraryMusic
    UltronFloatingWindowType.MEDIA_PLAYER -> Icons.Default.MusicNote
    UltronFloatingWindowType.VIDEO_PLAYER -> Icons.Default.SmartDisplay
    UltronFloatingWindowType.UNIVERSAL_SEARCH -> Icons.Default.Search
    UltronFloatingWindowType.WEB_BROWSER -> Icons.Default.Public
    UltronFloatingWindowType.CALCULATOR -> Icons.Default.Calculate
    UltronFloatingWindowType.TEXT_EDITOR -> Icons.Default.Description
    UltronFloatingWindowType.CLIPBOARD_MANAGER -> Icons.Default.ContentPaste
    UltronFloatingWindowType.SYSTEM_INFO -> Icons.Default.Memory
    UltronFloatingWindowType.IMAGE_VIEWER -> Icons.Default.Image
}
