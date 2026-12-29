package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.VoiceCoreState
import com.example.ui.components.ArcCoreCanvas
import com.example.ui.components.FloatingHudPanelOverlay
import com.example.ui.components.HolographicPedestalCanvas
import com.example.ui.components.HudGlassCard
import com.example.ui.components.LiveWaveformCanvas
import com.example.ui.components.StatusPill
import com.example.ui.components.UltronAvatarCanvas
import com.example.ui.components.UltronHexEmblemCanvas
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisBorderBright
import com.example.ui.theme.JarvisBorderSubtle
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisGlass
import com.example.ui.theme.JarvisGlassStrong
import com.example.ui.theme.JarvisIce
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.JarvisVoid
import com.example.ui.theme.UltronCrimson
import com.example.viewmodel.FloatingHudPanel
import com.example.viewmodel.JarvisViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MainCoreScreen(
    viewModel: JarvisViewModel,
    onOpenVoice: () -> Unit,
    onOpenVision: () -> Unit,
    onNavigate: (String) -> Unit = {}
) {
    val coreState by viewModel.coreState.collectAsStateWithLifecycle()
    val rms by viewModel.rmsLevel.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val taskLogs by viewModel.taskLogs.collectAsStateWithLifecycle()
    val notificationsLog by viewModel.notificationsLog.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
    val isThinking by viewModel.isThinking.collectAsStateWithLifecycle()
    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val recognitionStatus by viewModel.recognitionStatus.collectAsStateWithLifecycle()
    val aiError by viewModel.aiError.collectAsStateWithLifecycle()
    val voiceError by viewModel.voiceError.collectAsStateWithLifecycle()
    val geminiStatus by viewModel.geminiHealthStatus.collectAsStateWithLifecycle()
    val activeAgent by viewModel.activeAgent.collectAsStateWithLifecycle()
    val proactiveHint by viewModel.proactiveHint.collectAsStateWithLifecycle()
    val a11yConnected by viewModel.accessibilityConnected.collectAsStateWithLifecycle()
    val isWakeServiceRunning by viewModel.isWakeServiceRunning.collectAsStateWithLifecycle()
    val isWakeMicMonitoring by viewModel.isWakeMicMonitoring.collectAsStateWithLifecycle()
    val isWakePrivacyMuted by viewModel.isWakePrivacyMuted.collectAsStateWithLifecycle()
    val wakeStandbyStatus by viewModel.wakeStandbyStatus.collectAsStateWithLifecycle()
    val liveWakeRms by viewModel.liveWakeRms.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }
    val currentTime = remember { SimpleDateFormat("hh:mm a  •  EEE, MMM d", Locale.getDefault()).format(Date()) }
    val pendingNotesCount = remember(notes) { notes.count { !it.isCompleted } }
    val ramUsedPct = remember(telemetry.ramTotalGb, telemetry.ramAvailableGb) {
        if (telemetry.ramTotalGb > 0.0) {
            (((telemetry.ramTotalGb - telemetry.ramAvailableGb) / telemetry.ramTotalGb) * 100.0).toInt().coerceIn(0, 100)
        } else 0
    }
    val latestReplyText = remember(messages, streamingReply) {
        streamingReply.ifBlank { messages.lastOrNull { it.role == "model" }?.content.orEmpty() }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshTelemetry()
        if (granted) viewModel.startVoiceInput()
        else viewModel.showBanner("Microphone permission is required for voice commands.")
    }

    val coreLabel = when (coreState) {
        VoiceCoreState.IDLE -> if (isWakeMicMonitoring) "HEY ULTRON" else "STANDBY"
        VoiceCoreState.LISTENING -> "LISTENING"
        VoiceCoreState.THINKING -> "ANALYZING"
        VoiceCoreState.SPEAKING -> "VOCALIZING"
        VoiceCoreState.ERROR -> "ALERT"
    }
    val coreColor = when (coreState) {
        VoiceCoreState.LISTENING -> JarvisEmerald
        VoiceCoreState.THINKING -> UltronCrimson
        VoiceCoreState.SPEAKING -> JarvisIce
        VoiceCoreState.ERROR -> UltronCrimson
        else -> MaterialTheme.colorScheme.primary
    }
    val effectiveLevel = when {
        isSpeaking -> 0.62f
        isListening -> rms
        isWakeMicMonitoring -> liveWakeRms * 0.50f
        else -> rms
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp)
        ) {
            // Futuristic Cockpit Top Status Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    UltronHexEmblemCanvas(
                        modifier = Modifier.size(34.dp),
                        primaryColor = MaterialTheme.colorScheme.primary,
                        accentColor = UltronCrimson
                    )
                    Column {
                        Text(
                            text = "ULTRON",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = JarvisArcWhite
                        )
                        Text(
                            text = "INTELLIGENT OPERATING SYSTEM",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(
                        imageVector = if (telemetry.isOnline) Icons.Default.Wifi else Icons.Default.WifiOff,
                        contentDescription = "Network status",
                        tint = if (telemetry.isOnline) JarvisCyan else UltronCrimson,
                        modifier = Modifier.size(16.dp)
                    )
                    Icon(
                        imageVector = Icons.Default.Bluetooth,
                        contentDescription = "Bluetooth status",
                        tint = if (telemetry.bluetoothEnabled) JarvisCyan else JarvisTextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Icon(
                        imageVector = if (telemetry.isCharging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryStd,
                        contentDescription = "Battery",
                        tint = if (telemetry.isCharging) JarvisEmerald else JarvisArcWhite,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (telemetry.batteryPercent >= 0) "${telemetry.batteryPercent}%" else "--",
                        style = MaterialTheme.typography.labelSmall,
                        color = JarvisArcWhite
                    )
                    IconButton(
                        onClick = { onNavigate("deck") },
                        modifier = Modifier.testTag("home_deck_button")
                    ) {
                        Icon(Icons.Default.Dashboard, contentDescription = "Open Command Deck", tint = JarvisIce)
                    }
                    IconButton(
                        onClick = { viewModel.startNewConversation() },
                        modifier = Modifier.testTag("new_session_button")
                    ) {
                        Icon(Icons.Default.AddComment, contentDescription = "New session", tint = JarvisCyan)
                    }
                }
            }

            // Responsive Cockpit Main Stage (3-column on tablet/landscape, Flanking Wings + Dual-Column Panels on phone)
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val wideLayout = maxWidth >= 600.dp
                val compactHeight = maxHeight < 340.dp
                val heroAvatarSize = if (compactHeight) {
                    (maxHeight * 0.43f).coerceIn(104.dp, 152.dp)
                } else {
                    208.dp
                }

                if (wideLayout) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.95f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LeftSystemStatusPanel(telemetry, ramUsedPct, geminiStatus, isWakeServiceRunning) {
                                onNavigate("diagnostics")
                            }
                            LeftQuickAccessPanel(onNavigate = onNavigate) {
                                viewModel.openInInternalBrowser("https://duckduckgo.com")
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1.3f)
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            CentralHeroAvatarStage(
                                avatarStyle = settings.avatarStyle,
                                coreState = coreState,
                                effectiveLevel = effectiveLevel,
                                visualEffects = settings.visualEffects,
                                coreColor = coreColor,
                                coreLabel = coreLabel,
                                avatarSize = heroAvatarSize,
                                compact = compactHeight,
                                onTapAvatar = {
                                    when {
                                        isSpeaking -> viewModel.stopSpeaking()
                                        isListening -> viewModel.stopVoiceInput()
                                        telemetry.hasMicPermission -> viewModel.startVoiceInput()
                                        else -> micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                statusHeadline = when {
                                    isListening && partialTranscript.isNotBlank() -> "\"$partialTranscript\""
                                    isListening -> recognitionStatus
                                    isThinking -> "Analyzing via ${activeAgent.displayName}..."
                                    latestReplyText.isNotBlank() -> latestReplyText
                                    isWakeMicMonitoring -> "Say \"Hey ULTRON\" — Ready to assist"
                                    else -> "Say \"Hey ULTRON\" or tap core • $currentTime"
                                },
                                isErrorStatus = voiceError != null || aiError != null
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(0.95f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RightVoiceStatusPanel(
                                isListening = isListening,
                                isWakeRunning = isWakeServiceRunning,
                                isWakeMonitoring = isWakeMicMonitoring,
                                isPrivacyMuted = isWakePrivacyMuted,
                                wakeStandbyStatus = wakeStandbyStatus,
                                onOpenVoice = onOpenVoice,
                                onToggleMute = { viewModel.toggleWakePrivacyMute() }
                            )
                            RightIntelligenceTasksPanel(
                                activeAgentName = activeAgent.displayName,
                                pendingNotesCount = pendingNotesCount,
                                recentTaskCount = taskLogs.size,
                                a11yConnected = a11yConnected,
                                notifCount = notificationsLog.size,
                                isBusy = isThinking || isSpeaking,
                                onCancelActive = { viewModel.cancelOngoingTask(spokenFeedback = false) },
                                onOpenTasks = { onNavigate("task_manager") },
                                onOpenVision = onOpenVision,
                                onOpenNotifications = { onNavigate("notifications") }
                            )
                        }
                    }
                } else {
                    // Phone Portrait Futuristic HUD Cockpit
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Flanking Left Wing + Center 3D Humanoid AI Core + Right Wing
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // Compact Left Flanking Telemetry Wing
                            HudGlassCard(
                                modifier = Modifier
                                    .weight(0.74f)
                                    .clickable { viewModel.toggleFloatingPanel(FloatingHudPanel.TELEMETRY_MATRIX) }
                                    .testTag("hero_left_wing"),
                                borderColor = JarvisBorderSubtle,
                                cornerAccent = MaterialTheme.colorScheme.primary
                            ) {
                                Text("SYS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Text("RAM $ramUsedPct%", style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite, maxLines = 1)
                                Text("${telemetry.batteryTempC.toInt()}°C", style = MaterialTheme.typography.labelSmall, color = JarvisEmerald, maxLines = 1)
                                Text(telemetry.networkType.uppercase(), style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }

                            // Center 3D Humanoid AI Avatar + Holographic Rings
                            CentralAvatarOrbOnly(
                                avatarStyle = settings.avatarStyle,
                                coreState = coreState,
                                effectiveLevel = effectiveLevel,
                                visualEffects = settings.visualEffects,
                                avatarSize = 186.dp,
                                onTapAvatar = {
                                    when {
                                        isSpeaking -> viewModel.stopSpeaking()
                                        isListening -> viewModel.stopVoiceInput()
                                        telemetry.hasMicPermission -> viewModel.startVoiceInput()
                                        else -> micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            )

                            // Compact Right Flanking Voice & Agent Wing
                            HudGlassCard(
                                modifier = Modifier
                                    .weight(0.74f)
                                    .clickable { onOpenVoice() }
                                    .testTag("hero_right_wing"),
                                borderColor = if (isWakeMicMonitoring) JarvisEmerald.copy(alpha = 0.65f) else JarvisBorderSubtle,
                                cornerAccent = if (isThinking || isWakePrivacyMuted) UltronCrimson else MaterialTheme.colorScheme.primary
                            ) {
                                Text(coreLabel, style = MaterialTheme.typography.labelSmall, color = coreColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(activeAgent.code, style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite, maxLines = 1)
                                Text(
                                    text = if (isWakePrivacyMuted) "MUTED" else if (isWakeMicMonitoring) "HEY ULTRON" else "VOICE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isWakePrivacyMuted) UltronCrimson else JarvisEmerald,
                                    maxLines = 1
                                )
                                Text("${pendingNotesCount} TASKS", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary, maxLines = 1)
                            }
                        }

                        // Hero ULTRON Identity, Natural Response Readout, Live Waveform & Holographic Pedestal
                        Text(
                            text = "ULTRON",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = JarvisArcWhite
                        )
                        Text(
                            text = when {
                                voiceError != null -> voiceError.orEmpty()
                                aiError != null -> aiError.orEmpty()
                                isListening && partialTranscript.isNotBlank() -> "\"$partialTranscript\""
                                isListening -> recognitionStatus
                                isThinking -> "Processing via ${activeAgent.displayName}..."
                                latestReplyText.isNotBlank() -> latestReplyText
                                isWakeMicMonitoring -> "Listening for \"Hey ULTRON\" • Ready to assist"
                                else -> "I am online, ${settings.preferredAddressTitle}. Ready for commands."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (voiceError != null || aiError != null) UltronCrimson else JarvisTextSecondary,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 2.dp)
                                .clickable { if (latestReplyText.isNotBlank()) onNavigate("chat") }
                        )

                        LiveWaveformCanvas(
                            audioLevel = effectiveLevel,
                            isActive = isListening || isSpeaking || isThinking || isWakeMicMonitoring,
                            accentColor = coreColor,
                            modifier = Modifier
                                .fillMaxWidth(0.76f)
                                .height(26.dp)
                        )
                        HolographicPedestalCanvas(
                            audioLevel = effectiveLevel,
                            isActive = isListening || isSpeaking || isThinking,
                            primaryColor = MaterialTheme.colorScheme.primary,
                            accentColor = UltronCrimson,
                            modifier = Modifier
                                .fillMaxWidth(0.72f)
                                .height(22.dp)
                        )

                        Spacer(Modifier.height(6.dp))

                        // Proactive Intelligence Pill (when enabled)
                        proactiveHint?.let { hint ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 6.dp),
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, JarvisBorderSubtle)
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 10.dp, end = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "PROACTIVE: $hint",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = JarvisIce,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    IconButton(onClick = { viewModel.dismissProactiveHint() }) {
                                        Icon(Icons.Default.Close, contentDescription = "Dismiss hint", tint = JarvisIce, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }

                        // Dual-Column Left & Right Interactive Holographic Dashboard Panels
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                LeftSystemStatusPanel(telemetry, ramUsedPct, geminiStatus, isWakeServiceRunning) {
                                    onNavigate("diagnostics")
                                }
                                LeftQuickAccessPanel(onNavigate = onNavigate) {
                                    viewModel.openInInternalBrowser("https://duckduckgo.com")
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RightVoiceStatusPanel(
                                    isListening = isListening,
                                    isWakeRunning = isWakeServiceRunning,
                                    isWakeMonitoring = isWakeMicMonitoring,
                                    isPrivacyMuted = isWakePrivacyMuted,
                                    wakeStandbyStatus = wakeStandbyStatus,
                                    onOpenVoice = onOpenVoice,
                                    onToggleMute = { viewModel.toggleWakePrivacyMute() }
                                )
                                RightIntelligenceTasksPanel(
                                    activeAgentName = activeAgent.displayName,
                                    pendingNotesCount = pendingNotesCount,
                                    recentTaskCount = taskLogs.size,
                                    a11yConnected = a11yConnected,
                                    notifCount = notificationsLog.size,
                                    isBusy = isThinking || isSpeaking,
                                    onCancelActive = { viewModel.cancelOngoingTask(spokenFeedback = false) },
                                    onOpenTasks = { onNavigate("task_manager") },
                                    onOpenVision = onOpenVision,
                                    onOpenNotifications = { onNavigate("notifications") }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }

            // Quick Multilingual Suggestion Chips + Voice/Text Command Bar
            val suggestions = listOf(
                "ULTRON, ekta gaan banao",
                "Play relaxing music",
                "Search for latest technology news",
                "Battery aur storage check karo",
                "Daily briefing"
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                suggestions.forEach { chipText ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = JarvisGlass,
                        border = BorderStroke(1.dp, JarvisBorderSubtle),
                        modifier = Modifier
                            .height(48.dp)
                            .clickable { viewModel.sendUserMessage(chipText) }
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                            Text(chipText, style = MaterialTheme.typography.labelMedium, color = JarvisIce, maxLines = 1)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            "Speak or ask ULTRON...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = JarvisTextMuted
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("command_input_field"),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = JarvisBorderSubtle,
                        focusedContainerColor = JarvisGlassStrong,
                        unfocusedContainerColor = JarvisGlass,
                        focusedTextColor = JarvisArcWhite,
                        unfocusedTextColor = JarvisTextPrimary,
                        cursorColor = MaterialTheme.colorScheme.primary
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = {
                        if (inputText.isNotBlank()) {
                            viewModel.sendUserMessage(inputText)
                            inputText = ""
                        }
                    })
                )

                Surface(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable {
                            when {
                                isSpeaking -> viewModel.stopSpeaking()
                                isListening -> viewModel.stopVoiceInput()
                                telemetry.hasMicPermission -> viewModel.startVoiceInput()
                                else -> micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                        .testTag("core_mic_button"),
                    shape = CircleShape,
                    color = when {
                        isListening -> JarvisEmerald.copy(alpha = 0.25f)
                        isSpeaking -> UltronCrimson.copy(alpha = 0.25f)
                        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    },
                    border = BorderStroke(1.5.dp, if (isListening) JarvisEmerald else if (isSpeaking) UltronCrimson else MaterialTheme.colorScheme.primary)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = when {
                                isSpeaking -> Icons.Default.Stop
                                isListening -> Icons.Default.MicOff
                                else -> Icons.Default.Mic
                            },
                            contentDescription = if (isListening) "Stop listening" else "Speak to Ultron",
                            tint = if (isListening) JarvisEmerald else if (isSpeaking) UltronCrimson else JarvisArcWhite,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                AnimatedVisibility(visible = inputText.isNotBlank()) {
                    Surface(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable {
                                viewModel.sendUserMessage(inputText)
                                inputText = ""
                            }
                            .testTag("send_command_button"),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send command", tint = JarvisVoid, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }

        FloatingHudPanelOverlay(
            viewModel = viewModel,
            onNavigateRoute = { route ->
                when (route) {
                    "voice" -> onOpenVoice()
                    "vision" -> onOpenVision()
                    else -> onNavigate(route)
                }
            }
        )
    }
}

@Composable
private fun CentralAvatarOrbOnly(
    avatarStyle: String,
    coreState: VoiceCoreState,
    effectiveLevel: Float,
    visualEffects: String,
    avatarSize: androidx.compose.ui.unit.Dp,
    onTapAvatar: () -> Unit
) {
    val coreMod = Modifier
        .size(avatarSize)
        .clickable(onClick = onTapAvatar)
        .testTag("ai_core_orb")

    if (avatarStyle == "CORE") {
        ArcCoreCanvas(
            state = coreState,
            audioLevel = effectiveLevel,
            visualEffects = visualEffects,
            modifier = coreMod
        )
    } else {
        UltronAvatarCanvas(
            state = coreState,
            audioLevel = effectiveLevel,
            feminineProfile = avatarStyle == "AVATAR_FEMALE",
            accentPrimary = MaterialTheme.colorScheme.primary,
            visualEffects = visualEffects,
            modifier = coreMod
        )
    }
}

@Composable
private fun CentralHeroAvatarStage(
    avatarStyle: String,
    coreState: VoiceCoreState,
    effectiveLevel: Float,
    visualEffects: String,
    coreColor: Color,
    coreLabel: String,
    avatarSize: androidx.compose.ui.unit.Dp,
    compact: Boolean,
    statusHeadline: String,
    isErrorStatus: Boolean,
    onTapAvatar: () -> Unit
) {
    CentralAvatarOrbOnly(
        avatarStyle = avatarStyle,
        coreState = coreState,
        effectiveLevel = effectiveLevel,
        visualEffects = visualEffects,
        avatarSize = avatarSize,
        onTapAvatar = onTapAvatar
    )
    StatusPill(label = coreLabel, color = coreColor)
    Spacer(Modifier.height(if (compact) 2.dp else 4.dp))
    Text(
        text = "ULTRON",
        style = (if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineLarge)
            .copy(fontWeight = FontWeight.Bold),
        color = JarvisArcWhite
    )
    Text(
        text = statusHeadline,
        style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
        color = if (isErrorStatus) UltronCrimson else JarvisTextSecondary,
        textAlign = TextAlign.Center,
        maxLines = if (compact) 1 else 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = 8.dp)
    )
    Spacer(Modifier.height(if (compact) 2.dp else 6.dp))
    LiveWaveformCanvas(
        audioLevel = effectiveLevel,
        isActive = coreState != VoiceCoreState.IDLE,
        accentColor = coreColor,
        modifier = Modifier
            .fillMaxWidth(0.85f)
            .height(if (compact) 16.dp else 28.dp)
    )
    HolographicPedestalCanvas(
        audioLevel = effectiveLevel,
        isActive = coreState != VoiceCoreState.IDLE,
        primaryColor = MaterialTheme.colorScheme.primary,
        accentColor = UltronCrimson,
        modifier = Modifier
            .fillMaxWidth(0.80f)
            .height(if (compact) 14.dp else 24.dp)
    )
}

@Composable
private fun LeftSystemStatusPanel(
    telemetry: com.example.engine.DeviceTelemetry,
    ramUsedPct: Int,
    geminiStatus: String,
    isWakeRunning: Boolean,
    onOpenDiagnostics: () -> Unit
) {
    HudGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenDiagnostics)
            .testTag("panel_system_status"),
        borderColor = JarvisBorderSubtle,
        cornerAccent = MaterialTheme.colorScheme.primary
    ) {
        Text("SYSTEM STATUS", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(4.dp))
        HudStatLine("AI Core", if ("Online" in geminiStatus || "Ready" in geminiStatus) "Online" else "Local", JarvisEmerald)
        HudStatLine("Voice Engine", if (telemetry.hasMicPermission) "Ready" else "Mic Needed", if (telemetry.hasMicPermission) JarvisEmerald else UltronCrimson)
        HudStatLine("Network", telemetry.networkType, if (telemetry.isOnline) JarvisEmerald else UltronCrimson)
        HudStatLine("Battery", if (telemetry.batteryPercent >= 0) "${telemetry.batteryPercent}%" else "--", JarvisCyan)
        HudStatLine("RAM / Temp", "$ramUsedPct% • ${telemetry.batteryTempC.toInt()}°C", JarvisIce)
        HudStatLine("Standby", if (isWakeRunning) "Active" else "Off", if (isWakeRunning) JarvisEmerald else JarvisTextMuted)
    }
}

@Composable
private fun LeftQuickAccessPanel(
    onNavigate: (String) -> Unit,
    onOpenBrowser: () -> Unit
) {
    HudGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("panel_quick_access"),
        borderColor = JarvisBorderSubtle,
        cornerAccent = MaterialTheme.colorScheme.primary
    ) {
        Text("QUICK ACCESS", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            QuickTileButton(Icons.Default.Apps, "Apps", Modifier.weight(1f)) { onNavigate("app_launcher") }
            QuickTileButton(Icons.Default.FolderOpen, "Files", Modifier.weight(1f)) { onNavigate("file_manager") }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            QuickTileButton(Icons.Default.CameraAlt, "Camera", Modifier.weight(1f)) { onNavigate("vision") }
            QuickTileButton(Icons.Default.Public, "Browser", Modifier.weight(1f), onOpenBrowser)
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            QuickTileButton(Icons.Default.LibraryMusic, "AI Music", Modifier.weight(1f)) { onNavigate("music_studio") }
            QuickTileButton(Icons.Default.SmartDisplay, "Video", Modifier.weight(1f)) { onNavigate("video_player") }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            QuickTileButton(Icons.Default.MusicNote, "Player", Modifier.weight(1f)) { onNavigate("media_player") }
            QuickTileButton(Icons.Default.Search, "AI Search", Modifier.weight(1f)) { onNavigate("universal_search") }
        }
    }
}

@Composable
private fun RightVoiceStatusPanel(
    isListening: Boolean,
    isWakeRunning: Boolean,
    isWakeMonitoring: Boolean,
    isPrivacyMuted: Boolean,
    wakeStandbyStatus: String,
    onOpenVoice: () -> Unit,
    onToggleMute: () -> Unit
) {
    HudGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenVoice)
            .testTag("panel_voice_status"),
        borderColor = if (isPrivacyMuted) UltronCrimson.copy(alpha = 0.65f) else JarvisBorderSubtle,
        cornerAccent = if (isPrivacyMuted) UltronCrimson else MaterialTheme.colorScheme.primary
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = if (isWakeMonitoring) JarvisEmerald else MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            Text("VOICE & WAKE", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = when {
                isListening -> "Listening to command..."
                isPrivacyMuted -> "Privacy Mute Active"
                isWakeMonitoring -> "Listening: \"Hey ULTRON\""
                isWakeRunning -> wakeStandbyStatus
                else -> "Tap to speak or arm standby"
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (isPrivacyMuted) UltronCrimson else JarvisArcWhite,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(6.dp))
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clickable(onClick = onToggleMute)
                .testTag("core_wake_mute_btn"),
            shape = RoundedCornerShape(10.dp),
            color = if (isPrivacyMuted) JarvisEmerald.copy(alpha = 0.16f) else UltronCrimson.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, if (isPrivacyMuted) JarvisEmerald else UltronCrimson.copy(alpha = 0.7f))
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 8.dp)
            ) {
                Icon(
                    imageVector = if (isPrivacyMuted) Icons.Default.Mic else Icons.Default.MicOff,
                    contentDescription = if (isPrivacyMuted) "Unmute wake mic" else "Mute wake mic",
                    tint = if (isPrivacyMuted) JarvisEmerald else UltronCrimson,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (isPrivacyMuted) "UNMUTE MIC" else "MUTE MIC",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isPrivacyMuted) JarvisEmerald else UltronCrimson,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun RightIntelligenceTasksPanel(
    activeAgentName: String,
    pendingNotesCount: Int,
    recentTaskCount: Int,
    a11yConnected: Boolean,
    notifCount: Int,
    isBusy: Boolean,
    onCancelActive: () -> Unit,
    onOpenTasks: () -> Unit,
    onOpenVision: () -> Unit,
    onOpenNotifications: () -> Unit
) {
    HudGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("panel_ai_tasks"),
        borderColor = if (isBusy) UltronCrimson.copy(alpha = 0.7f) else JarvisBorderSubtle,
        cornerAccent = if (isBusy) UltronCrimson else MaterialTheme.colorScheme.primary
    ) {
        Text("AI & OPERATIONS", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(4.dp))
        HudStatLine("Agent", activeAgentName.substringBefore(" "), JarvisCyan)
        HudStatLine("Tasks", "$pendingNotesCount open • $recentTaskCount runs", JarvisArcWhite)
        HudStatLine("Screen", if (a11yConnected) "Ready" else "Setup", if (a11yConnected) JarvisEmerald else JarvisTextMuted)
        HudStatLine("Alerts", "$notifCount logged", JarvisIce)

        Spacer(Modifier.height(6.dp))
        if (isBusy) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clickable(onClick = onCancelActive)
                    .testTag("core_cancel_task_btn"),
                shape = RoundedCornerShape(10.dp),
                color = UltronCrimson.copy(alpha = 0.22f),
                border = BorderStroke(1.dp, UltronCrimson)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    Icon(Icons.Default.Stop, contentDescription = "Cancel active task", tint = UltronCrimson, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("CANCEL TASK", style = MaterialTheme.typography.labelSmall, color = UltronCrimson)
                }
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                QuickTileButton(Icons.Default.Hub, "Tasks", Modifier.weight(1f), onOpenTasks)
                QuickTileButton(Icons.Default.CenterFocusStrong, "Screen", Modifier.weight(1f), onOpenVision)
                QuickTileButton(Icons.Default.NotificationsActive, "Alerts", Modifier.weight(1f), onOpenNotifications)
            }
        }
    }
}

@Composable
private fun QuickTileButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(48.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = JarvisGlassStrong,
        border = BorderStroke(1.dp, JarvisBorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun HudStatLine(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary, maxLines = 1)
        Text(value, style = MaterialTheme.typography.labelSmall, color = valueColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
