package com.example.ui.screens

import android.Manifest
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.HudGlassCard
import com.example.ui.components.HudSubScreenHeader
import com.example.ui.components.SectionHeaderText
import com.example.ui.components.StatusPill
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisCoral
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.viewmodel.JarvisViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PrivacyCenterScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit
) {
    val t by viewModel.telemetry.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isWakeRunning by viewModel.isWakeServiceRunning.collectAsStateWithLifecycle()
    val audioState by viewModel.audioPlaybackState.collectAsStateWithLifecycle()
    val videoState by viewModel.videoPlaybackState.collectAsStateWithLifecycle()
    val auditEntries by viewModel.actionAuditLog.collectAsStateWithLifecycle()
    var confirmWipe by remember { mutableStateOf<String?>(null) }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { viewModel.refreshTelemetry() }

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
            HudSubScreenHeader("Privacy Center", "Zero-trust controls, live service monitor & audit trail", onBack)

            @Composable
            fun SecurityAndSafeguards(modifier: Modifier = Modifier) {
                Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Live Service Monitor + Emergency Stop
                    HudGlassCard(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        borderColor = if (isWakeRunning || settings.floatingAvatarEnabled || audioState.isPlaying || videoState.isPlaying) JarvisAmber.copy(alpha = 0.7f) else JarvisEmerald.copy(alpha = 0.5f)
                    ) {
                        Text("LIVE SERVICE MONITOR", style = MaterialTheme.typography.labelLarge, color = JarvisArcWhite)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            StatusPill(
                                label = if (isWakeRunning) "WAKE ON" else "WAKE OFF",
                                color = if (isWakeRunning) JarvisAmber else JarvisEmerald
                            )
                            StatusPill(
                                label = if (settings.floatingAvatarEnabled) "AVATAR ON" else "AVATAR OFF",
                                color = if (settings.floatingAvatarEnabled) JarvisCyan else JarvisTextMuted
                            )
                            StatusPill(
                                label = if (audioState.isPlaying || videoState.isPlaying) "MEDIA ACTIVE" else "MEDIA IDLE",
                                color = if (audioState.isPlaying || videoState.isPlaying) JarvisCyan else JarvisEmerald
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clickable { viewModel.stopAllBackgroundServices() }
                                .testTag("emergency_stop_all_btn"),
                            shape = RoundedCornerShape(10.dp),
                            color = JarvisCoral.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, JarvisCoral)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("EMERGENCY STOP ALL SERVICES", style = MaterialTheme.typography.labelMedium, color = JarvisCoral)
                            }
                        }
                    }

                    HudGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        Text("SECURITY ARCHITECTURE", style = MaterialTheme.typography.labelLarge, color = JarvisEmerald)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "• Gemini AI runs securely through Firebase AI Logic with App Check attestation — zero hardcoded API keys in this APK.\n" +
                                "• Microphone access is active strictly during listening sessions or visible foreground standby.\n" +
                                "• Long-term memories, notes, clipboard history, and backups can be AES-256-GCM encrypted locally on device.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = JarvisTextSecondary
                        )
                    }

                    SectionHeaderText("Audio & Data Safeguards", Modifier.padding(horizontal = 4.dp))
                    HudGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("OTP Voice Redaction Shield", style = MaterialTheme.typography.titleMedium, color = JarvisTextPrimary)
                                Text("Prevents speaking one-time codes or PINs aloud.", style = MaterialTheme.typography.bodyMedium, color = JarvisTextMuted)
                            }
                            Switch(
                                checked = settings.blockOtpAloud,
                                onCheckedChange = { v -> viewModel.updateSettings { it.copy(blockOtpAloud = v) } },
                                colors = SwitchDefaults.colors(checkedThumbColor = JarvisArcWhite, checkedTrackColor = JarvisEmerald)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { confirmWipe = "MEMORIES" }
                                    .testTag("erase_memories_btn"),
                                shape = RoundedCornerShape(10.dp),
                                color = JarvisCoral.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, JarvisCoral.copy(alpha = 0.6f))
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("ERASE MEMORIES", style = MaterialTheme.typography.labelSmall, color = JarvisCoral)
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { confirmWipe = "HISTORY" }
                                    .testTag("erase_chats_btn"),
                                shape = RoundedCornerShape(10.dp),
                                color = JarvisCoral.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, JarvisCoral.copy(alpha = 0.6f))
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("ERASE CHATS", style = MaterialTheme.typography.labelSmall, color = JarvisCoral)
                                }
                            }
                        }
                    }
                }
            }

            @Composable
            fun PermissionsSection(modifier: Modifier = Modifier) {
                val fmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
                Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeaderText("Active Permissions", Modifier.padding(horizontal = 4.dp))
                    HudGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        PermRow("Microphone", "Voice commands & speech-to-text", t.hasMicPermission) {
                            permLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                        PermRow("Camera", "CameraX & Gemini Visual Intelligence", t.hasCameraPermission) {
                            permLauncher.launch(Manifest.permission.CAMERA)
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            PermRow("Notifications", "Reminders & daily briefing alerts", t.hasNotificationPermission) {
                                permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                        PermRow("Coarse Location", "Local weather grounding", t.hasLocationPermission) {
                            permLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                        }
                        PermRow("Notification Listener", "Summarize alerts & shield OTPs", t.hasNotificationListener) {
                            viewModel.appLauncher.openSystemSettings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                        }
                        PermRow("Accessibility (UI Automation)", "Read screen text, scroll, click & navigate apps", t.isAccessibilityEnabled) {
                            viewModel.appLauncher.openSystemSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                        }
                        PermRow("Unrestricted Battery", "Keep Hey ULTRON foreground standby alive", t.isBatteryOptimizationIgnored) {
                            viewModel.appLauncher.openSystemSettings(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                        }
                        PermRow("Modify System Settings", "Adjust screen brightness via UI & voice", t.canWriteSettings) {
                            viewModel.appLauncher.openSystemSettings(Settings.ACTION_MANAGE_WRITE_SETTINGS)
                        }
                        PermRow("Shizuku Bridge (Optional)", "Detected: ${if (t.isShizukuInstalled) "Installed" else "Not installed"}", t.isShizukuInstalled) {
                            viewModel.showBanner("Optional: install Shizuku for advanced ADB-level controls if desired.")
                        }
                    }

                    SectionHeaderText("Security & Action Audit Timeline (${auditEntries.size})", Modifier.padding(horizontal = 4.dp, vertical = 4.dp))
                    HudGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        if (auditEntries.isEmpty()) {
                            Text("No high-level security or autonomous action events logged yet in this session.", style = MaterialTheme.typography.bodyMedium, color = JarvisTextMuted)
                        } else {
                            auditEntries.take(12).forEach { entry ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${entry.agentCode} • ${fmt.format(Date(entry.timestampMs))}", style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
                                        Text(entry.summary, style = MaterialTheme.typography.bodySmall, color = JarvisTextPrimary)
                                    }
                                    StatusPill(
                                        label = if (entry.verified) "OK" else "WARN",
                                        color = if (entry.verified) JarvisEmerald else JarvisAmber
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (wideLandscape) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SecurityAndSafeguards(Modifier.weight(0.45f))
                    PermissionsSection(Modifier.weight(0.55f))
                }
            } else {
                SecurityAndSafeguards(Modifier.fillMaxWidth())
                PermissionsSection(Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (confirmWipe != null) {
        AlertDialog(
            onDismissRequest = { confirmWipe = null },
            title = { Text("Confirm Data Removal") },
            text = { Text("Permanently erase all local ${confirmWipe?.lowercase()} stored by Ultron AI?") },
            confirmButton = {
                TextButton(onClick = {
                    if (confirmWipe == "MEMORIES") viewModel.clearAllMemories()
                    else viewModel.clearAllHistory()
                    confirmWipe = null
                }) { Text("ERASE", color = JarvisCoral) }
            },
            dismissButton = { TextButton(onClick = { confirmWipe = null }) { Text("CANCEL") } }
        )
    }
}

@Composable
private fun PermRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(enabled = !granted, onClick = onAction)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = JarvisArcWhite)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = JarvisTextMuted)
        }
        StatusPill(
            label = if (granted) "GRANTED" else "REQUEST",
            color = if (granted) JarvisEmerald else JarvisAmber
        )
    }
}
