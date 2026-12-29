package com.example.ui.components

import android.media.AudioManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.Dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoMode
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.JarvisAiEngine
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisBorderBright
import com.example.ui.theme.JarvisBorderSubtle
import com.example.ui.theme.JarvisCoral
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisGlass
import com.example.ui.theme.JarvisGlassStrong
import com.example.ui.theme.JarvisIce
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.JarvisVoid
import com.example.ui.theme.UltronCrimson
import com.example.viewmodel.FloatingHudPanel
import com.example.viewmodel.JarvisViewModel

@Composable
fun FloatingHudDock(
    activePanel: FloatingHudPanel,
    pendingNotesCount: Int,
    onTogglePanel: (FloatingHudPanel) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        DockButton(
            label = "Controls",
            icon = Icons.Default.Tune,
            active = activePanel == FloatingHudPanel.QUICK_CONTROLS,
            accent = JarvisCyan,
            tag = "dock_controls_btn",
            modifier = Modifier.weight(1f)
        ) { onTogglePanel(FloatingHudPanel.QUICK_CONTROLS) }

        DockButton(
            label = "Metrics",
            icon = Icons.Default.MonitorHeart,
            active = activePanel == FloatingHudPanel.TELEMETRY_MATRIX,
            accent = JarvisEmerald,
            tag = "dock_metrics_btn",
            modifier = Modifier.weight(1f)
        ) { onTogglePanel(FloatingHudPanel.TELEMETRY_MATRIX) }

        DockButton(
            label = if (pendingNotesCount > 0) "Tasks ($pendingNotesCount)" else "Tasks",
            icon = Icons.Default.Checklist,
            active = activePanel == FloatingHudPanel.TASKS_AND_BRIEFING,
            accent = JarvisIce,
            tag = "dock_tasks_btn",
            modifier = Modifier.weight(1f)
        ) { onTogglePanel(FloatingHudPanel.TASKS_AND_BRIEFING) }

        DockButton(
            label = "Modules",
            icon = Icons.Default.Apps,
            active = activePanel == FloatingHudPanel.SUBSYSTEM_MODULES,
            accent = UltronCrimson,
            tag = "dock_modules_btn",
            modifier = Modifier.weight(1f)
        ) { onTogglePanel(FloatingHudPanel.SUBSYSTEM_MODULES) }
    }
}

@Composable
private fun DockButton(
    label: String,
    icon: ImageVector,
    active: Boolean,
    accent: Color,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(48.dp)
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(12.dp),
        color = if (active) accent.copy(alpha = 0.22f) else JarvisGlass,
        border = BorderStroke(1.dp, if (active) accent else JarvisBorderSubtle)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) JarvisArcWhite else accent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = if (active) JarvisArcWhite else JarvisTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun FloatingHudPanelOverlay(
    viewModel: JarvisViewModel,
    onNavigateRoute: (String) -> Unit
) {
    val activePanel by viewModel.activeFloatingPanel.collectAsStateWithLifecycle()
    val visible = activePanel != FloatingHudPanel.NONE

    BackHandler(enabled = visible) {
        viewModel.closeFloatingPanel()
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically(initialOffsetY = { it / 5 }),
        exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 5 })
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(JarvisVoid.copy(alpha = 0.72f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { viewModel.closeFloatingPanel() }
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            val maxBodyHeight = (maxHeight * 0.68f).coerceIn(160.dp, 460.dp)
            Box(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                when (activePanel) {
                    FloatingHudPanel.QUICK_CONTROLS -> QuickControlsFloatingContent(viewModel, maxBodyHeight)
                    FloatingHudPanel.TELEMETRY_MATRIX -> TelemetryFloatingContent(viewModel, maxBodyHeight)
                    FloatingHudPanel.TASKS_AND_BRIEFING -> TasksFloatingContent(viewModel, maxBodyHeight)
                    FloatingHudPanel.SUBSYSTEM_MODULES -> ModulesFloatingContent(
                        maxBodyHeight = maxBodyHeight,
                        onClose = { viewModel.closeFloatingPanel() },
                        onNavigate = { route ->
                            viewModel.closeFloatingPanel()
                            onNavigateRoute(route)
                        }
                    )
                    FloatingHudPanel.NONE -> Unit
                }
            }
        }
    }
}

