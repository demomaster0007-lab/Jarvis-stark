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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.DiagnosticsEngine
import com.example.engine.ThermalLevel
import com.example.engine.UltronPerformanceEngine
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
    performanceEngine: UltronPerformanceEngine? = null,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val localPerf = remember(performanceEngine) {
        performanceEngine ?: UltronPerformanceEngine(context.applicationContext).also { it.refreshNow() }
    }
    val perf by localPerf.snapshot.collectAsStateWithLifecycle()
    val usage by viewModel.aiUsageMetrics.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val events by viewModel.diagnosticEvents.collectAsStateWithLifecycle()
    val auditLog by viewModel.actionAuditLog.collectAsStateWithLifecycle()
    val learningEnabled by viewModel.learningEnabled.collectAsStateWithLifecycle()
    val corrections by viewModel.learnedCorrections.collectAsStateWithLifecycle()
    val lastCrash by viewModel.lastCrashReport.collectAsStateWithLifecycle()
    val netCheck by viewModel.networkDiagnostic.collectAsStateWithLifecycle()
    val a11yConnected by viewModel.accessibilityConnected.collectAsStateWithLifecycle()

    val exportDiagLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportDiagnosticsToUri(uri)
    }

    var backupPassphrase by remember { mutableStateOf("") }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            if (backupPassphrase.trim().length >= 4) {
                viewModel.exportEncryptedBackupToUri(uri, backupPassphrase.trim())
            } else {
                viewModel.exportBackupToUri(uri)
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importBackupFromUriWithPassphrase(uri, backupPassphrase.trim())
        }
    }

    val exportNotesCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) viewModel.exportNotesCsvToUri(uri)
    }

    val exportTaskCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) viewModel.exportTaskLogsCsvToUri(uri)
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
            fun PerformanceCard(modifier: Modifier = Modifier) {
                val fpsColor = when {
                    perf.currentFps <= 0f -> JarvisIce
                    perf.currentFps >= 55f -> JarvisEmerald
                    perf.currentFps >= 40f -> JarvisAmber
                    else -> JarvisCoral
                }
                val thermalColor = when (perf.thermalLevel) {
                    ThermalLevel.NORMAL, ThermalLevel.LIGHT -> JarvisEmerald
                    ThermalLevel.MODERATE -> JarvisAmber
                    ThermalLevel.SEVERE, ThermalLevel.CRITICAL -> JarvisCoral
                    ThermalLevel.UNKNOWN -> JarvisIce
                }
                Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeaderText("Rendering & Hardware Performance", Modifier.padding(horizontal = 4.dp))
                    HudGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp).testTag("diag_perf_card")) {
                        MetricRow(
                            "Live Frame Rate",
                            if (perf.currentFps > 0f) "${"%.1f".format(perf.currentFps)} FPS (${"%.1f".format(perf.avgFrameMs)} ms)" else "Sampling...",
                            fpsColor
                        )
                        MetricRow("Dropped / Sampled Frames", "${perf.droppedFrames} / ${perf.sampledFrames}")
                        MetricRow("Display Refresh Rate", "${perf.displayRefreshHz.toInt()} Hz (Max ${perf.maxSupportedRefreshHz.toInt()} Hz)", JarvisCyan)
                        MetricRow("Thermal Status", perf.thermalLevel.label, thermalColor)
                        MetricRow("JVM Heap Usage", "${perf.usedHeapMb} / ${perf.maxHeapMb} MB")
                        if (perf.systemRamTotalMb > 0L) {
                            MetricRow("System RAM Available", "${perf.systemRamAvailMb} / ${perf.systemRamTotalMb} MB", if (perf.isLowMemory) JarvisCoral else JarvisEmerald)
                        }
                        MetricRow("Active Floating Windows", "${perf.activeWindowCount}")
                        Text(
                            perf.adaptiveQualityNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = JarvisIce
                        )
                        if (perf.fpsHistory.size >= 2) {
                            Spacer(Modifier.height(6.dp))
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                            ) {
                                val pts = perf.fpsHistory
                                val maxVal = maxOf(perf.maxSupportedRefreshHz, pts.maxOrNull() ?: 60f, 60f)
                                val path = Path()
                                pts.forEachIndexed { idx, v ->
                                    val x = if (pts.size <= 1) 0f else idx.toFloat() / (pts.size - 1) * size.width
                                    val y = size.height - (v / maxVal).coerceIn(0f, 1f) * (size.height - 6.dp.toPx()) - 3.dp.toPx()
                                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                }
                                drawLine(
                                    color = JarvisBorderSubtle,
                                    start = Offset(0f, size.height - 1f),
                                    end = Offset(size.width, size.height - 1f),
                                    strokeWidth = 1f
                                )
                                drawPath(
                                    path = path,
                                    color = fpsColor,
                                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }
                        }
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
                        OutlinedTextField(
                            value = backupPassphrase,
                            onValueChange = { backupPassphrase = it },
                            singleLine = true,
                            label = { Text("Backup Passphrase (4+ chars = AES-256-GCM)") },
                            modifier = Modifier.fillMaxWidth().testTag("diag_backup_passphrase")
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable {
                                        val name = if (backupPassphrase.trim().length >= 4) "ultron_encrypted_backup.json" else "ultron_backup.json"
                                        exportBackupLauncher.launch(name)
                                    }
                                    .testTag("diag_export_backup_btn"),
                                shape = RoundedCornerShape(10.dp),
                                color = JarvisEmerald.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, JarvisEmerald)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        if (backupPassphrase.trim().length >= 4) "EXPORT ENCRYPTED" else "EXPORT BACKUP",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = JarvisEmerald
                                    )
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
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { exportNotesCsvLauncher.launch("ultron_notes.csv") }
                                    .testTag("diag_export_notes_csv_btn"),
                                shape = RoundedCornerShape(10.dp),
                                color = JarvisGlass,
                                border = BorderStroke(1.dp, JarvisBorderSubtle)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("NOTES CSV", style = MaterialTheme.typography.labelSmall, color = JarvisIce)
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { exportTaskCsvLauncher.launch("ultron_tasks.csv") }
                                    .testTag("diag_export_tasks_csv_btn"),
                                shape = RoundedCornerShape(10.dp),
                                color = JarvisGlass,
                                border = BorderStroke(1.dp, JarvisBorderSubtle)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("TASKS CSV", style = MaterialTheme.typography.labelSmall, color = JarvisIce)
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

            @Composable
            fun AuditAndLearningCard(modifier: Modifier = Modifier) {
                Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeaderText("Reasoning Audit Log & Feedback", Modifier.padding(horizontal = 4.dp))
                    HudGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                            .testTag("diag_audit_card")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("EXPLICIT FEEDBACK LEARNING", style = MaterialTheme.typography.labelLarge, color = JarvisArcWhite)
                                Text(
                                    "${corrections.size} saved user correction(s) • Local only",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = JarvisTextSecondary
                                )
                            }
                            Switch(
                                checked = learningEnabled,
                                onCheckedChange = { viewModel.setLearningEnabled(it) },
                                modifier = Modifier.testTag("diag_learning_switch")
                            )
                        }
                        if (corrections.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clickable { viewModel.clearLearnedCorrections() },
                                shape = RoundedCornerShape(8.dp),
                                color = JarvisGlass,
                                border = BorderStroke(1.dp, JarvisBorderSubtle)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("CLEAR LEARNED CORRECTIONS", style = MaterialTheme.typography.labelSmall, color = JarvisTextMuted)
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("ACTION AUDIT LOG (${auditLog.size})", style = MaterialTheme.typography.labelLarge, color = JarvisArcWhite)
                            if (auditLog.isNotEmpty()) {
                                Surface(
                                    modifier = Modifier
                                        .height(48.dp)
                                        .clickable { viewModel.clearActionAuditLog() }
                                        .testTag("diag_clear_audit_btn"),
                                    shape = RoundedCornerShape(8.dp),
                                    color = JarvisGlass,
                                    border = BorderStroke(1.dp, JarvisBorderSubtle)
                                ) {
                                    Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                        Text("CLEAR", style = MaterialTheme.typography.labelSmall, color = JarvisTextMuted)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        if (auditLog.isEmpty()) {
                            Text(
                                "No autonomous actions recorded in this session yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = JarvisTextSecondary
                            )
                        } else {
                            auditLog.take(6).forEach { entry ->
                                MetricRow(
                                    "${entry.agentCode} • ${entry.stage.label}",
                                    entry.summary.take(56),
                                    if (entry.verified) JarvisEmerald else JarvisAmber
                                )
                            }
                        }
                    }
                }
            }

            if (wideLandscape) {
                PerformanceCard(Modifier.fillMaxWidth())
                AuditAndLearningCard(Modifier.fillMaxWidth())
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
                PerformanceCard(Modifier.fillMaxWidth())
                AuditAndLearningCard(Modifier.fillMaxWidth())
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
