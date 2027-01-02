package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.UltronUpdateInspector
import com.example.ui.components.MetricRow
import com.example.ui.components.UltronEmptyState
import com.example.ui.components.UltronOptionChipRow
import com.example.ui.components.UltronScaleCard
import com.example.ui.components.UltronSettingsSectionHeader
import com.example.ui.components.UltronTopBar
import com.example.ui.theme.LocalUltronThemeTokens
import com.example.ui.theme.UltronThemeLibrary
import com.example.viewmodel.JarvisViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// 11. ABOUT
@Composable
fun AboutSettingsScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val tokens = LocalUltronThemeTokens.current
    val info = remember(context) { UltronUpdateInspector.getInfo(context) }
    val buildDate = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }

    Column(modifier = Modifier.fillMaxSize()) {
        UltronTopBar(
            title = "About ULTRON",
            subtitle = "Version, credits, source & updates",
            onBack = onBack,
            rightIcon = Icons.Default.SystemUpdate,
            rightContentDescription = "Check updates",
            onRightClick = { viewModel.showBanner("You are running ULTRON v${info.versionName} (build ${info.versionCode}).") }
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            UltronScaleCard {
                Text("ULTRON AI Assistant", style = MaterialTheme.typography.titleLarge, color = tokens.primary)
                Text("Full phone-control companion in Bangla, Banglish, Hindi & English.", style = MaterialTheme.typography.bodyMedium, color = tokens.textSecondary)
                Spacer(Modifier.height(4.dp))
                MetricRow("Version", info.versionName)
                MetricRow("Version Code", info.versionCode.toString())
                MetricRow("Build Date", buildDate)
                MetricRow("Package", context.packageName)
            }
            UltronSettingsSectionHeader("Credits")
            UltronScaleCard {
                Text("Engineered with Jetpack Compose, Material 3, Room, WorkManager, CameraX & Firebase AI Logic.", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
            }
            OutlinedButton(
                onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                },
                shape = RoundedCornerShape(tokens.cornerRadius),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Open GitHub Repository")
            }
            Button(
                onClick = { viewModel.showBanner("ULTRON v${info.versionName} is up to date.") },
                shape = RoundedCornerShape(tokens.cornerRadius),
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("about_check_update_btn")
            ) {
                Icon(Icons.Default.SystemUpdate, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Check for Updates")
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

// 12. HELP & FAQ
@Composable
fun HelpFaqSettingsScreen(
    onBack: () -> Unit,
    onOpenShortcuts: () -> Unit
) {
    val tokens = LocalUltronThemeTokens.current
    val faqs = remember {
        listOf(
            "Hey Ultron wake word kaj kore na keno?" to "Settings → Voice & Speech e always-on toggle ON korun, Mic permission din, ar battery saver OFF rakhun.",
            "ULTRON ki auto SMS ba WhatsApp pathay?" to "Na — privacy o Play Store policy mene sob somoy draft open kore ba confirm dialog dekhay.",
            "Internet na thakle ki kaj korbe?" to "Haan! App open, torch, volume, alarm, time, battery, note o memory offline e chole.",
            "Theme o font kivabe bodlabo?" to "Settings → Theme Studio te 10 ta theme, custom accent color, corner radius (0–28dp) ar light/dark mode ache.",
            "Bangla o Banglish dutoi bojhe?" to "Haan, Bangla, Banglish, Hindi o English auto-detect kore eki bhashay reply ar voice dey.",
            "Deep Research PDF kivabe save korbo?" to "Chat e 'Deep research <topic>' bolun, tarpor result card er PDF button e tap korun.",
            "Proactive Brief dine koybar ase?" to "Hourly check kore kintu dine sorbochho 3 barer beshi notification dey na.",
            "Backup export / import kothay?" to "Settings → Storage page theke JSON backup export ba import korte parben.",
            "App Lock PIN vule gele ki korbo?" to "Privacy & Security page theke notun PIN set korte parben.",
            "Permission missing thakle ki hobe?" to "ULTRON kotha banabe na — sora-sori ek line e bole debe kon permission missing."
        )
    }
    var expandedIdx by remember { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        UltronTopBar(
            title = "Help & FAQ",
            subtitle = "10 common questions & example commands",
            onBack = onBack,
            rightIcon = Icons.Default.Info,
            rightContentDescription = "View shortcuts",
            onRightClick = onOpenShortcuts
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            faqs.forEachIndexed { idx, (q, a) ->
                val expanded = expandedIdx == idx
                UltronScaleCard(
                    onClick = { expandedIdx = if (expanded) -1 else idx },
                    borderColor = if (expanded) tokens.primary else tokens.border
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${idx + 1}. $q",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = tokens.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = tokens.primary
                        )
                    }
                    AnimatedVisibility(visible = expanded) {
                        Text(a, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = onOpenShortcuts,
                shape = RoundedCornerShape(tokens.cornerRadius),
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)
            ) { Text("Ki bhabe bolo — View All Voice Commands") }
            Spacer(Modifier.height(20.dp))
        }
    }
}

// 13. ONBOARDING (4-step wizard)
@Composable
fun OnboardingWizardScreen(
    viewModel: JarvisViewModel,
    onFinish: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val tokens = LocalUltronThemeTokens.current
    var step by remember { mutableIntStateOf(0) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        viewModel.refreshTelemetry()
    }
    val runtimePerms = remember {
        buildList {
            add(Manifest.permission.RECORD_AUDIO)
            add(Manifest.permission.CAMERA)
            add(Manifest.permission.READ_CONTACTS)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
        }.toTypedArray()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("ULTRON SETUP • ${step + 1}/4", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = tokens.primary)
            TextButton(onClick = {
                viewModel.updateSettings { it.copy(onboardingCompleted = true) }
                onFinish()
            }) { Text("Skip", color = tokens.textSecondary) }
        }
        // Progress bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50))
                .background(tokens.border.copy(alpha = 0.35f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((step + 1) / 4f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(tokens.primary)
            )
        }

        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (step) {
                0 -> {
                    Text("Choose Your Language", style = MaterialTheme.typography.titleLarge, color = tokens.textPrimary)
                    Text("ULTRON replies & speaks in your chosen language.", style = MaterialTheme.typography.bodyMedium, color = tokens.textSecondary)
                    UltronOptionChipRow(
                        options = listOf("auto" to "Auto", "bn" to "বাংলা", "en" to "English", "hi" to "हिन्दी"),
                        selectedId = settings.aiLanguage,
                        onSelect = { lang -> viewModel.updateSettings { it.copy(aiLanguage = lang) } }
                    )
                }
                1 -> {
                    Text("Grant Key Permissions", style = MaterialTheme.typography.titleLarge, color = tokens.textPrimary)
                    Text("Mic, camera, contacts & notifications let ULTRON control your phone accurately.", style = MaterialTheme.typography.bodyMedium, color = tokens.textSecondary)
                    Button(
                        onClick = { permLauncher.launch(runtimePerms) },
                        shape = RoundedCornerShape(tokens.cornerRadius),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    ) { Text("Allow Core Permissions") }
                }
                2 -> {
                    Text("Pick Your Look", style = MaterialTheme.typography.titleLarge, color = tokens.textPrimary)
                    Text("You can switch anytime in Theme Studio.", style = MaterialTheme.typography.bodyMedium, color = tokens.textSecondary)
                    UltronThemeLibrary.FLAGSHIP_TEN.take(6).chunked(2).forEach { pair ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { spec ->
                                val active = settings.hudTheme == spec.id
                                UltronScaleCard(
                                    onClick = {
                                        viewModel.updateSettings {
                                            it.copy(
                                                hudTheme = spec.id,
                                                activeThemeJson = spec.serialize(),
                                                themeMode = if (spec.isLightTheme) "LIGHT" else "DARK"
                                            )
                                        }
                                    },
                                    borderColor = if (active) spec.primaryColor else tokens.border,
                                    containerColor = spec.backgroundColor,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                        Text(spec.name, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = spec.textPrimaryColor, maxLines = 1)
                                        if (active) Icon(Icons.Default.Check, null, tint = spec.primaryColor, modifier = Modifier.size(16.dp))
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        spec.swatchColors().forEach { sw ->
                                            Box(modifier = Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(3.dp)).background(sw))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    Text("Try Your First Command", style = MaterialTheme.typography.titleLarge, color = tokens.textPrimary)
                    Text("Tap a sample command to verify ULTRON works instantly.", style = MaterialTheme.typography.bodyMedium, color = tokens.textSecondary)
                    listOf("Battery koto ache?", "Torch on koro", "Ajer weather kemon?").forEach { cmd ->
                        UltronScaleCard(
                            onClick = {
                                viewModel.sendUserMessage(cmd)
                                viewModel.updateSettings { it.copy(onboardingCompleted = true) }
                                onFinish()
                            }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Default.RocketLaunch, null, tint = tokens.primary, modifier = Modifier.size(20.dp))
                                Text("\"$cmd\"", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = tokens.textPrimary)
                            }
                        }
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (step > 0) {
                OutlinedButton(
                    onClick = { step-- },
                    shape = RoundedCornerShape(tokens.cornerRadius),
                    modifier = Modifier.weight(1f).heightIn(min = 50.dp)
                ) { Text("Back") }
            }
            Button(
                onClick = {
                    if (step < 3) step++ else {
                        viewModel.updateSettings { it.copy(onboardingCompleted = true) }
                        onFinish()
                    }
                },
                shape = RoundedCornerShape(tokens.cornerRadius),
                modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("onboarding_next_btn")
            ) { Text(if (step < 3) "Next" else "Get Started") }
        }
    }
}

// 14. LOGS / DIAGNOSTICS
@Composable
fun LogsDiagnosticsSettingsScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit
) {
    val taskLogs by viewModel.taskLogs.collectAsStateWithLifecycle()
    val diagLogs by viewModel.diagnosticEvents.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val tokens = LocalUltronThemeTokens.current
    var tab by remember { mutableStateOf("COMMANDS") }

    fun copyAll() {
        val text = if (tab == "COMMANDS") {
            taskLogs.joinToString("\n") { "[${it.status}] ${it.title}: ${it.resultMessage}" }
        } else {
            diagLogs.joinToString("\n") { "[${it.severity}] ${it.category}: ${it.title} — ${it.details}" }
        }
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("ULTRON Logs", text.ifBlank { "No logs" }))
        viewModel.showBanner("Logs copied to clipboard.")
    }

    Column(modifier = Modifier.fillMaxSize()) {
        UltronTopBar(
            title = "Logs & Diagnostics",
            subtitle = "Commands (${taskLogs.size}) • Errors (${diagLogs.size})",
            onBack = onBack,
            rightIcon = Icons.Default.ContentCopy,
            rightContentDescription = "Copy logs",
            onRightClick = ::copyAll,
            rightTestTag = "logs_copy_all_btn"
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            UltronOptionChipRow(
                options = listOf("COMMANDS" to "Command Log", "ERRORS" to "Error Log"),
                selectedId = tab,
                onSelect = { tab = it },
                testTagPrefix = "logs_tab"
            )
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (tab == "COMMANDS") {
                    if (taskLogs.isEmpty()) {
                        UltronEmptyState(Icons.Default.BugReport, "Kono command log nei.")
                    } else {
                        taskLogs.take(40).forEach { entry ->
                            UltronScaleCard {
                                Text(entry.title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = tokens.textPrimary)
                                Text("${entry.status} • ${entry.resultMessage}", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                            }
                        }
                    }
                } else {
                    if (diagLogs.isEmpty()) {
                        UltronEmptyState(Icons.Default.BugReport, "Kono error log nei — sob thik ache!")
                    } else {
                        diagLogs.take(40).forEach { entry ->
                            UltronScaleCard {
                                Text("${entry.severity} • ${entry.category}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = if (entry.severity.equals("ERROR", true)) MaterialTheme.colorScheme.error else tokens.primary)
                                Text("${entry.title} — ${entry.details}", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                            }
                        }
                    }
                }
            }
            OutlinedButton(
                onClick = {
                    if (tab == "COMMANDS") viewModel.clearTaskLogs() else viewModel.clearDiagnosticLogs()
                    viewModel.showBanner("Logs cleared.")
                },
                shape = RoundedCornerShape(tokens.cornerRadius),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Icon(Icons.Default.DeleteOutline, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (tab == "COMMANDS") "Clear Command Logs" else "Clear Diagnostic Logs")
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}
