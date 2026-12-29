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

@Composable
fun PrivacyCenterScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit
) {
    val t by viewModel.telemetry.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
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
            HudSubScreenHeader("Privacy Center", "Zero-trust controls & permission transparency", onBack)

            @Composable
            fun SecurityAndSafeguards(modifier: Modifier = Modifier) {
                Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HudGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        Text("SECURITY ARCHITECTURE", style = MaterialTheme.typography.labelLarge, color = JarvisEmerald)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "• Gemini AI runs securely through Firebase AI Logic with App Check attestation — zero hardcoded API keys in this APK.\n" +
                                "• Microphone access is active strictly during listening sessions or visible foreground standby.\n" +
                                "• Long-term memories, notes, and logs are stored locally inside Room on your device.",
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
                                modifier = Modifier.weight(1f).height(48.dp).clickable { confirmWipe = "MEMORIES" },
                                shape = RoundedCornerShape(10.dp),
                                color = JarvisCoral.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, JarvisCoral.copy(alpha = 0.6f))
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("ERASE MEMORIES", style = MaterialTheme.typography.labelSmall, color = JarvisCoral)
                                }
                            }
                            Surface(
                                modifier = Modifier.weight(1f).height(48.dp).clickable { confirmWipe = "HISTORY" },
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
