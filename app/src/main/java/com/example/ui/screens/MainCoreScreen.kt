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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.MessageEntity
import com.example.engine.VoiceCoreState
import com.example.ui.components.ArcCoreCanvas
import com.example.ui.components.FloatingHudDock
import com.example.ui.components.FloatingHudPanelOverlay
import com.example.ui.components.HudGlassCard
import com.example.ui.components.LiveWaveformCanvas
import com.example.ui.components.StatusPill
import com.example.ui.components.UltronAvatarCanvas
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisBorderBright
import com.example.ui.theme.JarvisBorderSubtle
import com.example.ui.theme.JarvisCoral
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
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
    val isThinking by viewModel.isThinking.collectAsStateWithLifecycle()
    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val recognitionStatus by viewModel.recognitionStatus.collectAsStateWithLifecycle()
    val aiError by viewModel.aiError.collectAsStateWithLifecycle()
    val voiceError by viewModel.voiceError.collectAsStateWithLifecycle()
    val geminiStatus by viewModel.geminiHealthStatus.collectAsStateWithLifecycle()
    val activeFloatingPanel by viewModel.activeFloatingPanel.collectAsStateWithLifecycle()
    val activeAgent by viewModel.activeAgent.collectAsStateWithLifecycle()
    val proactiveHint by viewModel.proactiveHint.collectAsStateWithLifecycle()
    val isWakeServiceRunning by viewModel.isWakeServiceRunning.collectAsStateWithLifecycle()
    val isWakeMicMonitoring by viewModel.isWakeMicMonitoring.collectAsStateWithLifecycle()
    val isWakePrivacyMuted by viewModel.isWakePrivacyMuted.collectAsStateWithLifecycle()
    val wakeStandbyStatus by viewModel.wakeStandbyStatus.collectAsStateWithLifecycle()
    val liveWakeRms by viewModel.liveWakeRms.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val currentTime = remember { SimpleDateFormat("HH:mm  •  EEE, MMM d", Locale.getDefault()).format(Date()) }
    val pendingNotesCount = remember(notes) { notes.count { !it.isCompleted } }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshTelemetry()
        if (granted) viewModel.startVoiceInput()
        else viewModel.showBanner("Microphone permission is required for voice commands.")
    }

    LaunchedEffect(messages.size, streamingReply) {
        val total = messages.size + (if (streamingReply.isNotBlank()) 1 else 0)
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    val coreLabel = when (coreState) {
        VoiceCoreState.IDLE -> "STANDBY"
        VoiceCoreState.LISTENING -> "LISTENING"
        VoiceCoreState.THINKING -> "PROCESSING"
        VoiceCoreState.SPEAKING -> "VOCALIZING"
        VoiceCoreState.ERROR -> "ALERT"
    }
    val coreColor = when (coreState) {
        VoiceCoreState.LISTENING -> JarvisEmerald
        VoiceCoreState.THINKING -> UltronCrimson
        VoiceCoreState.SPEAKING -> JarvisIce
        VoiceCoreState.ERROR -> JarvisCoral
        else -> JarvisCyan
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp)
        ) {
            // Minimal Ultron top telemetry header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "ULTRON",
                        style = MaterialTheme.typography.headlineLarge,
                        color = JarvisArcWhite
                    )
                    Text(
                        text = currentTime.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = JarvisTextMuted
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(label = coreLabel, color = coreColor)
                    IconButton(
                        onClick = { viewModel.startNewConversation() },
                        modifier = Modifier.testTag("new_session_button")
                    ) {
                        Icon(Icons.Default.AddComment, contentDescription = "New conversation", tint = JarvisIce)
                    }
                }
            }

            // Compact live hardware telemetry strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TelemetryMiniChip(
                    icon = if (telemetry.isCharging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryStd,
                    text = if (telemetry.batteryPercent >= 0) "${telemetry.batteryPercent}%" else "--",
                    active = telemetry.isCharging || telemetry.batteryPercent > 20,
                    modifier = Modifier.weight(1f)
                )
                TelemetryMiniChip(
                    icon = if (telemetry.isOnline) Icons.Default.Wifi else Icons.Default.WifiOff,
                    text = telemetry.networkType,
                    active = telemetry.isOnline,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable { viewModel.deviceController.toggleFlashlight() }
                        .testTag("quick_torch_chip"),
                    shape = RoundedCornerShape(10.dp),
                    color = if (telemetry.flashlightOn) JarvisCyan.copy(alpha = 0.22f) else JarvisGlass,
                    border = BorderStroke(1.dp, if (telemetry.flashlightOn) JarvisCyan else JarvisBorderSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (telemetry.flashlightOn) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                            contentDescription = "Toggle flashlight",
                            tint = if (telemetry.flashlightOn) JarvisArcWhite else JarvisTextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (telemetry.flashlightOn) "TORCH ON" else "TORCH",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (telemetry.flashlightOn) JarvisArcWhite else JarvisTextSecondary,
                            maxLines = 1
                        )
                    }
                }
            }

            // Floating HUD Module Dock (Controls, Telemetry Matrix, Tasks, Subsystem Modules)
            FloatingHudDock(
                activePanel = activeFloatingPanel,
                pendingNotesCount = pendingNotesCount,
                onTogglePanel = { viewModel.toggleFloatingPanel(it) },
                modifier = Modifier.padding(bottom = 6.dp)
            )

            // Hero animated ULTRON Core or 3D Holographic Avatar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (messages.isEmpty()) 216.dp else 150.dp),
                contentAlignment = Alignment.Center
            ) {
                val coreModifier = Modifier
                    .size(if (messages.isEmpty()) 206.dp else 142.dp)
                    .clickable {
                        when {
                            isSpeaking -> viewModel.stopSpeaking()
                            isListening -> viewModel.stopVoiceInput()
                            telemetry.hasMicPermission -> viewModel.startVoiceInput()
                            else -> micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                    .testTag("ai_core_orb")

                val effectiveLevel = when {
                    isSpeaking -> 0.58f
                    isListening -> rms
                    isWakeMicMonitoring -> liveWakeRms * 0.45f
                    else -> rms
                }

                if (settings.avatarStyle == "AVATAR_MALE" || settings.avatarStyle == "AVATAR_FEMALE") {
                    UltronAvatarCanvas(
                        state = coreState,
                        audioLevel = effectiveLevel,
                        feminineProfile = settings.avatarStyle == "AVATAR_FEMALE",
                        accentPrimary = MaterialTheme.colorScheme.primary,
                        modifier = coreModifier
                    )
                } else {
                    ArcCoreCanvas(
                        state = coreState,
                        audioLevel = effectiveLevel,
                        visualEffects = settings.visualEffects,
                        modifier = coreModifier
                    )
                }
                Column(
                    modifier = Modifier.align(Alignment.BottomCenter),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (isListening || isSpeaking) {
                        LiveWaveformCanvas(
                            audioLevel = if (isSpeaking) 0.55f else rms,
                            isActive = true,
                            accentColor = coreColor,
                            modifier = Modifier
                                .width(180.dp)
                                .height(22.dp)
                        )
                    }
                }
            }

            // Live status subtitle
            Text(
                text = when {
                    isListening && partialTranscript.isNotBlank() -> "\"$partialTranscript\""
                    isListening -> recognitionStatus
                    isThinking -> "Analyzing via ${activeAgent.displayName}..."
                    voiceError != null -> voiceError.orEmpty()
                    aiError != null -> aiError.orEmpty()
                    else -> geminiStatus
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (aiError != null || voiceError != null) JarvisCoral else JarvisTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 6.dp)
            )

            // Wake-Word Standby & Instant Privacy Mute / Task Cancel Bar
            if (settings.wakeWordEnabled || isWakeServiceRunning || isThinking || isSpeaking) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = if (isWakePrivacyMuted) JarvisCoral.copy(alpha = 0.12f) else JarvisGlass,
                    border = BorderStroke(
                        1.dp,
                        when {
                            isWakePrivacyMuted -> JarvisCoral.copy(alpha = 0.55f)
                            isWakeMicMonitoring -> JarvisEmerald.copy(alpha = 0.65f)
                            else -> JarvisBorderSubtle
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isWakePrivacyMuted -> JarvisCoral
                                        isWakeMicMonitoring -> JarvisEmerald
                                        else -> JarvisCyan
                                    }
                                )
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    isWakePrivacyMuted -> "PRIVACY MUTE ACTIVE"
                                    isWakeMicMonitoring -> "HEY ULTRON • STANDBY"
                                    isWakeServiceRunning -> "WAKE STANDBY • ${settings.wakeListeningMode}"
                                    else -> "VOICE SESSION ACTIVE"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isWakePrivacyMuted) JarvisCoral else JarvisArcWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (settings.wakeWordEnabled || isWakeServiceRunning) wakeStandbyStatus else "Task running — tap Cancel to abort",
                                style = MaterialTheme.typography.labelSmall,
                                color = JarvisTextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isThinking || isSpeaking) {
                            Surface(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clickable { viewModel.cancelOngoingTask(spokenFeedback = false) }
                                    .testTag("core_cancel_task_btn"),
                                shape = RoundedCornerShape(10.dp),
                                color = JarvisCoral.copy(alpha = 0.2f),
                                border = BorderStroke(1.dp, JarvisCoral)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Stop, contentDescription = "Cancel active task", tint = JarvisCoral, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("CANCEL", style = MaterialTheme.typography.labelSmall, color = JarvisCoral)
                                }
                            }
                        }
                        if (settings.wakeWordEnabled || isWakeServiceRunning) {
                            Surface(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clickable { viewModel.toggleWakePrivacyMute() }
                                    .testTag("core_wake_mute_btn"),
                                shape = RoundedCornerShape(10.dp),
                                color = if (isWakePrivacyMuted) JarvisEmerald.copy(alpha = 0.16f) else JarvisCoral.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, if (isWakePrivacyMuted) JarvisEmerald else JarvisCoral.copy(alpha = 0.65f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isWakePrivacyMuted) Icons.Default.Mic else Icons.Default.MicOff,
                                        contentDescription = if (isWakePrivacyMuted) "Unmute wake mic" else "Mute wake mic",
                                        tint = if (isWakePrivacyMuted) JarvisEmerald else JarvisCoral,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (isWakePrivacyMuted) "UNMUTE" else "MUTE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isWakePrivacyMuted) JarvisEmerald else JarvisCoral
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Proactive Intelligence Hint (user-dismissible & toggleable in Settings)
            proactiveHint?.let { hint ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = JarvisCyan.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, JarvisBorderSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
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

            // Conversation feed
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (messages.isEmpty() && streamingReply.isBlank()) {
                    HudGlassCard(
                        modifier = Modifier.align(Alignment.Center).fillMaxWidth(),
                        borderColor = JarvisBorderSubtle
                    ) {
                        Text(
                            text = "ULTRON NEURAL CORE ONLINE",
                            style = MaterialTheme.typography.titleLarge,
                            color = JarvisArcWhite
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Good day, ${settings.preferredAddressTitle}. Speak naturally in English, Bengali (বাংলা), Hindi (हिन्दी), Banglish, or Hinglish.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = JarvisTextSecondary
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { onOpenVoice() }
                                    .testTag("open_voice_console_btn"),
                                shape = RoundedCornerShape(10.dp),
                                color = JarvisCyan.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, JarvisBorderBright)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Default.GraphicEq, null, tint = JarvisCyan, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("VOICE MODE", style = MaterialTheme.typography.labelLarge, color = JarvisArcWhite)
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { onOpenVision() }
                                    .testTag("open_vision_btn"),
                                shape = RoundedCornerShape(10.dp),
                                color = JarvisGlassStrong,
                                border = BorderStroke(1.dp, JarvisBorderSubtle)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Text("AI VISION", style = MaterialTheme.typography.labelLarge, color = JarvisIce)
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        items(messages, key = { it.id }) { msg ->
                            MessageHudBubble(msg)
                        }
                        if (streamingReply.isNotBlank()) {
                            item(key = "streaming") {
                                MessageHudBubble(
                                    MessageEntity(
                                        conversationId = 0,
                                        role = "model",
                                        content = streamingReply,
                                        actionBadge = "STREAMING"
                                    )
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // Quick multilingual command strip
            val suggestions = listOf(
                "Amar phone er battery koto?",
                "YouTube kholo",
                "Daily briefing",
                "Turn on flashlight",
                "Set timer 5 minutes"
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = chipText,
                                style = MaterialTheme.typography.labelMedium,
                                color = JarvisIce,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Command input bar with Mic / Stop / Send
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            "Ask Ultron anything...",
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
                        focusedBorderColor = JarvisCyan,
                        unfocusedBorderColor = JarvisBorderSubtle,
                        focusedContainerColor = JarvisGlassStrong,
                        unfocusedContainerColor = JarvisGlass,
                        focusedTextColor = JarvisArcWhite,
                        unfocusedTextColor = JarvisTextPrimary,
                        cursorColor = JarvisCyan
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = {
                        if (inputText.isNotBlank()) {
                            viewModel.sendUserMessage(inputText)
                            inputText = ""
                        }
                    })
                )

                // Voice toggle orb
                Surface(
                    modifier = Modifier
                        .size(50.dp)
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
                        isSpeaking -> JarvisCoral.copy(alpha = 0.25f)
                        else -> JarvisCyan.copy(alpha = 0.16f)
                    },
                    border = BorderStroke(1.5.dp, if (isListening) JarvisEmerald else if (isSpeaking) JarvisCoral else JarvisCyan)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = when {
                                isSpeaking -> Icons.Default.Stop
                                isListening -> Icons.Default.MicOff
                                else -> Icons.Default.Mic
                            },
                            contentDescription = if (isListening) "Stop listening" else "Speak to Ultron",
                            tint = if (isListening) JarvisEmerald else if (isSpeaking) JarvisCoral else JarvisArcWhite,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                AnimatedVisibility(visible = inputText.isNotBlank()) {
                    Surface(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .clickable {
                                viewModel.sendUserMessage(inputText)
                                inputText = ""
                            }
                            .testTag("send_command_button"),
                        shape = CircleShape,
                        color = JarvisCyan
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send message",
                                tint = JarvisVoid,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // Glassmorphism Floating Overlay Panels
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
private fun TelemetryMiniChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(10.dp),
        color = JarvisGlass,
        border = BorderStroke(1.dp, if (active) JarvisBorderSubtle else JarvisCoral.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (active) JarvisCyan else JarvisCoral,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = text.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = JarvisTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MessageHudBubble(msg: MessageEntity) {
    val isUser = msg.role == "user"
    val isSystem = msg.role == "system"
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    when {
                        isUser -> JarvisCyan.copy(alpha = 0.14f)
                        isSystem -> JarvisCoral.copy(alpha = 0.14f)
                        else -> JarvisGlassStrong
                    }
                )
                .border(
                    1.dp,
                    when {
                        isUser -> JarvisBorderBright.copy(alpha = 0.55f)
                        isSystem -> JarvisCoral.copy(alpha = 0.55f)
                        else -> JarvisBorderSubtle
                    },
                    RoundedCornerShape(14.dp)
                )
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when {
                            isUser -> "OPERATOR"
                            isSystem -> "CORE ALERT"
                            else -> "ULTRON"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = when {
                            isUser -> JarvisIce
                            isSystem -> JarvisCoral
                            else -> JarvisCyan
                        }
                    )
                    if (!msg.actionBadge.isNullOrBlank()) {
                        Text(
                            text = msg.actionBadge.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = JarvisEmerald,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = msg.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = JarvisTextPrimary
                )
            }
        }
    }
}
