package com.example.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.JarvisPreferences
import com.example.data.local.JarvisSettings
import com.example.engine.AcousticWakeMonitor
import com.example.engine.WakeWordMatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale

private const val SERVICE_TAG = "JarvisAssistantService"

sealed interface WakeEvent {
    data class Detected(val alias: String, val trailingCommand: String) : WakeEvent
}

/**
 * Real foreground microphone service powering low-power local "Hey ULTRON" detection.
 * Stage 1 uses AcousticWakeMonitor (16 kHz local VAD with adaptive noise floor).
 * Stage 2 verifies speech against WakeWordMatcher (preferring on-device SpeechRecognizer on API 33+).
 * Respects configured listening modes (SCREEN_ON, ALWAYS, CHARGING, MANUAL_PRIVACY) and instant Mute.
 */
class JarvisAssistantService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var prefs: JarvisPreferences
    private lateinit var wakeMonitor: AcousticWakeMonitor

    private var currentSettings = JarvisSettings()
    private var settingsJob: Job? = null
    private var levelJob: Job? = null

    private var stage2Recognizer: SpeechRecognizer? = null
    private var usingOnDevice = false
    private var verifyingStage2 = false
    private var pausedForExternalVoice = false
    private var wakeLock: PowerManager.WakeLock? = null
    private var stateReceiverRegistered = false

    private val stateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            evaluateMonitoringState()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        prefs = JarvisPreferences(applicationContext)
        wakeMonitor = AcousticWakeMonitor(applicationContext)
        registerSystemStateReceiver()

        settingsJob = serviceScope.launch {
            prefs.settingsFlow.collect { s ->
                currentSettings = s
                _isPrivacyMuted.value = s.wakePrivacyMuted || s.wakeListeningMode == "MANUAL_PRIVACY"
                if (!s.wakeWordEnabled && _isRunning.value) {
                    stopServiceCleanly()
                } else if (_isRunning.value) {
                    evaluateMonitoringState()
                }
            }
        }

        levelJob = serviceScope.launch {
            wakeMonitor.liveLevel.collect { lvl ->
                _liveWakeRms.value = lvl
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopServiceCleanly()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_MUTE -> {
                serviceScope.launch {
                    prefs.update { it.copy(wakePrivacyMuted = !it.wakePrivacyMuted) }
                }
                return START_STICKY
            }
            ACTION_PAUSE_FOR_COMMAND -> {
                pausedForExternalVoice = true
                stopAllStageListening()
                _isMicActivelyMonitoring.value = false
                _standbyStatusText.value = "Executing voice command..."
                updateNotification()
                return START_STICKY
            }
            ACTION_RESUME_AFTER_COMMAND -> {
                pausedForExternalVoice = false
                evaluateMonitoringState()
                return START_STICKY
            }
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            _standbyStatusText.value = "Microphone permission required"
            _isRunning.value = false
            stopSelf()
            return START_NOT_STICKY
        }

        ensureChannel()
        val started = runCatching {
            val notification = buildNotification()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notification, 0)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        }.getOrElse { err ->
            Log.e(SERVICE_TAG, "startForeground failed: ${err.message}")
            _standbyStatusText.value = "Foreground service blocked by OS"
            _isRunning.value = false
            stopSelf()
            false
        }

        if (!started) return START_NOT_STICKY

        _isRunning.value = true
        pausedForExternalVoice = false
        serviceScope.launch {
            currentSettings = prefs.current()
            _isPrivacyMuted.value = currentSettings.wakePrivacyMuted || currentSettings.wakeListeningMode == "MANUAL_PRIVACY"
            evaluateMonitoringState()
        }
        return START_STICKY
    }

    private fun evaluateMonitoringState() {
        if (!_isRunning.value) return

        val hasMic = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            stopAllStageListening()
            _isMicActivelyMonitoring.value = false
            _standbyStatusText.value = "Mic permission revoked"
            updateNotification()
            return
        }

        if (pausedForExternalVoice) {
            stopAllStageListening()
            _isMicActivelyMonitoring.value = false
            _standbyStatusText.value = "Interactive command active"
            updateNotification()
            return
        }

        if (currentSettings.wakePrivacyMuted || currentSettings.wakeListeningMode == "MANUAL_PRIVACY") {
            releaseWakeLock()
            stopAllStageListening()
            _isMicActivelyMonitoring.value = false
            _standbyStatusText.value = "Muted (Privacy Mode)"
            updateNotification()
            return
        }

        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        val isScreenOn = pm?.isInteractive ?: true
        val bm = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val plugged = bm?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val isCharging = plugged != 0

        val modeAllows = when (currentSettings.wakeListeningMode) {
            "ALWAYS" -> true
            "CHARGING" -> isCharging
            else -> isScreenOn // "SCREEN_ON" default
        }

        if (!modeAllows) {
            releaseWakeLock()
            stopAllStageListening()
            _isMicActivelyMonitoring.value = false
            _standbyStatusText.value = if (currentSettings.wakeListeningMode == "CHARGING") {
                "Standby paused (Waiting for charger)"
            } else {
                "Standby paused (Screen Off)"
            }
            updateNotification()
            return
        }

        if (currentSettings.wakeListeningMode == "ALWAYS") {
            acquireWakeLock()
        } else {
            releaseWakeLock()
        }

        if (!verifyingStage2 && !wakeMonitor.isMonitoring.value) {
            _isMicActivelyMonitoring.value = true
            _standbyStatusText.value = "Listening for \"${currentSettings.wakeWordPhrase}\""
            updateNotification()
            wakeMonitor.startMonitoring(
                sensitivity = currentSettings.wakeSensitivity,
                requiredVoicedFrames = 6,
                onVoiceDetected = {
                    mainHandler.post { launchStage2Verification() }
                }
            )
        } else {
            _isMicActivelyMonitoring.value = wakeMonitor.isMonitoring.value || verifyingStage2
            updateNotification()
        }
    }

    private fun launchStage2Verification() {
        if (!_isRunning.value || pausedForExternalVoice || verifyingStage2) return
        if (currentSettings.wakePrivacyMuted || currentSettings.wakeListeningMode == "MANUAL_PRIVACY") return
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            _standbyStatusText.value = "Speech recognizer unavailable"
            updateNotification()
            return
        }

        verifyingStage2 = true
        wakeMonitor.stopMonitoring()
        _standbyStatusText.value = "Verifying wake phrase..."
        updateNotification()

        runCatching {
            val lang = currentSettings.aiLanguage
            val canUseOnDevice = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(this) &&
                (lang == "auto" || lang.startsWith("en", ignoreCase = true))

            stage2Recognizer = if (canUseOnDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                usingOnDevice = true
                SpeechRecognizer.createOnDeviceSpeechRecognizer(applicationContext)
            } else {
                usingOnDevice = false
                SpeechRecognizer.createSpeechRecognizer(applicationContext)
            }.apply {
                setRecognitionListener(createStage2Listener())
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1100L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 800L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 900L)
                val targetLang = if (lang != "auto") lang else Locale.getDefault().toLanguageTag()
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, targetLang)
            }
            stage2Recognizer?.startListening(intent)
        }.onFailure {
            Log.w(SERVICE_TAG, "Stage-2 recognizer start failed: ${it.message}")
            finishStage2(matched = false)
        }
    }

    private fun createStage2Listener() = object : RecognitionListener {
        private var dispatched = false

        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) {
            _liveWakeRms.value = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1f)
        }
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit

        override fun onPartialResults(partialResults: Bundle?) {
            if (dispatched) return
            val candidates = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            for (c in candidates) {
                val match = WakeWordMatcher.match(c, currentSettings.wakeWordPhrase)
                // Only fast-dispatch standalone wake immediately on partial; wait for final if trailing command seems incomplete
                if (match.matched && match.trailingCommand.isBlank()) {
                    dispatched = true
                    runCatching { stage2Recognizer?.cancel() }
                    _wakeEvents.tryEmit(WakeEvent.Detected(match.matchedAlias, ""))
                    finishStage2(matched = true)
                    return
                }
            }
        }

        override fun onResults(results: Bundle?) {
            if (dispatched) return
            val candidates = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            for (c in candidates) {
                val match = WakeWordMatcher.match(c, currentSettings.wakeWordPhrase)
                if (match.matched) {
                    dispatched = true
                    _wakeEvents.tryEmit(WakeEvent.Detected(match.matchedAlias, match.trailingCommand))
                    finishStage2(matched = true)
                    return
                }
            }
            finishStage2(matched = false)
        }

        override fun onError(error: Int) {
            if (dispatched) return
            finishStage2(matched = false)
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private fun finishStage2(matched: Boolean) {
        verifyingStage2 = false
        runCatching { stage2Recognizer?.destroy() }
        stage2Recognizer = null
        _liveWakeRms.value = 0f

        if (matched) {
            pausedForExternalVoice = true
            _isMicActivelyMonitoring.value = false
            _standbyStatusText.value = "Wake word triggered!"
            updateNotification()
            // Safety fallback: auto re-arm after 18s if caller didn't invoke resume explicitly
            mainHandler.postDelayed({
                if (pausedForExternalVoice && _isRunning.value) {
                    pausedForExternalVoice = false
                    evaluateMonitoringState()
                }
            }, 18_000L)
        } else {
            mainHandler.postDelayed({
                if (_isRunning.value) evaluateMonitoringState()
            }, 380L)
        }
    }

    private fun stopAllStageListening() {
        verifyingStage2 = false
        wakeMonitor.stopMonitoring()
        mainHandler.post {
            runCatching { stage2Recognizer?.destroy() }
            stage2Recognizer = null
        }
        _liveWakeRms.value = 0f
    }

    @SuppressLint("WakelockTimeout")
    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Ultron::WakeWordStandby").apply {
            setReferenceCounted(false)
            acquire(30 * 60 * 1000L) // Safe bounded 30-min lease refreshed on state eval
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        wakeLock = null
    }

    private fun stopServiceCleanly() {
        _isRunning.value = false
        _isMicActivelyMonitoring.value = false
        _standbyStatusText.value = "Standby Off"
        stopAllStageListening()
        releaseWakeLock()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun registerSystemStateReceiver() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(stateReceiver, filter, RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(stateReceiver, filter)
            }
            stateReceiverRegistered = true
        }
    }

    override fun onDestroy() {
        _isRunning.value = false
        _isMicActivelyMonitoring.value = false
        stopAllStageListening()
        releaseWakeLock()
        if (stateReceiverRegistered) {
            runCatching { unregisterReceiver(stateReceiver) }
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.assistant_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.assistant_channel_desc)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            },
            PendingIntent.FLAG_IMMUTABLE
        )
        val muteLabel = if (_isPrivacyMuted.value) {
            getString(R.string.action_resume_mic)
        } else {
            getString(R.string.action_mute_mic)
        }
        val muteIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, JarvisAssistantService::class.java).apply { action = ACTION_TOGGLE_MUTE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, JarvisAssistantService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_ultron_notification)
            .setContentTitle(getString(R.string.assistant_service_title))
            .setContentText(_standbyStatusText.value)
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .addAction(0, muteLabel, muteIntent)
            .addAction(0, getString(R.string.action_stop_service), stopIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun updateNotification() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        runCatching { nm.notify(NOTIFICATION_ID, buildNotification()) }
    }

    companion object {
        const val CHANNEL_ID = "jarvis_assistant_core"
        const val NOTIFICATION_ID = 4041
        const val ACTION_STOP = "com.example.jarvis.ACTION_STOP_SERVICE"
        const val ACTION_TOGGLE_MUTE = "com.example.jarvis.ACTION_TOGGLE_MUTE"
        const val ACTION_PAUSE_FOR_COMMAND = "com.example.jarvis.ACTION_PAUSE_FOR_COMMAND"
        const val ACTION_RESUME_AFTER_COMMAND = "com.example.jarvis.ACTION_RESUME_AFTER_COMMAND"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _isMicActivelyMonitoring = MutableStateFlow(false)
        val isMicActivelyMonitoring: StateFlow<Boolean> = _isMicActivelyMonitoring.asStateFlow()

        private val _isPrivacyMuted = MutableStateFlow(false)
        val isPrivacyMuted: StateFlow<Boolean> = _isPrivacyMuted.asStateFlow()

        private val _standbyStatusText = MutableStateFlow("Standby Off")
        val standbyStatusText: StateFlow<String> = _standbyStatusText.asStateFlow()

        private val _liveWakeRms = MutableStateFlow(0f)
        val liveWakeRms: StateFlow<Float> = _liveWakeRms.asStateFlow()

        private val _wakeEvents = MutableSharedFlow<WakeEvent>(extraBufferCapacity = 8)
        val wakeEvents: SharedFlow<WakeEvent> = _wakeEvents.asSharedFlow()

        fun start(context: Context) {
            val intent = Intent(context, JarvisAssistantService::class.java)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun pauseForInteractiveCommand(context: Context) {
            if (!_isRunning.value) return
            val intent = Intent(context, JarvisAssistantService::class.java).apply {
                action = ACTION_PAUSE_FOR_COMMAND
            }
            runCatching { context.startService(intent) }
        }

        fun resumeAfterCommand(context: Context) {
            if (!_isRunning.value) return
            val intent = Intent(context, JarvisAssistantService::class.java).apply {
                action = ACTION_RESUME_AFTER_COMMAND
            }
            runCatching { context.startService(intent) }
        }

        fun toggleMute(context: Context) {
            if (!_isRunning.value) return
            val intent = Intent(context, JarvisAssistantService::class.java).apply {
                action = ACTION_TOGGLE_MUTE
            }
            runCatching { context.startService(intent) }
        }

        fun stop(context: Context) {
            val intent = Intent(context, JarvisAssistantService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.stopService(intent) }
            _isRunning.value = false
            _isMicActivelyMonitoring.value = false
            _standbyStatusText.value = "Standby Off"
        }
    }
}
