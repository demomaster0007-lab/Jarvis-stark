package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.ArcReactorConfig
import com.example.engine.UltronPluginRegistry
import com.example.engine.UltronUpdateInspector
import com.example.service.UltronFloatingAvatarService
import com.example.ui.components.ArcReactorStudioCard
import com.example.ui.components.HudGlassCard
import com.example.ui.components.HudSubScreenHeader
import com.example.ui.components.SectionHeaderText
import com.example.ui.components.UltronBrandEmblem
import com.example.ui.components.UltronFullLogo
import com.example.ui.components.UltronLogoState
import com.example.ui.components.UltronLogoVariant
import com.example.ui.components.UltronThemeStudioCard
import com.example.ui.theme.UltronThemeLibrary
import com.example.ui.theme.UltronThemeSpec
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisBorderBright
import com.example.ui.theme.JarvisBorderSubtle
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisGlass
import com.example.ui.theme.JarvisIce
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.UltronCrimson
import com.example.viewmodel.JarvisViewModel
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color

@Composable
fun SettingsScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit,
    onOpenAssistantSetup: () -> Unit = {}
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val voices by viewModel.availableVoices.collectAsStateWithLifecycle()
    val geminiStatus by viewModel.geminiHealthStatus.collectAsStateWithLifecycle()
    val wakeRunning by viewModel.isWakeServiceRunning.collectAsStateWithLifecycle()
    val wakeMicMonitoring by viewModel.isWakeMicMonitoring.collectAsStateWithLifecycle()
    val wakeStandbyStatus by viewModel.wakeStandbyStatus.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    var wakePhrase by remember(settings.wakeWordPhrase) { mutableStateOf(settings.wakeWordPhrase) }
    var addressTitle by remember(settings.preferredAddressTitle) { mutableStateOf(settings.preferredAddressTitle) }
    var settingsQuery by remember { mutableStateOf("") }

    fun matchesSection(vararg keywords: String): Boolean {
        val q = settingsQuery.trim().lowercase()
        return q.isBlank() || keywords.any { it.contains(q) }
    }

    val context = LocalContext.current
    val pluginRegistry = remember(context) { UltronPluginRegistry(context) }
    var plugins by remember { mutableStateOf(pluginRegistry.listPlugins()) }
    val updateInfo = remember(context) { UltronUpdateInspector.getInfo(context) }

    val customAvatarPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.updateSettings {
                it.copy(avatarStyle = "CUSTOM", customAvatarUri = uri.toString())
            }
            viewModel.showBanner("Custom avatar applied.")
        }
    }

    val showEngine = matchesSection("gemini", "model", "ai", "hydrogen", "flash", "firebase")
    val showAvatar = matchesSection("avatar", "theme", "hud", "color", "visual", "boot", "startup", "proactive", "eye", "scale", "window", "snap", "audio", "desktop")
    val showReactor = matchesSection("reactor", "arc", "glow", "particle", "overlay", "floating", "bubble", "quality", "graphics", "ultra", "battery", "studio", "avatar", "theme", "wallpaper", "material", "obsidian", "arctic", "font", "blur", "color")
    val showVoice = matchesSection("personality", "voice", "pitch", "speed", "tts", "speak", "address")
    val showWake = matchesSection("wake", "standby", "microphone", "battery", "service", "sensitivity", "barge", "privacy")
    val showPlugins = matchesSection("plugin", "extension", "module", "tool", "update", "version", "motion", "contrast")

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
    ) {
        val wideLandscape = maxWidth >= 600.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HudSubScreenHeader("AI Settings", "Neural core, avatar, HUD themes, voice & standby", onBack)

            OutlinedTextField(
                value = settingsQuery,
                onValueChange = { settingsQuery = it },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = JarvisCyan) },
                placeholder = { Text("Search settings (theme, avatar, voice, wake, model)...", color = JarvisTextMuted) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp).testTag("settings_search_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = JarvisCyan,
                    unfocusedBorderColor = JarvisBorderSubtle,
                    focusedTextColor = JarvisArcWhite,
                    unfocusedTextColor = JarvisTextPrimary
                )
            )

            // Prominent Android Default Digital Assistant Setup Wizard Entry Card
            if (matchesSection("assistant", "default", "gemini", "voice", "wake", "setup", "wizard", "permission", "battery", "realme")) {
                val assistantReadiness = remember(context) {
                    com.example.engine.UltronAssistantRoleHelper.snapshot(context)
                }
                HudGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                        .clickable { onOpenAssistantSetup() }
                        .testTag("settings_open_assistant_setup")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "DEFAULT DIGITAL ASSISTANT SETUP",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (assistantReadiness.isDefaultAssistant) JarvisEmerald else JarvisCyan
                            )
                            Text(
                                if (assistantReadiness.isDefaultAssistant) {
                                    "ULTRON is set as your Android Digital Assistant (${assistantReadiness.fullReadyCount}/${assistantReadiness.fullTotalCount} ready)"
                                } else {
                                    "Make ULTRON your system default assistant instead of Google Gemini/Assistant"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = JarvisTextPrimary
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = (if (assistantReadiness.isDefaultAssistant) JarvisEmerald else JarvisCyan).copy(alpha = 0.20f),
                            border = BorderStroke(1.dp, if (assistantReadiness.isDefaultAssistant) JarvisEmerald else JarvisCyan),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    if (assistantReadiness.isDefaultAssistant) "MANAGE" else "SET UP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = JarvisArcWhite
                                )
                            }
                        }
                    }
                }
            }

            @Composable
            fun EngineSection(modifier: Modifier = Modifier) {
                Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeaderText("Gemini AI Engine", Modifier.padding(horizontal = 4.dp))
                    HudGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        Text("STATUS: $geminiStatus", style = MaterialTheme.typography.labelSmall, color = JarvisEmerald)
                        Spacer(Modifier.height(8.dp))
                        Text("PRIMARY MODEL", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                "gemini-4-hydrogen" to "HYDROGEN",
                                "gemini-3.5-flash-lite" to "FLASH LITE",
                                "gemini-3.8-flash" to "FLASH 3.8"
                            ).forEach { (modelId, label) ->
                                val active = settings.preferredModel == modelId
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clickable { viewModel.updateSettings { it.copy(preferredModel = modelId) } },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (active) JarvisCyan.copy(alpha = 0.2f) else JarvisGlass,
                                    border = BorderStroke(1.dp, if (active) JarvisBorderBright else JarvisBorderSubtle)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) JarvisArcWhite else JarvisTextSecondary)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clickable { viewModel.testGeminiConnection() }
                                .testTag("settings_test_ai_btn"),
                            shape = RoundedCornerShape(10.dp),
                            color = JarvisCyan.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, JarvisBorderBright)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("VERIFY FIREBASE AI LOGIC LINK", style = MaterialTheme.typography.labelMedium, color = JarvisArcWhite)
                            }
                        }
                    }
                }
            }

            @Composable
            fun AvatarSection(modifier: Modifier = Modifier) {
                Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeaderText("Avatar Studio, Themes & Desktop", Modifier.padding(horizontal = 4.dp))
                    HudGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        Text("AVATAR COLLECTION (7 MODES)", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "AVATAR_ULTRON_3D" to "ULTRON 3D",
                                "AVATAR_ANDROID" to "ANDROID",
                                "AVATAR_HOLO" to "HOLO WIRE",
                                "AVATAR_MALE" to "MASCULINE",
                                "AVATAR_FEMALE" to "FEMININE",
                                "CORE" to "3D + CORE",
                                "CUSTOM" to "CUSTOM PHOTO"
                            ).forEach { (styleId, label) ->
                                val active = settings.avatarStyle == styleId
                                Surface(
                                    modifier = Modifier
                                        .widthIn(min = 92.dp)
                                        .height(48.dp)
                                        .clickable {
                                            if (styleId == "CUSTOM" && settings.customAvatarUri.isBlank()) {
                                                customAvatarPicker.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            } else {
                                                viewModel.updateSettings { it.copy(avatarStyle = styleId) }
                                            }
                                        }
                                        .testTag("avatar_style_${styleId.lowercase()}"),
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (active) JarvisCyan.copy(alpha = 0.24f) else JarvisGlass,
                                    border = BorderStroke(1.dp, if (active) JarvisBorderBright else JarvisBorderSubtle)
                                ) {
                                    Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                                        Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) JarvisArcWhite else JarvisTextSecondary)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clickable {
                                    customAvatarPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                .testTag("pick_custom_avatar_btn"),
                            shape = RoundedCornerShape(8.dp),
                            color = JarvisGlass,
                            border = BorderStroke(1.dp, JarvisBorderSubtle)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    if (settings.customAvatarUri.isBlank()) "PICK CUSTOM AVATAR PHOTO (PHOTO PICKER)" else "REPLACE CUSTOM AVATAR PHOTO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = JarvisIce
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("AVATAR EYE OPTICS COLOR", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("CYAN", "CRIMSON", "EMERALD", "AMBER", "ICE", "PURPLE").forEach { c ->
                                val active = settings.avatarEyeColor.equals(c, ignoreCase = true)
                                Surface(
                                    modifier = Modifier
                                        .widthIn(min = 76.dp)
                                        .height(48.dp)
                                        .clickable { viewModel.updateSettings { it.copy(avatarEyeColor = c) } }
                                        .testTag("eye_color_${c.lowercase()}"),
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (active) JarvisCyan.copy(alpha = 0.22f) else JarvisGlass,
                                    border = BorderStroke(1.dp, if (active) JarvisBorderBright else JarvisBorderSubtle)
                                ) {
                                    Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                                        Text(c, style = MaterialTheme.typography.labelSmall, color = if (active) JarvisArcWhite else JarvisTextSecondary)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("AVATAR SCALE • ${(settings.avatarScale * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
                        Slider(
                            value = settings.avatarScale,
                            onValueChange = { v -> viewModel.updateSettings { it.copy(avatarScale = v) } },
                            valueRange = 0.75f..1.25f,
                            colors = SliderDefaults.colors(thumbColor = JarvisCyan, activeTrackColor = JarvisCyan)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text("HUD COLOR SCHEME (10 THEMES)", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "CYAN" to "ULTRON",
                                "JARVIS_BLUE" to "JARVIS BLUE",
                                "IRON_GOLD" to "IRON GOLD",
                                "CYBERPUNK" to "CYBERPUNK",
                                "TITANIUM" to "TITANIUM",
                                "HOLO_SILVER" to "SILVER",
                                "MINIMAL_HUD" to "MINIMAL",
                                "CRIMSON" to "CRIMSON",
                                "AMBER" to "AMBER",
                                "EMERALD" to "EMERALD"
                            ).forEach { (themeId, label) ->
                                val active = settings.hudTheme == themeId
                                Surface(
                                    modifier = Modifier
                                        .widthIn(min = 84.dp)
                                        .height(48.dp)
                                        .clickable { viewModel.updateSettings { it.copy(hudTheme = themeId) } }
                                        .testTag("hud_theme_${themeId.lowercase()}"),
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (active) JarvisCyan.copy(alpha = 0.22f) else JarvisGlass,
                                    border = BorderStroke(1.dp, if (active) JarvisBorderBright else JarvisBorderSubtle)
                                ) {
                                    Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                                        Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) JarvisArcWhite else JarvisTextSecondary)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("DESKTOP WINDOW & MEDIA BEHAVIOR", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Edge Auto-Snap When Dragging", style = MaterialTheme.typography.bodyMedium, color = JarvisTextPrimary)
                                Text("Off = free placement in any corner", style = MaterialTheme.typography.bodySmall, color = JarvisTextMuted)
                            }
                            Switch(
                                checked = settings.autoSnapEnabled,
                                onCheckedChange = { v -> viewModel.updateSettings { it.copy(autoSnapEnabled = v) } },
                                colors = SwitchDefaults.colors(checkedThumbColor = JarvisArcWhite, checkedTrackColor = JarvisCyan)
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Background Audio on Minimize (-)", style = MaterialTheme.typography.bodyMedium, color = JarvisTextPrimary)
                                Text("Keep playing music when minimized", style = MaterialTheme.typography.bodySmall, color = JarvisTextMuted)
                            }
                            Switch(
                                checked = settings.backgroundPlaybackOnMinimize,
                                onCheckedChange = { v -> viewModel.updateSettings { it.copy(backgroundPlaybackOnMinimize = v) } },
                                colors = SwitchDefaults.colors(checkedThumbColor = JarvisArcWhite, checkedTrackColor = JarvisEmerald)
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Keep Audio on Close (X)", style = MaterialTheme.typography.bodyMedium, color = JarvisTextPrimary)
                                Text("Off = X stops & releases audio immediately", style = MaterialTheme.typography.bodySmall, color = JarvisTextMuted)
                            }
                            Switch(
                                checked = settings.keepAudioOnClose,
                                onCheckedChange = { v -> viewModel.updateSettings { it.copy(keepAudioOnClose = v) } },
                                colors = SwitchDefaults.colors(checkedThumbColor = JarvisArcWhite, checkedTrackColor = JarvisAmber)
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Window Motion Animations", style = MaterialTheme.typography.bodyMedium, color = JarvisTextPrimary, modifier = Modifier.weight(1f))
                            Switch(
                                checked = settings.windowAnimationsEnabled,
                                onCheckedChange = { v -> viewModel.updateSettings { it.copy(windowAnimationsEnabled = v) } },
                                colors = SwitchDefaults.colors(checkedThumbColor = JarvisArcWhite, checkedTrackColor = JarvisCyan)
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Cinematic Boot Sequence", style = MaterialTheme.typography.bodyMedium, color = JarvisTextPrimary, modifier = Modifier.weight(1f))
                            Switch(
                                checked = settings.cinematicStartup,
                                onCheckedChange = { v -> viewModel.updateSettings { it.copy(cinematicStartup = v) } },
                                colors = SwitchDefaults.colors(checkedThumbColor = JarvisArcWhite, checkedTrackColor = JarvisCyan)
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Proactive Task & Crash Hints", style = MaterialTheme.typography.bodyMedium, color = JarvisTextPrimary, modifier = Modifier.weight(1f))
                            Switch(
                                checked = settings.proactiveEnabled,
                                onCheckedChange = { v -> viewModel.updateSettings { it.copy(proactiveEnabled = v) } },
                                colors = SwitchDefaults.colors(checkedThumbColor = JarvisArcWhite, checkedTrackColor = JarvisEmerald)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("DESKTOP ENVIRONMENT PERSONALIZATION", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Boot Directly into Desktop OS", style = MaterialTheme.typography.bodyMedium, color = JarvisTextPrimary)
                                Text("Launch Windows-style desktop on app startup", style = MaterialTheme.typography.bodySmall, color = JarvisTextMuted)
                            }
                            Switch(
                                checked = settings.bootIntoDesktop,
                                onCheckedChange = { v -> viewModel.updateSettings { it.copy(bootIntoDesktop = v) } },
                                colors = SwitchDefaults.colors(checkedThumbColor = JarvisArcWhite, checkedTrackColor = JarvisCyan)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("TASKBAR DOCK POSITION", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("BOTTOM", "TOP", "LEFT", "RIGHT").forEach { pos ->
                                val active = settings.taskbarPosition.equals(pos, ignoreCase = true)
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clickable { viewModel.updateSettings { it.copy(taskbarPosition = pos) } },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (active) JarvisCyan.copy(alpha = 0.22f) else JarvisGlass,
                                    border = BorderStroke(1.dp, if (active) JarvisCyan else JarvisBorderSubtle)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(pos, style = MaterialTheme.typography.labelSmall, color = if (active) JarvisArcWhite else JarvisTextSecondary)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("DESKTOP ICON SIZE", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("SMALL", "MEDIUM", "LARGE").forEach { sz ->
                                val active = settings.desktopIconSize.equals(sz, ignoreCase = true)
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clickable { viewModel.updateSettings { it.copy(desktopIconSize = sz) } },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (active) JarvisEmerald.copy(alpha = 0.22f) else JarvisGlass,
                                    border = BorderStroke(1.dp, if (active) JarvisEmerald else JarvisBorderSubtle)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(sz, style = MaterialTheme.typography.labelSmall, color = if (active) JarvisArcWhite else JarvisTextSecondary)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("DESKTOP FONT PRESET", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "ULTRON_SCIFI" to "ULTRON Sci-Fi",
                                "FLUENT_INTER" to "Fluent Inter",
                                "GEOMETRIC_JAKARTA" to "Jakarta",
                                "MONO_DEV" to "JetBrains Mono"
                            ).forEach { (fontKey, fontLabel) ->
                                val active = settings.desktopFontId == fontKey
                                Surface(
                                    modifier = Modifier
                                        .height(48.dp)
                                        .clickable { viewModel.updateSettings { it.copy(desktopFontId = fontKey) } },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (active) JarvisCyan.copy(alpha = 0.22f) else JarvisGlass,
                                    border = BorderStroke(1.dp, if (active) JarvisCyan else JarvisBorderSubtle)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                                        Text(fontLabel, style = MaterialTheme.typography.labelSmall, color = if (active) JarvisArcWhite else JarvisTextSecondary)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("FULL", "BALANCED", "MINIMAL").forEach { mode ->
                                val active = settings.visualEffects == mode
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clickable { viewModel.updateSettings { it.copy(visualEffects = mode) } },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (active) JarvisCyan.copy(alpha = 0.2f) else JarvisGlass,
                                    border = BorderStroke(1.dp, if (active) JarvisBorderBright else JarvisBorderSubtle)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(mode, style = MaterialTheme.typography.labelSmall, color = if (active) JarvisArcWhite else JarvisTextSecondary)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            @Composable
            fun VoiceSection(modifier: Modifier = Modifier) {
                Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeaderText("Personality & Voice", Modifier.padding(horizontal = 4.dp))
                    HudGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = addressTitle,
                                onValueChange = { addressTitle = it },
                                label = { Text("Address You As") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                modifier = Modifier.height(48.dp).clickable {
                                    viewModel.updateSettings { it.copy(preferredAddressTitle = addressTitle.ifBlank { "sir" }) }
                                    viewModel.showBanner("Greeting title saved.")
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = JarvisCyan.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, JarvisBorderBright)
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                                    Text("SAVE", style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Auto-Speak AI Responses", style = MaterialTheme.typography.bodyMedium, color = JarvisTextPrimary, modifier = Modifier.weight(1f))
                            Switch(
                                checked = settings.autoSpeakReplies,
                                onCheckedChange = { v -> viewModel.updateSettings { it.copy(autoSpeakReplies = v) } },
                                colors = SwitchDefaults.colors(checkedThumbColor = JarvisArcWhite, checkedTrackColor = JarvisCyan)
                            )
                        }

                        Text("VOICE PITCH (Calm Studio Default) • ${"%.2f".format(settings.speechPitch)}", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
                        Slider(
                            value = settings.speechPitch,
                            onValueChange = { v -> viewModel.updateSettings { it.copy(speechPitch = v) } },
                            valueRange = 0.65f..1.25f,
                            colors = SliderDefaults.colors(thumbColor = JarvisCyan, activeTrackColor = JarvisCyan)
                        )

                        Text("SPEAKING RATE • ${"%.2f".format(settings.speechSpeed)}x", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
                        Slider(
                            value = settings.speechSpeed,
                            onValueChange = { v -> viewModel.updateSettings { it.copy(speechSpeed = v) } },
                            valueRange = 0.65f..1.5f,
                            colors = SliderDefaults.colors(thumbColor = JarvisIce, activeTrackColor = JarvisIce)
                        )

                        if (voices.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text("INSTALLED VOICES (${voices.size})", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
                            Spacer(Modifier.height(6.dp))
                            voices.take(6).forEach { v ->
                                val active = settings.selectedVoiceName == v.name
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .padding(vertical = 3.dp)
                                        .clickable {
                                            viewModel.updateSettings { it.copy(selectedVoiceName = v.name, voiceLanguage = v.localeTag) }
                                        },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (active) JarvisEmerald.copy(alpha = 0.16f) else JarvisGlass,
                                    border = BorderStroke(1.dp, if (active) JarvisEmerald else JarvisBorderSubtle)
                                ) {
                                    Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                        Text(
                                            v.label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (active) JarvisEmerald else JarvisTextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            @Composable
            fun WakeSection(modifier: Modifier = Modifier) {
                Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeaderText("Wake-Word Standby Service", Modifier.padding(horizontal = 4.dp))
                    HudGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp), borderColor = JarvisAmber.copy(alpha = 0.5f)) {
                        Text(
                            "Android 15 restricts silent background hotword listening to system/privileged DSP apps. Enabling standby runs a transparent Foreground Microphone Service with a persistent notification and instant Mute.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = JarvisTextSecondary
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "STANDBY: $wakeStandbyStatus",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (wakeMicMonitoring) JarvisEmerald else JarvisIce
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = wakePhrase,
                            onValueChange = { wakePhrase = it },
                            label = { Text("Primary Wake Phrase") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("LISTENING MODE", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                "SCREEN_ON" to "SCREEN ON",
                                "ALWAYS" to "SCREEN OFF*",
                                "CHARGING" to "CHARGING",
                                "MANUAL_PRIVACY" to "PRIVACY"
                            ).forEach { (modeId, label) ->
                                val active = settings.wakeListeningMode == modeId
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clickable {
                                            viewModel.updateSettings {
                                                it.copy(
                                                    wakeListeningMode = modeId,
                                                    wakePrivacyMuted = modeId == "MANUAL_PRIVACY"
                                                )
                                            }
                                            if (modeId != "MANUAL_PRIVACY") {
                                                viewModel.autoArmStandbyIfEligible()
                                            }
                                        }
                                        .testTag("wake_mode_${modeId.lowercase()}"),
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (active) JarvisAmber.copy(alpha = 0.22f) else JarvisGlass,
                                    border = BorderStroke(1.dp, if (active) JarvisAmber else JarvisBorderSubtle)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) JarvisArcWhite else JarvisTextSecondary)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "*OEM Doze/mic policies on Android 14/15 may suspend screen-off audio capture while locked unless Unrestricted Battery is granted.",
                            style = MaterialTheme.typography.bodySmall,
                            color = JarvisTextMuted
                        )
                        Spacer(Modifier.height(6.dp))
                        Text("WAKE SENSITIVITY • ${(settings.wakeSensitivity * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
                        Slider(
                            value = settings.wakeSensitivity,
                            onValueChange = { v -> viewModel.updateSettings { it.copy(wakeSensitivity = v) } },
                            valueRange = 0.3f..1.0f,
                            colors = SliderDefaults.colors(thumbColor = JarvisAmber, activeTrackColor = JarvisAmber)
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Foreground Standby Mode", style = MaterialTheme.typography.titleMedium, color = JarvisArcWhite)
                                Text(if (wakeRunning) "Service active" else "Service paused", style = MaterialTheme.typography.labelSmall, color = if (wakeRunning) JarvisEmerald else JarvisTextMuted)
                            }
                            Switch(
                                checked = wakeRunning,
                                onCheckedChange = { enabled ->
                                    viewModel.updateSettings { it.copy(wakeWordPhrase = wakePhrase.ifBlank { "Hey Ultron" }) }
                                    viewModel.setWakeServiceEnabled(enabled)
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = JarvisArcWhite, checkedTrackColor = JarvisAmber)
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Instant Privacy Mute", style = MaterialTheme.typography.bodyMedium, color = JarvisTextPrimary)
                                Text("Pause wake mic immediately without disabling standby", style = MaterialTheme.typography.bodySmall, color = JarvisTextMuted)
                            }
                            Switch(
                                checked = settings.wakePrivacyMuted,
                                onCheckedChange = { muted ->
                                    if (muted != settings.wakePrivacyMuted) viewModel.toggleWakePrivacyMute()
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = JarvisArcWhite, checkedTrackColor = JarvisAmber)
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Voice Interruption (Barge-In)", style = MaterialTheme.typography.bodyMedium, color = JarvisTextPrimary)
                                Text("Interrupt Ultron TTS immediately when you speak", style = MaterialTheme.typography.bodySmall, color = JarvisTextMuted)
                            }
                            Switch(
                                checked = settings.bargeInEnabled,
                                onCheckedChange = { v -> viewModel.updateSettings { it.copy(bargeInEnabled = v) } },
                                colors = SwitchDefaults.colors(checkedThumbColor = JarvisArcWhite, checkedTrackColor = JarvisEmerald)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = (if (telemetry.isBatteryOptimizationIgnored) "Battery Unrestricted • " else "Battery Optimized • ") + "Boot Recovery Notification Ready",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (telemetry.isBatteryOptimizationIgnored) JarvisEmerald else JarvisAmber
                        )
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth().height(48.dp).clickable {
                                viewModel.appLauncher.openSystemSettings(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                            }.testTag("settings_battery_opt_btn"),
                            shape = RoundedCornerShape(10.dp),
                            color = JarvisGlass,
                            border = BorderStroke(1.dp, JarvisBorderSubtle)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    if (telemetry.isBatteryOptimizationIgnored) "BATTERY OPTIMIZATION (UNRESTRICTED)" else "GRANT UNRESTRICTED BATTERY",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = JarvisIce
                                )
                            }
                        }
                    }
                }
            }

            @Composable
            fun PluginsAndUpdatesSection(modifier: Modifier = Modifier) {
                Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeaderText("Motion, Accessibility & Brand Identity", Modifier.padding(horizontal = 4.dp))
                    HudGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        Text("ANIMATION INTENSITY", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("MINIMAL", "BALANCED", "CINEMATIC").forEach { mode ->
                                val active = settings.animationIntensity.equals(mode, ignoreCase = true)
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clickable { viewModel.updateSettings { it.copy(animationIntensity = mode) } }
                                        .testTag("anim_intensity_${mode.lowercase()}"),
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (active) JarvisCyan.copy(alpha = 0.22f) else JarvisGlass,
                                    border = BorderStroke(1.dp, if (active) JarvisCyan else JarvisBorderSubtle)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(mode, style = MaterialTheme.typography.labelSmall, color = if (active) JarvisArcWhite else JarvisTextSecondary)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Reduced Motion Mode", style = MaterialTheme.typography.bodyMedium, color = JarvisTextPrimary)
                                Text("Disables ambient loops, scanning lines & reveal intro", style = MaterialTheme.typography.bodySmall, color = JarvisTextMuted)
                            }
                            Switch(
                                checked = settings.reducedMotion,
                                onCheckedChange = { v -> viewModel.updateSettings { it.copy(reducedMotion = v) } },
                                colors = SwitchDefaults.colors(checkedThumbColor = JarvisArcWhite, checkedTrackColor = JarvisCyan),
                                modifier = Modifier.testTag("settings_reduced_motion_switch")
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("High Contrast Mode", style = MaterialTheme.typography.bodyMedium, color = JarvisTextPrimary)
                                Text("Sharper borders and boosted label legibility", style = MaterialTheme.typography.bodySmall, color = JarvisTextMuted)
                            }
                            Switch(
                                checked = settings.highContrastMode,
                                onCheckedChange = { v -> viewModel.updateSettings { it.copy(highContrastMode = v) } },
                                colors = SwitchDefaults.colors(checkedThumbColor = JarvisArcWhite, checkedTrackColor = JarvisEmerald)
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Optional Interface Sound Effects", style = MaterialTheme.typography.bodyMedium, color = JarvisTextPrimary)
                                Text("Subtle tactile audio cue preference", style = MaterialTheme.typography.bodySmall, color = JarvisTextMuted)
                            }
                            Switch(
                                checked = settings.soundEffectsEnabled,
                                onCheckedChange = { v -> viewModel.updateSettings { it.copy(soundEffectsEnabled = v) } },
                                colors = SwitchDefaults.colors(checkedThumbColor = JarvisArcWhite, checkedTrackColor = JarvisCyan)
                            )
                        }
                        Text("UI SCALE PREFERENCE • ${(settings.uiScale * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
                        Slider(
                            value = settings.uiScale,
                            onValueChange = { v -> viewModel.updateSettings { it.copy(uiScale = v.coerceIn(0.85f, 1.20f)) } },
                            valueRange = 0.85f..1.20f,
                            colors = SliderDefaults.colors(thumbColor = JarvisCyan, activeTrackColor = JarvisCyan)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text("OFFICIAL ULTRON AI BRAND ASSETS", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF030C13),
                                border = BorderStroke(1.dp, JarvisBorderBright)
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    UltronBrandEmblem(size = 48.dp, useStudioRender = true)
                                    Text("STUDIO ICON", style = MaterialTheme.typography.labelSmall, color = JarvisIce)
                                }
                            }
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF070D16),
                                border = BorderStroke(1.dp, JarvisBorderSubtle)
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    UltronBrandEmblem(size = 48.dp, state = UltronLogoState.EXECUTING, variant = UltronLogoVariant.DARK)
                                    Text("DARK VECTOR", style = MaterialTheme.typography.labelSmall, color = JarvisIce)
                                }
                            }
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFEDF2F7),
                                border = BorderStroke(1.dp, JarvisBorderSubtle)
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    UltronBrandEmblem(size = 48.dp, variant = UltronLogoVariant.LIGHT)
                                    Text("LIGHT MODE", style = MaterialTheme.typography.labelSmall, color = Color(0xFF1A2533))
                                }
                            }
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF0C121B),
                                border = BorderStroke(1.dp, JarvisBorderSubtle)
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    UltronBrandEmblem(size = 48.dp, variant = UltronLogoVariant.MONOCHROME, primaryColor = JarvisArcWhite)
                                    Text("MONOCHROME", style = MaterialTheme.typography.labelSmall, color = JarvisIce)
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        UltronFullLogo(
                            emblemSize = 34.dp,
                            fontSize = 20.sp,
                            subtitle = "v${updateInfo.versionName} (Build ${updateInfo.versionCode}) • Room v${updateInfo.roomSchemaVersion} • SDK ${updateInfo.minSdk}–${updateInfo.targetSdk}",
                            state = UltronLogoState.IDLE
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(updateInfo.updatePolicyNote, style = MaterialTheme.typography.bodySmall, color = JarvisTextMuted)
                        Spacer(Modifier.height(8.dp))
                        Text("EXTENSION MODULES (${plugins.count { it.enabled }}/${plugins.size} ENABLED)", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                        Spacer(Modifier.height(4.dp))
                        plugins.forEach { plugin ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${plugin.name} (${plugin.category})", style = MaterialTheme.typography.bodySmall, color = JarvisArcWhite)
                                    Text("${plugin.description} • ${plugin.requiredPermission}", style = MaterialTheme.typography.labelSmall, color = JarvisTextMuted)
                                }
                                Switch(
                                    checked = plugin.enabled,
                                    onCheckedChange = { enabled ->
                                        pluginRegistry.setPluginEnabled(plugin.id, enabled)
                                        plugins = pluginRegistry.listPlugins()
                                    },
                                    colors = SwitchDefaults.colors(checkedThumbColor = JarvisArcWhite, checkedTrackColor = JarvisCyan)
                                )
                            }
                        }
                    }
                }
            }

            @Composable
            fun ReactorAndOverlaySection(modifier: Modifier = Modifier) {
                val activeReactor = remember(settings.arcReactorConfigJson) {
                    ArcReactorConfig.deserialize(settings.arcReactorConfigJson)
                }
                val savedReactorPresets = remember(settings.arcReactorPresetsJson) {
                    ArcReactorConfig.deserializePresetList(settings.arcReactorPresetsJson)
                }
                val canOverlay = UltronFloatingAvatarService.canOverlay(context)
                val currentQuality = when {
                    settings.visualEffects == "FULL" && settings.animationIntensity == "CINEMATIC" -> "ULTRA"
                    settings.visualEffects == "FULL" -> "HIGH"
                    settings.visualEffects == "MINIMAL" -> "BATTERY_SAVER"
                    else -> "BALANCED"
                }

                val customThemesList = remember(settings.customThemesJson) {
                    UltronThemeSpec.deserializeList(settings.customThemesJson)
                }
                val activeThemeSpec = remember(settings.hudTheme, settings.activeThemeJson, customThemesList) {
                    if (settings.activeThemeJson.isNotBlank()) {
                        UltronThemeSpec.deserialize(settings.activeThemeJson, UltronThemeLibrary.resolveById(settings.hudTheme, customThemesList))
                    } else {
                        UltronThemeLibrary.resolveById(settings.hudTheme, customThemesList)
                    }
                }
                val recentThemeIds = remember(settings.recentThemeIds) {
                    settings.recentThemeIds.split(",").filter { it.isNotBlank() }
                }

                Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeaderText("Theme Studio, Arc Reactor & 3D Quality", Modifier.padding(horizontal = 4.dp))
                    UltronThemeStudioCard(
                        activeTheme = activeThemeSpec,
                        customThemes = customThemesList,
                        favoriteIds = settings.favoriteThemeIds,
                        recentIds = recentThemeIds,
                        syncAvatar = settings.themeSyncAvatar,
                        syncReactor = settings.themeSyncReactor,
                        onApplyTheme = { viewModel.applyTheme(it) },
                        onSaveCustomTheme = { viewModel.saveCustomTheme(it) },
                        onDuplicateTheme = { viewModel.duplicateTheme(it) },
                        onRenameCustomTheme = { id, name -> viewModel.renameCustomTheme(id, name) },
                        onDeleteCustomTheme = { viewModel.deleteCustomTheme(it) },
                        onToggleFavorite = { viewModel.toggleFavoriteTheme(it) },
                        onImportJson = { viewModel.importThemeJson(it) },
                        onExportJson = { viewModel.exportActiveThemeJson() },
                        onResetDefault = { viewModel.resetThemeToDefault() },
                        onSetSyncAvatar = { viewModel.setThemeAvatarSync(it) },
                        onSetSyncReactor = { viewModel.setThemeReactorSync(it) },
                        onStatusMessage = { viewModel.showBanner(it) },
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    ArcReactorStudioCard(
                        currentConfig = activeReactor,
                        savedPresets = savedReactorPresets,
                        onApply = { viewModel.applyArcReactorConfig(it) },
                        onSavePreset = { viewModel.saveArcReactorPreset(it) },
                        onDeletePreset = { viewModel.deleteArcReactorPreset(it) },
                        onRestoreDefault = { viewModel.restoreDefaultArcReactor() },
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )

                    HudGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        Text("GRAPHICS QUALITY TIER", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                        Text(
                            "Controls particle density, specular sheen, lens flare, and animation budget for smooth 60–120Hz output.",
                            style = MaterialTheme.typography.bodySmall,
                            color = JarvisTextMuted
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                "ULTRA" to "ULTRA",
                                "HIGH" to "HIGH",
                                "BALANCED" to "BALANCED",
                                "BATTERY_SAVER" to "SAVER"
                            ).forEach { (tier, label) ->
                                val active = currentQuality == tier
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clickable {
                                            when (tier) {
                                                "ULTRA" -> viewModel.updateSettings { it.copy(visualEffects = "FULL", animationIntensity = "CINEMATIC", reducedMotion = false) }
                                                "HIGH" -> viewModel.updateSettings { it.copy(visualEffects = "FULL", animationIntensity = "BALANCED", reducedMotion = false) }
                                                "BALANCED" -> viewModel.updateSettings { it.copy(visualEffects = "BALANCED", animationIntensity = "BALANCED") }
                                                else -> viewModel.updateSettings { it.copy(visualEffects = "MINIMAL", animationIntensity = "MINIMAL") }
                                            }
                                            viewModel.showBanner("Graphics tier set to $label.")
                                        }
                                        .testTag("graphics_tier_${tier.lowercase()}"),
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (active) JarvisCyan.copy(alpha = 0.22f) else JarvisGlass,
                                    border = BorderStroke(1.dp, if (active) JarvisCyan else JarvisBorderSubtle)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) JarvisArcWhite else JarvisTextSecondary)
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Floating Avatar Overlay Bubble", style = MaterialTheme.typography.bodyMedium, color = JarvisTextPrimary)
                                Text(
                                    if (canOverlay) "Optional draggable bubble over other apps (SYSTEM_ALERT_WINDOW granted)."
                                    else "Requires Android 'Display over other apps' permission before enabling.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (canOverlay) JarvisEmerald else JarvisAmber
                                )
                            }
                            Switch(
                                checked = settings.floatingAvatarEnabled && canOverlay,
                                onCheckedChange = { enabled ->
                                    if (enabled && !UltronFloatingAvatarService.canOverlay(context)) {
                                        viewModel.showBanner("Grant 'Display over other apps' first.")
                                        runCatching {
                                            val intent = Intent(
                                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                                Uri.parse("package:${context.packageName}")
                                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            context.startActivity(intent)
                                        }
                                    } else {
                                        viewModel.setFloatingAvatarEnabled(enabled)
                                    }
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = JarvisArcWhite, checkedTrackColor = JarvisEmerald),
                                modifier = Modifier.testTag("settings_floating_avatar_switch")
                            )
                        }
                        if (!canOverlay) {
                            Spacer(Modifier.height(6.dp))
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clickable {
                                        runCatching {
                                            val intent = Intent(
                                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                                Uri.parse("package:${context.packageName}")
                                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            context.startActivity(intent)
                                        }
                                    }
                                    .testTag("settings_grant_overlay_btn"),
                                shape = RoundedCornerShape(10.dp),
                                color = JarvisAmber.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, JarvisAmber)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("GRANT OVERLAY PERMISSION", style = MaterialTheme.typography.labelSmall, color = JarvisAmber)
                                }
                            }
                        }
                    }
                }
            }

            if (wideLandscape) {
                if (showEngine || showAvatar) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (showEngine) EngineSection(Modifier.weight(1f))
                        if (showAvatar) AvatarSection(Modifier.weight(1f))
                        if (showEngine xor showAvatar) Spacer(Modifier.weight(1f))
                    }
                }
                if (showReactor) ReactorAndOverlaySection(Modifier.fillMaxWidth())
                if (showVoice || showWake) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (showVoice) VoiceSection(Modifier.weight(1f))
                        if (showWake) WakeSection(Modifier.weight(1f))
                        if (showVoice xor showWake) Spacer(Modifier.weight(1f))
                    }
                }
                if (showPlugins) PluginsAndUpdatesSection(Modifier.fillMaxWidth())
            } else {
                if (showEngine) EngineSection(Modifier.fillMaxWidth())
                if (showAvatar) AvatarSection(Modifier.fillMaxWidth())
                if (showReactor) ReactorAndOverlaySection(Modifier.fillMaxWidth())
                if (showVoice) VoiceSection(Modifier.fillMaxWidth())
                if (showWake) WakeSection(Modifier.fillMaxWidth())
                if (showPlugins) PluginsAndUpdatesSection(Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
