package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.ui.theme.JarvisBorderSubtle
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisElectricBlue
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisGlassStrong
import com.example.ui.theme.JarvisIce
import com.example.ui.theme.JarvisObsidian
import com.example.ui.theme.JarvisTitanium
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
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var showSwitcher by remember { mutableStateOf(false) }

    val openAll = windowsMap.values.filter { it.isOpen }
    val openVisible = openAll
        .filter { !it.isMinimized }
        .sortedBy { if (it.alwaysOnTop) it.zOrder + 500f else it.zOrder }
    val minimized = openAll.filter { it.isMinimized }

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
                        autoSnapEnabled = settings.autoSnapEnabled,
                        onFocus = { viewModel.focusFloatingWindow(win.type) },
                        onMove = { nx, ny -> viewModel.moveFloatingWindow(win.type, nx, ny) },
                        onResize = { nw, nh -> viewModel.resizeFloatingWindow(win.type, nw, nh) },
                        onSetBounds = { nx, ny, nw, nh ->
                            viewModel.updateFloatingWindowBounds(win.type, nx, ny, nw, nh)
                        },
                        onSnap = { mode -> viewModel.snapFloatingWindow(win.type, mode) },
                        onCenter = { viewModel.centerFloatingWindow(win.type, areaWidthPx, areaHeightPx, density.density) },
                        onToggleAlwaysOnTop = { viewModel.toggleFloatingWindowPin(win.type) },
                        onOpacityChange = { alpha -> viewModel.setFloatingWindowOpacity(win.type, alpha) },
                        onMinimize = { viewModel.minimizeFloatingWindow(win.type) },
                        onToggleMaximize = { viewModel.toggleMaximizeFloatingWindow(win.type) },
                        onClose = { viewModel.closeFloatingWindow(win.type) }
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
                            UltronFloatingWindowType.FILE_EXPLORER -> DualPaneExplorerWindowBody(viewModel)
                            UltronFloatingWindowType.DESKTOP_CONTROL_CENTER -> DesktopControlCenterWindowBody(viewModel)
                            UltronFloatingWindowType.NOTIFICATIONS_CENTER -> NotificationsCenterWindowBody(viewModel)
                            UltronFloatingWindowType.SHORTCUTS_GUIDE -> ShortcutsGuideWindowBody(viewModel)
                            UltronFloatingWindowType.EXTERNAL_DISPLAY -> ExternalDisplayWindowBody(viewModel)
                        }
                    }
                }
            }
        }

        // Persistent Mini-Player (with Play/Pause + STOP!) + Minimized Taskbar + Window Switcher + Global Search Pill
        val showBackgroundAudioPill = audioState.currentTrack != null &&
            (windowsMap[UltronFloatingWindowType.MEDIA_PLAYER]?.let { !it.isOpen || it.isMinimized } != false)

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
                // Always-reachable Global Search trigger even while windows are minimized
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = JarvisGlassStrong.copy(alpha = 0.96f),
                    border = BorderStroke(1.dp, JarvisAmber.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .height(48.dp)
                        .clickable { viewModel.openFloatingWindow(UltronFloatingWindowType.UNIVERSAL_SEARCH) }
                        .testTag("taskbar_global_search_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Search, contentDescription = "Global search", tint = JarvisAmber, modifier = Modifier.size(16.dp))
                        Text("Search", style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                    }
                }

                // Alt+Tab Window Switcher pill when 2+ windows exist
                if (openAll.size >= 2) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = JarvisGlassStrong.copy(alpha = 0.96f),
                        border = BorderStroke(1.dp, JarvisCyan.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .height(48.dp)
                            .clickable { showSwitcher = true }
                            .testTag("taskbar_window_switcher_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Layers, contentDescription = "Switch windows", tint = JarvisCyan, modifier = Modifier.size(16.dp))
                            Text("${openAll.size} Open", style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                        }
                    }
                }

                // Persistent Mini-Player with BOTH Play/Pause AND Stop!
                if (showBackgroundAudioPill && audioState.currentTrack != null) {
                    val track = audioState.currentTrack!!
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = JarvisGlassStrong.copy(alpha = 0.96f),
                        border = BorderStroke(1.dp, JarvisEmerald.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .height(48.dp)
                            .clickable { viewModel.openFloatingWindow(UltronFloatingWindowType.MEDIA_PLAYER) }
                            .testTag("mini_player_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.MusicNote, contentDescription = null, tint = JarvisEmerald, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                track.title.take(16),
                                style = MaterialTheme.typography.labelSmall,
                                color = JarvisArcWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconButton(
                                onClick = { viewModel.mediaManager.toggleAudioPlayPause() },
                                modifier = Modifier.testTag("mini_player_play_pause")
                            ) {
                                Icon(
                                    if (audioState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = "Play pause background audio",
                                    tint = JarvisEmerald,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { viewModel.mediaManager.closeAndReleaseAudio() },
                                modifier = Modifier.testTag("mini_player_stop")
                            ) {
                                Icon(
                                    Icons.Default.Stop,
                                    contentDescription = "Stop and dismiss audio",
                                    tint = UltronCrimson,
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
                                win.title,
                                style = MaterialTheme.typography.labelSmall,
                                color = JarvisArcWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconButton(
                                onClick = { viewModel.closeFloatingWindow(win.type) },
                                modifier = Modifier.testTag("taskbar_close_${win.type.name}")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Close minimized window", tint = UltronCrimson, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSwitcher) {
        AlertDialog(
            onDismissRequest = { showSwitcher = false },
            containerColor = JarvisObsidian,
            title = { Text("ACTIVE WINDOWS (${openAll.size})", color = JarvisArcWhite, style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    openAll.forEach { win ->
                        val accent = accentForWindowType(win.type)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = JarvisTitanium.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, if (!win.isMinimized) accent else JarvisBorderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clickable {
                                    viewModel.focusFloatingWindow(win.type)
                                    showSwitcher = false
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(iconForWindowType(win.type), contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(win.title, color = JarvisArcWhite, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                    Text(win.lifecycleState.name, color = accent, style = MaterialTheme.typography.labelSmall)
                                }
                                IconButton(onClick = { viewModel.closeFloatingWindow(win.type) }) {
                                    Icon(Icons.Default.Close, contentDescription = "Close ${win.title}", tint = UltronCrimson, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.closeAllFloatingWindows()
                    showSwitcher = false
                }) { Text("CLOSE ALL", color = UltronCrimson) }
            },
            dismissButton = {
                TextButton(onClick = { showSwitcher = false }) { Text("DONE", color = JarvisCyan) }
            }
        )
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
    UltronFloatingWindowType.FILE_EXPLORER -> JarvisCyan
    UltronFloatingWindowType.DESKTOP_CONTROL_CENTER -> JarvisAmber
    UltronFloatingWindowType.NOTIFICATIONS_CENTER -> UltronCrimson
    UltronFloatingWindowType.SHORTCUTS_GUIDE -> JarvisEmerald
    UltronFloatingWindowType.EXTERNAL_DISPLAY -> JarvisElectricBlue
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
    UltronFloatingWindowType.FILE_EXPLORER -> Icons.Default.FolderOpen
    UltronFloatingWindowType.DESKTOP_CONTROL_CENTER -> Icons.Default.Tune
    UltronFloatingWindowType.NOTIFICATIONS_CENTER -> Icons.Default.Notifications
    UltronFloatingWindowType.SHORTCUTS_GUIDE -> Icons.Default.Keyboard
    UltronFloatingWindowType.EXTERNAL_DISPLAY -> Icons.Default.Cast
}
