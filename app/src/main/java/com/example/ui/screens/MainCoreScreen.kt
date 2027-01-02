package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.WbSunny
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.engine.DeviceTelemetry
import com.example.engine.VoiceCoreState
import com.example.engine.WeatherReport
import com.example.engine.ArcReactorConfig
import com.example.engine.ArcReactorPowerState
import com.example.ui.components.ArcCoreCanvas
import com.example.ui.components.FloatingHudPanelOverlay
import com.example.ui.components.HolographicPedestalCanvas
import com.example.ui.components.HudGlassCard
import com.example.ui.components.LiveWaveformCanvas
import com.example.ui.components.UltronArcReactorCanvas
import com.example.ui.components.UltronAvatarCanvas
import com.example.ui.components.UltronFullLogo
import com.example.ui.components.UltronHexEmblemCanvas
import com.example.ui.components.UltronLogoState
import com.example.ui.components.UltronQuietHomeBackground
import com.example.ui.theme.JarvisBorderSubtle
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.LocalUltronMotionConfig
import com.example.ui.theme.LocalUltronThemeTokens
import com.example.ui.theme.UltronCrimson
import com.example.viewmodel.JarvisViewModel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val GoldStar = Color(0xFFFFD54F)

@Composable
fun MainCoreScreen(
    viewModel: JarvisViewModel,
    onOpenVoice: () -> Unit,
    onOpenVision: () -> Unit,
    onNavigate: (String) -> Unit = {}
) {
    val coreState by viewModel.coreState.collectAsStateWithLifecycle()
    val rms by viewModel.rmsLevel.collectAsStateWithLifecycle()
    val mouthOpenLevel by viewModel.mouthOpenLevel.collectAsStateWithLifecycle()
    val visemeShape by viewModel.visemeShape.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val reactorConfig = remember(settings.arcReactorConfigJson) {
        ArcReactorConfig.deserialize(settings.arcReactorConfigJson)
    }
    val messages by viewModel.messages.collectAsStateWithLifecycle()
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
    val weatherReport by viewModel.weatherReport.collectAsStateWithLifecycle()
    val isWakeServiceRunning by viewModel.isWakeServiceRunning.collectAsStateWithLifecycle()
    val isWakeMicMonitoring by viewModel.isWakeMicMonitoring.collectAsStateWithLifecycle()
    val isWakePrivacyMuted by viewModel.isWakePrivacyMuted.collectAsStateWithLifecycle()
    val wakeStandbyStatus by viewModel.wakeStandbyStatus.collectAsStateWithLifecycle()
    val liveWakeRms by viewModel.liveWakeRms.collectAsStateWithLifecycle()
    val audioPlayback by viewModel.audioPlaybackState.collectAsStateWithLifecycle()
    val videoPlayback by viewModel.videoPlaybackState.collectAsStateWithLifecycle()
    val openWindowsMap by viewModel.floatingWindows.collectAsStateWithLifecycle()
    val reactorPowerState = remember(coreState, isThinking, telemetry.isOnline, aiError, voiceError) {
        ArcReactorPowerState.fromRuntime(
            voiceState = coreState,
            isThinking = isThinking,
            isExecuting = false,
            isOnline = telemetry.isOnline,
            hasError = aiError != null || voiceError != null
        )
    }

    val activityMode = remember(audioPlayback.isPlaying, videoPlayback.isPlaying, openWindowsMap) {
        com.example.engine.UltronActivityModeResolver.resolve(
            isAudioPlaying = audioPlayback.isPlaying,
            isVideoPlaying = videoPlayback.isPlaying,
            openWindows = openWindowsMap.values
        )
    }

    var inputText by remember { mutableStateOf("") }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        viewModel.refreshWorldInfoWeather()
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    val dateString = remember(nowMillis) {
        SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault()).format(Date(nowMillis))
    }
    val timeString = remember(nowMillis) {
        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(nowMillis))
    }
    val ramUsedPct = remember(telemetry.ramTotalGb, telemetry.ramAvailableGb) {
        if (telemetry.ramTotalGb > 0.0) {
            (((telemetry.ramTotalGb - telemetry.ramAvailableGb) / telemetry.ramTotalGb) * 100.0).toInt().coerceIn(0, 100)
        } else 0
    }
    val cpuCores = remember { Runtime.getRuntime().availableProcessors() }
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

    val primaryAccent = MaterialTheme.colorScheme.primary
    val coreColor = when (coreState) {
        VoiceCoreState.LISTENING -> JarvisEmerald
        VoiceCoreState.THINKING -> UltronCrimson
        VoiceCoreState.SPEAKING -> LocalUltronThemeTokens.current.secondary
        VoiceCoreState.ERROR -> UltronCrimson
        else -> primaryAccent
    }
    val effectiveLevel = when {
        isSpeaking -> 0.65f
        isListening -> rms
        isWakeMicMonitoring -> liveWakeRms * 0.55f
        else -> rms.coerceAtLeast(0.16f)
    }

    val voiceTitle = when {
        isListening -> "Listening..."
        isThinking -> "Analyzing..."
        isSpeaking -> "Speaking..."
        isWakePrivacyMuted -> "Mic Muted"
        isWakeMicMonitoring -> "Listening..."
        voiceError != null -> "Voice Alert"
        else -> "Standing By"
    }
    val voiceSubtitle = when {
        isListening && partialTranscript.isNotBlank() -> partialTranscript
        isWakePrivacyMuted -> "Tap mic to unmute"
        isWakeMicMonitoring -> "Say \"Hey ULTRON\""
        isWakeServiceRunning -> wakeStandbyStatus
        else -> "Tap mic or say Hey ULTRON"
    }

    val heroSubtitle = when {
        voiceError != null -> voiceError.orEmpty()
        aiError != null -> aiError.orEmpty()
        isListening && partialTranscript.isNotBlank() -> "\"$partialTranscript\""
        isListening -> recognitionStatus
        isThinking -> "Processing via ${activeAgent.displayName}..."
        latestReplyText.isNotBlank() -> latestReplyText
        else -> "I am here. How can I help you?"
    }

    val triggerMic = {
        when {
            isSpeaking -> viewModel.stopSpeaking()
            isListening -> viewModel.stopVoiceInput()
            telemetry.hasMicPermission -> viewModel.startVoiceInput()
            else -> micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        UltronQuietHomeBackground(
            presetId = settings.homeBackgroundPreset,
            brightness = settings.homeBackgroundBrightness,
            modifier = Modifier.fillMaxSize()
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp)
        ) {
            // === REFERENCE TOP HEADER BAR ===
            ReferenceTopHeaderBar(
                telemetry = telemetry,
                logoState = UltronLogoState.fromVoiceCore(coreState, telemetry.isOnline),
                dateString = dateString,
                timeString = timeString,
                primaryAccent = primaryAccent,
                onOpenSearch = { viewModel.openFloatingWindow(com.example.engine.UltronFloatingWindowType.UNIVERSAL_SEARCH) },
                onOpenDeck = { onNavigate("deck") },
                onOpenDesktop = { onNavigate("desktop_workspace") },
                onNewChat = { viewModel.startNewConversation() }
            )

            // === MAIN 3-COLUMN COCKPIT HUD ===
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val wideLayout = maxWidth >= 600.dp
                val compactHeight = maxHeight < 340.dp

                if (wideLayout) {
                    val avatarSize = (maxHeight * 0.54f).coerceIn(124.dp, 210.dp)
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // LEFT COLUMN: SYSTEM STATUS, QUICK ACCESS (3x2), ACTIVE TASKS
                        Column(
                            modifier = Modifier
                                .weight(0.92f)
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SystemStatusHudPanel(
                                telemetry = telemetry,
                                ramUsedPct = ramUsedPct,
                                cpuCores = cpuCores,
                                geminiStatus = geminiStatus,
                                primaryAccent = primaryAccent,
                                onClick = { onNavigate("diagnostics") }
                            )
                            QuickAccessGridPanel(
                                primaryAccent = primaryAccent,
                                onNavigate = onNavigate,
                                onOpenBrowser = { viewModel.openInInternalBrowser("https://duckduckgo.com") }
                            )
                            ActiveTasksHudPanel(
                                notifCount = notificationsLog.size,
                                isWakeRunning = isWakeServiceRunning,
                                isBusy = isThinking || isSpeaking,
                                primaryAccent = primaryAccent,
                                onClick = { onNavigate("task_manager") }
                            )
                        }

                        // CENTER COLUMN: RADAR RETICLE, 3D AVATAR + RINGS, ULTRON TITLE, WAVEFORM, PEDESTAL, COMPACT INPUT
                        Box(
                            modifier = Modifier
                                .weight(1.36f)
                                .fillMaxSize()
                        ) {
                            // Subtle tactical radar crosshair in upper-left matching reference cockpit
                            RadarReticleCanvas(
                                primaryAccent = primaryAccent,
                                modifier = Modifier
                                    .size(if (compactHeight) 42.dp else 56.dp)
                                    .align(Alignment.TopStart)
                                    .padding(4.dp)
                            )

                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    CentralAvatarViewport(
                                        avatarStyle = settings.avatarStyle,
                                        eyeColorId = settings.avatarEyeColor,
                                        customAvatarUri = settings.customAvatarUri,
                                        avatarScale = settings.avatarScale,
                                        coreState = coreState,
                                        effectiveLevel = effectiveLevel,
                                        mouthOpenLevel = mouthOpenLevel,
                                        visemeShape = visemeShape,
                                        visualEffects = settings.visualEffects,
                                        avatarSize = avatarSize,
                                        reactorConfig = reactorConfig,
                                        reactorPowerState = reactorPowerState,
                                        showAvatar = settings.homeHeroMode != "REACTOR_ONLY",
                                        onTapAvatar = triggerMic,
                                        onTapReactor = { onNavigate("settings") }
                                    )

                                    Text(
                                        text = "ULTRON",
                                        style = (if (compactHeight) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineLarge)
                                            .copy(
                                                fontWeight = FontWeight.ExtraBold,
                                                fontStyle = FontStyle.Italic,
                                                letterSpacing = 3.sp
                                            ),
                                        color = primaryAccent
                                    )
                                    Text(
                                        text = heroSubtitle,
                                        style = if (compactHeight) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                                        color = if (voiceError != null || aiError != null) LocalUltronThemeTokens.current.error else LocalUltronThemeTokens.current.textPrimary,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .fillMaxWidth(0.92f)
                                            .clickable { if (latestReplyText.isNotBlank()) onNavigate("chat") }
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = primaryAccent.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, primaryAccent.copy(alpha = 0.55f)),
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .clickable {
                                                when (activityMode) {
                                                    com.example.engine.UltronActivityMode.MUSIC -> viewModel.openFloatingWindow(com.example.engine.UltronFloatingWindowType.MEDIA_PLAYER)
                                                    com.example.engine.UltronActivityMode.VIDEO -> viewModel.openFloatingWindow(com.example.engine.UltronFloatingWindowType.VIDEO_PLAYER)
                                                    com.example.engine.UltronActivityMode.CODING -> onNavigate("developer_studio")
                                                    com.example.engine.UltronActivityMode.RESEARCH -> viewModel.openFloatingWindow(com.example.engine.UltronFloatingWindowType.UNIVERSAL_SEARCH)
                                                    com.example.engine.UltronActivityMode.SYSTEM -> onNavigate("diagnostics")
                                                    else -> onOpenVoice()
                                                }
                                            }
                                            .testTag("dynamic_activity_mode_chip")
                                    ) {
                                        Text(
                                            text = "${activityMode.badge} • ${activityMode.hint}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.SemiBold),
                                            color = LocalUltronThemeTokens.current.secondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                                        )
                                    }
                                    LiveWaveformCanvas(
                                        audioLevel = effectiveLevel,
                                        isActive = isListening || isSpeaking || isThinking || isWakeMicMonitoring,
                                        accentColor = coreColor,
                                        modifier = Modifier
                                            .fillMaxWidth(0.86f)
                                            .height(if (compactHeight) 18.dp else 28.dp)
                                    )
                                    HolographicPedestalCanvas(
                                        audioLevel = effectiveLevel,
                                        isActive = isListening || isSpeaking || isThinking,
                                        primaryColor = primaryAccent,
                                        accentColor = UltronCrimson,
                                        modifier = Modifier
                                            .fillMaxWidth(0.92f)
                                            .height(if (compactHeight) 30.dp else 46.dp)
                                    )
                                }

                                // Sleek translucent command strip anchored at bottom of hero stage
                                CompactCommandInputRow(
                                    inputText = inputText,
                                    onInputChange = { inputText = it },
                                    isListening = isListening,
                                    isSpeaking = isSpeaking,
                                    primaryAccent = primaryAccent,
                                    onMicClick = triggerMic,
                                    onSend = {
                                        if (inputText.isNotBlank()) {
                                            viewModel.sendUserMessage(inputText)
                                            inputText = ""
                                        }
                                    }
                                )
                            }
                        }

                        // RIGHT COLUMN: LISTENING + RESPONSE, WORLD INFO (3D EARTH + REAL WEATHER), TOP FEATURES
                        Column(
                            modifier = Modifier
                                .weight(0.96f)
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            VoiceListeningAndResponseCard(
                                voiceTitle = voiceTitle,
                                voiceSubtitle = voiceSubtitle,
                                isPrivacyMuted = isWakePrivacyMuted,
                                isActive = isListening || isSpeaking || isThinking || isWakeMicMonitoring,
                                audioLevel = effectiveLevel,
                                transcriptText = when {
                                    isListening && partialTranscript.isNotBlank() -> partialTranscript
                                    latestReplyText.isNotBlank() -> latestReplyText
                                    else -> "I'm ready to assist you."
                                },
                                coreColor = coreColor,
                                primaryAccent = primaryAccent,
                                onOpenVoice = onOpenVoice,
                                onToggleMute = { viewModel.toggleWakePrivacyMute() }
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                WorldInfoHudCard(
                                    weatherReport = weatherReport,
                                    localTime = timeString,
                                    primaryAccent = primaryAccent,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onNavigate("assistant_tools") }
                                )
                            }

                            TopFeaturesHudCard(
                                primaryAccent = primaryAccent,
                                onNavigate = onNavigate,
                                onOpenVision = onOpenVision
                            )
                        }
                    }
                } else {
                    // Responsive Portrait Fallback
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CentralAvatarViewport(
                            avatarStyle = settings.avatarStyle,
                            eyeColorId = settings.avatarEyeColor,
                            customAvatarUri = settings.customAvatarUri,
                            avatarScale = settings.avatarScale,
                            coreState = coreState,
                            effectiveLevel = effectiveLevel,
                            mouthOpenLevel = mouthOpenLevel,
                            visemeShape = visemeShape,
                            visualEffects = settings.visualEffects,
                            avatarSize = 196.dp,
                            reactorConfig = reactorConfig,
                            reactorPowerState = reactorPowerState,
                            showAvatar = settings.homeHeroMode != "REACTOR_ONLY",
                            onTapAvatar = triggerMic,
                            onTapReactor = { onNavigate("settings") }
                        )
                        Text(
                            text = "ULTRON",
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontStyle = FontStyle.Italic,
                                letterSpacing = 3.sp
                            ),
                            color = primaryAccent
                        )
                        Text(
                            text = heroSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (voiceError != null || aiError != null) LocalUltronThemeTokens.current.error else LocalUltronThemeTokens.current.textPrimary,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        LiveWaveformCanvas(
                            audioLevel = effectiveLevel,
                            isActive = isListening || isSpeaking || isThinking || isWakeMicMonitoring,
                            accentColor = coreColor,
                            modifier = Modifier.fillMaxWidth(0.84f).height(26.dp)
                        )
                        HolographicPedestalCanvas(
                            audioLevel = effectiveLevel,
                            isActive = isListening || isSpeaking || isThinking,
                            primaryColor = primaryAccent,
                            accentColor = UltronCrimson,
                            modifier = Modifier.fillMaxWidth(0.88f).height(42.dp)
                        )
                        VoiceListeningAndResponseCard(
                            voiceTitle = voiceTitle,
                            voiceSubtitle = voiceSubtitle,
                            isPrivacyMuted = isWakePrivacyMuted,
                            isActive = isListening || isSpeaking || isThinking || isWakeMicMonitoring,
                            audioLevel = effectiveLevel,
                            transcriptText = latestReplyText.ifBlank { "I'm ready to assist you." },
                            coreColor = coreColor,
                            primaryAccent = primaryAccent,
                            onOpenVoice = onOpenVoice,
                            onToggleMute = { viewModel.toggleWakePrivacyMute() }
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SystemStatusHudPanel(
                                telemetry = telemetry,
                                ramUsedPct = ramUsedPct,
                                cpuCores = cpuCores,
                                geminiStatus = geminiStatus,
                                primaryAccent = primaryAccent,
                                modifier = Modifier.weight(1f),
                                onClick = { onNavigate("diagnostics") }
                            )
                            WorldInfoHudCard(
                                weatherReport = weatherReport,
                                localTime = timeString,
                                primaryAccent = primaryAccent,
                                modifier = Modifier.weight(1f),
                                onClick = { onNavigate("assistant_tools") }
                            )
                        }
                        QuickAccessGridPanel(
                            primaryAccent = primaryAccent,
                            onNavigate = onNavigate,
                            onOpenBrowser = { viewModel.openInInternalBrowser("https://duckduckgo.com") }
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ActiveTasksHudPanel(
                                notifCount = notificationsLog.size,
                                isWakeRunning = isWakeServiceRunning,
                                isBusy = isThinking || isSpeaking,
                                primaryAccent = primaryAccent,
                                modifier = Modifier.weight(1f),
                                onClick = { onNavigate("task_manager") }
                            )
                            TopFeaturesHudCard(
                                primaryAccent = primaryAccent,
                                modifier = Modifier.weight(1f),
                                onNavigate = onNavigate,
                                onOpenVision = onOpenVision
                            )
                        }
                        CompactCommandInputRow(
                            inputText = inputText,
                            onInputChange = { inputText = it },
                            isListening = isListening,
                            isSpeaking = isSpeaking,
                            primaryAccent = primaryAccent,
                            onMicClick = triggerMic,
                            onSend = {
                                if (inputText.isNotBlank()) {
                                    viewModel.sendUserMessage(inputText)
                                    inputText = ""
                                }
                            }
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                }

                // Dismissible Proactive Intelligence Pill (top-center overlay when active)
                proactiveHint?.let { hint ->
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 2.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = JarvisObsidianOrGlass(),
                        border = BorderStroke(1.dp, primaryAccent.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = hint,
                                style = MaterialTheme.typography.labelSmall,
                                color = LocalUltronThemeTokens.current.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconButton(onClick = { viewModel.dismissProactiveHint() }) {
                                Icon(Icons.Default.Close, contentDescription = "Dismiss hint", tint = LocalUltronThemeTokens.current.secondary, modifier = Modifier.size(14.dp))
                            }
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
private fun JarvisObsidianOrGlass(): Color = LocalUltronThemeTokens.current.surfaceElevated.copy(alpha = 0.94f)

@Composable
private fun ReferenceTopHeaderBar(
    telemetry: DeviceTelemetry,
    logoState: UltronLogoState,
    dateString: String,
    timeString: String,
    primaryAccent: Color,
    onOpenSearch: () -> Unit,
    onOpenDeck: () -> Unit,
    onOpenDesktop: () -> Unit,
    onNewChat: () -> Unit
) {
    val tokens = LocalUltronThemeTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Left: Official unified ULTRON AI Brand Lockup
        UltronFullLogo(
            emblemSize = 32.dp,
            fontSize = 18.sp,
            subtitle = "Advanced AI Assistant",
            state = logoState,
            primaryColor = primaryAccent
        )

        // Center: Reference Tagline Banner with glowing chevrons
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "<<<  ",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = primaryAccent,
                maxLines = 1
            )
            Text(
                text = "JARVIS-Style Intelligent Operating System",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp),
                color = tokens.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "  >>>",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = primaryAccent,
                maxLines = 1
            )
        }

        // Right: Telemetry icons + Battery + Date/Time + Quick Deck & New Chat
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (telemetry.isOnline) Icons.Default.Wifi else Icons.Default.WifiOff,
                contentDescription = "Wi-Fi status",
                tint = if (telemetry.isOnline) tokens.textPrimary else tokens.error,
                modifier = Modifier.size(14.dp)
            )
            Icon(
                imageVector = Icons.Default.Bluetooth,
                contentDescription = "Bluetooth status",
                tint = if (telemetry.bluetoothEnabled) primaryAccent else tokens.textMuted,
                modifier = Modifier.size(14.dp)
            )
            Icon(
                imageVector = Icons.Default.SignalCellularAlt,
                contentDescription = "Signal status",
                tint = if (telemetry.isOnline) primaryAccent else tokens.textMuted,
                modifier = Modifier.size(14.dp)
            )
            Icon(
                imageVector = if (telemetry.isCharging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryStd,
                contentDescription = "Battery",
                tint = if (telemetry.isCharging) tokens.success else primaryAccent,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = if (telemetry.batteryPercent >= 0) "${telemetry.batteryPercent}%" else "--",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = tokens.textPrimary
            )
            Column(
                modifier = Modifier.padding(start = 4.dp),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = dateString,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                    color = tokens.textSecondary,
                    maxLines = 1
                )
                Text(
                    text = timeString,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = tokens.textPrimary,
                    maxLines = 1
                )
            }
            IconButton(
                onClick = onOpenSearch,
                modifier = Modifier.testTag("home_global_search_btn")
            ) {
                Icon(Icons.Default.Search, contentDescription = "Global desktop search", tint = primaryAccent, modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = onOpenDeck,
                modifier = Modifier.testTag("home_deck_button")
            ) {
                Icon(Icons.Default.Dashboard, contentDescription = "Open Command Deck", tint = LocalUltronThemeTokens.current.secondary, modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = onOpenDesktop,
                modifier = Modifier.testTag("home_desktop_workspace_button")
            ) {
                Icon(Icons.Default.DesktopWindows, contentDescription = "Open Desktop OS", tint = JarvisCyan, modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = onNewChat,
                modifier = Modifier.testTag("new_session_button")
            ) {
                Icon(Icons.Default.AddComment, contentDescription = "New session", tint = primaryAccent, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun CentralAvatarViewport(
    avatarStyle: String,
    eyeColorId: String,
    customAvatarUri: String,
    avatarScale: Float,
    coreState: VoiceCoreState,
    effectiveLevel: Float,
    mouthOpenLevel: Float,
    visemeShape: String,
    visualEffects: String,
    avatarSize: Dp,
    reactorConfig: ArcReactorConfig,
    reactorPowerState: ArcReactorPowerState,
    showAvatar: Boolean = true,
    onTapAvatar: () -> Unit,
    onTapReactor: () -> Unit
) {
    // Always keep the 3D Avatar visibly rendered as the primary hero figure unless
    // the user explicitly selects REACTOR_ONLY mode in Home Display settings.
    val visibleAvatarStyle = if (avatarStyle.equals("CORE", ignoreCase = true) || avatarStyle.isBlank()) {
        "AVATAR_ULTRON_3D"
    } else {
        avatarStyle
    }
    Box(
        modifier = Modifier
            .size(avatarSize)
            .testTag("ai_avatar_stage"),
        contentAlignment = Alignment.Center
    ) {
        if (showAvatar) {
            UltronAvatarCanvas(
                state = coreState,
                audioLevel = effectiveLevel,
                feminineProfile = visibleAvatarStyle == "AVATAR_FEMALE",
                accentPrimary = MaterialTheme.colorScheme.primary,
                visualEffects = visualEffects,
                avatarStyle = visibleAvatarStyle,
                eyeColorId = eyeColorId,
                customAvatarUri = customAvatarUri,
                avatarScale = avatarScale,
                mouthOpenLevel = mouthOpenLevel,
                visemeShape = visemeShape,
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(onClick = onTapAvatar)
                    .testTag("ai_core_orb")
            )
            // Distinct live Arc Reactor docked at the chest/pedestal rim (never covers face/eyes)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .size((avatarSize * 0.34f).coerceIn(48.dp, 68.dp))
                    .clickable(onClick = onTapReactor)
                    .testTag("dashboard_arc_reactor_badge"),
                contentAlignment = Alignment.Center
            ) {
                UltronArcReactorCanvas(
                    config = reactorConfig,
                    powerState = reactorPowerState,
                    audioLevel = effectiveLevel,
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            UltronArcReactorCanvas(
                config = reactorConfig,
                powerState = reactorPowerState,
                audioLevel = effectiveLevel,
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(onClick = onTapAvatar)
                    .testTag("ai_core_orb")
            )
        }
    }
}

@Composable
private fun RadarReticleCanvas(
    primaryAccent: Color,
    modifier: Modifier = Modifier
) {
    val motion = LocalUltronMotionConfig.current
    val deg = if (motion.allowParticlesAndScan) {
        val transition = rememberInfiniteTransition(label = "radar")
        val d by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing)),
            label = "radarSweep"
        )
        d
    } else 45f
    Canvas(modifier = modifier) {
        val c = center
        val r = size.minDimension * 0.44f
        drawCircle(primaryAccent.copy(alpha = 0.4f), r, c, style = Stroke(1.2.dp.toPx()))
        drawCircle(primaryAccent.copy(alpha = 0.25f), r * 0.62f, c, style = Stroke(1.dp.toPx()))
        drawLine(primaryAccent.copy(alpha = 0.35f), Offset(c.x - r, c.y), Offset(c.x + r, c.y), 1.dp.toPx())
        drawLine(primaryAccent.copy(alpha = 0.35f), Offset(c.x, c.y - r), Offset(c.x, c.y + r), 1.dp.toPx())
        rotate(deg, c) {
            drawArc(
                color = UltronCrimson.copy(alpha = 0.85f),
                startAngle = 0f,
                sweepAngle = 55f,
                useCenter = false,
                topLeft = Offset(c.x - r * 0.85f, c.y - r * 0.85f),
                size = Size(r * 1.7f, r * 1.7f),
                style = Stroke(2.dp.toPx())
            )
        }
        drawCircle(primaryAccent, 2.dp.toPx(), c)
    }
}

@Composable
private fun SystemStatusHudPanel(
    telemetry: DeviceTelemetry,
    ramUsedPct: Int,
    cpuCores: Int,
    geminiStatus: String,
    primaryAccent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    HudGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("panel_system_status"),
        borderColor = primaryAccent.copy(alpha = 0.55f),
        cornerAccent = primaryAccent
    ) {
        Text(
            "SYSTEM STATUS",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
            color = primaryAccent
        )
        Spacer(Modifier.height(4.dp))
        CheckStatRow("AI Core", if ("Online" in geminiStatus || "Ready" in geminiStatus) "Online" else "Local", JarvisEmerald)
        CheckStatRow("Voice Engine", if (telemetry.hasMicPermission) "Ready" else "Permission", if (telemetry.hasMicPermission) JarvisEmerald else UltronCrimson)
        CheckStatRow("Internet", if (telemetry.isOnline) "Connected" else "Offline", if (telemetry.isOnline) JarvisEmerald else UltronCrimson)
        CheckStatRow("Battery", if (telemetry.batteryPercent >= 0) "${telemetry.batteryPercent}%" else "--", JarvisEmerald)
        CheckStatRow("RAM Usage", "$ramUsedPct%", if (ramUsedPct > 85) UltronCrimson else JarvisEmerald)
        CheckStatRow("CPU / Temp", "${cpuCores}C • ${telemetry.batteryTempC.toInt()}°C", JarvisEmerald)
    }
}

@Composable
private fun CheckStatRow(label: String, value: String, color: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 1.5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(12.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = LocalUltronThemeTokens.current.textPrimary,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = ": $value",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
            color = color,
            maxLines = 1
        )
    }
}

@Composable
private fun QuickAccessGridPanel(
    primaryAccent: Color,
    onNavigate: (String) -> Unit,
    onOpenBrowser: () -> Unit
) {
    HudGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("panel_quick_access"),
        borderColor = primaryAccent.copy(alpha = 0.55f),
        cornerAccent = primaryAccent
    ) {
        Text(
            "QUICK ACCESS",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
            color = primaryAccent
        )
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            NeonQuickTile(Icons.Default.Apps, "Apps", primaryAccent, Modifier.weight(1f)) { onNavigate("app_launcher") }
            NeonQuickTile(Icons.Default.FolderOpen, "Files", primaryAccent, Modifier.weight(1f)) { onNavigate("file_manager") }
            NeonQuickTile(Icons.Default.Settings, "Settings", primaryAccent, Modifier.weight(1f)) { onNavigate("settings") }
        }
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            NeonQuickTile(Icons.Default.CameraAlt, "Camera", primaryAccent, Modifier.weight(1f)) { onNavigate("vision") }
            NeonQuickTile(Icons.Default.Public, "Browser", primaryAccent, Modifier.weight(1f), onOpenBrowser)
            NeonQuickTile(Icons.Default.GridView, "More", primaryAccent, Modifier.weight(1f)) { onNavigate("deck") }
        }
    }
}

