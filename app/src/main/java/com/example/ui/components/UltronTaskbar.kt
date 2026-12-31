package com.example.ui.components

import android.content.Context
import android.media.AudioManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.DisplaySettings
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
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.NoteEntity
import com.example.data.local.VirtualDesktopEntity
import com.example.engine.AudioPlaybackUiState
import com.example.engine.DeviceTelemetry
import com.example.engine.UltronFloatingWindowState
import com.example.engine.UltronFloatingWindowType
import com.example.ui.theme.DesktopIconPackStyle
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.LocalUltronThemeTokens
import com.example.ui.theme.UltronCrimson
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class TaskbarPosition(val label: String) {
    BOTTOM("Bottom"),
    TOP("Top"),
    LEFT("Left"),
    RIGHT("Right");

    companion object {
        fun fromId(raw: String): TaskbarPosition =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BOTTOM
    }
}

enum class TaskbarSizeMode(val label: String, val thicknessDp: Int) {
    COMPACT("Compact", 48),
    STANDARD("Standard", 54),
    LARGE("Large", 62);

    companion object {
        fun fromId(raw: String): TaskbarSizeMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: STANDARD
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun UltronTaskbar(
    position: TaskbarPosition,
    sizeMode: TaskbarSizeMode,
    lightMode: Boolean,
    autoHide: Boolean,
    startMenuOpen: Boolean,
    iconPack: DesktopIconPackStyle,
    pinnedWindowTypes: List<UltronFloatingWindowType>,
    openWindows: Map<UltronFloatingWindowType, UltronFloatingWindowState>,
    virtualDesktops: List<VirtualDesktopEntity>,
    activeDesktopId: Long,
    telemetry: DeviceTelemetry,
    audioState: AudioPlaybackUiState,
    unreadNotifCount: Int,
    pendingNotes: List<NoteEntity>,
    onToggleStartMenu: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenDesktopOverview: () -> Unit,
    onSwitchDesktop: (Long) -> Unit,
    onClickWindowItem: (UltronFloatingWindowType) -> Unit,
    onMinimizeWindow: (UltronFloatingWindowType) -> Unit,
    onCloseWindow: (UltronFloatingWindowType) -> Unit,
    onTogglePinTaskbar: (UltronFloatingWindowType) -> Unit,
    onMoveWindowToDesktop: (UltronFloatingWindowType, Long) -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenControlCenter: () -> Unit,
    onToggleAudioPlayPause: () -> Unit,
    onChangePosition: (TaskbarPosition) -> Unit,
    onChangeSizeMode: (TaskbarSizeMode) -> Unit,
    onToggleAutoHide: () -> Unit,
    onToggleLightMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tokens = LocalUltronThemeTokens.current
    var revealedWhenAutoHidden by remember { mutableStateOf(false) }
    var showVolumePopup by remember { mutableStateOf(false) }
    var showCalendarPopup by remember { mutableStateOf(false) }
    var showTaskbarConfigMenu by remember { mutableStateOf(false) }
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    val isVertical = position == TaskbarPosition.LEFT || position == TaskbarPosition.RIGHT
    val barBg = if (lightMode) {
        Color(0xFFF3F7FC).copy(alpha = tokens.taskbarOpacity.coerceIn(0.75f, 0.98f))
    } else {
        tokens.surface.copy(alpha = tokens.taskbarOpacity.coerceIn(0.72f, 0.98f))
    }
    val barTextPrimary = if (lightMode) Color(0xFF141B24) else tokens.textPrimary
    val barTextMuted = if (lightMode) Color(0xFF566373) else tokens.textMuted
    val barAccent = tokens.primary

    val activeDesktop = virtualDesktops.firstOrNull { it.id == activeDesktopId }
    val activeDesktopIdx = (virtualDesktops.indexOfFirst { it.id == activeDesktopId }.takeIf { it >= 0 } ?: 0) + 1

    // Merged ordered icons: pinned apps + any currently open unpinned windows
    val taskbarEntries = remember(pinnedWindowTypes, openWindows) {
        val ordered = linkedSetOf<UltronFloatingWindowType>()
        ordered.addAll(pinnedWindowTypes)
        openWindows.values.filter { it.isOpen }.sortedBy { it.zOrder }.forEach { ordered.add(it.type) }
        ordered.toList()
    }

    if (autoHide && !revealedWhenAutoHidden && !startMenuOpen) {
        Surface(
            modifier = modifier
                .height(48.dp)
                .clickable { revealedWhenAutoHidden = true }
                .testTag("taskbar_autohide_handle"),
            shape = RoundedCornerShape(14.dp),
            color = barBg,
            border = BorderStroke(1.dp, barAccent.copy(alpha = 0.6f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UltronBrandEmblem(size = 18.dp, primaryColor = barAccent, state = UltronLogoState.IDLE)
                Text("SHOW TASKBAR", style = MaterialTheme.typography.labelSmall, color = barTextPrimary)
            }
        }
        return
    }

    val barModifier = if (isVertical) {
        modifier
            .width(sizeMode.thicknessDp.dp.coerceAtLeast(52.dp))
            .fillMaxHeight()
    } else {
        modifier
            .fillMaxWidth()
            .height(sizeMode.thicknessDp.dp.coerceAtLeast(48.dp))
    }

    Surface(
        modifier = barModifier
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                            showTaskbarConfigMenu = true
                        }
                    }
                }
            }
            .testTag("ultron_taskbar"),
        color = barBg,
        border = BorderStroke(tokens.borderThickness.coerceAtMost(1.2.dp), tokens.border),
        shadowElevation = 10.dp
    ) {
        Box {
            if (!isVertical) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Left Cluster: Start + Search + Virtual Desktops
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        StartButtonTile(
                            isOpen = startMenuOpen,
                            accent = barAccent,
                            textPrimary = barTextPrimary,
                            compact = sizeMode == TaskbarSizeMode.COMPACT,
                            onClick = onToggleStartMenu
                        )
                        Surface(
                            modifier = Modifier
                                .height(48.dp)
                                .clickable(onClick = onOpenSearch)
                                .testTag("desktop_search_btn"),
                            shape = RoundedCornerShape(10.dp),
                            color = barAccent.copy(alpha = 0.10f),
                            border = BorderStroke(1.dp, tokens.border.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.Search, contentDescription = "Search apps and files", tint = barAccent, modifier = Modifier.size(16.dp))
                                if (sizeMode != TaskbarSizeMode.COMPACT) {
                                    Text("Search", style = MaterialTheme.typography.labelSmall, color = barTextPrimary)
                                }
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .height(48.dp)
                                .clickable(onClick = onOpenDesktopOverview)
                                .testTag("desktop_taskbar_vd_btn"),
                            shape = RoundedCornerShape(10.dp),
                            color = barAccent.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, tokens.border.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.Layers, contentDescription = "Virtual desktops", tint = barAccent, modifier = Modifier.size(15.dp))
                                Text(
                                    "D$activeDesktopIdx",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = barTextPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Center Cluster: Pinned & Running Windows Strip
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp)
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
                    ) {
                        taskbarEntries.forEach { winType ->
                            val state = openWindows[winType]
                            val isPinned = winType in pinnedWindowTypes
                            TaskbarWindowItem(
                                winType = winType,
                                state = state,
                                isPinned = isPinned,
                                iconPack = iconPack,
                                accent = barAccent,
                                textPrimary = barTextPrimary,
                                textMuted = barTextMuted,
                                compact = sizeMode == TaskbarSizeMode.COMPACT,
                                virtualDesktops = virtualDesktops,
                                onClick = { onClickWindowItem(winType) },
                                onMinimize = { onMinimizeWindow(winType) },
                                onClose = { onCloseWindow(winType) },
                                onTogglePin = { onTogglePinTaskbar(winType) },
                                onMoveToDesktop = { dId -> onMoveWindowToDesktop(winType, dId) }
                            )
                        }
                    }

                    // Right Cluster: Real System Tray (Audio, Connectivity, Battery, Notifications, Date/Time, Config)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = { showVolumePopup = true },
                            modifier = Modifier.testTag("taskbar_volume_btn")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Volume & Audio controls",
                                tint = if (audioState.isPlaying) JarvisEmerald else barTextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Surface(
                            modifier = Modifier
                                .height(48.dp)
                                .clickable(onClick = onOpenControlCenter)
                                .testTag("taskbar_quick_settings_btn"),
                            shape = RoundedCornerShape(10.dp),
                            color = Color.Transparent
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    Icons.Default.Wifi,
                                    contentDescription = "Wi-Fi",
                                    tint = if (telemetry.isOnline) barAccent else UltronCrimson,
                                    modifier = Modifier.size(14.dp)
                                )
                                Icon(
                                    Icons.Default.SignalCellularAlt,
                                    contentDescription = "Network signal",
                                    tint = if (telemetry.isOnline) barTextPrimary else barTextMuted,
                                    modifier = Modifier.size(14.dp)
                                )
                                Icon(
                                    Icons.Default.Bluetooth,
                                    contentDescription = "Bluetooth",
                                    tint = if (telemetry.bluetoothEnabled) barAccent else barTextMuted,
                                    modifier = Modifier.size(14.dp)
                                )
                                Icon(
                                    if (telemetry.isCharging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryStd,
                                    contentDescription = "Battery",
                                    tint = if (telemetry.isCharging) JarvisEmerald else barTextPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (telemetry.batteryPercent >= 0) "${telemetry.batteryPercent}%" else "--",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                                    color = barTextPrimary
                                )
                            }
                        }

                        // Date & Time Pill -> Opens Calendar Popup
                        val timeText = remember(nowMillis) {
                            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMillis))
                        }
                        val dateText = remember(nowMillis) {
                            SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(nowMillis))
                        }
                        Surface(
                            modifier = Modifier
                                .height(48.dp)
                                .clickable { showCalendarPopup = true }
                                .testTag("taskbar_clock_btn"),
                            shape = RoundedCornerShape(10.dp),
                            color = Color.Transparent
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 6.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.End
                            ) {
                                Text(timeText, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = barTextPrimary)
                                Text(dateText, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = barTextMuted)
                            }
                        }

                        // Notification Center Bell + Badge
                        Box {
                            IconButton(
                                onClick = onOpenNotifications,
                                modifier = Modifier.testTag("taskbar_notifications_btn")
                            ) {
                                Icon(Icons.Default.Notifications, contentDescription = "Notification Center", tint = barAccent, modifier = Modifier.size(18.dp))
                            }
                            if (unreadNotifCount > 0) {
                                Surface(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 6.dp, end = 6.dp),
                                    shape = CircleShape,
                                    color = UltronCrimson
                                ) {
                                    Text(
                                        text = unreadNotifCount.coerceAtMost(99).toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }

                        if (autoHide) {
                            IconButton(onClick = { revealedWhenAutoHidden = false }) {
                                Icon(Icons.Default.Close, contentDescription = "Hide taskbar", tint = barTextMuted, modifier = Modifier.size(16.dp))
                            }
                        } else {
                            IconButton(
                                onClick = { showTaskbarConfigMenu = true },
                                modifier = Modifier.testTag("taskbar_settings_btn")
                            ) {
                                Icon(Icons.Default.Tune, contentDescription = "Taskbar options", tint = barTextMuted, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            } else {
                // Vertical Docked Taskbar (LEFT / RIGHT)
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(onClick = onToggleStartMenu, modifier = Modifier.testTag("desktop_start_btn")) {
                            UltronBrandEmblem(size = 24.dp, primaryColor = barAccent, state = if (startMenuOpen) UltronLogoState.EXECUTING else UltronLogoState.IDLE)
                        }
                        IconButton(onClick = onOpenSearch, modifier = Modifier.testTag("desktop_search_btn")) {
                            Icon(Icons.Default.Search, contentDescription = "Search", tint = barAccent)
                        }
                        IconButton(onClick = onOpenDesktopOverview, modifier = Modifier.testTag("desktop_taskbar_vd_btn")) {
                            Icon(Icons.Default.Layers, contentDescription = "Virtual desktops", tint = barTextPrimary)
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        taskbarEntries.forEach { winType ->
                            val state = openWindows[winType]
                            val isOpen = state?.isOpen == true
                            val focused = state?.isFocused == true && !state.isMinimized
                            Surface(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clickable { onClickWindowItem(winType) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (focused) barAccent.copy(alpha = 0.24f) else if (isOpen) barAccent.copy(alpha = 0.12f) else Color.Transparent,
                                border = if (focused) BorderStroke(1.2.dp, barAccent) else null
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(iconForDesktopWindow(winType), contentDescription = winType.title, tint = if (isOpen) barAccent else barTextMuted, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(onClick = onOpenControlCenter, modifier = Modifier.testTag("taskbar_quick_settings_btn")) {
                            Icon(Icons.Default.Tune, contentDescription = "Control Center", tint = barTextPrimary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onOpenNotifications, modifier = Modifier.testTag("taskbar_notifications_btn")) {
                            Icon(Icons.Default.Notifications, contentDescription = "Notifications", tint = barAccent, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { showTaskbarConfigMenu = true }, modifier = Modifier.testTag("taskbar_settings_btn")) {
                            Icon(Icons.Default.DisplaySettings, contentDescription = "Taskbar settings", tint = barTextMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Taskbar Position / Behavior Context Menu
            DropdownMenu(
                expanded = showTaskbarConfigMenu,
                onDismissRequest = { showTaskbarConfigMenu = false },
                containerColor = tokens.surfaceElevated
            ) {
                TaskbarPosition.entries.forEach { pos ->
                    DropdownMenuItem(
                        text = { Text("Dock: ${pos.label}" + if (pos == position) " ✓" else "", color = tokens.textPrimary) },
                        onClick = {
                            showTaskbarConfigMenu = false
                            onChangePosition(pos)
                        }
                    )
                }
                TaskbarSizeMode.entries.forEach { sz ->
                    DropdownMenuItem(
                        text = { Text("Size: ${sz.label}" + if (sz == sizeMode) " ✓" else "", color = tokens.textPrimary) },
                        onClick = {
                            showTaskbarConfigMenu = false
                            onChangeSizeMode(sz)
                        }
                    )
                }
                DropdownMenuItem(
                    text = { Text(if (autoHide) "Disable Auto-Hide" else "Enable Auto-Hide", color = tokens.primary) },
                    onClick = {
                        showTaskbarConfigMenu = false
                        onToggleAutoHide()
                    }
                )
                DropdownMenuItem(
                    text = { Text(if (lightMode) "Dark Glass Taskbar" else "Light Fluent Taskbar", color = tokens.textPrimary) },
                    onClick = {
                        showTaskbarConfigMenu = false
                        onToggleLightMode()
                    }
                )
            }
        }
    }

    // Real System Volume & Active Media Popup
    if (showVolumePopup) {
        val am = remember { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
        val maxVol = remember(am) { am?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 15 }
        var volLevel by remember {
            mutableFloatStateOf((am?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: telemetry.mediaVolume).toFloat())
        }
        AlertDialog(
            onDismissRequest = { showVolumePopup = false },
            containerColor = tokens.surface,
            title = { Text("AUDIO & VOLUME MIXER", color = tokens.textPrimary, style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Media Volume: ${((volLevel / maxVol) * 100).toInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.primary
                    )
                    Slider(
                        value = volLevel,
                        onValueChange = { v ->
                            volLevel = v
                            runCatching { am?.setStreamVolume(AudioManager.STREAM_MUSIC, v.toInt().coerceIn(0, maxVol), 0) }
                        },
                        valueRange = 0f..maxVol.toFloat(),
                        colors = SliderDefaults.colors(thumbColor = tokens.primary, activeTrackColor = tokens.primary)
                    )
                    audioState.currentTrack?.let { track ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = tokens.surfaceElevated,
                            border = BorderStroke(1.dp, tokens.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(track.title, style = MaterialTheme.typography.labelMedium, color = tokens.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(track.artist, style = MaterialTheme.typography.labelSmall, color = tokens.textMuted, maxLines = 1)
                                }
                                IconButton(onClick = onToggleAudioPlayPause) {
                                    Icon(
                                        if (audioState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = "Play or pause track",
                                        tint = JarvisEmerald
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showVolumePopup = false }) { Text("DONE", color = tokens.primary) }
            }
        )
    }

    // Interactive Calendar & Agenda Popup
    if (showCalendarPopup) {
        val cal = remember(nowMillis) { Calendar.getInstance() }
        val monthTitle = remember(nowMillis) { SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time) }
        val todayDay = cal.get(Calendar.DAY_OF_MONTH)
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        AlertDialog(
            onDismissRequest = { showCalendarPopup = false },
            containerColor = tokens.surface,
            title = { Text(monthTitle.uppercase(), color = tokens.textPrimary, style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        listOf("S", "M", "T", "W", "T", "F", "S").forEach { d ->
                            Text(d, style = MaterialTheme.typography.labelSmall, color = tokens.textMuted, modifier = Modifier.width(28.dp))
                        }
                    }
                    (1..daysInMonth).chunked(7).forEach { week ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            week.forEach { day ->
                                val isToday = day == todayDay
                                Surface(
                                    modifier = Modifier.size(28.dp),
                                    shape = CircleShape,
                                    color = if (isToday) tokens.primary else Color.Transparent,
                                    border = if (isToday) null else BorderStroke(0.5.dp, tokens.border.copy(alpha = 0.25f))
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            day.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isToday) Color(0xFF04080E) else tokens.textPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                    val openTasks = pendingNotes.filter { !it.isCompleted }.take(3)
                    Text(
                        "Agenda (${openTasks.size} pending)",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.primary
                    )
                    if (openTasks.isEmpty()) {
                        Text("No pending tasks or reminders.", style = MaterialTheme.typography.bodySmall, color = tokens.textMuted)
                    } else {
                        openTasks.forEach { note ->
                            Text("• ${note.title}", style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCalendarPopup = false }) { Text("CLOSE", color = tokens.primary) }
            }
        )
    }
}

@Composable
private fun StartButtonTile(
    isOpen: Boolean,
    accent: Color,
    textPrimary: Color,
    compact: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .height(48.dp)
            .clickable(onClick = onClick)
            .testTag("desktop_start_btn"),
        shape = RoundedCornerShape(10.dp),
        color = if (isOpen) accent.copy(alpha = 0.26f) else accent.copy(alpha = 0.14f),
        border = BorderStroke(1.2.dp, if (isOpen) accent else accent.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            UltronBrandEmblem(
                size = 20.dp,
                primaryColor = accent,
                state = if (isOpen) UltronLogoState.EXECUTING else UltronLogoState.IDLE
            )
            if (!compact) {
                Text("START", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = textPrimary)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TaskbarWindowItem(
    winType: UltronFloatingWindowType,
    state: UltronFloatingWindowState?,
    isPinned: Boolean,
    iconPack: DesktopIconPackStyle,
    accent: Color,
    textPrimary: Color,
    textMuted: Color,
    compact: Boolean,
    virtualDesktops: List<VirtualDesktopEntity>,
    onClick: () -> Unit,
    onMinimize: () -> Unit,
    onClose: () -> Unit,
    onTogglePin: () -> Unit,
    onMoveToDesktop: (Long) -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    val isOpen = state?.isOpen == true
    val isMinimized = state?.isMinimized == true
    val isFocused = state?.isFocused == true && isOpen && !isMinimized
    val itemAccent = if (iconPack == DesktopIconPackStyle.METALLIC_MONO) textPrimary else accent

    Box {
        Surface(
            modifier = Modifier
                .height(48.dp)
                .widthIn(min = 48.dp, max = 148.dp)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = { showMenu = true }
                )
                .pointerInput(winType) {
                    awaitPointerEventScope {
                        while (true) {
                            val ev = awaitPointerEvent()
                            if (ev.type == PointerEventType.Press && ev.buttons.isSecondaryPressed) {
                                showMenu = true
                            }
                        }
                    }
                }
                .testTag("desktop_taskbar_item_${winType.name}"),
            shape = RoundedCornerShape(10.dp),
            color = when {
                isFocused -> itemAccent.copy(alpha = 0.24f)
                isOpen -> itemAccent.copy(alpha = 0.12f)
                else -> Color.Transparent
            },
            border = if (isFocused) BorderStroke(1.2.dp, itemAccent) else if (isOpen) BorderStroke(1.dp, itemAccent.copy(alpha = 0.35f)) else null
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 8.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = iconForDesktopWindow(winType),
                        contentDescription = winType.title,
                        tint = if (isOpen) itemAccent else textMuted,
                        modifier = Modifier.size(17.dp)
                    )
                    if (!compact) {
                        Text(
                            text = shortWindowLabel(winType),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isOpen) textPrimary else textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (isOpen) {
                    Spacer(Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .width(if (isFocused) 20.dp else 10.dp)
                            .height(2.5.dp)
                            .clip(CircleShape)
                            .background(if (isMinimized) textMuted else itemAccent)
                    )
                }
            }
        }

        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false }
        ) {
            DropdownMenuItem(
                text = { Text(if (isOpen && !isMinimized) "Minimize" else "Open / Focus") },
                onClick = {
                    showMenu = false
                    if (isOpen && !isMinimized) onMinimize() else onClick()
                }
            )
            DropdownMenuItem(
                text = { Text(if (isPinned) "Unpin from Taskbar" else "Pin to Taskbar") },
                onClick = {
                    showMenu = false
                    onTogglePin()
                }
            )
            if (isOpen) {
                virtualDesktops.forEachIndexed { idx, vd ->
                    DropdownMenuItem(
                        text = { Text("Move to D${idx + 1}: ${vd.name}") },
                        onClick = {
                            showMenu = false
                            onMoveToDesktop(vd.id)
                        }
                    )
                }
                DropdownMenuItem(
                    text = { Text("Close Window", color = UltronCrimson) },
                    onClick = {
                        showMenu = false
                        onClose()
                    }
                )
            }
        }
    }
}

fun iconForDesktopWindow(type: UltronFloatingWindowType): ImageVector = when (type) {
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
    UltronFloatingWindowType.EXTERNAL_DISPLAY -> Icons.Default.DesktopWindows
}

private fun shortWindowLabel(type: UltronFloatingWindowType): String = when (type) {
    UltronFloatingWindowType.AI_MUSIC_STUDIO -> "Music AI"
    UltronFloatingWindowType.MEDIA_PLAYER -> "Player"
    UltronFloatingWindowType.VIDEO_PLAYER -> "Video"
    UltronFloatingWindowType.UNIVERSAL_SEARCH -> "Search"
    UltronFloatingWindowType.WEB_BROWSER -> "Browser"
    UltronFloatingWindowType.CALCULATOR -> "Calc"
    UltronFloatingWindowType.TEXT_EDITOR -> "Editor"
    UltronFloatingWindowType.CLIPBOARD_MANAGER -> "Clip"
    UltronFloatingWindowType.SYSTEM_INFO -> "SysInfo"
    UltronFloatingWindowType.IMAGE_VIEWER -> "Photos"
    UltronFloatingWindowType.FILE_EXPLORER -> "Files"
    UltronFloatingWindowType.DESKTOP_CONTROL_CENTER -> "Control"
    UltronFloatingWindowType.NOTIFICATIONS_CENTER -> "Alerts"
    UltronFloatingWindowType.SHORTCUTS_GUIDE -> "Keys"
    UltronFloatingWindowType.EXTERNAL_DISPLAY -> "Displays"
}
