package com.example.ui.screens

import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.HudGlassCard
import com.example.ui.components.HudSubScreenHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisBorderBright
import com.example.ui.theme.JarvisBorderSubtle
import com.example.ui.theme.JarvisCoral
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisGlass
import com.example.ui.theme.JarvisIce
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.viewmodel.JarvisViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NotificationsScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit
) {
    val t by viewModel.telemetry.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val logs by viewModel.notificationsLog.collectAsStateWithLifecycle()

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
    ) {
        val wideLandscape = maxWidth >= 600.dp

        Column(modifier = Modifier.fillMaxSize()) {
            HudSubScreenHeader(
                title = "Notifications",
                subtitle = "Smart listener, OTP shield & translation",
                onBack = onBack,
                trailing = {
                    IconButton(onClick = { viewModel.clearNotificationsLog() }) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = "Clear notifications log", tint = JarvisIce)
                    }
                }
            )

            @Composable
            fun ListenerCard(modifier: Modifier = Modifier) {
                HudGlassCard(
                    modifier = modifier,
                    borderColor = if (t.hasNotificationListener) JarvisEmerald.copy(alpha = 0.5f) else JarvisAmber.copy(alpha = 0.6f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("LISTENER ACCESS", style = MaterialTheme.typography.labelLarge, color = JarvisArcWhite)
                        StatusPill(
                            label = if (t.hasNotificationListener) "ACTIVE" else "REQUIRED",
                            color = if (t.hasNotificationListener) JarvisEmerald else JarvisAmber
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (t.hasNotificationListener) "Ultron is authorized to log, summarize, and filter notifications privately on device."
                        else "Authorize Notification Access in Android Settings so Ultron can read and summarize incoming alerts.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = JarvisTextSecondary
                    )
                    if (!t.hasNotificationListener) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clickable { viewModel.appLauncher.openSystemSettings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS) },
                            shape = RoundedCornerShape(10.dp),
                            color = JarvisAmber.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, JarvisAmber)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("OPEN NOTIFICATION ACCESS", style = MaterialTheme.typography.labelMedium, color = JarvisAmber)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Announce Important Alerts Aloud", style = MaterialTheme.typography.bodyMedium, color = JarvisTextPrimary, modifier = Modifier.weight(1f))
                        Switch(
                            checked = settings.announceNotifications,
                            onCheckedChange = { v -> viewModel.updateSettings { it.copy(announceNotifications = v) } },
                            colors = SwitchDefaults.colors(checkedThumbColor = JarvisArcWhite, checkedTrackColor = JarvisCyan)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Block OTPs & Sensitive Codes Aloud", style = MaterialTheme.typography.bodyMedium, color = JarvisTextPrimary, modifier = Modifier.weight(1f))
                        Switch(
                            checked = settings.blockOtpAloud,
                            onCheckedChange = { v -> viewModel.updateSettings { it.copy(blockOtpAloud = v) } },
                            colors = SwitchDefaults.colors(checkedThumbColor = JarvisArcWhite, checkedTrackColor = JarvisEmerald)
                        )
                    }
                }
            }

            @Composable
            fun LogsList(modifier: Modifier = Modifier) {
                if (logs.isEmpty()) {
                    HudGlassCard(modifier = modifier.padding(4.dp)) {
                        Text(
                            "No notifications captured yet. Once authorized, incoming alerts from WhatsApp, SMS, calls, and other apps appear here with automatic OTP redaction.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = JarvisTextSecondary
                        )
                    }
                } else {
                    val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
                    LazyColumn(
                        modifier = modifier,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(4.dp)
                    ) {
                        items(logs, key = { it.id }) { entry ->
                            val muted = entry.packageName in settings.mutedPackages
                            HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "${entry.appLabel.uppercase()} • ${fmt.format(Date(entry.receivedAt))}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (entry.isSensitiveOtp) JarvisCoral else JarvisCyan
                                    )
                                    IconButton(onClick = { viewModel.toggleMutedPackage(entry.packageName) }) {
                                        Icon(
                                            if (muted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                            contentDescription = if (muted) "Unmute app" else "Mute app",
                                            tint = if (muted) JarvisCoral else JarvisIce
                                        )
                                    }
                                }
                                Text(entry.sender, style = MaterialTheme.typography.titleMedium, color = JarvisArcWhite)
                                Text(entry.message, style = MaterialTheme.typography.bodyMedium, color = JarvisTextPrimary)
                                val riskWarning = com.example.engine.JarvisTools.analyzeNotificationRisk(entry.sender, entry.message)
                                if (riskWarning != null) {
                                    Text("SCAM SHIELD: $riskWarning", style = MaterialTheme.typography.labelSmall, color = JarvisCoral, modifier = Modifier.padding(top = 4.dp))
                                }
                                if (entry.isSensitiveOtp) {
                                    Text("OTP SHIELD: Sensitive digits redacted & blocked from voice.", style = MaterialTheme.typography.labelSmall, color = JarvisAmber, modifier = Modifier.padding(top = 4.dp))
                                }
                                if (!entry.summary.isNullOrBlank()) {
                                    Text("AI: ${entry.summary}", style = MaterialTheme.typography.bodyMedium, color = JarvisEmerald, modifier = Modifier.padding(top = 4.dp))
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("en" to "SUMMARIZE", "bn" to "বাংলা", "hi" to "हिन्दी").forEach { (code, lbl) ->
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .clickable { viewModel.summarizeNotification(entry, code) },
                                            shape = RoundedCornerShape(8.dp),
                                            color = JarvisGlass,
                                            border = BorderStroke(1.dp, JarvisBorderSubtle)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(lbl, style = MaterialTheme.typography.labelSmall, color = JarvisIce)
                                            }
                                        }
                                    }
                                    Surface(
                                        modifier = Modifier
                                            .weight(0.9f)
                                            .height(48.dp)
                                            .clickable {
                                                viewModel.appLauncher.shareText("From ${entry.sender} (${entry.appLabel}): ${entry.message}", "Share Alert")
                                            },
                                        shape = RoundedCornerShape(8.dp),
                                        color = JarvisCyan.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, JarvisBorderBright)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text("SHARE", style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (wideLandscape) {
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ListenerCard(
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 4.dp)
                    )
                    LogsList(modifier = Modifier.weight(0.58f).fillMaxHeight())
                }
            } else {
                ListenerCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp))
                Spacer(Modifier.height(10.dp))
                LogsList(modifier = Modifier.weight(1f).fillMaxWidth())
            }
        }
    }
}