@Composable
private fun QuickControlsFloatingContent(viewModel: JarvisViewModel, maxBodyHeight: Dp) {
    val t by viewModel.telemetry.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    HudFloatingGlassPanel(
        title = "Autonomous Device Controls",
        subtitle = "Instant hardware, audio, brightness & AI core model",
        onClose = { viewModel.closeFloatingPanel() },
        accentColor = JarvisCyan
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = maxBodyHeight)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable { viewModel.deviceController.toggleFlashlight() },
                    shape = RoundedCornerShape(10.dp),
                    color = if (t.flashlightOn) JarvisCyan.copy(alpha = 0.22f) else JarvisGlass,
                    border = BorderStroke(1.dp, if (t.flashlightOn) JarvisCyan else JarvisBorderSubtle)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Icon(
                            if (t.flashlightOn) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                            contentDescription = "Flashlight",
                            tint = if (t.flashlightOn) JarvisArcWhite else JarvisIce,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (t.flashlightOn) "TORCH ON" else "TORCH OFF", style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                    }
                }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable { viewModel.appLauncher.openSystemSettings(Settings.ACTION_WIFI_SETTINGS) },
                    shape = RoundedCornerShape(10.dp),
                    color = JarvisGlass,
                    border = BorderStroke(1.dp, JarvisBorderSubtle)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("WI-FI (${if (t.wifiEnabled) "ON" else "OFF"})", style = MaterialTheme.typography.labelSmall, color = JarvisIce)
                    }
                }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable { viewModel.appLauncher.openSystemSettings(Settings.ACTION_BLUETOOTH_SETTINGS) },
                    shape = RoundedCornerShape(10.dp),
                    color = JarvisGlass,
                    border = BorderStroke(1.dp, JarvisBorderSubtle)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("BT (${if (t.bluetoothEnabled) "ON" else "OFF"})", style = MaterialTheme.typography.labelSmall, color = JarvisIce)
                    }
                }
            }

            Text("MEDIA VOLUME  •  ${t.mediaVolume}/${t.mediaVolumeMax}", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
            Slider(
                value = t.mediaVolume.toFloat(),
                onValueChange = { viewModel.deviceController.setStreamVolume(AudioManager.STREAM_MUSIC, it.toInt()) },
                valueRange = 0f..t.mediaVolumeMax.toFloat().coerceAtLeast(1f),
                colors = SliderDefaults.colors(thumbColor = JarvisCyan, activeTrackColor = JarvisCyan)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("MUTE" to "MUTE", "50" to "50%", "MAX" to "MAX").forEach { (cmd, lbl) ->
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable { viewModel.deviceController.adjustMediaVolume(cmd) },
                        shape = RoundedCornerShape(10.dp),
                        color = JarvisGlass,
                        border = BorderStroke(1.dp, JarvisBorderSubtle)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(lbl, style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                        }
                    }
                }
            }

            Text("SCREEN BRIGHTNESS  •  ${t.screenBrightness}/255", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
            if (t.canWriteSettings) {
                Slider(
                    value = t.screenBrightness.toFloat(),
                    onValueChange = { viewModel.deviceController.setScreenBrightness(it.toInt()) },
                    valueRange = 10f..255f,
                    colors = SliderDefaults.colors(thumbColor = JarvisIce, activeTrackColor = JarvisIce)
                )
            } else {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clickable { viewModel.appLauncher.openSystemSettings(Settings.ACTION_MANAGE_WRITE_SETTINGS) },
                    shape = RoundedCornerShape(10.dp),
                    color = JarvisCyan.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, JarvisBorderBright)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("AUTHORIZE BRIGHTNESS CONTROL", style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                    }
                }
            }

            Text("AI MODEL CORE", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    JarvisAiEngine.MODEL_HYDROGEN to "HYDROGEN",
                    JarvisAiEngine.MODEL_FLASH_LITE to "FLASH LITE",
                    JarvisAiEngine.MODEL_FLASH_38 to "FLASH 3.8"
                ).forEach { (id, label) ->
                    val active = settings.preferredModel == id
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable { viewModel.updateSettings { it.copy(preferredModel = id) } },
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) JarvisCyan.copy(alpha = 0.22f) else JarvisGlass,
                        border = BorderStroke(1.dp, if (active) JarvisBorderBright else JarvisBorderSubtle)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) JarvisArcWhite else JarvisTextSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryFloatingContent(viewModel: JarvisViewModel, maxBodyHeight: Dp) {
    val t by viewModel.telemetry.collectAsStateWithLifecycle()
    val geminiStatus by viewModel.geminiHealthStatus.collectAsStateWithLifecycle()
    val batteryFraction = t.batteryPercent.coerceAtLeast(0) / 100f
    val ramUsedFraction = if (t.ramTotalGb > 0) ((t.ramTotalGb - t.ramAvailableGb) / t.ramTotalGb).toFloat() else 0f
    val storageUsedFraction = if (t.storageTotalGb > 0) ((t.storageTotalGb - t.storageAvailableGb) / t.storageTotalGb).toFloat() else 0f

    HudFloatingGlassPanel(
        title = "Telemetry Matrix",
        subtitle = "${t.deviceModel} • ${t.androidVersion}",
        onClose = { viewModel.closeFloatingPanel() },
        accentColor = JarvisEmerald
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = maxBodyHeight)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                TelemetryGauge(
                    label = "Battery",
                    valueText = if (t.batteryPercent >= 0) "${t.batteryPercent}%" else "--",
                    fraction = batteryFraction,
                    size = 82.dp,
                    accentColor = if (t.isCharging) JarvisEmerald else JarvisCyan
                )
                TelemetryGauge(
                    label = "RAM",
                    valueText = "${(ramUsedFraction * 100).toInt()}%",
                    fraction = ramUsedFraction,
                    size = 82.dp,
                    accentColor = if (ramUsedFraction > 0.85f) JarvisAmber else JarvisIce
                )
                TelemetryGauge(
                    label = "Storage",
                    valueText = "${(storageUsedFraction * 100).toInt()}%",
                    fraction = storageUsedFraction,
                    size = 82.dp,
                    accentColor = if (storageUsedFraction > 0.9f) JarvisCoral else JarvisCyan
                )
            }
            MetricRow("Neural Core Link", geminiStatus, JarvisEmerald)
            MetricRow("Power & Temp", "${t.chargingSource} • ${t.batteryTempC}°C")
            MetricRow("Network", "${t.networkType} (${if (t.isOnline) "Online" else "Offline"})")
            MetricRow("Gyro Orientation", "${t.orientationLabel} (${t.pitchDegrees}°, ${t.rollDegrees}°)")

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable { viewModel.refreshTelemetry() },
                    shape = RoundedCornerShape(10.dp),
                    color = JarvisGlass,
                    border = BorderStroke(1.dp, JarvisBorderSubtle)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("REFRESH", style = MaterialTheme.typography.labelSmall, color = JarvisIce)
                    }
                }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable { viewModel.testGeminiConnection() },
                    shape = RoundedCornerShape(10.dp),
                    color = JarvisEmerald.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, JarvisEmerald.copy(alpha = 0.6f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("TEST GEMINI", style = MaterialTheme.typography.labelSmall, color = JarvisEmerald)
                    }
                }
            }
        }
    }
}

