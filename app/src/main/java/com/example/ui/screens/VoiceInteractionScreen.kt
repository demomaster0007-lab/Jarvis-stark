package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.VoiceCoreState
import com.example.ui.components.LiveVoiceBlobReactorCanvas
import com.example.ui.components.formatLiveVoiceGreeting
import com.example.ui.theme.LocalUltronThemeTokens
import com.example.viewmodel.JarvisViewModel

@Composable
fun VoiceInteractionScreen(
    viewModel: JarvisViewModel,
    onClose: () -> Unit = {},
    onOpenChooseVoice: () -> Unit = {}
) {
    val coreState by viewModel.coreState.collectAsStateWithLifecycle()
    val rms by viewModel.rmsLevel.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val isThinking by viewModel.isThinking.collectAsStateWithLifecycle()
    val partial by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val voiceError by viewModel.voiceError.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()

    var cameraEnabled by remember { mutableStateOf(false) }
    var promptDraft by remember { mutableStateOf("") }

    val reducedMotion = settings.reducedMotion || settings.animationLevel.equals("OFF", ignoreCase = true)

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshTelemetry()
        if (granted) viewModel.startVoiceInput()
    }

    val latestModelReply = streamingReply.ifBlank {
        messages.lastOrNull { it.role == "model" }?.content.orEmpty()
    }

    val greetingLine = remember(settings.preferredAddressTitle) {
        formatLiveVoiceGreeting(settings.preferredAddressTitle)
    }

    val onTapVoiceCore = {
        when {
            isSpeaking -> viewModel.stopSpeaking()
            isListening -> viewModel.stopVoiceInput()
            telemetry.hasMicPermission -> viewModel.startVoiceInput()
            else -> micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val submitDraft = {
        val text = promptDraft.trim()
        if (text.isNotBlank()) {
            promptDraft = ""
            viewModel.sendUserMessage(text, forceSpeak = true)
        }
    }

    val tokens = LocalUltronThemeTokens.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background)
            .testTag("live_voice_screen")
    ) {
        // Subtle restrained bottom edge radial tint (low alpha 0.15-0.24)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val boost = when {
                isSpeaking -> (0.18f + rms * 0.10f).coerceIn(0.18f, 0.28f)
                isListening -> (0.16f + rms * 0.10f).coerceIn(0.16f, 0.26f)
                else -> 0.12f
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        tokens.primary.copy(alpha = boost),
                        tokens.glow.copy(alpha = boost * 0.4f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.5f, h * 0.96f),
                    radius = maxOf(w, h) * 0.48f
                ),
                center = Offset(w * 0.5f, h * 0.96f),
                radius = maxOf(w, h) * 0.48f
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: voice picker pill + state badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.White.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier
                        .height(48.dp)
                        .clickable(onClick = onOpenChooseVoice)
                        .testTag("voice_choose_voice_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = "Choose a voice",
                            tint = Color(0xFF93C5FD),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = settings.geminiVoiceName,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                            color = Color.White
                        )
                    }
                }

                val statusText = when (coreState) {
                    VoiceCoreState.LISTENING -> "Listening"
                    VoiceCoreState.THINKING -> "Thinking"
                    VoiceCoreState.SPEAKING -> "Speaking"
                    VoiceCoreState.ERROR -> "Check mic"
                    VoiceCoreState.IDLE -> if (telemetry.hasMicPermission) "Ready" else "Mic needed"
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = when (coreState) {
                        VoiceCoreState.LISTENING -> Color(0xFF6EE7B7)
                        VoiceCoreState.SPEAKING -> Color(0xFF93C5FD)
                        VoiceCoreState.ERROR -> Color(0xFFFCA5A5)
                        else -> Color.White.copy(alpha = 0.65f)
                    },
                    modifier = Modifier.testTag("live_voice_state_label")
                )
            }

            Spacer(Modifier.weight(1f))

            // Centered Greeting above the glowing blob arc reactors
            Text(
                text = greetingLine,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Light,
                    fontSize = 24.sp
                ),
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .testTag("live_voice_greeting_text")
            )

            Spacer(Modifier.height(22.dp))

            // Film-accurate 296dp holographic Arc Reactor (within 280–320dp spec)
            LiveVoiceBlobReactorCanvas(
                coreState = coreState,
                audioLevel = rms,
                reducedMotion = reducedMotion,
                modifier = Modifier
                    .size(296.dp)
                    .clickable(onClick = onTapVoiceCore)
                    .testTag("voice_orb_button")
            )

            Spacer(Modifier.height(18.dp))

            // Compact live transcript / reply readout
            val captionText = when {
                voiceError != null -> voiceError.orEmpty()
                isListening && partial.isNotBlank() -> partial
                isListening -> "Speak naturally..."
                isThinking -> "Processing your request..."
                isSpeaking && latestModelReply.isNotBlank() -> latestModelReply
                latestModelReply.isNotBlank() -> latestModelReply
                else -> "Tap the mic or ask anything below"
            }
            Text(
                text = captionText,
                style = MaterialTheme.typography.bodyMedium,
                color = if (voiceError != null) Color(0xFFFCA5A5) else Color.White.copy(alpha = 0.78f),
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 380.dp)
                    .padding(horizontal = 12.dp)
                    .testTag("live_voice_transcript")
            )

            Spacer(Modifier.weight(1f))

            // Quick voice speed preset chips (0.75x / 1x / 1.25x / 1.5x)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 360.dp)
                    .padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(0.75f to "0.75x", 1.0f to "1x", 1.25f to "1.25x", 1.5f to "1.5x").forEach { (speedVal, label) ->
                    val selected = kotlin.math.abs(settings.speechSpeed - speedVal) < 0.05f
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) tokens.primary.copy(alpha = 0.14f) else tokens.surface.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, if (selected) tokens.primary.copy(alpha = 0.8f) else tokens.borderSubtleHairline),
                        modifier = Modifier
                            .height(48.dp)
                            .clickable { viewModel.updateSettings { it.copy(speechSpeed = speedVal) } }
                            .testTag("voice_speed_chip_${label.replace(".", "_")}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = if (selected) tokens.textPrimary else tokens.textMuted
                            )
                        }
                    }
                }
            }

            // Disclaimer line above bottom round buttons
            Text(
                text = "Ultron uses AI voice. AI can make mistakes, so double-check responses.",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.50f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("live_voice_disclaimer")
            )

            // Bottom round action controls: Camera toggle, Mic, White X close button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 360.dp)
                    .padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Camera-off toggle
                Surface(
                    shape = CircleShape,
                    color = if (cameraEnabled) Color(0xFF1D4ED8).copy(alpha = 0.45f) else Color.White.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
                ) {
                    IconButton(
                        onClick = { cameraEnabled = !cameraEnabled },
                        modifier = Modifier
                            .size(56.dp)
                            .testTag("live_voice_camera_btn")
                    ) {
                        Icon(
                            imageVector = if (cameraEnabled) Icons.Default.Videocam else Icons.Default.VideocamOff,
                            contentDescription = if (cameraEnabled) "Turn camera off" else "Camera off",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                // Primary Microphone button
                Surface(
                    shape = CircleShape,
                    color = when {
                        isListening -> tokens.success.copy(alpha = 0.18f)
                        isSpeaking -> tokens.primary.copy(alpha = 0.18f)
                        else -> tokens.surfaceElevated.copy(alpha = 0.9f)
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = when {
                            isListening -> tokens.success.copy(alpha = 0.8f)
                            isSpeaking -> tokens.primary.copy(alpha = 0.8f)
                            else -> tokens.borderSubtleHairline
                        }
                    )
                ) {
                    IconButton(
                        onClick = onTapVoiceCore,
                        modifier = Modifier
                            .size(64.dp)
                            .testTag("voice_primary_mic_btn")
                    ) {
                        Icon(
                            imageVector = if (isListening) Icons.Default.MicOff else Icons.Default.Mic,
                            contentDescription = if (isListening) "Stop listening" else "Start listening",
                            tint = tokens.textPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                // Close button on right
                Surface(
                    shape = CircleShape,
                    color = tokens.surfaceElevated,
                    border = BorderStroke(1.dp, tokens.borderSubtleHairline)
                ) {
                    IconButton(
                        onClick = {
                            viewModel.stopSpeaking()
                            viewModel.stopVoiceInput()
                            onClose()
                        },
                        modifier = Modifier
                            .size(56.dp)
                            .testTag("live_voice_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close live voice",
                            tint = tokens.textPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Bottom "Ask anything..." input bar with +, mic icon, and stop button
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = tokens.surface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, tokens.borderSubtleHairline),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .height(54.dp)
                    .testTag("live_voice_input_bar")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onOpenChooseVoice,
                        modifier = Modifier.testTag("live_voice_plus_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Voice options",
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (promptDraft.isEmpty()) {
                            Text(
                                text = "Ask anything...",
                                style = MaterialTheme.typography.bodyLarge,
                                color = Color.White.copy(alpha = 0.45f)
                            )
                        }
                        BasicTextField(
                            value = promptDraft,
                            onValueChange = { promptDraft = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = Color.White,
                                fontSize = 15.sp
                            ),
                            cursorBrush = SolidColor(Color(0xFF93C5FD)),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { submitDraft() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("live_voice_text_input")
                        )
                    }

                    IconButton(
                        onClick = onTapVoiceCore,
                        modifier = Modifier.testTag("live_voice_bar_mic_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Speak",
                            tint = if (isListening) Color(0xFF6EE7B7) else Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = if (isSpeaking || isListening || isThinking) Color(0xFFEF4444).copy(alpha = 0.28f)
                        else Color.White.copy(alpha = 0.12f),
                        modifier = Modifier.padding(end = 2.dp)
                    ) {
                        IconButton(
                            onClick = {
                                if (promptDraft.isNotBlank() && !isSpeaking && !isListening) {
                                    submitDraft()
                                } else {
                                    viewModel.stopSpeaking()
                                    viewModel.stopVoiceInput()
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("voice_stop_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Stop,
                                contentDescription = "Stop",
                                tint = if (isSpeaking || isListening || isThinking) Color(0xFFFCA5A5) else Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
