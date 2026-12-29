package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.VoiceCoreState
import com.example.ui.components.ArcCoreCanvas
import com.example.ui.components.HudGlassCard
import com.example.ui.components.LiveWaveformCanvas
import com.example.ui.components.SectionHeaderText
import com.example.ui.components.StatusPill
import com.example.ui.theme.JarvisArcWhite
import com.example.ui.theme.JarvisBorderBright
import com.example.ui.theme.JarvisBorderSubtle
import com.example.ui.theme.JarvisCoral
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisGlass
import com.example.ui.theme.JarvisIce
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.viewmodel.JarvisViewModel

@Composable
fun VoiceInteractionScreen(viewModel: JarvisViewModel) {
    val coreState by viewModel.coreState.collectAsStateWithLifecycle()
    val rms by viewModel.rmsLevel.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val isThinking by viewModel.isThinking.collectAsStateWithLifecycle()
    val partial by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val recognitionStatus by viewModel.recognitionStatus.collectAsStateWithLifecycle()
    val voiceError by viewModel.voiceError.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val isWakeServiceRunning by viewModel.isWakeServiceRunning.collectAsStateWithLifecycle()
    val isWakeMicMonitoring by viewModel.isWakeMicMonitoring.collectAsStateWithLifecycle()
    val isWakePrivacyMuted by viewModel.isWakePrivacyMuted.collectAsStateWithLifecycle()
    val wakeStandbyStatus by viewModel.wakeStandbyStatus.collectAsStateWithLifecycle()

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshTelemetry()
        if (granted) viewModel.startVoiceInput()
    }

    val latestModelReply = streamingReply.ifBlank {
        messages.lastOrNull { it.role == "model" }?.content.orEmpty()
    }

    val stateLabel = when (coreState) {
        VoiceCoreState.LISTENING -> "LISTENING ACTIVE"
        VoiceCoreState.THINKING -> "NEURAL PROCESSING"
        VoiceCoreState.SPEAKING -> "VOCAL OUTPUT"
        VoiceCoreState.ERROR -> "SYSTEM ALERT"
        VoiceCoreState.IDLE -> "VOICE STANDBY"
    }
    val accent = when (coreState) {
        VoiceCoreState.LISTENING -> JarvisEmerald
        VoiceCoreState.THINKING -> com.example.ui.theme.UltronCrimson
        VoiceCoreState.SPEAKING -> JarvisIce
        VoiceCoreState.ERROR -> JarvisCoral
        else -> JarvisCyan
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("VOICE INTERFACE", style = MaterialTheme.typography.headlineLarge, color = JarvisArcWhite)
                Text(
                    text = when {
                        !telemetry.hasMicPermission -> "Microphone permission required"
                        isWakePrivacyMuted -> "Wake Mic Muted (Privacy Mode)"
                        isWakeMicMonitoring -> "Hey ULTRON Standby Active"
                        isWakeServiceRunning -> wakeStandbyStatus
                        else -> "Microphone authorized"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        !telemetry.hasMicPermission || isWakePrivacyMuted -> JarvisCoral
                        else -> JarvisEmerald
                    }
                )
            }
            StatusPill(label = stateLabel, color = accent)
        }

        Spacer(Modifier.height(14.dp))

        ArcCoreCanvas(
            state = coreState,
            audioLevel = if (isSpeaking) 0.65f else rms,
            visualEffects = settings.visualEffects,
            modifier = Modifier
                .size(220.dp)
                .clickable {
                    when {
                        isSpeaking -> viewModel.stopSpeaking()
                        isListening -> viewModel.stopVoiceInput()
                        telemetry.hasMicPermission -> viewModel.startVoiceInput()
                        else -> micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
                .testTag("voice_orb_button")
        )

        Spacer(Modifier.height(8.dp))
        LiveWaveformCanvas(
            audioLevel = if (isSpeaking) 0.65f else rms,
            isActive = isListening || isSpeaking || isThinking,
            accentColor = accent,
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
        )

        Spacer(Modifier.height(12.dp))

        // Live transcript readout
        HudGlassCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "LIVE TRANSCRIPT • ${recognitionStatus.uppercase()}",
                style = MaterialTheme.typography.labelSmall,
                color = JarvisCyan
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = when {
                    voiceError != null -> voiceError ?: ""
                    isListening && partial.isNotBlank() -> partial
                    isListening -> "Speak naturally in English, Bengali, or Hindi..."
                    latestModelReply.isNotBlank() -> latestModelReply
                    else -> "Tap the core orb or microphone below to begin a hands-free conversation."
                },
                style = MaterialTheme.typography.bodyLarge,
                color = if (voiceError != null) JarvisCoral else JarvisTextPrimary,
                textAlign = TextAlign.Start
            )
        }

        Spacer(Modifier.height(16.dp))

        // Primary transport controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .clickable { viewModel.stopSpeaking() }
                    .testTag("voice_stop_btn"),
                shape = CircleShape,
                color = JarvisGlass,
                border = BorderStroke(1.dp, if (isSpeaking) JarvisCoral else JarvisBorderSubtle)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.StopCircle,
                        contentDescription = "Stop speaking",
                        tint = if (isSpeaking) JarvisCoral else JarvisTextSecondary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .clickable {
                        when {
                            isListening -> viewModel.stopVoiceInput()
                            telemetry.hasMicPermission -> viewModel.startVoiceInput()
                            else -> micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                    .testTag("voice_primary_mic_btn"),
                shape = CircleShape,
                color = if (isListening) JarvisEmerald.copy(alpha = 0.25f) else JarvisCyan.copy(alpha = 0.2f),
                border = BorderStroke(2.dp, if (isListening) JarvisEmerald else JarvisCyan)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        if (isListening) Icons.Default.MicOff else Icons.Default.Mic,
                        contentDescription = if (isListening) "Stop listening" else "Start listening",
                        tint = if (isListening) JarvisEmerald else JarvisArcWhite,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .clickable { viewModel.repeatLastSpoken() }
                    .testTag("voice_repeat_btn"),
                shape = CircleShape,
                color = JarvisGlass,
                border = BorderStroke(1.dp, JarvisBorderSubtle)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.Replay,
                        contentDescription = "Repeat last response",
                        tint = JarvisIce,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        if (settings.wakeWordEnabled || isWakeServiceRunning || isThinking || isSpeaking) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (settings.wakeWordEnabled || isWakeServiceRunning) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable { viewModel.toggleWakePrivacyMute() }
                            .testTag("voice_wake_mute_btn"),
                        shape = RoundedCornerShape(10.dp),
                        color = if (isWakePrivacyMuted) JarvisEmerald.copy(alpha = 0.16f) else JarvisCoral.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, if (isWakePrivacyMuted) JarvisEmerald else JarvisCoral)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (isWakePrivacyMuted) "RESUME WAKE MIC" else "MUTE WAKE MIC",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isWakePrivacyMuted) JarvisEmerald else JarvisCoral
                            )
                        }
                    }
                }
                if (isThinking || isSpeaking) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable { viewModel.cancelOngoingTask(spokenFeedback = false) }
                            .testTag("voice_cancel_task_btn"),
                        shape = RoundedCornerShape(10.dp),
                        color = JarvisCoral.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, JarvisCoral)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("CANCEL TASK", style = MaterialTheme.typography.labelMedium, color = JarvisCoral)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        SectionHeaderText("Voice Calibration")
        Spacer(Modifier.height(10.dp))

        HudGlassCard(modifier = Modifier.fillMaxWidth()) {
            // Language selector chips
            Text("LANGUAGE PROFILE", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val langs = listOf("auto" to "AUTO", "en-GB" to "EN-GB", "bn-IN" to "বাংলা", "hi-IN" to "हिन्दी")
                langs.forEach { (code, label) ->
                    val active = if (code == "auto") settings.aiLanguage == "auto" else settings.voiceLanguage == code
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable {
                                viewModel.updateSettings { s ->
                                    if (code == "auto") s.copy(aiLanguage = "auto")
                                    else s.copy(
                                        voiceLanguage = code,
                                        aiLanguage = code.substringBefore("-")
                                    )
                                }
                            },
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) JarvisCyan.copy(alpha = 0.2f) else JarvisGlass,
                        border = BorderStroke(1.dp, if (active) JarvisBorderBright else JarvisBorderSubtle)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(label, style = MaterialTheme.typography.labelMedium, color = if (active) JarvisArcWhite else JarvisTextSecondary)
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Continuous Hands-Free Mode", style = MaterialTheme.typography.titleMedium, color = JarvisTextPrimary)
                    Text("Automatically resume listening after Ultron finishes speaking.", style = MaterialTheme.typography.bodyMedium, color = JarvisTextMuted)
                }
                Switch(
                    checked = settings.continuousListening,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(continuousListening = v) } },
                    colors = SwitchDefaults.colors(checkedThumbColor = JarvisArcWhite, checkedTrackColor = JarvisCyan)
                )
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Voice Interruption (Barge-In)", style = MaterialTheme.typography.titleMedium, color = JarvisTextPrimary)
                    Text("Automatically stop Ultron TTS when you start speaking.", style = MaterialTheme.typography.bodyMedium, color = JarvisTextMuted)
                }
                Switch(
                    checked = settings.bargeInEnabled,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(bargeInEnabled = v) } },
                    colors = SwitchDefaults.colors(checkedThumbColor = JarvisArcWhite, checkedTrackColor = JarvisEmerald)
                )
            }

            Spacer(Modifier.height(12.dp))
            Text("VOICE PITCH  •  ${"%.2f".format(settings.speechPitch)}", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
            Slider(
                value = settings.speechPitch,
                onValueChange = { v -> viewModel.updateSettings { it.copy(speechPitch = v) } },
                valueRange = 0.72f..1.25f,
                colors = SliderDefaults.colors(thumbColor = JarvisCyan, activeTrackColor = JarvisCyan)
            )

            Text("SPEAKING SPEED  •  ${"%.2f".format(settings.speechSpeed)}x", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
            Slider(
                value = settings.speechSpeed,
                onValueChange = { v -> viewModel.updateSettings { it.copy(speechSpeed = v) } },
                valueRange = 0.70f..1.65f,
                colors = SliderDefaults.colors(thumbColor = JarvisCyan, activeTrackColor = JarvisCyan)
            )

            Text("VOICE VOLUME  •  ${(settings.voiceVolume * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = JarvisTextSecondary)
            Slider(
                value = settings.voiceVolume,
                onValueChange = { v -> viewModel.updateSettings { it.copy(voiceVolume = v) } },
                valueRange = 0.1f..1.0f,
                colors = SliderDefaults.colors(thumbColor = JarvisIce, activeTrackColor = JarvisIce)
            )

            Spacer(Modifier.height(6.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clickable { viewModel.testVoiceSample() }
                    .testTag("test_voice_btn"),
                shape = RoundedCornerShape(10.dp),
                color = JarvisCyan.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, JarvisBorderBright)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("CALIBRATE VOICE OUTPUT", style = MaterialTheme.typography.labelLarge, color = JarvisArcWhite)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}