@Composable
private fun TasksFloatingContent(viewModel: JarvisViewModel, maxBodyHeight: Dp) {
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val weather by viewModel.weatherReport.collectAsStateWithLifecycle()
    var quickNote by remember { mutableStateOf("") }

    HudFloatingGlassPanel(
        title = "Tasks & Daily Briefing",
        subtitle = "Active reminders, notes & live environmental intel",
        onClose = { viewModel.closeFloatingPanel() },
        accentColor = JarvisIce
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = maxBodyHeight)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (weather != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = JarvisGlass,
                    border = BorderStroke(1.dp, JarvisBorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${weather?.locationName}: ${weather?.temperatureC}°C • ${weather?.condition} • Humidity ${weather?.humidityPercent}%",
                        style = MaterialTheme.typography.bodyMedium,
                        color = JarvisIce,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = quickNote,
                    onValueChange = { quickNote = it },
                    placeholder = { Text("Quick note or task...", color = JarvisTextMuted) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = JarvisCyan,
                        unfocusedBorderColor = JarvisBorderSubtle,
                        focusedTextColor = JarvisArcWhite,
                        unfocusedTextColor = JarvisTextPrimary
                    )
                )
                Surface(
                    modifier = Modifier
                        .height(48.dp)
                        .clickable {
                            if (quickNote.isNotBlank()) {
                                viewModel.addNote("NOTE", quickNote)
                                quickNote = ""
                            }
                        },
                    shape = RoundedCornerShape(10.dp),
                    color = JarvisCyan.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, JarvisBorderBright)
                ) {
                    Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                        Text("ADD", style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                    }
                }
            }

            if (notes.isEmpty()) {
                Text("No saved notes or reminders yet.", style = MaterialTheme.typography.bodyMedium, color = JarvisTextSecondary)
            } else {
                notes.take(5).forEach { note ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = JarvisGlass,
                        border = BorderStroke(1.dp, JarvisBorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { viewModel.toggleNoteDone(note) }) {
                                Icon(
                                    if (note.isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                    contentDescription = "Toggle task",
                                    tint = if (note.isCompleted) JarvisEmerald else JarvisIce
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(note.kind, style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                                Text(note.title, style = MaterialTheme.typography.bodyMedium, color = JarvisArcWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable {
                            viewModel.runDailyBriefing()
                            viewModel.closeFloatingPanel()
                        },
                    shape = RoundedCornerShape(10.dp),
                    color = JarvisCyan.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, JarvisBorderBright)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("DAILY BRIEFING", style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                    }
                }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable { viewModel.checkWeather("") },
                    shape = RoundedCornerShape(10.dp),
                    color = JarvisGlass,
                    border = BorderStroke(1.dp, JarvisBorderSubtle)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("LOCAL WEATHER", style = MaterialTheme.typography.labelSmall, color = JarvisIce)
                    }
                }
            }
        }
    }
}

