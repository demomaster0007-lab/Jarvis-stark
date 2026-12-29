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
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

import com.example.data.local.BrowserBookmarkEntity
import com.example.data.local.BrowserHistoryEntity
import com.example.data.local.CustomCommandEntity
import com.example.data.local.DiagnosticEventEntity
import com.example.data.local.FileHistoryEntity
import com.example.data.local.MediaTrackEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistItemEntity
import com.example.data.local.SearchHistoryEntity
import com.example.data.local.TaskLogEntity
import com.example.engine.AiMusicGeneratorEngine
import com.example.engine.AiUsageMetrics
import com.example.engine.AudioPlaybackUiState
import com.example.engine.BackupManager
import com.example.engine.BrowserTabState
import com.example.engine.BrowserUrlHelper
import com.example.engine.BrowserWebCommand
import com.example.engine.DevFileEntry
import com.example.engine.DeveloperWorkspaceEngine
import com.example.engine.DiagnosticsEngine
import com.example.engine.DuplicateFileGroup
import com.example.engine.FileManagerEngine
import com.example.engine.FileSortMode
import com.example.engine.FreeformWindowHelper
import com.example.engine.GeneratedMusicResult
import com.example.engine.ManagedFileItem
import com.example.engine.MediaCatalogEngine
import com.example.engine.MultiAgentOrchestrator
import com.example.engine.MusicGenerationRequest
import com.example.engine.NetworkDiagnosticResult
import com.example.engine.PdfPreviewData
import com.example.engine.SearchIntentType
import com.example.engine.UltronAgentRole
import com.example.engine.UltronFloatingWindowState
import com.example.engine.UltronFloatingWindowType
import com.example.engine.UltronMediaPlayerManager
import com.example.engine.UniversalSearchBundle
import com.example.engine.UniversalSearchEngine
import com.example.engine.VideoPlaybackUiState
import com.example.engine.VideoSearchResult
import com.example.service.ScreenSnapshot
import com.example.service.UltronAccessibilityService
import com.example.service.WakeEvent
import android.app.DownloadManager
import android.net.Uri
import android.os.Environment
import android.webkit.URLUtil
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Job
import java.util.UUID

private const val TAG = "JarvisViewModel"

