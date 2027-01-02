package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.UltronAssistantRoleHelper
import com.example.engine.UltronProactiveBriefEngine
import com.example.ui.components.UltronEmptyState
import com.example.ui.components.UltronScaleCard
import com.example.ui.components.UltronSettingsRow
import com.example.ui.components.UltronSettingsSectionHeader
import com.example.ui.components.UltronTopBar
import com.example.ui.theme.LocalUltronThemeTokens
import com.example.viewmodel.JarvisViewModel

private data class SettingsNavItem(
    val route: String,
    val section: String,
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val badge: String? = null,
    val keywords: String
)

@Composable
fun SettingsScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit,
    onOpenAssistantSetup: () -> Unit = {},
    onNavigateSystemPage: (String) -> Unit = {}
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val wakeRunning by viewModel.isWakeServiceRunning.collectAsStateWithLifecycle()
    val tokens = LocalUltronThemeTokens.current
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }

    val readiness = remember(context) { UltronAssistantRoleHelper.snapshot(context) }

    val allItems = remember(tokens.spec.name, settings.aiLanguage, settings.preferredModel, telemetry.batteryPercent, wakeRunning, readiness) {
        listOf(
            SettingsNavItem(
                route = "settings_general",
                section = "Preferences",
                icon = Icons.Default.Tune,
                title = "General",
                subtitle = "Language, theme mode, font size, sound & haptics",
                badge = settings.aiLanguage.uppercase(),
                keywords = "general language bangla english hindi font sound haptics"
            ),
            SettingsNavItem(
                route = "settings_voice",
                section = "Preferences",
                icon = Icons.Default.GraphicEq,
                title = "Voice & Speech",
                subtitle = "TTS voice, speed, pitch, wake word & mic test",
                badge = if (wakeRunning) "LIVE" else null,
                keywords = "voice speech tts speed pitch wake word mic always listen"
            ),
            SettingsNavItem(
                route = "settings_ai_models",
                section = "Intelligence",
                icon = Icons.Default.AutoAwesome,
                title = "AI Models",
                subtitle = "Gemini main, fallback, API key, temperature & latency",
                badge = settings.preferredModel.substringAfterLast('-').uppercase(),
                keywords = "ai model gemini groq fallback key temperature latency"
            ),
            SettingsNavItem(
                route = "settings_shortcuts",
                section = "Intelligence",
                icon = Icons.Default.Mic,
                title = "Shortcuts",
                subtitle = "All voice commands — search & tap to test",
                keywords = "shortcuts voice commands banglish test help"
            ),
            SettingsNavItem(
                route = "settings_permissions",
                section = "System & Device",
                icon = Icons.Default.Shield,
                title = "Permissions Center",
                subtitle = "Runtime & special permissions with one-tap grant",
                badge = "${readiness.fullReadyCount}/${readiness.fullTotalCount}",
                keywords = "permissions mic camera sms phone overlay accessibility"
            ),
            SettingsNavItem(
                route = "settings_storage",
                section = "System & Device",
                icon = Icons.Default.Storage,
                title = "Storage",
                subtitle = "Space used, cache clear, chat wipe & backup",
                keywords = "storage cache backup export import data size mb"
            ),
            SettingsNavItem(
                route = "settings_battery",
                section = "System & Device",
                icon = Icons.Default.BatteryChargingFull,
                title = "Battery & Performance",
                subtitle = "Battery %, runtime estimate, RAM & background service",
                badge = if (telemetry.batteryPercent >= 0) "${telemetry.batteryPercent}%" else null,
                keywords = "battery ram performance speed background optimization"
            ),
            SettingsNavItem(
                route = "settings_notifications",
                section = "System & Device",
                icon = Icons.Default.Notifications,
                title = "Notifications",
                subtitle = "Alert categories, quiet hours & test notification",
                keywords = "notifications quiet hours alerts brief otp"
            ),
            SettingsNavItem(
                route = "settings_accessibility",
                section = "System & Device",
                icon = Icons.Default.AccessibilityNew,
                title = "Accessibility",
                subtitle = "Service ON/OFF, screen reading & floating bubble",
                keywords = "accessibility screen read bubble overlay contrast"
            ),
            SettingsNavItem(
                route = "settings_privacy",
                section = "Privacy & Security",
                icon = Icons.Default.Security,
                title = "Privacy & Security",
                subtitle = "App lock PIN, secure vault, stored data & delete",
                badge = if (settings.appLockEnabled) "LOCKED" else null,
                keywords = "privacy security pin lock vault delete data"
            ),
            SettingsNavItem(
                route = "settings_logs",
                section = "Support & Info",
                icon = Icons.Default.BugReport,
                title = "Logs / Diagnostics",
                subtitle = "Recent command log, error log & copy button",
                keywords = "logs diagnostics errors debug copy"
            ),
            SettingsNavItem(
                route = "settings_help",
                section = "Support & Info",
                icon = Icons.AutoMirrored.Filled.HelpOutline,
                title = "Help & FAQ",
                subtitle = "10 common questions & example commands",
                keywords = "help faq questions guide how to"
            ),
            SettingsNavItem(
                route = "settings_about",
                section = "Support & Info",
                icon = Icons.Default.Info,
                title = "About",
                subtitle = "Version, build date, credits, GitHub & updates",
                keywords = "about version build github update credits"
            ),
            SettingsNavItem(
                route = "onboarding",
                section = "Support & Info",
                icon = Icons.Default.RocketLaunch,
                title = "Setup Wizard (Onboarding)",
                subtitle = "4-step guide: Language, Permissions, Theme & Test",
                keywords = "onboarding wizard setup first time start"
            )
        )
    }

    val filtered = remember(query, allItems) {
        val q = query.trim()
        if (q.isBlank()) allItems
        else allItems.filter {
            it.title.contains(q, true) || it.subtitle.contains(q, true) || it.keywords.contains(q, true)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        UltronTopBar(
            title = "Settings",
            subtitle = "Customize themes, voice, AI & system",
            onBack = onBack,
            rightIcon = Icons.Default.Palette,
            rightContentDescription = "Open Theme Studio",
            onRightClick = { onNavigateSystemPage("theme_studio") },
            rightTestTag = "settings_open_theme_studio_topbar"
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = tokens.primary) },
                placeholder = { Text("Search settings...", color = tokens.textMuted) },
                singleLine = true,
                shape = RoundedCornerShape(tokens.cornerRadius),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = tokens.primary,
                    unfocusedBorderColor = tokens.border,
                    focusedTextColor = tokens.textPrimary,
                    unfocusedTextColor = tokens.textPrimary
                ),
                modifier = Modifier.fillMaxWidth().testTag("settings_search_input")
            )

            // Featured Theme Studio Hero Card
            if (query.isBlank() || "theme studio color dark light".contains(query.trim(), true)) {
                UltronScaleCard(
                    onClick = { onNavigateSystemPage("theme_studio") },
                    borderColor = tokens.primary.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth().testTag("settings_open_theme_studio_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(tokens.primary.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Palette, null, tint = tokens.primary, modifier = Modifier.size(24.dp))
                            }
                            Column {
                                Text("Theme Studio", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                                Text(
                                    "${tokens.spec.name} • 10 presets & custom tokens",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            tokens.spec.swatchColors().forEach { sw ->
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(sw)
                                        .border(0.5.dp, tokens.textPrimary.copy(alpha = 0.25f), CircleShape)
                                )
                            }
                        }
                    }
                }
            }

            // Default Assistant Setup Card
            if (query.isBlank() || "assistant default role setup".contains(query.trim(), true)) {
                UltronSettingsRow(
                    icon = Icons.Default.Settings,
                    title = "Default Digital Assistant",
                    subtitle = if (readiness.isDefaultAssistant) "Active system assistant" else "Tap to set ULTRON as default assistant",
                    badgeText = if (readiness.isDefaultAssistant) "ACTIVE" else "SET UP",
                    badgeColor = if (readiness.isDefaultAssistant) Color(0xFF10B981) else tokens.primary,
                    onClick = onOpenAssistantSetup,
                    modifier = Modifier.testTag("settings_open_assistant_setup")
                )
            }

            // Quick Proactive Brief Toggle (preserves testTag)
            if (query.isBlank() || "proactive brief notification".contains(query.trim(), true)) {
                Surface(
                    shape = RoundedCornerShape(tokens.cornerRadius),
                    color = tokens.surface.copy(alpha = if (tokens.glassBlurEnabled) tokens.surfaceOpacity.coerceIn(0.68f, 1f) else 1f),
                    border = androidx.compose.foundation.BorderStroke(tokens.borderThickness, tokens.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Proactive Brief & Hints (max 3/day)", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = tokens.textPrimary)
                            Text("Hourly check of calendar, weather & urgent alerts", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                        }
                        Switch(
                            checked = settings.proactiveEnabled,
                            onCheckedChange = { v ->
                                viewModel.updateSettings { it.copy(proactiveEnabled = v) }
                                UltronProactiveBriefEngine.syncSchedule(context, v)
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = tokens.primary),
                            modifier = Modifier.testTag("settings_proactive_brief_switch")
                        )
                    }
                }
            }

            // All 14 System Pages grouped by section
            if (filtered.isEmpty()) {
                UltronEmptyState(
                    icon = Icons.Default.Search,
                    message = "Kono setting khuje pawa jayni.",
                    actionLabel = "Clear search",
                    onAction = { query = "" }
                )
            } else {
                val sections = filtered.groupBy { it.section }
                sections.forEach { (sectionName, items) ->
                    UltronSettingsSectionHeader(sectionName)
                    items.forEach { item ->
                        UltronSettingsRow(
                            icon = item.icon,
                            title = item.title,
                            subtitle = item.subtitle,
                            badgeText = item.badge,
                            onClick = { onNavigateSystemPage(item.route) },
                            modifier = Modifier.testTag("settings_row_${item.route}")
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}
