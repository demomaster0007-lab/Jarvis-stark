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
import com.example.data.local.ExpenseEntity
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
import com.example.engine.GeminiTtsEngine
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
import com.example.engine.UltronAssistantRoleHelper
import com.example.engine.UltronAutoReplyEngine
import com.example.engine.UltronCalcEngine
import com.example.engine.UltronDocExportEngine
import com.example.engine.UltronDocSummaryEngine
import com.example.engine.UltronExpenseEngine
import com.example.data.local.UsageEventEntity
import com.example.engine.DeepResearchCardCodec
import com.example.engine.DeepResearchReport
import com.example.engine.FactCheckCardCodec
import com.example.engine.LiveTranslateState
import com.example.engine.OfflineLocalQuery
import com.example.engine.RoutineSuggestion
import com.example.engine.SmartReplyPrompt
import com.example.engine.UltronDailyJournalEngine
import com.example.engine.UltronDeepResearchEngine
import com.example.engine.UltronFactCheckEngine
import com.example.engine.UltronLiveTranslateEngine
import com.example.engine.UltronOfflineEngine
import com.example.engine.UltronProactiveBriefEngine
import com.example.engine.UltronRecurringReminderEngine
import com.example.engine.UltronRoutineLearnEngine
import com.example.engine.UltronSmartReplyEngine
import com.example.engine.UltronTopicTrackerEngine
import com.example.data.local.GroceryItemEntity
import com.example.data.local.SocialPostEntity
import com.example.engine.JarvisTools
import com.example.engine.SocialIntentMatch
import com.example.engine.SocialPlatform
import com.example.engine.SocialPostOption
import com.example.engine.SocialPostingFlowState
import com.example.engine.SocialProfile
import com.example.engine.SocialSessionState
import com.example.engine.SocialSubAction
import com.example.engine.ActionRiskTier
import com.example.engine.SafetyActionClass
import com.example.engine.SafetyRuleState
import com.example.engine.UltronQuickToolsEngine
import com.example.engine.UltronSmartSafetyEngine
import com.example.engine.UltronSocialManagerEngine
import com.example.engine.VoiceConfirmDecision
import com.example.engine.WebSearchCardCodec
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import com.example.data.local.VirtualDesktopEntity
import com.example.data.local.DesktopItemEntity
import com.example.data.local.DesktopWidgetEntity
import com.example.engine.UltronDesktopEngine
import com.example.engine.DesktopWidgetType
import com.example.engine.DesktopShortcutAction
import com.example.engine.ShortcutBinding
import com.example.engine.ExternalDisplayInfo
import com.example.engine.DesktopClipboardBuffer
import com.example.engine.SafRootEntry
import com.example.engine.StorageVolumeInfo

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
import com.example.ui.theme.ThemeCategory
import com.example.ui.theme.UltronThemeLibrary
import com.example.ui.theme.UltronThemeSpec
import com.example.engine.ManagedFileItem
import com.example.engine.MediaCatalogEngine
import com.example.engine.MultiAgentOrchestrator
import com.example.engine.MusicGenerationRequest
import com.example.engine.NetworkDiagnosticResult
import com.example.engine.PdfPreviewData
import com.example.engine.AuditLogEntry
import com.example.engine.BrainContextSnapshot
import com.example.engine.InputSource
import com.example.engine.ReasoningStage
import com.example.engine.SearchIntentType
import com.example.engine.UltronActionAuditLog
import com.example.engine.UltronAgentRole
import com.example.engine.UltronContextResolver
import com.example.engine.UltronFeedbackStore
import com.example.engine.UltronFloatingWindowState
import com.example.engine.UltronFloatingWindowType
import com.example.engine.UltronInputManager
import com.example.engine.UltronMediaPlayerManager
import com.example.engine.UltronReasoningPromptBuilder
import com.example.engine.UltronRiskEvaluator
import com.example.engine.UltronTaskExecutionController
import com.example.engine.AppCompatRecord
import com.example.engine.ArcReactorConfig
import com.example.engine.DeviceFreeformCapabilities
import com.example.engine.FreeformCompatibilityStore
import com.example.engine.UltronTaskSessionState
import com.example.engine.UniversalSearchBundle
import com.example.engine.UniversalSearchEngine
import com.example.engine.VideoPlaybackUiState
import com.example.engine.VideoSearchResult
import com.example.service.UltronFloatingAvatarService
import com.example.service.ScreenSnapshot
import com.example.service.UltronAccessibilityService
import com.example.service.WakeEvent
import android.app.DownloadManager
import android.net.Uri
import android.os.Environment
import android.webkit.URLUtil
import androidx.core.content.FileProvider
import java.io.File
import com.example.data.local.AutomationLogEntity
import com.example.data.local.ClipboardSnippetEntity
import com.example.data.local.KnowledgeItemEntity
import com.example.data.local.ResearchEntryEntity
import com.example.engine.ApiProbeResult
import com.example.engine.AutomationConditionEvaluator
import com.example.engine.EqualizerState
import com.example.engine.ResultSortMode
import com.example.engine.SubtitleCue
import com.example.data.local.OAuthConnectionEntity
import com.example.engine.MemorySaveOutcome
import com.example.engine.SecondaryAiProviderConfig
import com.example.engine.SystemBridgeReport
import com.example.engine.UltronApiIntegrationHub
import com.example.engine.UltronAutonomousAgentLoop
import com.example.engine.UltronAutonomousMissionEngine
import com.example.engine.AutonomousMissionSnapshot
import com.example.engine.MissionPhase
import com.example.engine.UltronMemoryEngine
import com.example.engine.UltronOperatingMode
import com.example.engine.UltronSecretSanitizer
import com.example.engine.UltronSecureVault
import com.example.engine.UltronPhoneControlEngine
import com.example.engine.MissingPermissionEntry
import kotlinx.coroutines.Job
import java.util.UUID

private const val TAG = "JarvisViewModel"

sealed interface PendingSensitiveAction {
    data class SendSms(val recipient: String, val body: String) : PendingSensitiveAction
    data class DialCall(val target: String) : PendingSensitiveAction
    data class OpenWhatsAppDraft(val target: String, val message: String) : PendingSensitiveAction
    data class SendWhatsApp(val target: String, val message: String) : PendingSensitiveAction
    data class DraftEmail(val recipient: String, val subject: String, val body: String) : PendingSensitiveAction
    data class SendGmail(val recipient: String, val subject: String, val body: String) : PendingSensitiveAction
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
    val mouthOpenLevel: StateFlow<Float> = voiceEngine.mouthOpenLevel
    val visemeShape: StateFlow<String> = voiceEngine.visemeShape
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

    private val _routineSuggestion = MutableStateFlow<RoutineSuggestion?>(null)
    val routineSuggestion: StateFlow<RoutineSuggestion?> = _routineSuggestion.asStateFlow()

    private val _smartReplyPrompt = MutableStateFlow<SmartReplyPrompt?>(null)
    val smartReplyPrompt: StateFlow<SmartReplyPrompt?> = _smartReplyPrompt.asStateFlow()

    private val _liveTranslateState = MutableStateFlow(LiveTranslateState())
    val liveTranslateState: StateFlow<LiveTranslateState> = _liveTranslateState.asStateFlow()

    val socialPosts: StateFlow<List<SocialPostEntity>> = db.socialPostDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val groceryItems: StateFlow<List<GroceryItemEntity>> = db.groceryItemDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _socialSession = MutableStateFlow(SocialSessionState())
    val socialSession: StateFlow<SocialSessionState> = _socialSession.asStateFlow()

    private val _socialPostingFlow = MutableStateFlow(SocialPostingFlowState())
    val socialPostingFlow: StateFlow<SocialPostingFlowState> = _socialPostingFlow.asStateFlow()

    private val _pendingChatDraft = MutableStateFlow<String?>(null)
    val pendingChatDraft: StateFlow<String?> = _pendingChatDraft.asStateFlow()

    private var pendingSocialMatchAfterProfile: SocialIntentMatch? = null
    private var voiceConfirmRetryCount: Int = 0
    private var lastSensitiveActionClass: SafetyActionClass? = null
    private var lastUndoLabel: String? = null
    private var lastUndoCallback: (suspend () -> String)? = null

    val fileHistory: StateFlow<List<FileHistoryEntity>> = db.fileHistoryDao().observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val diagnosticEvents: StateFlow<List<DiagnosticEventEntity>> = db.diagnosticEventDao().observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customCommands: StateFlow<List<CustomCommandEntity>> = db.customCommandDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val knowledgeItems: StateFlow<List<KnowledgeItemEntity>> = db.knowledgeItemDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val clipboardSnippets: StateFlow<List<ClipboardSnippetEntity>> = db.clipboardSnippetDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val automationLogs: StateFlow<List<AutomationLogEntity>> = db.automationLogDao().observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val researchEntries: StateFlow<List<ResearchEntryEntity>> = db.researchEntryDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val virtualDesktops: StateFlow<List<VirtualDesktopEntity>> = db.virtualDesktopDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val desktopItems: StateFlow<List<DesktopItemEntity>> = db.desktopItemDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val desktopWidgets: StateFlow<List<DesktopWidgetEntity>> = db.desktopWidgetDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeDesktopId = MutableStateFlow(1L)
    val activeDesktopId: StateFlow<Long> = _activeDesktopId.asStateFlow()

    private val _desktopClipboard = MutableStateFlow<DesktopClipboardBuffer?>(null)
    val desktopClipboard: StateFlow<DesktopClipboardBuffer?> = _desktopClipboard.asStateFlow()

    val shortcutBindings: StateFlow<List<ShortcutBinding>> = settings
        .map { UltronDesktopEngine.loadShortcutBindings(it.keyboardShortcutsJson) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UltronDesktopEngine.loadShortcutBindings(""))

    private val _connectedDisplays = MutableStateFlow<List<ExternalDisplayInfo>>(emptyList())
    val connectedDisplays: StateFlow<List<ExternalDisplayInfo>> = _connectedDisplays.asStateFlow()

    private val _storageVolumes = MutableStateFlow<List<StorageVolumeInfo>>(emptyList())
    val storageVolumes: StateFlow<List<StorageVolumeInfo>> = _storageVolumes.asStateFlow()

    val safRoots: StateFlow<List<SafRootEntry>> = settings
        .map { FileManagerEngine.deserializeSafRoots(it.safRootsJson) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _extendedDisplayEnabled = MutableStateFlow(false)
    val extendedDisplayEnabled: StateFlow<Boolean> = _extendedDisplayEnabled.asStateFlow()

    private val _extendedDisplayTargetId = MutableStateFlow<Int?>(null)
    val extendedDisplayTargetId: StateFlow<Int?> = _extendedDisplayTargetId.asStateFlow()

    val equalizerState: StateFlow<EqualizerState> = mediaManager.equalizerState
    val audioSessionId: StateFlow<Int> = mediaManager.audioSessionId

    private val expansion = UltronExpansionDelegate(
        appContext = appContext,
        db = db,
        prefs = prefs,
        aiEngine = aiEngine,
        devEngine = devEngine,
        fileEngine = fileEngine,
        mediaManager = mediaManager,
        scope = viewModelScope,
        showBanner = ::showBanner,
        navigateScreen = ::navigateUltronScreen,
        sendChat = ::sendUserMessage,
        importFiles = ::importFilesToVault,
        refreshVault = ::refreshVaultFiles,
        scanMedia = ::scanDeviceAndVaultMedia
    )

    val sharedIncomingBitmap: StateFlow<Bitmap?> = expansion.sharedIncomingBitmap
    val sharedIncomingText: StateFlow<String> = expansion.sharedIncomingText
    val creativeBusy: StateFlow<Boolean> = expansion.creativeBusy
    val creativeTextOutput: StateFlow<String> = expansion.creativeTextOutput
    val creativeImageState: StateFlow<CreativeImageState> = expansion.creativeImageState
    val commBusy: StateFlow<Boolean> = expansion.commBusy
    val commOutput: StateFlow<String> = expansion.commOutput
    val commRiskReport: StateFlow<String?> = expansion.commRiskReport
    val isRecordingAudio: StateFlow<Boolean> = expansion.isRecordingAudio
    val recordAmplitude: StateFlow<Float> = expansion.recordAmplitude
    val loadedSubtitles: StateFlow<List<SubtitleCue>> = expansion.loadedSubtitles
    val apiProbeBusy: StateFlow<Boolean> = expansion.apiProbeBusy
    val apiProbeResult: StateFlow<ApiProbeResult?> = expansion.apiProbeResult
    val knowledgeAiBusy: StateFlow<Boolean> = expansion.knowledgeAiBusy
    val oauthConnections: StateFlow<List<OAuthConnectionEntity>> = expansion.oauthConnections
    val systemBridgeReport: StateFlow<SystemBridgeReport> = expansion.systemBridgeReport
    val oauthBusy: StateFlow<Boolean> = expansion.oauthBusy
    val lastApiOutput: StateFlow<String> = expansion.lastApiOutput
    val secureVault: UltronSecureVault get() = expansion.secureVault
    val apiHub: UltronApiIntegrationHub get() = expansion.apiHub
    val knowledgeAiOutput: StateFlow<String> = expansion.knowledgeAiOutput
    val researchBusy: StateFlow<Boolean> = expansion.researchBusy
    val researchCompareText: StateFlow<String> = expansion.researchCompareText
    val commandPaletteVisible: StateFlow<Boolean> = expansion.commandPaletteVisible
    val activeWorkspaceIndex: StateFlow<Int> = expansion.activeWorkspaceIndex

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _isThinking = MutableStateFlow(false)
    val isThinking: StateFlow<Boolean> = _isThinking.asStateFlow()

    private val _activeAgent = MutableStateFlow(UltronAgentRole.MAIN)
    val activeAgent: StateFlow<UltronAgentRole> = _activeAgent.asStateFlow()

    private val taskController = UltronTaskExecutionController()
    private val feedbackStore = UltronFeedbackStore(appContext)
    private val actionAuditLogStore = UltronActionAuditLog()

    private val freeformCompatStore = FreeformCompatibilityStore(appContext)
    private val _freeformCompatRecords = MutableStateFlow(freeformCompatStore.loadAll())
    val freeformCompatRecords: StateFlow<Map<String, AppCompatRecord>> = _freeformCompatRecords.asStateFlow()

    private val _deviceFreeformCaps = MutableStateFlow(FreeformWindowHelper.inspectCapabilities(appContext))
    val deviceFreeformCaps: StateFlow<DeviceFreeformCapabilities> = _deviceFreeformCaps.asStateFlow()

    private val _reasoningState = MutableStateFlow(UltronTaskSessionState())
    val reasoningState: StateFlow<UltronTaskSessionState> = _reasoningState.asStateFlow()

    private val _activeMission = MutableStateFlow(AutonomousMissionSnapshot())
    val activeMission: StateFlow<AutonomousMissionSnapshot> = _activeMission.asStateFlow()
    private var activeMissionJob: Job? = null

    val actionAuditLog: StateFlow<List<AuditLogEntry>> = actionAuditLogStore.entries

    private val _learningEnabled = MutableStateFlow(feedbackStore.isLearningEnabled())
    val learningEnabled: StateFlow<Boolean> = _learningEnabled.asStateFlow()

    private val _learnedCorrections = MutableStateFlow(feedbackStore.getCorrections())
    val learnedCorrections: StateFlow<List<String>> = _learnedCorrections.asStateFlow()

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

    private val _pendingPermissionPrompt = MutableStateFlow<Pair<String, String>?>(null)
    val pendingPermissionPrompt: StateFlow<Pair<String, String>?> = _pendingPermissionPrompt.asStateFlow()

    private val _quickFallbackOptions = MutableStateFlow<List<String>>(emptyList())
    val quickFallbackOptions: StateFlow<List<String>> = _quickFallbackOptions.asStateFlow()

    private val _missingPermissions = MutableStateFlow<List<MissingPermissionEntry>>(emptyList())
    val missingPermissions: StateFlow<List<MissingPermissionEntry>> = _missingPermissions.asStateFlow()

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
        refreshStorageVolumes()
        refreshExternalDisplays()
        initDatabaseAndSession()
        observeNotificationAlerts()
        observeWakeEventsAndBargeIn()
        registerPowerReceiver()
        startTelemetryTicker()
    }

    private fun initDatabaseAndSession() {
        viewModelScope.launch {
            UltronDesktopEngine.ensureSeeded(db)
            val firstDesktop = db.virtualDesktopDao().getAllSnapshot().firstOrNull()
            if (firstDesktop != null) {
                _activeDesktopId.value = firstDesktop.id
            }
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
        UltronProactiveBriefEngine.syncSchedule(appContext, s.proactiveEnabled)
        UltronRoutineLearnEngine.scheduleWeekly(appContext)
        _routineSuggestion.value = UltronRoutineLearnEngine.loadPendingSuggestion(appContext)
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
        viewModelScope.launch {
            JarvisNotificationListenerService.smartReplyPrompts.collect { prompt ->
                _smartReplyPrompt.value = prompt
            }
        }
    }

    fun acceptRoutineSuggestion() {
        val suggestion = _routineSuggestion.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val rule = UltronRoutineLearnEngine.toAutomationRule(suggestion)
            db.automationDao().insert(rule)
            UltronRoutineLearnEngine.savePendingSuggestion(appContext, null)
            _routineSuggestion.value = null
            showBanner("Automation created: ${rule.name}")
        }
    }

    fun dismissRoutineSuggestion() {
        UltronRoutineLearnEngine.savePendingSuggestion(appContext, null)
        _routineSuggestion.value = null
    }

    fun runRoutineAnalysisNow() {
        viewModelScope.launch(Dispatchers.IO) {
            val events = db.usageEventDao().getRecentSnapshot(500)
            val suggestion = UltronRoutineLearnEngine.analyzeWeeklyPatterns(events)
            UltronRoutineLearnEngine.savePendingSuggestion(appContext, suggestion)
            _routineSuggestion.value = suggestion
            showBanner(if (suggestion != null) "Routine pattern detected." else "Not enough weekly history yet.")
        }
    }

    fun openSmartReplyDraft(replyText: String) {
        val prompt = _smartReplyPrompt.value ?: return
        viewModelScope.launch {
            UltronSmartReplyEngine.openReplyDraft(appContext, prompt.packageName, prompt.sender, replyText)
                .onSuccess { msg ->
                    _smartReplyPrompt.value = null
                    showBanner(msg)
                }
                .onFailure { err ->
                    showBanner(UltronPhoneControlEngine.formatFailure(err.localizedMessage ?: "Draft open failed"))
                }
        }
    }

    fun dismissSmartReplyPrompt() {
        _smartReplyPrompt.value = null
    }

    fun cycleLiveTranslatePair() {
        _liveTranslateState.value = UltronLiveTranslateEngine.cycleLanguagePair(_liveTranslateState.value)
    }

    fun swapLiveTranslateDirection() {
        _liveTranslateState.value = UltronLiveTranslateEngine.swapDirection(_liveTranslateState.value)
    }

    fun stopLiveTranslate() {
        _liveTranslateState.value = _liveTranslateState.value.copy(isActive = false)
        showBanner("Live Translate stopped.")
    }

    fun submitLiveTranslateTurn(rawText: String) {
        val clean = rawText.trim()
        if (clean.isBlank()) return
        val state = _liveTranslateState.value
        val src = if (state.nextSpeakerIsA) state.langA else state.langB
        val dst = if (state.nextSpeakerIsA) state.langB else state.langA
        viewModelScope.launch {
            val s = prefs.current()
            val translated = aiEngine.translateShortTurn(clean, src, dst, s.preferredModel)
            _liveTranslateState.value = UltronLiveTranslateEngine.appendTurn(_liveTranslateState.value, clean, translated)
            val convId = _activeConversationId.value
            if (convId != null) {
                val srcName = UltronLiveTranslateEngine.languageDisplayName(src)
                val dstName = UltronLiveTranslateEngine.languageDisplayName(dst)
                db.messageDao().insert(
                    MessageEntity(
                        conversationId = convId,
                        role = "model",
                        content = "[$srcName -> $dstName]\n$clean\n=> $translated",
                        actionBadge = "LIVE_TRANSLATE"
                    )
                )
            }
            voiceEngine.speak(
                text = translated,
                languageTag = UltronLiveTranslateEngine.ttsLocaleTag(dst),
                preferredVoiceName = s.selectedVoiceName,
                speed = s.speechSpeed,
                pitch = s.speechPitch,
                volume = s.voiceVolume
            )
        }
    }

