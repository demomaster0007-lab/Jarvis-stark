package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoMode
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisElectricBlue
import com.example.ui.theme.LocalUltronThemeTokens

data class DeckDestination(
    val route: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color
)

@Composable
fun CommandDeckScreen(onNavigate: (String) -> Unit) {
    val tokens = LocalUltronThemeTokens.current
    val modules = listOf(
        DeckDestination("social_manager", "Social Manager", "Viral FB/IG/YT/X posts, checklist & reach stats", Icons.Default.AutoAwesome, tokens.primary),
        DeckDestination("quick_tools", "Quick Tools Hub", "Pomodoro, breathing, password, grocery & 20 prompts", Icons.Default.Build, tokens.success),
        DeckDestination("music_studio", "AI Music Studio", "Compose original BN/HI/EN tracks & play instantly", Icons.Default.LibraryMusic, tokens.success),
        DeckDestination("media_player", "Music & Library", "Background player, 5-band EQ & WAV trim", Icons.Default.MusicNote, tokens.primary),
        DeckDestination("video_player", "Video Theater", "Floating video, SRT subtitles & MP4 clip trim", Icons.Default.SmartDisplay, tokens.error),
        DeckDestination("universal_search", "AI Search & Research", "Web, local notes/logs search & fact briefs", Icons.Default.Search, JarvisAmber),
        DeckDestination("web_browser", "ULTRON Browser", "Multi-tab WebView browser, bookmarks & history", Icons.Default.Public, JarvisElectricBlue),
        DeckDestination("knowledge_base", "Knowledge Base", "Folders, tags, PDF/TXT import & cited AI Q&A", Icons.AutoMirrored.Filled.MenuBook, tokens.primary),
        DeckDestination("creative_studio", "Creative Studio", "Gemini artwork, HTML slide decks, SRT & SVG", Icons.Default.AutoAwesome, tokens.warning),
        DeckDestination("communication_hub", "Comm & Mail Hub", "Draft emails, tone rewrite, thread & scam scan", Icons.Default.Mail, tokens.success),
        DeckDestination("task_manager", "Agents & Tasks", "9 AI agents, replan while paused & scheduling", Icons.Default.Hub, tokens.error),
        DeckDestination("file_manager", "File Core", "SAF browser, Vault, PDF viewer & duplicates", Icons.Default.FolderOpen, tokens.primary),
        DeckDestination("desktop_workspace", "Desktop OS", "Multi-workspace floating windows & QR clipboard", Icons.Default.DesktopWindows, JarvisElectricBlue),
        DeckDestination("developer_studio", "Dev Studio", "Syntax preview, code search, JSON & API tester", Icons.Default.Code, tokens.success),
        DeckDestination("diagnostics", "Diagnostics", "Token usage, latency, AES-GCM & CSV backup", Icons.Default.BugReport, tokens.warning),
        DeckDestination("device_control", "Device Control", "Torch, volume, brightness, media, call & SMS", Icons.Default.Tune, tokens.primary),
        DeckDestination("app_launcher", "App Launcher", "Installed apps, app info, Store & roles", Icons.Default.Apps, tokens.secondary),
        DeckDestination("memory_center", "Memory Center", "Long-term memory, inline edit & learning", Icons.Default.Memory, tokens.success),
        DeckDestination("assistant_tools", "Assistant Tools", "Weather, currency, dual-pane translator & calc", Icons.Default.Build, tokens.primary),
        DeckDestination("notifications", "Notifications", "Category filters, Quiet Hours & spam shield", Icons.Default.NotificationsActive, tokens.warning),
        DeckDestination("smart_home", "Smart Home", "Lights, plugs & Home Assistant link", Icons.Default.HomeWork, tokens.secondary),
        DeckDestination("automations", "Automations", "Conditions, delay rules, templates & logs", Icons.Default.AutoMode, tokens.success),
        DeckDestination("privacy", "Privacy Center", "Permissions, live service stop & audit log", Icons.Default.Security, tokens.warning),
        DeckDestination("system", "Control Center", "Mode A/B/C bridge, capability matrix & telemetry", Icons.Default.Hub, tokens.primary),
        DeckDestination("api_accounts", "API & Accounts", "OAuth 2.0 PKCE, KeyStore Vault & AI providers", Icons.Default.CloudSync, tokens.success),
        DeckDestination("settings", "AI Settings", "Avatar, HUD theme, voice, wake & model", Icons.Default.Settings, tokens.primary)
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        val compactHeight = maxHeight < 520.dp
        val cardHeight = if (compactHeight) 110.dp else 126.dp

        Column(modifier = Modifier.fillMaxSize()) {
            Text("COMMAND DECK", style = MaterialTheme.typography.headlineLarge, color = tokens.textPrimary)
            Text("Modular subsystems and native Android controls", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
            Spacer(Modifier.height(if (compactHeight) 8.dp else 14.dp))

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 156.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
                modifier = Modifier.weight(1f).testTag("command_deck_grid")
            ) {
                items(modules, key = { it.route }) { item ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(cardHeight)
                            .clickable { onNavigate(item.route) }
                            .testTag("deck_${item.route}"),
                        shape = RoundedCornerShape(tokens.cornerRadius.coerceAtMost(18.dp)),
                        color = if (tokens.glassBlurEnabled) tokens.surface.copy(alpha = 0.88f) else tokens.surfaceElevated,
                        border = BorderStroke(tokens.borderThickness, item.accent.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Icon(
                                    item.icon,
                                    contentDescription = item.title,
                                    tint = item.accent,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(color = tokens.textPrimary),
                                    color = tokens.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
