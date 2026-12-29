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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.HudGlassCard
import com.example.ui.components.MetricRow
import com.example.ui.components.SectionHeaderText
import com.example.ui.components.StatusPill
import com.example.ui.components.TelemetryGauge
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisBorderBright
import com.example.ui.theme.JarvisCoral
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisIce
import com.example.ui.theme.JarvisTextMuted
import com.example.viewmodel.JarvisViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SystemMonitorScreen(viewModel: JarvisViewModel) {
    val t by viewModel.telemetry.collectAsStateWithLifecycle()
    val geminiStatus by viewModel.geminiHealthStatus.collectAsStateWithLifecycle()
    val ttsReady by viewModel.ttsReady.collectAsStateWithLifecycle()
    val wakeRunning by viewModel.isWakeServiceRunning.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    val batteryFraction = (t.batteryPercent.coerceAtLeast(0)) / 100f
    val ramUsedFraction = if (t.ramTotalGb > 0) ((t.ramTotalGb - t.ramAvailableGb) / t.ramTotalGb).toFloat() else 0f
    val storageUsedFraction = if (t.storageTotalGb > 0) ((t.storageTotalGb - t.storageAvailableGb) / t.storageTotalGb).toFloat() else 0f
    val nowStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())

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
                Column {
                    Text("SYSTEM MONITOR", style = MaterialTheme.typography.headlineLarge, color = JarvisArcWhite)
                    Text(nowStr, style = MaterialTheme.typography.labelSmall, color = JarvisTextMuted)
                }
                StatusPill(
                    label = if (t.isOnline) "ONLINE" else "OFFLINE",
                    color = if (t.isOnline) JarvisEmerald else JarvisCoral
                )
            }

            // Live Circular Gauges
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

            @Composable
            fun AiServicesCard(modifier: Modifier = Modifier) {
                Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeaderText("AI & Core Services")
                    HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                        MetricRow("AI Core Model", settings.preferredModel, JarvisCyan)
                        MetricRow("Gemini Link", geminiStatus, if (geminiStatus.startsWith("Online") || geminiStatus.startsWith("Ready")) JarvisEmerald else JarvisAmber)
                        MetricRow("Voice Engine (TTS)", if (ttsReady) "Initialized" else "Starting...", if (ttsReady) JarvisEmerald else JarvisAmber)
                        MetricRow("Wake Service", if (wakeRunning) "Active (Foreground)" else "Standby / Off", if (wakeRunning) JarvisEmerald else JarvisTextMuted)
                        MetricRow("Notification Shield", if (t.hasNotificationListener) "Authorized" else "Not Enabled", if (t.hasNotificationListener) JarvisEmerald else JarvisAmber)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { viewModel.refreshTelemetry() }
                                    .testTag("refresh_telemetry_btn"),
                                shape = RoundedCornerShape(10.dp),
                                color = JarvisCyan.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, JarvisBorderBright)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("REFRESH METRICS", style = MaterialTheme.typography.labelMedium, color = JarvisArcWhite)
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { viewModel.testGeminiConnection() }
                                    .testTag("ping_gemini_btn"),
                                shape = RoundedCornerShape(10.dp),
                                color = JarvisEmerald.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, JarvisEmerald.copy(alpha = 0.6f))
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("TEST GEMINI", style = MaterialTheme.typography.labelMedium, color = JarvisEmerald)
                                }
                            }
                        }
                    }
                }
            }

            @Composable
            fun HardwareCard(modifier: Modifier = Modifier) {
                Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeaderText("Hardware & Telemetry")
                    HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                        MetricRow("Device Model", t.deviceModel)
                        MetricRow("OS Version", t.androidVersion)
                        MetricRow("Power Source", "${t.chargingSource} • ${t.batteryHealth}", if (t.isCharging) JarvisEmerald else JarvisArcWhite)
                        MetricRow("Battery Temp / Volt", "${t.batteryTempC}°C  •  ${t.batteryVoltageMv} mV")
                        MetricRow("Free Storage", "%.1f / %.1f GB".format(t.storageAvailableGb, t.storageTotalGb))
                        MetricRow("Available RAM", "%.1f / %.1f GB".format(t.ramAvailableGb, t.ramTotalGb))
                        MetricRow("Network", "${t.networkType} • Wi-Fi ${if (t.wifiEnabled) "ON" else "OFF"}")
                        MetricRow("Bluetooth", if (t.bluetoothEnabled) "Enabled" else "Off")
                        MetricRow("Orientation", "${t.orientationLabel} (${t.pitchDegrees}°, ${t.rollDegrees}°)")
                        MetricRow("Coarse Location", t.locationSummary)
                    }
                }
            }

            @Composable
            fun PermissionsCard(modifier: Modifier = Modifier) {
                Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeaderText("Permissions Matrix")
                    HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                        MetricRow("Microphone", if (t.hasMicPermission) "GRANTED" else "DENIED", if (t.hasMicPermission) JarvisEmerald else JarvisCoral)
                        MetricRow("Camera", if (t.hasCameraPermission) "GRANTED" else "DENIED", if (t.hasCameraPermission) JarvisEmerald else JarvisCoral)
                        MetricRow("Notifications", if (t.hasNotificationPermission) "GRANTED" else "DENIED", if (t.hasNotificationPermission) JarvisEmerald else JarvisAmber)
                        MetricRow("Location", if (t.hasLocationPermission) "GRANTED" else "DENIED", if (t.hasLocationPermission) JarvisEmerald else JarvisAmber)
                        MetricRow("Write Settings", if (t.canWriteSettings) "GRANTED" else "RESTRICTED", if (t.canWriteSettings) JarvisEmerald else JarvisAmber)
                    }
                }
            }

            if (wideLandscape) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AiServicesCard(Modifier.weight(1f))
                    PermissionsCard(Modifier.weight(1f))
                }
                HardwareCard(Modifier.fillMaxWidth())
            } else {
                AiServicesCard(Modifier.fillMaxWidth())
                HardwareCard(Modifier.fillMaxWidth())
                PermissionsCard(Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}
