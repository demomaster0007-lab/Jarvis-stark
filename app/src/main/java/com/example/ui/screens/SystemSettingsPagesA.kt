package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.UltronAssistantRoleHelper
import com.example.engine.UltronSecureVault
import com.example.ui.components.UltronOptionChipRow
import com.example.ui.components.UltronScaleCard
import com.example.ui.components.UltronSettingsRow
import com.example.ui.components.UltronSettingsSectionHeader
import com.example.ui.components.UltronTopBar
import com.example.ui.theme.LocalUltronThemeTokens
import com.example.viewmodel.JarvisViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

// 1. GENERAL SETTINGS
@Composable
fun GeneralSettingsScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit,
    onOpenThemeStudio: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val tokens = LocalUltronThemeTokens.current
    var addressTitle by remember(settings.preferredAddressTitle) { mutableStateOf(settings.preferredAddressTitle) }

    Column(modifier = Modifier.fillMaxSize()) {
        UltronTopBar(
            title = "General",
            subtitle = "Language, theme mode, font, sound & haptics",
            onBack = onBack,
            rightIcon = Icons.Default.Palette,
            rightContentDescription = "Open Theme Studio",
            onRightClick = onOpenThemeStudio
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            UltronSettingsSectionHeader("Language")
            UltronOptionChipRow(
                options = listOf("auto" to "Auto", "bn" to "বাংলা", "en" to "English", "hi" to "हिन्दी"),
                selectedId = settings.aiLanguage,
                onSelect = { lang ->
                    viewModel.updateSettings {
                        it.copy(
                            aiLanguage = lang,
                            voiceLanguage = when (lang) {
                                "bn" -> "bn-IN"
                                "hi" -> "hi-IN"
                                else -> "en-IN"
                            }
                        )
                    }
                    viewModel.showBanner("Language updated.")
                },
                testTagPrefix = "general_lang"
            )

            UltronSettingsSectionHeader("Appearance")
            UltronSettingsRow(
                icon = Icons.Default.Palette,
                title = "Theme Studio",
                subtitle = "10 themes, accent color, radius, blur & background",
                badgeText = tokens.spec.name.take(12),
                onClick = onOpenThemeStudio,
                modifier = Modifier.testTag("general_open_theme_studio")
            )
            UltronOptionChipRow(
                options = listOf("SYSTEM" to "System", "DARK" to "Dark", "LIGHT" to "Light"),
                selectedId = settings.themeMode,
                onSelect = { mode -> viewModel.updateSettings { it.copy(themeMode = mode) } },
                testTagPrefix = "general_theme_mode"
            )

            UltronSettingsSectionHeader("Font Size")
            UltronOptionChipRow(
                options = listOf("SMALL" to "Small", "MEDIUM" to "Medium", "LARGE" to "Large"),
                selectedId = settings.fontSizePreset,
                onSelect = { sz -> viewModel.updateSettings { it.copy(fontSizePreset = sz) } },
                testTagPrefix = "general_font_size"
            )

            UltronSettingsSectionHeader("Screen Orientation")
            UltronOptionChipRow(
                options = listOf(
                    "PORTRAIT" to "Portrait",
                    "AUTO" to "Auto-rotate",
                    "LANDSCAPE" to "Landscape"
                ),
                selectedId = settings.orientationMode,
                onSelect = { mode -> viewModel.updateSettings { it.copy(orientationMode = mode) } },
                testTagPrefix = "general_orientation"
            )

            UltronSettingsSectionHeader("Feedback")
            SettingsToggleCard(
                title = "UI Sound Effects",
                subtitle = "Subtle audio cues on assistant actions",
                checked = settings.soundEffectsEnabled,
                onCheckedChange = { v -> viewModel.updateSettings { it.copy(soundEffectsEnabled = v) } },
                testTag = "general_sound_switch"
            )
            SettingsToggleCard(
                title = "Haptic Feedback",
                subtitle = "Light tactile tick when tapping cards & controls",
                checked = settings.hapticsEnabled,
                onCheckedChange = { v -> viewModel.updateSettings { it.copy(hapticsEnabled = v) } },
                testTag = "general_haptics_switch"
            )

            UltronSettingsSectionHeader("Greeting Title")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = addressTitle,
                    onValueChange = { addressTitle = it },
                    label = { Text("Call you as") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        viewModel.updateSettings { it.copy(preferredAddressTitle = addressTitle.trim().ifBlank { "sir" }) }
                        viewModel.showBanner("Greeting title saved.")
                    },
                    shape = RoundedCornerShape(tokens.cornerRadius),
                    modifier = Modifier.heightIn(min = 52.dp)
                ) { Text("Save") }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

// 2. VOICE & SPEECH
@Composable
fun VoiceSpeechSettingsScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit,
    onOpenChooseVoice: () -> Unit = {}
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val voices by viewModel.availableVoices.collectAsStateWithLifecycle()
    val wakeRunning by viewModel.isWakeServiceRunning.collectAsStateWithLifecycle()
    val tokens = LocalUltronThemeTokens.current
    var wakePhrase by remember(settings.wakeWordPhrase) { mutableStateOf(settings.wakeWordPhrase) }

    Column(modifier = Modifier.fillMaxSize()) {
        UltronTopBar(
            title = "Voice & Speech",
            subtitle = "TTS voice, speed, pitch, wake word & mic test",
            onBack = onBack,
            rightIcon = Icons.Default.Mic,
            rightContentDescription = "Test microphone",
            onRightClick = { viewModel.startVoiceInput() }
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            UltronSettingsSectionHeader("Voice Output")
            UltronSettingsRow(
                icon = Icons.Default.AutoAwesome,
                title = "Choose a voice",
                subtitle = "Natural AI voices (Flare, Puck, Charon, Kore, Fenrir, Aoede, Leda, Orus, Zephyr)",
                badgeText = "${settings.geminiVoiceName} • ${"%.2f".format(settings.speechSpeed).trimEnd('0').trimEnd('.')}x",
                onClick = onOpenChooseVoice,
                modifier = Modifier.testTag("voice_open_choose_voice")
            )
            SettingsToggleCard(
                title = "Natural Gemini Voice (TTS)",
                subtitle = "Use warm human-like AI voice first; falls back to best device voice offline",
                checked = settings.useGeminiTts,
                onCheckedChange = { v -> viewModel.updateSettings { it.copy(useGeminiTts = v) } },
                testTag = "voice_gemini_tts_switch"
            )
            SettingsToggleCard(
                title = "Auto-Speak Replies",
                subtitle = "Read every ULTRON response aloud in matching language",
                checked = settings.autoSpeakReplies,
                onCheckedChange = { v -> viewModel.updateSettings { it.copy(autoSpeakReplies = v) } }
            )
            UltronScaleCard {
                Text("Speaking Speed • ${"%.2f".format(settings.speechSpeed)}x", style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary)
                Slider(
                    value = settings.speechSpeed,
                    onValueChange = { v -> viewModel.updateSettings { it.copy(speechSpeed = v) } },
                    valueRange = 0.65f..1.5f,
                    colors = SliderDefaults.colors(thumbColor = tokens.primary, activeTrackColor = tokens.primary)
                )
                Text("Pitch • ${"%.2f".format(settings.speechPitch)}", style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary)
                Slider(
                    value = settings.speechPitch,
                    onValueChange = { v -> viewModel.updateSettings { it.copy(speechPitch = v) } },
                    valueRange = 0.65f..1.25f,
                    colors = SliderDefaults.colors(thumbColor = tokens.primary, activeTrackColor = tokens.primary)
                )
            }

            UltronSettingsSectionHeader("Select TTS Voice (${voices.size})")
            if (voices.isEmpty()) {
                Text("No system TTS voices reported yet.", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
            } else {
                voices.take(8).forEach { voice ->
                    val active = settings.selectedVoiceName == voice.name
                    UltronScaleCard(
                        onClick = {
                            viewModel.updateSettings { it.copy(selectedVoiceName = voice.name, voiceLanguage = voice.localeTag) }
                            viewModel.showBanner("Voice set: ${voice.label}")
                        },
                        borderColor = if (active) tokens.primary else tokens.border
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(voice.label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = tokens.textPrimary)
                                Text(voice.localeTag, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                            }
                            if (active) Icon(Icons.Default.CheckCircle, "Active", tint = tokens.primary)
                        }
                    }
                }
            }

            UltronSettingsSectionHeader("Wake Word & Standby")
            OutlinedTextField(
                value = wakePhrase,
                onValueChange = { wakePhrase = it },
                label = { Text("Wake phrase") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            SettingsToggleCard(
                title = "Always-On Listening (Hey Ultron)",
                subtitle = "Runs foreground mic service (turn off battery saver for reliability)",
                checked = wakeRunning,
                onCheckedChange = { enabled ->
                    viewModel.updateSettings { it.copy(wakeWordPhrase = wakePhrase.ifBlank { "Hey Ultron" }, wakeWordEnabled = enabled) }
                    viewModel.setWakeServiceEnabled(enabled)
                },
                testTag = "voice_always_listen_switch"
            )
            Button(
                onClick = { viewModel.startVoiceInput() },
                shape = RoundedCornerShape(tokens.cornerRadius),
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("voice_mic_test_btn")
            ) {
                Icon(Icons.Default.Mic, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Test Microphone Now")
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

// 3. AI MODELS
@Composable
fun AiModelsSettingsScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val geminiStatus by viewModel.geminiHealthStatus.collectAsStateWithLifecycle()
    val tokens = LocalUltronThemeTokens.current
    val context = LocalContext.current
    val vault = remember(context) { UltronSecureVault(context) }
    var fallbackKey by remember { mutableStateOf(vault.getSecret("fallback_ai_api_key").orEmpty()) }
    var showKey by remember { mutableStateOf(false) }
    var lastLatencyMs by remember { mutableLongStateOf(-1L) }
    var testStartMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(geminiStatus) {
        if (testStartMs > 0L && !geminiStatus.contains("Testing", ignoreCase = true) && !geminiStatus.contains("Checking", ignoreCase = true)) {
            lastLatencyMs = (System.currentTimeMillis() - testStartMs).coerceAtLeast(1L)
            testStartMs = 0L
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        UltronTopBar(
            title = "AI Models",
            subtitle = "Gemini main, fallback provider, tuning & latency",
            onBack = onBack,
            rightIcon = Icons.Default.AutoAwesome,
            rightContentDescription = "Test AI connection",
            onRightClick = {
                testStartMs = System.currentTimeMillis()
                viewModel.testGeminiConnection()
            }
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            UltronSettingsSectionHeader("Gemini Primary Model")
            UltronOptionChipRow(
                options = listOf(
                    "gemini-4-hydrogen" to "Hydrogen",
                    "gemini-3.5-flash-lite" to "Flash Lite",
                    "gemini-3.8-flash" to "Flash 3.8"
                ),
                selectedId = settings.preferredModel,
                onSelect = { model -> viewModel.updateSettings { it.copy(preferredModel = model) } },
                testTagPrefix = "ai_primary_model"
            )

            UltronSettingsSectionHeader("Fallback Provider")
            UltronOptionChipRow(
                options = listOf(
                    "GROQ" to "Groq",
                    "OPENAI_COMPATIBLE" to "OpenAI API",
                    "OLLAMA_LOCAL" to "Ollama Local",
                    "NONE" to "None"
                ),
                selectedId = settings.fallbackAiProvider,
                onSelect = { p -> viewModel.updateSettings { it.copy(fallbackAiProvider = p) } },
                testTagPrefix = "ai_fallback_provider"
            )

            OutlinedTextField(
                value = fallbackKey,
                onValueChange = { fallbackKey = it },
                label = { Text("Fallback API Key (stored in Secure Vault)") },
                singleLine = true,
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showKey = !showKey }) {
                        Icon(if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility, "Toggle visibility")
                    }
                },
                modifier = Modifier.fillMaxWidth().testTag("ai_fallback_key_input")
            )
            OutlinedButton(
                onClick = {
                    vault.putSecret("fallback_ai_api_key", fallbackKey.trim())
                    viewModel.showBanner("Fallback key saved securely.")
                },
                shape = RoundedCornerShape(tokens.cornerRadius),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text("Save Key to Encrypted Vault") }

            UltronSettingsSectionHeader("Generation Tuning")
            UltronScaleCard {
                Text("Temperature • ${"%.1f".format(settings.aiTemperature)}", style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary)
                Slider(
                    value = settings.aiTemperature,
                    onValueChange = { v -> viewModel.updateSettings { it.copy(aiTemperature = v) } },
                    valueRange = 0.0f..1.5f,
                    colors = SliderDefaults.colors(thumbColor = tokens.primary, activeTrackColor = tokens.primary)
                )
                Spacer(Modifier.height(4.dp))
                Text("Response Length", style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary)
                Spacer(Modifier.height(6.dp))
                UltronOptionChipRow(
                    options = listOf("SHORT" to "Short", "MEDIUM" to "Medium", "LONG" to "Long"),
                    selectedId = settings.aiResponseLength,
                    onSelect = { len -> viewModel.updateSettings { it.copy(aiResponseLength = len) } },
                    testTagPrefix = "ai_resp_len"
                )
            }

            UltronSettingsSectionHeader("Connection Status & Latency")
            UltronScaleCard {
                Text(geminiStatus, style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary)
                if (lastLatencyMs > 0L) {
                    Text("Last latency: ${lastLatencyMs} ms", style = MaterialTheme.typography.bodySmall, color = tokens.primary)
                }
            }
            Button(
                onClick = {
                    testStartMs = System.currentTimeMillis()
                    viewModel.testGeminiConnection()
                },
                shape = RoundedCornerShape(tokens.cornerRadius),
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("ai_test_connection_btn")
            ) {
                Icon(Icons.Default.Refresh, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Test Connection & Measure Latency")
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

// 4. PERMISSIONS CENTER
@Composable
fun PermissionsCenterScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val tokens = LocalUltronThemeTokens.current
    var refreshKey by remember { mutableStateOf(0) }
    val snap = remember(context, refreshKey) { UltronAssistantRoleHelper.snapshot(context) }

    val allRuntime = remember {
        buildList {
            add(Manifest.permission.RECORD_AUDIO)
            add(Manifest.permission.CALL_PHONE)
            add(Manifest.permission.READ_CONTACTS)
            add(Manifest.permission.SEND_SMS)
            add(Manifest.permission.CAMERA)
            add(Manifest.permission.READ_CALENDAR)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
    }
    val reqAllLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        refreshKey++
        viewModel.refreshTelemetry()
    }

    fun openAppSettings() {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    val rows = listOf(
        Triple("Microphone", snap.hasMicPermission) { openAppSettings() },
        Triple("Phone Calls", snap.hasPhonePermission) { openAppSettings() },
        Triple("Contacts", snap.hasContactsPermission) { openAppSettings() },
        Triple("SMS Drafts & Send", snap.hasSmsPermission) { openAppSettings() },
        Triple("Camera & Vision", snap.hasCameraPermission) { openAppSettings() },
        Triple("Notifications", snap.hasPostNotifications) { openAppSettings() },
        Triple("Modify System Settings", snap.hasWriteSettings) {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        },
        Triple("Notification Access", snap.hasNotificationListener) {
            runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        },
        Triple("Accessibility Service", snap.hasAccessibility) {
            runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        },
        Triple("Display Over Other Apps", snap.hasOverlayPermission) {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        },
        Triple("Battery Optimization Bypass", snap.isIgnoringBatteryOptimizations) {
            runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    )

    Column(modifier = Modifier.fillMaxSize()) {
        UltronTopBar(
            title = "Permissions Center",
            subtitle = "${rows.count { it.second }}/${rows.size} granted",
            onBack = onBack,
            rightIcon = Icons.Default.Refresh,
            rightContentDescription = "Refresh permissions",
            onRightClick = {
                refreshKey++
                viewModel.refreshTelemetry()
            }
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { reqAllLauncher.launch(allRuntime) },
                shape = RoundedCornerShape(tokens.cornerRadius),
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("permissions_request_all_btn")
            ) {
                Icon(Icons.Default.Security, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Request All Runtime Permissions")
            }

            rows.forEach { (label, granted, action) ->
                UltronScaleCard(borderColor = if (granted) Color(0xFF10B981).copy(alpha = 0.5f) else tokens.border) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = if (granted) Icons.Default.CheckCircle else Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = if (granted) Color(0xFF10B981) else Color(0xFFF59E0B),
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = tokens.textPrimary)
                                Text(if (granted) "Granted" else "Missing", style = MaterialTheme.typography.bodySmall, color = if (granted) Color(0xFF10B981) else tokens.textSecondary)
                            }
                        }
                        OutlinedButton(
                            onClick = { action() },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Open", style = MaterialTheme.typography.labelMedium) }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

// 5. STORAGE
@Composable
fun StorageSettingsScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val tokens = LocalUltronThemeTokens.current
    val scope = rememberCoroutineScope()

    var dbBytes by remember { mutableLongStateOf(0L) }
    var cacheBytes by remember { mutableLongStateOf(0L) }
    var filesBytes by remember { mutableLongStateOf(0L) }

    fun dirSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    fun refreshSizes() {
        scope.launch(Dispatchers.IO) {
            val db = context.getDatabasePath("jarvis_db").length()
            val cache = dirSize(context.cacheDir)
            val files = dirSize(context.filesDir)
            withContext(Dispatchers.Main) {
                dbBytes = db
                cacheBytes = cache
                filesBytes = files
            }
        }
    }

    LaunchedEffect(Unit) { refreshSizes() }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.exportBackupToUri(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importBackupFromUri(uri)
    }

    val totalBytes = (dbBytes + cacheBytes + filesBytes).coerceAtLeast(1L)
    fun fmtMb(b: Long): String = "%.2f MB".format(b / (1024.0 * 1024.0))

    Column(modifier = Modifier.fillMaxSize()) {
        UltronTopBar(
            title = "Storage",
            subtitle = "Total: ${fmtMb(dbBytes + cacheBytes + filesBytes)}",
            onBack = onBack,
            rightIcon = Icons.Default.Refresh,
            rightContentDescription = "Refresh storage",
            onRightClick = { refreshSizes() }
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            UltronSettingsSectionHeader("Usage Breakdown")
            listOf(
                Triple("Chat & Database", dbBytes, tokens.primary),
                Triple("App Cache", cacheBytes, Color(0xFFF59E0B)),
                Triple("Vault & Local Files", filesBytes, Color(0xFF10B981))
            ).forEach { (name, bytes, barColor) ->
                val frac = (bytes.toFloat() / totalBytes.toFloat()).coerceIn(0.04f, 1f)
                UltronScaleCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = tokens.textPrimary)
                        Text(fmtMb(bytes), style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50))
                            .background(tokens.border.copy(alpha = 0.3f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(frac)
                                .height(8.dp)
                                .clip(RoundedCornerShape(50))
                                .background(barColor)
                        )
                    }
                }
            }

            UltronSettingsSectionHeader("Cleanup")
            OutlinedButton(
                onClick = {
                    runCatching { context.cacheDir.deleteRecursively() }
                    refreshSizes()
                    viewModel.showBanner("Cache cleared.")
                },
                shape = RoundedCornerShape(tokens.cornerRadius),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("storage_clear_cache_btn")
            ) {
                Icon(Icons.Default.DeleteOutline, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Clear Cache")
            }
            OutlinedButton(
                onClick = {
                    viewModel.clearAllHistory()
                    refreshSizes()
                    viewModel.showBanner("Chat history cleared.")
                },
                shape = RoundedCornerShape(tokens.cornerRadius),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("storage_clear_chat_btn")
            ) {
                Icon(Icons.Default.DeleteOutline, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Clear Chat History")
            }

            UltronSettingsSectionHeader("Backup & Restore")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { exportLauncher.launch("ultron-backup.json") },
                    shape = RoundedCornerShape(tokens.cornerRadius),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Upload, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export")
                }
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/json")) },
                    shape = RoundedCornerShape(tokens.cornerRadius),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Download, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import")
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
internal fun SettingsToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String? = null
) {
    val tokens = LocalUltronThemeTokens.current
    Surface(
        shape = RoundedCornerShape(tokens.cornerRadius),
        color = tokens.surface.copy(alpha = if (tokens.glassBlurEnabled) tokens.surfaceOpacity.coerceIn(0.68f, 1f) else 1f),
        border = BorderStroke(tokens.borderThickness, tokens.border),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = tokens.textPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(checkedTrackColor = tokens.primary),
                modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
            )
        }
    }
}
