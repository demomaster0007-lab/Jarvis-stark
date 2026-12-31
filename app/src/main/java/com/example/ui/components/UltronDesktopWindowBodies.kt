package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Launch
import androidx.compose.material.icons.filled.Monitor
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.UltronDesktopEngine
import com.example.engine.UltronFloatingWindowType
import com.example.service.UltronAccessibilityService
import com.example.service.UltronFloatingAvatarService
import com.example.ui.theme.DesktopFontPreset
import com.example.ui.theme.DesktopIconPackStyle
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisObsidian
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.LocalUltronThemeTokens
import com.example.ui.theme.UltronCrimson
import com.example.ui.theme.UltronThemeLibrary
import com.example.viewmodel.JarvisViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DualPaneExplorerWindowBody(viewModel: JarvisViewModel) {
    UltronDualPaneExplorer(
        viewModel = viewModel,
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
fun DesktopControlCenterWindowBody(viewModel: JarvisViewModel) {
    val context = LocalContext.current
    val tokens = LocalUltronThemeTokens.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVol = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var mediaVolume by remember {
        mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol.toFloat())
    }
    var brightness by remember {
        val current = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        }.getOrDefault(128)
        mutableFloatStateOf((current / 255f).coerceIn(0f, 1f))
    }
    var torchOn by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "QUICK HARDWARE CONTROLS",
            style = MaterialTheme.typography.labelSmall,
            color = tokens.primary
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { viewModel.activateUltronPrimeCinematicMode() },
                modifier = Modifier.weight(1f).height(48.dp).testTag("cc_ultron_prime_mode"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = UltronCrimson.copy(alpha = 0.24f),
                    contentColor = JarvisTextPrimary
                ),
                border = BorderStroke(1.dp, UltronCrimson.copy(alpha = 0.7f))
            ) {
                Text("ULTRON PRIME", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = { viewModel.runDailyBriefing() },
                modifier = Modifier.weight(1f).height(48.dp).testTag("cc_live_briefing_btn"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = tokens.primary.copy(alpha = 0.2f),
                    contentColor = tokens.textPrimary
                ),
                border = BorderStroke(1.dp, tokens.primary.copy(alpha = 0.7f))
            ) {
                Text("LIVE BRIEFING", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }

        // Live System Access & Permissions Readiness Hub
        SystemAccessReadinessSection(
            context = context,
            floatingAvatarEnabled = settings.floatingAvatarEnabled,
            onToggleFloatingAvatar = { enabled ->
                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
                    runCatching {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                    viewModel.showBanner("Grant Display over other apps to activate Floating Avatar.")
                } else {
                    viewModel.updateSettings { it.copy(floatingAvatarEnabled = enabled) }
                    if (enabled) UltronFloatingAvatarService.start(context) else UltronFloatingAvatarService.stop(context)
                    viewModel.showBanner(if (enabled) "Floating ULTRON Avatar online." else "Floating ULTRON Avatar stopped.")
                }
            },
            onStatusChanged = { viewModel.deviceController.refresh() }
        )

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { viewModel.deviceController.openWifiQuickPanel() },
                modifier = Modifier.height(48.dp).testTag("cc_wifi_button"),
                colors = ButtonDefaults.buttonColors(containerColor = tokens.surfaceElevated, contentColor = tokens.textPrimary)
            ) {
                Icon(Icons.Default.Wifi, contentDescription = "Wi-Fi", tint = tokens.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text("Wi-Fi")
            }
            Button(
                onClick = { viewModel.appLauncher.openSystemSettings(Settings.ACTION_BLUETOOTH_SETTINGS) },
                modifier = Modifier.height(48.dp).testTag("cc_bt_button"),
                colors = ButtonDefaults.buttonColors(containerColor = tokens.surfaceElevated, contentColor = tokens.textPrimary)
            ) {
                Icon(Icons.Default.Bluetooth, contentDescription = "Bluetooth", tint = tokens.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text("Bluetooth")
            }
            Button(
                onClick = {
                    torchOn = !torchOn
                    val ok = viewModel.deviceController.setFlashlight(torchOn)
                    if (!ok) {
                        torchOn = !torchOn
                        viewModel.showBanner("Flashlight unavailable on this device.")
                    }
                },
                modifier = Modifier.height(48.dp).testTag("cc_flashlight_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (torchOn) JarvisAmber.copy(alpha = 0.25f) else tokens.surfaceElevated,
                    contentColor = tokens.textPrimary
                )
            ) {
                Icon(Icons.Default.FlashlightOn, contentDescription = "Flashlight", tint = if (torchOn) JarvisAmber else tokens.textSecondary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text(if (torchOn) "Torch ON" else "Torch")
            }
        }

        // Volume Slider
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = tokens.surfaceElevated,
            border = BorderStroke(1.dp, tokens.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Volume", tint = tokens.primary, modifier = Modifier.size(18.dp))
                        Text("Media Volume", style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary)
                    }
                    Text("${(mediaVolume * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = tokens.primary)
                }
                Slider(
                    value = mediaVolume,
                    onValueChange = {
                        mediaVolume = it
                        viewModel.deviceController.setStreamVolume(AudioManager.STREAM_MUSIC, (it * maxVol).toInt())
                    },
                    colors = SliderDefaults.colors(thumbColor = tokens.primary, activeTrackColor = tokens.primary),
                    modifier = Modifier.testTag("cc_volume_slider")
                )
            }
        }

        // Brightness Slider
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = tokens.surfaceElevated,
            border = BorderStroke(1.dp, tokens.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.BrightnessHigh, contentDescription = "Brightness", tint = JarvisAmber, modifier = Modifier.size(18.dp))
                        Text("Screen Brightness", style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary)
                    }
                    Text("${(brightness * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = JarvisAmber)
                }
                Slider(
                    value = brightness,
                    onValueChange = { brightness = it },
                    onValueChangeFinished = {
                        val ok = viewModel.deviceController.setScreenBrightness((brightness * 255).toInt())
                        if (!ok) {
                            viewModel.showBanner("Grant Modify System Settings to adjust brightness.")
                            viewModel.appLauncher.openSystemSettings(Settings.ACTION_MANAGE_WRITE_SETTINGS)
                        }
                    },
                    colors = SliderDefaults.colors(thumbColor = JarvisAmber, activeTrackColor = JarvisAmber),
                    modifier = Modifier.testTag("cc_brightness_slider")
                )
            }
        }

        HorizontalDivider(color = tokens.border.copy(alpha = 0.45f))

        Text("TASKBAR & DESKTOP SHELL", style = MaterialTheme.typography.labelSmall, color = tokens.primary)

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TaskbarPosition.entries.forEach { pos ->
                FilterChip(
                    selected = settings.taskbarPosition.equals(pos.name, ignoreCase = true),
                    onClick = { viewModel.updateSettings { it.copy(taskbarPosition = pos.name) } },
                    label = { Text(pos.label) },
                    modifier = Modifier.height(48.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TaskbarSizeMode.entries.forEach { sizeMode ->
                FilterChip(
                    selected = settings.taskbarSizeMode.equals(sizeMode.name, ignoreCase = true),
                    onClick = { viewModel.updateSettings { it.copy(taskbarSizeMode = sizeMode.name) } },
                    label = { Text(sizeMode.label) },
                    modifier = Modifier.height(48.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Auto-hide Taskbar", style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary)
            Switch(
                checked = settings.taskbarAutoHide,
                onCheckedChange = { v -> viewModel.updateSettings { it.copy(taskbarAutoHide = v) } },
                modifier = Modifier.testTag("cc_taskbar_autohide")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Light Taskbar Mode", style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary)
            Switch(
                checked = settings.taskbarLightMode,
                onCheckedChange = { v -> viewModel.updateSettings { it.copy(taskbarLightMode = v) } },
                modifier = Modifier.testTag("cc_taskbar_light")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Boot into Desktop OS", style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary)
            Switch(
                checked = settings.bootIntoDesktop,
                onCheckedChange = { v -> viewModel.updateSettings { it.copy(bootIntoDesktop = v) } },
                modifier = Modifier.testTag("cc_boot_desktop")
            )
        }

        Text("DESKTOP TYPOGRAPHY", style = MaterialTheme.typography.labelSmall, color = tokens.primary)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            DesktopFontPreset.entries.forEach { preset ->
                FilterChip(
                    selected = settings.desktopFontId == preset.id,
                    onClick = { viewModel.updateSettings { it.copy(desktopFontId = preset.id) } },
                    label = { Text(preset.label) },
                    modifier = Modifier.height(48.dp)
                )
            }
        }

        Text("QUICK THEME SWITCH", style = MaterialTheme.typography.labelSmall, color = tokens.primary)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                "ULTRON" to UltronThemeLibrary.ULTRON_SIGNATURE,
                "PRIME" to UltronThemeLibrary.CRIMSON_REACTOR,
                "STARK LAB" to UltronThemeLibrary.STARK_INSPIRED,
                "WIN 11" to UltronThemeLibrary.WINDOWS_11_DARK,
                "WIN LIGHT" to UltronThemeLibrary.WINDOWS_11_LIGHT,
                "OBSIDIAN" to UltronThemeLibrary.OBSIDIAN_BLACK
            ).forEach { (label, spec) ->
                FilterChip(
                    selected = tokens.spec.id == spec.id,
                    onClick = { viewModel.applyTheme(spec) },
                    label = { Text(label) },
                    modifier = Modifier.height(48.dp).testTag("cc_quick_theme_${spec.id}")
                )
            }
        }

        Text("DESKTOP ICON PACK", style = MaterialTheme.typography.labelSmall, color = tokens.primary)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            DesktopIconPackStyle.entries.forEach { pack ->
                FilterChip(
                    selected = settings.iconPackStyle.equals(pack.id, ignoreCase = true),
                    onClick = { viewModel.updateSettings { it.copy(iconPackStyle = pack.id) } },
                    label = { Text(pack.label) },
                    modifier = Modifier.height(48.dp)
                )
            }
        }

        Text("START MENU LAYOUT", style = MaterialTheme.typography.labelSmall, color = tokens.primary)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StartMenuLayoutMode.entries.forEach { mode ->
                FilterChip(
                    selected = settings.startMenuLayout.equals(mode.name, ignoreCase = true),
                    onClick = { viewModel.updateSettings { it.copy(startMenuLayout = mode.name) } },
                    label = { Text(mode.label) },
                    modifier = Modifier.height(48.dp)
                )
            }
        }

        Text("DESKTOP ICON SIZE", style = MaterialTheme.typography.labelSmall, color = tokens.primary)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("SMALL", "MEDIUM", "LARGE").forEach { sz ->
                FilterChip(
                    selected = settings.desktopIconSize.equals(sz, ignoreCase = true),
                    onClick = { viewModel.updateSettings { it.copy(desktopIconSize = sz) } },
                    label = { Text(sz) },
                    modifier = Modifier.weight(1f).height(48.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { viewModel.openFloatingWindow(UltronFloatingWindowType.EXTERNAL_DISPLAY) },
                modifier = Modifier.weight(1f).height(48.dp).testTag("cc_open_displays")
            ) {
                Icon(Icons.Default.Cast, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text("Displays")
            }
            OutlinedButton(
                onClick = { viewModel.openFloatingWindow(UltronFloatingWindowType.SHORTCUTS_GUIDE) },
                modifier = Modifier.weight(1f).height(48.dp).testTag("cc_open_shortcuts")
            ) {
                Icon(Icons.Default.Keyboard, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text("Shortcuts")
            }
        }
    }
}

private data class SystemPermissionRow(
    val id: String,
    val label: String,
    val detail: String,
    val granted: Boolean,
    val onGrant: () -> Unit
)

@Composable
private fun SystemAccessReadinessSection(
    context: Context,
    floatingAvatarEnabled: Boolean,
    onToggleFloatingAvatar: (Boolean) -> Unit,
    onStatusChanged: () -> Unit
) {
    val tokens = LocalUltronThemeTokens.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var tick by remember { mutableIntStateOf(0) }
    val a11yConnected by UltronAccessibilityService.isConnected.collectAsStateWithLifecycle()

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                tick++
                onStatusChanged()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++; onStatusChanged() }
    val locLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++; onStatusChanged() }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++; onStatusChanged() }

    val micGranted = remember(tick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }
    val locGranted = remember(tick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }
    val postNotifGranted = remember(tick) {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }
    val overlayGranted = remember(tick) {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
    }
    val writeSettingsGranted = remember(tick) {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.System.canWrite(context)
    }
    val notifListenerGranted = remember(tick) {
        val enabled = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
        enabled.contains(context.packageName, ignoreCase = true)
    }

    fun openIntent(intent: Intent) {
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    val rows = listOf(
        SystemPermissionRow(
            id = "mic",
            label = "Microphone (Voice Command)",
            detail = "Listen & respond hands-free",
            granted = micGranted,
            onGrant = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) }
        ),
        SystemPermissionRow(
            id = "location",
            label = "Location (Live Weather & Context)",
            detail = "Local telemetry & briefings",
            granted = locGranted,
            onGrant = { locLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION) }
        ),
        SystemPermissionRow(
            id = "post_notif",
            label = "Alerts & Background Service",
            detail = "Live status & reminder alerts",
            granted = postNotifGranted,
            onGrant = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        ),
        SystemPermissionRow(
            id = "a11y",
            label = "Accessibility Service (Screen Control)",
            detail = "Read UI, tap, scroll & automate apps",
            granted = a11yConnected,
            onGrant = { openIntent(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        ),
        SystemPermissionRow(
            id = "overlay",
            label = "Display Over Other Apps",
            detail = "Floating ULTRON avatar & HUD overlay",
            granted = overlayGranted,
            onGrant = {
                openIntent(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))
            }
        ),
        SystemPermissionRow(
            id = "notif_listener",
            label = "Notification Access",
            detail = "Summarize & announce alerts",
            granted = notifListenerGranted,
            onGrant = { openIntent(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        ),
        SystemPermissionRow(
            id = "write_settings",
            label = "Modify System Settings",
            detail = "Direct screen brightness control",
            granted = writeSettingsGranted,
            onGrant = {
                openIntent(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}")))
            }
        )
    )
    val grantedCount = rows.count { it.granted }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = tokens.surfaceElevated,
        border = BorderStroke(1.dp, if (grantedCount == rows.size) JarvisEmerald.copy(alpha = 0.65f) else tokens.border),
        modifier = Modifier.fillMaxWidth().testTag("cc_system_access_hub")
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("SYSTEM ACCESS & READINESS", style = MaterialTheme.typography.labelSmall, color = tokens.primary)
                    Text(
                        "$grantedCount / ${rows.size} Core Capabilities ONLINE",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (grantedCount == rows.size) JarvisEmerald else JarvisAmber
                    )
                }
                IconButton(onClick = { tick++; onStatusChanged() }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh permissions", tint = tokens.primary)
                }
            }

            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(row.label, style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary)
                        Text(row.detail, style = MaterialTheme.typography.labelSmall, color = tokens.textMuted)
                    }
                    if (row.granted) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Default.CheckCircle, contentDescription = "Granted", tint = JarvisEmerald, modifier = Modifier.size(16.dp))
                            Text("ONLINE", style = MaterialTheme.typography.labelSmall, color = JarvisEmerald)
                        }
                    } else {
                        OutlinedButton(
                            onClick = row.onGrant,
                            modifier = Modifier.height(48.dp).testTag("cc_grant_${row.id}")
                        ) {
                            Text("GRANT", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Floating Avatar Over Apps", style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary)
                Switch(
                    checked = floatingAvatarEnabled,
                    onCheckedChange = onToggleFloatingAvatar,
                    modifier = Modifier.testTag("cc_floating_avatar_switch")
                )
            }

            OutlinedButton(
                onClick = {
                    val setupIntent = Intent(context, com.example.MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        putExtra(com.example.engine.UltronAssistantRoleHelper.EXTRA_OPEN_SETUP_WIZARD, true)
                    }
                    openIntent(setupIntent)
                },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("cc_open_assistant_wizard")
            ) {
                Icon(Icons.Default.Launch, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text(
                    if (com.example.engine.UltronAssistantRoleHelper.isDefaultDigitalAssistant(context)) {
                        "Manage Default Digital Assistant (Active)"
                    } else {
                        "Set Up Default Digital Assistant (Replace Gemini)"
                    },
                    style = MaterialTheme.typography.labelSmall
                )
            }

            OutlinedButton(
                onClick = { openIntent(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("cc_open_dev_options")
            ) {
                Icon(Icons.Default.Launch, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text("Open Developer Options (Enable Freeform Windows)", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
fun NotificationsCenterWindowBody(viewModel: JarvisViewModel) {
    val tokens = LocalUltronThemeTokens.current
    val notifs by viewModel.notificationsLog.collectAsStateWithLifecycle()
    val audit by viewModel.actionAuditLog.collectAsStateWithLifecycle()
    var activeTab by remember { mutableIntStateOf(0) }
    val fmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    Column(
        modifier = Modifier.fillMaxSize().padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    label = { Text("Notifications (${notifs.size})") },
                    modifier = Modifier.height(48.dp).testTag("notif_center_tab_notifs")
                )
                FilterChip(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    label = { Text("Action Audit (${audit.size})") },
                    modifier = Modifier.height(48.dp).testTag("notif_center_tab_audit")
                )
            }
            if (activeTab == 0 && notifs.isNotEmpty()) {
                IconButton(onClick = { viewModel.clearNotificationsLog() }) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = "Clear notifications", tint = UltronCrimson)
                }
            }
        }

        if (activeTab == 0) {
            if (notifs.isEmpty()) {
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.Notifications, contentDescription = null, tint = tokens.textMuted, modifier = Modifier.size(32.dp))
                    Text("No captured notifications yet.", style = MaterialTheme.typography.bodySmall, color = tokens.textMuted)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(notifs, key = { it.id }) { item ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = tokens.surfaceElevated,
                            border = BorderStroke(
                                1.dp,
                                if (item.priorityScore >= 3) UltronCrimson.copy(alpha = 0.65f) else tokens.border
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        "${item.appLabel} • ${item.category}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (item.isSensitiveOtp) JarvisAmber else tokens.primary
                                    )
                                    Text(fmt.format(Date(item.receivedAt)), style = MaterialTheme.typography.labelSmall, color = tokens.textMuted)
                                }
                                Text(item.sender, style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary)
                                Text(
                                    item.summary ?: if (item.isSensitiveOtp) "[Protected OTP Content]" else item.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        } else {
            if (audit.isEmpty()) {
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = tokens.textMuted, modifier = Modifier.size(32.dp))
                    Text("No autonomous actions recorded in this session.", style = MaterialTheme.typography.bodySmall, color = tokens.textMuted)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(audit, key = { it.id }) { entry ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = tokens.surfaceElevated,
                            border = BorderStroke(1.dp, tokens.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = if (entry.verified) "Verified" else "Unverified",
                                    tint = if (entry.verified) JarvisEmerald else JarvisAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${entry.agentCode} • ${entry.stage.name}", style = MaterialTheme.typography.labelSmall, color = tokens.primary)
                                        Text(fmt.format(Date(entry.timestampMs)), style = MaterialTheme.typography.labelSmall, color = tokens.textMuted)
                                    }
                                    Text(entry.summary, style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ShortcutsGuideWindowBody(viewModel: JarvisViewModel) {
    val tokens = LocalUltronThemeTokens.current
    val bindings by viewModel.shortcutBindings.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier.fillMaxSize().padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = tokens.surfaceElevated,
            border = BorderStroke(1.dp, tokens.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Mouse, contentDescription = null, tint = tokens.primary, modifier = Modifier.size(20.dp))
                Column {
                    Text("Mouse & Trackpad Gestures", style = MaterialTheme.typography.labelLarge, color = tokens.textPrimary)
                    Text(
                        "Right-click / long-press desktop, icons, or taskbar for context menus. Drag window title bars to reposition.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(bindings, key = { it.action.id }) { binding ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = tokens.surfaceElevated,
                    border = BorderStroke(1.dp, tokens.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(binding.action.label, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = tokens.textPrimary)
                            Text("${binding.action.category} • ${binding.customComboLabel}", style = MaterialTheme.typography.labelSmall, color = tokens.primary)
                        }
                        Switch(
                            checked = binding.enabled,
                            onCheckedChange = { enabled ->
                                val updated = bindings.map {
                                    if (it.action == binding.action) it.copy(enabled = enabled) else it
                                }
                                viewModel.updateSettings {
                                    it.copy(keyboardShortcutsJson = UltronDesktopEngine.serializeShortcutBindings(updated))
                                }
                            },
                            modifier = Modifier.testTag("shortcut_toggle_${binding.action.id}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ExternalDisplayWindowBody(viewModel: JarvisViewModel) {
    val tokens = LocalUltronThemeTokens.current
    val displays by viewModel.connectedDisplays.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val extEnabled by viewModel.extendedDisplayEnabled.collectAsStateWithLifecycle()
    val extTargetId by viewModel.extendedDisplayTargetId.collectAsStateWithLifecycle()
    var selectedDisplayId by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(Unit) {
        viewModel.refreshExternalDisplays()
    }

    val effectiveDisplay = displays.firstOrNull { it.displayId == selectedDisplayId }
        ?: displays.firstOrNull { !it.isInternal }
        ?: displays.firstOrNull()

    Column(
        modifier = Modifier.fillMaxSize().padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("CONNECTED DISPLAYS (${displays.size})", style = MaterialTheme.typography.labelSmall, color = tokens.primary)
            IconButton(onClick = { viewModel.refreshExternalDisplays() }) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh displays", tint = tokens.primary)
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(displays, key = { it.displayId }) { disp ->
                val isSelected = disp.displayId == effectiveDisplay?.displayId
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) tokens.primary.copy(alpha = 0.14f) else tokens.surfaceElevated,
                    border = BorderStroke(1.dp, if (isSelected) tokens.primary else tokens.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedDisplayId = disp.displayId }
                        .testTag("display_card_${disp.displayId}")
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Monitor, contentDescription = null, tint = if (disp.isInternal) JarvisCyan else JarvisEmerald, modifier = Modifier.size(20.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "${disp.name} ${if (disp.isInternal) "(Internal)" else "(External)"}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    "ID #${disp.displayId} • ${disp.resolutionLabel} • ${disp.refreshLabel} • ${disp.densityDpi} dpi",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.textSecondary
                                )
                            }
                        }
                        if (!disp.isInternal && disp.supportsPresentation) {
                            val activeHere = extEnabled && extTargetId == disp.displayId
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Extended ULTRON Presentation HUD", style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary)
                                Switch(
                                    checked = activeHere,
                                    onCheckedChange = { on -> viewModel.setExtendedPresentation(on, if (on) disp.displayId else null) }
                                )
                            }
                        }
                    }
                }
            }

            if (effectiveDisplay != null && installedApps.isNotEmpty()) {
                item {
                    Text(
                        "LAUNCH APP ON DISPLAY #${effectiveDisplay.displayId}",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.primary,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                items(installedApps.take(12), key = { it.packageName }) { app ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = JarvisObsidian,
                        border = BorderStroke(1.dp, tokens.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.launchAppOnExternalDisplay(app.packageName, effectiveDisplay.displayId) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(app.label, style = MaterialTheme.typography.bodySmall, color = JarvisTextPrimary)
                                Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = JarvisTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Icon(Icons.Default.Launch, contentDescription = "Launch on display", tint = tokens.primary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
