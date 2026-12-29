package com.example.ui.screens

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
import com.example.engine.DiagnosticsEngine
import com.example.ui.components.HudGlassCard
import com.example.ui.components.HudSubScreenHeader
import com.example.ui.components.MetricRow
import com.example.ui.components.SectionHeaderText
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
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTextSecondary
import com.example.viewmodel.JarvisViewModel

@Composable
fun DiagnosticsCenterScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit
) {
    val usage by viewModel.aiUsageMetrics.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val events by viewModel.diagnosticEvents.collectAsStateWithLifecycle()
    val lastCrash by viewModel.lastCrashReport.collectAsStateWithLifecycle()
    val netCheck by viewModel.networkDiagnostic.collectAsStateWithLifecycle()
    val a11yConnected by viewModel.accessibilityConnected.collectAsStateWithLifecycle()

    val exportDiagLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportDiagnosticsToUri(uri)
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportBackupToUri(uri)
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importBackupFromUri(uri)
    }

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
            HudSubScreenHeader(
                title = "Diagnostics & Backup",
                subtitle = "AI latency, tokens, crash logs, connectivity & JSON backup",
                onBack = onBack
            )

            @Composable
            fun TelemetryCard(modifier: Modifier = Modifier) {
                Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeaderText("AI Model & Token Telemetry", Modifier.padding(horizontal = 4.dp))
                    HudGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        MetricRow("Total Requests", "${usage.totalRequests} (${usage.failedRequests} failed)")
                        MetricRow("Prompt Tokens", "${usage.promptTokens}")
                        MetricRow("Output Tokens", "${usage.outputTokens}")
                        MetricRow("Latency (Last / Avg)", "${usage.lastLatencyMs}ms / ${usage.avgLatencyMs}ms", JarvisEmerald)
                        MetricRow("Active Model / Agent", "${usage.lastModelUsed} • ${usage.lastAgentUsed.code}", JarvisCyan)
                    }
                }
            }

            @Composable
            fun ConnectivityCard(modifier: Modifier = Modifier) {
                Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeaderText("Connectivity & Capability Audit", Modifier.padding(horizontal = 4.dp))
                    HudGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        MetricRow("Microphone / Camera", "${if (telemetry.hasMicPermission) "OK" else "Denied"} / ${if (telemetry.hasCameraPermission) "OK" else "Denied"}")
                        MetricRow("Notification Access", if (telemetry.hasNotificationListener) "Enabled" else "Off", if (telemetry.hasNotificationListener) JarvisEmerald else JarvisAmber)
                        MetricRow("Accessibility UI Control", if (a11yConnected) "Enabled" else "Off (Optional)", if (a11yConnected) JarvisEmerald else JarvisIce)
                        MetricRow("System Brightness Write", if (telemetry.canWriteSettings) "Granted" else "Restricted", if (telemetry.canWriteSettings) JarvisEmerald else JarvisAmber)
                        netCheck?.let { nc ->
                            MetricRow("Ping Reachability", nc.message, if (nc.reachable) JarvisEmerald else JarvisCoral)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { viewModel.runNetworkDiagnostics() }
                                    .testTag("diag_ping_btn"),
                                shape = RoundedCornerShape(10.dp),
                                color = JarvisCyan.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, JarvisBorderBright)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("TEST NETWORK PING", style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { viewModel.appLauncher.openSystemSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS) },
                                shape = RoundedCornerShape(10.dp),
                                color = JarvisGlass,
                                border = BorderStroke(1.dp, JarvisBorderSubtle)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("ACCESSIBILITY", style = MaterialTheme.typography.labelSmall, color = JarvisIce)
                                }
                            }
                        }
                    }
                }
            }

            @Composable
            fun BackupCard(modifier: Modifier = Modifier) {
                Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeaderText("Memory & Config Backup / Export", Modifier.padding(horizontal = 4.dp))
                    HudGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { exportBackupLauncher.launch("ultron_backup.json") }
                                    .testTag("diag_export_backup_btn"),
                                shape = RoundedCornerShape(10.dp),
                                color = JarvisEmerald.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, JarvisEmerald)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("EXPORT BACKUP", style = MaterialTheme.typography.labelSmall, color = JarvisEmerald)
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { importBackupLauncher.launch(arrayOf("application/json", "*/*")) }
                                    .testTag("diag_import_backup_btn"),
                                shape = RoundedCornerShape(10.dp),
                                color = JarvisGlass,
                                border = BorderStroke(1.dp, JarvisBorderBright)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("RESTORE BACKUP", style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clickable { exportDiagLauncher.launch("ultron_diagnostics.json") },
                            shape = RoundedCornerShape(10.dp),
                            color = JarvisCyan.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, JarvisBorderBright)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("EXPORT DIAGNOSTIC JSON REPORT", style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite)
                            }
                        }
                    }
                }
            }

            @Composable
            fun CrashCard(modifier: Modifier = Modifier) {
                Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeaderText("Crash Handler & Recent Events", Modifier.padding(horizontal = 4.dp))
                    HudGlassCard(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        borderColor = if (lastCrash != null) JarvisCoral else JarvisBorderSubtle
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("LAST UNCAUGHT CRASH", style = MaterialTheme.typography.labelLarge, color = JarvisArcWhite)
                            StatusPill(label = if (lastCrash != null) "CAPTURED" else "CLEAN", color = if (lastCrash != null) JarvisCoral else JarvisEmerald)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            lastCrash?.take(700) ?: "No unhandled exceptions recorded since last clear.",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (lastCrash != null) JarvisCoral else JarvisTextSecondary
                        )
                        if (lastCrash != null) {
                            Spacer(Modifier.height(6.dp))
                            Surface(
                                modifier = Modifier.fillMaxWidth().height(48.dp).clickable { viewModel.clearCrashReport() },
                                shape = RoundedCornerShape(8.dp),
                                color = JarvisGlass,
                                border = BorderStroke(1.dp, JarvisCoral)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("CLEAR CRASH LOG", style = MaterialTheme.typography.labelSmall, color = JarvisCoral)
                                }
                            }
                        }
                    }
                }
            }

            if (wideLandscape) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TelemetryCard(Modifier.weight(1f))
                    ConnectivityCard(Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BackupCard(Modifier.weight(1f))
                    CrashCard(Modifier.weight(1f))
                }
                events.take(8).chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { ev ->
                            val (kind, advice) = DiagnosticsEngine.classifyErrorRecovery(ev.details)
                            HudGlassCard(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                                Text("${ev.category} • ${ev.severity} • $kind", style = MaterialTheme.typography.labelSmall, color = JarvisAmber)
                                Text(ev.title, style = MaterialTheme.typography.titleMedium, color = JarvisArcWhite)
                                Text(ev.details, style = MaterialTheme.typography.bodySmall, color = JarvisTextSecondary)
                                Text("Recovery: $advice", style = MaterialTheme.typography.labelSmall, color = JarvisIce)
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            } else {
                TelemetryCard(Modifier.fillMaxWidth())
                ConnectivityCard(Modifier.fillMaxWidth())
                BackupCard(Modifier.fillMaxWidth())
                CrashCard(Modifier.fillMaxWidth())
                events.take(8).forEach { ev ->
                    val (kind, advice) = DiagnosticsEngine.classifyErrorRecovery(ev.details)
                    HudGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        Text("${ev.category} • ${ev.severity} • $kind", style = MaterialTheme.typography.labelSmall, color = JarvisAmber)
                        Text(ev.title, style = MaterialTheme.typography.titleMedium, color = JarvisArcWhite)
                        Text(ev.details, style = MaterialTheme.typography.bodySmall, color = JarvisTextSecondary)
                        Text("Recovery: $advice", style = MaterialTheme.typography.labelSmall, color = JarvisIce)
                    }
                }
            }

            if (events.isNotEmpty()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                        .height(48.dp)
                        .clickable { viewModel.clearDiagnosticLogs() },
                    shape = RoundedCornerShape(10.dp),
                    color = JarvisGlass,
                    border = BorderStroke(1.dp, JarvisBorderSubtle)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("CLEAR DIAGNOSTIC HISTORY", style = MaterialTheme.typography.labelSmall, color = JarvisTextMuted)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
