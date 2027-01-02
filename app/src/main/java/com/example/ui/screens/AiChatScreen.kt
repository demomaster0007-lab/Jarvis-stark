package com.example.ui.screens

import android.Manifest
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.ThumbUp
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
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
import com.example.ui.theme.LocalUltronThemeTokens
import com.example.ui.theme.UltronCrimson
import com.example.viewmodel.JarvisViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    val routineSuggestion by viewModel.routineSuggestion.collectAsStateWithLifecycle()
    val smartReplyPrompt by viewModel.smartReplyPrompt.collectAsStateWithLifecycle()
    val liveTranslateState by viewModel.liveTranslateState.collectAsStateWithLifecycle()
    val socialSession by viewModel.socialSession.collectAsStateWithLifecycle()
    val pendingChatDraft by viewModel.pendingChatDraft.collectAsStateWithLifecycle()
    val tokens = LocalUltronThemeTokens.current

    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(pendingChatDraft) {
        val draft = viewModel.consumePromptDraft()
        if (!draft.isNullOrBlank()) {
            inputText = "$draft "
        }
    }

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

    LaunchedEffect(messages.size, streamingReply, isThinking) {
        val total = messages.size + (if (streamingReply.isNotBlank() || isThinking) 1 else 0)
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
                Text("AI CONVERSATION", style = MaterialTheme.typography.headlineMedium, color = tokens.textPrimary)
                Text(
                    text = "${activeAgent.displayName} • $geminiStatus",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (aiError != null) tokens.error else tokens.primary,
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
                        color = tokens.error.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, tokens.error)
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                            Text("STOP", style = MaterialTheme.typography.labelSmall, color = tokens.error)
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                }
                IconButton(onClick = onOpenVoice, modifier = Modifier.testTag("chat_voice_mode_btn")) {
                    Icon(Icons.Default.GraphicEq, contentDescription = "Voice console", tint = tokens.primary)
                }
                IconButton(onClick = { viewModel.startNewConversation() }, modifier = Modifier.testTag("chat_new_session_btn")) {
                    Icon(Icons.Default.AddComment, contentDescription = "New chat", tint = tokens.secondary)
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
                    color = if (active) tokens.primary else tokens.textMuted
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
                color = tokens.surfaceElevated,
                border = BorderStroke(1.dp, if (reasoningState.isPaused) tokens.error else tokens.borderStrong)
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
                            ReasoningStage.PAUSED -> tokens.error
                            ReasoningStage.VERIFYING -> tokens.success
                            else -> tokens.primary
                        }
                    )
                    Text(
                        text = reasoningState.progressSummary.ifBlank { "Working..." },
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textPrimary,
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
                        color = tokens.surface,
                        border = BorderStroke(1.dp, tokens.border)
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                            Text(
                                if (reasoningState.isPaused) "RESUME" else "PAUSE",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.primary
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .height(48.dp)
                            .clickable { viewModel.executeEmergencyStop(spokenFeedback = false) }
                            .testTag("chat_stage_stop_btn"),
                        shape = RoundedCornerShape(8.dp),
                        color = tokens.error.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, tokens.error)
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                            Text("ULTRON STOP", style = MaterialTheme.typography.labelSmall, color = tokens.error)
                        }
                    }
                }
            }
        }

        // Live Autonomous Mission Execution Card (Understand -> Analyse -> Plan -> Execute -> Verify -> Report)
        val activeMission by viewModel.activeMission.collectAsStateWithLifecycle()

        // Routine learning suggestion card
        routineSuggestion?.let { suggestion ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .testTag("chat_routine_suggestion_card"),
                shape = RoundedCornerShape(12.dp),
                color = tokens.surfaceElevated,
                border = BorderStroke(1.dp, tokens.success.copy(alpha = 0.7f))
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("ROUTINE LEARNED", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = tokens.success)
                    Text(suggestion.message, style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clickable { viewModel.acceptRoutineSuggestion() }
                                .testTag("routine_suggestion_accept_btn"),
                            shape = RoundedCornerShape(8.dp),
                            color = tokens.success.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, tokens.success)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("ACCEPT RULE", style = MaterialTheme.typography.labelSmall, color = tokens.success)
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clickable { viewModel.dismissRoutineSuggestion() }
                                .testTag("routine_suggestion_dismiss_btn"),
                            shape = RoundedCornerShape(8.dp),
                            color = tokens.surface,
                            border = BorderStroke(1.dp, tokens.border)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("DISMISS", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                            }
                        }
                    }
                }
            }
        }

        // Smart Reply 3-suggestion draft card for incoming SMS/WhatsApp notifications
        smartReplyPrompt?.let { prompt ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .testTag("chat_smart_reply_card"),
                shape = RoundedCornerShape(12.dp),
                color = tokens.surfaceElevated,
                border = BorderStroke(1.dp, tokens.primary.copy(alpha = 0.65f))
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("SMART REPLY • ${prompt.sender}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = tokens.primary)
                        Text(
                            "DISMISS",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textMuted,
                            modifier = Modifier.clickable { viewModel.dismissSmartReplyPrompt() }.padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                    Text(prompt.message, style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        prompt.suggestions.forEachIndexed { idx, chipText ->
                            Surface(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clickable { viewModel.openSmartReplyDraft(chipText) }
                                    .testTag("smart_reply_chip_$idx"),
                                shape = RoundedCornerShape(10.dp),
                                color = tokens.primary.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, tokens.borderStrong)
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                                    Text(chipText, style = MaterialTheme.typography.labelSmall, color = tokens.textPrimary, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Live Translate active control bar
        AnimatedVisibility(visible = liveTranslateState.isActive) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .testTag("chat_live_translate_bar"),
                shape = RoundedCornerShape(12.dp),
                color = tokens.surfaceElevated,
                border = BorderStroke(1.dp, tokens.primary)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val src = if (liveTranslateState.nextSpeakerIsA) liveTranslateState.langA else liveTranslateState.langB
                    val dst = if (liveTranslateState.nextSpeakerIsA) liveTranslateState.langB else liveTranslateState.langA
                    Text(
                        "${com.example.engine.UltronLiveTranslateEngine.languageDisplayName(src)} -> ${com.example.engine.UltronLiveTranslateEngine.languageDisplayName(dst)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = tokens.primary,
                        modifier = Modifier.weight(1f).clickable { viewModel.swapLiveTranslateDirection() }
                    )
                    Surface(
                        modifier = Modifier.height(48.dp).clickable { viewModel.cycleLiveTranslatePair() }.testTag("live_translate_pair_btn"),
                        shape = RoundedCornerShape(8.dp),
                        color = tokens.surface,
                        border = BorderStroke(1.dp, tokens.border)
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                            Text("PAIR", style = MaterialTheme.typography.labelSmall, color = tokens.textPrimary)
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        modifier = Modifier.height(48.dp).clickable { viewModel.stopLiveTranslate() }.testTag("live_translate_stop_btn"),
                        shape = RoundedCornerShape(8.dp),
                        color = tokens.error.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, tokens.error)
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                            Text("STOP", style = MaterialTheme.typography.labelSmall, color = tokens.error)
                        }
                    }
                }
            }
        }

        // Social Media Manager active post cards inside Chat
        AnimatedVisibility(visible = socialSession.active && socialSession.options.isNotEmpty()) {
            val profile = remember(settings.socialProfile) {
                com.example.engine.SocialProfile.fromJson(settings.socialProfile)
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .testTag("chat_social_manager_cards"),
                shape = RoundedCornerShape(14.dp),
                color = tokens.surface,
                border = BorderStroke(1.dp, tokens.primary.copy(alpha = 0.6f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(310.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${profile.chipLabel} · ${socialSession.platform.displayName}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = tokens.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { viewModel.dismissSocialSession() }) {
                            Icon(Icons.Default.Close, contentDescription = "Hide post cards", tint = tokens.textSecondary)
                        }
                    }
                    socialSession.options.forEach { opt ->
                        com.example.ui.components.SocialPostOptionCard(
                            option = opt,
                            onUseThis = { viewModel.useSocialPostOption(socialSession.platform, opt) },
                            onRegenerate = { viewModel.generateSocialPostPack(socialSession.platform, socialSession.topic, socialSession.goal, postToChat = false) },
                            onTranslate = { viewModel.translateSocialOption(opt) },
                            onCopy = { viewModel.copySocialCaption(opt.fullCaptionText) }
                        )
                    }
                }
            }
        }
        AnimatedVisibility(visible = activeMission.missionId.isNotBlank()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .testTag("chat_autonomous_mission_card"),
                shape = RoundedCornerShape(12.dp),
                color = tokens.surfaceElevated,
                border = BorderStroke(
                    1.dp,
                    when (activeMission.phase) {
                        com.example.engine.MissionPhase.NEEDS_APPROVAL -> tokens.warning
                        com.example.engine.MissionPhase.STOPPED, com.example.engine.MissionPhase.FAILED -> tokens.error
                        com.example.engine.MissionPhase.REPORT -> tokens.success
                        else -> tokens.primary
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
                                com.example.engine.MissionPhase.NEEDS_APPROVAL -> tokens.warning
                                com.example.engine.MissionPhase.STOPPED, com.example.engine.MissionPhase.FAILED -> tokens.error
                                com.example.engine.MissionPhase.REPORT -> tokens.success
                                else -> tokens.primary
                            }
                        )
                        Text(
                            text = activeMission.goal,
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textPrimary,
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
                                color = tokens.error.copy(alpha = 0.22f),
                                border = BorderStroke(1.dp, tokens.error)
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                                    Text("STOP", style = MaterialTheme.typography.labelSmall, color = tokens.error)
                                }
                            }
                        } else {
                            Surface(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clickable { viewModel.dismissMissionCard() }
                                    .testTag("mission_dismiss_btn"),
                                shape = RoundedCornerShape(8.dp),
                                color = tokens.surface,
                                border = BorderStroke(1.dp, tokens.border)
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                                    Text("DISMISS", style = MaterialTheme.typography.labelSmall, color = tokens.textMuted)
                                }
                            }
                        }
                    }
                    if (activeMission.summary.isNotBlank()) {
                        Text(
                            text = activeMission.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textPrimary,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    activeMission.steps.takeLast(3).forEach { st ->
                        Text(
                            text = "[${st.status}] ${st.phase.label}: ${st.title} — ${st.detail}",
                            style = MaterialTheme.typography.labelSmall,
                            color = when (st.status) {
                                "SUCCESS" -> tokens.success
                                "FAILED", "BLOCKED" -> tokens.error
                                else -> tokens.textMuted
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
                    borderColor = tokens.border
                ) {
                    Text("NEURAL DIALOGUE READY", style = MaterialTheme.typography.titleLarge, color = tokens.textPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Converse naturally with ULTRON in English, Bengali, Hindi, Hinglish, or Banglish, or trigger multi-step Android actions.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.textSecondary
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
                                        shape = RoundedCornerShape(tokens.cornerRadius.coerceAtMost(14.dp)),
                                        color = tokens.surfaceElevated,
                                        border = BorderStroke(1.dp, tokens.border)
                                    ) {
                                        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                                            Text(sample, style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                                shape = RoundedCornerShape(tokens.cornerRadius.coerceAtMost(14.dp)),
                                color = tokens.surfaceElevated,
                                border = BorderStroke(1.dp, tokens.border)
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                                    Text(sample, style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                            } else null,
                            onOpenUrl = { url -> viewModel.appLauncher.openUrl(url) },
                            onExportDeepResearchPdf = { report -> viewModel.exportDeepResearchPdf(report) }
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
                    } else if (isThinking) {
                        item(key = "chat_typing_indicator") {
                            ChatTypingIndicatorBubble()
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
                    color = tokens.warning,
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
                        shape = RoundedCornerShape(tokens.cornerRadius.coerceAtMost(14.dp)),
                        color = tokens.primary.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, tokens.primary.copy(alpha = 0.6f))
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(opt, style = MaterialTheme.typography.labelSmall, color = tokens.textPrimary, maxLines = 1)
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
                Icon(Icons.Default.CenterFocusStrong, contentDescription = "Open AI Vision", tint = tokens.primary)
            }
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Ask or tell ULTRON to write, analyze, code...", color = tokens.textMuted) },
                singleLine = false,
                maxLines = 4,
                modifier = Modifier.weight(1f).testTag("chat_input_field"),
                shape = RoundedCornerShape(tokens.cornerRadius.coerceAtMost(18.dp)),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = tokens.primary,
                    unfocusedBorderColor = tokens.border,
                    focusedContainerColor = tokens.surfaceElevated,
                    unfocusedContainerColor = tokens.surface,
                    focusedTextColor = tokens.textPrimary,
                    unfocusedTextColor = tokens.textPrimary,
                    cursorColor = tokens.primary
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
                color = if (isListening) tokens.success.copy(alpha = 0.22f) else if (isSpeaking) tokens.error.copy(alpha = 0.22f) else tokens.primary.copy(alpha = 0.16f),
                border = BorderStroke(1.2.dp, if (isListening) tokens.success else if (isSpeaking) tokens.error else tokens.primary)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = when {
                            isSpeaking -> Icons.Default.Stop
                            isListening -> Icons.Default.MicOff
                            else -> Icons.Default.Mic
                        },
                        contentDescription = "Voice toggle",
                        tint = if (isListening) tokens.success else if (isSpeaking) tokens.error else tokens.primary,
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
                            if (liveTranslateState.isActive) {
                                viewModel.submitLiveTranslateTurn(inputText)
                            } else {
                                viewModel.sendUserMessage(inputText)
                            }
                            inputText = ""
                        }
                        .testTag("chat_send_btn"),
                    shape = CircleShape,
                    color = tokens.primary
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatTypingIndicatorBubble() {
    val tokens = LocalUltronThemeTokens.current
    val animationsOn = tokens.animationLevel != "OFF"
    val transition = if (animationsOn) rememberInfiniteTransition(label = "ultron_typing") else null
    val dot1 = transition?.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
        label = "dot1"
    )?.value ?: 0.85f
    val dot2 = transition?.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, delayMillis = 140), RepeatMode.Reverse),
        label = "dot2"
    )?.value ?: 0.6f
    val dot3 = transition?.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, delayMillis = 280), RepeatMode.Reverse),
        label = "dot3"
    )?.value ?: 0.35f

    val shape = RoundedCornerShape(tokens.bubbleRadius)
    val bgColor = if (tokens.glassBlurEnabled) tokens.surface.copy(alpha = 0.82f) else tokens.surfaceElevated

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chat_typing_indicator"),
        horizontalArrangement = Arrangement.Start
    ) {
        Row(
            modifier = Modifier
                .clip(shape)
                .background(bgColor)
                .border(1.dp, tokens.border, shape)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(dot1, dot2, dot3).forEach { alpha ->
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .alpha(alpha)
                        .clip(CircleShape)
                        .background(tokens.primary)
                )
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
    onRegenerate: (() -> Unit)? = null,
    onOpenUrl: ((String) -> Unit)? = null,
    onExportDeepResearchPdf: ((com.example.engine.DeepResearchReport) -> Unit)? = null
) {
    val tokens = LocalUltronThemeTokens.current
    val context = LocalContext.current
    val isUser = msg.role == "user"
    val isSystem = msg.role == "system"
    var liked by remember(msg.id) { mutableStateOf(false) }

    val bubbleShape = RoundedCornerShape(16.dp)
    val bubbleBg = when {
        isUser -> tokens.primary.copy(alpha = 0.14f)
        isSystem -> tokens.error.copy(alpha = 0.10f)
        else -> tokens.surface.copy(alpha = if (tokens.glassBlurEnabled) 0.92f else 1f)
    }
    val bubbleBorder = when {
        isUser -> tokens.primary.copy(alpha = 0.45f)
        isSystem -> tokens.error.copy(alpha = 0.45f)
        else -> tokens.borderSubtleHairline
    }
    val bodyColor = when {
        isSystem -> tokens.textPrimary
        else -> tokens.textPrimary
    }
    val metaColor = tokens.textMuted
    val formattedTime = remember(msg.timestamp) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(msg.timestamp))
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth(widthFraction)
                .height(IntrinsicSize.Min)
                .clip(bubbleShape)
                .background(bubbleBg)
                .border(1.dp, bubbleBorder, bubbleShape)
        ) {
            if (!isUser) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(if (isSystem) tokens.error else tokens.primary)
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 2.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when {
                                isUser -> "YOU"
                                isSystem -> "SYSTEM"
                                else -> "ULTRON"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = when {
                                isUser -> tokens.primary
                                isSystem -> tokens.error
                                else -> tokens.glow
                            }
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!msg.actionBadge.isNullOrBlank()) {
                                Text(
                                    text = msg.actionBadge.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.success
                                )
                            }
                            Text(
                                text = formattedTime,
                            style = MaterialTheme.typography.bodySmall,
                            color = metaColor
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                val webCard = remember(msg.content) { com.example.engine.WebSearchCardCodec.decode(msg.content) }
                val researchCard = remember(msg.content) { com.example.engine.DeepResearchCardCodec.decode(msg.content) }
                val factCard = remember(msg.content) { com.example.engine.FactCheckCardCodec.decode(msg.content) }
                if (researchCard != null) {
                    Column(
                        modifier = Modifier.fillMaxWidth().testTag("chat_deep_research_card"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "DEEP RESEARCH: ${researchCard.topic}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = tokens.primary
                        )
                        SelectionContainer {
                            Text(researchCard.summary, style = MaterialTheme.typography.bodyMedium, color = bodyColor)
                        }
                        if (researchCard.keyPoints.isNotEmpty()) {
                            Text("KEY POINTS", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = tokens.success)
                            researchCard.keyPoints.take(5).forEachIndexed { idx, pt ->
                                Text("${idx + 1}. $pt", style = MaterialTheme.typography.bodySmall, color = bodyColor)
                            }
                        }
                        if (researchCard.sources.isNotEmpty()) {
                            Text("SOURCES", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = tokens.secondary)
                            researchCard.sources.take(6).forEachIndexed { idx, src ->
                                Text(
                                    text = "${idx + 1}. ${src.title} — ${src.url}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.primary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clickable { onOpenUrl?.invoke(src.url) }
                                )
                            }
                        }
                        if (onExportDeepResearchPdf != null) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clickable { onExportDeepResearchPdf(researchCard) }
                                    .testTag("chat_research_export_pdf"),
                                shape = RoundedCornerShape(tokens.cornerRadius.coerceAtMost(14.dp)),
                                color = tokens.primary.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, tokens.borderStrong)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("EXPORT REPORT AS PDF", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = tokens.textPrimary)
                                }
                            }
                        }
                    }
                } else if (factCard != null) {
                    val verdictColor = when (factCard.verdict) {
                        "TRUE" -> tokens.success
                        "FALSE" -> tokens.error
                        else -> tokens.warning
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth().testTag("chat_fact_check_card"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(label = "VERDICT: ${factCard.verdict}", color = verdictColor)
                        }
                        Text(factCard.claim, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = bodyColor)
                        SelectionContainer {
                            Text(factCard.reason, style = MaterialTheme.typography.bodyMedium, color = bodyColor)
                        }
                        factCard.sources.take(3).forEachIndexed { idx, src ->
                            Text(
                                text = "${idx + 1}. ${src.title} — ${src.url}",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable { onOpenUrl?.invoke(src.url) }
                            )
                        }
                    }
                } else if (webCard != null) {
                    Column(
                        modifier = Modifier.fillMaxWidth().testTag("chat_web_search_card"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "QUERY: ${webCard.query}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = tokens.primary
                        )
                        if (webCard.summary.isNotBlank()) {
                            SelectionContainer {
                                Text(
                                    text = webCard.summary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = bodyColor
                                )
                            }
                        }
                        webCard.results.take(5).forEachIndexed { idx, item ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenUrl?.invoke(item.url) }
                                    .testTag("chat_web_result_$idx"),
                                shape = RoundedCornerShape(tokens.cornerRadius.coerceAtMost(14.dp)),
                                color = tokens.surfaceElevated,
                                border = BorderStroke(1.dp, tokens.border)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "${idx + 1}. ${item.title}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = tokens.textPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.url,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (item.snippet.isNotBlank()) {
                                        Text(
                                            text = item.snippet,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tokens.textSecondary,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    SelectionContainer {
                        Text(msg.content, style = MaterialTheme.typography.bodyMedium, color = bodyColor)
                    }
                }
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
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy message", tint = metaColor, modifier = Modifier.size(16.dp))
                        }
                    }
                    if (!isUser && !isSystem) {
                        IconButton(
                            onClick = { liked = !liked },
                            modifier = Modifier.testTag("chat_like_${msg.id}")
                        ) {
                            Icon(
                                imageVector = if (liked) Icons.Default.ThumbUp else Icons.Outlined.ThumbUp,
                                contentDescription = if (liked) "Liked" else "Like reply",
                                tint = if (liked) tokens.primary else metaColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, msg.content)
                            }
                            runCatching { context.startActivity(Intent.createChooser(send, "Share message")) }
                        },
                        modifier = Modifier.testTag("chat_share_${msg.id}")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Share message", tint = metaColor, modifier = Modifier.size(16.dp))
                    }
                    if (onEdit != null && isUser) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.testTag("chat_edit_${msg.id}")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit in input", tint = metaColor, modifier = Modifier.size(16.dp))
                        }
                    }
                    if (onSaveNote != null && !isUser) {
                        IconButton(
                            onClick = onSaveNote,
                            modifier = Modifier.testTag("chat_save_${msg.id}")
                        ) {
                            Icon(Icons.Default.BookmarkAdd, contentDescription = "Save to Notes", tint = metaColor, modifier = Modifier.size(16.dp))
                        }
                    }
                    if (onRegenerate != null) {
                        IconButton(
                            onClick = onRegenerate,
                            modifier = Modifier.testTag("chat_regen_${msg.id}")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Regenerate reply", tint = tokens.primary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}
}