    fun exportDeepResearchPdf(report: DeepResearchReport) {
        viewModelScope.launch(Dispatchers.IO) {
            val spec = UltronDocExportEngine.parsePayload("PDF::${report.topic.take(40)}").getOrThrow()
            UltronDocExportEngine.exportAndShare(appContext, spec, report.toPlainText(), openShareSheet = true)
                .onSuccess { res ->
                    showBanner("Saved PDF (${res.byteSize} bytes) to ${res.savedLocation}")
                }
                .onFailure { err ->
                    showBanner(UltronPhoneControlEngine.formatFailure(err.localizedMessage ?: "PDF export failed"))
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

    fun pauseActiveTask() {
        if (!_reasoningState.value.isActive) return
        taskController.pause()
        _reasoningState.value = _reasoningState.value.copy(
            stage = ReasoningStage.PAUSED,
            isPaused = true,
            progressSummary = "Paused by user. Tap Resume to continue or Stop to cancel.",
            lastUpdatedMs = System.currentTimeMillis()
        )
        showBanner("Task paused.")
    }

    fun resumeActiveTask() {
        if (!_reasoningState.value.isPaused) return
        taskController.resume()
        _reasoningState.value = _reasoningState.value.copy(
            stage = ReasoningStage.EXECUTING,
            isPaused = false,
            progressSummary = "Resuming task execution...",
            lastUpdatedMs = System.currentTimeMillis()
        )
        showBanner("Task resumed.")
    }

    fun setLearningEnabled(enabled: Boolean) {
        feedbackStore.setLearningEnabled(enabled)
        _learningEnabled.value = enabled
        showBanner(if (enabled) "Explicit feedback learning enabled." else "Feedback learning paused.")
    }

    fun recordUserCorrection(note: String) {
        feedbackStore.recordCorrection(note)
        _learnedCorrections.value = feedbackStore.getCorrections()
        if (_learningEnabled.value) {
            showBanner("Preference correction saved.")
        }
    }

    fun clearLearnedCorrections() {
        feedbackStore.clearAll()
        _learnedCorrections.value = emptyList()
        showBanner("Cleared learned corrections.")
    }

    fun clearActionAuditLog() {
        actionAuditLogStore.clear()
        showBanner("Action audit log cleared.")
    }

    private fun buildBrainContextSnapshot(): BrainContextSnapshot {
        val activeWin = _floatingWindows.value.values
            .filter { !it.isMinimized }
            .maxByOrNull { it.zOrder }
            ?.type
        val audio = audioPlaybackState.value
        val video = videoPlaybackState.value
        val ctx = _executionContext.value
        return BrainContextSnapshot(
            activeWindow = activeWin,
            openWindowCount = _floatingWindows.value.size,
            isAudioPlaying = audio.isPlaying,
            currentTrackTitle = audio.currentTrack?.title ?: video.currentVideo?.title.orEmpty(),
            isVideoPlaying = video.isPlaying,
            selectedFileName = _selectedManagedFile.value?.name.orEmpty(),
            lastOpenedApp = ctx.lastOpenedAppName,
            lastSearchQuery = ctx.lastSearchQuery,
            isOnline = deviceController.telemetry.value.isOnline
        )
    }

    fun cancelOngoingTask(spokenFeedback: Boolean = true) {
        taskController.cancel()
        activeExecutionJob?.cancel()
        activeExecutionJob = null
        _isThinking.value = false
        _streamingReply.value = ""
        val prevAgent = _activeAgent.value
        _reasoningState.value = _reasoningState.value.copy(
            stage = ReasoningStage.CANCELLED,
            isPaused = false,
            isCancellable = false,
            progressSummary = "Cancelled by user.",
            lastUpdatedMs = System.currentTimeMillis()
        )
        actionAuditLogStore.record(ReasoningStage.CANCELLED, prevAgent, "Task cancelled by user", verified = true)
        voiceEngine.stopSpeaking()
        voiceEngine.stopListening()
        showBanner("Ongoing task cancelled.")
        if (spokenFeedback) {
            speakIfAllowed("Task cancelled, ${settings.value.preferredAddressTitle}.")
        }
        JarvisAssistantService.resumeAfterCommand(appContext)
    }

    /**
     * Global "ULTRON STOP" emergency kill-switch: immediately halts active AI reasoning,
     * autonomous screen missions, voice capture, speech synthesis, media playback, and wake standby.
     */
    fun executeEmergencyStop(spokenFeedback: Boolean = false) {
        taskController.cancel()
        activeExecutionJob?.cancel()
        activeExecutionJob = null
        activeMissionJob?.cancel()
        activeMissionJob = null
        _isThinking.value = false
        _streamingReply.value = ""
        _pendingAction.value = null
        voiceEngine.stopSpeaking()
        voiceEngine.stopListening()
        mediaManager.stopAudio()
        mediaManager.stopVideo()
        JarvisAssistantService.stop(appContext)
        _reasoningState.value = _reasoningState.value.copy(
            stage = ReasoningStage.CANCELLED,
            isPaused = false,
            isCancellable = false,
            progressSummary = "EMERGENCY STOP activated — all active operations halted.",
            lastUpdatedMs = System.currentTimeMillis()
        )
        _activeMission.value = _activeMission.value.copy(
            phase = MissionPhase.STOPPED,
            isRunning = false,
            summary = "Emergency Stop triggered (ULTRON STOP). All tasks, voice & media halted.",
            updatedAtMs = System.currentTimeMillis()
        )
        actionAuditLogStore.record(ReasoningStage.CANCELLED, UltronAgentRole.MAIN, "EMERGENCY STOP executed", verified = true)
        showBanner("ULTRON STOP: All active tasks, voice & media halted.")
        if (spokenFeedback) {
            speakIfAllowed("Emergency stop complete. All operations halted.")
        }
    }

    fun dismissMissionCard() {
        if (!_activeMission.value.isRunning) {
            _activeMission.value = AutonomousMissionSnapshot()
        }
    }

    fun organizeDownloadsMission(): Job = viewModelScope.launch {
        val safLinked = !_safFolderUri.value.isNullOrBlank()
        val result = UltronAutonomousMissionEngine.executeOrganizeDownloads(
            vaultDir = fileEngine.vaultDir,
            safRootLinked = safLinked,
            taskLogDao = db.taskLogDao(),
            onMissionUpdate = { _activeMission.value = it }
        )
        refreshVaultFiles()
        showBanner(result.reportText)
    }

    fun runSpamAuditMission(): Job = viewModelScope.launch {
        val result = UltronAutonomousMissionEngine.executeSpamAudit(
            notificationDao = db.notificationLogDao(),
            onMissionUpdate = { _activeMission.value = it }
        )
        showBanner("Spam audit: ${result.spamItems.size} spam, ${result.highRiskItems.size} high-risk.")
    }

    fun prepareVideoUploadMission(targetApp: String = "Instagram", videoQuery: String = ""): Job = viewModelScope.launch {
        val safList = _safFolderUri.value?.let { listOf(Uri.parse(it)) } ?: emptyList()
        val model = prefs.current().preferredModel
        val result = UltronAutonomousMissionEngine.executePrepareVideoUpload(
            context = appContext,
            fileManager = fileEngine,
            safGrantedTreeUris = safList,
            targetAppName = targetApp,
            videoQuery = videoQuery,
            generateCaptionAndTags = { name, size, app ->
                aiEngine.generateVideoUploadMetadata(name, size, app, preferredModel = model)
            },
            onMissionUpdate = { _activeMission.value = it }
        )
        showBanner(if (result.success) "Video upload ready for ${result.targetApp} — review before posting." else result.reportText)
    }

    fun draftWhatsAppReplyMission(hint: String = ""): Job = viewModelScope.launch {
        val recent = withContext(Dispatchers.IO) { db.notificationLogDao().getRecentSnapshot() }
        val msgNotif = recent.firstOrNull { n ->
            n.packageName.contains("whatsapp", true) || n.appLabel.contains("whatsapp", true) || n.category == "MESSAGE"
        }
        val contextLine = if (msgNotif != null) {
            "Latest message from ${msgNotif.sender} (${msgNotif.appLabel}): \"${msgNotif.message}\""
        } else {
            "No recent WhatsApp notification found in log. User context: $hint"
        }
        val model = prefs.current().preferredModel
        val draft = runCatching {
            aiEngine.generateQuickUtility(
                preferredModel = model,
                instruction = "Draft ONE polite, natural, short reply with no quotes and no extra explanation. Match the user's language (English, Bengali, or Hindi).",
                prompt = "$contextLine\nExtra instruction: $hint"
            )
        }.getOrElse { "Thanks for your message! I'll get back to you shortly." }.trim()
        runCatching {
            val cm = appContext.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
            cm?.setPrimaryClip(android.content.ClipData.newPlainText("ULTRON Reply Draft", draft))
        }
        val opened = appLauncher.launchByNaturalName("whatsapp").first
        _activeMission.value = AutonomousMissionSnapshot(
            missionId = "wa_${UUID.randomUUID().toString().take(8)}",
            goal = "Prepare WhatsApp Reply Draft",
            phase = MissionPhase.NEEDS_APPROVAL,
            isRunning = false,
            steps = listOf(
                com.example.engine.AutonomousMissionStep(1, MissionPhase.ANALYSE, "Read latest message", msgNotif?.sender ?: "No stored alert", "SUCCESS"),
                com.example.engine.AutonomousMissionStep(2, MissionPhase.PLAN, "Draft reply", draft.take(80), "SUCCESS"),
                com.example.engine.AutonomousMissionStep(3, MissionPhase.EXECUTE, "Copy & open WhatsApp", if (opened) "Copied; stopped before sending" else "Copied to clipboard", if (opened) "SUCCESS" else "BLOCKED")
            ),
            summary = "Reply draft copied (NOT sent automatically): \"$draft\"",
            preparedDraftText = draft,
            updatedAtMs = System.currentTimeMillis()
        )
        showBanner("Reply draft copied — review & send manually in WhatsApp.")
    }

    fun runAutonomousScreenMission(targetApp: String, goal: String) {
        activeMissionJob?.cancel()
        taskController.reset()
        activeMissionJob = viewModelScope.launch {
            val model = prefs.current().preferredModel
            val report = UltronAutonomousMissionEngine.executeAutonomousUiMission(
                goal = goal,
                targetAppName = targetApp,
                appLauncher = appLauncher,
                taskController = taskController,
                taskLogDao = db.taskLogDao(),
                decideNextAction = { g, step, screenReport, hist ->
                    aiEngine.chooseNextScreenAction(g, step, screenReport, hist, preferredModel = model)
                },
                onMissionUpdate = { _activeMission.value = it }
            )
            actionAuditLogStore.record(
                if (report.overallSuccess) ReasoningStage.COMPLETED else ReasoningStage.FAILED,
                UltronAgentRole.APP_CONTROL,
                "Screen mission: ${report.finalSummary}",
                verified = report.overallSuccess
            )
            showBanner(report.finalSummary)
            speakIfAllowed(report.finalSummary)
        }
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

        // Always allow immediate emergency stop / voice cancellation even while an ongoing task is active
        if (UltronAutonomousMissionEngine.isEmergencyStopCommand(text)) {
            executeEmergencyStop(spokenFeedback = false)
            return
        }
        val parsedPreCheck = AutonomousCommandParser.parse(text)
        if (parsedPreCheck is LocalNativeCommand.CancelActiveTask) {
            cancelOngoingTask(spokenFeedback = forceSpeak)
            return
        }
        if (parsedPreCheck is LocalNativeCommand.StopVoiceOutput) {
            stopSpeaking()
            return
        }
        val currentVoiceSettings = settings.value
        if (forceSpeak && JarvisTools.isInterruptWord(text, currentVoiceSettings.interruptWordsCsv)) {
            stopSpeaking()
            return
        }
        // Voice-only confirmation for a pending risky action (no tap required)
        val activePending = _pendingAction.value
        if (activePending != null) {
            when (UltronSmartSafetyEngine.parseVoiceConfirmDecision(text)) {
                VoiceConfirmDecision.CONFIRM -> {
                    voiceConfirmRetryCount = 0
                    confirmPendingAction()
                    return
                }
                VoiceConfirmDecision.CANCEL -> {
                    voiceConfirmRetryCount = 0
                    dismissPendingAction()
                    speakBriefLine("Understood, Sir — cancelled.")
                    return
                }
                VoiceConfirmDecision.UNCLEAR -> {
                    if (forceSpeak && voiceConfirmRetryCount < 1) {
                        voiceConfirmRetryCount++
                        speakBriefLine("Sorry Sir, didn't catch that — say haan to proceed or na to cancel.")
                        return
                    } else if (forceSpeak) {
                        voiceConfirmRetryCount = 0
                        dismissPendingAction()
                        speakBriefLine("Unclear reply, Sir — cancelled to keep things safe.")
                        return
                    }
                }
            }
        }
        // Remember user's "ei niyom mone rakho" / "ar jiggesh koro na" rule
        if (UltronSmartSafetyEngine.isRememberAlwaysAllowCommand(text)) {
            val cls = lastSensitiveActionClass
            if (cls != null && !cls.alwaysRequiresConfirm) {
                val updated = UltronSmartSafetyEngine.markAlwaysAllow(
                    SafetyRuleState.fromJson(currentVoiceSettings.smartSafetyRulesJson),
                    cls
                )
                updateSettings { it.copy(smartSafetyRulesJson = updated.toJson()) }
                val msg = "Noted, Sir — I'll do ${cls.displayLabel} directly next time without asking."
                showBanner(msg)
                viewModelScope.launch { insertSocialChatMessage("model", msg, "SMART_RULE") }
                speakBriefLine(msg)
                return
            }
        }
        // Undo last reversible action
        if (UltronSmartSafetyEngine.isUndoCommand(text)) {
            val undoFn = lastUndoCallback
            if (undoFn != null) {
                val label = lastUndoLabel ?: "last change"
                lastUndoCallback = null
                lastUndoLabel = null
                viewModelScope.launch {
                    val res = undoFn()
                    val msg = "Undone, Sir — $res ($label)."
                    showBanner(msg)
                    insertSocialChatMessage("model", msg, "UNDO")
                    speakBriefLine(msg)
                }
                return
            }
        }
        if (_socialSession.value.awaitingProfile) {
            handleSocialProfileReply(text, forceSpeak)
            return
        }
        val socialMatch = UltronSocialManagerEngine.detectSocialIntent(text)
        if (socialMatch != null) {
            handleSocialManagerCommand(text, socialMatch, forceSpeak)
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
        taskController.reset()
        val taskId = UUID.randomUUID().toString().take(8)
        val initialTeam = MultiAgentOrchestrator.selectAgentTeam(text, isVoiceMode = forceSpeak)
        _activeAgent.value = initialTeam.primary
        _reasoningState.value = UltronTaskSessionState(
            taskId = taskId,
            goal = text.take(120),
            stage = ReasoningStage.ANALYSING,
            primaryAgent = initialTeam.primary,
            activeAgents = initialTeam.allRoles,
            progressSummary = "Analysing intent and context...",
            isPaused = false,
            isCancellable = true,
            lastUpdatedMs = System.currentTimeMillis()
        )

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
            runCatching {
                val cal = java.util.Calendar.getInstance()
                db.usageEventDao().insert(
                    UsageEventEntity(
                        kind = "COMMAND",
                        detail = text.take(100),
                        hourOfDay = cal.get(java.util.Calendar.HOUR_OF_DAY),
                        dayOfWeek = cal.get(java.util.Calendar.DAY_OF_WEEK)
                    )
                )
            }

            val currentSettings = prefs.current()
            val brainCtx = buildBrainContextSnapshot()
            val brainInput = UltronInputManager.process(
                raw = text,
                source = if (forceSpeak) InputSource.VOICE else InputSource.TEXT
            )
            val lastAssistantMsg = historyBefore.lastOrNull { it.role == "model" }?.content.orEmpty()
            val resolved = UltronContextResolver.resolve(
                input = brainInput.normalizedText,
                context = brainCtx,
                lastCommandRaw = _executionContext.value.lastCommandRaw,
                lastAssistantReply = lastAssistantMsg
            )
            if (resolved.needsClarification && resolved.clarificationQuestion != null) {
                val clarify = resolved.clarificationQuestion
                db.messageDao().insert(
                    MessageEntity(
                        conversationId = convId,
                        role = "model",
                        content = clarify,
                        actionBadge = "CLARIFY • ${UltronAgentRole.REASONING.code}"
                    )
                )
                _reasoningState.value = _reasoningState.value.copy(
                    stage = ReasoningStage.COMPLETED,
                    isCancellable = false,
                    progressSummary = "Clarification requested.",
                    verificationSummary = "Avoided guessing missing referent.",
                    lastUpdatedMs = System.currentTimeMillis()
                )
                actionAuditLogStore.record(ReasoningStage.COMPLETED, UltronAgentRole.REASONING, "Requested clarification for ambiguous reference", verified = true)
                if (forceSpeak || currentSettings.autoSpeakReplies) speakIfAllowed(clarify)
                return@launch
            }

            val effectiveText = resolved.resolvedInput
            val effectiveParsedPreCheck = AutonomousCommandParser.parse(effectiveText)
            val team = MultiAgentOrchestrator.selectAgentTeam(effectiveText, isVoiceMode = forceSpeak)
            val risk = UltronRiskEvaluator.evaluate(effectiveText)
            _activeAgent.value = team.primary
            _reasoningState.value = _reasoningState.value.copy(
                stage = ReasoningStage.PLANNING,
                primaryAgent = team.primary,
                activeAgents = team.allRoles,
                riskWarning = team.conflictWarning ?: risk.reason,
                progressSummary = "Planning with ${team.allRoles.joinToString("/") { it.code }}...",
                lastUpdatedMs = System.currentTimeMillis()
            )

            // Guard against contradictory instructions before executing local commands
            if (team.conflictWarning != null && effectiveParsedPreCheck != null) {
                val warnReply = "${team.conflictWarning} Which action should I perform first?"
                db.messageDao().insert(
                    MessageEntity(conversationId = convId, role = "model", content = warnReply, actionBadge = "CONFLICT CHECK")
                )
                _reasoningState.value = _reasoningState.value.copy(
                    stage = ReasoningStage.COMPLETED,
                    isCancellable = false,
                    progressSummary = "Conflict detected; awaiting clarification.",
                    lastUpdatedMs = System.currentTimeMillis()
                )
                actionAuditLogStore.record(ReasoningStage.COMPLETED, UltronAgentRole.SECURITY, warnReply, verified = true)
                if (forceSpeak || currentSettings.autoSpeakReplies) speakIfAllowed(warnReply)
                return@launch
            }

            // Custom Voice Command macro matching
            val customMatch = withContext(Dispatchers.IO) {
                db.customCommandDao().getEnabledSnapshot().firstOrNull {
                    it.triggerPhrase.equals(effectiveText, ignoreCase = true) ||
                        effectiveText.lowercase().contains(it.triggerPhrase.lowercase())
                }
            }
            if (customMatch != null) {
                _reasoningState.value = _reasoningState.value.copy(
                    stage = ReasoningStage.EXECUTING,
                    progressSummary = "Running macro: ${customMatch.triggerPhrase}",
                    lastUpdatedMs = System.currentTimeMillis()
                )
                val reply = runMultiStepPlan(customMatch.actionSteps)
                db.messageDao().insert(
                    MessageEntity(
                        conversationId = convId,
                        role = "model",
                        content = reply,
                        actionBadge = "MACRO • ${customMatch.agentRole}"
                    )
                )
                _reasoningState.value = _reasoningState.value.copy(
                    stage = ReasoningStage.COMPLETED,
                    isCancellable = false,
                    progressSummary = "Macro completed.",
                    lastUpdatedMs = System.currentTimeMillis()
                )
                actionAuditLogStore.record(ReasoningStage.COMPLETED, team.primary, "Macro ${customMatch.triggerPhrase} executed", verified = true)
                if (forceSpeak || currentSettings.autoSpeakReplies) {
                    speakIfAllowed(reply)
                }
                return@launch
            }

            // Multi-step compound native commands ("turn on flashlight and then open youtube")
            val compoundSteps = if (effectiveParsedPreCheck is LocalNativeCommand.AppSearchWorkflow) {
                emptyList()
            } else {
                MultiAgentOrchestrator.decomposeCompoundCommands(effectiveText)
            }
            if (compoundSteps.size > 1 && compoundSteps.all { AutonomousCommandParser.parse(it.payload) != null }) {
                _reasoningState.value = _reasoningState.value.copy(
                    stage = ReasoningStage.EXECUTING,
                    progressSummary = "Executing ${compoundSteps.size}-step workflow...",
                    lastUpdatedMs = System.currentTimeMillis()
                )
                val reply = executeAutonomousStepsList(compoundSteps, currentSettings.preferredAddressTitle)
                db.messageDao().insert(
                    MessageEntity(
                        conversationId = convId,
                        role = "model",
                        content = reply,
                        actionBadge = "MULTI-STEP (${compoundSteps.size})"
                    )
                )
                val allOk = !reply.contains("[FAILED]")
                _reasoningState.value = _reasoningState.value.copy(
                    stage = if (allOk) ReasoningStage.COMPLETED else ReasoningStage.FAILED,
                    isCancellable = false,
                    progressSummary = if (allOk) "All ${compoundSteps.size} steps verified." else "Completed with step issues.",
                    verificationSummary = reply.lines().firstOrNull().orEmpty(),
                    lastUpdatedMs = System.currentTimeMillis()
                )
                actionAuditLogStore.record(
                    if (allOk) ReasoningStage.COMPLETED else ReasoningStage.FAILED,
                    team.primary,
                    "Compound plan (${compoundSteps.size} steps): $effectiveText",
                    verified = allOk
                )
                if (forceSpeak || currentSettings.autoSpeakReplies) {
                    speakIfAllowed(reply)
                }
                return@launch
            }

            // Fast-path autonomous native command execution without waiting on cloud LLM roundtrip
            val fastHandled = tryHandleLocalNativeCommand(effectiveText, currentSettings.preferredAddressTitle)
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
                        planId = taskId,
                        stepOrder = 1,
                        agentName = team.primary.displayName,
                        title = effectiveText.take(80),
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
                val ok = taskStatus == "SUCCESS"
                _reasoningState.value = _reasoningState.value.copy(
                    stage = if (ok) ReasoningStage.COMPLETED else ReasoningStage.FAILED,
                    isCancellable = false,
                    progressSummary = badge,
                    verificationSummary = reply.take(120),
                    lastUpdatedMs = System.currentTimeMillis()
                )
                actionAuditLogStore.record(
                    if (ok) ReasoningStage.COMPLETED else ReasoningStage.FAILED,
                    team.primary,
                    "$badge: $effectiveText",
                    verified = ok
                )
                _quickFallbackOptions.value = emptyList()
                val detectedTtsLang = UltronPhoneControlEngine.detectTtsLocaleTag(effectiveText)
                if (forceSpeak || currentSettings.autoSpeakReplies) {
                    voiceEngine.speak(
                        text = reply,
                        languageTag = detectedTtsLang,
                        preferredVoiceName = currentSettings.selectedVoiceName,
                        speed = currentSettings.speechSpeed,
                        pitch = currentSettings.speechPitch,
                        volume = currentSettings.voiceVolume
                    )
                }
                return@launch
            }

            if (!UltronOfflineEngine.isInternetAvailable(appContext)) {
                val offlineHandled = tryHandleOfflineLocalQuery(effectiveText)
                val (offlineReply, offlineBadge) = offlineHandled ?: (UltronOfflineEngine.OFFLINE_REPLY_TEXT to "OFFLINE_MODE")
                db.messageDao().insert(
                    MessageEntity(
                        conversationId = convId,
                        role = if (offlineHandled != null) "model" else "system",
                        content = offlineReply,
                        actionBadge = offlineBadge
                    )
                )
                _geminiHealthStatus.value = "Offline Mode"
                _reasoningState.value = _reasoningState.value.copy(
                    stage = if (offlineHandled != null) ReasoningStage.COMPLETED else ReasoningStage.FAILED,
                    isCancellable = false,
                    progressSummary = offlineBadge,
                    verificationSummary = offlineReply.take(120),
                    lastUpdatedMs = System.currentTimeMillis()
                )
                actionAuditLogStore.record(
                    if (offlineHandled != null) ReasoningStage.COMPLETED else ReasoningStage.FAILED,
                    team.primary,
                    "$offlineBadge: $effectiveText",
                    verified = offlineHandled != null
                )
                if (forceSpeak || currentSettings.autoSpeakReplies) {
                    speakIfAllowed(offlineReply)
                }
                return@launch
            }

            if (!isFirebaseReady(appContext)) {
                val offlineMsg = "fail: Firebase AI offline — pick one of the quick commands below or enable internet."
                _quickFallbackOptions.value = UltronPhoneControlEngine.buildNearestMatchOptions(effectiveText)
                _aiError.value = offlineMsg
                _geminiHealthStatus.value = "Config Missing"
                _reasoningState.value = _reasoningState.value.copy(
                    stage = ReasoningStage.FAILED,
                    isCancellable = false,
                    progressSummary = "Offline / AI backend unavailable.",
                    lastUpdatedMs = System.currentTimeMillis()
                )
                actionAuditLogStore.record(ReasoningStage.FAILED, team.primary, "AI backend unavailable (offline/missing config)", verified = false)
                db.messageDao().insert(MessageEntity(conversationId = convId, role = "system", content = offlineMsg))
                return@launch
            }

            val selectedAgent = team.primary
            _activeAgent.value = selectedAgent
            _isThinking.value = true
            _reasoningState.value = _reasoningState.value.copy(
                stage = ReasoningStage.EXECUTING,
                progressSummary = "Reasoning with ${selectedAgent.displayName}...",
                lastUpdatedMs = System.currentTimeMillis()
            )
            speechMuted = false
            var spoken = 0
            var firstMs = 0L
            val started = System.currentTimeMillis()
            try {
                taskController.awaitCheckpoint()
                val (liveContext, allMemories, telemetrySummary) = coroutineScope {
                    val liveDeferred = async(Dispatchers.IO) {
                        withTimeoutOrNull(2_500L) { maybeFetchLiveContext(effectiveText) }
                    }
                    val memDeferred = async(Dispatchers.IO) { db.memoryDao().getAllSnapshot() }
                    val telDeferred = async(Dispatchers.IO) { deviceController.buildTelemetrySummaryForAi() }
                    Triple(liveDeferred.await(), memDeferred.await(), telDeferred.await())
                }
                val reasoningAddendum = UltronReasoningPromptBuilder.buildAddendum(
                    team = team,
                    corrections = _learnedCorrections.value,
                    learningEnabled = _learningEnabled.value,
                    riskAssessment = risk
                )

                val secondaryProvider = if (currentSettings.externalAiEndpoint.isNotBlank()) {
                    SecondaryAiProviderConfig(
                        providerType = currentSettings.externalAiProviderType,
                        endpointUrl = currentSettings.externalAiEndpoint,
                        modelName = currentSettings.externalAiModel,
                        apiKey = expansion.secureVault.getSecret(UltronSecureVault.KEY_EXTERNAL_AI_API_KEY).orEmpty()
                    )
                } else null

                val effectiveAiLang = when (currentSettings.replyLanguageLock.uppercase()) {
                    "EN" -> "en"
                    "BN" -> "bn"
                    "HI" -> "hi"
                    else -> currentSettings.aiLanguage
                }
                val response = aiEngine.chatStream(
                    preferredModel = currentSettings.preferredModel,
                    addressTitle = currentSettings.preferredAddressTitle.ifBlank { "Sir" },
                    aiLanguage = effectiveAiLang,
                    memories = allMemories,
                    telemetrySummary = telemetrySummary,
                    historyMessages = historyBefore,
                    userMessage = effectiveText,
                    liveContext = liveContext,
                    agentRole = selectedAgent,
                    reasoningAddendum = reasoningAddendum,
                    secondaryProvider = secondaryProvider,
                    characterPreset = currentSettings.characterPreset,
                    onPartialText = { partial ->
                        _streamingReply.value = partial
                        if (firstMs == 0L) firstMs = System.currentTimeMillis() - started
                        val safe = partial.substringBefore("[[")
                        val end = SpeechProsody.findSentenceBoundary(safe, spoken)
                        if (!currentSettings.useGeminiTts && end > spoken && !speechMuted && (forceSpeak || currentSettings.autoSpeakReplies)) {
                            voiceEngine.speak(
                                text = safe.substring(spoken, end),
                                languageTag = currentSettings.voiceLanguage,
                                preferredVoiceName = currentSettings.selectedVoiceName,
                                speed = currentSettings.speechSpeed,
                                pitch = currentSettings.speechPitch,
                                volume = currentSettings.voiceVolume,
                                queue = spoken > 0,
                                geminiVoiceName = currentSettings.geminiVoiceName,
                                useGeminiTts = false
                            )
                            spoken = end
                        }
                    }
                )

                taskController.awaitCheckpoint()
                val executedBadges = mutableListOf<String>()
                if (response.actions.isNotEmpty()) {
                    _reasoningState.value = _reasoningState.value.copy(
                        stage = ReasoningStage.VERIFYING,
                        progressSummary = "Executing & verifying ${response.actions.size} action(s)...",
                        lastUpdatedMs = System.currentTimeMillis()
                    )
                }
                val planId = taskId
                response.actions.forEachIndexed { idx, action ->
                    taskController.awaitCheckpoint()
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
                        actionAuditLogStore.record(
                            ReasoningStage.VERIFYING,
                            selectedAgent,
                            "${action.type}: $badge",
                            verified = !badge.contains("FAIL", ignoreCase = true) && !badge.contains("DENIED", ignoreCase = true)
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
                UltronOfflineEngine.cacheReply(appContext, effectiveText, savedMsg)
                val ttftSec = "%.2f".format(firstMs.coerceAtLeast(1L) / 1000.0)
                _geminiHealthStatus.value = "Online • ${response.modelUsed} • ${selectedAgent.code} • TTFT ${ttftSec}s"
                _reasoningState.value = _reasoningState.value.copy(
                    stage = ReasoningStage.COMPLETED,
                    isCancellable = false,
                    progressSummary = "Completed via ${response.modelUsed}",
                    verificationSummary = if (executedBadges.isNotEmpty()) executedBadges.joinToString(" • ") else "Response verified",
                    lastUpdatedMs = System.currentTimeMillis()
                )
                actionAuditLogStore.record(
                    ReasoningStage.COMPLETED,
                    selectedAgent,
                    "AI response (${response.modelUsed}, ${response.latencyMs}ms)",
                    verified = true
                )
                _streamingReply.value = ""
                _isThinking.value = false

                if (!speechMuted && (forceSpeak || currentSettings.autoSpeakReplies)) {
                    val onSpeechComplete = {
                        if (currentSettings.continuousListening && deviceController.telemetry.value.hasMicPermission) {
                            viewModelScope.launch {
                                val waitMs = maxOf(
                                    JarvisVoiceEngine.POST_TTS_LISTEN_COOLDOWN_MS,
                                    voiceEngine.remainingPostTtsCooldownMs()
                                )
                                delay(waitMs)
                                if (!voiceEngine.isSpeaking.value && !_isThinking.value) {
                                    startVoiceInput()
                                }
                            }
                        }
                    }
                    val tailText = if (!currentSettings.useGeminiTts && spoken < savedMsg.length) savedMsg.substring(spoken) else savedMsg
                    if (SpeechProsody.normalizeForSpeech(tailText).isNotBlank()) {
                        voiceEngine.speak(
                            queue = !currentSettings.useGeminiTts && spoken > 0,
                            text = tailText,
                            languageTag = currentSettings.voiceLanguage,
                            preferredVoiceName = currentSettings.selectedVoiceName,
                            speed = currentSettings.speechSpeed,
                            pitch = currentSettings.speechPitch,
                            volume = currentSettings.voiceVolume,
                            onFinished = onSpeechComplete,
                            geminiVoiceName = currentSettings.geminiVoiceName,
                            useGeminiTts = currentSettings.useGeminiTts
                        )
                    } else {
                        voiceEngine.setOnSpeechDoneListener(onSpeechComplete)
                    }
                    voiceEngine.lastSpokenText = SpeechProsody.normalizeForSpeech(savedMsg)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI response timed out", e)
                val friendlyBn = DiagnosticsEngine.formatFriendlyBanglaError("timeout")
                _aiError.value = friendlyBn
                _geminiHealthStatus.value = "Timeout"
                _reasoningState.value = _reasoningState.value.copy(
                    stage = ReasoningStage.FAILED,
                    isCancellable = false,
                    progressSummary = "AI request timed out.",
                    lastUpdatedMs = System.currentTimeMillis()
                )
                actionAuditLogStore.record(ReasoningStage.FAILED, selectedAgent, "Gemini stream timeout", verified = false)
                recordDiagnostic("NETWORK", "ERROR", "Gemini Stream Timeout", e.localizedMessage ?: "Timeout")
                db.messageDao().insert(
                    MessageEntity(
                        conversationId = convId,
                        role = "system",
                        content = friendlyBn
                    )
                )
            } catch (e: CancellationException) {
                _reasoningState.value = _reasoningState.value.copy(
                    stage = ReasoningStage.CANCELLED,
                    isPaused = false,
                    isCancellable = false,
                    progressSummary = "Cancelled.",
                    lastUpdatedMs = System.currentTimeMillis()
                )
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini chat error", e)
                val msg = e.localizedMessage ?: "AI request failed."
                val friendlyBn = DiagnosticsEngine.formatFriendlyBanglaError(msg)
                _aiError.value = friendlyBn
                _geminiHealthStatus.value = "Error • Check App Check / network"
                _reasoningState.value = _reasoningState.value.copy(
                    stage = ReasoningStage.FAILED,
                    isCancellable = false,
                    progressSummary = "Error: ${msg.take(60)}",
                    lastUpdatedMs = System.currentTimeMillis()
                )
                actionAuditLogStore.record(ReasoningStage.FAILED, selectedAgent, "AI failure: $msg", verified = false)
                recordDiagnostic("AI_LATENCY", "ERROR", "Gemini Failure", msg)
                db.messageDao().insert(
                    MessageEntity(
                        conversationId = convId,
                        role = "system",
                        content = friendlyBn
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
        handleDesktopOsVoiceCommand(rawText, addressTitle)?.let { return it }
        val lower = rawText.lowercase()
        // Direct fast-path autonomous missions
        if (Regex("\\b(organi[sz]e|sort|clean up)\\b.*\\b(download|vault|files?)\\b").containsMatchIn(lower)) {
            val safLinked = !_safFolderUri.value.isNullOrBlank()
            val res = UltronAutonomousMissionEngine.executeOrganizeDownloads(
                vaultDir = fileEngine.vaultDir,
                safRootLinked = safLinked,
                taskLogDao = db.taskLogDao(),
                onMissionUpdate = { _activeMission.value = it }
            )
            refreshVaultFiles()
            return res.reportText to "ORGANIZED (${res.movedCount})"
        }
        if (Regex("\\b(spam|scam|promo|junk)\\b.*\\b(message|notification|alert|inbox|sms)\\b|\\bfind all spam\\b").containsMatchIn(lower)) {
            val res = UltronAutonomousMissionEngine.executeSpamAudit(
                notificationDao = db.notificationLogDao(),
                onMissionUpdate = { _activeMission.value = it }
            )
            return res.reportText to "SPAM AUDIT (${res.spamItems.size + res.highRiskItems.size})"
        }
        if (Regex("\\b(prepare|ready|upload)\\b.*\\bvideo\\b").containsMatchIn(lower)) {
            val app = when {
                "youtube" in lower -> "YouTube"
                "facebook" in lower -> "Facebook"
                else -> "Instagram"
            }
            prepareVideoUploadMission(targetApp = app, videoQuery = "")
            return "Preparing your latest video for $app — generating title, caption, hashtags, and pausing before publish, $addressTitle." to "UPLOAD PREP ($app)"
        }
        if (Regex("\\bwhatsapp\\b.*\\b(reply|draft)\\b").containsMatchIn(lower)) {
            draftWhatsAppReplyMission(hint = rawText)
            return "Preparing a WhatsApp reply draft without sending automatically, $addressTitle." to "REPLY DRAFT"
        }
        val parsed = AutonomousCommandParser.parse(rawText) ?: return null
        val replyAndBadge: Pair<String, String>? = when (parsed) {
            is LocalNativeCommand.SetFlashlight -> {
                val (ok, msg) = deviceController.setFlashlightVerified(parsed.turnOn)
                msg to if (ok) (if (parsed.turnOn) "TORCH ON" else "TORCH OFF") else "FAIL"
            }
            is LocalNativeCommand.AdjustVolume -> {
                val status = deviceController.adjustMediaVolume(parsed.mode)
                status to if (status.contains("unavailable", true)) "FAIL" else status.uppercase()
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
                    "Timer ${parsed.seconds}s set" to "TIMER ${parsed.seconds}S"
                } else {
                    UltronPhoneControlEngine.formatFailure("Clock app did not handle ACTION_SET_TIMER") to "FAIL"
                }
            }
            is LocalNativeCommand.SetAlarm -> {
                val res = UltronPhoneControlEngine.setAlarmAndReadBack(
                    context = appContext,
                    hour = parsed.hour,
                    minute = parsed.minute,
                    label = parsed.label,
                    inputText = rawText
                )
                res.message to res.badge
            }
            is LocalNativeCommand.PlaceCall -> {
                handleSmartSensitiveAction(
                    PendingSensitiveAction.DialCall(parsed.target),
                    explicitTargetGiven = parsed.target.isNotBlank(),
                    summaryLabel = "Calling ${parsed.target}"
                )
            }
            is LocalNativeCommand.SendSmsDraft -> {
                handleSmartSensitiveAction(
                    PendingSensitiveAction.SendSms(parsed.recipient, parsed.body),
                    explicitTargetGiven = parsed.recipient.isNotBlank() && parsed.body.isNotBlank(),
                    summaryLabel = "SMS draft to ${parsed.recipient}"
                )
            }
            is LocalNativeCommand.OpenWhatsAppDraft -> {
                handleSmartSensitiveAction(
                    PendingSensitiveAction.OpenWhatsAppDraft(parsed.target, parsed.message),
                    explicitTargetGiven = parsed.target.isNotBlank() && parsed.message.isNotBlank(),
                    summaryLabel = "WhatsApp draft for ${parsed.target}"
                )
            }
            is LocalNativeCommand.DraftEmail -> {
                handleSmartSensitiveAction(
                    PendingSensitiveAction.DraftEmail(parsed.recipient, parsed.subject, parsed.body),
                    explicitTargetGiven = parsed.recipient.isNotBlank(),
                    summaryLabel = "Email draft to ${parsed.recipient}"
                )
            }
            is LocalNativeCommand.PlayLocalMedia -> {
                val res = UltronPhoneControlEngine.playLocalMediaFileVerified(appContext, parsed.query, rawText)
                if (res.missingPermission != null && res.banglaPermissionReason != null) {
                    _pendingPermissionPrompt.value = res.missingPermission to res.banglaPermissionReason
                }
                res.message to res.badge
            }
            is LocalNativeCommand.OpenCamera -> {
                val res = UltronPhoneControlEngine.openCameraVerified(appContext, parsed.capturePhoto)
                if (res.missingPermission != null && res.banglaPermissionReason != null) {
                    _pendingPermissionPrompt.value = res.missingPermission to res.banglaPermissionReason
                }
                res.message to res.badge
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
                    "System back navigation requires ${UltronPhoneControlEngine.EXACT_ACCESSIBILITY_PATH}. Opening settings now." to "ACCESSIBILITY NEEDED"
                } else {
                    "Back action could not be completed on the current screen, $addressTitle." to "BACK FAILED"
                }
            }
            is LocalNativeCommand.GoHomeScreen -> {
                if (!UltronAccessibilityService.isConnected.value) {
                    appLauncher.openAccessibilitySettings()
                    "Returning to Android home requires ${UltronPhoneControlEngine.EXACT_ACCESSIBILITY_PATH}. Opening settings now." to "ACCESSIBILITY NEEDED"
                } else if (UltronAccessibilityService.performHome()) {
                    "Returned to home screen, $addressTitle." to "HOME SCREEN"
                } else {
                    "Unable to navigate to home screen, $addressTitle." to "HOME FAILED"
                }
            }
            is LocalNativeCommand.OpenRecents -> {
                if (!UltronAccessibilityService.isConnected.value) {
                    appLauncher.openAccessibilitySettings()
                    "Opening recent apps requires ${UltronPhoneControlEngine.EXACT_ACCESSIBILITY_PATH}. Opening settings now." to "ACCESSIBILITY NEEDED"
                } else if (UltronAccessibilityService.performRecents()) {
                    "Opened recent apps switcher, $addressTitle." to "RECENTS"
                } else {
                    "Could not open recent apps switcher, $addressTitle." to "RECENTS FAILED"
                }
            }
            is LocalNativeCommand.OpenNotificationsShade -> {
                if (!UltronAccessibilityService.isConnected.value) {
                    appLauncher.openAccessibilitySettings()
                    "Opening the notification panel requires ${UltronPhoneControlEngine.EXACT_ACCESSIBILITY_PATH}. Opening settings now." to "ACCESSIBILITY NEEDED"
                } else if (UltronAccessibilityService.performOpenNotifications()) {
                    "Opened the notification panel, $addressTitle." to "NOTIFICATIONS SHADE"
                } else {
                    "Could not open the notification panel, $addressTitle." to "SHADE FAILED"
                }
            }
            is LocalNativeCommand.TakeScreenshot -> {
                if (!UltronAccessibilityService.isConnected.value) {
                    appLauncher.openAccessibilitySettings()
                    "Taking a screenshot by voice requires ${UltronPhoneControlEngine.EXACT_ACCESSIBILITY_PATH}. Opening settings now." to "ACCESSIBILITY NEEDED"
                } else if (UltronAccessibilityService.performTakeScreenshot()) {
                    "Screenshot captured, $addressTitle." to "SCREENSHOT"
                } else {
                    "Screenshot action was rejected by the device, $addressTitle." to "SCREENSHOT FAILED"
                }
            }
            is LocalNativeCommand.ScrollScreen -> {
                if (!UltronAccessibilityService.isConnected.value) {
                    appLauncher.openAccessibilitySettings()
                    "Scrolling the screen requires ${UltronPhoneControlEngine.EXACT_ACCESSIBILITY_PATH}. Opening settings now." to "ACCESSIBILITY NEEDED"
                } else if (UltronAccessibilityService.performScrollDirection(parsed.direction)) {
                    "Scrolled ${parsed.direction.lowercase()}, $addressTitle." to "SCROLL ${parsed.direction}"
                } else {
                    "No scrollable view responded to ${parsed.direction.lowercase()} scroll, $addressTitle." to "SCROLL FAILED"
                }
            }
            is LocalNativeCommand.TapUiElement -> {
                if (!UltronAccessibilityService.isConnected.value) {
                    appLauncher.openAccessibilitySettings()
                    "Tapping screen controls requires ${UltronPhoneControlEngine.EXACT_ACCESSIBILITY_PATH}. Opening settings now." to "ACCESSIBILITY NEEDED"
                } else if (UltronAccessibilityService.performClickText(parsed.label)) {
                    "Tapped ${parsed.label}, $addressTitle." to "TAPPED ${parsed.label.take(14).uppercase()}"
                } else {
                    "Could not find a clickable control labeled \"${parsed.label}\", $addressTitle." to "TAP NOT FOUND"
                }
            }
            is LocalNativeCommand.TypeUiText -> {
                if (!UltronAccessibilityService.isConnected.value) {
                    appLauncher.openAccessibilitySettings()
                    "Typing text on screen requires ${UltronPhoneControlEngine.EXACT_ACCESSIBILITY_PATH}. Opening settings now." to "ACCESSIBILITY NEEDED"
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
            is LocalNativeCommand.CompoundFileRenameAndPlay -> {
                val safList = _safFolderUri.value?.let { listOf(Uri.parse(it)) } ?: emptyList()
                val report = UltronAutonomousAgentLoop.executeCompoundFileRenameAndPlay(
                    context = appContext,
                    fileManager = fileEngine,
                    safGrantedTreeUris = safList,
                    searchQuery = parsed.searchQuery,
                    requestedNewName = parsed.newName,
                    mediaHint = parsed.mediaHint,
                    taskLogDao = db.taskLogDao(),
                    onPlayFile = { item ->
                        val track = MediaTrackEntity(
                            id = item.id,
                            title = item.name,
                            artist = if (item.isInVault) "ULTRON Vault" else "Device SAF",
                            sourceType = if (item.isInVault) "VAULT" else "SAF",
                            mediaKind = if (item.category == "AUDIO") "AUDIO" else "VIDEO",
                            uriString = item.uriString,
                            isSaved = true
                        )
                        withContext(Dispatchers.Main) {
                            playTrack(track)
                        }
                        true
                    }
                )
                refreshVaultFiles()
                report.blackboard.renamedFile?.let { renamed ->
                    _selectedManagedFile.value = renamed
                }
                if (report.overallSuccess) {
                    report.finalSummary to "WORKFLOW VERIFIED"
                } else {
                    report.finalSummary to "WORKFLOW BLOCKED"
                }
            }
            is LocalNativeCommand.SocialPostInteraction -> {
                val report = UltronAutonomousAgentLoop.executeSocialInteractionVerified(
                    unlike = parsed.action == "UNLIKE",
                    appHint = parsed.appHint,
                    appLauncher = appLauncher,
                    taskLogDao = db.taskLogDao()
                )
                report.finalSummary to if (report.overallSuccess) "UI ${parsed.action}" else "UI BLOCKED"
            }
            is LocalNativeCommand.OpenNavigationDirections -> {
                val ok = appLauncher.openMapsNavigation(parsed.destination)
                if (ok) "Opening turn-by-turn directions to ${parsed.destination}, $addressTitle." to "MAPS ROUTE"
                else "Unable to open Maps navigation for ${parsed.destination}, $addressTitle." to "MAPS ERROR"
            }
            is LocalNativeCommand.LongPressUiElement -> {
                if (!UltronAccessibilityService.isConnected.value) {
                    appLauncher.openAccessibilitySettings()
                    "Long-pressing screen items requires ULTRON Accessibility Service. Opening settings, $addressTitle." to "ACCESSIBILITY NEEDED"
                } else if (UltronAccessibilityService.performLongPressText(parsed.label)) {
                    "Long-pressed ${parsed.label}, $addressTitle." to "LONG PRESS"
                } else {
                    "Could not find long-pressable item \"${parsed.label}\" on screen, $addressTitle." to "NOT FOUND"
                }
            }
            is LocalNativeCommand.OpenApp -> {
                val res = UltronPhoneControlEngine.openAppVerified(
                    context = appContext,
                    appLauncher = appLauncher,
                    rawTarget = parsed.target,
                    inputText = rawText
                )
                if (res.success) {
                    val matched = withContext(Dispatchers.IO) { appLauncher.findBestMatch(parsed.target) }
                    if (matched != null) recordAppUsage(matched.packageName, matched.label)
                    _executionContext.value = _executionContext.value.copy(
                        lastOpenedAppName = matched?.label ?: parsed.target,
                        lastOpenedAppPackage = matched?.packageName.orEmpty()
                    )
                }
                res.message to res.badge
            }
            is LocalNativeCommand.AddCalendarEvent -> {
                val ok = appLauncher.openCalendarEventDraft(
                    title = parsed.title,
                    startMillis = System.currentTimeMillis() + parsed.minutesFromNow * 60_000L
                )
                if (ok) "Calendar event draft opened: ${parsed.title} (in ${parsed.minutesFromNow} min), $addressTitle." to "CALENDAR DRAFT"
                else "fail: No calendar app available to add '${parsed.title}'." to "FAIL"
            }
            is LocalNativeCommand.SetReminder -> {
                db.noteDao().insert(
                    NoteEntity(
                        kind = "REMINDER",
                        title = parsed.title,
                        dueAtMillis = System.currentTimeMillis() + parsed.minutesFromNow * 60_000L
                    )
                )
                JarvisReminderWorker.scheduleReminder(appContext, "Ultron Reminder", parsed.title, parsed.minutesFromNow)
                "Reminder set: ${parsed.title} in ${parsed.minutesFromNow} min, $addressTitle." to "REMINDER SET"
            }
            is LocalNativeCommand.TranslateText -> {
                val langName = when (parsed.targetLang.lowercase()) {
                    "bn" -> "Bangla"
                    "hi" -> "Hindi"
                    else -> "English"
                }
                val ok = appLauncher.openTranslate(parsed.text, parsed.targetLang)
                if (ok) "Opening translation to $langName for \"${parsed.text}\", $addressTitle." to "TRANSLATE"
                else "fail: Could not open translator for \"${parsed.text}\"." to "FAIL"
            }
            is LocalNativeCommand.DeleteFileByName -> {
                val status = requestFindAndDeleteFile(parsed.query)
                "$status, $addressTitle." to "DELETE APPROVAL"
            }
        }
        if (replyAndBadge != null && parsed !is LocalNativeCommand.ContextualFollowUp) {
            _executionContext.value = _executionContext.value.copy(lastCommandRaw = rawText)
        }
        return replyAndBadge
    }

    private suspend fun tryHandleOfflineLocalQuery(rawText: String): Pair<String, String>? {
        val query = UltronOfflineEngine.parseOfflineQuery(rawText) ?: return null
        return when (query) {
            is OfflineLocalQuery.CurrentTime -> {
                UltronOfflineEngine.formatCurrentTimeAndDate() to "OFFLINE TIME"
            }
            is OfflineLocalQuery.BatteryStatus -> {
                val (pct, charging) = AutomationConditionEvaluator.readBatteryState(appContext)
                val status = if (charging) "charging" else "not charging"
                "Battery: $pct% ($status)" to "OFFLINE BATTERY"
            }
            is OfflineLocalQuery.SaveNote -> {
                db.noteDao().insert(NoteEntity(kind = "NOTE", title = query.text))
                "Saved note offline: ${query.text}" to "OFFLINE NOTE"
            }
            is OfflineLocalQuery.ListNotes -> {
                val notes = withContext(Dispatchers.IO) { db.noteDao().getAllSnapshot().take(5) }
                if (notes.isEmpty()) "No saved notes yet." to "OFFLINE NOTE"
                else {
                    val body = notes.mapIndexed { idx, n -> "${idx + 1}. ${n.title}" }.joinToString("\n")
                    "Recent notes:\n$body" to "OFFLINE NOTE"
                }
            }
            is OfflineLocalQuery.SaveMemory -> {
                db.memoryDao().insert(MemoryEntity(category = "USER", keyLabel = query.fact.take(36), value = query.fact))
                "Saved to memory offline: ${query.fact}" to "OFFLINE MEMORY"
            }
            is OfflineLocalQuery.ListMemory -> {
                val mems = withContext(Dispatchers.IO) { db.memoryDao().getAllSnapshot().take(5) }
                if (mems.isEmpty()) "No saved memories yet." to "OFFLINE MEMORY"
                else {
                    val body = mems.mapIndexed { idx, m -> "${idx + 1}. ${m.keyLabel}: ${m.value}" }.joinToString("\n")
                    "Saved memories:\n$body" to "OFFLINE MEMORY"
                }
            }
            is OfflineLocalQuery.ShowCachedReplies -> {
                UltronOfflineEngine.formatCachedReplies(UltronOfflineEngine.getCachedReplies(appContext)) to "OFFLINE CACHE"
            }
        }
    }

    private suspend fun buildCurrentChatExportText(convId: Long?): String {
        val msgs = if (convId != null) {
            withContext(Dispatchers.IO) { db.messageDao().getForConversation(convId) }
        } else {
            emptyList()
        }
        if (msgs.isEmpty()) {
            return "No chat messages in the active conversation yet."
        }
        return msgs.joinToString("\n\n") { m ->
            val speaker = when (m.role) {
                "user" -> "YOU"
                "model" -> "ULTRON"
                else -> "SYSTEM"
            }
            val body = WebSearchCardCodec.decode(m.content)?.let { card ->
                val links = card.results.joinToString("\n") { "- ${it.title}: ${it.url}" }
                "Web Search: ${card.query}\n${card.summary}\n$links"
            } ?: JarvisAiEngine.stripActionTags(m.content)
            "[$speaker]\n$body"
        }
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
            "WEB_SEARCH" -> {
                val query = action.payload.trim()
                _executionContext.value = _executionContext.value.copy(lastSearchQuery = query)
                val convId = _activeConversationId.value
                val searchRes = webIntel.searchDuckDuckGoHtml(query, maxResults = 5)
                searchRes.fold(
                    onSuccess = { items ->
                        val summary = aiEngine.summarizeWebSearchResults(
                            query = query,
                            results = items,
                            preferredModel = prefs.current().preferredModel
                        )
                        val encodedCard = WebSearchCardCodec.encode(query, summary, items)
                        if (convId != null) {
                            db.messageDao().insert(
                                MessageEntity(
                                    conversationId = convId,
                                    role = "model",
                                    content = encodedCard,
                                    actionBadge = "WEB_SEARCH"
                                )
                            )
                        }
                        if (prefs.current().autoSpeakReplies) {
                            val s = prefs.current()
                            voiceEngine.speak(summary, UltronPhoneControlEngine.detectTtsLocaleTag(summary), s.selectedVoiceName, s.speechSpeed, s.speechPitch, s.voiceVolume)
                        }
                        "Web search (${items.size}): $query"
                    },
                    onFailure = { err ->
                        val msg = UltronPhoneControlEngine.formatFailure(err.localizedMessage ?: "DuckDuckGo search failed")
                        if (convId != null) {
                            db.messageDao().insert(
                                MessageEntity(
                                    conversationId = convId,
                                    role = "system",
                                    content = msg,
                                    actionBadge = "WEB_SEARCH_FAIL"
                                )
                            )
                        }
                        msg
                    }
                )
            }
            "CALC", "CALC_RUN" -> {
                val convId = _activeConversationId.value
                val calcRes = UltronCalcEngine.evaluate(action.payload)
                calcRes.fold(
                    onSuccess = { res ->
                        if (convId != null) {
                            db.messageDao().insert(
                                MessageEntity(
                                    conversationId = convId,
                                    role = "model",
                                    content = res.formatted,
                                    actionBadge = "CALC_RUN"
                                )
                            )
                        }
                        "Calc (${res.mode}): ${res.formatted.lineSequence().firstOrNull().orEmpty()}"
                    },
                    onFailure = { err ->
                        val msg = UltronPhoneControlEngine.formatFailure(err.localizedMessage ?: "Invalid expression")
                        if (convId != null) {
                            db.messageDao().insert(
                                MessageEntity(
                                    conversationId = convId,
                                    role = "system",
                                    content = msg,
                                    actionBadge = "CALC_FAIL"
                                )
                            )
                        }
                        msg
                    }
                )
            }
            "GMAIL_SEND" -> {
                val parts = action.payload.split("::", limit = 3)
                val to = parts.getOrNull(0)?.trim().orEmpty()
                val subject = parts.getOrNull(1)?.trim().orEmpty()
                val body = parts.getOrNull(2)?.trim().orEmpty()
                if (to.isBlank()) {
                    UltronPhoneControlEngine.formatFailure("Missing recipient email for GMAIL_SEND")
                } else {
                    _pendingAction.value = PendingSensitiveAction.SendGmail(to, subject, body)
                    "Gmail send confirmation"
                }
            }
            "CALENDAR_CREATE" -> {
                val convId = _activeConversationId.value
                val parts = action.payload.split("::", limit = 3)
                val title = parts.getOrNull(0)?.trim().orEmpty()
                val dateTimeText = parts.getOrNull(1)?.trim().orEmpty()
                val durationMin = parts.getOrNull(2)?.trim()
                    ?.replace(Regex("[^0-9]"), "")
                    ?.toIntOrNull()
                    ?.coerceIn(5, 1440) ?: 60
                val res = apiHub.createGoogleCalendarEvent(title, dateTimeText, durationMin)
                res.fold(
                    onSuccess = { msg ->
                        if (convId != null) {
                            db.messageDao().insert(
                                MessageEntity(conversationId = convId, role = "model", content = msg, actionBadge = "CALENDAR_CREATE")
                            )
                        }
                        "Calendar event created"
                    },
                    onFailure = { err ->
                        val msg = UltronPhoneControlEngine.formatFailure(err.localizedMessage ?: "Calendar create failed")
                        if (convId != null) {
                            db.messageDao().insert(
                                MessageEntity(conversationId = convId, role = "system", content = msg, actionBadge = "CALENDAR_FAIL")
                            )
                        }
                        msg
                    }
                )
            }
            "DRIVE_UPLOAD" -> {
                val convId = _activeConversationId.value
                val query = action.payload.trim()
                val file = resolveLocalFileByNameOrPath(query)
                if (file == null) {
                    val msg = UltronPhoneControlEngine.formatFailure("File not found for Drive upload: '$query'")
                    if (convId != null) {
                        db.messageDao().insert(
                            MessageEntity(conversationId = convId, role = "system", content = msg, actionBadge = "DRIVE_FAIL")
                        )
                    }
                    msg
                } else {
                    apiHub.uploadFileToGoogleDrive(file).fold(
                        onSuccess = { msg ->
                            if (convId != null) {
                                db.messageDao().insert(
                                    MessageEntity(conversationId = convId, role = "model", content = msg, actionBadge = "DRIVE_UPLOAD")
                                )
                            }
                            "Uploaded ${file.name} to Drive"
                        },
                        onFailure = { err ->
                            val msg = UltronPhoneControlEngine.formatFailure(err.localizedMessage ?: "Drive upload failed")
                            if (convId != null) {
                                db.messageDao().insert(
                                    MessageEntity(conversationId = convId, role = "system", content = msg, actionBadge = "DRIVE_FAIL")
                                )
                            }
                            msg
                        }
                    )
                }
            }
            "EXPENSE_ADD" -> {
                val convId = _activeConversationId.value
                UltronExpenseEngine.parseExpensePayload(action.payload).fold(
                    onSuccess = { parsedExp ->
                        val monthKey = UltronExpenseEngine.currentMonthKey()
                        val id = db.expenseDao().insert(
                            ExpenseEntity(
                                amount = parsedExp.amount,
                                category = parsedExp.category,
                                note = parsedExp.note,
                                monthKey = monthKey
                            )
                        )
                        val noteSuffix = if (parsedExp.note.isNotBlank()) " — ${parsedExp.note}" else ""
                        val msg = "Expense saved (#$id): ${UltronCalcEngine.formatNumber(parsedExp.amount)} [${parsedExp.category}]$noteSuffix ($monthKey)"
                        if (convId != null) {
                            db.messageDao().insert(
                                MessageEntity(conversationId = convId, role = "model", content = msg, actionBadge = "EXPENSE_ADD")
                            )
                        }
                        "Expense saved"
                    },
                    onFailure = { err ->
                        val msg = UltronPhoneControlEngine.formatFailure(err.localizedMessage ?: "Invalid expense format")
                        if (convId != null) {
                            db.messageDao().insert(
                                MessageEntity(conversationId = convId, role = "system", content = msg, actionBadge = "EXPENSE_FAIL")
                            )
                        }
                        msg
                    }
                )
            }
            "EXPENSE_REPORT" -> {
                val convId = _activeConversationId.value
                val monthKey = UltronExpenseEngine.resolveMonthKey(action.payload)
                val entries = db.expenseDao().getByMonth(monthKey)
                val report = UltronExpenseEngine.buildMonthlyReport(monthKey, entries)
                if (convId != null) {
                    db.messageDao().insert(
                        MessageEntity(conversationId = convId, role = "model", content = report.formatted, actionBadge = "EXPENSE_REPORT")
                    )
                }
                "Expense report ($monthKey)"
            }
            "WHATSAPP_SEND" -> {
                val parts = action.payload.split("::", limit = 2)
                val target = parts.getOrNull(0)?.trim().orEmpty()
                val message = parts.getOrNull(1)?.trim().orEmpty()
                if (target.isBlank() || message.isBlank()) {
                    UltronPhoneControlEngine.formatFailure("WHATSAPP_SEND needs contact::message")
                } else {
                    _pendingAction.value = PendingSensitiveAction.SendWhatsApp(target, message)
                    "WhatsApp send confirmation"
                }
            }
            "DOC_SUMMARY" -> {
                val convId = _activeConversationId.value
                val query = action.payload.trim()
                val file = resolveLocalFileByNameOrPath(query)
                if (file == null) {
                    val msg = UltronPhoneControlEngine.formatFailure("Document not found: '$query'")
                    if (convId != null) {
                        db.messageDao().insert(
                            MessageEntity(conversationId = convId, role = "system", content = msg, actionBadge = "DOC_FAIL")
                        )
                    }
                    msg
                } else {
                    UltronDocSummaryEngine.extractTextFromFile(file).fold(
                        onSuccess = { extracted ->
                            val summary = aiEngine.summarizeDocumentText(
                                fileName = file.name,
                                extractedText = extracted,
                                preferredModel = prefs.current().preferredModel
                            )
                            if (convId != null) {
                                db.messageDao().insert(
                                    MessageEntity(conversationId = convId, role = "model", content = summary.formatted, actionBadge = "DOC_SUMMARY")
                                )
                            }
                            "Summary: ${file.name}"
                        },
                        onFailure = { err ->
                            val msg = UltronPhoneControlEngine.formatFailure(err.localizedMessage ?: "Failed to read document")
                            if (convId != null) {
                                db.messageDao().insert(
                                    MessageEntity(conversationId = convId, role = "system", content = msg, actionBadge = "DOC_FAIL")
                                )
                            }
                            msg
                        }
                    )
                }
            }
            "RECURRING_REMINDER" -> {
                val convId = _activeConversationId.value
                UltronRecurringReminderEngine.parsePayload(action.payload).fold(
                    onSuccess = { spec ->
                        UltronRecurringReminderEngine.schedule(appContext, spec).fold(
                            onSuccess = { item ->
                                val msg = "Recurring reminder scheduled: ${item.title} at ${item.timeFormatted} (${item.frequency})."
                                if (convId != null) {
                                    db.messageDao().insert(
                                        MessageEntity(conversationId = convId, role = "model", content = msg, actionBadge = "RECURRING_REMINDER")
                                    )
                                }
                                "Reminder ${item.timeFormatted} ${item.frequency}"
                            },
                            onFailure = { err ->
                                val msg = UltronPhoneControlEngine.formatFailure(err.localizedMessage ?: "WorkManager schedule failed")
                                if (convId != null) {
                                    db.messageDao().insert(
                                        MessageEntity(conversationId = convId, role = "system", content = msg, actionBadge = "REMINDER_FAIL")
                                    )
                                }
                                msg
                            }
                        )
                    },
                    onFailure = { err ->
                        val msg = UltronPhoneControlEngine.formatFailure(err.localizedMessage ?: "Invalid recurring reminder format")
                        if (convId != null) {
                            db.messageDao().insert(
                                MessageEntity(conversationId = convId, role = "system", content = msg, actionBadge = "REMINDER_FAIL")
                            )
                        }
                        msg
                    }
                )
            }
            "REMINDER_LIST" -> {
                val convId = _activeConversationId.value
                val text = UltronRecurringReminderEngine.formatList(UltronRecurringReminderEngine.listItems(appContext))
                if (convId != null) {
                    db.messageDao().insert(
                        MessageEntity(conversationId = convId, role = "model", content = text, actionBadge = "REMINDER_LIST")
                    )
                }
                "Recurring reminders listed"
            }
            "REMINDER_CANCEL" -> {
                val convId = _activeConversationId.value
                UltronRecurringReminderEngine.cancelByTitle(appContext, action.payload).fold(
                    onSuccess = { removed ->
                        val msg = "Canceled recurring reminder: ${removed.title} (${removed.timeFormatted} • ${removed.frequency})."
                        if (convId != null) {
                            db.messageDao().insert(
                                MessageEntity(conversationId = convId, role = "model", content = msg, actionBadge = "REMINDER_CANCEL")
                            )
                        }
                        "Canceled ${removed.title}"
                    },
                    onFailure = { err ->
                        val msg = UltronPhoneControlEngine.formatFailure(err.localizedMessage ?: "Reminder cancel failed")
                        if (convId != null) {
                            db.messageDao().insert(
                                MessageEntity(conversationId = convId, role = "system", content = msg, actionBadge = "REMINDER_FAIL")
                            )
                        }
                        msg
                    }
                )
            }
            "AUTO_REPLY" -> {
                val convId = _activeConversationId.value
                UltronAutoReplyEngine.parsePayload(action.payload).fold(
                    onSuccess = { cmd ->
                        UltronAutoReplyEngine.clearRepliedSenders(appContext)
                        updateSettings { current ->
                            current.copy(
                                busyAutoReplyEnabled = cmd.enabled,
                                busyAutoReplyMessage = cmd.message ?: current.busyAutoReplyMessage
                            )
                        }
                        val activeMsg = cmd.message ?: prefs.current().busyAutoReplyMessage
                        val stateLabel = if (cmd.enabled) "ON" else "OFF"
                        val msg = if (cmd.enabled) {
                            "Busy mode AUTO_REPLY ON. Reply: \"$activeMsg\" (once per sender; skips OTP/spam)."
                        } else {
                            "Busy mode AUTO_REPLY OFF."
                        }
                        if (convId != null) {
                            db.messageDao().insert(
                                MessageEntity(conversationId = convId, role = "model", content = msg, actionBadge = "AUTO_REPLY $stateLabel")
                            )
                        }
                        "Auto-reply $stateLabel"
                    },
                    onFailure = { err ->
                        val msg = UltronPhoneControlEngine.formatFailure(err.localizedMessage ?: "Invalid AUTO_REPLY format")
                        if (convId != null) {
                            db.messageDao().insert(
                                MessageEntity(conversationId = convId, role = "system", content = msg, actionBadge = "AUTO_REPLY_FAIL")
                            )
                        }
                        msg
                    }
                )
            }
            "DOC_EXPORT" -> {
                val convId = _activeConversationId.value
                UltronDocExportEngine.parsePayload(action.payload).fold(
                    onSuccess = { spec ->
                        val exportBody = buildCurrentChatExportText(convId)
                        UltronDocExportEngine.exportAndShare(
                            context = appContext,
                            spec = spec,
                            bodyText = exportBody,
                            openShareSheet = true
                        ).fold(
                            onSuccess = { res ->
                                val msg = if (res.verifiedExists) {
                                    "Saved ${res.format} (${res.byteSize} bytes) to ${res.savedLocation} (verified exists). Share sheet opened."
                                } else {
                                    UltronPhoneControlEngine.formatFailure("Export file verification failed for ${res.fileName}")
                                }
                                if (convId != null) {
                                    db.messageDao().insert(
                                        MessageEntity(
                                            conversationId = convId,
                                            role = if (res.verifiedExists) "model" else "system",
                                            content = msg,
                                            actionBadge = if (res.verifiedExists) "DOC_EXPORT ${res.format}" else "EXPORT_FAIL"
                                        )
                                    )
                                }
                                if (res.verifiedExists) "Exported ${res.fileName}" else msg
                            },
                            onFailure = { err ->
                                val msg = UltronPhoneControlEngine.formatFailure(err.localizedMessage ?: "Document export failed")
                                if (convId != null) {
                                    db.messageDao().insert(
                                        MessageEntity(conversationId = convId, role = "system", content = msg, actionBadge = "EXPORT_FAIL")
                                    )
                                }
                                msg
                            }
                        )
                    },
                    onFailure = { err ->
                        val msg = UltronPhoneControlEngine.formatFailure(err.localizedMessage ?: "Invalid DOC_EXPORT format")
                        if (convId != null) {
                            db.messageDao().insert(
                                MessageEntity(conversationId = convId, role = "system", content = msg, actionBadge = "EXPORT_FAIL")
                            )
                        }
                        msg
                    }
                )
            }
            "DEEP_RESEARCH" -> {
                val convId = _activeConversationId.value
                val topic = action.payload.trim()
                val preferredModel = prefs.current().preferredModel
                UltronDeepResearchEngine.runResearch(
                    topic = topic,
                    webIntel = webIntel,
                    subQuestionsGenerator = { t -> aiEngine.generateDeepResearchSubQuestions(t, preferredModel) },
                    synthesizer = { t, qs, ev, srcs -> aiEngine.synthesizeDeepResearchReport(t, qs, ev, srcs, preferredModel) }
                ).fold(
                    onSuccess = { report ->
                        runCatching {
                            db.researchEntryDao().insert(
                                ResearchEntryEntity(
                                    topic = report.topic,
                                    summary = report.summary,
                                    verifiedFacts = report.keyPoints.joinToString("\n"),
                                    inferences = report.subQuestions.joinToString("\n"),
                                    citations = report.sources.joinToString("\n") { "${it.title}: ${it.url}" }
                                )
                            )
                        }
                        if (convId != null) {
                            db.messageDao().insert(
                                MessageEntity(
                                    conversationId = convId,
                                    role = "model",
                                    content = DeepResearchCardCodec.encode(report),
                                    actionBadge = "DEEP_RESEARCH"
                                )
                            )
                        }
                        "Deep research ready: ${report.topic}"
                    },
                    onFailure = { err ->
                        val msg = UltronPhoneControlEngine.formatFailure(err.localizedMessage ?: "Deep research failed")
                        if (convId != null) {
                            db.messageDao().insert(
                                MessageEntity(conversationId = convId, role = "system", content = msg, actionBadge = "RESEARCH_FAIL")
                            )
                        }
                        msg
                    }
                )
            }
            "JOURNAL" -> {
                val convId = _activeConversationId.value
                val startOfDay = UltronDailyJournalEngine.startOfDayMillis()
                val notesAll = withContext(Dispatchers.IO) { db.noteDao().getAllSnapshot() }
                val cmdsToday = withContext(Dispatchers.IO) {
                    db.usageEventDao().getRecentSnapshot(200)
                        .filter { it.kind == "COMMAND" && it.timestamp >= startOfDay }
                        .map { it.detail }
                }
                val notesToday = notesAll.filter { it.kind == "NOTE" && it.createdAt >= startOfDay }.map { it.title }
                val remindersToday = notesAll.filter { it.kind == "REMINDER" && it.createdAt >= startOfDay }.map { it.title }
                val calEv = UltronProactiveBriefEngine.readNextCalendarEvent(appContext)
                val calSummary = if (calEv != null) calEv.title else "No calendar permission/upcoming event"
                val snap = UltronDailyJournalEngine.buildSnapshot(cmdsToday, notesToday, remindersToday, calSummary)
                val paragraph = aiEngine.writeDailyJournalParagraph(snap, prefs.current().preferredModel)
                db.memoryDao().insert(
                    MemoryEntity(
                        category = "JOURNAL",
                        keyLabel = "Journal ${snap.dateKey}",
                        value = paragraph
                    )
                )
                if (convId != null) {
                    db.messageDao().insert(
                        MessageEntity(
                            conversationId = convId,
                            role = "model",
                            content = "Daily Journal (${snap.dateKey}):\n\n$paragraph",
                            actionBadge = "DAILY_JOURNAL"
                        )
                    )
                }
                "Journal saved (${snap.dateKey})"
            }
            "TRACK_TOPIC" -> {
                val convId = _activeConversationId.value
                val topic = action.payload.trim()
                if (topic.isBlank()) {
                    UltronPhoneControlEngine.formatFailure("Topic required for TRACK_TOPIC")
                } else {
                    val headlines = UltronTopicTrackerEngine.fetchTopicHeadlines(topic, maxItems = 3).getOrDefault(emptyList())
                    val firstLink = headlines.firstOrNull()?.link.orEmpty()
                    UltronTopicTrackerEngine.upsertTopic(appContext, topic, firstLink)
                    val body = if (headlines.isNotEmpty()) {
                        "Tracking \"$topic\" on Google News RSS.\nLatest:\n" +
                            headlines.mapIndexed { i, h -> "${i + 1}. ${h.title}\n${h.link}" }.joinToString("\n")
                    } else {
                        "Tracking \"$topic\" on Google News RSS. Will notify when new stories arrive."
                    }
                    if (convId != null) {
                        db.messageDao().insert(
                            MessageEntity(conversationId = convId, role = "model", content = body, actionBadge = "TOPIC_TRACKER")
                        )
                    }
                    "Tracking: $topic"
                }
            }
            "FACT_CHECK" -> {
                val convId = _activeConversationId.value
                val claim = action.payload.trim()
                val preferredModel = prefs.current().preferredModel
                UltronFactCheckEngine.verifyClaim(
                    claim = claim,
                    webIntel = webIntel,
                    judge = { c, srcs -> aiEngine.verifyFactCheckClaim(c, srcs, preferredModel) }
                ).fold(
                    onSuccess = { res ->
                        if (convId != null) {
                            db.messageDao().insert(
                                MessageEntity(
                                    conversationId = convId,
                                    role = "model",
                                    content = FactCheckCardCodec.encode(res),
                                    actionBadge = "FACT_CHECK ${res.verdict}"
                                )
                            )
                        }
                        "Fact check: ${res.verdict}"
                    },
                    onFailure = { err ->
                        val msg = UltronPhoneControlEngine.formatFailure(err.localizedMessage ?: "Fact check failed")
                        if (convId != null) {
                            db.messageDao().insert(
                                MessageEntity(conversationId = convId, role = "system", content = msg, actionBadge = "FACT_CHECK_FAIL")
                            )
                        }
                        msg
                    }
                )
            }
            "LIVE_TRANSLATE" -> {
                val convId = _activeConversationId.value
                UltronLiveTranslateEngine.parseCommand(action.payload).fold(
                    onSuccess = { enable ->
                        val hasMic = deviceController.telemetry.value.hasMicPermission
                        _liveTranslateState.value = _liveTranslateState.value.copy(isActive = enable)
                        val msg = if (enable) {
                            if (hasMic) "Live Translate started (Bangla <-> English). Speak or send a line to translate."
                            else "Live Translate active — missing permission: Microphone (RECORD_AUDIO). Type text to translate or grant mic."
                        } else {
                            "Live Translate stopped."
                        }
                        if (convId != null) {
                            db.messageDao().insert(
                                MessageEntity(conversationId = convId, role = "model", content = msg, actionBadge = if (enable) "LIVE_TRANSLATE ON" else "LIVE_TRANSLATE OFF")
                            )
                        }
                        if (enable) "Live Translate ON" else "Live Translate OFF"
                    },
                    onFailure = { err ->
                        UltronPhoneControlEngine.formatFailure(err.localizedMessage ?: "Use START or STOP")
                    }
                )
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
                        mediaManager.closeAndReleaseVideo()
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
                val matches = findAllMatchingManagedFiles(action.payload)
                matches.firstOrNull()?.let { _selectedManagedFile.value = it }
                if (matches.isNotEmpty()) {
                    "Files matched: ${matches.size} (${matches.first().name})"
                } else {
                    "No matching file found for '${action.payload}' — link external folder via SAF if needed"
                }
            }
            "FIND_AND_DELETE_FILE" -> {
                val res = requestFindAndDeleteFile(action.payload)
                res
            }
            "PREPARE_VIDEO_UPLOAD" -> {
                val parts = action.payload.split("::").map { it.trim() }
                val app = parts.getOrNull(0).orEmpty().ifBlank { "Instagram" }
                val query = parts.getOrNull(1).orEmpty()
                prepareVideoUploadMission(targetApp = app, videoQuery = query)
                "Preparing video upload for $app (review before posting)"
            }
            "ORGANIZE_DOWNLOADS" -> {
                organizeDownloadsMission()
                "Organizing Vault/Downloads into category folders"
            }
            "SPAM_AUDIT" -> {
                runSpamAuditMission()
                "Auditing stored notifications for spam and scams"
            }
            "WHATSAPP_REPLY_DRAFT" -> {
                draftWhatsAppReplyMission(hint = action.payload)
                "Drafting WhatsApp reply (will NOT send automatically)"
            }
            "AUTONOMOUS_SCREEN_TASK" -> {
                val parts = action.payload.split("::").map { it.trim() }
                val app = parts.getOrNull(0).orEmpty()
                val goal = parts.getOrNull(1).orEmpty().ifBlank { action.payload }
                runAutonomousScreenMission(targetApp = app, goal = goal)
                "Started autonomous screen mission for ${app.ifBlank { "current app" }}"
            }
            "EMERGENCY_STOP" -> {
                executeEmergencyStop(spokenFeedback = false)
                "Emergency stop activated"
            }
            "CREATE_FOLDER" -> {
                val folderName = action.payload.trim().ifBlank { "New Folder" }
                val created = createVaultFolderInDir(folderName, fileEngine.vaultDir)
                if (created.isSuccess) "Created folder '$folderName'" else "Folder creation failed: ${created.exceptionOrNull()?.localizedMessage}"
            }
            "RENAME_FILE" -> {
                val parts = action.payload.split("::").map { it.trim() }
                if (parts.size >= 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                    val match = findAllMatchingManagedFiles(parts[0]).firstOrNull()
                    if (match != null) {
                        renameManagedFileAnywhere(match, parts[1])
                        "Renaming ${match.name} to ${parts[1]}"
                    } else "File '${parts[0]}' not found"
                } else "Rename format invalid"
            }
            "DELETE_SELECTED_FILE" -> {
                val requested = action.payload.trim()
                val useSpecific = requested.isNotBlank() && !requested.equals("CONFIRM", ignoreCase = true)
                val target = if (useSpecific) {
                    findAllMatchingManagedFiles(requested).firstOrNull()
                } else {
                    _selectedManagedFile.value ?: (_vaultFiles.value + _safFiles.value).firstOrNull()
                }
                if (target != null) {
                    _selectedManagedFile.value = target
                    _pendingAction.value = PendingSensitiveAction.DeleteFile(target)
                    "Confirmation requested to delete ${target.name}"
                } else if (useSpecific) {
                    "No file matched '$requested'"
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

    private fun safetyClassFor(pending: PendingSensitiveAction): SafetyActionClass = when (pending) {
        is PendingSensitiveAction.DialCall -> SafetyActionClass.DIAL_CALL
        is PendingSensitiveAction.SendSms -> SafetyActionClass.SMS_DRAFT
        is PendingSensitiveAction.OpenWhatsAppDraft -> SafetyActionClass.WHATSAPP_DRAFT
        is PendingSensitiveAction.SendWhatsApp -> SafetyActionClass.WHATSAPP_SEND
        is PendingSensitiveAction.DraftEmail -> SafetyActionClass.EMAIL_DRAFT
        is PendingSensitiveAction.SendGmail -> SafetyActionClass.GMAIL_SEND
        is PendingSensitiveAction.DeleteFile -> SafetyActionClass.DELETE_FILE
    }

    private suspend fun executePendingSensitiveAction(pending: PendingSensitiveAction): Pair<String, String> = when (pending) {
        is PendingSensitiveAction.DialCall -> {
            val res = UltronPhoneControlEngine.placeCallVerified(appContext, pending.target, pending.target)
            if (res.missingPermission != null && res.banglaPermissionReason != null) {
                _pendingPermissionPrompt.value = res.missingPermission to res.banglaPermissionReason
            }
            res.message to res.badge
        }
        is PendingSensitiveAction.SendSms -> {
            val res = UltronPhoneControlEngine.openSmsDraftVerified(appContext, pending.recipient, pending.body)
            res.message to res.badge
        }
        is PendingSensitiveAction.OpenWhatsAppDraft -> {
            val res = UltronPhoneControlEngine.openWhatsAppDraftVerified(appContext, pending.target, pending.message)
            res.message to res.badge
        }
        is PendingSensitiveAction.SendWhatsApp -> {
            val res = UltronPhoneControlEngine.sendWhatsAppDirectVerified(appContext, pending.target, pending.message)
            if (res.missingPermission != null && res.banglaPermissionReason != null) {
                _pendingPermissionPrompt.value = res.missingPermission to res.banglaPermissionReason
            }
            res.message to res.badge
        }
        is PendingSensitiveAction.DraftEmail -> {
            val ok = appLauncher.openEmailDraft(pending.recipient, pending.subject, pending.body)
            if (ok) "Right away, Sir — opened email draft to ${pending.recipient}." to "EMAIL DRAFT"
            else UltronPhoneControlEngine.formatFailure("No email app handled mailto:") to "FAIL"
        }
        is PendingSensitiveAction.SendGmail -> {
            apiHub.sendGmailMessage(pending.recipient, pending.subject, pending.body).fold(
                onSuccess = { msg -> msg to "GMAIL SENT" },
                onFailure = { err -> UltronPhoneControlEngine.formatFailure(err.localizedMessage ?: "Gmail send failed") to "FAIL" }
            )
        }
        is PendingSensitiveAction.DeleteFile -> {
            deleteManagedFile(pending.item)
            "Done, Sir — deleted ${pending.item.name}." to "DELETED"
        }
    }

    private suspend fun handleSmartSensitiveAction(
        pending: PendingSensitiveAction,
        explicitTargetGiven: Boolean,
        summaryLabel: String
    ): Pair<String, String> {
        val actionClass = safetyClassFor(pending)
        lastSensitiveActionClass = actionClass
        val currentRules = SafetyRuleState.fromJson(prefs.current().smartSafetyRulesJson)
        return when (UltronSmartSafetyEngine.evaluateRisk(actionClass, explicitTargetGiven, currentRules)) {
            ActionRiskTier.SAFE, ActionRiskTier.EXPLICIT_DIRECT -> {
                executePendingSensitiveAction(pending)
            }
            ActionRiskTier.BLOCKED_SUPPRESSED -> {
                "Skipped, Sir — you cancelled ${actionClass.displayLabel} twice before." to "SKIPPED"
            }
            ActionRiskTier.RISKY_CONFIRM_ONCE -> {
                voiceConfirmRetryCount = 0
                _pendingAction.value = pending
                val prompt = UltronSmartSafetyEngine.buildSpokenConfirmPrompt(
                    summaryLabel,
                    prefs.current().aiLanguage
                )
                speakBriefLine(prompt)
                prompt to "CONFIRM ONCE"
            }
        }
    }

    private fun speakBriefLine(text: String) {
        val s = settings.value
        if (!s.autoSpeakReplies) return
        voiceEngine.speak(
            text = text,
            languageTag = UltronPhoneControlEngine.detectTtsLocaleTag(text),
            preferredVoiceName = s.selectedVoiceName,
            speed = s.speechSpeed,
            pitch = s.speechPitch,
            volume = s.voiceVolume
        )
    }

    fun confirmPendingAction() {
        val pending = _pendingAction.value ?: return
        _pendingAction.value = null
        voiceConfirmRetryCount = 0
        val cls = safetyClassFor(pending)
        lastSensitiveActionClass = cls
        val nextRules = UltronSmartSafetyEngine.recordConfirm(
            SafetyRuleState.fromJson(settings.value.smartSafetyRulesJson),
            cls
        )
        updateSettings { it.copy(smartSafetyRulesJson = nextRules.toJson()) }
        viewModelScope.launch {
            val resultMsg = executePendingSensitiveAction(pending)
            val convId = _activeConversationId.value
            if (convId != null) {
                db.messageDao().insert(
                    MessageEntity(
                        conversationId = convId,
                        role = "model",
                        content = resultMsg.first,
                        actionBadge = resultMsg.second
                    )
                )
            }
            refreshMissingPermissions()
            speakBriefLine(resultMsg.first)
        }
    }

    fun dismissPendingAction() {
        val pending = _pendingAction.value
        _pendingAction.value = null
        voiceConfirmRetryCount = 0
        if (pending != null) {
            val cls = safetyClassFor(pending)
            val nextRules = UltronSmartSafetyEngine.recordCancel(
                SafetyRuleState.fromJson(settings.value.smartSafetyRulesJson),
                cls
            )
            updateSettings { it.copy(smartSafetyRulesJson = nextRules.toJson()) }
        }
    }

    fun resetSmartSafetyRules() {
        updateSettings { it.copy(smartSafetyRulesJson = "") }
        showBanner("Smart Safety learned rules cleared, Sir.")
    }

    fun refreshMissingPermissions() {
        _missingPermissions.value = UltronPhoneControlEngine.getMissingPermissions(appContext)
    }

    fun dismissPermissionPrompt() {
        _pendingPermissionPrompt.value = null
    }

    fun clearQuickFallbackOptions() {
        _quickFallbackOptions.value = emptyList()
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
            voiceEngine.repeatLast(
                s.voiceLanguage,
                s.selectedVoiceName,
                s.speechSpeed,
                s.speechPitch,
                s.voiceVolume,
                geminiVoiceName = s.geminiVoiceName,
                useGeminiTts = s.useGeminiTts
            )
        }
    }

    private fun speakIfAllowed(text: String) {
        viewModelScope.launch {
            val s = prefs.current()
            if (s.autoSpeakReplies) {
                voiceEngine.speak(
                    text,
                    s.voiceLanguage,
                    s.selectedVoiceName,
                    s.speechSpeed,
                    s.speechPitch,
                    s.voiceVolume,
                    geminiVoiceName = s.geminiVoiceName,
                    useGeminiTts = s.useGeminiTts
                )
            }
        }
    }

    fun previewGeminiVoice(voiceName: String, speed: Float) {
        viewModelScope.launch {
            val s = prefs.current()
            voiceEngine.previewGeminiVoice(
                voiceName = voiceName,
                speed = speed.coerceIn(0.5f, 2.0f),
                languageTag = s.voiceLanguage,
                volume = s.voiceVolume
            )
        }
    }

    fun confirmGeminiVoice(voiceName: String, speed: Float) {
        val safeVoice = GeminiTtsEngine.resolveValidVoiceName(voiceName)
        val safeSpeed = speed.coerceIn(0.5f, 2.0f)
        viewModelScope.launch {
            prefs.update { it.copy(geminiVoiceName = safeVoice, speechSpeed = safeSpeed, useGeminiTts = true) }
            val s = prefs.current()
            voiceEngine.previewGeminiVoice(
                voiceName = safeVoice,
                speed = safeSpeed,
                languageTag = s.voiceLanguage,
                volume = s.voiceVolume
            )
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
                volume = s.voiceVolume,
                geminiVoiceName = s.geminiVoiceName,
                useGeminiTts = s.useGeminiTts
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

    fun compareBitmaps(bitmapA: Bitmap, bitmapB: Bitmap, prompt: String) {
        viewModelScope.launch {
            _visionState.value = VisionUiState(isAnalyzing = true, analysisText = "", errorMessage = null)
            try {
                val s = prefs.current()
                val scaledA = scaleBitmapIfNeeded(bitmapA, 1024)
                val scaledB = scaleBitmapIfNeeded(bitmapB, 1024)
                val finalText = aiEngine.compareImagesStream(
                    preferredModel = s.preferredModel,
                    bitmapA = scaledA,
                    bitmapB = scaledB,
                    prompt = prompt,
                    aiLanguage = s.aiLanguage,
                    onPartialText = { partial ->
                        _visionState.value = VisionUiState(isAnalyzing = true, analysisText = partial)
                    }
                )
                _visionState.value = VisionUiState(isAnalyzing = false, analysisText = finalText)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Vision comparison failed", e)
                _visionState.value = VisionUiState(
                    isAnalyzing = false,
                    errorMessage = e.localizedMessage ?: "Visual comparison failed."
                )
            }
        }
    }

    fun saveVisionTextAsNote(titlePrefix: String = "Vision Capture") {
        val text = _visionState.value.analysisText.trim()
        if (text.isBlank()) return
        addNote("NOTE", "$titlePrefix: ${text.take(90)}", text)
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
        runCatching {
            val cal = java.util.Calendar.getInstance()
            db.usageEventDao().insert(
                UsageEventEntity(
                    kind = "APP_OPEN",
                    packageName = packageName,
                    appLabel = label,
                    hourOfDay = cal.get(java.util.Calendar.HOUR_OF_DAY),
                    dayOfWeek = cal.get(java.util.Calendar.DAY_OF_WEEK)
                )
            )
        }
    }

    // ---- Memory / Notes / Reminders ----

    fun addMemory(category: String, keyLabel: String, value: String, priority: Int = 1, ttlMillis: Long? = null) {
        if (keyLabel.isBlank() || value.isBlank()) return
        viewModelScope.launch {
            when (val outcome = UltronMemoryEngine.saveMemoryChecked(db.memoryDao(), category, keyLabel, value, priority, ttlMillis)) {
                is MemorySaveOutcome.Inserted -> showBanner("Memory archived (${outcome.entity.category}).")
                is MemorySaveOutcome.MergedDuplicate -> showBanner("Merged with existing memory '${outcome.entity.keyLabel}'.")
                is MemorySaveOutcome.RejectedSensitive -> showBanner(outcome.reason)
            }
        }
    }

    fun consolidateAndPruneMemories() {
        viewModelScope.launch {
            val (expired, merged) = UltronMemoryEngine.pruneAndConsolidate(db.memoryDao())
            showBanner("Memory maintenance: removed $expired expired, merged $merged duplicate(s).")
        }
    }

    fun updateMemory(memory: MemoryEntity) {
        viewModelScope.launch {
            if (UltronSecretSanitizer.containsSensitiveSecret("${memory.keyLabel} ${memory.value}")) {
                showBanner("Blocked storing plaintext password, OTP, or token inside Memory.")
                return@launch
            }
            db.memoryDao().update(memory.copy(updatedAt = System.currentTimeMillis()))
        }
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

    fun refreshSystemBridgeReport() = expansion.refreshSystemBridgeReport()
    fun setOperatingMode(mode: UltronOperatingMode, confirmRoot: Boolean = false) =
        expansion.setOperatingMode(mode, confirmRoot)
    fun runControlledRootProbe(command: String) = expansion.runControlledRootProbe(command)
    fun startGoogleOAuthPkce(clientId: String) = expansion.startGoogleOAuthPkce(clientId)
    fun saveDirectApiConnection(providerId: String, displayName: String, accountLabel: String, scopes: String, token: String) =
        expansion.saveDirectApiConnection(providerId, displayName, accountLabel, scopes, token)
    fun saveExternalAiProviderConfig(providerType: String, endpointUrl: String, modelName: String, apiKey: String) =
        expansion.saveExternalAiProviderConfig(providerType, endpointUrl, modelName, apiKey)
    fun verifyOAuthConnection(providerId: String) = expansion.verifyOAuthConnection(providerId)
    fun disconnectOAuthProvider(providerId: String) = expansion.disconnectOAuthProvider(providerId)
    fun fetchGoogleCalendarSample() = expansion.fetchGoogleCalendarSample()
    fun fetchGoogleDriveSample() = expansion.fetchGoogleDriveSample()
    fun syncEncryptedMemoriesToDrive(passphrase: String = "ultron-key") = expansion.syncEncryptedMemoriesToDrive(passphrase)
    fun fetchOpenMeteoWeather(city: String) = expansion.fetchOpenMeteoWeather(city)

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

    fun addAutomation(
        name: String,
        triggerType: String,
        actionType: String,
        parameter: String,
        scheduledTime: String,
        conditionType: String = "ANY",
        delaySeconds: Int = 0
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            db.automationDao().insert(
                AutomationEntity(
                    name = name.trim(),
                    triggerType = triggerType,
                    actionType = actionType,
                    parameter = parameter.trim(),
                    scheduledTime = scheduledTime.ifBlank { "08:00" },
                    isEnabled = true,
                    conditionType = conditionType.ifBlank { "ANY" },
                    delaySeconds = delaySeconds.coerceIn(0, 300)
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

    fun clearAutomationLogs() {
        viewModelScope.launch(Dispatchers.IO) {
            db.automationLogDao().clearAll()
        }
    }

    fun runAutomationNow(rule: AutomationEntity) {
        viewModelScope.launch {
            val (pct, charging) = AutomationConditionEvaluator.readBatteryState(appContext)
            val wifi = AutomationConditionEvaluator.isWifiConnectedNow(appContext)
            val (ok, reason) = AutomationConditionEvaluator.evaluate(rule.conditionType, pct, charging, wifi)
            if (!ok) {
                withContext(Dispatchers.IO) {
                    db.automationLogDao().insert(
                        AutomationLogEntity(
                            ruleId = rule.id,
                            ruleName = rule.name,
                            status = "SKIPPED_CONDITION",
                            details = reason
                        )
                    )
                }
                showBanner(reason)
                return@launch
            }
            if (rule.delaySeconds > 0) {
                showBanner("Automation '${rule.name}' waiting ${rule.delaySeconds}s...")
                delay(rule.delaySeconds * 1000L)
            }
            db.automationDao().update(rule.copy(lastRunAt = System.currentTimeMillis()))
            val summary = when (rule.actionType) {
                "BRIEFING" -> {
                    runDailyBriefing()
                    "Executed daily briefing."
                }
                "FLASHLIGHT" -> {
                    deviceController.toggleFlashlight()
                    "Toggled flashlight."
                }
                "OPEN_APP" -> {
                    val (launched, label) = appLauncher.launchByNaturalName(rule.parameter)
                    if (launched) "Launched $label." else "App not found: ${rule.parameter}"
                }
                "MULTI" -> {
                    runMultiStepPlan(rule.parameter)
                }
                else -> {
                    if (";" in rule.parameter) {
                        runMultiStepPlan(rule.parameter)
                    } else {
                        val t = deviceController.refresh()
                        val text = rule.parameter.ifBlank { "Battery at ${t.batteryPercent} percent, network ${t.networkType}." }
                        showBanner(text)
                        speakIfAllowed(text)
                        text
                    }
                }
            }
            withContext(Dispatchers.IO) {
                db.automationLogDao().insert(
                    AutomationLogEntity(
                        ruleId = rule.id,
                        ruleName = rule.name,
                        status = "EXECUTED",
                        details = summary.take(240)
                    )
                )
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
            val hasMic = UltronAssistantRoleHelper.hasPermission(appContext, android.Manifest.permission.RECORD_AUDIO)
            if (enabled && hasMic) {
                JarvisAssistantService.start(appContext)
                showBanner("Standby foreground service started.")
            } else {
                JarvisAssistantService.stop(appContext)
                if (enabled) showBanner("Grant Microphone permission first.")
            }
        }
    }

    fun setAlwaysOnWakeMode(enabled: Boolean) {
        viewModelScope.launch {
            prefs.update {
                it.copy(
                    wakeWordEnabled = enabled || it.wakeWordEnabled,
                    wakePrivacyMuted = if (enabled) false else it.wakePrivacyMuted,
                    wakeListeningMode = if (enabled) "ALWAYS" else "SCREEN_ON"
                )
            }
            val hasMic = UltronAssistantRoleHelper.hasPermission(appContext, android.Manifest.permission.RECORD_AUDIO)
            if (enabled && hasMic) {
                JarvisAssistantService.start(appContext)
                showBanner("Always-on 'Hey Ultron' active. Keep Battery Saver OFF.")
            } else if (enabled) {
                showBanner("Grant Microphone permission first.")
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
            taskController.awaitCheckpoint()
            _reasoningState.value = _reasoningState.value.copy(
                stage = ReasoningStage.EXECUTING,
                primaryAgent = step.agent,
                progressSummary = "Step ${step.order}/${steps.size}: ${step.title.take(40)}",
                lastUpdatedMs = System.currentTimeMillis()
            )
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
                taskController.awaitCheckpoint()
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

    fun modifyPausedInstructionAndReplan(newInstruction: String) {
        if (newInstruction.isBlank()) return
        cancelOngoingTask(spokenFeedback = false)
        viewModelScope.launch {
            delay(150L)
            executePlanFromUi(newInstruction)
        }
    }

    fun scheduleFutureCommand(commandText: String, delayMinutes: Long) {
        val clean = commandText.trim()
        if (clean.isBlank()) return
        val mins = delayMinutes.coerceIn(1L, 10_080L)
        JarvisReminderWorker.scheduleCommandWork(appContext, clean, mins)
        addNote("REMINDER", "Scheduled command: $clean", "Runs when notification tapped after $mins min", mins)
        showBanner("Command scheduled in $mins min via WorkManager.")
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

    private fun focusWindowMap(
        map: MutableMap<UltronFloatingWindowType, UltronFloatingWindowState>,
        focusedType: UltronFloatingWindowType?
    ) {
        map.keys.toList().forEach { k ->
            val st = map[k] ?: return@forEach
            val shouldFocus = k == focusedType
            if (st.isFocused != shouldFocus) {
                map[k] = st.copy(isFocused = shouldFocus)
            }
        }
    }

    fun openFloatingWindow(type: UltronFloatingWindowType) {
        topFloatingZ += 1f
        val curMap = _floatingWindows.value.toMutableMap()
        val existing = curMap[type]
        val base = existing ?: restoreWindowLayout(type)
        val openSiblings = curMap.values.count { it.isOpen && !it.isMinimized && it.type != type }
        val defaultX = if (existing != null && existing.isOpen) existing.xPx else (24f + (openSiblings % 4) * 90f)
        val defaultY = if (existing != null && existing.isOpen) existing.yPx else (16f + (openSiblings % 3) * 32f)
        focusWindowMap(curMap, null)
        val nextLifecycle = when {
            existing == null -> com.example.engine.UltronWindowLifecycleState.OPEN
            existing.isMinimized -> com.example.engine.UltronWindowLifecycleState.RESTORED
            existing.isMaximized -> com.example.engine.UltronWindowLifecycleState.MAXIMIZED
            else -> com.example.engine.UltronWindowLifecycleState.OPEN
        }
        curMap[type] = base.copy(
            windowId = if (existing == null || !existing.isOpen) "${type.name}_${java.util.UUID.randomUUID().toString().take(8)}" else existing.windowId,
            isOpen = true,
            isMinimized = false,
            isFocused = true,
            lifecycleState = nextLifecycle,
            xPx = defaultX,
            yPx = defaultY,
            zOrder = topFloatingZ,
            desktopId = _activeDesktopId.value
        )
        _floatingWindows.value = curMap
    }

    fun focusFloatingWindow(type: UltronFloatingWindowType) {
        val curMap = _floatingWindows.value.toMutableMap()
        val existing = curMap[type] ?: return
        topFloatingZ += 1f
        focusWindowMap(curMap, null)
        val nextLifecycle = if (existing.isMinimized) com.example.engine.UltronWindowLifecycleState.RESTORED
        else if (existing.isMaximized) com.example.engine.UltronWindowLifecycleState.MAXIMIZED
        else com.example.engine.UltronWindowLifecycleState.OPEN
        curMap[type] = existing.copy(
            isOpen = true,
            isMinimized = false,
            isFocused = true,
            lifecycleState = nextLifecycle,
            zOrder = topFloatingZ
        )
        _floatingWindows.value = curMap
    }

    fun minimizeFloatingWindow(type: UltronFloatingWindowType) {
        val curMap = _floatingWindows.value.toMutableMap()
        val existing = curMap[type] ?: return
        if (type == UltronFloatingWindowType.MEDIA_PLAYER && !settings.value.backgroundPlaybackOnMinimize) {
            mediaManager.pauseAudio()
        }
        val preservePrev = existing.isMaximized || existing.snapMode != "NONE"
        curMap[type] = existing.copy(
            isOpen = true,
            isMinimized = true,
            isMaximized = false,
            isFocused = false,
            lifecycleState = com.example.engine.UltronWindowLifecycleState.MINIMIZED,
            previousXPx = if (preservePrev) existing.previousXPx else existing.xPx,
            previousYPx = if (preservePrev) existing.previousYPx else existing.yPx,
            previousWidthDp = if (preservePrev) existing.previousWidthDp else existing.widthDp,
            previousHeightDp = if (preservePrev) existing.previousHeightDp else existing.heightDp
        )
        // Promote top remaining visible window to focused
        val nextTop = curMap.values.filter { it.isOpen && !it.isMinimized }.maxByOrNull { it.zOrder }?.type
        focusWindowMap(curMap, nextTop)
        _floatingWindows.value = curMap
    }

    fun toggleMaximizeFloatingWindow(type: UltronFloatingWindowType) {
        topFloatingZ += 1f
        val curMap = _floatingWindows.value.toMutableMap()
        val existing = curMap[type] ?: return
        val currentlySnappedOrMax = existing.isMaximized || existing.snapMode != "NONE"
        val nextMax = !(existing.isMaximized || existing.snapMode == "MAX")
        focusWindowMap(curMap, null)
        curMap[type] = if (nextMax) {
            existing.copy(
                isOpen = true,
                isMinimized = false,
                isMaximized = true,
                isFocused = true,
                lifecycleState = com.example.engine.UltronWindowLifecycleState.MAXIMIZED,
                snapMode = "MAX",
                previousXPx = if (currentlySnappedOrMax) existing.previousXPx else existing.xPx,
                previousYPx = if (currentlySnappedOrMax) existing.previousYPx else existing.yPx,
                previousWidthDp = if (currentlySnappedOrMax) existing.previousWidthDp else existing.widthDp,
                previousHeightDp = if (currentlySnappedOrMax) existing.previousHeightDp else existing.heightDp,
                zOrder = topFloatingZ
            )
        } else {
            existing.copy(
                isOpen = true,
                isMinimized = false,
                isMaximized = false,
                isFocused = true,
                lifecycleState = com.example.engine.UltronWindowLifecycleState.RESTORED,
                snapMode = "NONE",
                xPx = existing.previousXPx,
                yPx = existing.previousYPx,
                widthDp = existing.previousWidthDp.coerceIn(type.minWidthDp, 1200),
                heightDp = existing.previousHeightDp.coerceIn(type.minHeightDp, 760),
                zOrder = topFloatingZ
            )
        }
        _floatingWindows.value = curMap
    }

    fun restoreSmallWindow(type: UltronFloatingWindowType) {
        topFloatingZ += 1f
        val curMap = _floatingWindows.value.toMutableMap()
        val existing = curMap[type] ?: return
        focusWindowMap(curMap, null)
        val updated = existing.copy(
            isOpen = true,
            isMinimized = false,
            isMaximized = false,
            isFocused = true,
            lifecycleState = com.example.engine.UltronWindowLifecycleState.RESTORED,
            snapMode = "NONE",
            widthDp = type.defaultWidthDp,
            heightDp = type.defaultHeightDp,
            zOrder = topFloatingZ
        )
        curMap[type] = updated
        _floatingWindows.value = curMap
        persistWindowLayout(updated)
    }

    /**
     * Truly closes a floating window:
     * 1. Marks CLOSING and releases associated media/resources (respecting keepAudioOnClose).
     * 2. Persists only layout geometry (never open state).
     * 3. Removes the window instance from the active registry & taskbar so it cannot stay minimized.
     */
    fun closeFloatingWindow(type: UltronFloatingWindowType) {
        val curMap = _floatingWindows.value.toMutableMap()
        val existing = curMap[type] ?: return
        curMap[type] = existing.copy(
            lifecycleState = com.example.engine.UltronWindowLifecycleState.CLOSING,
            isFocused = false
        )
        _floatingWindows.value = curMap.toMap()

        when (type) {
            UltronFloatingWindowType.MEDIA_PLAYER -> {
                if (!settings.value.keepAudioOnClose) {
                    mediaManager.closeAndReleaseAudio()
                }
            }
            UltronFloatingWindowType.VIDEO_PLAYER -> {
                mediaManager.closeAndReleaseVideo()
            }
            else -> Unit
        }

        val layoutToSave = if (existing.isMaximized || existing.snapMode != "NONE") {
            existing.copy(
                xPx = existing.previousXPx,
                yPx = existing.previousYPx,
                widthDp = existing.previousWidthDp,
                heightDp = existing.previousHeightDp
            )
        } else existing
        persistWindowLayout(layoutToSave)

        curMap.remove(type)
        val nextTop = curMap.values.filter { it.isOpen && !it.isMinimized }.maxByOrNull { it.zOrder }?.type
        focusWindowMap(curMap, nextTop)
        _floatingWindows.value = curMap
    }

    fun moveFloatingWindow(type: UltronFloatingWindowType, newX: Float, newY: Float) {
        val curMap = _floatingWindows.value.toMutableMap()
        val existing = curMap[type] ?: return
        val updated = existing.copy(
            xPx = newX,
            yPx = newY,
            previousXPx = newX,
            previousYPx = newY,
            isMaximized = false,
            snapMode = "NONE",
            lifecycleState = com.example.engine.UltronWindowLifecycleState.OPEN
        )
        curMap[type] = updated
        _floatingWindows.value = curMap
        persistWindowLayout(updated)
    }

    fun resizeFloatingWindow(type: UltronFloatingWindowType, newWidthDp: Int, newHeightDp: Int) {
        val curMap = _floatingWindows.value.toMutableMap()
        val existing = curMap[type] ?: return
        val w = newWidthDp.coerceIn(type.minWidthDp, 1200)
        val h = newHeightDp.coerceIn(type.minHeightDp, 760)
        val updated = existing.copy(
            widthDp = w,
            heightDp = h,
            previousWidthDp = w,
            previousHeightDp = h,
            isMaximized = false,
            snapMode = "NONE",
            lifecycleState = com.example.engine.UltronWindowLifecycleState.OPEN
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
        val w = newWidthDp.coerceIn(type.minWidthDp, 1200)
        val h = newHeightDp.coerceIn(type.minHeightDp, 760)
        val updated = existing.copy(
            xPx = newX,
            yPx = newY,
            widthDp = w,
            heightDp = h,
            previousXPx = newX,
            previousYPx = newY,
            previousWidthDp = w,
            previousHeightDp = h,
            isMaximized = false,
            snapMode = "NONE",
            lifecycleState = com.example.engine.UltronWindowLifecycleState.OPEN
        )
        curMap[type] = updated
        _floatingWindows.value = curMap
        persistWindowLayout(updated)
    }

    fun centerFloatingWindow(
        type: UltronFloatingWindowType,
        areaWidthPx: Float,
        areaHeightPx: Float,
        density: Float
    ) {
        val curMap = _floatingWindows.value.toMutableMap()
        val existing = curMap[type] ?: return
        val wPx = existing.widthDp * density
        val hPx = existing.heightDp * density
        val cx = ((areaWidthPx - wPx) / 2f).coerceAtLeast(0f)
        val cy = ((areaHeightPx - hPx) / 2f).coerceAtLeast(0f)
        topFloatingZ += 1f
        focusWindowMap(curMap, null)
        val updated = existing.copy(
            xPx = cx,
            yPx = cy,
            previousXPx = cx,
            previousYPx = cy,
            isMaximized = false,
            isMinimized = false,
            isFocused = true,
            snapMode = "NONE",
            lifecycleState = com.example.engine.UltronWindowLifecycleState.RESTORED,
            zOrder = topFloatingZ
        )
        curMap[type] = updated
        _floatingWindows.value = curMap
        persistWindowLayout(updated)
    }

    fun snapFloatingWindow(type: UltronFloatingWindowType, snapMode: String) {
        val curMap = _floatingWindows.value.toMutableMap()
        val existing = curMap[type] ?: return
        val normalized = runCatching { com.example.engine.WindowSnapZone.valueOf(snapMode.uppercase()).name }
            .getOrDefault("NONE")
        val wasSnapped = existing.isMaximized || existing.snapMode != "NONE"
        topFloatingZ += 1f
        focusWindowMap(curMap, null)
        curMap[type] = if (normalized == "NONE") {
            existing.copy(
                snapMode = "NONE",
                isMaximized = false,
                isMinimized = false,
                isFocused = true,
                lifecycleState = com.example.engine.UltronWindowLifecycleState.RESTORED,
                xPx = existing.previousXPx,
                yPx = existing.previousYPx,
                widthDp = existing.previousWidthDp.coerceIn(type.minWidthDp, 1200),
                heightDp = existing.previousHeightDp.coerceIn(type.minHeightDp, 760),
                zOrder = topFloatingZ
            )
        } else {
            existing.copy(
                snapMode = normalized,
                isMaximized = normalized == "MAX",
                isMinimized = false,
                isFocused = true,
                lifecycleState = if (normalized == "MAX") com.example.engine.UltronWindowLifecycleState.MAXIMIZED else com.example.engine.UltronWindowLifecycleState.OPEN,
                previousXPx = if (wasSnapped) existing.previousXPx else existing.xPx,
                previousYPx = if (wasSnapped) existing.previousYPx else existing.yPx,
                previousWidthDp = if (wasSnapped) existing.previousWidthDp else existing.widthDp,
                previousHeightDp = if (wasSnapped) existing.previousHeightDp else existing.heightDp,
                zOrder = topFloatingZ
            )
        }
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

    fun refreshFreeformCapabilities() {
        _deviceFreeformCaps.value = FreeformWindowHelper.inspectCapabilities(appContext)
        _freeformCompatRecords.value = freeformCompatStore.loadAll()
    }

    fun buildFreeformCompatReportText(): String {
        refreshFreeformCapabilities()
        return freeformCompatStore.buildReportText(_deviceFreeformCaps.value)
    }

    fun launchAppInFloatingMode(app: InstalledAppInfo) {
        val saved = _freeformCompatRecords.value[app.packageName]
        val report = FreeformWindowHelper.launchAppFloatingOrFallback(
            context = appContext,
            packageName = app.packageName,
            appLabel = app.label,
            launcherActivity = app.launcherActivity,
            offsetIndex = _floatingWindows.value.count { it.value.isOpen },
            savedRecord = saved,
            onRecordUpdated = { record ->
                freeformCompatStore.upsert(record)
                _freeformCompatRecords.value = freeformCompatStore.loadAll()
            }
        )
        if (report.launched) {
            viewModelScope.launch {
                recordAppUsage(app.packageName, app.label)
            }
        }
        showBanner(report.message)
    }

    fun applyArcReactorConfig(config: ArcReactorConfig) {
        updateSettings { it.copy(arcReactorConfigJson = config.serialize()) }
        showBanner("Arc Reactor updated: ${config.design.title}")
    }

    fun saveArcReactorPreset(config: ArcReactorConfig) {
        val current = ArcReactorConfig.deserializePresetList(settings.value.arcReactorPresetsJson)
        val updated = (listOf(config) + current.filterNot { it.presetName.equals(config.presetName, ignoreCase = true) }).take(10)
        updateSettings {
            it.copy(
                arcReactorConfigJson = config.serialize(),
                arcReactorPresetsJson = ArcReactorConfig.serializePresetList(updated)
            )
        }
        showBanner("Saved preset: ${config.presetName}")
    }

    fun deleteArcReactorPreset(config: ArcReactorConfig) {
        val current = ArcReactorConfig.deserializePresetList(settings.value.arcReactorPresetsJson)
        val updated = current.filterNot { it.presetName == config.presetName }
        updateSettings { it.copy(arcReactorPresetsJson = ArcReactorConfig.serializePresetList(updated)) }
        showBanner("Deleted preset: ${config.presetName}")
    }

    fun restoreDefaultArcReactor() {
        updateSettings { it.copy(arcReactorConfigJson = ArcReactorConfig.DEFAULT.serialize()) }
        showBanner("Arc Reactor restored to ULTRON Signature default.")
    }

    fun setFloatingAvatarEnabled(enabled: Boolean) {
        if (enabled && !UltronFloatingAvatarService.canOverlay(appContext)) {
            showBanner("Grant 'Display over other apps' permission to enable Floating Avatar mode.")
            return
        }
        if (enabled) {
            val started = UltronFloatingAvatarService.start(appContext)
            updateSettings { it.copy(floatingAvatarEnabled = started) }
            showBanner(if (started) "Floating ULTRON Avatar enabled." else "Unable to start floating avatar overlay.")
        } else {
            UltronFloatingAvatarService.stop(appContext)
            updateSettings { it.copy(floatingAvatarEnabled = false) }
            showBanner("Floating ULTRON Avatar stopped.")
        }
    }

    fun applyTheme(spec: UltronThemeSpec, showToast: Boolean = true) {
        updateSettings { s ->
            val recents = (listOf(spec.id) + s.recentThemeIds.split(",").filter { it.isNotBlank() && it != spec.id }).take(8)
            val syncedReactor = if (s.themeSyncReactor) {
                ArcReactorConfig.deserialize(s.arcReactorConfigJson).copy(
                    coreColorHex = spec.reactorCoreHex,
                    ringColorHex = spec.reactorRingHex
                ).serialize()
            } else {
                s.arcReactorConfigJson
            }
            val syncedEyeColor = if (s.themeSyncAvatar) {
                when (spec.id) {
                    "CRIMSON_REACTOR", "CRIMSON" -> "CRIMSON"
                    "EMERALD_QUANTUM", "EMERALD" -> "EMERALD"
                    "AMBER", "IRON_GOLD" -> "AMBER"
                    "VIOLET_SINGULARITY", "DARK_MATTER" -> "PURPLE"
                    "TITANIUM_SILVER", "OBSIDIAN_BLACK", "EXECUTIVE_DARK" -> "ICE"
                    else -> "CYAN"
                }
            } else {
                s.avatarEyeColor
            }
            s.copy(
                hudTheme = spec.id,
                activeThemeJson = spec.serialize(),
                recentThemeIds = recents.joinToString(","),
                arcReactorConfigJson = syncedReactor,
                avatarEyeColor = syncedEyeColor
            )
        }
        if (showToast) showBanner("Theme applied: ${spec.name}")
    }

    fun saveCustomTheme(spec: UltronThemeSpec) {
        val customId = if (spec.isBuiltIn || spec.id.isBlank()) "CUSTOM_${System.currentTimeMillis()}" else spec.id
        val normalized = spec.copy(id = customId, category = ThemeCategory.CUSTOM, isBuiltIn = false)
        val existing = UltronThemeSpec.deserializeList(settings.value.customThemesJson)
        val updated = (listOf(normalized) + existing.filterNot { it.id == customId }).take(24)
        updateSettings { s ->
            s.copy(
                hudTheme = normalized.id,
                activeThemeJson = normalized.serialize(),
                customThemesJson = UltronThemeSpec.serializeList(updated)
            )
        }
        showBanner("Saved custom theme: ${normalized.name}")
    }

    fun duplicateTheme(spec: UltronThemeSpec) {
        val copy = spec.copy(
            id = "CUSTOM_${System.currentTimeMillis()}",
            name = "${spec.name} Copy",
            category = ThemeCategory.CUSTOM,
            isBuiltIn = false
        )
        saveCustomTheme(copy)
    }

    fun renameCustomTheme(id: String, newName: String) {
        val clean = newName.trim().take(36)
        if (clean.isBlank()) return
        val existing = UltronThemeSpec.deserializeList(settings.value.customThemesJson)
        val updated = existing.map { if (it.id == id) it.copy(name = clean) else it }
        updateSettings { s ->
            val nextActive = if (s.hudTheme == id && s.activeThemeJson.isNotBlank()) {
                UltronThemeSpec.deserialize(s.activeThemeJson).copy(name = clean).serialize()
            } else s.activeThemeJson
            s.copy(customThemesJson = UltronThemeSpec.serializeList(updated), activeThemeJson = nextActive)
        }
        showBanner("Renamed theme to $clean")
    }

    fun deleteCustomTheme(id: String) {
        val existing = UltronThemeSpec.deserializeList(settings.value.customThemesJson)
        val updated = existing.filterNot { it.id == id }
        val deletingActive = settings.value.hudTheme == id
        updateSettings { s ->
            s.copy(
                customThemesJson = UltronThemeSpec.serializeList(updated),
                favoriteThemeIds = s.favoriteThemeIds - id,
                hudTheme = if (deletingActive) UltronThemeLibrary.ULTRON_SIGNATURE.id else s.hudTheme,
                activeThemeJson = if (deletingActive) UltronThemeLibrary.ULTRON_SIGNATURE.serialize() else s.activeThemeJson
            )
        }
        showBanner("Custom theme removed.")
    }

    fun toggleFavoriteTheme(id: String) {
        updateSettings { s ->
            val nextFavs = if (id in s.favoriteThemeIds) s.favoriteThemeIds - id else s.favoriteThemeIds + id
            s.copy(favoriteThemeIds = nextFavs)
        }
    }

    fun exportActiveThemeJson(): String {
        val s = settings.value
        return if (s.activeThemeJson.isNotBlank()) s.activeThemeJson
        else UltronThemeLibrary.resolveById(s.hudTheme, UltronThemeSpec.deserializeList(s.customThemesJson)).serialize()
    }

    fun importThemeJson(rawJson: String): Boolean {
        val parsed = runCatching {
            val trimmed = rawJson.trim()
            if (!trimmed.startsWith("{")) error("Invalid JSON object")
            UltronThemeSpec.deserialize(trimmed, UltronThemeLibrary.ULTRON_SIGNATURE).copy(
                id = "CUSTOM_${System.currentTimeMillis()}",
                category = ThemeCategory.CUSTOM,
                isBuiltIn = false
            )
        }.getOrNull() ?: return false
        saveCustomTheme(parsed)
        return true
    }

    fun resetThemeToDefault() {
        applyTheme(UltronThemeLibrary.ULTRON_SIGNATURE, showToast = false)
        showBanner("Theme reset to ULTRON Signature default.")
    }

    fun setThemeAvatarSync(enabled: Boolean) {
        updateSettings { it.copy(themeSyncAvatar = enabled) }
    }

    fun setThemeReactorSync(enabled: Boolean) {
        updateSettings { it.copy(themeSyncReactor = enabled) }
    }

    fun setPanelStyle(panelStyleId: String) {
        val clean = com.example.ui.theme.UltronPanelStyle.fromId(panelStyleId).id
        updateSettings { s ->
            val mode = com.example.ui.theme.UltronExperienceMode.fromId(s.activeExperienceMode)
            val updatedBundle = currentModeBundleFrom(s, mode).copy(panelStyle = clean).serialize()
            s.copy(
                panelStyle = clean,
                jarvisModeBundleJson = if (mode == com.example.ui.theme.UltronExperienceMode.JARVIS) updatedBundle else s.jarvisModeBundleJson,
                ultronModeBundleJson = if (mode == com.example.ui.theme.UltronExperienceMode.ULTRON) updatedBundle else s.ultronModeBundleJson
            )
        }
    }

    private fun currentModeBundleFrom(
        s: com.example.data.local.JarvisSettings,
        mode: com.example.ui.theme.UltronExperienceMode
    ): com.example.ui.theme.UltronModeBundle {
        val raw = if (mode == com.example.ui.theme.UltronExperienceMode.JARVIS) s.jarvisModeBundleJson else s.ultronModeBundleJson
        return com.example.ui.theme.UltronModeBundle.deserialize(raw, mode)
    }

    /**
     * Switches between JARVIS Mode and ULTRON Mode as a one-tap bundle while saving
     * the outgoing mode's user overrides and restoring the incoming mode's choices.
     */
    fun applyExperienceMode(targetMode: com.example.ui.theme.UltronExperienceMode) {
        updateSettings { s ->
            val prevMode = com.example.ui.theme.UltronExperienceMode.fromId(s.activeExperienceMode)
            val prevReactor = ArcReactorConfig.deserialize(s.arcReactorConfigJson)
            val savedOutgoing = com.example.ui.theme.UltronModeBundle(
                mode = prevMode,
                themeId = s.hudTheme,
                reactorDesign = prevReactor.design.name,
                reactorCoreHex = prevReactor.coreColorHex,
                reactorRingHex = prevReactor.ringColorHex,
                avatarStyle = s.avatarStyle,
                avatarEyeColor = s.avatarEyeColor,
                iconPackStyle = s.iconPackStyle,
                panelStyle = s.panelStyle,
                soundProfile = if (prevMode == com.example.ui.theme.UltronExperienceMode.JARVIS) "CALM" else "TACTICAL"
            ).serialize()

            val nextBundle = currentModeBundleFrom(s, targetMode)
            val customs = UltronThemeSpec.deserializeList(s.customThemesJson)
            val nextTheme = UltronThemeLibrary.resolveById(nextBundle.themeId, customs)
            val nextDesign = com.example.engine.ArcReactorDesign.entries.firstOrNull {
                it.name == nextBundle.reactorDesign
            } ?: prevReactor.design
            val nextReactor = prevReactor.copy(
                design = nextDesign,
                coreColorHex = nextBundle.reactorCoreHex,
                ringColorHex = nextBundle.reactorRingHex
            ).serialize()

            s.copy(
                activeExperienceMode = targetMode.id,
                jarvisModeBundleJson = if (prevMode == com.example.ui.theme.UltronExperienceMode.JARVIS) savedOutgoing else s.jarvisModeBundleJson,
                ultronModeBundleJson = if (prevMode == com.example.ui.theme.UltronExperienceMode.ULTRON) savedOutgoing else s.ultronModeBundleJson,
                hudTheme = nextTheme.id,
                activeThemeJson = nextTheme.serialize(),
                arcReactorConfigJson = nextReactor,
                avatarStyle = nextBundle.avatarStyle,
                avatarEyeColor = nextBundle.avatarEyeColor,
                iconPackStyle = nextBundle.iconPackStyle,
                panelStyle = nextBundle.panelStyle,
                themeMode = if (nextTheme.isLightTheme) "LIGHT" else "DARK"
            )
        }
        showBanner("${targetMode.title} activated")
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
        val snapshot = _floatingWindows.value
        snapshot.values.forEach { st ->
            val layoutToSave = if (st.isMaximized || st.snapMode != "NONE") {
                st.copy(
                    xPx = st.previousXPx,
                    yPx = st.previousYPx,
                    widthDp = st.previousWidthDp,
                    heightDp = st.previousHeightDp
                )
            } else st
            persistWindowLayout(layoutToSave)
        }
        if (snapshot.containsKey(UltronFloatingWindowType.MEDIA_PLAYER) && !settings.value.keepAudioOnClose) {
            mediaManager.closeAndReleaseAudio()
        }
        if (snapshot.containsKey(UltronFloatingWindowType.VIDEO_PLAYER)) {
            mediaManager.closeAndReleaseVideo()
        }
        _floatingWindows.value = emptyMap()
    }

    fun minimizeAllFloatingWindows() {
        toggleMinimizeAllDesktopWindows()
    }

    private fun resolveWindowFromVoice(text: String): UltronFloatingWindowType? {
        val lower = text.lowercase()
        return when {
            "music studio" in lower || "generator" in lower -> UltronFloatingWindowType.AI_MUSIC_STUDIO
            "video" in lower || "youtube" in lower || "theater" in lower -> UltronFloatingWindowType.VIDEO_PLAYER
            "music" in lower || "media" in lower || "player" in lower || "audio" in lower -> UltronFloatingWindowType.MEDIA_PLAYER
            "browser" in lower || "web" in lower -> UltronFloatingWindowType.WEB_BROWSER
            "search" in lower -> UltronFloatingWindowType.UNIVERSAL_SEARCH
            "calc" in lower -> UltronFloatingWindowType.CALCULATOR
            "editor" in lower || "notepad" in lower || "text" in lower -> UltronFloatingWindowType.TEXT_EDITOR
            "clipboard" in lower -> UltronFloatingWindowType.CLIPBOARD_MANAGER
            "system info" in lower || "specs" in lower -> UltronFloatingWindowType.SYSTEM_INFO
            "image viewer" in lower || "gallery" in lower -> UltronFloatingWindowType.IMAGE_VIEWER
            "file" in lower || "explorer" in lower -> UltronFloatingWindowType.FILE_EXPLORER
            "control center" in lower || "quick settings" in lower -> UltronFloatingWindowType.DESKTOP_CONTROL_CENTER
            "notification" in lower -> UltronFloatingWindowType.NOTIFICATIONS_CENTER
            "shortcut" in lower -> UltronFloatingWindowType.SHORTCUTS_GUIDE
            "display" in lower || "external display" in lower || "cast" in lower -> UltronFloatingWindowType.EXTERNAL_DISPLAY
            else -> null
        }
    }

    private fun handleDesktopOsVoiceCommand(rawText: String, addressTitle: String): Pair<String, String>? {
        val q = rawText.trim().lowercase()
        if (q.isBlank()) return null

        // ULTRON Prime Cinematic Movie Mode (Crimson Reactor, 3D Avatar, Deep Resonant Voice)
        if (Regex("\\b(ultron\\s+prime|prime\\s+mode|cinema\\s+mode|movie\\s+ultron|altron\\s+mode)\\b").containsMatchIn(q)) {
            activateUltronPrimeCinematicMode()
            return "ULTRON Prime protocol engaged, $addressTitle. Crimson optical core, deep vocal modulation, and full cinematic HUD are online." to "PRIME MODE"
        }

        // Minimize all windows / Show desktop
        if (q == "show desktop" || q == "minimize all" || q == "minimize all windows" || q == "clear desktop") {
            toggleMinimizeAllDesktopWindows()
            return "Toggled Show Desktop for open floating windows, $addressTitle." to "SHOW DESKTOP"
        }

        // Open specific windows
        if (Regex("\\b(open|launch|show)\\s+(file\\s+explorer|files|file\\s+manager)\\b").containsMatchIn(q) || q == "open file explorer" || q == "open files") {
            openFloatingWindow(UltronFloatingWindowType.FILE_EXPLORER)
            return "Opened Dual-Pane File Explorer, $addressTitle." to "FILE EXPLORER"
        }
        if (Regex("\\b(open|show)\\s+(control\\s+center|desktop\\s+controls|quick\\s+settings)\\b").containsMatchIn(q) || q == "open control center") {
            openFloatingWindow(UltronFloatingWindowType.DESKTOP_CONTROL_CENTER)
            return "Opened Desktop Control Center, $addressTitle." to "CONTROL CENTER"
        }
        if (Regex("\\b(open|show)\\s+(notifications|notification\\s+center)\\b").containsMatchIn(q) || q == "open notifications") {
            openFloatingWindow(UltronFloatingWindowType.NOTIFICATIONS_CENTER)
            return "Opened Notifications Center, $addressTitle." to "NOTIFICATIONS"
        }
        if (Regex("\\b(open|show)\\s+(shortcuts|keyboard\\s+shortcuts|shortcuts\\s+guide)\\b").containsMatchIn(q) || q == "open shortcuts") {
            openFloatingWindow(UltronFloatingWindowType.SHORTCUTS_GUIDE)
            return "Opened Keyboard Shortcuts Guide, $addressTitle." to "SHORTCUTS"
        }
        if (Regex("\\b(open|show)\\s+(external\\s+display|extended\\s+display|display\\s+settings)\\b").containsMatchIn(q) || q == "open external display") {
            openFloatingWindow(UltronFloatingWindowType.EXTERNAL_DISPLAY)
            return "Opened External Display Manager, $addressTitle." to "DISPLAY"
        }

        // Virtual Desktop switching
        val wsMatch = Regex("\\b(switch\\s+to|go\\s+to)\\s+desktop\\s+([1-4])\\b").find(q)
        if (wsMatch != null) {
            val num = wsMatch.groupValues[2].toIntOrNull() ?: 1
            val targetId = virtualDesktops.value.getOrNull(num - 1)?.id ?: num.toLong()
            switchVirtualDesktop(targetId)
            return "Switched to Virtual Desktop $num, $addressTitle." to "DESKTOP $num"
        }

        // Auto align icons
        if (Regex("\\b(auto\\s+align|align\\s+icons|align\\s+grid)\\b").containsMatchIn(q)) {
            autoAlignActiveDesktopIcons()
            return "Auto-aligned desktop grid icons, $addressTitle." to "ALIGNED"
        }

        // Create folder (English & Banglish)
        val folderMatch = Regex("\\b(?:create|new|make)\\s+(?:desktop\\s+)?folder\\s+(?:named\\s+)?(.+)").find(q)
            ?: Regex("^(.+?)\\s+folder\\s+(?:banao|baniye\\s+dao|create\\s+koro)$").find(q)
        if (folderMatch != null) {
            val fName = folderMatch.groupValues[1].trim().take(40).ifBlank { "New Folder" }
            createVaultFolderInDir(fName, fileEngine.vaultDir)
            return "Created folder '$fName' in ULTRON Vault, $addressTitle." to "FOLDER CREATED"
        }
        if (Regex("\\b(create|new)\\s+(desktop\\s+)?folder\\b").containsMatchIn(q)) {
            createDesktopFolder("New Folder", _activeDesktopId.value)
            return "Created new desktop folder, $addressTitle." to "NEW FOLDER"
        }

        // Natural find & delete file (English & Banglish)
        val findDelEn = Regex("\\b(?:find\\s+and\\s+delete|search\\s+and\\s+delete|delete\\s+file|remove\\s+file)\\s+(.+)$").find(q)
        val findDelBn = Regex("(.+?)\\s+(?:file\\s+)?(?:ta\\s+)?(?:khuje\\s+)?(?:delete|remove|mucch|muche)\\s*(?:kore\\s+dao|koro|dao)?$").find(q)
            ?.takeIf { "delete" in q || "remove" in q || "mucch" in q || "muche" in q }
        val deleteQuery = (findDelEn?.groupValues?.get(1) ?: findDelBn?.groupValues?.get(1))
            ?.replace(Regex("\\b(file|ta|ti|amar|my|the|please|khuje|find|search|folder|kore|dao|koro)\\b"), " ")
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
            ?.takeIf { it.length >= 2 }
        if (deleteQuery != null && (findDelEn != null || "khuje" in q || "file" in q)) {
            val status = requestFindAndDeleteFile(deleteQuery)
            return "$status, $addressTitle." to "DELETE CHECK"
        }

        val topVisible = _floatingWindows.value.values
            .filter { it.isOpen && !it.isMinimized }
            .maxByOrNull { it.zOrder }

        // Stop music / audio immediately
        if (Regex("\\b(stop|kill|shut\\s+off|band\\s+koro|bondho\\s+koro)\\s+(the\\s+)?(music|song|audio|track|gaan)\\b").containsMatchIn(q) ||
            q == "stop music" || q == "stop the music" || q == "stop audio"
        ) {
            mediaManager.closeAndReleaseAudio()
            return "Stopped and cleared music playback, $addressTitle." to "AUDIO STOPPED"
        }

        // Close all windows
        if (Regex("\\bclose\\s+all\\s+(floating\\s+)?windows\\b").containsMatchIn(q)) {
            closeAllFloatingWindows()
            return "All floating windows closed, $addressTitle." to "ALL CLOSED"
        }

        // Close active/named window
        if (Regex("\\b(close|shut)\\s+(this|the|active|current)\\s+window\\b").containsMatchIn(q)) {
            if (topVisible != null) {
                closeFloatingWindow(topVisible.type)
                return "Closed ${topVisible.type.title}, $addressTitle." to "WINDOW CLOSED"
            }
            return "No active floating window to close, $addressTitle." to "NO WINDOW"
        }

        // Minimize active/named window
        if (Regex("\\bminimize\\s+(this|the|active|current)?\\s*(window|app|music|player|browser|video|search|calculator|editor)\\b").containsMatchIn(q)) {
            val target = resolveWindowFromVoice(q) ?: topVisible?.type
            if (target != null && _floatingWindows.value.containsKey(target)) {
                minimizeFloatingWindow(target)
                return "Minimized ${target.title}, $addressTitle." to "MINIMIZED"
            }
            return "No matching open window to minimize, $addressTitle." to "NO WINDOW"
        }

        // Move / snap window to corners or halves
        if (Regex("\\b(move|snap|dock|put)\\b").containsMatchIn(q) &&
            Regex("\\b(top[\\s-]?left|top[\\s-]?right|bottom[\\s-]?left|bottom[\\s-]?right|left|right|top|bottom|center|full\\s*screen|maximize)\\b").containsMatchIn(q)
        ) {
            val target = resolveWindowFromVoice(q) ?: topVisible?.type
            if (target != null && _floatingWindows.value.containsKey(target)) {
                val zone = when {
                    Regex("top[\\s-]?left").containsMatchIn(q) -> "TOP_LEFT"
                    Regex("top[\\s-]?right").containsMatchIn(q) -> "TOP_RIGHT"
                    Regex("bottom[\\s-]?left").containsMatchIn(q) -> "BOTTOM_LEFT"
                    Regex("bottom[\\s-]?right").containsMatchIn(q) -> "BOTTOM_RIGHT"
                    "center" in q -> "CENTER"
                    "full" in q || "maximize" in q -> "MAX"
                    "left" in q -> "LEFT"
                    "right" in q -> "RIGHT"
                    "top" in q -> "TOP"
                    "bottom" in q -> "BOTTOM"
                    else -> "NONE"
                }
                if (zone == "CENTER") {
                    val dm = appContext.resources.displayMetrics
                    centerFloatingWindow(target, dm.widthPixels.toFloat(), dm.heightPixels.toFloat() * 0.78f, dm.density)
                    return "Centered ${target.title}, $addressTitle." to "CENTERED"
                }
                snapFloatingWindow(target, zone)
                return "Moved ${target.title} to ${zone.replace('_', ' ').lowercase()}, $addressTitle." to zone
            }
        }

        // Resize active window bigger / smaller
        if (Regex("\\b(make|resize)\\s+(this|the|current)?\\s*window\\s+(bigger|larger|smaller|tiny)\\b").containsMatchIn(q) ||
            Regex("\\b(zoom|scale)\\s+(in|out)\\s+window\\b").containsMatchIn(q)
        ) {
            if (topVisible != null) {
                val delta = if ("bigger" in q || "larger" in q || "zoom in" in q) 70 else -60
                resizeFloatingWindow(topVisible.type, topVisible.widthDp + delta, topVisible.heightDp + (delta * 0.75f).toInt())
                return "Resized ${topVisible.type.title}, $addressTitle." to "RESIZED"
            }
        }

        // Avatar eye color voice customization
        if (Regex("\\b(eye|eyes)\\b").containsMatchIn(q) &&
            Regex("\\b(blue|cyan|red|crimson|green|emerald|gold|amber|yellow|white|ice|purple|violet)\\b").containsMatchIn(q)
        ) {
            val colorId = when {
                "red" in q || "crimson" in q -> "CRIMSON"
                "green" in q || "emerald" in q -> "EMERALD"
                "gold" in q || "amber" in q || "yellow" in q -> "AMBER"
                "white" in q || "ice" in q -> "ICE"
                "purple" in q || "violet" in q -> "PURPLE"
                else -> "CYAN"
            }
            updateSettings { it.copy(avatarEyeColor = colorId) }
            return "Updated avatar eye optics to ${colorId.lowercase()}, $addressTitle." to "EYES $colorId"
        }

        // Avatar style switching
        if (Regex("\\b(change|switch|set)\\s+(your\\s+)?avatar\\b").containsMatchIn(q)) {
            val nextStyle = when {
                "holo" in q || "wireframe" in q -> "AVATAR_HOLO"
                "android" in q || "silver" in q || "robot" in q -> "AVATAR_ANDROID"
                "female" in q || "woman" in q -> "AVATAR_FEMALE"
                "male" in q || "man" in q -> "AVATAR_MALE"
                "core" in q || "orb" in q || "arc" in q -> "CORE"
                "ultron" in q || "3d" in q || "metallic" in q -> "AVATAR_ULTRON_3D"
                else -> {
                    val cycle = listOf("AVATAR_ULTRON_3D", "AVATAR_ANDROID", "AVATAR_HOLO", "AVATAR_MALE", "AVATAR_FEMALE", "CORE")
                    val idx = cycle.indexOf(settings.value.avatarStyle)
                    cycle[(idx + 1) % cycle.size]
                }
            }
            updateSettings { it.copy(avatarStyle = nextStyle) }
            return "Switched avatar to ${nextStyle.replace('_', ' ').lowercase()}, $addressTitle." to nextStyle
        }

        // Open global search quickly
        if (q == "open search" || q == "global search" || q == "search bar") {
            openFloatingWindow(UltronFloatingWindowType.UNIVERSAL_SEARCH)
            return "Opened global desktop search, $addressTitle." to "SEARCH"
        }

        return null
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
        speakSummary: Boolean = false,
        sortMode: ResultSortMode = ResultSortMode.RELEVANCE
    ) {
        if (query.isBlank()) return
        openFloatingWindow(UltronFloatingWindowType.UNIVERSAL_SEARCH)
        viewModelScope.launch {
            _searchBusy.value = true
            val recentMsgs = withContext(Dispatchers.IO) { db.messageDao().getRecentSnapshot() }
            val recentNotifs = withContext(Dispatchers.IO) { db.notificationLogDao().getRecentSnapshot() }
            val bundle = universalSearch.executeSearch(
                rawQuery = query,
                forcedIntent = forcedIntent,
                localFiles = _vaultFiles.value + _safFiles.value,
                localMedia = (_localMediaTracks.value + mediaLibraryTracks.value).distinctBy { it.uriString },
                installedApps = _installedApps.value,
                localNotes = notes.value,
                localNotifications = recentNotifs,
                localMessages = recentMsgs,
                sortMode = sortMode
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

    // ---- Expansion Pack Forwarders (Studios, Clipboard, Knowledge, Research, Security, Media FX) ----

    fun handleIncomingIntent(intent: Intent?) = expansion.handleIncomingIntent(intent)
    fun clearSharedIncomingBitmap() = expansion.clearSharedIncomingBitmap()

    fun setCommandPaletteVisible(visible: Boolean) = expansion.setCommandPaletteVisible(visible)
    fun setActiveWorkspaceIndex(index: Int) = expansion.setActiveWorkspaceIndex(index)
    fun renameWorkspace(index: Int, newName: String) = expansion.renameWorkspace(index, newName)

    fun generateCreativeContent(mode: String, prompt: String, styleOrTone: String) =
        expansion.generateCreativeContent(mode, prompt, styleOrTone)

    fun generateCreativeImage(prompt: String, inputBitmap: Bitmap? = null, useStudioQuality: Boolean = false) =
        expansion.generateCreativeImage(prompt, inputBitmap, useStudioQuality)

    fun saveCreativeBitmapToVault(bitmap: Bitmap, baseName: String = "ultron_art") =
        expansion.saveCreativeBitmapToVault(bitmap, baseName)

    fun exportTextAssetAndShare(filename: String, mimeType: String, content: String) =
        expansion.exportTextAssetAndShare(filename, mimeType, content)

    fun draftOrRewriteCommunication(mode: String, tone: String, inputText: String) =
        expansion.draftOrRewriteCommunication(mode, tone, inputText)

    fun addKnowledgeItem(folder: String, tags: String, title: String, content: String, sourceRef: String = "") =
        expansion.addKnowledgeItem(folder, tags, title, content, sourceRef)

    fun updateKnowledgeItem(item: KnowledgeItemEntity) = expansion.updateKnowledgeItem(item)
    fun deleteKnowledgeItem(item: KnowledgeItemEntity) = expansion.deleteKnowledgeItem(item)
    fun importKnowledgeFromUri(uri: Uri, folder: String = "Research") = expansion.importKnowledgeFromUri(uri, folder)
    fun summarizeKnowledgeItem(item: KnowledgeItemEntity) = expansion.summarizeKnowledgeItem(item)
    fun askKnowledgeBaseWithAi(question: String) = expansion.askKnowledgeBaseWithAi(question, knowledgeItems.value)

    fun saveCurrentSearchToResearch() {
        val b = _searchBundle.value ?: return
        val webSnippets = b.webHits.take(5).joinToString("\n") { "${it.title} (${it.url}): ${it.snippet}" }
        expansion.saveResearchFromSearch(
            topic = b.cleanQuery,
            wikiSummary = b.wikiSummary?.summary.orEmpty(),
            webSnippets = webSnippets,
            aiSummary = b.aiVoiceSummary
        )
    }

    fun deleteResearchEntry(entry: ResearchEntryEntity) = expansion.deleteResearchEntry(entry)
    fun compareResearchEntries(entryA: ResearchEntryEntity, entryB: ResearchEntryEntity) =
        expansion.compareResearchEntries(entryA, entryB)

    fun saveClipboardSnippet(text: String, pin: Boolean = false, favorite: Boolean = false) =
        expansion.saveClipboardSnippet(text, pin, favorite)

    fun togglePinClipboardSnippet(snippet: ClipboardSnippetEntity) = expansion.togglePinClipboardSnippet(snippet)
    fun toggleFavoriteClipboardSnippet(snippet: ClipboardSnippetEntity) = expansion.toggleFavoriteClipboardSnippet(snippet)
    fun deleteClipboardSnippet(snippet: ClipboardSnippetEntity) = expansion.deleteClipboardSnippet(snippet)
    fun clearClipboardSnippets() = expansion.clearClipboardSnippets()

    fun startVaultRecording() = expansion.startVaultRecording()
    fun stopVaultRecording(autoPlay: Boolean = true) = expansion.stopVaultRecording(autoPlay)
    fun trimAudioTrackToVault(track: MediaTrackEntity, startMs: Long, endMs: Long) =
        expansion.trimAudioTrackToVault(track, startMs, endMs)

    fun setEqualizerBand(bandIndex: Int, levelMb: Int) = mediaManager.setEqualizerBand(bandIndex, levelMb)
    fun setBassBoostStrength(strength: Int) = mediaManager.setBassBoostStrength(strength)

    fun loadSubtitleText(rawText: String) = expansion.loadSubtitleText(rawText)
    fun loadSubtitleFromUri(uri: Uri) = expansion.loadSubtitleFromUri(uri)
    fun clearLoadedSubtitles() = expansion.clearLoadedSubtitles()
    fun trimVideoTrackToVault(uriString: String, title: String, startMs: Long, endMs: Long) =
        expansion.trimVideoTrackToVault(uriString, title, startMs, endMs)

    fun exportEncryptedBackupToUri(uri: Uri, passphrase: String) = expansion.exportEncryptedBackupToUri(uri, passphrase)
    fun importBackupFromUriWithPassphrase(uri: Uri, passphrase: String = "") =
        expansion.importBackupFromUriWithPassphrase(uri, passphrase)

    fun exportNotesCsvToUri(uri: Uri) = expansion.exportNotesCsvToUri(uri)
    fun exportTaskLogsCsvToUri(uri: Uri) = expansion.exportTaskLogsCsvToUri(uri)

    fun runDevApiProbe(method: String, url: String, jsonBody: String = "") =
        expansion.runDevApiProbe(method, url, jsonBody)

    // ---- Virtual Desktops & Desktop OS Workspace ----

    fun switchVirtualDesktop(desktopId: Long) {
        val desktops = virtualDesktops.value
        val target = desktops.firstOrNull { it.id == desktopId } ?: return
        _activeDesktopId.value = desktopId
        val idx = desktops.indexOfFirst { it.id == desktopId }
        if (idx in 0..3) {
            expansion.setActiveWorkspaceIndex(idx)
        }
        showBanner("Desktop switched to ${target.name}")
    }

    fun createVirtualDesktop(name: String, wallpaperPreset: String = "COCKPIT_HUD") {
        val clean = name.trim().take(30).ifBlank { "Desktop ${virtualDesktops.value.size + 1}" }
        viewModelScope.launch(Dispatchers.IO) {
            val count = db.virtualDesktopDao().count()
            val newId = db.virtualDesktopDao().insert(
                VirtualDesktopEntity(
                    name = clean,
                    sortOrder = count,
                    wallpaperPreset = wallpaperPreset
                )
            )
            withContext(Dispatchers.Main) {
                switchVirtualDesktop(newId)
            }
        }
    }

    fun renameVirtualDesktop(desktopId: Long, newName: String) {
        val clean = newName.trim().take(30)
        if (clean.isBlank()) return
        val current = virtualDesktops.value.firstOrNull { it.id == desktopId } ?: return
        viewModelScope.launch(Dispatchers.IO) {
            db.virtualDesktopDao().update(current.copy(name = clean))
            showBanner("Renamed desktop to $clean")
        }
    }

    fun deleteVirtualDesktop(desktopId: Long) {
        val desktops = virtualDesktops.value
        if (desktops.size <= 1) {
            showBanner("Cannot delete the only remaining desktop.")
            return
        }
        val target = desktops.firstOrNull { it.id == desktopId } ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val fallback = desktops.firstOrNull { it.id != desktopId } ?: return@launch
            if (_activeDesktopId.value == desktopId) {
                withContext(Dispatchers.Main) {
                    switchVirtualDesktop(fallback.id)
                }
            }
            db.desktopItemDao().deleteForDesktop(desktopId)
            db.desktopWidgetDao().deleteForDesktop(desktopId)
            db.virtualDesktopDao().delete(target)
            showBanner("Deleted desktop ${target.name}")
        }
    }

    fun setDesktopWallpaper(desktopId: Long, wallpaperPreset: String, customUri: String = "") {
        val current = virtualDesktops.value.firstOrNull { it.id == desktopId } ?: return
        viewModelScope.launch(Dispatchers.IO) {
            db.virtualDesktopDao().update(
                current.copy(
                    wallpaperPreset = wallpaperPreset,
                    customWallpaperUri = customUri
                )
            )
            showBanner("Wallpaper updated for ${current.name}")
        }
    }

    fun moveWindowToDesktop(type: UltronFloatingWindowType, targetDesktopId: Long) {
        val curMap = _floatingWindows.value.toMutableMap()
        val win = curMap[type] ?: return
        curMap[type] = win.copy(desktopId = targetDesktopId)
        _floatingWindows.value = curMap
        val targetName = virtualDesktops.value.firstOrNull { it.id == targetDesktopId }?.name ?: "Desktop #$targetDesktopId"
        showBanner("Moved ${type.title} to $targetName")
    }

    fun toggleMinimizeAllDesktopWindows() {
        val openWindows = _floatingWindows.value.values.filter { it.isOpen }
        val anyVisible = openWindows.any { !it.isMinimized }
        if (anyVisible) {
            openWindows.filter { !it.isMinimized }.forEach { win ->
                minimizeFloatingWindow(win.type)
            }
            showBanner("Show Desktop: All windows minimized.")
        } else {
            openWindows.forEach { win ->
                focusFloatingWindow(win.type)
            }
            showBanner("Restored open windows.")
        }
    }

    // ---- Desktop Items, Folders & Widgets ----

    fun addDesktopShortcut(
        kind: String,
        title: String,
        targetRef: String,
        col: Int? = null,
        row: Int? = null,
        folderId: Long? = null,
        iconTintHex: Long = 0xFF00E5FFL
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val currentDesktopId = _activeDesktopId.value
            val existing = db.desktopItemDao().getForDesktop(currentDesktopId)
            val (freeCol, freeRow) = if (col != null && row != null) {
                col to row
            } else {
                UltronDesktopEngine.findNextFreeGridCell(existing)
            }
            db.desktopItemDao().insert(
                DesktopItemEntity(
                    desktopId = currentDesktopId,
                    kind = kind,
                    title = title,
                    targetRef = targetRef,
                    folderId = folderId,
                    gridCol = freeCol,
                    gridRow = freeRow,
                    iconTintHex = iconTintHex
                )
            )
            showBanner("Added '$title' to desktop.")
        }
    }

    fun createDesktopFolder(title: String, desktopId: Long? = null) {
        val dId = desktopId ?: _activeDesktopId.value
        val clean = title.trim().ifBlank { "New Folder" }
        viewModelScope.launch(Dispatchers.IO) {
            val existing = db.desktopItemDao().getForDesktop(dId)
            val (freeCol, freeRow) = UltronDesktopEngine.findNextFreeGridCell(existing)
            db.desktopItemDao().insert(
                DesktopItemEntity(
                    desktopId = dId,
                    kind = "FOLDER",
                    title = clean,
                    targetRef = "folder_${UUID.randomUUID().toString().take(8)}",
                    gridCol = freeCol,
                    gridRow = freeRow,
                    iconTintHex = 0xFFFFB74DL
                )
            )
            showBanner("Created folder '$clean'")
        }
    }

    fun moveDesktopItemGrid(itemId: Long, newCol: Int, newRow: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            val all = db.desktopItemDao().getForDesktop(_activeDesktopId.value)
            val item = all.firstOrNull { it.id == itemId } ?: return@launch
            db.desktopItemDao().update(item.copy(gridCol = newCol, gridRow = newRow))
        }
    }

    fun moveDesktopItemToFolder(itemId: Long, folderId: Long?) {
        viewModelScope.launch(Dispatchers.IO) {
            val all = db.desktopItemDao().getForDesktop(_activeDesktopId.value)
            val item = all.firstOrNull { it.id == itemId } ?: return@launch
            db.desktopItemDao().update(item.copy(folderId = folderId))
            showBanner(if (folderId != null) "Moved into folder." else "Moved out of folder.")
        }
    }

    fun moveDesktopItemToDesktop(itemId: Long, targetDesktopId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val all = db.desktopItemDao().getForDesktop(_activeDesktopId.value)
            val item = all.firstOrNull { it.id == itemId } ?: return@launch
            val destExisting = db.desktopItemDao().getForDesktop(targetDesktopId)
            val (freeCol, freeRow) = UltronDesktopEngine.findNextFreeGridCell(destExisting)
            db.desktopItemDao().update(
                item.copy(
                    desktopId = targetDesktopId,
                    folderId = null,
                    gridCol = freeCol,
                    gridRow = freeRow
                )
            )
            showBanner("Moved '${item.title}' to target desktop.")
        }
    }

    fun renameDesktopItem(itemId: Long, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val all = db.desktopItemDao().getForDesktop(_activeDesktopId.value)
            val item = all.firstOrNull { it.id == itemId } ?: return@launch
            db.desktopItemDao().update(item.copy(title = clean))
            showBanner("Renamed to $clean")
        }
    }

    fun deleteDesktopItem(item: DesktopItemEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            if (item.kind == "FOLDER") {
                db.desktopItemDao().deleteChildrenOfFolder(item.id)
            }
            db.desktopItemDao().delete(item)
            showBanner("Removed '${item.title}' from desktop.")
        }
    }

    fun copyDesktopItem(item: DesktopItemEntity) {
        _desktopClipboard.value = DesktopClipboardBuffer(
            itemId = item.id,
            isCut = false,
            copiedTitle = item.title,
            copiedKind = item.kind,
            copiedTargetRef = item.targetRef
        )
        showBanner("Copied '${item.title}' to desktop clipboard.")
    }

    fun cutDesktopItem(item: DesktopItemEntity) {
        _desktopClipboard.value = DesktopClipboardBuffer(
            itemId = item.id,
            isCut = true,
            copiedTitle = item.title,
            copiedKind = item.kind,
            copiedTargetRef = item.targetRef
        )
        showBanner("Cut '${item.title}'. Paste on any desktop.")
    }

    fun pasteDesktopClipboardToActiveDesktop() {
        val clip = _desktopClipboard.value ?: run {
            showBanner("Desktop clipboard is empty.")
            return
        }
        val currentDId = _activeDesktopId.value
        viewModelScope.launch(Dispatchers.IO) {
            val existing = db.desktopItemDao().getForDesktop(currentDId)
            val (col, row) = UltronDesktopEngine.findNextFreeGridCell(existing)
            if (clip.isCut && clip.itemId != null) {
                val all = db.desktopItemDao().observeAll().firstOrNull().orEmpty()
                val original = all.firstOrNull { it.id == clip.itemId }
                if (original != null) {
                    db.desktopItemDao().update(
                        original.copy(
                            desktopId = currentDId,
                            folderId = null,
                            gridCol = col,
                            gridRow = row
                        )
                    )
                    _desktopClipboard.value = null
                    showBanner("Moved '${clip.copiedTitle}' to active desktop.")
                    return@launch
                }
            }
            db.desktopItemDao().insert(
                DesktopItemEntity(
                    desktopId = currentDId,
                    kind = clip.copiedKind,
                    title = if (clip.isCut) clip.copiedTitle else "${clip.copiedTitle} Copy",
                    targetRef = clip.copiedTargetRef,
                    gridCol = col,
                    gridRow = row
                )
            )
            if (clip.isCut) _desktopClipboard.value = null
            showBanner("Pasted '${clip.copiedTitle}' on desktop.")
        }
    }

    fun autoAlignActiveDesktopIcons() {
        val currentDId = _activeDesktopId.value
        viewModelScope.launch(Dispatchers.IO) {
            val items = db.desktopItemDao().getForDesktop(currentDId)
            val aligned = UltronDesktopEngine.autoAlignItems(items)
            aligned.forEach { db.desktopItemDao().update(it) }
            showBanner("Auto-aligned ${aligned.size} desktop icons.")
        }
    }

    fun addDesktopWidget(type: DesktopWidgetType) {
        val currentDId = _activeDesktopId.value
        viewModelScope.launch(Dispatchers.IO) {
            val existing = db.desktopWidgetDao().getForDesktop(currentDId)
            val nextRow = existing.maxOfOrNull { it.gridRow + it.rowSpan } ?: 0
            db.desktopWidgetDao().insert(
                DesktopWidgetEntity(
                    desktopId = currentDId,
                    widgetType = type.id,
                    title = type.title,
                    gridCol = 4,
                    gridRow = nextRow,
                    colSpan = type.defaultColSpan,
                    rowSpan = type.defaultRowSpan
                )
            )
            showBanner("Added ${type.title} widget.")
        }
    }

    fun removeDesktopWidget(widget: DesktopWidgetEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            db.desktopWidgetDao().delete(widget)
            showBanner("Removed ${widget.title} widget.")
        }
    }

    fun toggleDesktopWidgetSize(widget: DesktopWidgetEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val nextCol = if (widget.colSpan == 1) 2 else 1
            db.desktopWidgetDao().update(widget.copy(colSpan = nextCol))
        }
    }

    // ---- External Display Management ----

    fun refreshExternalDisplays() {
        _connectedDisplays.value = UltronDesktopEngine.inspectConnectedDisplays(appContext)
    }

    fun launchAppOnExternalDisplay(packageName: String, displayId: Int) {
        val res = UltronDesktopEngine.launchPackageOnDisplay(appContext, packageName, displayId)
        showBanner(res.second)
    }

    fun setExtendedPresentation(enabled: Boolean, displayId: Int?) {
        _extendedDisplayEnabled.value = enabled
        _extendedDisplayTargetId.value = displayId
        showBanner(if (enabled) "Extended presentation display #$displayId activated" else "Extended display disabled")
    }

    // ---- Dual-Pane File Explorer & SAF Storage Subsystem ----

    fun openFileExplorerWindow() {
        openFloatingWindow(UltronFloatingWindowType.FILE_EXPLORER)
    }

    fun refreshStorageVolumes() {
        viewModelScope.launch(Dispatchers.IO) {
            _storageVolumes.value = fileEngine.inspectStorageVolumes()
        }
    }

    fun addSafRoot(treeUri: Uri, label: String) {
        val cleanLabel = label.trim().ifBlank { "Folder" }
        runCatching {
            appContext.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        val currentRoots = safRoots.value.filterNot { it.uriString == treeUri.toString() }
        val updated = currentRoots + SafRootEntry(uriString = treeUri.toString(), label = cleanLabel)
        updateSettings { it.copy(safRootsJson = FileManagerEngine.serializeSafRoots(updated)) }
        showBanner("Linked SAF folder: $cleanLabel")
    }

    fun removeSafRoot(uriString: String) {
        val updated = safRoots.value.filterNot { it.uriString == uriString }
        updateSettings { it.copy(safRootsJson = FileManagerEngine.serializeSafRoots(updated)) }
        showBanner("Removed linked folder.")
    }

    fun createVaultFolderInDir(name: String, parentDir: File): Result<ManagedFileItem> {
        val res = fileEngine.createVaultFolder(name, parentDir)
        res.onSuccess {
            refreshVaultFiles()
            showBanner("Folder created: ${it.name}")
        }.onFailure {
            showBanner(it.localizedMessage ?: "Failed to create folder.")
        }
        return res
    }

    fun createSafFolderInTree(treeUri: Uri, parentDocId: String?, name: String) {
        viewModelScope.launch {
            fileEngine.createSafFolder(treeUri, parentDocId, name).onSuccess {
                showBanner("Created SAF folder: ${it.name}")
            }.onFailure {
                showBanner(it.localizedMessage ?: "Failed to create folder.")
            }
        }
    }

    fun copyFileToDest(
        item: ManagedFileItem,
        destVaultDir: File?,
        destSafTreeUri: Uri?,
        destSafParentDocId: String?
    ) {
        viewModelScope.launch {
            _fileBusy.value = true
            fileEngine.copyItemToDestination(item, destVaultDir, destSafTreeUri, destSafParentDocId).onSuccess { copied ->
                db.fileHistoryDao().insert(
                    FileHistoryEntity(
                        uriOrPath = copied.uriString,
                        displayName = copied.name,
                        mimeType = copied.mimeType,
                        sizeBytes = copied.sizeBytes,
                        action = "COPIED"
                    )
                )
                refreshVaultFiles()
                showBanner("Copied ${item.name} to destination.")
            }.onFailure {
                showBanner(it.localizedMessage ?: "Copy failed.")
            }
            _fileBusy.value = false
        }
    }

    fun moveFileToDest(
        item: ManagedFileItem,
        destVaultDir: File?,
        destSafTreeUri: Uri?,
        destSafParentDocId: String?
    ) {
        viewModelScope.launch {
            _fileBusy.value = true
            fileEngine.moveItemToDestination(item, destVaultDir, destSafTreeUri, destSafParentDocId).onSuccess { moved ->
                db.fileHistoryDao().insert(
                    FileHistoryEntity(
                        uriOrPath = moved.uriString,
                        displayName = moved.name,
                        mimeType = moved.mimeType,
                        sizeBytes = moved.sizeBytes,
                        action = "MOVED"
                    )
                )
                refreshVaultFiles()
                showBanner("Moved ${item.name} to destination.")
            }.onFailure {
                showBanner(it.localizedMessage ?: "Move failed.")
            }
            _fileBusy.value = false
        }
    }

    fun renameManagedFileAnywhere(item: ManagedFileItem, newName: String) {
        viewModelScope.launch {
            fileEngine.renameManagedFile(item, newName).onSuccess { renamed ->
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

    fun createZipFromSelection(items: List<ManagedFileItem>, archiveName: String, targetDir: File) {
        viewModelScope.launch {
            _fileBusy.value = true
            fileEngine.createZipArchive(items, archiveName, targetDir).onSuccess { zipItem ->
                db.fileHistoryDao().insert(
                    FileHistoryEntity(
                        uriOrPath = zipItem.uriString,
                        displayName = zipItem.name,
                        mimeType = zipItem.mimeType,
                        sizeBytes = zipItem.sizeBytes,
                        action = "ZIP_CREATED"
                    )
                )
                refreshVaultFiles()
                showBanner("Created ZIP archive: ${zipItem.name}")
            }.onFailure {
                showBanner(it.localizedMessage ?: "Archive creation failed.")
            }
            _fileBusy.value = false
        }
    }

    fun extractZipToVault(zipItem: ManagedFileItem, destFolderName: String, parentDir: File) {
        viewModelScope.launch {
            _fileBusy.value = true
            fileEngine.extractZipArchive(zipItem, destFolderName, parentDir).onSuccess { extracted ->
                db.fileHistoryDao().insert(
                    FileHistoryEntity(
                        uriOrPath = zipItem.uriString,
                        displayName = zipItem.name,
                        mimeType = zipItem.mimeType,
                        sizeBytes = zipItem.sizeBytes,
                        action = "ZIP_EXTRACTED",
                        summary = "Extracted ${extracted.size} file(s)"
                    )
                )
                refreshVaultFiles()
                showBanner("Extracted ${extracted.size} item(s) from ${zipItem.name}")
            }.onFailure {
                showBanner(it.localizedMessage ?: "ZIP extraction failed.")
            }
            _fileBusy.value = false
        }
    }

    fun requestDeleteFileConfirmation(item: ManagedFileItem) {
        _pendingAction.value = PendingSensitiveAction.DeleteFile(item)
    }

    /**
     * Recursively scans ULTRON Vault + linked SAF documents for a natural-language
     * filename/keyword match (exact -> contains -> stem match).
     */
    private fun findAllMatchingManagedFiles(rawQuery: String): List<ManagedFileItem> {
        val q = rawQuery.trim().lowercase()
        if (q.isBlank()) return emptyList()

        val vaultCandidates = runCatching {
            fileEngine.vaultDir.walkTopDown()
                .filter { it.isFile }
                .map { f ->
                    ManagedFileItem(
                        id = "vault:${f.relativeTo(fileEngine.vaultDir).path}",
                        name = f.name,
                        mimeType = "application/octet-stream",
                        sizeBytes = f.length(),
                        lastModified = f.lastModified(),
                        uriString = Uri.fromFile(f).toString(),
                        isInVault = true,
                        isDirectory = false,
                        parentId = f.parentFile?.absolutePath.orEmpty()
                    )
                }
                .toList()
        }.getOrDefault(emptyList())

        val combined = (vaultCandidates + _safFiles.value).distinctBy { it.uriString }
        val exact = combined.filter { it.name.equals(q, ignoreCase = true) }
        if (exact.isNotEmpty()) return exact

        val contains = combined.filter {
            it.name.lowercase().contains(q) || it.category.lowercase() == q
        }
        if (contains.isNotEmpty()) return contains.sortedByDescending { it.lastModified }

        val tokens = q.split(Regex("\\s+")).filter { it.length >= 2 }
        return if (tokens.isNotEmpty()) {
            combined.filter { item ->
                val lower = item.name.lowercase()
                tokens.all { tok -> tok in lower }
            }.sortedByDescending { it.lastModified }
        } else {
            emptyList()
        }
    }

    private suspend fun resolveLocalFileByNameOrPath(rawQuery: String): java.io.File? = withContext(Dispatchers.IO) {
        val clean = rawQuery.trim()
        if (clean.isBlank()) return@withContext null
        // 1. Direct absolute path
        val direct = java.io.File(clean)
        if (direct.exists() && direct.isFile) return@withContext direct
        // 2. Managed Vault files
        val vaultMatch = findAllMatchingManagedFiles(clean).firstOrNull()?.let { item ->
            val rawRef = item.uriString
            when {
                rawRef.startsWith("file://") -> java.io.File(android.net.Uri.parse(rawRef).path.orEmpty())
                rawRef.startsWith("/") -> java.io.File(rawRef)
                else -> java.io.File(fileEngine.vaultDir, item.name)
            }
        }?.takeIf { it.exists() && it.isFile }
        if (vaultMatch != null) return@withContext vaultMatch
        // 3. MediaStore / /storage/emulated/0 fallback
        val media = UltronPhoneControlEngine.findNewestLocalMediaFile(appContext, clean)
        if (media != null && media.pathOrUri.startsWith("/")) {
            val f = java.io.File(media.pathOrUri)
            if (f.exists() && f.isFile) return@withContext f
        }
        null
    }

    private fun requestFindAndDeleteFile(rawQuery: String): String {
        val matches = findAllMatchingManagedFiles(rawQuery)
        val target = matches.firstOrNull()
        return if (target != null) {
            _selectedManagedFile.value = target
            _pendingAction.value = PendingSensitiveAction.DeleteFile(target)
            navigateUltronScreen("file_manager")
            "Found '${target.name}' (${FileManagerEngine.formatBytes(target.sizeBytes)}) and opened delete confirmation"
        } else {
            navigateUltronScreen("file_manager")
            "Could not find any file matching '$rawQuery'. Link external folders via SAF in File Explorer if it is outside ULTRON Vault"
        }
    }

    /**
     * Engages the flagship cinematic ULTRON Prime aesthetic & vocal profile:
     * Crimson Reactor theme, 3D metallic avatar with crimson optical lenses,
     * deep resonant speech modulation, and full cinematic HUD motion.
     */
    fun activateUltronPrimeCinematicMode() {
        applyTheme(UltronThemeLibrary.CRIMSON_REACTOR, showToast = false)
        updateSettings {
            it.copy(
                avatarStyle = "AVATAR_ULTRON_3D",
                avatarEyeColor = "CRIMSON",
                speechPitch = 0.78f,
                speechSpeed = 0.94f,
                animationIntensity = "CINEMATIC",
                visualEffects = "FULL",
                cinematicStartup = true,
                themeSyncAvatar = true,
                themeSyncReactor = true
            )
        }
        actionAuditLogStore.record(
            stage = ReasoningStage.COMPLETED,
            agent = UltronAgentRole.MAIN,
            summary = "Engaged ULTRON Prime Cinematic Mode (Crimson Reactor, deep vocal cadence, full optical core).",
            verified = true
        )
        showBanner("ULTRON Prime Cinematic Mode engaged.")
    }

    fun stopAllBackgroundServices() {
        JarvisAssistantService.stop(appContext)
        UltronFloatingAvatarService.stop(appContext)
        mediaManager.closeAndReleaseAudio()
        mediaManager.closeAndReleaseVideo()
        voiceEngine.stopSpeaking()
        voiceEngine.stopListening()
        expansion.cancelAllActiveAlerts()
        updateSettings { it.copy(wakeWordEnabled = false, floatingAvatarEnabled = false) }
        actionAuditLogStore.record(
            stage = ReasoningStage.COMPLETED,
            agent = UltronAgentRole.SECURITY,
            summary = "Emergency stop: halted wake service, floating avatar, audio/video playback, and voice engine.",
            verified = true
        )
        showBanner("All ULTRON background services, overlays, and media streams stopped.")
    }

    // ------------------------------------------------------------------
    // Prompt Library draft transfer & Voice Profile Preset
    // ------------------------------------------------------------------

    fun queuePromptDraft(prompt: String) {
        _pendingChatDraft.value = prompt
    }

    fun consumePromptDraft(): String? {
        val v = _pendingChatDraft.value
        _pendingChatDraft.value = null
        return v
    }

    fun applyVoiceProfilePreset(preset: String) {
        val (pitch, volume) = UltronQuickToolsEngine.voiceProfileDefaults(preset)
        updateSettings {
            it.copy(
                voiceProfilePreset = preset.uppercase(),
                speechPitch = pitch,
                voiceVolume = volume
            )
        }
        showBanner("Voice profile set: ${preset.uppercase()}")
    }

    // ------------------------------------------------------------------
    // Grocery List (Room DB) & Water Reminder (WorkManager)
    // ------------------------------------------------------------------

    fun addGroceryItem(name: String, quantity: String = "1", category: String = "General") {
        viewModelScope.launch(Dispatchers.IO) {
            db.groceryItemDao().insert(GroceryItemEntity(name = name, quantity = quantity, category = category))
        }
    }

    fun toggleGroceryItem(item: GroceryItemEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            db.groceryItemDao().update(item)
        }
    }

    fun deleteGroceryItem(item: GroceryItemEntity) {
        lastUndoLabel = "Restore ${item.name}"
        lastUndoCallback = {
            withContext(Dispatchers.IO) {
                db.groceryItemDao().insert(item.copy(id = 0))
            }
            "restored ${item.name}"
        }
        viewModelScope.launch(Dispatchers.IO) {
            db.groceryItemDao().delete(item)
        }
        showBanner("Removed ${item.name}. Say 'undo' to restore.")
    }

    fun clearCheckedGroceryItems() {
        viewModelScope.launch(Dispatchers.IO) {
            db.groceryItemDao().clearChecked()
        }
    }

    fun toggleWaterReminder(enabled: Boolean) {
        val wm = androidx.work.WorkManager.getInstance(appContext)
        val workName = "ultron_water_reminder_2h"
        if (!enabled) {
            wm.cancelUniqueWork(workName)
            showBanner("Water reminder turned off.")
            return
        }
        val req = androidx.work.PeriodicWorkRequestBuilder<JarvisReminderWorker>(2, java.util.concurrent.TimeUnit.HOURS)
            .setInputData(
                androidx.work.Data.Builder()
                    .putString(JarvisReminderWorker.KEY_TITLE, "Hydration Check")
                    .putString(JarvisReminderWorker.KEY_BODY, "Time to drink a glass of water!")
                    .build()
            )
            .build()
        wm.enqueueUniquePeriodicWork(
            workName,
            androidx.work.ExistingPeriodicWorkPolicy.UPDATE,
            req
        )
        showBanner("Water reminder scheduled every 2 hours.")
    }

    // ------------------------------------------------------------------
    // Social Media Manager Mode (Research + 3 Posts + Posting Flow + Stats)
    // ------------------------------------------------------------------

    private suspend fun insertSocialChatMessage(role: String, content: String, badge: String? = null) {
        val convId = _activeConversationId.value ?: run {
            val created = db.conversationDao().insert(ConversationEntity(title = "Social Manager"))
            _activeConversationId.value = created
            created
        }
        db.messageDao().insert(
            MessageEntity(
                conversationId = convId,
                role = role,
                content = content,
                actionBadge = badge
            )
        )
        db.conversationDao().touch(convId)
    }

    private fun handleSocialProfileReply(reply: String, forceSpeak: Boolean) {
        val existing = SocialProfile.fromJson(settings.value.socialProfile)
        val updated = UltronSocialManagerEngine.parseSocialProfileReply(reply, existing)
        updateSettings { it.copy(socialProfile = updated.toJson()) }
        val pending = pendingSocialMatchAfterProfile
        pendingSocialMatchAfterProfile = null
        _socialSession.value = _socialSession.value.copy(awaitingProfile = false)

        viewModelScope.launch {
            insertSocialChatMessage("user", reply)
            val ack = if (updated.skipped) {
                "Okay, Brand Profile skipped for now. You can edit it anytime in Social Manager."
            } else {
                "Saved! ${updated.chipLabel} (${updated.language}, ${updated.tone})."
            }
            insertSocialChatMessage("model", ack, "SOCIAL_PROFILE")
            if (pending != null) {
                executeSocialAction(pending, updated, forceSpeak)
            }
        }
    }

    private fun handleSocialManagerCommand(rawText: String, match: SocialIntentMatch, forceSpeak: Boolean) {
        viewModelScope.launch {
            insertSocialChatMessage("user", rawText)
            if (match.subAction == SocialSubAction.MARK_POSTED) {
                markSocialPostDone("")
                insertSocialChatMessage(
                    "model",
                    "Awesome! Marked as POSTED in your Social tracker. Paste the post link in the floating card if you want to save it.",
                    "SOCIAL_DONE"
                )
                return@launch
            }

            val profile = SocialProfile.fromJson(prefs.current().socialProfile)
            if (!profile.isConfigured && match.subAction in setOf(SocialSubAction.GENERATE_POST, SocialSubAction.IDEAS, SocialSubAction.BIO)) {
                pendingSocialMatchAfterProfile = match
                _socialSession.value = _socialSession.value.copy(
                    active = true,
                    platform = match.platform,
                    topic = match.topic,
                    goal = match.goal,
                    awaitingProfile = true,
                    pendingUserPrompt = rawText
                )
                insertSocialChatMessage(
                    "model",
                    UltronSocialManagerEngine.buildBrandProfilePromptQuestions(),
                    "SOCIAL_PROFILE"
                )
                return@launch
            }

            updateSettings { it.copy(socialLastPlatform = match.platform.name) }
            executeSocialAction(match, profile, forceSpeak)
        }
    }

    private suspend fun executeSocialAction(match: SocialIntentMatch, profile: SocialProfile, forceSpeak: Boolean) {
        val pastPosts = withContext(Dispatchers.IO) { db.socialPostDao().getAllSnapshot() }
        val analytics = UltronSocialManagerEngine.calculateAnalytics(pastPosts)
        val model = prefs.current().preferredModel

        when (match.subAction) {
            SocialSubAction.STATS -> {
                val summary = if (pastPosts.isEmpty()) {
                    "No social posts logged yet. Generate a post and tap Use this to start tracking reach & likes!"
                } else {
                    "Page Stats:\n• Posts tracked: ${analytics.totalPosts}\n• Total reach: ${analytics.totalReach} (Avg ${analytics.avgReach})\n• Total likes: ${analytics.totalLikes}\n• Best hashtag: ${analytics.bestHashtag}\n• Best time: ${analytics.bestPostingTime}\n• Next move: ${analytics.nextPostSuggestion}"
                }
                insertSocialChatMessage("model", summary, "SOCIAL_STATS")
                if (forceSpeak || prefs.current().autoSpeakReplies) {
                    voiceEngine.speak(summary, languageTag = prefs.current().voiceLanguage)
                }
            }
            SocialSubAction.BEST_TIME -> {
                val msg = "Best posting time for ${match.platform.displayName}: ${analytics.bestPostingTime} (based on your saved stats and niche engagement peaks)."
                insertSocialChatMessage("model", msg, "SOCIAL_TIME")
            }
            SocialSubAction.HASHTAGS -> {
                val topic = match.topic.ifBlank { profile.niche.ifBlank { "tech tips" } }
                val fallback = "#${topic.replace(Regex("[^a-zA-Z0-9]"), "")} #${match.platform.displayName}Growth #ViralPost #Trending2027 #ContentCreator #DailyTips #ExplorePage #ReachMore #MustSee #ShareNow #SmartTips #CreatorLife #AudienceGrowth #ReelsDaily #SocialTips"
                val out = aiEngine.generateSocialUtilityText(
                    prompt = "Generate exactly 15 high-reach hashtags (mix of broad + niche) for ${match.platform.displayName} about '$topic'. Output only hashtags separated by spaces.",
                    preferredModel = model,
                    fallback = fallback
                )
                insertSocialChatMessage("model", "15 Hashtags for '$topic':\n\n$out", "SOCIAL_HASHTAGS")
            }
            SocialSubAction.BIO -> {
                val niche = profile.niche.ifBlank { match.topic.ifBlank { "helpful digital tips" } }
                val fallback = "1. Helping people master $niche | Daily short tips\n2. Practical $niche ideas in ${profile.language} | Follow for more\n3. Simple $niche tricks that save time | New posts every week"
                val out = aiEngine.generateSocialUtilityText(
                    prompt = "Write 3 concise, high-converting bio options for ${match.platform.displayName}. Niche: $niche. Audience: ${profile.audience}. Tone: ${profile.tone}. Language: ${profile.language}. Numbered 1-3.",
                    preferredModel = model,
                    fallback = fallback
                )
                insertSocialChatMessage("model", "3 Bio Options (${match.platform.displayName}):\n\n$out", "SOCIAL_BIO")
            }
            SocialSubAction.IDEAS -> {
                val niche = profile.niche.ifBlank { match.topic.ifBlank { "practical tips" } }
                val fallback = "1. Top 3 mistakes in $niche\n2. Quick 60-second beginner checklist\n3. Myth vs Reality in $niche\n4. Before vs After mini case study\n5. Ask your audience: biggest struggle?"
                val out = aiEngine.generateSocialUtilityText(
                    prompt = "Give 5 viral post ideas for ${match.platform.displayName} in niche '$niche'. Best past topic: ${analytics.nextPostSuggestion}. Language: ${profile.language}. Numbered 1-5, short lines.",
                    preferredModel = model,
                    fallback = fallback
                )
                insertSocialChatMessage("model", "5 Next Post Ideas:\n\n$out", "SOCIAL_IDEAS")
            }
            SocialSubAction.REWRITE -> {
                val oldPost = pastPosts.firstOrNull()
                val topic = oldPost?.topic?.ifBlank { oldPost.hook.take(40) } ?: profile.niche
                generateSocialPostPack(match.platform, topic, match.goal, postToChat = true)
            }
            SocialSubAction.GENERATE_POST, SocialSubAction.MARK_POSTED -> {
                generateSocialPostPack(match.platform, match.topic, match.goal, postToChat = true)
            }
        }
    }

    fun generateSocialPostPack(
        platform: SocialPlatform,
        topic: String,
        goal: String,
        postToChat: Boolean = false
    ) {
        viewModelScope.launch {
            val profile = SocialProfile.fromJson(prefs.current().socialProfile)
            _socialSession.value = _socialSession.value.copy(
                active = true,
                platform = platform,
                topic = topic,
                goal = goal,
                isLoading = true
            )
            val isOnline = UltronOfflineEngine.isInternetAvailable(appContext)
            val pastPosts = withContext(Dispatchers.IO) { db.socialPostDao().getAllSnapshot() }
            val snippets = if (isOnline) {
                val queries = UltronSocialManagerEngine.buildWebResearchQueries(
                    topic.ifBlank { profile.niche },
                    platform
                )
                runCatching {
                    webIntel.searchDuckDuckGoHtml(queries.first(), maxResults = 3)
                        .getOrNull()
                        .orEmpty()
                        .map { "${it.title}: ${it.snippet}" }
                }.getOrDefault(emptyList())
            } else {
                emptyList()
            }

            val research = UltronSocialManagerEngine.summarizeResearch(
                webSnippets = snippets,
                pastPosts = pastPosts,
                platform = platform,
                isOffline = !isOnline
            )
            val options = aiEngine.generateSocialPostOptions(
                profile = profile,
                platform = platform,
                topic = topic,
                goal = goal,
                research = research,
                preferredModel = prefs.current().preferredModel
            )

            _socialSession.value = SocialSessionState(
                active = true,
                platform = platform,
                topic = topic,
                goal = goal,
                research = research,
                options = options,
                isLoading = false,
                awaitingProfile = false
            )

            if (postToChat) {
                val offlinePrefix = if (!isOnline) "Offline — writing from your profile.\n" else ""
                val msg = buildString {
                    append(offlinePrefix)
                    appendLine("${profile.chipLabel}")
                    appendLine("• ${research.trendingBullet}")
                    appendLine("• ${research.historyBullet}")
                    appendLine("• ${research.avoidBullet}")
                    append("3 ready ${platform.displayName} post cards are below — tap 'Use this' to copy, open ${platform.displayName}, and follow the step checklist.")
                }
                insertSocialChatMessage("model", msg, "SOCIAL_MANAGER")
            }
        }
    }

    fun copySocialCaption(captionText: String) {
        val cm = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        cm.setPrimaryClip(android.content.ClipData.newPlainText("ULTRON Social Post", captionText))
        android.widget.Toast.makeText(appContext, "Caption copied", android.widget.Toast.LENGTH_SHORT).show()
    }

    fun useSocialPostOption(platform: SocialPlatform, option: SocialPostOption) {
        val fullCaption = option.fullCaptionText
        copySocialCaption(fullCaption)
        UltronSocialManagerEngine.launchPlatformShare(appContext, platform, fullCaption)

        viewModelScope.launch {
            val savedId = withContext(Dispatchers.IO) {
                db.socialPostDao().insert(
                    SocialPostEntity(
                        platform = platform.name,
                        topic = _socialSession.value.topic.ifBlank { option.hook.take(40) },
                        hook = option.hook,
                        caption = option.caption,
                        cta = option.cta,
                        hashtags = option.hashtags.joinToString(" "),
                        imageIdea = option.imageIdea,
                        bestTime = option.bestTime,
                        viralScore = option.viralScore,
                        viralReason = option.viralReason,
                        status = "DRAFT"
                    )
                )
            }
            _socialPostingFlow.value = SocialPostingFlowState(
                active = true,
                platform = platform,
                postOption = option,
                savedPostId = savedId,
                currentStepIndex = 2,
                completedSteps = setOf(0, 1),
                awaitingPostLink = false
            )
            val stepText = UltronSocialManagerEngine.stepVoicePrompt(2, platform, option.language)
            if (prefs.current().autoSpeakReplies) {
                voiceEngine.speak(stepText, languageTag = prefs.current().voiceLanguage)
            }
        }
    }

    fun translateSocialOption(option: SocialPostOption) {
        viewModelScope.launch {
            val isBangla = option.language.contains("bangla", true) ||
                option.language.contains("banglish", true) ||
                option.caption.any { it in '\u0980'..'\u09FF' }
            val targetLang = if (isBangla) "English" else "Bangla"
            val translatedCaption = aiEngine.translateShortTurn(option.caption, if (isBangla) "bn" else "en", if (isBangla) "en" else "bn")
            val translatedHook = aiEngine.translateShortTurn(option.hook, if (isBangla) "bn" else "en", if (isBangla) "en" else "bn")
            val updated = _socialSession.value.options.map {
                if (it.id == option.id) it.copy(hook = translatedHook, caption = translatedCaption, language = targetLang)
                else it
            }
            _socialSession.value = _socialSession.value.copy(options = updated)
        }
    }

    fun speakNextSocialStep() {
        val current = _socialPostingFlow.value
        if (!current.active) return
        val nextStep = current.currentStepIndex.coerceIn(0, 4)
        val lang = current.postOption?.language ?: "Banglish"
        val prompt = UltronSocialManagerEngine.stepVoicePrompt(nextStep, current.platform, lang)
        voiceEngine.speak(prompt, languageTag = settings.value.voiceLanguage)
        showBanner(prompt)
        _socialPostingFlow.value = current.copy(
            completedSteps = current.completedSteps + nextStep,
            currentStepIndex = (nextStep + 1).coerceAtMost(4)
        )
    }

    fun markSocialPostDone(postUrl: String) {
        val current = _socialPostingFlow.value
        val id = current.savedPostId
        viewModelScope.launch(Dispatchers.IO) {
            if (id != null) {
                db.socialPostDao().getById(id)?.let { existing ->
                    db.socialPostDao().update(
                        existing.copy(
                            status = "POSTED",
                            postUrl = postUrl.ifBlank { existing.postUrl }
                        )
                    )
                }
            }
        }
        if (!current.awaitingPostLink && postUrl.isBlank()) {
            _socialPostingFlow.value = current.copy(
                completedSteps = setOf(0, 1, 2, 3, 4),
                awaitingPostLink = true
            )
        } else {
            _socialPostingFlow.value = SocialPostingFlowState()
            showBanner("Post saved to Social tracker!")
        }
    }

    fun dismissSocialPostingFlow() {
        _socialPostingFlow.value = SocialPostingFlowState()
    }

    fun dismissSocialSession() {
        _socialSession.value = SocialSessionState()
    }

    fun updateSocialPostStats(id: Long, reach: Int, likes: Int, comments: Int, shares: Int, url: String) {
        viewModelScope.launch(Dispatchers.IO) {
            db.socialPostDao().getById(id)?.let { existing ->
                db.socialPostDao().update(
                    existing.copy(
                        reach = reach,
                        likes = likes,
                        comments = comments,
                        shares = shares,
                        postUrl = url.ifBlank { existing.postUrl },
                        status = "POSTED"
                    )
                )
            }
        }
        showBanner("Post stats updated — future posts will learn from this!")
    }

    override fun onCleared() {
        expansion.release()
        deviceController.stopSensors()
        voiceEngine.release()
        mediaManager.release()
        if (powerReceiverRegistered) {
            runCatching { appContext.unregisterReceiver(powerReceiver) }
        }
        super.onCleared()
    }
}
