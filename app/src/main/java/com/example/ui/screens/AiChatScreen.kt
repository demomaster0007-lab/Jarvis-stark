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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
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
import com.example.engine.MultiAgentOrchestrator
import com.example.engine.ReasoningStage
import com.example.engine.UltronAgentRole
import com.example.ui.components.HudGlassCard
import com.example.ui.components.StatusPill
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
import com.example.viewmodel.JarvisViewModel

@Composable
fun AiChatScreen(
    viewModel: JarvisViewModel,
    onOpenVoice: () -> Unit,
    onOpenVision: () -> Unit
) {
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
    val isThinking by viewModel.isThinking.collectAsStateWithLifecycle()
    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val activeAgent by viewModel.activeAgent.collectAsStateWithLifecycle()
    val reasoningState by viewModel.reasoningState.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val geminiStatus by viewModel.geminiHealthStatus.collectAsStateWithLifecycle()
    val aiError by viewModel.aiError.collectAsStateWithLifecycle()
    val missingPermissions by viewModel.missingPermissions.collectAsStateWithLifecycle()
    val pendingPermissionPrompt by viewModel.pendingPermissionPrompt.collectAsStateWithLifecycle()
    val quickFallbackOptions by viewModel.quickFallbackOptions.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshTelemetry()
        viewModel.refreshMissingPermissions()
        if (granted) viewModel.startVoiceInput()
    }

    val genericPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        viewModel.refreshTelemetry()
        viewModel.refreshMissingPermissions()
        viewModel.dismissPermissionPrompt()
    }

    LaunchedEffect(Unit) {
        viewModel.refreshMissingPermissions()
    }

    LaunchedEffect(messages.size, streamingReply) {
        val total = messages.size + (if (streamingReply.isNotBlank()) 1 else 0)
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("AI CONVERSATION", style = MaterialTheme.typography.headlineMedium, color = JarvisArcWhite)
                Text(
                    text = "${activeAgent.displayName} • $geminiStatus",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (aiError != null) UltronCrimson else JarvisCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isThinking || isSpeaking) {
                    Surface(
                        modifier = Modifier
                            .height(48.dp)
                            .clickable { viewModel.cancelOngoingTask(spokenFeedback = false) }
                            .testTag("chat_cancel_btn"),
                        shape = RoundedCornerShape(10.dp),
                        color = UltronCrimson.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, UltronCrimson)
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                            Text("STOP", style = MaterialTheme.typography.labelSmall, color = UltronCrimson)
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                }
                IconButton(onClick = onOpenVoice, modifier = Modifier.testTag("chat_voice_mode_btn")) {
                    Icon(Icons.Default.GraphicEq, contentDescription = "Voice console", tint = JarvisCyan)
                }
                IconButton(onClick = { viewModel.startNewConversation() }, modifier = Modifier.testTag("chat_new_session_btn")) {
                    Icon(Icons.Default.AddComment, contentDescription = "New chat", tint = JarvisIce)
                }
            }
        }

        // Active 10-specialist multi-agent domain badge strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MultiAgentOrchestrator.coreSpecialistAgents.forEach { role ->
                val active = role == activeAgent || role in reasoningState.activeAgents
                StatusPill(
                    label = role.code,
                    color = if (active) JarvisCyan else JarvisTextMuted
                )
            }
        }

        // Live reasoning stage & autonomous task control bar (no hidden chain-of-thought)
        AnimatedVisibility(visible = reasoningState.stage != ReasoningStage.IDLE && (reasoningState.isActive || isThinking)) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .testTag("chat_reasoning_stage_bar"),
                shape = RoundedCornerShape(10.dp),
                color = JarvisGlassStrong,
                border = BorderStroke(1.dp, if (reasoningState.isPaused) UltronCrimson else JarvisBorderBright)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusPill(
                        label = reasoningState.stage.label,
                        color = when (reasoningState.stage) {
                            ReasoningStage.PAUSED -> UltronCrimson
                            ReasoningStage.VERIFYING -> JarvisEmerald
                            else -> JarvisCyan
                        }
                    )
                    Text(
                        text = reasoningState.progressSummary.ifBlank { "Working..." },
                        style = MaterialTheme.typography.labelSmall,
                        color = JarvisIce,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        modifier = Modifier
                            .height(48.dp)
                            .clickable {
                                if (reasoningState.isPaused) viewModel.resumeActiveTask()
                                else viewModel.pauseActiveTask()
                            }
                            .testTag("chat_pause_resume_btn"),
                        shape = RoundedCornerShape(8.dp),
                        color = JarvisGlass,
                        border = BorderStroke(1.dp, JarvisBorderSubtle)
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                            Text(
                                if (reasoningState.isPaused) "RESUME" else "PAUSE",
                                style = MaterialTheme.typography.labelSmall,
                                color = JarvisCyan
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .height(48.dp)
                            .clickable { viewModel.executeEmergencyStop(spokenFeedback = false) }
                            .testTag("chat_stage_stop_btn"),
                        shape = RoundedCornerShape(8.dp),
                        color = UltronCrimson.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, UltronCrimson)
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                            Text("ULTRON STOP", style = MaterialTheme.typography.labelSmall, color = UltronCrimson)
                        }
                    }
                }
            }
        }

        // Live Autonomous Mission Execution Card (Understand -> Analyse -> Plan -> Execute -> Verify -> Report)
        val activeMission by viewModel.activeMission.collectAsStateWithLifecycle()
        AnimatedVisibility(visible = activeMission.missionId.isNotBlank()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .testTag("chat_autonomous_mission_card"),
                shape = RoundedCornerShape(12.dp),
                color = JarvisGlassStrong,
                border = BorderStroke(
                    1.dp,
                    when (activeMission.phase) {
                        com.example.engine.MissionPhase.NEEDS_APPROVAL -> com.example.ui.theme.JarvisAmber
                        com.example.engine.MissionPhase.STOPPED, com.example.engine.MissionPhase.FAILED -> UltronCrimson
                        com.example.engine.MissionPhase.REPORT -> JarvisEmerald
                        else -> JarvisCyan
                    }.copy(alpha = 0.8f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            label = activeMission.phase.label,
                            color = when (activeMission.phase) {
                                com.example.engine.MissionPhase.NEEDS_APPROVAL -> com.example.ui.theme.JarvisAmber
                                com.example.engine.MissionPhase.STOPPED, com.example.engine.MissionPhase.FAILED -> UltronCrimson
                                com.example.engine.MissionPhase.REPORT -> JarvisEmerald
                                else -> JarvisCyan
                            }
                        )
                        Text(
                            text = activeMission.goal,
                            style = MaterialTheme.typography.labelSmall,
                            color = JarvisIce,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                        )
                        if (activeMission.isRunning) {
                            Surface(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clickable { viewModel.executeEmergencyStop(spokenFeedback = false) }
                                    .testTag("mission_emergency_stop_btn"),
                                shape = RoundedCornerShape(8.dp),
                                color = UltronCrimson.copy(alpha = 0.22f),
                                border = BorderStroke(1.dp, UltronCrimson)
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                                    Text("STOP", style = MaterialTheme.typography.labelSmall, color = UltronCrimson)
                                }
                            }
                        } else {
                            Surface(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clickable { viewModel.dismissMissionCard() }
                                    .testTag("mission_dismiss_btn"),
                                shape = RoundedCornerShape(8.dp),
                                color = JarvisGlass,
                                border = BorderStroke(1.dp, JarvisBorderSubtle)
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                                    Text("DISMISS", style = MaterialTheme.typography.labelSmall, color = JarvisTextMuted)
                                }
                            }
                        }
                    }
                    if (activeMission.summary.isNotBlank()) {
                        Text(
                            text = activeMission.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = JarvisIce,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    activeMission.steps.takeLast(3).forEach { st ->
                        Text(
                            text = "[${st.status}] ${st.phase.label}: ${st.title} — ${st.detail}",
                            style = MaterialTheme.typography.labelSmall,
                            color = when (st.status) {
                                "SUCCESS" -> JarvisEmerald
                                "FAILED", "BLOCKED" -> UltronCrimson
                                else -> JarvisTextMuted
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Main message thread
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val wideMode = maxWidth >= 600.dp
            val bubbleFraction = if (wideMode) 0.72f else 0.90f

            if (messages.isEmpty() && streamingReply.isBlank()) {
                HudGlassCard(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    borderColor = JarvisBorderSubtle
                ) {
                    Text("NEURAL DIALOGUE READY", style = MaterialTheme.typography.titleLarge, color = JarvisArcWhite)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Converse naturally with ULTRON in English, Bengali, Hindi, Hinglish, or Banglish, or trigger multi-step Android actions.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = JarvisTextSecondary
                    )
                    Spacer(Modifier.height(8.dp))
                    val starters = listOf(
                        "Facebook kholo",
                        "Battery aur storage check karo",
                        "Summarize my unread notifications",
                        "Explain Kotlin Coroutines cleanly"
                    )
                    if (wideMode) {
                        starters.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { sample ->
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .clickable { viewModel.sendUserMessage(sample) },
                                        shape = RoundedCornerShape(10.dp),
                                        color = JarvisGlass,
                                        border = BorderStroke(1.dp, JarvisBorderSubtle)
                                    ) {
                                        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                                            Text(sample, style = MaterialTheme.typography.bodyMedium, color = JarvisIce, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        starters.forEach { sample ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .height(48.dp)
                                    .clickable { viewModel.sendUserMessage(sample) },
                                shape = RoundedCornerShape(10.dp),
                                color = JarvisGlass,
                                border = BorderStroke(1.dp, JarvisBorderSubtle)
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                                    Text(sample, style = MaterialTheme.typography.bodyMedium, color = JarvisIce, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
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
                        val msgIdx = messages.indexOf(msg)
                        val prevUserPrompt = if (msg.role == "model" && msgIdx > 0) {
                            messages.take(msgIdx).lastOrNull { it.role == "user" }?.content
                        } else null
                        ChatBubbleCard(
                            msg = msg,
                            widthFraction = bubbleFraction,
                            onCopy = {
                                viewModel.deviceController.copyToClipboard("ULTRON Chat", msg.content)
                                viewModel.showBanner("Copied message to clipboard.")
                            },
                            onEdit = {
                                inputText = msg.content
                            },
                            onSaveNote = {
                                viewModel.addNote("AI_NOTE", msg.content.take(80), msg.content)
                                viewModel.showBanner("Saved to ULTRON Notes.")
                            },
                            onRegenerate = if (prevUserPrompt != null) {
                                { viewModel.sendUserMessage(prevUserPrompt) }
                            } else null
                        )
                    }
                    if (streamingReply.isNotBlank()) {
                        item(key = "chat_streaming") {
                            ChatBubbleCard(
                                msg = MessageEntity(
                                    conversationId = 0,
                                    role = "model",
                                    content = streamingReply,
                                    actionBadge = "STREAMING"
                                ),
                                widthFraction = bubbleFraction,
                                onCopy = {
                                    viewModel.deviceController.copyToClipboard("ULTRON Chat", streamingReply)
                                    viewModel.showBanner("Copied reply.")
                                }
                            )
                        }
                    }
                }
            }
        }

        // Compact Missing permissions line
        if (missingPermissions.isNotEmpty()) {
            val missingSummary = missingPermissions.joinToString(", ") { it.label }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .clickable {
                        val first = missingPermissions.firstOrNull() ?: return@clickable
                        if (first.runtimePermission != null) {
                            genericPermLauncher.launch(first.runtimePermission)
                        } else if (first.settingsAction != null) {
                            viewModel.appLauncher.openSystemSettings(first.settingsAction)
                        }
                    }
                    .testTag("chat_missing_permissions_line"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Missing: $missingSummary",
                    style = MaterialTheme.typography.labelSmall,
                    color = com.example.ui.theme.JarvisAmber,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // 4 tappable fallback options when command is unclear or offline
        if (quickFallbackOptions.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(top = 4.dp)
                    .testTag("chat_quick_fallback_options"),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickFallbackOptions.take(4).forEachIndexed { idx, opt ->
                    Surface(
                        modifier = Modifier
                            .height(48.dp)
                            .clickable {
                                viewModel.clearQuickFallbackOptions()
                                viewModel.sendUserMessage(opt)
                            }
                            .testTag("chat_fallback_option_$idx"),
                        shape = RoundedCornerShape(10.dp),
                        color = JarvisCyan.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, JarvisCyan.copy(alpha = 0.6f))
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(opt, style = MaterialTheme.typography.labelSmall, color = JarvisArcWhite, maxLines = 1)
                        }
                    }
                }
            }
        }

        pendingPermissionPrompt?.let { (perm, banglaReason) ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { viewModel.dismissPermissionPrompt() },
                title = { Text("Permission Required") },
                text = { Text(banglaReason) },
                confirmButton = {
                    androidx.compose.material3.TextButton(
                        onClick = { genericPermLauncher.launch(perm) }
                    ) {
                        Text("ALLOW")
                    }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(
                        onClick = { viewModel.dismissPermissionPrompt() }
                    ) {
                        Text("CANCEL")
                    }
                }
            )
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = onOpenVision,
                modifier = Modifier.testTag("chat_vision_btn")
            ) {
                Icon(Icons.Default.CenterFocusStrong, contentDescription = "Open AI Vision", tint = JarvisIce)
            }
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Ask or tell ULTRON to write, analyze, code...", color = JarvisTextMuted) },
                singleLine = false,
                maxLines = 4,
                modifier = Modifier.weight(1f).testTag("chat_input_field"),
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
                    .testTag("chat_mic_btn"),
                shape = CircleShape,
                color = if (isListening) JarvisEmerald.copy(alpha = 0.22f) else if (isSpeaking) UltronCrimson.copy(alpha = 0.22f) else JarvisCyan.copy(alpha = 0.16f),
                border = BorderStroke(1.2.dp, if (isListening) JarvisEmerald else if (isSpeaking) UltronCrimson else JarvisCyan)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = when {
                            isSpeaking -> Icons.Default.Stop
                            isListening -> Icons.Default.MicOff
                            else -> Icons.Default.Mic
                        },
                        contentDescription = "Voice toggle",
                        tint = if (isListening) JarvisEmerald else if (isSpeaking) UltronCrimson else JarvisArcWhite,
                        modifier = Modifier.size(20.dp)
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
                        .testTag("chat_send_btn"),
                    shape = CircleShape,
                    color = JarvisCyan
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = JarvisVoid, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBubbleCard(
    msg: MessageEntity,
    widthFraction: Float = 0.90f,
    onCopy: (() -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
    onSaveNote: (() -> Unit)? = null,
    onRegenerate: (() -> Unit)? = null
) {
    val isUser = msg.role == "user"
    val isSystem = msg.role == "system"
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(widthFraction)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    when {
                        isUser -> JarvisCyan.copy(alpha = 0.15f)
                        isSystem -> UltronCrimson.copy(alpha = 0.15f)
                        else -> JarvisGlassStrong
                    }
                )
                .border(
                    1.dp,
                    when {
                        isUser -> JarvisBorderBright.copy(alpha = 0.65f)
                        isSystem -> UltronCrimson.copy(alpha = 0.65f)
                        else -> JarvisBorderSubtle
                    },
                    RoundedCornerShape(14.dp)
                )
                .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 2.dp)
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
                            isSystem -> "SYSTEM ALERT"
                            else -> "ULTRON"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = when {
                            isUser -> JarvisIce
                            isSystem -> UltronCrimson
                            else -> JarvisCyan
                        }
                    )
                    if (!msg.actionBadge.isNullOrBlank()) {
                        Text(
                            text = msg.actionBadge.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = JarvisEmerald
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                SelectionContainer {
                    Text(msg.content, style = MaterialTheme.typography.bodyMedium, color = JarvisTextPrimary)
                }
                if (onCopy != null || onEdit != null || onSaveNote != null || onRegenerate != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (onCopy != null) {
                            IconButton(
                                onClick = onCopy,
                                modifier = Modifier.testTag("chat_copy_${msg.id}")
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy message", tint = JarvisTextSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                        if (onEdit != null) {
                            IconButton(
                                onClick = onEdit,
                                modifier = Modifier.testTag("chat_edit_${msg.id}")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit in input", tint = JarvisTextSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                        if (onSaveNote != null) {
                            IconButton(
                                onClick = onSaveNote,
                                modifier = Modifier.testTag("chat_save_${msg.id}")
                            ) {
                                Icon(Icons.Default.BookmarkAdd, contentDescription = "Save to Notes", tint = JarvisIce, modifier = Modifier.size(16.dp))
                            }
                        }
                        if (onRegenerate != null) {
                            IconButton(
                                onClick = onRegenerate,
                                modifier = Modifier.testTag("chat_regen_${msg.id}")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Regenerate reply", tint = JarvisCyan, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
