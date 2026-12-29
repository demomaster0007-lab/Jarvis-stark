package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.CapabilityAvailability
import com.example.engine.UltronOperatingMode
import com.example.ui.components.HudGlassCard
import com.example.ui.components.MetricRow
import com.example.ui.components.SectionHeaderText
import com.example.ui.components.StatusPill
import com.example.ui.components.TelemetryGauge
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisBorderBright
import com.example.ui.theme.JarvisBorderSubtle
import com.example.ui.theme.JarvisCoral
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisGlass
import com.example.ui.theme.JarvisIce
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.UltronCrimson
import com.example.viewmodel.JarvisViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SystemMonitorScreen(
    viewModel: JarvisViewModel,
    onOpenApiHub: () -> Unit = {}
) {
    val t by viewModel.telemetry.collectAsStateWithLifecycle()
    val geminiStatus by viewModel.geminiHealthStatus.collectAsStateWithLifecycle()
    val ttsReady by viewModel.ttsReady.collectAsStateWithLifecycle()
    val wakeRunning by viewModel.isWakeServiceRunning.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val oauthConnections by viewModel.oauthConnections.collectAsStateWithLifecycle()
    val bridgeReport by viewModel.systemBridgeReport.collectAsStateWithLifecycle()
    val taskLogs by viewModel.taskLogs.collectAsStateWithLifecycle()
    val reasoningState by viewModel.reasoningState.collectAsStateWithLifecycle()
    val accessibilityConnected by viewModel.accessibilityConnected.collectAsStateWithLifecycle()

    var showRootConfirmDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.refreshSystemBridgeReport()
    }

    val batteryFraction = (t.batteryPercent.coerceAtLeast(0)) / 100f
    val ramUsedFraction = if (t.ramTotalGb > 0) ((t.ramTotalGb - t.ramAvailableGb) / t.ramTotalGb).toFloat() else 0f
    val storageUsedFraction = if (t.storageTotalGb > 0) ((t.storageTotalGb - t.storageAvailableGb) / t.storageTotalGb).toFloat() else 0f
    val nowStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
    val activeOAuthCount = oauthConnections.count { it.status == "CONNECTED" }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        val wideLandscape = maxWidth >= 600.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("ULTRON CONTROL CENTER", style = MaterialTheme.typography.headlineLarge, color = JarvisArcWhite)
                    Text("$nowStr • ${bridgeReport.activeMode.title}", style = MaterialTheme.typography.labelSmall, color = JarvisTextMuted)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill(
                        label = bridgeReport.activeMode.id,
                        color = when (bridgeReport.activeMode) {
                            UltronOperatingMode.ROOT -> UltronCrimson
                            UltronOperatingMode.ADVANCED -> JarvisCyan
                            UltronOperatingMode.STANDARD -> JarvisEmerald
                        }
                    )
                    StatusPill(
                        label = if (t.isOnline) "ONLINE" else "OFFLINE",
                        color = if (t.isOnline) JarvisEmerald else JarvisCoral
                    )
                }
            }

            // 1. Live Circular Telemetry Gauges (Battery, RAM, Storage)
            HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    TelemetryGauge(
                        label = "Battery",
                        valueText = if (t.batteryPercent >= 0) "${t.batteryPercent}%" else "--",
                        fraction = batteryFraction,
                        accentColor = when {
                            t.isCharging -> JarvisEmerald
                            t.batteryPercent < 20 -> JarvisCoral
                            else -> JarvisCyan
                        }
                    )
                    TelemetryGauge(
                        label = "RAM Used",
                        valueText = "${(ramUsedFraction * 100).toInt()}%",
                        fraction = ramUsedFraction,
                        accentColor = if (ramUsedFraction > 0.85f) JarvisAmber else JarvisIce
                    )
                    TelemetryGauge(
                        label = "Storage",
                        valueText = "${(storageUsedFraction * 100).toInt()}%",
                        fraction = storageUsedFraction,
                        accentColor = if (storageUsedFraction > 0.9f) JarvisCoral else JarvisCyan
                    )
                }
            }

            // 2. Operating Mode Switcher (Mode A / Mode B / Mode C)
            SectionHeaderText("Operating Mode & System Bridge")
            HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    UltronOperatingMode.entries.forEach { mode ->
                        val active = bridgeReport.activeMode == mode
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clickable {
                                    if (mode == UltronOperatingMode.ROOT) {
                                        showRootConfirmDialog = true
                                    } else {
                                        viewModel.setOperatingMode(mode)
                                    }
                                }
                                .testTag("mode_select_${mode.id}"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) JarvisCyan.copy(alpha = 0.22f) else JarvisGlass,
                            border = BorderStroke(1.dp, if (active) JarvisBorderBright else JarvisBorderSubtle)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(mode.title.uppercase(), style = MaterialTheme.typography.labelSmall, color = if (active) JarvisArcWhite else JarvisTextSecondary)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                MetricRow(
                    "Shizuku / ADB Bridge",
                    if (bridgeReport.shizuku.packageInstalled) "Installed (v${bridgeReport.shizuku.versionName})" else "Not Installed • ADB ${if (bridgeReport.shizuku.adbDebuggingEnabled) "ON" else "OFF"}",
                    if (bridgeReport.shizuku.packageInstalled && bridgeReport.shizuku.adbDebuggingEnabled) JarvisEmerald else JarvisAmber
                )
                MetricRow(
                    "Root Status (Verified)",
                    bridgeReport.root.summary.ifBlank { "Checking su binary..." },
                    if (bridgeReport.root.rootGrantedUidZero) UltronCrimson else JarvisTextMuted
                )
            }

            // 3. 15-Point Control Center Status Overview
            @Composable
            fun AiBrainAndSecurityCard(modifier: Modifier = Modifier) {
                Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeaderText("AI Brain, Memory & Security Status")
                    HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                        MetricRow("1. AI Brain Status", geminiStatus, if (t.isOnline) JarvisEmerald else JarvisAmber)
                        MetricRow("2. Active Model", "${settings.preferredModel} (${settings.externalAiProviderType})", JarvisCyan)
                        MetricRow("3. Memory Status", "${memories.size} memories • Sync ${if (settings.cloudMemorySyncEnabled) "ON" else "Local"}", JarvisEmerald)
                        MetricRow("4. Operating Mode", bridgeReport.activeMode.title, JarvisCyan)
                        MetricRow("5. Accessibility UI", if (accessibilityConnected) "CONNECTED" else "DISCONNECTED", if (accessibilityConnected) JarvisEmerald else JarvisAmber)
                        MetricRow("6. Voice & Wake Service", "TTS ${if (ttsReady) "Ready" else "Boot"} • Wake ${if (wakeRunning) "Active" else "Standby"}", if (wakeRunning) JarvisEmerald else JarvisIce)
                        MetricRow("7. API Connections", "$activeOAuthCount OAuth service(s) connected", if (activeOAuthCount > 0) JarvisEmerald else JarvisTextSecondary)
                        MetricRow("8. Active Task Engine", reasoningState.progressSummary.ifBlank { "Idle" }, JarvisIce)
                        MetricRow("9. KeyStore Security", if (viewModel.secureVault.isHardwareKeystoreActive) "AES-256-GCM Hardware Active" else "Software KeyStore", JarvisEmerald)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable {
                                        viewModel.refreshTelemetry()
                                        viewModel.refreshSystemBridgeReport()
                                    }
                                    .testTag("refresh_telemetry_btn"),
                                shape = RoundedCornerShape(10.dp),
                                color = JarvisCyan.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, JarvisBorderBright)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("REFRESH ALL", style = MaterialTheme.typography.labelMedium, color = JarvisArcWhite)
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { onOpenApiHub() }
                                    .testTag("open_api_hub_from_control_btn"),
                                shape = RoundedCornerShape(10.dp),
                                color = JarvisEmerald.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, JarvisEmerald.copy(alpha = 0.65f))
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("API & ACCOUNTS", style = MaterialTheme.typography.labelMedium, color = JarvisEmerald)
                                }
                            }
                        }
                    }
                }
            }

            @Composable
            fun HardwareAndPermissionsCard(modifier: Modifier = Modifier) {
                Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeaderText("Hardware, Permissions & Recent Activity")
                    HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                        MetricRow("Device / OS", "${t.deviceModel} • ${t.androidVersion}")
                        MetricRow("Power & Temp", "${t.chargingSource} • ${t.batteryTempC}°C • ${t.batteryVoltageMv} mV", if (t.isCharging) JarvisEmerald else JarvisArcWhite)
                        MetricRow("Network", "${t.networkType} • Wi-Fi ${if (t.wifiEnabled) "ON" else "OFF"}")
                        MetricRow("Microphone / Camera", "${if (t.hasMicPermission) "GRANTED" else "DENIED"} / ${if (t.hasCameraPermission) "GRANTED" else "DENIED"}", if (t.hasMicPermission && t.hasCameraPermission) JarvisEmerald else JarvisAmber)
                        MetricRow("Notification Shield", if (t.hasNotificationListener) "Authorized" else "Not Enabled", if (t.hasNotificationListener) JarvisEmerald else JarvisAmber)
                        MetricRow("Write Settings", if (t.canWriteSettings) "GRANTED" else "RESTRICTED", if (t.canWriteSettings) JarvisEmerald else JarvisAmber)
                        MetricRow("Recent Task Activity", taskLogs.firstOrNull()?.let { "${it.title} (${it.status})" } ?: "No executed tasks yet", JarvisIce)
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clickable { viewModel.testGeminiConnection() }
                                .testTag("ping_gemini_btn"),
                            shape = RoundedCornerShape(10.dp),
                            color = JarvisEmerald.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, JarvisEmerald.copy(alpha = 0.6f))
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("RUN SYSTEM HEALTH & GEMINI PROBE", style = MaterialTheme.typography.labelMedium, color = JarvisEmerald)
                            }
                        }
                    }
                }
            }

            if (wideLandscape) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AiBrainAndSecurityCard(Modifier.weight(1f))
                    HardwareAndPermissionsCard(Modifier.weight(1f))
                }
            } else {
                AiBrainAndSecurityCard(Modifier.fillMaxWidth())
                HardwareAndPermissionsCard(Modifier.fillMaxWidth())
            }

            // 4. Full 12-Item Capability Matrix
            SectionHeaderText("System Capability Matrix")
            HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                bridgeReport.capabilities.forEach { cap ->
                    val statusColor = when (cap.status) {
                        CapabilityAvailability.AVAILABLE -> JarvisEmerald
                        CapabilityAvailability.AWAITING_PERMISSION -> JarvisAmber
                        CapabilityAvailability.REQUIRES_SHIZUKU -> JarvisCyan
                        CapabilityAvailability.REQUIRES_ROOT -> UltronCrimson
                        CapabilityAvailability.BLOCKED_BY_OS_POLICY -> JarvisCoral
                    }
                    MetricRow("${cap.name} [${cap.requiredMode.id}]", cap.status.label, statusColor)
                    Text(cap.detail, style = MaterialTheme.typography.labelSmall, color = JarvisTextMuted)
                    Spacer(Modifier.height(6.dp))
                }
            }

            Spacer(Modifier.height(14.dp))
        }
    }

    if (showRootConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showRootConfirmDialog = false },
            title = { Text("Verify Mode C · Root Access") },
            text = {
                Text(
                    "Mode C invokes 'su -c id' strictly when a genuine root binary exists on your device and you grant Magisk/KernelSU/APatch permission. Non-rooted Android 15 devices remain in Mode B safely without faking root."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRootConfirmDialog = false
                        viewModel.setOperatingMode(UltronOperatingMode.ROOT, confirmRoot = true)
                    },
                    modifier = Modifier.testTag("confirm_root_mode_btn")
                ) {
                    Text("VERIFY SU (uid=0)", color = UltronCrimson)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRootConfirmDialog = false }) { Text("CANCEL") }
            }
        )
    }
}

