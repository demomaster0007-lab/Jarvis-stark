package com.example.ui.screens

import android.app.ActivityManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.engine.UltronAssistantRoleHelper
import com.example.engine.UltronSecureVault
import com.example.ui.components.MetricRow
import com.example.ui.components.UltronEmptyState
import com.example.ui.components.UltronScaleCard
import com.example.ui.components.UltronSettingsSectionHeader
import com.example.ui.components.UltronTopBar
import com.example.ui.theme.LocalUltronThemeTokens
import com.example.viewmodel.JarvisViewModel
import java.io.File
import java.security.MessageDigest

// 6. BATTERY & PERFORMANCE
@Composable
fun BatteryPerformanceSettingsScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit
) {
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val wakeRunning by viewModel.isWakeServiceRunning.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val tokens = LocalUltronThemeTokens.current
    val context = LocalContext.current

    val ramInfo = remember(context, telemetry.batteryPercent) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(mi)
        mi
    }
    val apkSizeMb = remember(context) {
        runCatching { File(context.applicationInfo.sourceDir).length() / (1024.0 * 1024.0) }.getOrDefault(0.0)
    }
    val estHours = remember(telemetry.batteryPercent, telemetry.isCharging) {
        if (telemetry.isCharging) "Charging"
        else if (telemetry.batteryPercent in 1..100) "~${"%.1f".format(telemetry.batteryPercent * 0.14)} hr est."
        else "Unknown"
    }

    Column(modifier = Modifier.fillMaxSize()) {
        UltronTopBar(
            title = "Battery & Performance",
            subtitle = "Battery, runtime estimate, RAM & app size",
            onBack = onBack,
            rightIcon = Icons.Default.Refresh,
            rightContentDescription = "Refresh metrics",
            onRightClick = { viewModel.refreshTelemetry() }
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            UltronSettingsSectionHeader("Power Status")
            UltronScaleCard {
                MetricRow("Battery Level", if (telemetry.batteryPercent >= 0) "${telemetry.batteryPercent}%" else "Unknown", tokens.primary)
                MetricRow("Estimated Runtime", estHours)
                MetricRow("Temperature", if (telemetry.batteryTempC > 0f) "${"%.1f".format(telemetry.batteryTempC)} °C" else "Normal")
                MetricRow("Battery Health", telemetry.batteryHealth)
                MetricRow("RAM Available", "${"%.2f".format(ramInfo.availMem / (1024.0 * 1024.0 * 1024.0))} GB / ${"%.2f".format(ramInfo.totalMem / (1024.0 * 1024.0 * 1024.0))} GB")
                MetricRow("App APK Size", "${"%.1f".format(apkSizeMb)} MB")
            }

            UltronSettingsSectionHeader("Background Service")
            SettingsToggleCard(
                title = "Always-On Background Wake Service",
                subtitle = "Disable to save extra battery when screen is off",
                checked = wakeRunning,
                onCheckedChange = { viewModel.setWakeServiceEnabled(it) },
                testTag = "battery_bg_service_switch"
            )
            SettingsToggleCard(
                title = "Reduced Motion Mode",
                subtitle = "Turns off heavy glow & idle particle animations",
                checked = settings.reducedMotion,
                onCheckedChange = { v ->
                    viewModel.updateSettings { it.copy(reducedMotion = v, animationLevel = if (v) "OFF" else "NORMAL") }
                }
            )
            OutlinedButton(
                onClick = {
                    runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                },
                shape = RoundedCornerShape(tokens.cornerRadius),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Icon(Icons.Default.BatteryChargingFull, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Open Battery Optimization Settings")
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

// 7. NOTIFICATIONS
@Composable
fun NotificationsSettingsScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val tokens = LocalUltronThemeTokens.current
    var qStart by remember(settings.quietHoursStart) { mutableStateOf(settings.quietHoursStart) }
    var qEnd by remember(settings.quietHoursEnd) { mutableStateOf(settings.quietHoursEnd) }

    fun sendTestNotif() {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val chId = "ultron_test_notif"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(NotificationChannel(chId, "ULTRON Test Alerts", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val n = NotificationCompat.Builder(context, chId)
            .setSmallIcon(R.drawable.ic_ultron_notification)
            .setContentTitle("ULTRON Notification Test")
            .setContentText("Notifications are working properly with your active theme.")
            .setColor(tokens.primary.toArgb())
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify(9401, n) }
        viewModel.showBanner("Test notification sent.")
    }

    Column(modifier = Modifier.fillMaxSize()) {
        UltronTopBar(
            title = "Notifications",
            subtitle = "Categories, quiet hours & test alert",
            onBack = onBack,
            rightIcon = Icons.Default.NotificationsActive,
            rightContentDescription = "Send test notification",
            onRightClick = ::sendTestNotif
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            UltronSettingsSectionHeader("Alert Categories")
            SettingsToggleCard("Proactive Briefs", "Hourly context suggestions (max 3/day)", settings.notifBriefsEnabled, { v -> viewModel.updateSettings { it.copy(notifBriefsEnabled = v, proactiveEnabled = v) } })
            SettingsToggleCard("Reminders & Alarms", "Recurring and one-time reminders", settings.notifRemindersEnabled, { v -> viewModel.updateSettings { it.copy(notifRemindersEnabled = v) } })
            SettingsToggleCard("System & Diagnostics", "Battery, standby, and permission alerts", settings.notifSystemEnabled, { v -> viewModel.updateSettings { it.copy(notifSystemEnabled = v) } })
            SettingsToggleCard("Tracked Topic News", "Google News RSS alerts", settings.notifNewsEnabled, { v -> viewModel.updateSettings { it.copy(notifNewsEnabled = v) } })
            SettingsToggleCard("Block OTP Read-Aloud", "Never speak OTP or banking codes aloud", settings.blockOtpAloud, { v -> viewModel.updateSettings { it.copy(blockOtpAloud = v) } })

            UltronSettingsSectionHeader("Quiet Hours")
            SettingsToggleCard("Enable Quiet Hours", "Silence spoken notifications overnight", settings.quietHoursEnabled, { v -> viewModel.updateSettings { it.copy(quietHoursEnabled = v) } })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = qStart, onValueChange = { qStart = it }, label = { Text("Start (HH:MM)") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = qEnd, onValueChange = { qEnd = it }, label = { Text("End (HH:MM)") }, singleLine = true, modifier = Modifier.weight(1f))
                Button(onClick = {
                    viewModel.updateSettings { it.copy(quietHoursStart = qStart, quietHoursEnd = qEnd) }
                    viewModel.showBanner("Quiet hours saved.")
                }, modifier = Modifier.heightIn(min = 52.dp)) { Text("Save") }
            }

            Button(
                onClick = ::sendTestNotif,
                shape = RoundedCornerShape(tokens.cornerRadius),
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("notif_send_test_btn")
            ) {
                Icon(Icons.Default.NotificationsActive, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Send Test Notification")
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

// 8. PRIVACY & SECURITY
@Composable
fun PrivacySecuritySettingsScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val tokens = LocalUltronThemeTokens.current
    val context = LocalContext.current
    val vault = remember(context) { UltronSecureVault(context) }

    var showPinDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }

    fun sha256(s: String): String = MessageDigest.getInstance("SHA-256")
        .digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    Column(modifier = Modifier.fillMaxSize()) {
        UltronTopBar(
            title = "Privacy & Security",
            subtitle = "App lock, vault, stored data & wipe",
            onBack = onBack,
            rightIcon = Icons.Default.Shield,
            rightContentDescription = "Security status",
            onRightClick = { viewModel.showBanner("Encrypted vault active.") }
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            UltronSettingsSectionHeader("App Lock")
            SettingsToggleCard(
                title = "Enable PIN App Lock",
                subtitle = if (settings.appLockEnabled) "Protected with encrypted PIN hash" else "Tap to protect ULTRON with a 4-digit PIN",
                checked = settings.appLockEnabled,
                onCheckedChange = { enabled ->
                    if (enabled && vault.getSecret("app_lock_pin_hash").isNullOrBlank()) {
                        showPinDialog = true
                    } else {
                        viewModel.updateSettings { it.copy(appLockEnabled = enabled) }
                    }
                },
                testTag = "privacy_app_lock_switch"
            )
            OutlinedButton(
                onClick = { showPinDialog = true },
                shape = RoundedCornerShape(tokens.cornerRadius),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Icon(Icons.Default.Lock, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Set or Change 4-Digit PIN")
            }

            UltronSettingsSectionHeader("What Data Is Stored")
            UltronScaleCard {
                Text("• Chat messages, notes, memories & expenses are stored locally in Room SQLite on your phone.", style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary)
                Text("• API keys & PIN hash are stored encrypted inside Android Keystore / Secure Vault.", style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary)
                Text("• Voice transcripts are only sent to Gemini when you ask an AI question while online.", style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary)
                Text("• OTP codes are never spoken aloud or sent in auto-replies.", style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary)
            }

            UltronSettingsSectionHeader("Danger Zone")
            Button(
                onClick = { showDeleteConfirm = true },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                shape = RoundedCornerShape(tokens.cornerRadius),
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("privacy_wipe_data_btn")
            ) {
                Icon(Icons.Default.DeleteForever, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Delete Chat, Memory & Logs")
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Set App Lock PIN") },
            text = {
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pinInput = it },
                    label = { Text("4–6 digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (pinInput.length >= 4) {
                        vault.putSecret("app_lock_pin_hash", sha256(pinInput))
                        viewModel.updateSettings { it.copy(appLockEnabled = true) }
                        viewModel.showBanner("App Lock PIN saved.")
                        pinInput = ""
                        showPinDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showPinDialog = false }) { Text("Cancel") } }
        )
    }
    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Local Data?") },
            text = { Text("This permanently deletes chat history, memories, and diagnostic logs from this device.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearAllHistory()
                    viewModel.clearAllMemories()
                    viewModel.clearDiagnosticLogs()
                    viewModel.showBanner("Local data cleared.")
                    showDeleteConfirm = false
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } }
        )
    }
}

// 9. ACCESSIBILITY
@Composable
fun AccessibilitySettingsScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val tokens = LocalUltronThemeTokens.current
    var tick by remember { mutableStateOf(0) }
    val snap = remember(context, tick) { UltronAssistantRoleHelper.snapshot(context) }

    Column(modifier = Modifier.fillMaxSize()) {
        UltronTopBar(
            title = "Accessibility",
            subtitle = "Service, screen read & floating bubble",
            onBack = onBack,
            rightIcon = Icons.Default.Refresh,
            rightContentDescription = "Refresh status",
            onRightClick = { tick++ }
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            UltronSettingsSectionHeader("System Services")
            UltronScaleCard {
                MetricRow("UI Automation Service", if (snap.hasAccessibility) "ON" else "OFF", if (snap.hasAccessibility) Color(0xFF10B981) else Color(0xFFF59E0B))
                MetricRow("Floating Bubble Permission", if (snap.hasOverlayPermission) "GRANTED" else "MISSING", if (snap.hasOverlayPermission) Color(0xFF10B981) else Color(0xFFF59E0B))
            }
            OutlinedButton(
                onClick = {
                    runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                },
                shape = RoundedCornerShape(tokens.cornerRadius),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Icon(Icons.Default.AccessibilityNew, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Open Accessibility Settings")
            }
            OutlinedButton(
                onClick = {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                },
                shape = RoundedCornerShape(tokens.cornerRadius),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text("Grant Floating Bubble Permission") }

            UltronSettingsSectionHeader("Controls")
            SettingsToggleCard(
                title = "Allow Screen Context Reading",
                subtitle = "Lets ULTRON read visible text only when you ask",
                checked = settings.assistantAllowScreenContext,
                onCheckedChange = { v -> viewModel.updateSettings { it.copy(assistantAllowScreenContext = v) } }
            )
            SettingsToggleCard(
                title = "Floating Avatar Bubble",
                subtitle = "Quick-access ULTRON orb over other apps",
                checked = settings.floatingAvatarEnabled,
                onCheckedChange = { v -> viewModel.updateSettings { it.copy(floatingAvatarEnabled = v) } }
            )
            SettingsToggleCard(
                title = "High Contrast Mode",
                subtitle = "Stronger borders and text contrast for readability",
                checked = settings.highContrastMode,
                onCheckedChange = { v -> viewModel.updateSettings { it.copy(highContrastMode = v) } }
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}

// 10. SHORTCUTS (Searchable Voice Commands)
@Composable
fun ShortcutsSettingsScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit,
    onOpenChat: () -> Unit
) {
    val tokens = LocalUltronThemeTokens.current
    var query by remember { mutableStateOf("") }
    val commands = remember {
        listOf(
            "Phone Control" to "Torch on koro",
            "Phone Control" to "YouTube khulo",
            "Phone Control" to "Volume 70% koro",
            "Phone Control" to "Battery koto ache?",
            "Calls & Messages" to "Call Mom",
            "Calls & Messages" to "WhatsApp e message draft koro",
            "Alarms & Reminders" to "Sokal 6:30 te alarm dao",
            "Alarms & Reminders" to "Protidin 9 tay medicine reminder dao",
            "Research & Web" to "Deep research Solid state battery",
            "Research & Web" to "Fact check Earth orbits the Sun",
            "Finance" to "Expense add 250 food lunch",
            "Finance" to "Ei masher expense report dekhao",
            "Documents" to "Ei chat ta PDF e export koro",
            "Journal" to "Ajer journal likhe dao",
            "Translate" to "Live translate start koro"
        )
    }
    val filtered = commands.filter {
        query.isBlank() || it.first.contains(query, true) || it.second.contains(query, true)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        UltronTopBar(
            title = "Voice Shortcuts",
            subtitle = "Tap any command to test it live",
            onBack = onBack,
            rightIcon = Icons.Default.Mic,
            rightContentDescription = "Speak command",
            onRightClick = { viewModel.startVoiceInput() }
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
                placeholder = { Text("Search voice commands...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("shortcuts_search_input")
            )
            if (filtered.isEmpty()) {
                UltronEmptyState(
                    icon = Icons.Default.Search,
                    message = "Kono command khuje pawa jayni.",
                    actionLabel = "Clear search",
                    onAction = { query = "" }
                )
            } else {
                filtered.forEach { (category, phrase) ->
                    UltronScaleCard(
                        onClick = {
                            viewModel.sendUserMessage(phrase)
                            viewModel.showBanner("Running: \"$phrase\"")
                            onOpenChat()
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("\"$phrase\"", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = tokens.textPrimary)
                                Text(category, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = tokens.primary.copy(alpha = 0.16f)
                            ) {
                                Text("TEST", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = tokens.primary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