sealed interface PendingSensitiveAction {
    data class SendSms(val recipient: String, val body: String) : PendingSensitiveAction
    data class DialCall(val target: String) : PendingSensitiveAction
    data class DraftEmail(val recipient: String, val subject: String, val body: String) : PendingSensitiveAction
    data class DeleteFile(val item: ManagedFileItem) : PendingSensitiveAction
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

data class VoiceExecutionContext(
    val lastCommandRaw: String = "",
    val lastOpenedAppName: String = "",
    val lastOpenedAppPackage: String = "",
    val lastSearchQuery: String = "",
    val lastNavigatedRoute: String = "core"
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
    val musicGenerator = AiMusicGeneratorEngine(appContext)
    val mediaCatalog = MediaCatalogEngine(appContext)
    val mediaManager: UltronMediaPlayerManager = UltronMediaPlayerManager(appContext) { trackId, posMs ->
        persistTrackProgress(trackId, posMs)
    }
    val universalSearch = UniversalSearchEngine(mediaCatalog, webIntel)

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

    // Voice-driven screen navigation + contextual memory
    private val _voiceNavigationEvents = MutableSharedFlow<String>(extraBufferCapacity = 6)
    val voiceNavigationEvents: SharedFlow<String> = _voiceNavigationEvents.asSharedFlow()

    private val _selectedManagedFile = MutableStateFlow<ManagedFileItem?>(null)
    val selectedManagedFile: StateFlow<ManagedFileItem?> = _selectedManagedFile.asStateFlow()

    private val _executionContext = MutableStateFlow(VoiceExecutionContext())
    val executionContext: StateFlow<VoiceExecutionContext> = _executionContext.asStateFlow()

    // ---- AI Music, Media Library, Video Theater, Universal Search & Multi-Window Browser ----

    val audioPlaybackState: StateFlow<AudioPlaybackUiState> = mediaManager.audioState
    val videoPlaybackState: StateFlow<VideoPlaybackUiState> = mediaManager.videoState

    val mediaLibraryTracks: StateFlow<List<MediaTrackEntity>> = db.mediaTrackDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyPlayedTracks: StateFlow<List<MediaTrackEntity>> = db.mediaTrackDao().observeRecentlyPlayed()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlists: StateFlow<List<PlaylistEntity>> = db.playlistDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlistItems: StateFlow<List<PlaylistItemEntity>> = db.playlistDao().observeAllItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val browserBookmarks: StateFlow<List<BrowserBookmarkEntity>> = db.browserDao().observeBookmarks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val browserHistory: StateFlow<List<BrowserHistoryEntity>> = db.browserDao().observeHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val searchHistory: StateFlow<List<SearchHistoryEntity>> = db.searchHistoryDao().observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var topFloatingZ = 15f
    private val _floatingWindows = MutableStateFlow(
        UltronFloatingWindowType.entries.associateWith { type ->
            UltronFloatingWindowState(type = type, zOrder = 10f + type.ordinal)
        }
    )
    val floatingWindows: StateFlow<Map<UltronFloatingWindowType, UltronFloatingWindowState>> =
        _floatingWindows.asStateFlow()

    private val _musicGenBusy = MutableStateFlow(false)
    val musicGenBusy: StateFlow<Boolean> = _musicGenBusy.asStateFlow()

    private val _musicGenStage = MutableStateFlow("")
    val musicGenStage: StateFlow<String> = _musicGenStage.asStateFlow()

    private val _lastGeneratedMusic = MutableStateFlow<GeneratedMusicResult?>(null)
    val lastGeneratedMusic: StateFlow<GeneratedMusicResult?> = _lastGeneratedMusic.asStateFlow()

    private val _localMediaTracks = MutableStateFlow<List<MediaTrackEntity>>(emptyList())
    val localMediaTracks: StateFlow<List<MediaTrackEntity>> = _localMediaTracks.asStateFlow()

    private val _onlineMusicResults = MutableStateFlow<List<MediaTrackEntity>>(emptyList())
    val onlineMusicResults: StateFlow<List<MediaTrackEntity>> = _onlineMusicResults.asStateFlow()

    private val _videoSearchResults = MutableStateFlow<List<VideoSearchResult>>(emptyList())
    val videoSearchResults: StateFlow<List<VideoSearchResult>> = _videoSearchResults.asStateFlow()

    private val _mediaSearchBusy = MutableStateFlow(false)
    val mediaSearchBusy: StateFlow<Boolean> = _mediaSearchBusy.asStateFlow()

    private val _searchBundle = MutableStateFlow<UniversalSearchBundle?>(null)
    val searchBundle: StateFlow<UniversalSearchBundle?> = _searchBundle.asStateFlow()

    private val _searchBusy = MutableStateFlow(false)
    val searchBusy: StateFlow<Boolean> = _searchBusy.asStateFlow()

    private val initialBrowserTab = BrowserTabState(title = "DuckDuckGo", url = "https://duckduckgo.com")
    private val _browserTabs = MutableStateFlow(listOf(initialBrowserTab))
    val browserTabs: StateFlow<List<BrowserTabState>> = _browserTabs.asStateFlow()

    private val _activeBrowserTabId = MutableStateFlow(initialBrowserTab.id)
    val activeBrowserTabId: StateFlow<String> = _activeBrowserTabId.asStateFlow()

    private val _browserCommands = MutableSharedFlow<BrowserWebCommand>(extraBufferCapacity = 16)
    val browserCommands: SharedFlow<BrowserWebCommand> = _browserCommands.asSharedFlow()

    fun selectManagedFile(item: ManagedFileItem?) {
        _selectedManagedFile.value = item
    }

    fun navigateUltronScreen(route: String) {
        _executionContext.value = _executionContext.value.copy(lastNavigatedRoute = route)
        _voiceNavigationEvents.tryEmit(route)
    }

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
        mediaManager.initialize()
        loadInstalledApps()
        refreshVaultFiles()
        refreshDevFiles()
        scanDeviceAndVaultMedia()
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
            val compoundSteps = if (parsedPreCheck is LocalNativeCommand.AppSearchWorkflow) {
                emptyList()
            } else {
                MultiAgentOrchestrator.decomposeCompoundCommands(text)
            }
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
                val taskStatus = if (
                    badge.contains("FAILED") ||
                    badge.contains("MISSING") ||
                    badge.contains("NEEDED") ||
                    badge.contains("REQUIRED") ||
                    badge.contains("UNAVAILABLE")
                ) "WARN" else "SUCCESS"
                db.taskLogDao().insert(
                    TaskLogEntity(
                        planId = UUID.randomUUID().toString().take(8),
                        stepOrder = 1,
                        agentName = UltronAgentRole.AUTOMATION.displayName,
                        title = text.take(80),
                        actionType = badge,
                        status = taskStatus,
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
        addressTitle: String,
        allowContextualRepeat: Boolean = true
    ): Pair<String, String>? {
        val parsed = AutonomousCommandParser.parse(rawText) ?: return null
        val replyAndBadge: Pair<String, String>? = when (parsed) {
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
            is LocalNativeCommand.AdjustBrightness -> {
                val (ok, msg) = deviceController.adjustScreenBrightness(parsed.mode)
                if (ok) {
                    "$msg" to "BRIGHTNESS UPDATED"
                } else {
                    appLauncher.openSystemSettings(Settings.ACTION_MANAGE_WRITE_SETTINGS)
                    "$msg Opening Modify System Settings now, $addressTitle." to "WRITE SETTINGS NEEDED"
                }
            }
            is LocalNativeCommand.SetTimer -> {
                val ok = appLauncher.setSystemTimer(parsed.seconds, parsed.label)
                if (ok) {
                    "Timer set for ${parsed.seconds} seconds, $addressTitle." to "TIMER ${parsed.seconds}S"
                } else null
            }
            is LocalNativeCommand.OpenSettingsPanel -> {
                if (parsed.action == Settings.ACTION_WIFI_SETTINGS) {
                    deviceController.openWifiQuickPanel()
                } else {
                    appLauncher.openSystemSettings(parsed.action)
                }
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
                val handledAudioOrVideo = when (parsed.key) {
                    "PLAY_PAUSE" -> {
                        when {
                            videoPlaybackState.value.currentVideo != null -> {
                                mediaManager.toggleVideoPlayPause(); true
                            }
                            audioPlaybackState.value.currentTrack != null -> {
                                mediaManager.toggleAudioPlayPause(); true
                            }
                            else -> false
                        }
                    }
                    "NEXT" -> {
                        mediaManager.nextAudioTrack() || mediaManager.playNextVideo()
                    }
                    "PREVIOUS" -> mediaManager.previousAudioTrack()
                    "STOP" -> {
                        mediaManager.stopAudio()
                        mediaManager.pauseVideo()
                        true
                    }
                    else -> false
                }
                val ok = handledAudioOrVideo || deviceController.dispatchMediaCommand(parsed.key)
                if (ok) "Media command ${parsed.key.lowercase().replace('_', ' ')} executed, $addressTitle." to "MEDIA ${parsed.key}"
                else "No active media session responded, $addressTitle." to "MEDIA FAILED"
            }
            is LocalNativeCommand.SearchYouTube -> {
                _executionContext.value = _executionContext.value.copy(lastSearchQuery = parsed.query, lastOpenedAppName = "ULTRON Video Theater")
                searchAndPlayVideo(parsed.query, openFirst = true)
                "Searching and opening ${parsed.query} inside ULTRON Video Theater, $addressTitle." to "VIDEO THEATER"
            }
            is LocalNativeCommand.SearchWeb -> {
                _executionContext.value = _executionContext.value.copy(lastSearchQuery = parsed.query)
                runUniversalSearch(parsed.query, speakSummary = true)
                "Running universal AI search for ${parsed.query}, $addressTitle." to "AI SEARCH"
            }
            is LocalNativeCommand.ReadDeviceStatus -> {
                val t = deviceController.refresh()
                val statusMsg = "Battery is ${if (t.batteryPercent >= 0) "${t.batteryPercent}%" else "unknown"} (${if (t.isCharging) "charging" else "on battery"}), " +
                    "storage %.1f GB free of %.1f GB, RAM %.1f GB free, network %s."
                        .format(t.storageAvailableGb, t.storageTotalGb, t.ramAvailableGb, t.networkType)
                statusMsg to "SYSTEM STATUS"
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
            is LocalNativeCommand.NavigateBack -> {
                if (UltronAccessibilityService.isConnected.value && UltronAccessibilityService.performBack()) {
                    "Navigated back, $addressTitle." to "BACK"
                } else if (!UltronAccessibilityService.isConnected.value) {
                    appLauncher.openAccessibilitySettings()
                    "System back navigation requires Ultron UI Automation. Opening Accessibility Settings, $addressTitle." to "ACCESSIBILITY NEEDED"
                } else {
                    "Back action could not be completed on the current screen, $addressTitle." to "BACK FAILED"
                }
            }
            is LocalNativeCommand.GoHomeScreen -> {
                if (!UltronAccessibilityService.isConnected.value) {
                    appLauncher.openAccessibilitySettings()
                    "Returning to Android home requires Ultron UI Automation. Opening Accessibility Settings, $addressTitle." to "ACCESSIBILITY NEEDED"
                } else if (UltronAccessibilityService.performHome()) {
                    "Returned to home screen, $addressTitle." to "HOME SCREEN"
                } else {
                    "Unable to navigate to home screen, $addressTitle." to "HOME FAILED"
                }
            }
            is LocalNativeCommand.OpenRecents -> {
                if (!UltronAccessibilityService.isConnected.value) {
                    appLauncher.openAccessibilitySettings()
                    "Opening recent apps requires Ultron UI Automation. Opening Accessibility Settings, $addressTitle." to "ACCESSIBILITY NEEDED"
                } else if (UltronAccessibilityService.performRecents()) {
                    "Opened recent apps switcher, $addressTitle." to "RECENTS"
                } else {
                    "Could not open recent apps switcher, $addressTitle." to "RECENTS FAILED"
                }
            }
            is LocalNativeCommand.OpenNotificationsShade -> {
                if (!UltronAccessibilityService.isConnected.value) {
                    appLauncher.openAccessibilitySettings()
                    "Opening the notification panel requires Ultron UI Automation. Opening Accessibility Settings, $addressTitle." to "ACCESSIBILITY NEEDED"
                } else if (UltronAccessibilityService.performOpenNotifications()) {
                    "Opened the notification panel, $addressTitle." to "NOTIFICATIONS SHADE"
                } else {
                    "Could not open the notification panel, $addressTitle." to "SHADE FAILED"
                }
            }
            is LocalNativeCommand.TakeScreenshot -> {
                if (!UltronAccessibilityService.isConnected.value) {
                    appLauncher.openAccessibilitySettings()
                    "Taking a screenshot by voice requires Ultron UI Automation. Opening Accessibility Settings, $addressTitle." to "ACCESSIBILITY NEEDED"
                } else if (UltronAccessibilityService.performTakeScreenshot()) {
                    "Screenshot captured, $addressTitle." to "SCREENSHOT"
                } else {
                    "Screenshot action was rejected by the device, $addressTitle." to "SCREENSHOT FAILED"
                }
            }
            is LocalNativeCommand.ScrollScreen -> {
                if (!UltronAccessibilityService.isConnected.value) {
                    appLauncher.openAccessibilitySettings()
                    "Scrolling the screen requires Ultron UI Automation. Opening Accessibility Settings, $addressTitle." to "ACCESSIBILITY NEEDED"
                } else if (UltronAccessibilityService.performScrollDirection(parsed.direction)) {
                    "Scrolled ${parsed.direction.lowercase()}, $addressTitle." to "SCROLL ${parsed.direction}"
                } else {
                    "No scrollable view responded to ${parsed.direction.lowercase()} scroll, $addressTitle." to "SCROLL FAILED"
                }
            }
            is LocalNativeCommand.TapUiElement -> {
                if (!UltronAccessibilityService.isConnected.value) {
                    appLauncher.openAccessibilitySettings()
                    "Tapping screen controls requires Ultron UI Automation. Opening Accessibility Settings, $addressTitle." to "ACCESSIBILITY NEEDED"
                } else if (UltronAccessibilityService.performClickText(parsed.label)) {
                    "Tapped ${parsed.label}, $addressTitle." to "TAPPED ${parsed.label.take(14).uppercase()}"
                } else {
                    "Could not find a clickable control labeled \"${parsed.label}\", $addressTitle." to "TAP NOT FOUND"
                }
            }
            is LocalNativeCommand.TypeUiText -> {
                if (!UltronAccessibilityService.isConnected.value) {
                    appLauncher.openAccessibilitySettings()
                    "Typing text on screen requires Ultron UI Automation. Opening Accessibility Settings, $addressTitle." to "ACCESSIBILITY NEEDED"
                } else if (UltronAccessibilityService.performTypeText(parsed.text)) {
                    "Entered text into the active input field, $addressTitle." to "TYPED TEXT"
                } else {
                    "No editable input field was available on screen, $addressTitle." to "INPUT NOT FOUND"
                }
            }
            is LocalNativeCommand.OpenFileCategory -> {
                navigateUltronScreen("file_manager")
                val all = _vaultFiles.value + _safFiles.value
                val q = parsed.query
                val matches = FileManagerEngine.sortAndFilterFiles(all, q, FileSortMode.DATE_DESC)
                if (q == "DOWNLOADS") {
                    "Opened File Core, $addressTitle. Tap Pick Folder (SAF) to authorize Downloads if not already linked (${all.size} indexed files)." to "FILE CORE"
                } else {
                    "Opened File Core, $addressTitle. Found ${matches.size} ${q.lowercase()} file(s)." to "FILES (${matches.size})"
                }
            }
            is LocalNativeCommand.DeleteSelectedFile -> {
                val target = _selectedManagedFile.value ?: (_vaultFiles.value + _safFiles.value).firstOrNull()
                if (target == null) {
                    "No file is currently selected for deletion, $addressTitle. Select a file in File Core first." to "NO FILE SELECTED"
                } else {
                    _pendingAction.value = PendingSensitiveAction.DeleteFile(target)
                    "Confirmation requested before deleting ${target.name}, $addressTitle." to "CONFIRM DELETE"
                }
            }
            is LocalNativeCommand.NavigateUltron -> {
                navigateUltronScreen(parsed.route)
                "Opening ${parsed.label}, $addressTitle." to "UI: ${parsed.label.uppercase()}"
            }
            is LocalNativeCommand.ControlFloatingPanel -> {
                val target = when (parsed.panel) {
                    "CONTROLS" -> FloatingHudPanel.QUICK_CONTROLS
                    "METRICS" -> FloatingHudPanel.TELEMETRY_MATRIX
                    "TASKS" -> FloatingHudPanel.TASKS_AND_BRIEFING
                    "MODULES" -> FloatingHudPanel.SUBSYSTEM_MODULES
                    else -> FloatingHudPanel.NONE
                }
                _activeFloatingPanel.value = target
                val msg = if (target == FloatingHudPanel.NONE) "Closed floating HUD panel, $addressTitle." else "Opened ${parsed.panel.lowercase()} panel, $addressTitle."
                msg to "HUD ${parsed.panel}"
            }
            is LocalNativeCommand.SetHudTheme -> {
                updateSettings { it.copy(hudTheme = parsed.themeId) }
                "Switched HUD theme to ${parsed.themeId.lowercase()}, $addressTitle." to "THEME ${parsed.themeId}"
            }
            is LocalNativeCommand.SetAvatarStyle -> {
                updateSettings { it.copy(avatarStyle = parsed.styleId) }
                "Switched avatar interface profile, $addressTitle." to parsed.styleId
            }
            is LocalNativeCommand.ReadTaskHistory -> {
                val recent = taskLogs.value.take(4)
                if (recent.isEmpty()) {
                    "No autonomous tasks have been logged yet, $addressTitle." to "NO HISTORY"
                } else {
                    val digest = recent.joinToString("; ") { "${it.title.take(36)}: ${it.status}" }
                    "Recent task history, $addressTitle: $digest" to "HISTORY (${recent.size})"
                }
            }
            is LocalNativeCommand.GenerateAiMusic -> {
                generateAiMusic(
                    MusicGenerationRequest(
                        prompt = parsed.prompt,
                        instrumentalOnly = parsed.instrumental
                    ),
                    autoPlay = true
                )
                "Composing your original AI track now and launching ULTRON Studio, $addressTitle." to "AI MUSIC STUDIO"
            }
            is LocalNativeCommand.PlayMusicQuery -> {
                searchAndPlayMusic(parsed.query, keepBackground = parsed.keepBackground)
                "Searching and playing music matching \"${parsed.query}\", $addressTitle." to "MUSIC PLAYER"
            }
            is LocalNativeCommand.MediaSessionAction -> {
                handleWindowOrMediaSessionCommand(parsed.target, parsed.action, addressTitle)
            }
            is LocalNativeCommand.SearchAndPlayVideo -> {
                _executionContext.value = _executionContext.value.copy(lastSearchQuery = parsed.query)
                searchAndPlayVideo(parsed.query, openFirst = true)
                "Loading videos for \"${parsed.query}\" in ULTRON Video Theater, $addressTitle." to "VIDEO THEATER"
            }
            is LocalNativeCommand.PlaySearchResultIndex -> {
                val ok = playSearchResultAtIndex(parsed.index)
                if (ok) "Playing result ${parsed.index + 1}, $addressTitle." to "RESULT #${parsed.index + 1}"
                else "No playable item at result #${parsed.index + 1} yet, $addressTitle." to "NO RESULT"
            }
            is LocalNativeCommand.UniversalSearchCommand -> {
                _executionContext.value = _executionContext.value.copy(lastSearchQuery = parsed.query)
                runUniversalSearch(parsed.query, forcedIntent = parsed.forcedIntent, speakSummary = true)
                "Searching across ULTRON engines for \"${parsed.query}\", $addressTitle." to "AI SEARCH"
            }
            is LocalNativeCommand.OpenInternalBrowser -> {
                openInInternalBrowser(parsed.urlOrQuery.ifBlank { "https://duckduckgo.com" })
                val desc = parsed.urlOrQuery.ifBlank { "ULTRON Browser" }
                "Opening $desc inside ULTRON Browser window, $addressTitle." to "BROWSER"
            }
            is LocalNativeCommand.SaveCurrentSong -> {
                saveActiveTrackToLibrary()
            }
            is LocalNativeCommand.ShowRecentSearches -> {
                openFloatingWindow(UltronFloatingWindowType.UNIVERSAL_SEARCH)
                val recent = searchHistory.value.take(3)
                if (recent.isEmpty()) "Opened Universal Search, $addressTitle. Your recent search history is empty." to "SEARCH HISTORY"
                else "Opened recent searches, $addressTitle: ${recent.joinToString("; ") { it.query }}" to "SEARCH HISTORY"
            }
            is LocalNativeCommand.ContextualFollowUp -> {
                val ctx = _executionContext.value
                when (parsed.action) {
                    "REPEAT_LAST" -> {
                        if (!allowContextualRepeat || ctx.lastCommandRaw.isBlank()) {
                            "There is no prior command to repeat yet, $addressTitle." to "NO CONTEXT"
                        } else {
                            tryHandleLocalNativeCommand(ctx.lastCommandRaw, addressTitle, allowContextualRepeat = false)
                                ?: ("Previous command \"${ctx.lastCommandRaw}\" requires full AI processing." to "REPEAT CONTEXT")
                        }
                    }
                    "CLOSE_LAST" -> {
                        val topOpenWindow = _floatingWindows.value.values
                            .filter { it.isOpen && !it.isMinimized }
                            .maxByOrNull { it.zOrder }
                        if (topOpenWindow != null) {
                            closeFloatingWindow(topOpenWindow.type)
                            "Closed ${topOpenWindow.type.title}, $addressTitle." to "WINDOW CLOSED"
                        } else if (_activeFloatingPanel.value != FloatingHudPanel.NONE) {
                            closeFloatingPanel()
                            "Closed active floating HUD panel, $addressTitle." to "PANEL CLOSED"
                        } else if (ctx.lastNavigatedRoute != "core") {
                            navigateUltronScreen("core")
                            "Returned to ULTRON main core, $addressTitle." to "CORE"
                        } else if (UltronAccessibilityService.isConnected.value && UltronAccessibilityService.performHome()) {
                            "Minimized current screen to home, $addressTitle." to "MINIMIZED"
                        } else {
                            "Nothing active to close right now, $addressTitle." to "NO TARGET"
                        }
                    }
                    "OPEN_LAST" -> {
                        when {
                            ctx.lastOpenedAppName.isNotBlank() -> {
                                val (ok, label) = appLauncher.launchByNaturalName(ctx.lastOpenedAppName)
                                if (ok) "Reopening $label, $addressTitle." to "OPENED ${label.uppercase()}"
                                else "Unable to reopen ${ctx.lastOpenedAppName}, $addressTitle." to "OPEN FAILED"
                            }
                            ctx.lastSearchQuery.isNotBlank() -> {
                                runUniversalSearch(ctx.lastSearchQuery, speakSummary = false)
                                "Reopening search results for ${ctx.lastSearchQuery}, $addressTitle." to "AI SEARCH"
                            }
                            else -> "No recent app or target in short-term context, $addressTitle." to "NO CONTEXT"
                        }
                    }
                    else -> null
                }
            }
            is LocalNativeCommand.AppSearchWorkflow -> {
                executeAppSearchWorkflow(parsed.appTarget, parsed.query, parsed.openResult, addressTitle)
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
                        _executionContext.value = _executionContext.value.copy(
                            lastOpenedAppName = label,
                            lastOpenedAppPackage = matched?.packageName.orEmpty()
                        )
                        "Launching $label, $addressTitle." to "OPENED ${label.uppercase()}"
                    } else null
                } else null
            }
        }
        if (replyAndBadge != null && parsed !is LocalNativeCommand.ContextualFollowUp) {
            _executionContext.value = _executionContext.value.copy(lastCommandRaw = rawText)
        }
        return replyAndBadge
    }

    private suspend fun executeAppSearchWorkflow(
        appTarget: String,
        query: String,
        openResult: Boolean,
        addressTitle: String
    ): Pair<String, String> {
        val (launched, label) = appLauncher.launchByNaturalName(appTarget)
        if (!launched) {
            return "Could not find or launch $appTarget on this device, $addressTitle." to "APP NOT FOUND"
        }
        val pkg = withContext(Dispatchers.IO) { appLauncher.findBestMatch(appTarget)?.packageName.orEmpty() }
        if (pkg.isNotBlank()) recordAppUsage(pkg, label)
        _executionContext.value = _executionContext.value.copy(
            lastOpenedAppName = label,
            lastOpenedAppPackage = pkg,
            lastSearchQuery = query
        )

        if (!UltronAccessibilityService.isConnected.value) {
            if (appTarget.contains("youtube", ignoreCase = true)) {
                appLauncher.searchYouTube(query)
                return "Opened YouTube search for $query, $addressTitle. Enable Ultron UI Automation in Accessibility Settings for full in-app tapping." to "YT SEARCH"
            }
            return "Opened $label, $addressTitle. Enable Ultron UI Automation in Accessibility Settings so I can tap Search and enter \"$query\" automatically." to "A11Y REQUIRED"
        }

        UltronAccessibilityService.waitForPackageOrText(
            expectedPkgHint = pkg.ifBlank { appTarget.lowercase().replace(" ", "") },
            timeoutMs = 3600L
        )
        delay(350L)

        // Step 2: Locate Search icon/button or direct Search input
        var typed = UltronAccessibilityService.performTypeText(query, fieldHint = "search")
        if (!typed) {
            val tappedSearch = UltronAccessibilityService.performClickText("Search") ||
                UltronAccessibilityService.performClickText("Search or") ||
                UltronAccessibilityService.performClickText("Find")
            if (tappedSearch) {
                delay(450L)
                typed = UltronAccessibilityService.performTypeText(query, fieldHint = "search")
                    || UltronAccessibilityService.performTypeText(query)
            }
        }
        if (!typed) {
            return "Opened $label, $addressTitle, but could not locate a search field automatically." to "SEARCH INPUT MISSING"
        }

        delay(750L)
        if (openResult) {
            UltronAccessibilityService.refreshSnapshot()
            val openedProfile = UltronAccessibilityService.performClickText(query)
            return if (openedProfile) {
                "Opened $label, searched for $query, and selected matching result, $addressTitle." to "WORKFLOW VERIFIED"
            } else {
                "Opened $label and entered \"$query\" in Search, $addressTitle. No matching clickable result appeared yet." to "PARTIAL WORKFLOW"
            }
        }
        return "Opened $label and typed \"$query\" in Search, $addressTitle." to "SEARCH READY"
    }

    private suspend fun maybeFetchLiveContext(text: String): String? {
        val ctx = _executionContext.value
        val snap = UltronAccessibilityService.screenSnapshot.value
        val parts = mutableListOf<String>()

        if (ctx.lastCommandRaw.isNotBlank() || ctx.lastOpenedAppName.isNotBlank() || ctx.lastSearchQuery.isNotBlank()) {
            parts.add(
                "SESSION CONTEXT: lastCommand=\"${ctx.lastCommandRaw}\", lastApp=\"${ctx.lastOpenedAppName}\", " +
                    "lastQuery=\"${ctx.lastSearchQuery}\", currentUltronRoute=\"${ctx.lastNavigatedRoute}\", " +
                    "selectedFile=\"${_selectedManagedFile.value?.name.orEmpty()}\""
            )
        }
        if (snap.activePackage.isNotBlank() && snap.visibleTextSummary.isNotBlank()) {
            parts.add("ACTIVE SCREEN (${snap.activePackage}): ${snap.visibleTextSummary.take(360)}")
        }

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
                parts.add("Live weather (${report.source}) for ${report.locationName}: ${report.temperatureC}°C (feels like ${report.feelsLikeC}°C), ${report.condition}, humidity ${report.humidityPercent}%, wind ${report.windKph} km/h.")
            }
        }
        return parts.takeIf { it.isNotEmpty() }?.joinToString("\n")
    }

    private suspend fun executeParsedAction(action: ParsedJarvisAction): String? {
        return when (action.type) {
            "OPEN_APP" -> {
                val (ok, label) = appLauncher.launchByNaturalName(action.payload)
                if (ok) {
                    val pkg = appLauncher.findBestMatch(action.payload)?.packageName
                    if (pkg != null) recordAppUsage(pkg, label)
                    _executionContext.value = _executionContext.value.copy(lastOpenedAppName = label, lastOpenedAppPackage = pkg.orEmpty())
                    "Opened $label"
                } else {
                    "App not found: ${action.payload}"
                }
            }
            "APP_SEARCH" -> {
                val parts = action.payload.split("::", limit = 3)
                val app = parts.getOrNull(0)?.trim().orEmpty()
                val query = parts.getOrNull(1)?.trim().orEmpty()
                val openRes = parts.getOrNull(2)?.contains("OPEN", ignoreCase = true) != false
                if (app.isNotBlank() && query.isNotBlank()) {
                    executeAppSearchWorkflow(app, query, openRes, prefs.current().preferredAddressTitle).second
                } else null
            }
            "NAVIGATE" -> {
                val route = action.payload.trim().lowercase()
                navigateUltronScreen(route)
                "Screen $route"
            }
            "THEME" -> {
                val id = action.payload.trim().uppercase()
                if (id in setOf("CYAN", "CRIMSON", "AMBER", "EMERALD")) {
                    updateSettings { it.copy(hudTheme = id) }
                    "Theme $id"
                } else null
            }
            "AVATAR" -> {
                val style = action.payload.trim().uppercase()
                if (style in setOf("AVATAR_MALE", "AVATAR_FEMALE", "CORE")) {
                    updateSettings { it.copy(avatarStyle = style) }
                    "Avatar $style"
                } else null
            }
            "PANEL" -> {
                val target = when (action.payload.trim().uppercase()) {
                    "CONTROLS" -> FloatingHudPanel.QUICK_CONTROLS
                    "METRICS" -> FloatingHudPanel.TELEMETRY_MATRIX
                    "TASKS" -> FloatingHudPanel.TASKS_AND_BRIEFING
                    "MODULES" -> FloatingHudPanel.SUBSYSTEM_MODULES
                    else -> FloatingHudPanel.NONE
                }
                _activeFloatingPanel.value = target
                "Panel ${action.payload}"
            }
            "FLASHLIGHT" -> {
                val turnOn = action.payload.uppercase() == "ON"
                val ok = deviceController.setFlashlight(turnOn)
                if (ok) "Flashlight ${if (turnOn) "ON" else "OFF"}" else "Flashlight unavailable"
            }
            "VOLUME" -> deviceController.adjustMediaVolume(action.payload)
            "BRIGHTNESS" -> {
                val (ok, msg) = deviceController.adjustScreenBrightness(action.payload)
                if (ok) {
                    msg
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
                deviceController.openWifiQuickPanel()
                "Wi-Fi Panel"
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
                _executionContext.value = _executionContext.value.copy(lastSearchQuery = action.payload)
                runUniversalSearch(action.payload, speakSummary = false)
                "AI search"
            }
            "SEARCH_YT" -> {
                _executionContext.value = _executionContext.value.copy(lastSearchQuery = action.payload, lastOpenedAppName = "ULTRON Video Theater")
                searchAndPlayVideo(action.payload, openFirst = true)
                "Video Theater"
            }
            "GENERATE_MUSIC" -> {
                generateAiMusic(MusicGenerationRequest(prompt = action.payload), autoPlay = true)
                "AI Music Studio"
            }
            "PLAY_MUSIC" -> {
                searchAndPlayMusic(action.payload, keepBackground = false)
                "Music playback"
            }
            "SAVE_SONG" -> {
                saveActiveTrackToLibrary().second
            }
            "PLAY_VIDEO" -> {
                searchAndPlayVideo(action.payload, openFirst = true)
                "Video playback"
            }
            "VIDEO_CONTROL" -> {
                val cmd = action.payload.trim().uppercase()
                when (cmd) {
                    "PLAY", "PAUSE" -> mediaManager.toggleVideoPlayPause()
                    "NEXT" -> mediaManager.playNextVideo()
                    "FULLSCREEN" -> {
                        openFloatingWindow(UltronFloatingWindowType.VIDEO_PLAYER)
                        toggleMaximizeFloatingWindow(UltronFloatingWindowType.VIDEO_PLAYER)
                    }
                    "MINIMIZE" -> minimizeFloatingWindow(UltronFloatingWindowType.VIDEO_PLAYER)
                    "SMALL" -> restoreSmallWindow(UltronFloatingWindowType.VIDEO_PLAYER)
                    "CLOSE" -> {
                        mediaManager.pauseVideo()
                        closeFloatingWindow(UltronFloatingWindowType.VIDEO_PLAYER)
                    }
                }
                "Video $cmd"
            }
            "UNIVERSAL_SEARCH" -> {
                runUniversalSearch(action.payload, speakSummary = false)
                "Universal Search"
            }
            "BROWSER_OPEN" -> {
                openInInternalBrowser(action.payload)
                "ULTRON Browser"
            }
            "WINDOW_CONTROL" -> {
                val parts = action.payload.split("::", limit = 2)
                val target = parts.getOrNull(0)?.trim().orEmpty()
                val winAction = parts.getOrNull(1)?.trim().orEmpty().ifBlank { "OPEN" }
                handleWindowOrMediaSessionCommand(target, winAction, prefs.current().preferredAddressTitle).second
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
            "FILE_SEARCH", "FILE_CATEGORY" -> {
                navigateUltronScreen("file_manager")
                val matches = FileManagerEngine.sortAndFilterFiles(
                    _vaultFiles.value + _safFiles.value,
                    action.payload,
                    FileSortMode.DATE_DESC
                )
                "Files matched: ${matches.size}"
            }
            "DELETE_SELECTED_FILE" -> {
                val target = _selectedManagedFile.value ?: (_vaultFiles.value + _safFiles.value).firstOrNull()
                if (target != null) {
                    _pendingAction.value = PendingSensitiveAction.DeleteFile(target)
                    "Delete confirmation"
                } else "No file selected"
            }
            "DUPLICATES_SCAN" -> {
                scanForDuplicates()
                "Scanning duplicates"
            }
            "READ_TASK_HISTORY" -> {
                val count = taskLogs.value.size
                "Task logs: $count"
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
                val dir = action.payload.trim().uppercase()
                if (!UltronAccessibilityService.isConnected.value) "Failed: Accessibility disabled"
                else if (UltronAccessibilityService.performScrollDirection(dir)) "Scrolled ${dir.lowercase()}"
                else "Failed: no scrollable pane"
            }
            "UI_TYPE" -> {
                if (!UltronAccessibilityService.isConnected.value) "Failed: Accessibility disabled"
                else if (UltronAccessibilityService.performTypeText(action.payload)) "Typed text"
                else "Failed: no editable input"
            }
            "UI_BACK" -> {
                if (!UltronAccessibilityService.isConnected.value) "Failed: Accessibility disabled"
                else if (UltronAccessibilityService.performBack()) "Navigated back"
                else "Failed: back action"
            }
            "HOME_APP" -> {
                if (!UltronAccessibilityService.isConnected.value) "Failed: Accessibility disabled"
                else if (UltronAccessibilityService.performHome()) "Home screen"
                else "Failed: home action"
            }
            "RECENTS" -> {
                if (!UltronAccessibilityService.isConnected.value) "Failed: Accessibility disabled"
                else if (UltronAccessibilityService.performRecents()) "Recents"
                else "Failed: recents"
            }
            "NOTIF_SHADE" -> {
                if (!UltronAccessibilityService.isConnected.value) "Failed: Accessibility disabled"
                else if (UltronAccessibilityService.performOpenNotifications()) "Notifications shade"
                else "Failed: notifications shade"
            }
            "SCREENSHOT" -> {
                if (!UltronAccessibilityService.isConnected.value) "Failed: Accessibility disabled"
                else if (UltronAccessibilityService.performTakeScreenshot()) "Screenshot captured"
                else "Failed: screenshot"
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
            is PendingSensitiveAction.DeleteFile -> deleteManagedFile(pending.item)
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

    // ---- Floating Multi-Window, AI Music Studio, Video Theater, Universal Search & Browser ----

    private val windowLayoutPrefs by lazy {
        appContext.getSharedPreferences("ultron_window_layout", android.content.Context.MODE_PRIVATE)
    }

    private fun restoreWindowLayout(type: UltronFloatingWindowType): UltronFloatingWindowState {
        val base = UltronFloatingWindowState(type)
        val p = "win_${type.name}_"
        return base.copy(
            xPx = windowLayoutPrefs.getFloat("${p}x", base.xPx),
            yPx = windowLayoutPrefs.getFloat("${p}y", base.yPx),
            widthDp = windowLayoutPrefs.getInt("${p}w", base.widthDp).coerceIn(type.minWidthDp, 1100),
            heightDp = windowLayoutPrefs.getInt("${p}h", base.heightDp).coerceIn(type.minHeightDp, 720),
            opacity = windowLayoutPrefs.getFloat("${p}op", base.opacity).coerceIn(0.45f, 1f)
        )
    }

    private fun persistWindowLayout(state: UltronFloatingWindowState) {
        val p = "win_${state.type.name}_"
        windowLayoutPrefs.edit()
            .putFloat("${p}x", state.xPx)
            .putFloat("${p}y", state.yPx)
            .putInt("${p}w", state.widthDp)
            .putInt("${p}h", state.heightDp)
            .putFloat("${p}op", state.opacity)
            .apply()
    }

    fun openFloatingWindow(type: UltronFloatingWindowType) {
        topFloatingZ += 1f
        val curMap = _floatingWindows.value.toMutableMap()
        val existing = curMap[type] ?: restoreWindowLayout(type)
        val openSiblings = curMap.values.count { it.isOpen && !it.isMinimized && it.type != type }
        val defaultX = if (existing.isOpen) existing.xPx else (24f + (openSiblings % 3) * 140f)
        val defaultY = if (existing.isOpen) existing.yPx else (16f + (openSiblings % 2) * 32f)
        curMap[type] = existing.copy(
            isOpen = true,
            isMinimized = false,
            xPx = defaultX,
            yPx = defaultY,
            zOrder = topFloatingZ
        )
        _floatingWindows.value = curMap
    }

    fun focusFloatingWindow(type: UltronFloatingWindowType) {
        val curMap = _floatingWindows.value.toMutableMap()
        val existing = curMap[type] ?: return
        topFloatingZ += 1f
        curMap[type] = existing.copy(isOpen = true, isMinimized = false, zOrder = topFloatingZ)
        _floatingWindows.value = curMap
    }

    fun minimizeFloatingWindow(type: UltronFloatingWindowType) {
        val curMap = _floatingWindows.value.toMutableMap()
        val existing = curMap[type] ?: return
        curMap[type] = existing.copy(isOpen = true, isMinimized = true, isMaximized = false, snapMode = "NONE")
        _floatingWindows.value = curMap
    }

    fun toggleMaximizeFloatingWindow(type: UltronFloatingWindowType) {
        topFloatingZ += 1f
        val curMap = _floatingWindows.value.toMutableMap()
        val existing = curMap[type] ?: return
        val nextMax = !(existing.isMaximized || existing.snapMode == "MAX")
        curMap[type] = existing.copy(
            isOpen = true,
            isMinimized = false,
            isMaximized = nextMax,
            snapMode = if (nextMax) "MAX" else "NONE",
            zOrder = topFloatingZ
        )
        _floatingWindows.value = curMap
    }

    fun restoreSmallWindow(type: UltronFloatingWindowType) {
        topFloatingZ += 1f
        val curMap = _floatingWindows.value.toMutableMap()
        val existing = curMap[type] ?: return
        val updated = existing.copy(
            isOpen = true,
            isMinimized = false,
            isMaximized = false,
            snapMode = "NONE",
            widthDp = type.defaultWidthDp,
            heightDp = type.defaultHeightDp,
            zOrder = topFloatingZ
        )
        curMap[type] = updated
        _floatingWindows.value = curMap
        persistWindowLayout(updated)
    }

    fun closeFloatingWindow(type: UltronFloatingWindowType) {
        val curMap = _floatingWindows.value.toMutableMap()
        val existing = curMap[type] ?: return
        persistWindowLayout(existing)
        curMap[type] = existing.copy(isOpen = false, isMinimized = false, isMaximized = false, snapMode = "NONE")
        _floatingWindows.value = curMap
    }

    fun moveFloatingWindow(type: UltronFloatingWindowType, newX: Float, newY: Float) {
        val curMap = _floatingWindows.value.toMutableMap()
        val existing = curMap[type] ?: return
        val updated = existing.copy(xPx = newX, yPx = newY)
        curMap[type] = updated
        _floatingWindows.value = curMap
        persistWindowLayout(updated)
    }

    fun resizeFloatingWindow(type: UltronFloatingWindowType, newWidthDp: Int, newHeightDp: Int) {
        val curMap = _floatingWindows.value.toMutableMap()
        val existing = curMap[type] ?: return
        val updated = existing.copy(
            widthDp = newWidthDp.coerceIn(type.minWidthDp, 1200),
            heightDp = newHeightDp.coerceIn(type.minHeightDp, 760),
            isMaximized = false,
            snapMode = "NONE"
        )
        curMap[type] = updated
        _floatingWindows.value = curMap
        persistWindowLayout(updated)
    }

    fun updateFloatingWindowBounds(
        type: UltronFloatingWindowType,
        newX: Float,
        newY: Float,
        newWidthDp: Int,
        newHeightDp: Int
    ) {
        val curMap = _floatingWindows.value.toMutableMap()
        val existing = curMap[type] ?: return
        val updated = existing.copy(
            xPx = newX,
            yPx = newY,
            widthDp = newWidthDp.coerceIn(type.minWidthDp, 1200),
            heightDp = newHeightDp.coerceIn(type.minHeightDp, 760),
            isMaximized = false,
            snapMode = "NONE"
        )
        curMap[type] = updated
        _floatingWindows.value = curMap
        persistWindowLayout(updated)
    }

    fun snapFloatingWindow(type: UltronFloatingWindowType, snapMode: String) {
        val curMap = _floatingWindows.value.toMutableMap()
        val existing = curMap[type] ?: return
        topFloatingZ += 1f
        curMap[type] = existing.copy(
            snapMode = snapMode,
            isMaximized = snapMode == "MAX",
            zOrder = topFloatingZ
        )
        _floatingWindows.value = curMap
    }

    fun toggleFloatingWindowPin(type: UltronFloatingWindowType) {
        val curMap = _floatingWindows.value.toMutableMap()
        val existing = curMap[type] ?: return
        topFloatingZ += 1f
        curMap[type] = existing.copy(alwaysOnTop = !existing.alwaysOnTop, zOrder = topFloatingZ)
        _floatingWindows.value = curMap
    }

    fun setFloatingWindowOpacity(type: UltronFloatingWindowType, opacity: Float) {
        val curMap = _floatingWindows.value.toMutableMap()
        val existing = curMap[type] ?: return
        val updated = existing.copy(opacity = opacity.coerceIn(0.45f, 1f))
        curMap[type] = updated
        _floatingWindows.value = curMap
        persistWindowLayout(updated)
    }

    fun launchAppInFloatingMode(app: InstalledAppInfo) {
        val report = FreeformWindowHelper.launchAppFloatingOrFallback(
            context = appContext,
            packageName = app.packageName,
            appLabel = app.label,
            offsetIndex = _floatingWindows.value.count { it.value.isOpen }
        )
        if (report.launched) {
            viewModelScope.launch {
                recordAppUsage(app.packageName, app.label)
            }
        }
        showBanner(report.message)
    }

    fun refreshWorldInfoWeather() {
        viewModelScope.launch {
            if (_weatherReport.value != null) return@launch
            val coords = deviceController.getLastCoordinates()
            val result = if (coords != null) {
                webIntel.fetchWeatherByCoords(coords.first, coords.second, "Current Location")
            } else {
                webIntel.fetchWeatherByIpFallback()
            }
            result.onSuccess { _weatherReport.value = it }
        }
    }

    fun closeAllFloatingWindows() {
        _floatingWindows.value = _floatingWindows.value.mapValues { (_, st) ->
            persistWindowLayout(st)
            st.copy(isOpen = false, isMinimized = false, isMaximized = false, snapMode = "NONE")
        }
    }

    private fun handleWindowOrMediaSessionCommand(
        target: String,
        action: String,
        addressTitle: String
    ): Pair<String, String> {
        val t = target.uppercase()
        val a = action.uppercase()
        val windowType = when {
            "STUDIO" in t || "GENERATOR" in t -> UltronFloatingWindowType.AI_MUSIC_STUDIO
            "VIDEO" in t || "YOUTUBE" in t || "THEATER" in t -> UltronFloatingWindowType.VIDEO_PLAYER
            "BROWSER" in t -> UltronFloatingWindowType.WEB_BROWSER
            "SEARCH" in t -> UltronFloatingWindowType.UNIVERSAL_SEARCH
            else -> UltronFloatingWindowType.MEDIA_PLAYER
        }

        if (t == "VIDEO") {
            when (a) {
                "MINIMIZE" -> {
                    openFloatingWindow(UltronFloatingWindowType.VIDEO_PLAYER)
                    minimizeFloatingWindow(UltronFloatingWindowType.VIDEO_PLAYER)
                    return "Video minimized to floating taskbar, $addressTitle." to "VIDEO MINIMIZED"
                }
                "MAXIMIZE", "FULLSCREEN" -> {
                    openFloatingWindow(UltronFloatingWindowType.VIDEO_PLAYER)
                    val cur = _floatingWindows.value[UltronFloatingWindowType.VIDEO_PLAYER]
                    if (cur?.isMaximized != true) toggleMaximizeFloatingWindow(UltronFloatingWindowType.VIDEO_PLAYER)
                    return "Video expanded to fullscreen inside ULTRON, $addressTitle." to "VIDEO FULLSCREEN"
                }
                "SMALL" -> {
                    restoreSmallWindow(UltronFloatingWindowType.VIDEO_PLAYER)
                    return "Video switched to compact floating window, $addressTitle." to "SMALL VIDEO"
                }
                "NEXT" -> {
                    val ok = mediaManager.playNextVideo()
                    return if (ok) "Playing next video, $addressTitle." to "NEXT VIDEO"
                    else "No next video in queue, $addressTitle." to "END OF QUEUE"
                }
                "PAUSE" -> {
                    mediaManager.pauseVideo()
                    return "Video paused, $addressTitle." to "VIDEO PAUSED"
                }
                "RESUME", "PLAY" -> {
                    openFloatingWindow(UltronFloatingWindowType.VIDEO_PLAYER)
                    mediaManager.toggleVideoPlayPause()
                    return "Video playback resumed, $addressTitle." to "VIDEO PLAY"
                }
                "CLOSE" -> {
                    mediaManager.pauseVideo()
                    closeFloatingWindow(UltronFloatingWindowType.VIDEO_PLAYER)
                    return "Video theater closed, $addressTitle." to "VIDEO CLOSED"
                }
            }
        }

        when (a) {
            "OPEN", "RESUME", "RESTORE" -> {
                openFloatingWindow(windowType)
                if (windowType == UltronFloatingWindowType.MEDIA_PLAYER && a == "RESUME") {
                    mediaManager.resumeAudio()
                }
                return "Opened ${windowType.title}, $addressTitle." to "OPENED"
            }
            "MINIMIZE" -> {
                openFloatingWindow(windowType)
                minimizeFloatingWindow(windowType)
                if (windowType == UltronFloatingWindowType.MEDIA_PLAYER) {
                    showBanner("Music continues playing in background.")
                }
                return "Minimized ${windowType.title}, $addressTitle." to "MINIMIZED"
            }
            "MAXIMIZE" -> {
                openFloatingWindow(windowType)
                if (_floatingWindows.value[windowType]?.isMaximized != true) {
                    toggleMaximizeFloatingWindow(windowType)
                }
                return "Maximized ${windowType.title}, $addressTitle." to "MAXIMIZED"
            }
            "SMALL" -> {
                restoreSmallWindow(windowType)
                return "Restored ${windowType.title} floating size, $addressTitle." to "SMALL WINDOW"
            }
            "PAUSE" -> {
                mediaManager.pauseAudio()
                return "Music paused, $addressTitle." to "PAUSED"
            }
            "CLOSE" -> {
                if (windowType == UltronFloatingWindowType.MEDIA_PLAYER) mediaManager.stopAudio()
                if (windowType == UltronFloatingWindowType.VIDEO_PLAYER) mediaManager.pauseVideo()
                closeFloatingWindow(windowType)
                return "Closed ${windowType.title}, $addressTitle." to "CLOSED"
            }
            else -> {
                openFloatingWindow(windowType)
                return "Focused ${windowType.title}, $addressTitle." to "FOCUSED"
            }
        }
    }

    fun generateAiMusic(request: MusicGenerationRequest, autoPlay: Boolean = true) {
        if (request.prompt.isBlank()) return
        openFloatingWindow(UltronFloatingWindowType.AI_MUSIC_STUDIO)
        viewModelScope.launch {
            _musicGenBusy.value = true
            _musicGenStage.value = "Preparing ULTRON AI Music Studio..."
            musicGenerator.generateMusic(request) { stage ->
                _musicGenStage.value = stage
            }.onSuccess { generated ->
                _lastGeneratedMusic.value = generated
                val entity = MediaTrackEntity(
                    id = generated.trackId,
                    title = generated.title,
                    artist = generated.artist,
                    album = "ULTRON Studio",
                    sourceType = "GENERATED",
                    mediaKind = "AUDIO",
                    uriString = generated.uriString,
                    lyrics = generated.lyrics,
                    genre = generated.genre,
                    mood = generated.mood,
                    bpm = generated.bpm,
                    durationMs = generated.durationMs,
                    isSaved = true,
                    playCount = if (autoPlay) 1 else 0,
                    lastPlayedAt = if (autoPlay) System.currentTimeMillis() else 0L
                )
                withContext(Dispatchers.IO) { db.mediaTrackDao().upsert(entity) }
                scanDeviceAndVaultMedia()
                _musicGenStage.value = "${generated.statusNote} • Ready"
                if (autoPlay) {
                    openFloatingWindow(UltronFloatingWindowType.MEDIA_PLAYER)
                    playTrack(entity, listOf(entity) + _localMediaTracks.value.filter { it.mediaKind == "AUDIO" })
                }
                showBanner("Generated \"${generated.title}\" (${generated.genre}, ${generated.bpm} BPM).")
            }.onFailure { err ->
                _musicGenStage.value = "Generation failed: ${err.localizedMessage}"
                showBanner("Music generation failed: ${err.localizedMessage}")
            }
            _musicGenBusy.value = false
        }
    }

    fun playTrack(track: MediaTrackEntity, queue: List<MediaTrackEntity> = listOf(track)) {
        viewModelScope.launch(Dispatchers.IO) {
            val existing = db.mediaTrackDao().getById(track.id)
            val toSave = (existing ?: track).copy(
                playCount = (existing?.playCount ?: track.playCount) + 1,
                lastPlayedAt = System.currentTimeMillis()
            )
            db.mediaTrackDao().upsert(toSave)
        }
        if (track.mediaKind == "VIDEO") {
            openFloatingWindow(UltronFloatingWindowType.VIDEO_PLAYER)
            mediaManager.playLocalVideoTrack(track)
        } else {
            mediaManager.playAudioTrack(track, queue)
        }
    }

    fun searchAndPlayMusic(query: String, keepBackground: Boolean = false) {
        if (!keepBackground) {
            openFloatingWindow(UltronFloatingWindowType.MEDIA_PLAYER)
        }
        viewModelScope.launch {
            _mediaSearchBusy.value = true
            val clean = query.trim().ifBlank { "relaxing instrumental" }
            val localMatches = _localMediaTracks.value.filter {
                it.mediaKind == "AUDIO" && (
                    it.title.contains(clean, true) ||
                        it.artist.contains(clean, true) ||
                        it.genre.contains(clean, true) ||
                        it.mood.contains(clean, true)
                    )
            }
            val onlineRes = mediaCatalog.searchOnlineMusic(clean).getOrDefault(emptyList())
            _onlineMusicResults.value = onlineRes
            val combined = (localMatches + onlineRes).distinctBy { it.uriString }
            _mediaSearchBusy.value = false

            val first = combined.firstOrNull()
            if (first != null) {
                playTrack(first, combined)
                if (keepBackground) {
                    showBanner("Playing \"${first.title}\" in background.")
                }
            } else {
                showBanner("No online or local songs matched \"$clean\". Generate one in AI Music Studio!")
            }
        }
    }

    fun scanDeviceAndVaultMedia() {
        viewModelScope.launch {
            val scanned = mediaCatalog.scanAccessibleLocalMedia(
                vaultFiles = _vaultFiles.value,
                safFiles = _safFiles.value,
                generatedMusicDir = musicGenerator.outputDir
            )
            _localMediaTracks.value = scanned
        }
    }

    fun importMediaUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        importFilesToVault(uris)
        viewModelScope.launch {
            delay(450L)
            scanDeviceAndVaultMedia()
        }
    }

    fun saveActiveTrackToLibrary(): Pair<String, String> {
        val current = audioPlaybackState.value.currentTrack
            ?: return "No track is currently playing to save, sir." to "NO TRACK"
        viewModelScope.launch(Dispatchers.IO) {
            db.mediaTrackDao().upsert(current.copy(isSaved = true))
        }
        showBanner("Saved \"${current.title}\" to Media Library.")
        return "Saved ${current.title} to your ULTRON library, sir." to "SAVED TRACK"
    }

    fun shareGeneratedTrack(track: MediaTrackEntity) {
        runCatching {
            val uri = Uri.parse(track.uriString)
            val shareUri = if (uri.scheme == "file") {
                val f = File(uri.path ?: error("Invalid file path"))
                FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", f)
            } else uri
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "audio/*"
                putExtra(Intent.EXTRA_STREAM, shareUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Export ${track.title}").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(chooser)
        }.onFailure {
            showBanner("Unable to export track: ${it.localizedMessage}")
        }
    }

    fun createPlaylist(name: String, description: String = "") {
        if (name.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            db.playlistDao().insertPlaylist(PlaylistEntity(name = name.trim(), description = description.trim()))
        }
        showBanner("Playlist \"$name\" created.")
    }

    fun addTrackToPlaylist(playlistId: Long, track: MediaTrackEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            db.mediaTrackDao().upsert(track.copy(isSaved = true))
            val existingCount = playlistItems.value.count { it.playlistId == playlistId }
            db.playlistDao().insertItem(
                PlaylistItemEntity(playlistId = playlistId, trackId = track.id, sortOrder = existingCount)
            )
        }
        showBanner("Added \"${track.title}\" to playlist.")
    }

    fun playPlaylist(playlist: PlaylistEntity) {
        viewModelScope.launch {
            val items = playlistItems.value.filter { it.playlistId == playlist.id }.sortedBy { it.sortOrder }
            val libraryMap = (mediaLibraryTracks.value + _localMediaTracks.value).associateBy { it.id }
            val tracks = items.mapNotNull { libraryMap[it.trackId] }
            if (tracks.isEmpty()) {
                showBanner("Playlist \"${playlist.name}\" has no playable tracks yet.")
            } else {
                openFloatingWindow(UltronFloatingWindowType.MEDIA_PLAYER)
                playTrack(tracks.first(), tracks)
            }
        }
    }

    private fun persistTrackProgress(trackId: String, positionMs: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            if (db.mediaTrackDao().getById(trackId) != null) {
                db.mediaTrackDao().updatePlaybackProgress(trackId, positionMs)
            }
        }
    }

    fun searchAndPlayVideo(query: String, openFirst: Boolean = true) {
        openFloatingWindow(UltronFloatingWindowType.VIDEO_PLAYER)
        viewModelScope.launch {
            _mediaSearchBusy.value = true
            mediaCatalog.searchVideos(query).onSuccess { list ->
                _videoSearchResults.value = list
                if (openFirst && list.isNotEmpty()) {
                    mediaManager.playVideoResult(list.first(), list)
                } else if (list.isEmpty()) {
                    showBanner("No videos found for \"$query\".")
                }
            }.onFailure { err ->
                showBanner("Video search error: ${err.localizedMessage}")
            }
            _mediaSearchBusy.value = false
        }
    }

    fun runUniversalSearch(
        query: String,
        forcedIntent: SearchIntentType? = null,
        speakSummary: Boolean = false
    ) {
        if (query.isBlank()) return
        openFloatingWindow(UltronFloatingWindowType.UNIVERSAL_SEARCH)
        viewModelScope.launch {
            _searchBusy.value = true
            val bundle = universalSearch.executeSearch(
                rawQuery = query,
                forcedIntent = forcedIntent,
                localFiles = _vaultFiles.value + _safFiles.value,
                localMedia = (_localMediaTracks.value + mediaLibraryTracks.value).distinctBy { it.uriString },
                installedApps = _installedApps.value
            )
            var finalBundle = bundle
            if (isFirebaseReady(appContext) && (bundle.webHits.isNotEmpty() || bundle.wikiSummary != null)) {
                runCatching {
                    val contextSnippets = buildString {
                        bundle.wikiSummary?.let { appendLine("Wiki: ${it.summary}") }
                        bundle.webHits.take(4).forEachIndexed { idx, h ->
                            appendLine("${idx + 1}. ${h.title} (${h.domain}): ${h.snippet}")
                        }
                    }
                    if (contextSnippets.isNotBlank()) {
                        val s = prefs.current()
                        val aiSummary = withTimeoutOrNull(4_500L) {
                            aiEngine.generateQuickUtility(
                                preferredModel = s.preferredModel,
                                instruction = "Summarize these live search results for the user in 2 concise, spoken sentences in ${s.aiLanguage}. No markdown or emojis.",
                                prompt = "Query: ${bundle.cleanQuery}\n$contextSnippets",
                                agentRole = UltronAgentRole.RESEARCH
                            )
                        }
                        if (!aiSummary.isNullOrBlank()) {
                            finalBundle = bundle.copy(aiVoiceSummary = aiSummary)
                        }
                    }
                }
            }
            _searchBundle.value = finalBundle
            _searchBusy.value = false

            val topUrl = finalBundle.webHits.firstOrNull()?.url
                ?: finalBundle.videoHits.firstOrNull()?.watchUrl
                ?: finalBundle.musicHits.firstOrNull()?.uriString.orEmpty()
            withContext(Dispatchers.IO) {
                db.searchHistoryDao().insert(
                    SearchHistoryEntity(
                        query = finalBundle.cleanQuery,
                        intentKind = finalBundle.intent.name,
                        summary = finalBundle.aiVoiceSummary.take(200),
                        topResultUrl = topUrl
                    )
                )
            }
            if (speakSummary && finalBundle.aiVoiceSummary.isNotBlank()) {
                speakIfAllowed(finalBundle.aiVoiceSummary)
            }
        }
    }

    fun playSearchResultAtIndex(index: Int): Boolean {
        val bundle = _searchBundle.value
        if (bundle != null) {
            when (bundle.intent) {
                SearchIntentType.VIDEO -> {
                    val v = bundle.videoHits.getOrNull(index) ?: return false
                    openFloatingWindow(UltronFloatingWindowType.VIDEO_PLAYER)
                    mediaManager.playVideoResult(v, bundle.videoHits)
                    return true
                }
                SearchIntentType.MUSIC -> {
                    val m = bundle.musicHits.getOrNull(index) ?: return false
                    openFloatingWindow(UltronFloatingWindowType.MEDIA_PLAYER)
                    playTrack(m, bundle.musicHits)
                    return true
                }
                SearchIntentType.APP -> {
                    val app = bundle.appHits.getOrNull(index)
                    if (app != null) {
                        appLauncher.launchPackage(app.packageName)
                        return true
                    }
                }
                SearchIntentType.FILE -> {
                    val file = bundle.fileHits.getOrNull(index)
                    if (file != null) {
                        selectManagedFile(file)
                        navigateUltronScreen("file_manager")
                        return true
                    }
                }
                else -> Unit
            }
            bundle.videoHits.getOrNull(index)?.let { v ->
                openFloatingWindow(UltronFloatingWindowType.VIDEO_PLAYER)
                mediaManager.playVideoResult(v, bundle.videoHits)
                return true
            }
            bundle.webHits.getOrNull(index)?.let { w ->
                openInInternalBrowser(w.url)
                return true
            }
        }
        val vid = _videoSearchResults.value.getOrNull(index)
        if (vid != null) {
            openFloatingWindow(UltronFloatingWindowType.VIDEO_PLAYER)
            mediaManager.playVideoResult(vid, _videoSearchResults.value)
            return true
        }
        val song = _onlineMusicResults.value.getOrNull(index) ?: _localMediaTracks.value.getOrNull(index)
        if (song != null) {
            openFloatingWindow(UltronFloatingWindowType.MEDIA_PLAYER)
            playTrack(song, _onlineMusicResults.value.ifEmpty { _localMediaTracks.value })
            return true
        }
        return false
    }

    // ---- Internal Multi-Tab Web Browser ----

    fun openInInternalBrowser(urlOrQuery: String) {
        val url = BrowserUrlHelper.normalizeInputToUrl(urlOrQuery)
        openFloatingWindow(UltronFloatingWindowType.WEB_BROWSER)
        val activeId = _activeBrowserTabId.value
        val existingTab = _browserTabs.value.firstOrNull { it.id == activeId }
        if (existingTab == null) {
            addBrowserTab(url)
        } else {
            _browserTabs.value = _browserTabs.value.map {
                if (it.id == activeId) it.copy(url = url, isLoading = true) else it
            }
            _browserCommands.tryEmit(BrowserWebCommand.LoadUrl(activeId, url))
        }
    }

    fun addBrowserTab(initialUrl: String = "https://duckduckgo.com") {
        val tab = BrowserTabState(title = "New Tab", url = BrowserUrlHelper.normalizeInputToUrl(initialUrl), isLoading = true)
        _browserTabs.value = _browserTabs.value + tab
        _activeBrowserTabId.value = tab.id
        openFloatingWindow(UltronFloatingWindowType.WEB_BROWSER)
        _browserCommands.tryEmit(BrowserWebCommand.LoadUrl(tab.id, tab.url))
    }

    fun selectBrowserTab(tabId: String) {
        if (_browserTabs.value.any { it.id == tabId }) {
            _activeBrowserTabId.value = tabId
        }
    }

    fun closeBrowserTab(tabId: String) {
        val remaining = _browserTabs.value.filterNot { it.id == tabId }
        if (remaining.isEmpty()) {
            val fresh = BrowserTabState(title = "DuckDuckGo", url = "https://duckduckgo.com")
            _browserTabs.value = listOf(fresh)
            _activeBrowserTabId.value = fresh.id
        } else {
            _browserTabs.value = remaining
            if (_activeBrowserTabId.value == tabId) {
                _activeBrowserTabId.value = remaining.last().id
            }
        }
    }

    fun updateBrowserTabMeta(
        tabId: String,
        title: String? = null,
        url: String? = null,
        isLoading: Boolean? = null,
        progress: Int? = null,
        canGoBack: Boolean? = null,
        canGoForward: Boolean? = null
    ) {
        _browserTabs.value = _browserTabs.value.map { tab ->
            if (tab.id != tabId) tab
            else tab.copy(
                title = title?.takeIf { it.isNotBlank() } ?: tab.title,
                url = url?.takeIf { it.isNotBlank() } ?: tab.url,
                isLoading = isLoading ?: tab.isLoading,
                progress = progress ?: tab.progress,
                canGoBack = canGoBack ?: tab.canGoBack,
                canGoForward = canGoForward ?: tab.canGoForward
            )
        }
    }

    fun sendBrowserCommand(command: BrowserWebCommand) {
        _browserCommands.tryEmit(command)
    }

    fun recordBrowserVisit(title: String, url: String) {
        if (url.isBlank() || url == "about:blank") return
        viewModelScope.launch(Dispatchers.IO) {
            db.browserDao().insertHistory(
                BrowserHistoryEntity(title = title.ifBlank { url }, url = url)
            )
        }
    }

    fun toggleBookmarkCurrentPage() {
        val tab = _browserTabs.value.firstOrNull { it.id == _activeBrowserTabId.value } ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val existing = browserBookmarks.value.firstOrNull { it.url == tab.url }
            if (existing != null) {
                db.browserDao().deleteBookmark(existing)
                showBanner("Removed bookmark.")
            } else {
                db.browserDao().insertBookmark(BrowserBookmarkEntity(title = tab.title.ifBlank { tab.url }, url = tab.url))
                showBanner("Bookmarked ${tab.title}.")
            }
        }
    }

    fun clearBrowserHistory() {
        viewModelScope.launch(Dispatchers.IO) { db.browserDao().clearHistory() }
        showBanner("Browser history cleared.")
    }

    fun clearSearchHistory() {
        viewModelScope.launch(Dispatchers.IO) { db.searchHistoryDao().clearAll() }
        showBanner("Search history cleared.")
    }

    fun startBrowserDownload(
        url: String,
        userAgent: String,
        contentDisposition: String,
        mimeType: String
    ) {
        runCatching {
            val filename = URLUtil.guessFileName(url, contentDisposition, mimeType)
            val request = DownloadManager.Request(Uri.parse(url)).apply {
                if (userAgent.isNotBlank()) addRequestHeader("User-Agent", userAgent)
                setTitle(filename)
                setDescription("Downloaded via ULTRON Browser")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, filename)
            }
            val dm = appContext.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            dm.enqueue(request)
            showBanner("Downloading $filename...")
        }.onFailure {
            showBanner("Download unavailable: ${it.localizedMessage}")
        }
    }

    override fun onCleared() {
        deviceController.stopSensors()
        voiceEngine.release()
        mediaManager.release()
        if (powerReceiverRegistered) {
            runCatching { appContext.unregisterReceiver(powerReceiver) }
        }
        super.onCleared()
    }
}
