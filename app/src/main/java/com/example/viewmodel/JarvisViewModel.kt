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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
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

private const val TAG = "JarvisViewModel"

sealed interface PendingSensitiveAction {
    data class SendSms(val recipient: String, val body: String) : PendingSensitiveAction
    data class DialCall(val target: String) : PendingSensitiveAction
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

    val settings: StateFlow<JarvisSettings> = prefs.settingsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        JarvisSettings()
    )

    val telemetry: StateFlow<DeviceTelemetry> = deviceController.telemetry
    val isWakeServiceRunning: StateFlow<Boolean> = JarvisAssistantService.isRunning
    val availableVoices: StateFlow<List<VoiceUiOption>> = voiceEngine.availableVoices
    val partialTranscript: StateFlow<String> = voiceEngine.partialTranscript
    val voiceError: StateFlow<String?> = voiceEngine.voiceError
    val rmsLevel: StateFlow<Float> = voiceEngine.rmsLevel
    val isListening: StateFlow<Boolean> = voiceEngine.isListening
    val isSpeaking: StateFlow<Boolean> = voiceEngine.isSpeaking
    val ttsReady: StateFlow<Boolean> = voiceEngine.ttsReadyFlow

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

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _isThinking = MutableStateFlow(false)
    val isThinking: StateFlow<Boolean> = _isThinking.asStateFlow()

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

    init {
        JarvisReminderWorker.ensureChannel(appContext)
        deviceController.startSensors()
        loadInstalledApps()
        initDatabaseAndSession()
        observeNotificationAlerts()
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
        }
    }

    private fun observeNotificationAlerts() {
        viewModelScope.launch {
            JarvisNotificationListenerService.spokenAlerts.collect { spoken ->
                speakIfAllowed(spoken)
            }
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
        if (text.isBlank() || _isThinking.value) return

        _aiError.value = null
        _streamingReply.value = ""

        viewModelScope.launch {
            val convId = _activeConversationId.value ?: run {
                val created = db.conversationDao().insert(ConversationEntity(title = text.take(28)))
                _activeConversationId.value = created
                created
            }

            val historyBefore = db.messageDao().getForConversation(convId)
            if (historyBefore.isEmpty()) {
                db.conversationDao().updateTitleAndTime(convId, text.take(32))
            } else {
                db.conversationDao().touch(convId)
            }
            db.messageDao().insert(MessageEntity(conversationId = convId, role = "user", content = text))

            // Fast path: open an app without calling the AI
            val cmd = Regex("^(?:open|launch) (.+)$|^(.+?) (?:kholo|khulo|open koro|খোলো)$", RegexOption.IGNORE_CASE)
                .find(text.trimEnd('.', '!', '।'))
            val app = cmd?.let { it.groupValues[1].ifBlank { it.groupValues[2] } }
            if (app != null && app.split(" ").size <= 3 && appLauncher.findBestMatch(app) != null) {
                val (ok, label) = appLauncher.launchByNaturalName(app)
                val reply = if (ok) "Opening $app, sir." else label
                db.messageDao().insert(MessageEntity(conversationId = convId, role = "model", content = reply))
                if (forceSpeak || prefs.current().autoSpeakReplies) voiceEngine.speak(reply)
                return@launch
            }

            _isThinking.value = true
            speechMuted = false
            var spoken = 0
            var firstMs = 0L
            val started = System.currentTimeMillis()
            try {
                // Lightweight live data grounding when user asks about weather
                val liveContext = maybeFetchLiveContext(text)
                val currentSettings = prefs.current()
                val allMemories = db.memoryDao().getAllSnapshot()
                val telemetrySummary = deviceController.buildTelemetrySummaryForAi()

                val response = aiEngine.chatStream(
                    preferredModel = currentSettings.preferredModel,
                    addressTitle = currentSettings.preferredAddressTitle,
                    aiLanguage = currentSettings.aiLanguage,
                    memories = allMemories,
                    telemetrySummary = telemetrySummary,
                    historyMessages = historyBefore,
                    userMessage = text,
                    liveContext = liveContext,
                    onPartialText = { partial ->
                        _streamingReply.value = partial
                        if (firstMs == 0L) firstMs = System.currentTimeMillis() - started
                        val safe = partial.substringBefore("[[")
                        var end = 0
                        for (i in spoken until safe.length - 1) {
                            if (safe[i] in ".!?।" && safe[i + 1].isWhitespace()) end = i + 1
                        }
                        if (end > spoken && !speechMuted && (forceSpeak || currentSettings.autoSpeakReplies)) {
                            val s = currentSettings
                            voiceEngine.speak(safe.substring(spoken, end), s.voiceLanguage, s.selectedVoiceName,
                                s.speechSpeed, s.speechPitch, s.voiceVolume, queue = spoken > 0)
                            spoken = end
                        }
                    }
                )

                val executedBadges = mutableListOf<String>()
                response.actions.forEach { action ->
                    val badge = executeParsedAction(action)
                    if (badge != null) executedBadges.add(badge)
                }

                val savedMsg = response.cleanText.ifBlank { "Task completed." }
                db.messageDao().insert(
                    MessageEntity(
                        conversationId = convId,
                        role = "model",
                        content = savedMsg,
                        actionBadge = executedBadges.joinToString(" • ").ifBlank { null }
                    )
                )
                _geminiHealthStatus.value = "Online • ${response.modelUsed} • ${firstMs / 1000.0}s"
                _streamingReply.value = ""
                _isThinking.value = false

                if (!speechMuted && (forceSpeak || currentSettings.autoSpeakReplies)) {
                    voiceEngine.speak(
                        queue = spoken > 0,
                        text = savedMsg.drop(spoken).ifBlank { "." },
                        languageTag = currentSettings.voiceLanguage,
                        preferredVoiceName = currentSettings.selectedVoiceName,
                        speed = currentSettings.speechSpeed,
                        pitch = currentSettings.speechPitch,
                        volume = currentSettings.voiceVolume,
                        onFinished = {
                            if (currentSettings.continuousListening && deviceController.telemetry.value.hasMicPermission) {
                                viewModelScope.launch {
                                    delay(350L)
                                    startVoiceInput()
                                }
                            }
                        }
                    )
                    voiceEngine.lastSpokenText = savedMsg
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI response timed out", e)
                _aiError.value = "Connection to Gemini timed out. Please try again."
                _geminiHealthStatus.value = "Timeout"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini chat error", e)
                val msg = e.localizedMessage ?: "AI request failed."
                _aiError.value = msg
                _geminiHealthStatus.value = "Error • Check App Check / network"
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

    private suspend fun maybeFetchLiveContext(text: String): String? {
        val lower = text.lowercase()
        val asksWeather = "weather" in lower || "temperature" in lower || "abohawa" in lower || "mausam" in lower || "বৃৃষ্টি" in lower
        if (asksWeather) {
            val coords = deviceController.getLastCoordinates()
            val report = if (coords != null) {
                webIntel.fetchWeatherByCoords(coords.first, coords.second, "Current Location").getOrNull()
            } else {
                // Attempt city extraction if present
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
            "REMINDER" -> {
                db.noteDao().insert(
                    NoteEntity(
                        kind = "REMINDER",
                        title = action.payload,
                        dueAtMillis = System.currentTimeMillis() + 60 * 60 * 1000L
                    )
                )
                JarvisReminderWorker.scheduleReminder(appContext, "Ultron Reminder", action.payload, 60L)
                "Reminder saved"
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
                "Weather checked: $city"
            }
            "SEARCH_WEB" -> {
                appLauncher.searchWeb(action.payload)
                "Web search opened"
            }
            "SEARCH_YT" -> {
                appLauncher.searchYouTube(action.payload)
                "YouTube search opened"
            }
            "DIAL" -> {
                _pendingAction.value = PendingSensitiveAction.DialCall(action.payload)
                "Confirmation requested"
            }
            "SMS" -> {
                val parts = action.payload.split("::", limit = 2)
                if (parts.size == 2) {
                    _pendingAction.value = PendingSensitiveAction.SendSms(parts[0].trim(), parts[1].trim())
                    "SMS confirmation requested"
                } else null
            }
            "ALARM" -> {
                val parts = action.payload.split("::", limit = 2)
                val timeParts = parts.firstOrNull()?.split(":")
                val h = timeParts?.getOrNull(0)?.toIntOrNull() ?: 7
                val m = timeParts?.getOrNull(1)?.toIntOrNull() ?: 0
                val label = parts.getOrNull(1) ?: "Ultron Alarm"
                appLauncher.setSystemAlarm(h, m, label)
                "Alarm intent sent"
            }
            "BRIEFING" -> {
                runDailyBriefing()
                "Daily briefing triggered"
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
        }
    }

    fun dismissPendingAction() {
        _pendingAction.value = null
    }

    // ---- Voice Engine ----

    fun startVoiceInput() {
        speechMuted = true
        voiceEngine.stopSpeaking()
        viewModelScope.launch {
            val s = prefs.current()
            voiceEngine.startListening(
                languageTag = s.aiLanguage,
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

    override fun onCleared() {
        deviceController.stopSensors()
        voiceEngine.release()
        if (powerReceiverRegistered) {
            runCatching { appContext.unregisterReceiver(powerReceiver) }
        }
        super.onCleared()
    }
}
