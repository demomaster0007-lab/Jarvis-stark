package com.example.viewmodel

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppUsageEntity
import com.example.data.local.AutomationEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.JarvisDatabase
import com.example.data.local.JarvisPreferences
import com.example.data.local.JarvisSettings
import com.example.data.local.MemoryEntity
import com.example.data.local.MessageEntity
import com.example.data.local.NoteEntity
import com.example.data.local.NotificationLogEntity
import com.example.data.local.SmartHomeDeviceEntity
import com.example.engine.AppLauncherManager
import com.example.engine.CurrencyConversionResult
import com.example.engine.DeviceController
import com.example.engine.DeviceTelemetry
import com.example.engine.InstalledAppInfo
import com.example.engine.JarvisAiEngine
import com.example.engine.JarvisReminderWorker
import com.example.engine.JarvisVoiceEngine
import com.example.engine.LiveWebIntelligence
import com.example.engine.ParsedJarvisAction
import com.example.engine.VoiceCoreState
import com.example.engine.VoiceUiOption
import com.example.engine.WeatherReport
import com.example.engine.WikiResearchResult
import com.example.service.JarvisAssistantService
import com.example.service.JarvisNotificationListenerService
import android.provider.Settings
import com.example.core.isFirebaseReady
import com.example.engine.AutonomousCommandParser
import com.example.engine.LocalNativeCommand
import com.example.engine.SpeechProsody
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

import com.example.data.local.CustomCommandEntity
import com.example.data.local.DiagnosticEventEntity
import com.example.data.local.FileHistoryEntity
import com.example.data.local.TaskLogEntity
import com.example.engine.AiUsageMetrics
import com.example.engine.BackupManager
import com.example.engine.DevFileEntry
import com.example.engine.DeveloperWorkspaceEngine
import com.example.engine.DiagnosticsEngine
import com.example.engine.DuplicateFileGroup
import com.example.engine.FileManagerEngine
import com.example.engine.FileSortMode
import com.example.engine.ManagedFileItem
import com.example.engine.MultiAgentOrchestrator
import com.example.engine.NetworkDiagnosticResult
import com.example.engine.PdfPreviewData
import com.example.engine.UltronAgentRole
import com.example.service.ScreenSnapshot
import com.example.service.UltronAccessibilityService
import com.example.service.WakeEvent
import android.net.Uri
import kotlinx.coroutines.Job
import java.util.UUID

private const val TAG = "JarvisViewModel"

sealed interface PendingSensitiveAction {
    data class SendSms(val recipient: String, val body: String) : PendingSensitiveAction
    data class DialCall(val target: String) : PendingSensitiveAction
    data class DraftEmail(val recipient: String, val subject: String, val body: String) : PendingSensitiveAction
}

enum class FloatingHudPanel {
    NONE,
    QUICK_CONTROLS,
    TELEMETRY_MATRIX,
    TASKS_AND_BRIEFING,
    SUBSYSTEM_MODULES
}