@Composable
private fun NeonQuickTile(
    icon: ImageVector,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(48.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.48f))
    ) {
        Column(
            modifier = Modifier.padding(2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = LocalUltronThemeTokens.current.textPrimary, modifier = Modifier.size(18.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = LocalUltronThemeTokens.current.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ActiveTasksHudPanel(
    notifCount: Int,
    isWakeRunning: Boolean,
    isBusy: Boolean,
    primaryAccent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    HudGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("panel_active_tasks"),
        borderColor = primaryAccent.copy(alpha = 0.55f),
        cornerAccent = primaryAccent
    ) {
        Text(
            "ACTIVE TASKS",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
            color = primaryAccent
        )
        Spacer(Modifier.height(3.dp))
        TaskDotRow("Monitoring Notifs ($notifCount)", if (notifCount > 0) JarvisEmerald else primaryAccent)
        TaskDotRow(if (isBusy) "Executing Task..." else "Ready for Commands", primaryAccent)
        TaskDotRow(if (isWakeRunning) "Background Service Active" else "Wake Standby Off", if (isWakeRunning) LocalUltronThemeTokens.current.success else LocalUltronThemeTokens.current.textMuted)
    }
}

@Composable
private fun TaskDotRow(label: String, dotColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 1.5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = dotColor, modifier = Modifier.size(11.dp))
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
            color = LocalUltronThemeTokens.current.textPrimary,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
    }
}

@Composable
private fun VoiceListeningAndResponseCard(
    voiceTitle: String,
    voiceSubtitle: String,
    isPrivacyMuted: Boolean,
    isActive: Boolean,
    audioLevel: Float,
    transcriptText: String,
    coreColor: Color,
    primaryAccent: Color,
    onOpenVoice: () -> Unit,
    onToggleMute: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Upper Voice Assistant Listening Box
        HudGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenVoice)
                .testTag("panel_voice_status"),
            borderColor = if (isPrivacyMuted) UltronCrimson.copy(alpha = 0.65f) else primaryAccent.copy(alpha = 0.6f),
            cornerAccent = if (isPrivacyMuted) UltronCrimson else primaryAccent
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier.testTag("core_wake_mute_btn")
                ) {
                    Icon(
                        imageVector = if (isPrivacyMuted) Icons.Default.MicOff else Icons.Default.Mic,
                        contentDescription = if (isPrivacyMuted) "Unmute wake mic" else "Mute wake mic",
                        tint = if (isPrivacyMuted) LocalUltronThemeTokens.current.error else LocalUltronThemeTokens.current.textPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = voiceTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (isPrivacyMuted) LocalUltronThemeTokens.current.error else LocalUltronThemeTokens.current.textPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = voiceSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = primaryAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Waveform & Live Response Box
        HudGlassCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = primaryAccent.copy(alpha = 0.5f),
            cornerAccent = primaryAccent
        ) {
            LiveWaveformCanvas(
                audioLevel = audioLevel,
                isActive = isActive,
                accentColor = coreColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Hey ULTRON...",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = LocalUltronThemeTokens.current.textPrimary,
                maxLines = 1
            )
            Text(
                text = transcriptText,
                style = MaterialTheme.typography.labelSmall,
                color = LocalUltronThemeTokens.current.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WorldInfoHudCard(
    weatherReport: WeatherReport?,
    localTime: String,
    primaryAccent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "earthOrbit")
    val spinDeg by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(24_000, easing = LinearEasing)),
        label = "earthSpin"
    )
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(id = R.drawable.img_ultron_holo_earth_1798528984637)
    } else null

    HudGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("panel_world_info"),
        borderColor = primaryAccent.copy(alpha = 0.55f),
        cornerAccent = primaryAccent
    ) {
        Text(
            "WORLD INFO",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
            color = primaryAccent
        )
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier.size(66.dp),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = R.drawable.img_ultron_holo_earth_1798528984637,
                    contentDescription = "Holographic Earth",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                )
                Canvas(modifier = Modifier.fillMaxSize()) {
                    rotate(spinDeg, center) {
                        drawOval(
                            color = primaryAccent.copy(alpha = 0.65f),
                            topLeft = Offset(2.dp.toPx(), size.height * 0.34f),
                            size = Size(size.width - 4.dp.toPx(), size.height * 0.32f),
                            style = Stroke(1.2.dp.toPx())
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Default.WbSunny, contentDescription = null, tint = GoldStar, modifier = Modifier.size(13.dp))
                    Text(
                        text = if (weatherReport != null) {
                            "${weatherReport.temperatureC.toInt()}°C  ${weatherReport.condition}"
                        } else {
                            "Tap to fetch weather"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = LocalUltronThemeTokens.current.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, tint = primaryAccent, modifier = Modifier.size(13.dp))
                    Text(
                        text = weatherReport?.locationName ?: "Detecting location...",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = LocalUltronThemeTokens.current.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Default.Schedule, contentDescription = null, tint = primaryAccent, modifier = Modifier.size(13.dp))
                    Text(
                        text = localTime,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = LocalUltronThemeTokens.current.textPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun TopFeaturesHudCard(
    primaryAccent: Color,
    modifier: Modifier = Modifier,
    onNavigate: (String) -> Unit,
    onOpenVision: () -> Unit
) {
    val features = listOf(
        "Voice Control" to { onNavigate("voice") },
        "Screen Analysis" to onOpenVision,
        "Android Automation" to { onNavigate("automations") },
        "Smart Memory" to { onNavigate("memory_center") },
        "Multi-Language" to { onNavigate("settings") }
    )
    HudGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("panel_top_features"),
        borderColor = primaryAccent.copy(alpha = 0.55f),
        cornerAccent = primaryAccent
    ) {
        Text(
            "TOP FEATURES",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
            color = primaryAccent
        )
        Spacer(Modifier.height(3.dp))
        features.forEach { (label, action) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = action)
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.Star, contentDescription = null, tint = GoldStar, modifier = Modifier.size(12.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = LocalUltronThemeTokens.current.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CompactCommandInputRow(
    inputText: String,
    onInputChange: (String) -> Unit,
    isListening: Boolean,
    isSpeaking: Boolean,
    primaryAccent: Color,
    onMicClick: () -> Unit,
    onSend: () -> Unit
) {
    val tokens = LocalUltronThemeTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        OutlinedTextField(
            value = inputText,
            onValueChange = onInputChange,
            placeholder = {
                Text(
                    "Ask or command ULTRON...",
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.textMuted
                )
            },
            singleLine = true,
            modifier = Modifier
                .weight(1f)
                .testTag("command_input_field"),
            shape = RoundedCornerShape(tokens.cornerRadius.coerceAtMost(24.dp)),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = primaryAccent,
                unfocusedBorderColor = primaryAccent.copy(alpha = 0.45f),
                focusedContainerColor = tokens.surfaceElevated.copy(alpha = 0.92f),
                unfocusedContainerColor = tokens.surface.copy(alpha = 0.85f),
                focusedTextColor = tokens.textPrimary,
                unfocusedTextColor = tokens.textPrimary,
                cursorColor = primaryAccent
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onSend() })
        )
        Surface(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onMicClick)
                .testTag("core_mic_button"),
            shape = CircleShape,
            color = when {
                isListening -> tokens.success.copy(alpha = 0.25f)
                isSpeaking -> tokens.error.copy(alpha = 0.25f)
                else -> primaryAccent.copy(alpha = 0.16f)
            },
            border = BorderStroke(1.5.dp, if (isListening) tokens.success else if (isSpeaking) tokens.error else primaryAccent)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = when {
                        isSpeaking -> Icons.Default.Stop
                        isListening -> Icons.Default.MicOff
                        else -> Icons.Default.Mic
                    },
                    contentDescription = if (isListening) "Stop listening" else "Speak to ULTRON",
                    tint = if (isListening) tokens.success else if (isSpeaking) tokens.error else primaryAccent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        AnimatedVisibility(visible = inputText.isNotBlank()) {
            Surface(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onSend)
                    .testTag("send_command_button"),
                shape = CircleShape,
                color = primaryAccent
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send command",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