@Composable
private fun ModulesFloatingContent(
    maxBodyHeight: Dp,
    onClose: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val entries = listOf(
        Triple("music_studio", "AI Music Studio", Icons.Default.LibraryMusic),
        Triple("media_player", "Music & Library", Icons.Default.MusicNote),
        Triple("video_player", "Video Theater", Icons.Default.SmartDisplay),
        Triple("universal_search", "AI Search", Icons.Default.Search),
        Triple("web_browser", "ULTRON Browser", Icons.Default.Public),
        Triple("task_manager", "Agents & Tasks", Icons.Default.Hub),
        Triple("file_manager", "File Core", Icons.Default.FolderOpen),
        Triple("desktop_workspace", "Desktop OS", Icons.Default.DesktopWindows),
        Triple("developer_studio", "Dev Studio", Icons.Default.Code),
        Triple("diagnostics", "Diagnostics", Icons.Default.BugReport),
        Triple("voice", "Voice Console", Icons.Default.GraphicEq),
        Triple("vision", "AI Vision", Icons.Default.CenterFocusStrong),
        Triple("app_launcher", "App Launcher", Icons.Default.Apps),
        Triple("memory_center", "Memory Center", Icons.Default.Memory),
        Triple("assistant_tools", "Web & Tools", Icons.Default.Build),
        Triple("notifications", "Notifications", Icons.Default.NotificationsActive),
        Triple("smart_home", "Smart Home", Icons.Default.HomeWork),
        Triple("automations", "Automations", Icons.Default.AutoMode),
        Triple("privacy", "Privacy", Icons.Default.Security),
        Triple("settings", "AI Settings", Icons.Default.Settings)
    )

    HudFloatingGlassPanel(
        title = "Subsystem Modules",
        subtitle = "Direct jump to Ultron neural & device modules",
        onClose = onClose,
        accentColor = UltronCrimson
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = maxBodyHeight)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            entries.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEach { (route, label, icon) ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .clickable { onNavigate(route) }
                                .testTag("floating_module_$route"),
                            shape = RoundedCornerShape(12.dp),
                            color = JarvisGlass,
                            border = BorderStroke(1.dp, JarvisBorderSubtle)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(icon, contentDescription = label, tint = JarvisCyan, modifier = Modifier.size(18.dp))
                                Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