data class VisionUiState(
    val isAnalyzing: Boolean = false,
    val analysisText: String = "",
    val errorMessage: String? = null
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class JarvisViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val db = JarvisDatabase.getInstance(appContext)
    val prefs = JarvisPreferences(appContext)
    val deviceController = DeviceController(appContext)
    val appLauncher = AppLauncherManager(appContext)
    val voiceEngine = JarvisVoiceEngine(appContext)
    val aiEngine = JarvisAiEngine()
    val webIntel = LiveWebIntelligence()
    val fileEngine = FileManagerEngine(appContext)
    val devEngine = DeveloperWorkspaceEngine(appContext)

    val settings: StateFlow<JarvisSettings> = prefs.settingsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        JarvisSettings()
    )

    val telemetry: StateFlow<DeviceTelemetry> = deviceController.telemetry
    val isWakeServiceRunning: StateFlow<Boolean> = JarvisAssistantService.isRunning
    val isWakeMicMonitoring: StateFlow<Boolean> = JarvisAssistantService.isMicActivelyMonitoring
    val isWakePrivacyMuted: StateFlow<Boolean> = JarvisAssistantService.isPrivacyMuted
    val wakeStandbyStatus: StateFlow<String> = JarvisAssistantService.standbyStatusText
    val liveWakeRms: StateFlow<Float> = JarvisAssistantService.liveWakeRms
    val availableVoices: StateFlow<List<VoiceUiOption>> = voiceEngine.availableVoices
    val partialTranscript: StateFlow<String> = voiceEngine.partialTranscript
    val recognitionStatus: StateFlow<String> = voiceEngine.recognitionStatus
    val voiceError: StateFlow<String?> = voiceEngine.voiceError
    val rmsLevel: StateFlow<Float> = voiceEngine.rmsLevel
    val isListening: StateFlow<Boolean> = voiceEngine.isListening
    val isSpeaking: StateFlow<Boolean> = voiceEngine.isSpeaking
    val ttsReady: StateFlow<Boolean> = voiceEngine.ttsReadyFlow
    val aiUsageMetrics: StateFlow<AiUsageMetrics> = MultiAgentOrchestrator.usageMetrics
    val accessibilityConnected: StateFlow<Boolean> = UltronAccessibilityService.isConnected
    val screenSnapshot: StateFlow<ScreenSnapshot> = UltronAccessibilityService.screenSnapshot

    val conversations: StateFlow<List<ConversationEntity>> = db.conversationDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeConversationId = MutableStateFlow<Long?>(null)
    val activeConversationId: StateFlow<Long?> = _activeConversationId.asStateFlow()

    val messages: StateFlow<List<MessageEntity>> = _activeConversationId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else db.messageDao().observeForConversation(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val memories: StateFlow<List<MemoryEntity>> = db.memoryDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notes: StateFlow<List<NoteEntity>> = db.noteDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val automations: StateFlow<List<AutomationEntity>> = db.automationDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notificationsLog: StateFlow<List<NotificationLogEntity>> = db.notificationLogDao().observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val smartHomeDevices: StateFlow<List<SmartHomeDeviceEntity>> = db.smartHomeDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val frequentApps: StateFlow<List<AppUsageEntity>> = db.appUsageDao().observeFrequent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val taskLogs: StateFlow<List<TaskLogEntity>> = db.taskLogDao().observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val fileHistory: StateFlow<List<FileHistoryEntity>> = db.fileHistoryDao().observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val diagnosticEvents: StateFlow<List<DiagnosticEventEntity>> = db.diagnosticEventDao().observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customCommands: StateFlow<List<CustomCommandEntity>> = db.customCommandDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _isThinking = MutableStateFlow(false)
    val isThinking: StateFlow<Boolean> = _isThinking.asStateFlow()

    private val _activeAgent = MutableStateFlow(UltronAgentRole.MAIN)
    val activeAgent: StateFlow<UltronAgentRole> = _activeAgent.asStateFlow()

    private val _streamingReply = MutableStateFlow("")
    val streamingReply: StateFlow<String> = _streamingReply.asStateFlow()

    private val _aiError = MutableStateFlow<String?>(null)
    val aiError: StateFlow<String?> = _aiError.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _geminiHealthStatus = MutableStateFlow("Ready • Firebase AI Logic")
    val geminiHealthStatus: StateFlow<String> = _geminiHealthStatus.asStateFlow()

    private val _pendingAction = MutableStateFlow<PendingSensitiveAction?>(null)
    val pendingAction: StateFlow<PendingSensitiveAction?> = _pendingAction.asStateFlow()

    private val _visionState = MutableStateFlow(VisionUiState())
    val visionState: StateFlow<VisionUiState> = _visionState.asStateFlow()

    private val _weatherReport = MutableStateFlow<WeatherReport?>(null)
    val weatherReport: StateFlow<WeatherReport?> = _weatherReport.asStateFlow()

    private val _currencyResult = MutableStateFlow<CurrencyConversionResult?>(null)
    val currencyResult: StateFlow<CurrencyConversionResult?> = _currencyResult.asStateFlow()

    private val _wikiResult = MutableStateFlow<WikiResearchResult?>(null)
    val wikiResult: StateFlow<WikiResearchResult?> = _wikiResult.asStateFlow()

    private val _webSummaryText = MutableStateFlow("")
    val webSummaryText: StateFlow<String> = _webSummaryText.asStateFlow()

    private val _toolsBusy = MutableStateFlow(false)
    val toolsBusy: StateFlow<Boolean> = _toolsBusy.asStateFlow()

    private val _activeFloatingPanel = MutableStateFlow(FloatingHudPanel.NONE)
    val activeFloatingPanel: StateFlow<FloatingHudPanel> = _activeFloatingPanel.asStateFlow()

    // File Manager State
    private val _vaultFiles = MutableStateFlow<List<ManagedFileItem>>(emptyList())
    val vaultFiles: StateFlow<List<ManagedFileItem>> = _vaultFiles.asStateFlow()

    private val _safFiles = MutableStateFlow<List<ManagedFileItem>>(emptyList())
    val safFiles: StateFlow<List<ManagedFileItem>> = _safFiles.asStateFlow()

    private val _safFolderUri = MutableStateFlow<String?>(null)
    val safFolderUri: StateFlow<String?> = _safFolderUri.asStateFlow()

    private val _duplicateFiles = MutableStateFlow<List<DuplicateFileGroup>>(emptyList())
    val duplicateFiles: StateFlow<List<DuplicateFileGroup>> = _duplicateFiles.asStateFlow()

    private val _fileAiSummary = MutableStateFlow("")
    val fileAiSummary: StateFlow<String> = _fileAiSummary.asStateFlow()

    private val _fileBusy = MutableStateFlow(false)
    val fileBusy: StateFlow<Boolean> = _fileBusy.asStateFlow()

    // Developer Studio State
    private val _devFiles = MutableStateFlow<List<DevFileEntry>>(emptyList())
    val devFiles: StateFlow<List<DevFileEntry>> = _devFiles.asStateFlow()

    private val _devAiOutput = MutableStateFlow("")
    val devAiOutput: StateFlow<String> = _devAiOutput.asStateFlow()

    private val _devBusy = MutableStateFlow(false)
    val devBusy: StateFlow<Boolean> = _devBusy.asStateFlow()

    // Diagnostics State
    private val _lastCrashReport = MutableStateFlow<String?>(null)
    val lastCrashReport: StateFlow<String?> = _lastCrashReport.asStateFlow()

    private val _networkDiagnostic = MutableStateFlow<NetworkDiagnosticResult?>(null)
    val networkDiagnostic: StateFlow<NetworkDiagnosticResult?> = _networkDiagnostic.asStateFlow()

    // Proactive suggestion banner shown inside HUD
    private val _proactiveHint = MutableStateFlow<String?>(null)
    val proactiveHint: StateFlow<String?> = _proactiveHint.asStateFlow()

    fun toggleFloatingPanel(panel: FloatingHudPanel) {
        _activeFloatingPanel.value = if (_activeFloatingPanel.value == panel) FloatingHudPanel.NONE else panel
    }

    fun closeFloatingPanel() {
        _activeFloatingPanel.value = FloatingHudPanel.NONE
    }

    val coreState: StateFlow<VoiceCoreState> = combine(
        isListening,
        _isThinking,
        isSpeaking,
        _aiError
    ) { listening, thinking, speaking, error ->
        when {
            listening -> VoiceCoreState.LISTENING
            thinking -> VoiceCoreState.THINKING
            speaking -> VoiceCoreState.SPEAKING
            error != null -> VoiceCoreState.ERROR
            else -> VoiceCoreState.IDLE
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), VoiceCoreState.IDLE)

    private var powerReceiverRegistered = false
    private val powerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val t = deviceController.refresh()
            if (intent?.action == Intent.ACTION_POWER_CONNECTED) {
                viewModelScope.launch {
                    val rules = db.automationDao().getEnabledByTrigger("CHARGING_START")
                    if (rules.isNotEmpty()) {
                        val msg = "Power connected, sir. Battery is currently at ${t.batteryPercent} percent."
                        showBanner(msg)
                        speakIfAllowed(msg)
                    }
                }
            }
        }
    }

    private var activeExecutionJob: Job? = null
    private var lastSubmittedCommand: String = ""
    private var lastSubmittedAtMs: Long = 0L

    init {
        DiagnosticsEngine.installCrashHandler(appContext)
        _lastCrashReport.value = DiagnosticsEngine.readLastCrashReport(appContext)
        JarvisReminderWorker.ensureChannel(appContext)
        deviceController.startSensors()
        loadInstalledApps()
        refreshVaultFiles()
        refreshDevFiles()
        initDatabaseAndSession()
        observeNotificationAlerts()
        observeWakeEventsAndBargeIn()
        registerPowerReceiver()
        startTelemetryTicker()
    }

    private fun initDatabaseAndSession() {
        viewModelScope.launch {
            val existing = db.conversationDao().observeAll()
            // Ensure initial automation rule templates exist (only once)
            if (db.automationDao().count() == 0) {
                db.automationDao().insert(
                    AutomationEntity(
                        name = "Charging Status Alert",
                        triggerType = "CHARGING_START",
                        actionType = "ANNOUNCE",
                        parameter = "Announce battery level when charger connects",
                        isEnabled = true
                    )
                )
                db.automationDao().insert(
                    AutomationEntity(
                        name = "Morning Intelligence Briefing",
                        triggerType = "DAILY_BRIEFING",
                        actionType = "BRIEFING",
                        scheduledTime = "08:00",
                        isEnabled = false
                    )
                )
                db.automationDao().insert(
                    AutomationEntity(
                        name = "Bluetooth Headset Announce",
                        triggerType = "BLUETOOTH_CONNECT",
                        actionType = "ANNOUNCE",
                        parameter = "Announce connected audio device",
                        isEnabled = false
                    )
                )
            }
            val existingList = existing.firstOrNull().orEmpty()
            if (existingList.isNotEmpty()) {
                _activeConversationId.value = existingList.first().id
            } else {
                val id = db.conversationDao().insert(ConversationEntity(title = "Primary Session"))
                _activeConversationId.value = id
            }
            evaluateProactiveHint()
        }
    }

    private suspend fun evaluateProactiveHint() {
        val s = prefs.current()
        if (!s.proactiveEnabled) {
            _proactiveHint.value = null
            return
        }
        val crash = _lastCrashReport.value
        if (!crash.isNullOrBlank()) {
            _proactiveHint.value = "Previous session crash logged. Open Diagnostics Center to inspect or clear."
            return
        }
        val pendingCount = withContext(Dispatchers.IO) { db.noteDao().getAllSnapshot().count { !it.isCompleted } }
        if (pendingCount > 0) {
            _proactiveHint.value = "$pendingCount unfinished task(s) waiting. Say \"Daily briefing\" or open Tasks."
        }
    }

    fun dismissProactiveHint() {
        _proactiveHint.value = null
    }

    private fun observeNotificationAlerts() {
        viewModelScope.launch {
            JarvisNotificationListenerService.spokenAlerts.collect { spoken ->
                speakIfAllowed(spoken)
            }
        }
    }

    private fun observeWakeEventsAndBargeIn() {
        viewModelScope.launch {
            prefs.settingsFlow.collect { s ->
                voiceEngine.configureBargeIn(
                    enabled = s.bargeInEnabled,
                    sensitivity = s.wakeSensitivity,
                    onUserInterrupted = {
                        showBanner("Interrupted — listening...")
                        startVoiceInput()
                    }
                )
            }
        }
        viewModelScope.launch {
            JarvisAssistantService.wakeEvents.collect { ev ->
                when (ev) {
                    is WakeEvent.Detected -> {
                        voiceEngine.playWakeChime()
                        prefs.update { it.copy(lastMicAccessTime = System.currentTimeMillis()) }
                        if (ev.trailingCommand.isNotBlank()) {
                            showBanner("Wake: \"${ev.alias}\" → ${ev.trailingCommand}")
                            sendUserMessage(ev.trailingCommand, forceSpeak = true)
                        } else {
                            showBanner("ULTRON listening (${ev.alias})...")
                            startVoiceInput()
                        }
                    }
                }
            }
        }
        viewModelScope.launch {
            // Keep wake service synchronized with voice recognition lifecycle
            voiceEngine.isListening.collect { listening ->
                if (!listening && !_isThinking.value && !voiceEngine.isSpeaking.value) {
                    delay(450L)
                    if (!voiceEngine.isListening.value && !_isThinking.value && !voiceEngine.isSpeaking.value) {
                        JarvisAssistantService.resumeAfterCommand(appContext)
                    }
                }
            }
        }
        autoArmStandbyIfEligible()
    }

    fun autoArmStandbyIfEligible() {
        viewModelScope.launch {
            val s = prefs.current()
            val hasMic = deviceController.refresh().hasMicPermission
            if (s.wakeWordEnabled && hasMic && !s.wakePrivacyMuted &&
                s.wakeListeningMode != "MANUAL_PRIVACY" && !JarvisAssistantService.isRunning.value
            ) {
                JarvisAssistantService.start(appContext)
            }
        }
    }

    fun toggleWakePrivacyMute() {
        viewModelScope.launch {
            val s = prefs.current()
            val nextMuted = !s.wakePrivacyMuted
            prefs.update { it.copy(wakePrivacyMuted = nextMuted) }
            if (nextMuted) {
                voiceEngine.stopListening()
                showBanner("Privacy Mute enabled — wake microphone paused.")
            } else {
                autoArmStandbyIfEligible()
                showBanner("Privacy Mute released — wake standby active.")
            }
        }
    }

    fun cancelOngoingTask(spokenFeedback: Boolean = true) {
        activeExecutionJob?.cancel()
        activeExecutionJob = null
        _isThinking.value = false
        _streamingReply.value = ""
        voiceEngine.stopSpeaking()
        voiceEngine.stopListening()
        showBanner("Ongoing task cancelled.")
        if (spokenFeedback) {
            speakIfAllowed("Task cancelled, ${settings.value.preferredAddressTitle}.")
        }
        JarvisAssistantService.resumeAfterCommand(appContext)
    }

    private fun registerPowerReceiver() {
        runCatching {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_POWER_CONNECTED)
                addAction(Intent.ACTION_POWER_DISCONNECTED)
                addAction(Intent.ACTION_BATTERY_LOW)
            }
            appContext.registerReceiver(powerReceiver, filter)
            powerReceiverRegistered = true
        }
    }

    private fun startTelemetryTicker() {
        viewModelScope.launch {
            while (true) {
                deviceController.refresh()
                delay(6000L)
            }
        }
    }

    fun loadInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            _installedApps.value = appLauncher.getInstalledApps()
        }
    }

    fun refreshTelemetry() {
        deviceController.refresh()
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun clearAiError() {
        _aiError.value = null
    }

    fun showBanner(msg: String) {
        _statusBanner.value = msg
    }

    // ---- Conversation & AI Core ----

    fun startNewConversation() {
        viewModelScope.launch {
            val id = db.conversationDao().insert(ConversationEntity(title = "Session ${conversations.value.size + 1}"))
            _activeConversationId.value = id
            _streamingReply.value = ""
            _aiError.value = null
            showBanner("New conversation initialized.")
        }
    }

    fun selectConversation(id: Long) {
        _activeConversationId.value = id
        _streamingReply.value = ""
        _aiError.value = null
    }

    fun clearCurrentConversation() {
        viewModelScope.launch {
            val id = _activeConversationId.value ?: return@launch
            db.messageDao().deleteForConversation(id)
            _streamingReply.value = ""
            showBanner("Conversation transcript cleared.")
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            db.messageDao().deleteAll()
            db.conversationDao().deleteAll()
            val id = db.conversationDao().insert(ConversationEntity(title = "Primary Session"))
            _activeConversationId.value = id
            showBanner("All conversation history erased.")
        }
    }

    private var speechMuted = false

    fun sendUserMessage(rawInput: String, forceSpeak: Boolean = false) {
        val text = rawInput.trim()
        if (text.isBlank()) return

        // Always allow immediate voice cancellation even while an ongoing task is active
        val parsedPreCheck = AutonomousCommandParser.parse(text)
        if (parsedPreCheck is LocalNativeCommand.CancelActiveTask) {
            cancelOngoingTask(spokenFeedback = forceSpeak)
            return
        }
        if (parsedPreCheck is LocalNativeCommand.StopVoiceOutput) {
            stopSpeaking()
            return
        }

        if (_isThinking.value) return
        val now = System.currentTimeMillis()
        if (text.equals(lastSubmittedCommand, ignoreCase = true) && now - lastSubmittedAtMs < 1200L) {
            return
        }
        lastSubmittedCommand = text
        lastSubmittedAtMs = now

        _aiError.value = null
        _streamingReply.value = ""

        activeExecutionJob = viewModelScope.launch {
            val convId = _activeConversationId.value ?: run {
                val created = db.conversationDao().insert(ConversationEntity(title = text.take(28)))
                _activeConversationId.value = created
                created
            }

            val historyBefore = withContext(Dispatchers.IO) { db.messageDao().getForConversation(convId) }
            if (historyBefore.isEmpty()) {
                db.conversationDao().updateTitleAndTime(convId, text.take(32))
            } else {
                db.conversationDao().touch(convId)
            }
            db.messageDao().insert(MessageEntity(conversationId = convId, role = "user", content = text))

            val currentSettings = prefs.current()
            // Custom Voice Command macro matching
            val customMatch = withContext(Dispatchers.IO) {
                db.customCommandDao().getEnabledSnapshot().firstOrNull {
                    it.triggerPhrase.equals(text, ignoreCase = true) ||
                        text.lowercase().contains(it.triggerPhrase.lowercase())
                }
            }
            if (customMatch != null) {
                val reply = runMultiStepPlan(customMatch.actionSteps)
                db.messageDao().insert(
                    MessageEntity(
                        conversationId = convId,
                        role = "model",
                        content = reply,
                        actionBadge = "MACRO • ${customMatch.agentRole}"
                    )
                )
                if (forceSpeak || currentSettings.autoSpeakReplies) {
                    speakIfAllowed(reply)
                }
                return@launch
            }

            // Multi-step compound native commands ("turn on flashlight and then open youtube")
            val compoundSteps = MultiAgentOrchestrator.decomposeCompoundCommands(text)
            if (compoundSteps.size > 1 && compoundSteps.all { AutonomousCommandParser.parse(it.payload) != null }) {
                val reply = executeAutonomousStepsList(compoundSteps, currentSettings.preferredAddressTitle)
                db.messageDao().insert(
                    MessageEntity(
                        conversationId = convId,
                        role = "model",
                        content = reply,
                        actionBadge = "MULTI-STEP (${compoundSteps.size})"
                    )
                )
                if (forceSpeak || currentSettings.autoSpeakReplies) {
                    speakIfAllowed(reply)
                }
                return@launch
            }

            // Fast-path autonomous native command execution without waiting on cloud LLM roundtrip
            val fastHandled = tryHandleLocalNativeCommand(text, currentSettings.preferredAddressTitle)
            if (fastHandled != null) {
                val (reply, badge) = fastHandled
                db.taskLogDao().insert(
                    TaskLogEntity(
                        planId = UUID.randomUUID().toString().take(8),
                        stepOrder = 1,
                        agentName = UltronAgentRole.AUTOMATION.displayName,
                        title = text.take(80),
                        actionType = badge,
                        status = "SUCCESS",
                        resultMessage = reply
                    )
                )
                db.messageDao().insert(
                    MessageEntity(
                        conversationId = convId,
                        role = "model",
                        content = reply,
                        actionBadge = badge
                    )
                )
                if (forceSpeak || currentSettings.autoSpeakReplies) {
                    voiceEngine.speak(
                        text = reply,
                        languageTag = currentSettings.voiceLanguage,
                        preferredVoiceName = currentSettings.selectedVoiceName,
                        speed = currentSettings.speechSpeed,
                        pitch = currentSettings.speechPitch,
                        volume = currentSettings.voiceVolume
                    )
                }
                return@launch
            }

            if (!isFirebaseReady(appContext)) {
                val offlineMsg = "Firebase AI Logic is not initialized in this APK (google-services.json missing). Local voice & device controls remain active."
                _aiError.value = offlineMsg
                _geminiHealthStatus.value = "Config Missing"
                db.messageDao().insert(MessageEntity(conversationId = convId, role = "system", content = offlineMsg))
                return@launch
            }

            val selectedAgent = MultiAgentOrchestrator.classifyAgentRole(text, isVoiceMode = forceSpeak)
            _activeAgent.value = selectedAgent
            _isThinking.value = true
            speechMuted = false
            var spoken = 0
            var firstMs = 0L
            val started = System.currentTimeMillis()
            try {
                val (liveContext, allMemories, telemetrySummary) = coroutineScope {
                    val liveDeferred = async(Dispatchers.IO) {
                        withTimeoutOrNull(2_500L) { maybeFetchLiveContext(text) }
                    }
                    val memDeferred = async(Dispatchers.IO) { db.memoryDao().getAllSnapshot() }
                    val telDeferred = async(Dispatchers.IO) { deviceController.buildTelemetrySummaryForAi() }
                    Triple(liveDeferred.await(), memDeferred.await(), telDeferred.await())
                }

                val response = aiEngine.chatStream(
                    preferredModel = currentSettings.preferredModel,
                    addressTitle = currentSettings.preferredAddressTitle,
                    aiLanguage = currentSettings.aiLanguage,
                    memories = allMemories,
                    telemetrySummary = telemetrySummary,
                    historyMessages = historyBefore,
                    userMessage = text,
                    liveContext = liveContext,
                    agentRole = selectedAgent,
                    onPartialText = { partial ->
                        _streamingReply.value = partial
                        if (firstMs == 0L) firstMs = System.currentTimeMillis() - started
                        val safe = partial.substringBefore("[[")
                        val end = SpeechProsody.findSentenceBoundary(safe, spoken)
                        if (end > spoken && !speechMuted && (forceSpeak || currentSettings.autoSpeakReplies)) {
                            voiceEngine.speak(
                                text = safe.substring(spoken, end),
                                languageTag = currentSettings.voiceLanguage,
                                preferredVoiceName = currentSettings.selectedVoiceName,
                                speed = currentSettings.speechSpeed,
                                pitch = currentSettings.speechPitch,
                                volume = currentSettings.voiceVolume,
                                queue = spoken > 0
                            )
                            spoken = end
                        }
                    }
                )

                val executedBadges = mutableListOf<String>()
                val planId = UUID.randomUUID().toString().take(8)
                response.actions.forEachIndexed { idx, action ->
                    val badge = executeParsedAction(action)
                    if (badge != null) {
                        executedBadges.add(badge)
                        db.taskLogDao().insert(
                            TaskLogEntity(
                                planId = planId,
                                stepOrder = idx + 1,
                                agentName = selectedAgent.displayName,
                                title = action.payload.take(72),
                                actionType = action.type,
                                status = "SUCCESS",
                                resultMessage = badge
                            )
                        )
                    }
                }

                val savedMsg = response.cleanText.ifBlank { "Task completed." }
                val agentTag = "${selectedAgent.code}${if (executedBadges.isNotEmpty()) " • ${executedBadges.joinToString(" • ")}" else ""}"
                db.messageDao().insert(
                    MessageEntity(
                        conversationId = convId,
                        role = "model",
                        content = savedMsg,
                        actionBadge = agentTag
                    )
                )
                val ttftSec = "%.2f".format(firstMs.coerceAtLeast(1L) / 1000.0)
                _geminiHealthStatus.value = "Online • ${response.modelUsed} • ${selectedAgent.code} • TTFT ${ttftSec}s"
                _streamingReply.value = ""
                _isThinking.value = false

                if (!speechMuted && (forceSpeak || currentSettings.autoSpeakReplies)) {
                    val onSpeechComplete = {
                        if (currentSettings.continuousListening && deviceController.telemetry.value.hasMicPermission) {
                            viewModelScope.launch {
                                delay(350L)
                                startVoiceInput()
                            }
                        }
                    }
                    val tailText = if (spoken < savedMsg.length) savedMsg.substring(spoken) else ""
                    if (SpeechProsody.normalizeForSpeech(tailText).isNotBlank()) {
                        voiceEngine.speak(
                            queue = spoken > 0,
                            text = tailText,
                            languageTag = currentSettings.voiceLanguage,
                            preferredVoiceName = currentSettings.selectedVoiceName,
                            speed = currentSettings.speechSpeed,
                            pitch = currentSettings.speechPitch,
                            volume = currentSettings.voiceVolume,
                            onFinished = onSpeechComplete
                        )
                    } else {
                        voiceEngine.setOnSpeechDoneListener(onSpeechComplete)
                    }
                    voiceEngine.lastSpokenText = SpeechProsody.normalizeForSpeech(savedMsg)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI response timed out", e)
                _aiError.value = "Connection to Gemini timed out. Please try again."
                _geminiHealthStatus.value = "Timeout"
                recordDiagnostic("NETWORK", "ERROR", "Gemini Stream Timeout", e.localizedMessage ?: "Timeout")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini chat error", e)
                val msg = e.localizedMessage ?: "AI request failed."
                _aiError.value = msg
                _geminiHealthStatus.value = "Error • Check App Check / network"
                recordDiagnostic("AI_LATENCY", "ERROR", "Gemini Failure", msg)
                db.messageDao().insert(
                    MessageEntity(
                        conversationId = convId,
                        role = "system",
                        content = "AI Core Error: $msg"
                    )
                )
            } finally {
                _isThinking.value = false
                _streamingReply.value = ""
            }
        }
    }

    private suspend fun tryHandleLocalNativeCommand(
        rawText: String,
        addressTitle: String
    ): Pair<String, String>? {
        val parsed = AutonomousCommandParser.parse(rawText) ?: return null
        return when (parsed) {
            is LocalNativeCommand.SetFlashlight -> {
                val ok = deviceController.setFlashlight(parsed.turnOn)
                if (ok) {
                    val state = if (parsed.turnOn) "on" else "off"
                    "Flashlight switched $state, $addressTitle." to "FLASHLIGHT ${state.uppercase()}"
                } else {
                    "Flashlight hardware is unavailable on this device, $addressTitle." to "TORCH UNAVAILABLE"
                }
            }
            is LocalNativeCommand.AdjustVolume -> {
                val status = deviceController.adjustMediaVolume(parsed.mode)
                "Adjusted audio output, $addressTitle. $status." to status.uppercase()
            }
            is LocalNativeCommand.SetTimer -> {
                val ok = appLauncher.setSystemTimer(parsed.seconds, parsed.label)
                if (ok) {
                    "Timer set for ${parsed.seconds} seconds, $addressTitle." to "TIMER ${parsed.seconds}S"
                } else null
            }
            is LocalNativeCommand.OpenSettingsPanel -> {
                appLauncher.openSystemSettings(parsed.action)
                "Opening ${parsed.label}, $addressTitle." to parsed.label.uppercase()
            }
            is LocalNativeCommand.CancelActiveTask -> {
                cancelOngoingTask(spokenFeedback = false)
                "Cancelled active task, $addressTitle." to "TASK CANCELLED"
            }
            is LocalNativeCommand.StopVoiceOutput -> {
                stopSpeaking()
                "Voice output stopped, $addressTitle." to "VOICE MUTED"
            }
            is LocalNativeCommand.MediaControl -> {
                val ok = deviceController.dispatchMediaCommand(parsed.key)
                if (ok) "Media command ${parsed.key.lowercase().replace('_', ' ')} executed, $addressTitle." to "MEDIA ${parsed.key}"
                else "No active media session responded, $addressTitle." to "MEDIA FAILED"
            }
            is LocalNativeCommand.SearchYouTube -> {
                val ok = appLauncher.searchYouTube(parsed.query)
                if (ok) "Searching YouTube for ${parsed.query}, $addressTitle." to "YT: ${parsed.query.take(18)}"
                else "Unable to open YouTube search, $addressTitle." to "YT FAILED"
            }
            is LocalNativeCommand.SearchWeb -> {
                val ok = appLauncher.searchWeb(parsed.query)
                if (ok) "Searching web for ${parsed.query}, $addressTitle." to "WEB SEARCH"
                else "Unable to open browser search, $addressTitle." to "SEARCH FAILED"
            }
            is LocalNativeCommand.ReadDeviceStatus -> {
                val t = deviceController.refresh()
                val statusMsg = "Battery is ${if (t.batteryPercent >= 0) "${t.batteryPercent}%" else "unknown"} (${if (t.isCharging) "charging" else "on battery"}), " +
                    "storage %.1f GB free of %.1f GB, RAM %.1f GB free, network %s."
                        .format(t.storageAvailableGb, t.storageTotalGb, t.ramAvailableGb, t.networkType)
                "$statusMsg" to "SYSTEM STATUS"
            }
            is LocalNativeCommand.CheckNotifications -> {
                val t = deviceController.refresh()
                if (!t.hasNotificationListener) {
                    appLauncher.openSystemSettings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                    "Notification access permission is not enabled yet, $addressTitle. Opening Notification Access settings now." to "PERMISSION REQUIRED"
                } else {
                    val recent = notificationsLog.value.take(3)
                    if (recent.isEmpty()) {
                        "No recent captured notifications in the log, $addressTitle." to "NO ALERTS"
                    } else {
                        val digest = recent.joinToString("; ") { "${it.appLabel} from ${it.sender}: ${it.message.take(60)}" }
                        "Latest notifications, $addressTitle: $digest" to "NOTIFICATIONS (${recent.size})"
                    }
                }
            }
            is LocalNativeCommand.AnalyzeScreen -> {
                if (!UltronAccessibilityService.isConnected.value) {
                    appLauncher.openAccessibilitySettings()
                    "Screen understanding requires Ultron UI Automation in Accessibility Settings, $addressTitle. Opening settings now." to "ACCESSIBILITY NEEDED"
                } else {
                    analyzeActiveScreenWithAi()
                    "Analyzing visible screen elements now, $addressTitle." to "SCREEN ANALYSIS"
                }
            }
            is LocalNativeCommand.FindDuplicates -> {
                val all = _vaultFiles.value + _safFiles.value
                if (all.isEmpty()) {
                    "No files indexed in Vault or SAF folders yet, $addressTitle. Open File Core and pick a folder to scan Downloads or Photos." to "NO SAF FOLDER"
                } else {
                    val groups = fileEngine.findDuplicates(all)
                    _duplicateFiles.value = groups
                    if (groups.isEmpty()) "Scanned ${all.size} files and found zero duplicates, $addressTitle." to "0 DUPLICATES"
                    else "Found ${groups.size} duplicate file group(s) across ${all.size} scanned files, $addressTitle." to "DUPLICATES (${groups.size})"
                }
            }
            is LocalNativeCommand.OpenApp -> {
                val matched = withContext(Dispatchers.IO) { appLauncher.findBestMatch(parsed.target) }
                val isKnownSystemOrWeb = parsed.target.lowercase().let {
                    "settings" in it || "wifi" in it || "wi-fi" in it || "bluetooth" in it ||
                        "camera" in it || "alarm" in it || "youtube" in it || "whatsapp" in it ||
                        "facebook" in it || "instagram" in it
                }
                if (matched != null || isKnownSystemOrWeb) {
                    val (ok, label) = appLauncher.launchByNaturalName(parsed.target)
                    if (ok) {
                        if (matched != null) recordAppUsage(matched.packageName, label)
                        "Launching $label, $addressTitle." to "OPENED ${label.uppercase()}"
                    } else null
                } else null
            }
        }
    }

    private suspend fun maybeFetchLiveContext(text: String): String? {
        val lower = text.lowercase()
        val asksWeather = "weather" in lower || "temperature" in lower || "abohawa" in lower || "mausam" in lower || "বৃষ্টি" in lower
        if (asksWeather) {
            val coords = deviceController.getLastCoordinates()
            val report = if (coords != null) {
                webIntel.fetchWeatherByCoords(coords.first, coords.second, "Current Location").getOrNull()
            } else {
                val cityCandidate = Regex("(?:in|at|for|of)\\s+([A-Za-z ]{2,25})").find(text)?.groupValues?.get(1)?.trim()
                if (!cityCandidate.isNullOrBlank()) {
                    webIntel.fetchWeatherByCity(cityCandidate).getOrNull()
                } else null
            }
            if (report != null) {
                _weatherReport.value = report
                return "Live weather (${report.source}) for ${report.locationName}: ${report.temperatureC}°C (feels like ${report.feelsLikeC}°C), ${report.condition}, humidity ${report.humidityPercent}%, wind ${report.windKph} km/h."
            }
        }
        return null
    }

    private suspend fun executeParsedAction(action: ParsedJarvisAction): String? {
        return when (action.type) {
            "OPEN_APP" -> {
                val (ok, label) = appLauncher.launchByNaturalName(action.payload)
                if (ok) {
                    val pkg = appLauncher.findBestMatch(action.payload)?.packageName
                    if (pkg != null) recordAppUsage(pkg, label)
                    "Opened $label"
                } else {
                    "App not found: ${action.payload}"
                }
            }
            "FLASHLIGHT" -> {
                val turnOn = action.payload.uppercase() == "ON"
                val ok = deviceController.setFlashlight(turnOn)
                if (ok) "Flashlight ${if (turnOn) "ON" else "OFF"}" else "Flashlight unavailable"
            }
            "VOLUME" -> deviceController.adjustMediaVolume(action.payload)
            "BRIGHTNESS" -> {
                val value = action.payload.filter { it.isDigit() }.toIntOrNull()?.coerceIn(10, 255) ?: 128
                if (deviceController.setScreenBrightness(value)) {
                    "Brightness $value/255"
                } else {
                    appLauncher.openSystemSettings(Settings.ACTION_MANAGE_WRITE_SETTINGS)
                    "Grant Write Settings"
                }
            }
            "TIMER" -> {
                val parts = action.payload.split("::", limit = 2)
                val sec = parts.firstOrNull()?.trim()?.toIntOrNull()?.coerceAtLeast(1) ?: 60
                val label = parts.getOrNull(1)?.trim().orEmpty().ifBlank { "Ultron Timer" }
                if (appLauncher.setSystemTimer(sec, label)) "Timer ${sec}s" else "Timer unavailable"
            }
            "WIFI_SETTINGS" -> {
                appLauncher.openSystemSettings(Settings.ACTION_WIFI_SETTINGS)
                "Wi-Fi Settings"
            }
            "BT_SETTINGS" -> {
                appLauncher.openSystemSettings(Settings.ACTION_BLUETOOTH_SETTINGS)
                "Bluetooth Settings"
            }
            "REMINDER" -> {
                val parts = action.payload.split("::", limit = 2)
                val title = parts.firstOrNull()?.trim().orEmpty().ifBlank { action.payload }
                val mins = parts.getOrNull(1)?.trim()?.toLongOrNull()?.coerceAtLeast(1L) ?: 60L
                db.noteDao().insert(
                    NoteEntity(
                        kind = "REMINDER",
                        title = title,
                        dueAtMillis = System.currentTimeMillis() + mins * 60_000L
                    )
                )
                JarvisReminderWorker.scheduleReminder(appContext, "Ultron Reminder", title, mins)
                "Reminder in ${mins}m"
            }
            "NOTE" -> {
                db.noteDao().insert(NoteEntity(kind = "NOTE", title = action.payload))
                "Note saved"
            }
            "MEMORY" -> {
                val parts = action.payload.split("::")
                if (parts.size >= 3) {
                    db.memoryDao().insert(
                        MemoryEntity(category = parts[0].trim(), keyLabel = parts[1].trim(), value = parts[2].trim())
                    )
                    "Memory stored"
                } else null
            }
            "WEATHER" -> {
                val city = action.payload
                webIntel.fetchWeatherByCity(city).onSuccess { _weatherReport.value = it }
                "Weather: $city"
            }
            "SEARCH_WEB" -> {
                appLauncher.searchWeb(action.payload)
                "Web search"
            }
            "SEARCH_YT" -> {
                appLauncher.searchYouTube(action.payload)
                "YouTube search"
            }
            "DIAL" -> {
                _pendingAction.value = PendingSensitiveAction.DialCall(action.payload)
                "Dial confirmation"
            }
            "SMS" -> {
                val parts = action.payload.split("::", limit = 2)
                if (parts.size == 2) {
                    _pendingAction.value = PendingSensitiveAction.SendSms(parts[0].trim(), parts[1].trim())
                    "SMS confirmation"
                } else null
            }
            "ALARM" -> {
                val parts = action.payload.split("::", limit = 2)
                val timeParts = parts.firstOrNull()?.split(":")
                val h = timeParts?.getOrNull(0)?.toIntOrNull() ?: 7
                val m = timeParts?.getOrNull(1)?.toIntOrNull() ?: 0
                val label = parts.getOrNull(1) ?: "Ultron Alarm"
                appLauncher.setSystemAlarm(h, m, label)
                "Alarm %02d:%02d".format(h, m)
            }
            "CALENDAR_EVENT" -> {
                val parts = action.payload.split("::", limit = 2)
                val title = parts.firstOrNull()?.trim().orEmpty().ifBlank { "ULTRON Scheduled Event" }
                val mins = parts.getOrNull(1)?.trim()?.toLongOrNull()?.coerceAtLeast(1L) ?: 60L
                val ok = appLauncher.openCalendarEventDraft(title, System.currentTimeMillis() + mins * 60_000L)
                if (ok) "Calendar draft" else "Calendar unavailable"
            }
            "CLIPBOARD_COPY" -> {
                if (deviceController.copyToClipboard("ULTRON", action.payload)) "Copied to clipboard" else "Clipboard failed"
            }
            "SHARE" -> {
                if (appLauncher.shareText(action.payload)) "Share sheet" else "Share failed"
            }
            "EMAIL_DRAFT" -> {
                val parts = action.payload.split("::", limit = 3)
                val to = parts.getOrNull(0)?.trim().orEmpty()
                val subject = parts.getOrNull(1)?.trim().orEmpty()
                val body = parts.getOrNull(2)?.trim().orEmpty()
                _pendingAction.value = PendingSensitiveAction.DraftEmail(to, subject, body)
                "Email confirmation"
            }
            "MEDIA_KEY" -> {
                if (deviceController.dispatchMediaCommand(action.payload)) "Media ${action.payload}" else "Media key failed"
            }
            "ACCESSIBILITY_SETTINGS" -> {
                appLauncher.openAccessibilitySettings()
                "Accessibility Settings"
            }
            "FILE_SEARCH" -> {
                val matches = FileManagerEngine.sortAndFilterFiles(
                    _vaultFiles.value + _safFiles.value,
                    action.payload,
                    FileSortMode.DATE_DESC
                )
                "Files matched: ${matches.size}"
            }
            "DUPLICATES_SCAN" -> {
                scanForDuplicates()
                "Scanning duplicates"
            }
            "READ_SCREEN" -> {
                if (UltronAccessibilityService.isConnected.value) {
                    analyzeActiveScreenWithAi()
                    "Reading screen"
                } else {
                    "Accessibility not enabled"
                }
            }
            "UI_CLICK" -> {
                if (!UltronAccessibilityService.isConnected.value) "Failed: Accessibility disabled"
                else if (UltronAccessibilityService.performClickText(action.payload)) "Tapped ${action.payload}"
                else "Failed: button '${action.payload}' not found"
            }
            "UI_SCROLL" -> {
                val down = !action.payload.equals("UP", ignoreCase = true)
                if (!UltronAccessibilityService.isConnected.value) "Failed: Accessibility disabled"
                else if (UltronAccessibilityService.performScroll(forward = down)) "Scrolled ${if (down) "down" else "up"}"
                else "Failed: no scrollable pane"
            }
            "UI_TYPE" -> {
                if (!UltronAccessibilityService.isConnected.value) "Failed: Accessibility disabled"
                else if (UltronAccessibilityService.performTypeText(action.payload)) "Typed text"
                else "Failed: no focused input"
            }
            "UI_BACK" -> {
                if (!UltronAccessibilityService.isConnected.value) "Failed: Accessibility disabled"
                else if (UltronAccessibilityService.performBack()) "Navigated back"
                else "Failed: back action"
            }
            "BRIEFING" -> {
                runDailyBriefing()
                "Briefing active"
            }
            else -> null
        }
    }

    fun confirmPendingAction() {
        val pending = _pendingAction.value ?: return
        _pendingAction.value = null
        when (pending) {
            is PendingSensitiveAction.DialCall -> appLauncher.openDialer(pending.target)
            is PendingSensitiveAction.SendSms -> appLauncher.openSmsDraft(pending.recipient, pending.body)
            is PendingSensitiveAction.DraftEmail -> appLauncher.openEmailDraft(pending.recipient, pending.subject, pending.body)
        }
    }

    fun dismissPendingAction() {
        _pendingAction.value = null
    }

    // ---- Voice Engine ----

    fun startVoiceInput() {
        speechMuted = true
        voiceEngine.stopSpeaking()
        JarvisAssistantService.pauseForInteractiveCommand(appContext)
        viewModelScope.launch {
            val s = prefs.current()
            prefs.update { it.copy(lastMicAccessTime = System.currentTimeMillis()) }
            voiceEngine.startListening(
                languageTag = s.aiLanguage,
                continuousMode = s.continuousListening,
                onResult = { spoken ->
                    sendUserMessage(spoken, forceSpeak = true)
                }
            )
        }
    }

    fun stopVoiceInput() = voiceEngine.stopListening()
    fun stopSpeaking() {
        speechMuted = true
        voiceEngine.stopSpeaking()
    }

    fun repeatLastSpoken() {
        viewModelScope.launch {
            val s = prefs.current()
            voiceEngine.repeatLast(s.voiceLanguage, s.selectedVoiceName, s.speechSpeed, s.speechPitch, s.voiceVolume)
        }
    }

    private fun speakIfAllowed(text: String) {
        viewModelScope.launch {
            val s = prefs.current()
            if (s.autoSpeakReplies) {
                voiceEngine.speak(text, s.voiceLanguage, s.selectedVoiceName, s.speechSpeed, s.speechPitch, s.voiceVolume)
            }
        }
    }

    fun testVoiceSample() {
        viewModelScope.launch {
            val s = prefs.current()
            voiceEngine.speak(
                text = "Good day, ${s.preferredAddressTitle}. All Ultron voice systems are nominal and standing by.",
                languageTag = s.voiceLanguage,
                preferredVoiceName = s.selectedVoiceName,
                speed = s.speechSpeed,
                pitch = s.speechPitch,
                volume = s.voiceVolume
            )
        }
    }

    // ---- Vision / CameraX ----

    fun analyzeBitmap(bitmap: Bitmap, prompt: String) {
        viewModelScope.launch {
            _visionState.value = VisionUiState(isAnalyzing = true, analysisText = "", errorMessage = null)
            try {
                val s = prefs.current()
                val scaled = scaleBitmapIfNeeded(bitmap, 1024)
                val finalText = aiEngine.analyzeImageStream(
                    preferredModel = s.preferredModel,
                    bitmap = scaled,
                    prompt = prompt,
                    aiLanguage = s.aiLanguage,
                    onPartialText = { partial ->
                        _visionState.value = VisionUiState(isAnalyzing = true, analysisText = partial)
                    }
                )
                _visionState.value = VisionUiState(isAnalyzing = false, analysisText = finalText)
                if (s.autoSpeakReplies && finalText.isNotBlank()) {
                    voiceEngine.speak(
                        finalText.take(450),
                        s.voiceLanguage,
                        s.selectedVoiceName,
                        s.speechSpeed,
                        s.speechPitch,
                        s.voiceVolume
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Vision analysis failed", e)
                _visionState.value = VisionUiState(
                    isAnalyzing = false,
                    errorMessage = e.localizedMessage ?: "Visual analysis failed."
                )
            }
        }
    }

    fun clearVisionResult() {
        _visionState.value = VisionUiState()
    }

    private fun scaleBitmapIfNeeded(src: Bitmap, maxDim: Int): Bitmap {
        val w = src.width
        val h = src.height
        if (w <= maxDim && h <= maxDim) return src
        val ratio = maxDim.toFloat() / maxOf(w, h)
        return Bitmap.createScaledBitmap(src, (w * ratio).toInt().coerceAtLeast(1), (h * ratio).toInt().coerceAtLeast(1), true)
    }

    // ---- App Launcher ----

    fun launchApp(app: InstalledAppInfo) {
        val ok = appLauncher.launchPackage(app.packageName)
        if (ok) {
            viewModelScope.launch { recordAppUsage(app.packageName, app.label) }
        } else {
            showBanner("Unable to launch ${app.label}.")
        }
    }

    private suspend fun recordAppUsage(packageName: String, label: String) {
        val existing = db.appUsageDao().getByPackage(packageName)
        db.appUsageDao().upsert(
            AppUsageEntity(
                packageName = packageName,
                appLabel = label,
                launchCount = (existing?.launchCount ?: 0) + 1,
                lastLaunchedAt = System.currentTimeMillis()
            )
        )
    }

    // ---- Memory / Notes / Reminders ----

    fun addMemory(category: String, keyLabel: String, value: String) {
        if (keyLabel.isBlank() || value.isBlank()) return
        viewModelScope.launch {
            db.memoryDao().insert(MemoryEntity(category = category, keyLabel = keyLabel.trim(), value = value.trim()))
            showBanner("Memory archived.")
        }
    }

    fun updateMemory(memory: MemoryEntity) {
        viewModelScope.launch { db.memoryDao().update(memory.copy(updatedAt = System.currentTimeMillis())) }
    }

    fun deleteMemory(memory: MemoryEntity) {
        viewModelScope.launch { db.memoryDao().delete(memory) }
    }

    fun clearAllMemories() {
        viewModelScope.launch {
            db.memoryDao().deleteAll()
            showBanner("All long-term memories deleted.")
        }
    }

    fun addNote(kind: String, title: String, details: String = "", delayMinutes: Long? = null) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val due = delayMinutes?.let { System.currentTimeMillis() + it * 60_000L }
            db.noteDao().insert(NoteEntity(kind = kind, title = title.trim(), details = details.trim(), dueAtMillis = due))
            if (kind == "REMINDER" && delayMinutes != null && delayMinutes > 0L) {
                JarvisReminderWorker.scheduleReminder(appContext, "Ultron Reminder", title.trim(), delayMinutes)
                showBanner("Reminder scheduled in $delayMinutes min.")
            } else {
                showBanner("$kind saved.")
            }
        }
    }

    fun toggleNoteDone(note: NoteEntity) {
        viewModelScope.launch { db.noteDao().update(note.copy(isCompleted = !note.isCompleted)) }
    }

    fun deleteNote(note: NoteEntity) {
        viewModelScope.launch { db.noteDao().delete(note) }
    }

    // ---- Automations ----

    fun addAutomation(name: String, triggerType: String, actionType: String, parameter: String, scheduledTime: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            db.automationDao().insert(
                AutomationEntity(
                    name = name.trim(),
                    triggerType = triggerType,
                    actionType = actionType,
                    parameter = parameter.trim(),
                    scheduledTime = scheduledTime.ifBlank { "08:00" },
                    isEnabled = true
                )
            )
            if (triggerType == "DAILY_BRIEFING") {
                JarvisReminderWorker.scheduleDailyBriefing(appContext)
            }
            showBanner("Automation created.")
        }
    }

    fun toggleAutomation(rule: AutomationEntity) {
        viewModelScope.launch {
            val next = !rule.isEnabled
            db.automationDao().update(rule.copy(isEnabled = next))
            if (rule.triggerType == "DAILY_BRIEFING") {
                if (next) JarvisReminderWorker.scheduleDailyBriefing(appContext)
                else JarvisReminderWorker.cancelDailyBriefing(appContext)
            }
        }
    }

    fun deleteAutomation(rule: AutomationEntity) {
        viewModelScope.launch { db.automationDao().delete(rule) }
    }

    fun runAutomationNow(rule: AutomationEntity) {
        viewModelScope.launch {
            db.automationDao().update(rule.copy(lastRunAt = System.currentTimeMillis()))
            when (rule.actionType) {
                "BRIEFING" -> runDailyBriefing()
                "FLASHLIGHT" -> {
                    deviceController.toggleFlashlight()
                    showBanner("Toggled flashlight via '${rule.name}'.")
                }
                "OPEN_APP" -> appLauncher.launchByNaturalName(rule.parameter)
                else -> {
                    val t = deviceController.refresh()
                    val text = rule.parameter.ifBlank { "Battery at ${t.batteryPercent} percent, network ${t.networkType}." }
                    showBanner(text)
                    speakIfAllowed(text)
                }
            }
        }
    }

    // ---- Notifications ----

    fun summarizeNotification(entry: NotificationLogEntity, translateTo: String = "en") {
        viewModelScope.launch {
            val s = prefs.current()
            runCatching {
                val prompt = "Summarize this notification in 1 crisp sentence and translate to $translateTo (never reveal digits if OTP):\nApp: ${entry.appLabel}\nFrom: ${entry.sender}\nMessage: ${entry.message}"
                val result = aiEngine.generateQuickUtility(
                    s.preferredModel,
                    "You are ULTRON Notification Analyst. Return one clear line only.",
                    prompt
                )
                db.notificationLogDao().updateSummary(entry.id, result)
            }.onFailure {
                showBanner(it.localizedMessage ?: "Failed to summarize notification.")
            }
        }
    }

    fun clearNotificationsLog() {
        viewModelScope.launch { db.notificationLogDao().clearAll() }
    }

    fun toggleMutedPackage(pkg: String) {
        viewModelScope.launch { prefs.toggleMutedPackage(pkg) }
    }

    // ---- Smart Home ----

    fun addSmartDevice(name: String, room: String, category: String, entityId: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            db.smartHomeDao().insert(
                SmartHomeDeviceEntity(
                    name = name.trim(),
                    room = room.trim().ifBlank { "Main" },
                    category = category,
                    entityId = entityId.trim()
                )
            )
            showBanner("Device registered.")
        }
    }

    fun toggleSmartDevice(device: SmartHomeDeviceEntity) {
        viewModelScope.launch {
            val target = !device.isOn
            val s = prefs.current()
            if (s.homeAssistantUrl.isNotBlank() && s.homeAssistantToken.isNotBlank() && device.entityId.isNotBlank()) {
                val res = webIntel.callHomeAssistantService(s.homeAssistantUrl, s.homeAssistantToken, device.entityId, target)
                res.onSuccess {
                    db.smartHomeDao().update(device.copy(isOn = target, updatedAt = System.currentTimeMillis()))
                    showBanner(it)
                }.onFailure {
                    showBanner(it.localizedMessage ?: "Home Assistant command failed.")
                }
            } else {
                // Local state registry toggle when HA hub isn't configured
                db.smartHomeDao().update(device.copy(isOn = target, updatedAt = System.currentTimeMillis()))
                showBanner("${device.name} marked ${if (target) "ON" else "OFF"} (local registry).")
            }
        }
    }

    fun updateSmartDeviceBrightness(device: SmartHomeDeviceEntity, value: Int) {
        viewModelScope.launch { db.smartHomeDao().update(device.copy(brightness = value.coerceIn(0, 100))) }
    }

    fun deleteSmartDevice(device: SmartHomeDeviceEntity) {
        viewModelScope.launch { db.smartHomeDao().delete(device) }
    }

    // ---- Web Intelligence & Assistant Tools ----

    fun checkWeather(city: String) {
        viewModelScope.launch {
            _toolsBusy.value = true
            val result = if (city.isBlank()) {
                val coords = deviceController.getLastCoordinates()
                if (coords != null) {
                    webIntel.fetchWeatherByCoords(coords.first, coords.second, "Current Location")
                } else {
                    Result.failure(IllegalArgumentException("Enter a city name or grant location permission."))
                }
            } else {
                webIntel.fetchWeatherByCity(city)
            }
            result.onSuccess { _weatherReport.value = it }
                .onFailure { showBanner(it.localizedMessage ?: "Weather lookup failed.") }
            _toolsBusy.value = false
        }
    }

    fun convertCurrency(amountStr: String, from: String, to: String) {
        val amount = amountStr.toDoubleOrNull() ?: run {
            showBanner("Enter a valid numeric amount.")
            return
        }
        viewModelScope.launch {
            _toolsBusy.value = true
            webIntel.convertCurrency(amount, from, to)
                .onSuccess { _currencyResult.value = it }
                .onFailure { showBanner(it.localizedMessage ?: "Currency conversion failed.") }
            _toolsBusy.value = false
        }
    }

    fun researchWikipedia(query: String) {
        if (query.isBlank()) return
        viewModelScope.launch {
            _toolsBusy.value = true
            webIntel.searchWikipedia(query)
                .onSuccess { _wikiResult.value = it }
                .onFailure { showBanner(it.localizedMessage ?: "No Wikipedia summary found.") }
            _toolsBusy.value = false
        }
    }

    fun summarizeWebsite(url: String) {
        if (url.isBlank()) return
        viewModelScope.launch {
            _toolsBusy.value = true
            _webSummaryText.value = ""
            webIntel.fetchWebsitePlainText(url)
                .onSuccess { rawText ->
                    runCatching {
                        val s = prefs.current()
                        val summary = aiEngine.generateQuickUtility(
                            s.preferredModel,
                            "Summarize the following webpage text concisely in 3 bullet points.",
                            rawText
                        )
                        _webSummaryText.value = summary
                    }.onFailure {
                        _webSummaryText.value = "Summary error: ${it.localizedMessage}"
                    }
                }
                .onFailure { showBanner(it.localizedMessage ?: "Failed to fetch website.") }
            _toolsBusy.value = false
        }
    }

    fun translateWithGemini(text: String, targetLang: String, onResult: (String) -> Unit) {
        if (text.isBlank()) return
        viewModelScope.launch {
            _toolsBusy.value = true
            runCatching {
                val s = prefs.current()
                val res = aiEngine.generateQuickUtility(
                    s.preferredModel,
                    "Translate accurately and naturally to $targetLang. Return only the translation.",
                    text
                )
                onResult(res)
            }.onFailure {
                onResult("Error: ${it.localizedMessage}")
            }
            _toolsBusy.value = false
        }
    }

    fun runDailyBriefing() {
        viewModelScope.launch {
            val t = deviceController.refresh()
            val pending = db.noteDao().getPendingReminders().size
            val weatherPart = _weatherReport.value?.let {
                "Weather in ${it.locationName} is ${it.temperatureC}°C and ${it.condition}."
            } ?: "Location weather not loaded yet; enter your city in Assistant Tools."
            val briefing = "Good day, sir. Battery is at ${t.batteryPercent} percent (${if (t.isCharging) "charging" else "on battery"}). " +
                "Network status: ${t.networkType}. Storage free: %.1f GB. ".format(t.storageAvailableGb) +
                "You have $pending active reminders. $weatherPart"
            showBanner(briefing)
            speakIfAllowed(briefing)
        }
    }

    // ---- Settings & Services ----

    fun updateSettings(transform: (JarvisSettings) -> JarvisSettings) {
        viewModelScope.launch { prefs.update(transform) }
    }

    fun setWakeServiceEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefs.update { it.copy(wakeWordEnabled = enabled) }
            if (enabled && deviceController.telemetry.value.hasMicPermission) {
                JarvisAssistantService.start(appContext)
                showBanner("Standby foreground service started.")
            } else {
                JarvisAssistantService.stop(appContext)
                if (enabled) showBanner("Grant Microphone permission first.")
            }
        }
    }

    fun testGeminiConnection() {
        if (!isFirebaseReady(appContext)) {
            _geminiHealthStatus.value = "Config Missing"
            showBanner("google-services.json not found in this build.")
            return
        }
        viewModelScope.launch {
            _geminiHealthStatus.value = "Testing..."
            val s = prefs.current()
            val res = aiEngine.testConnection(s.preferredModel)
            res.onSuccess {
                _geminiHealthStatus.value = "Online • $it"
                showBanner("Gemini connection verified.")
            }.onFailure {
                _geminiHealthStatus.value = "Failed • ${it.localizedMessage}"
                showBanner("Connection failed: ${it.localizedMessage}")
            }
        }
    }

    // ---- Multi-Step Autonomous Planner & Custom Commands ----

    suspend fun runMultiStepPlan(stepsText: String): String {
        val steps = MultiAgentOrchestrator.decomposeCompoundCommands(stepsText)
            .ifEmpty {
                stepsText.split("\n", ";")
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .mapIndexed { idx, s ->
                        com.example.engine.AutonomousPlanStep(
                            order = idx + 1,
                            agent = MultiAgentOrchestrator.classifyAgentRole(s),
                            title = s,
                            actionType = "SUB_COMMAND",
                            payload = s
                        )
                    }
            }
        return executeAutonomousStepsList(steps, prefs.current().preferredAddressTitle)
    }

    private suspend fun executeAutonomousStepsList(
        steps: List<com.example.engine.AutonomousPlanStep>,
        addressTitle: String
    ): String {
        val planId = UUID.randomUUID().toString().take(8)
        val results = mutableListOf<String>()
        for (step in steps) {
            val rowId = db.taskLogDao().insert(
                TaskLogEntity(
                    planId = planId,
                    stepOrder = step.order,
                    agentName = step.agent.displayName,
                    title = step.title,
                    actionType = step.actionType,
                    status = "RUNNING"
                )
            )
            var handled = tryHandleLocalNativeCommand(step.payload, addressTitle)
            if (handled == null) {
                // Retry once after brief yield for transient lookup stability
                delay(180L)
                handled = tryHandleLocalNativeCommand(step.payload, addressTitle)
            }
            val finalStatus = if (handled != null) "SUCCESS" else "FAILED"
            val resultMsg = handled?.first ?: "Requires AI cloud or manual input: ${step.payload}"
            db.taskLogDao().update(
                TaskLogEntity(
                    id = rowId,
                    planId = planId,
                    stepOrder = step.order,
                    agentName = step.agent.displayName,
                    title = step.title,
                    actionType = step.actionType,
                    status = finalStatus,
                    resultMessage = resultMsg
                )
            )
            results.add("${step.order}. [$finalStatus] $resultMsg")
        }
        return results.joinToString("\n")
    }

    fun executePlanFromUi(planText: String) {
        if (planText.isBlank()) return
        viewModelScope.launch {
            val summary = runMultiStepPlan(planText)
            showBanner("Multi-step plan finished.")
            speakIfAllowed("Plan completed: ${summary.lines().firstOrNull().orEmpty()}")
        }
    }

    fun retryTaskStep(task: TaskLogEntity) {
        viewModelScope.launch {
            val handled = tryHandleLocalNativeCommand(task.title, prefs.current().preferredAddressTitle)
            db.taskLogDao().update(
                task.copy(
                    status = if (handled != null) "SUCCESS" else "FAILED",
                    resultMessage = handled?.first ?: "Retry failed: unsupported offline command.",
                    timestamp = System.currentTimeMillis()
                )
            )
            showBanner(if (handled != null) "Task step succeeded." else "Step could not execute locally.")
        }
    }

    fun clearTaskLogs() {
        viewModelScope.launch { db.taskLogDao().clearAll() }
    }

    fun addCustomCommand(triggerPhrase: String, agentRole: String, actionSteps: String) {
        if (triggerPhrase.isBlank() || actionSteps.isBlank()) return
        viewModelScope.launch {
            db.customCommandDao().insert(
                CustomCommandEntity(
                    triggerPhrase = triggerPhrase.trim(),
                    agentRole = agentRole,
                    actionSteps = actionSteps.trim()
                )
            )
            showBanner("Custom voice macro saved.")
        }
    }

    fun toggleCustomCommand(cmd: CustomCommandEntity) {
        viewModelScope.launch { db.customCommandDao().update(cmd.copy(isEnabled = !cmd.isEnabled)) }
    }

    fun deleteCustomCommand(cmd: CustomCommandEntity) {
        viewModelScope.launch { db.customCommandDao().delete(cmd) }
    }

    // ---- File Manager Subsystem ----

    fun refreshVaultFiles() {
        viewModelScope.launch(Dispatchers.IO) {
            _vaultFiles.value = fileEngine.listVaultFiles()
        }
    }

    fun importFilesToVault(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _fileBusy.value = true
            var count = 0
            uris.forEach { uri ->
                fileEngine.importUriToVault(uri).onSuccess { item ->
                    count++
                    db.fileHistoryDao().insert(
                        FileHistoryEntity(
                            uriOrPath = item.uriString,
                            displayName = item.name,
                            mimeType = item.mimeType,
                            sizeBytes = item.sizeBytes,
                            action = "IMPORTED"
                        )
                    )
                }
            }
            _vaultFiles.value = withContext(Dispatchers.IO) { fileEngine.listVaultFiles() }
            _fileBusy.value = false
            showBanner("Imported $count file(s) to ULTRON Vault.")
        }
    }

    fun loadSafTree(treeUri: Uri) {
        viewModelScope.launch {
            _fileBusy.value = true
            runCatching {
                appContext.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            _safFolderUri.value = treeUri.toString()
            _safFiles.value = fileEngine.listSafTreeFiles(treeUri)
            _fileBusy.value = false
            showBanner("Loaded ${_safFiles.value.size} SAF file(s).")
        }
    }

    fun scanForDuplicates() {
        viewModelScope.launch {
            _fileBusy.value = true
            val all = _vaultFiles.value + _safFiles.value
            val groups = fileEngine.findDuplicates(all)
            _duplicateFiles.value = groups
            _fileBusy.value = false
            showBanner(if (groups.isEmpty()) "No duplicate files found." else "Found ${groups.size} duplicate group(s).")
        }
    }

    fun renameVaultFile(item: ManagedFileItem, newName: String) {
        viewModelScope.launch {
            fileEngine.renameVaultFile(item, newName).onSuccess { renamed ->
                db.fileHistoryDao().insert(
                    FileHistoryEntity(
                        uriOrPath = renamed.uriString,
                        displayName = renamed.name,
                        mimeType = renamed.mimeType,
                        sizeBytes = renamed.sizeBytes,
                        action = "RENAMED"
                    )
                )
                refreshVaultFiles()
                showBanner("Renamed to ${renamed.name}")
            }.onFailure {
                showBanner(it.localizedMessage ?: "Rename failed.")
            }
        }
    }

    fun copyFileToVault(item: ManagedFileItem, newName: String = "") {
        viewModelScope.launch {
            fileEngine.duplicateVaultFile(item, newName).onSuccess { copy ->
                db.fileHistoryDao().insert(
                    FileHistoryEntity(
                        uriOrPath = copy.uriString,
                        displayName = copy.name,
                        mimeType = copy.mimeType,
                        sizeBytes = copy.sizeBytes,
                        action = "COPIED"
                    )
                )
                refreshVaultFiles()
                showBanner("Copied as ${copy.name}")
            }.onFailure {
                showBanner(it.localizedMessage ?: "Copy failed.")
            }
        }
    }

    fun deleteManagedFile(item: ManagedFileItem) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { fileEngine.deleteFile(item) }
            if (ok) {
                refreshVaultFiles()
                _safFolderUri.value?.let { uriStr ->
                    _safFiles.value = fileEngine.listSafTreeFiles(Uri.parse(uriStr))
                }
                showBanner("Deleted ${item.name}.")
            } else {
                showBanner("Unable to delete ${item.name}.")
            }
        }
    }

    fun shareManagedFile(item: ManagedFileItem) {
        if (!fileEngine.shareFile(item)) {
            showBanner("Unable to share ${item.name}.")
        }
    }

    fun summarizeFileWithAi(item: ManagedFileItem) {
        if (!isFirebaseReady(appContext)) {
            _fileAiSummary.value = "Firebase AI Logic is not configured in this build."
            return
        }
        viewModelScope.launch {
            _fileBusy.value = true
            _fileAiSummary.value = ""
            try {
                val s = prefs.current()
                val summary = when (item.category) {
                    "IMAGE" -> {
                        val bmp = withContext(Dispatchers.IO) { fileEngine.decodeImagePreview(item) }
                        if (bmp != null) {
                            aiEngine.analyzeImageStream(s.preferredModel, scaleBitmapIfNeeded(bmp, 1024), "Summarize this image and extract key text.", s.aiLanguage) {
                                _fileAiSummary.value = it
                            }
                        } else "Could not decode image."
                    }
                    "PDF" -> {
                        val pageBmp = withContext(Dispatchers.IO) { fileEngine.renderPdfPage(item, 0).getOrNull()?.pageBitmap }
                        if (pageBmp != null) {
                            aiEngine.analyzeImageStream(s.preferredModel, scaleBitmapIfNeeded(pageBmp, 1024), "Read and summarize page 1 of this PDF document clearly.", s.aiLanguage) {
                                _fileAiSummary.value = it
                            }
                        } else "Could not render PDF page."
                    }
                    else -> {
                        val content = withContext(Dispatchers.IO) { fileEngine.readTextPreview(item, 8000) }
                        aiEngine.generateQuickUtility(
                            s.preferredModel,
                            "You are ULTRON File Intelligence Agent. Summarize this file clearly and extract key takeaways.",
                            "FILE: ${item.name}\n\n$content",
                            agentRole = UltronAgentRole.FILE
                        )
                    }
                }
                _fileAiSummary.value = summary
                db.fileHistoryDao().insert(
                    FileHistoryEntity(
                        uriOrPath = item.uriString,
                        displayName = item.name,
                        mimeType = item.mimeType,
                        sizeBytes = item.sizeBytes,
                        action = "ANALYZED",
                        summary = summary.take(180)
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _fileAiSummary.value = "Analysis error: ${e.localizedMessage}"
            } finally {
                _fileBusy.value = false
            }
        }
    }

    // ---- Accessibility Screen Analysis ----

    fun analyzeActiveScreenWithAi() {
        val snap = UltronAccessibilityService.refreshSnapshot() ?: UltronAccessibilityService.screenSnapshot.value
        if (snap.visibleTextSummary.isBlank()) {
            showBanner("Enable Ultron UI Automation in Accessibility Settings or switch back from another app.")
            return
        }
        viewModelScope.launch {
            _visionState.value = VisionUiState(isAnalyzing = true, analysisText = "")
            runCatching {
                val s = prefs.current()
                val res = aiEngine.generateQuickUtility(
                    s.preferredModel,
                    "You are ULTRON Screen Analyst. Explain what app screen is visible, key buttons, and useful next actions.",
                    "PACKAGE: ${snap.activePackage}\nVISIBLE ELEMENTS:\n${snap.elements.joinToString("\n") { "${it.className}${if (it.clickable) " [BTN]" else ""}: ${it.text}" }}",
                    agentRole = UltronAgentRole.VISION
                )
                _visionState.value = VisionUiState(isAnalyzing = false, analysisText = res)
            }.onFailure {
                _visionState.value = VisionUiState(isAnalyzing = false, errorMessage = it.localizedMessage ?: "Screen analysis failed.")
            }
        }
    }

    // ---- Developer Studio Subsystem ----

    fun refreshDevFiles() {
        viewModelScope.launch(Dispatchers.IO) {
            _devFiles.value = devEngine.listFiles()
        }
    }

    fun saveDevFile(name: String, content: String) {
        viewModelScope.launch(Dispatchers.IO) {
            devEngine.saveFile(name, content).onSuccess {
                _devFiles.value = devEngine.listFiles()
                showBanner("Saved $name (snapshot archived).")
            }.onFailure {
                showBanner(it.localizedMessage ?: "Save failed.")
            }
        }
    }

    fun deleteDevFile(name: String) {
        viewModelScope.launch(Dispatchers.IO) {
            devEngine.deleteFile(name)
            _devFiles.value = devEngine.listFiles()
            showBanner("Deleted $name.")
        }
    }

    fun restoreDevSnapshot(fileName: String, snapshotName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            devEngine.restoreSnapshot(fileName, snapshotName).onSuccess {
                _devFiles.value = devEngine.listFiles()
                showBanner("Restored $fileName from snapshot.")
            }.onFailure {
                showBanner(it.localizedMessage ?: "Restore failed.")
            }
        }
    }

    fun runDevAiAssist(mode: String, fileName: String, codeOrStacktrace: String, extraPrompt: String) {
        if (!isFirebaseReady(appContext)) {
            _devAiOutput.value = "Firebase AI Logic is not configured in this build."
            return
        }
        viewModelScope.launch {
            _devBusy.value = true
            _devAiOutput.value = ""
            runCatching {
                val s = prefs.current()
                val structure = withContext(Dispatchers.IO) { devEngine.analyzeProjectStructure() }
                val prompt = when (mode) {
                    "EXPLAIN" -> "Explain the architecture, edge cases, and flow of `$fileName`:\n\n$codeOrStacktrace"
                    "DEBUG" -> "Analyze this code or build/runtime error, find the root cause, and provide an exact fix:\n\n$extraPrompt\n\n$codeOrStacktrace"
                    "GENERATE" -> "Generate clean, complete production code for `$fileName` according to:\n$extraPrompt\n\nCurrent file:\n$codeOrStacktrace"
                    else -> "Analyze this workspace structure and suggest improvements:\n$structure\n\n$extraPrompt"
                }
                val res = aiEngine.generateQuickUtility(
                    s.preferredModel,
                    "You are ULTRON Senior Software Architect (${UltronAgentRole.CODING.displayName}). Be concise and exact.",
                    prompt,
                    agentRole = UltronAgentRole.CODING
                )
                _devAiOutput.value = res
            }.onFailure {
                _devAiOutput.value = "Developer AI error: ${it.localizedMessage}"
            }
            _devBusy.value = false
        }
    }

    // ---- Diagnostics & JSON Backup ----

    fun runNetworkDiagnostics() {
        viewModelScope.launch {
            val res = DiagnosticsEngine.testNetworkReachability()
            _networkDiagnostic.value = res
            recordDiagnostic("NETWORK", if (res.reachable) "INFO" else "WARN", "Network Reachability", res.message)
            showBanner("Network Check: ${res.message}")
        }
    }

    fun clearCrashReport() {
        DiagnosticsEngine.clearLastCrashReport(appContext)
        _lastCrashReport.value = null
        showBanner("Crash report cleared.")
    }

    fun clearDiagnosticLogs() {
        viewModelScope.launch {
            db.diagnosticEventDao().clearAll()
            showBanner("Diagnostics log cleared.")
        }
    }

    private fun recordDiagnostic(category: String, severity: String, title: String, details: String) {
        viewModelScope.launch(Dispatchers.IO) {
            db.diagnosticEventDao().insert(
                DiagnosticEventEntity(category = category, severity = severity, title = title, details = details)
            )
        }
    }

    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val json = BackupManager.exportToJson(db, prefs)
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                        ?: error("Unable to open destination file.")
                }
                showBanner("ULTRON backup JSON exported.")
            }.onFailure {
                showBanner("Backup export failed: ${it.localizedMessage}")
            }
        }
    }

    fun importBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val json = withContext(Dispatchers.IO) {
                    appContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("Unable to read backup file.")
                }
                val summary = BackupManager.importFromJson(json, db, prefs).getOrThrow()
                showBanner("Restored ${summary.memoriesCount} memories, ${summary.notesCount} tasks, ${summary.automationsCount} rules.")
            }.onFailure {
                showBanner("Restore failed: ${it.localizedMessage}")
            }
        }
    }

    fun exportDiagnosticsToUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val events = withContext(Dispatchers.IO) { db.diagnosticEventDao().getRecentSnapshot() }
                val json = DiagnosticsEngine.buildDiagnosticJson(
                    appContext,
                    deviceController.refresh(),
                    MultiAgentOrchestrator.usageMetrics.value,
                    events
                )
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                        ?: error("Unable to write diagnostics JSON.")
                }
                showBanner("Diagnostic report exported.")
            }.onFailure {
                showBanner("Export failed: ${it.localizedMessage}")
            }
        }
    }

    override fun onCleared() {
        deviceController.stopSensors()
        voiceEngine.release()
        if (powerReceiverRegistered) {
            runCatching { appContext.unregisterReceiver(powerReceiver) }
        }
        super.onCleared()
    }
}
