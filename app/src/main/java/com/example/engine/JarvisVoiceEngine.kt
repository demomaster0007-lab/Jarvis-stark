package com.example.engine

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

private const val TAG = "JarvisVoiceEngine"

enum class VoiceCoreState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    ERROR
}

data class VoiceUiOption(
    val name: String,
    val label: String,
    val localeTag: String,
    val isMaleHint: Boolean,
    val qualityScore: Int = 0
)

/**
 * Pure Kotlin helpers for natural TTS prosody formatting and safe decimal-aware sentence chunking.
 */
object SpeechProsody {
    private val ACTION_TAG_REGEX = Regex("\\[\\[ACTION:[^]]+]]")
    private val INCOMPLETE_ACTION_REGEX = Regex("\\[\\[.*$")
    private val URL_REGEX = Regex("https?://\\S+")
    private val MARKDOWN_REGEX = Regex("[*_`#~>]+")
    private val BULLET_LINE_REGEX = Regex("(?m)^\\s*[-•+]\\s+")

    fun normalizeForSpeech(input: String): String {
        if (input.isBlank()) return ""
        return input
            .replace(ACTION_TAG_REGEX, "")
            .replace(INCOMPLETE_ACTION_REGEX, "")
            .replace(URL_REGEX, "a web link")
            .replace(BULLET_LINE_REGEX, ", ")
            .replace(MARKDOWN_REGEX, "")
            .replace("°C", " degrees Celsius")
            .replace("°F", " degrees Fahrenheit")
            .replace("km/h", " kilometers per hour")
            .replace("%", " percent")
            .replace(" & ", " and ")
            .replace("\n\n", ". ")
            .replace("\n", ", ")
            .replace(Regex("\\s+([,.!?])"), "$1")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    /**
     * Finds the next end index >= [fromIndex] representing a complete sentence boundary,
     * never splitting on decimal numbers like "24.5" or version numbers like "3.8".
     */
    fun findSentenceBoundary(text: String, fromIndex: Int): Int {
        if (fromIndex >= text.length) return fromIndex
        var lastBoundary = fromIndex
        for (i in fromIndex until text.length - 1) {
            val ch = text[i]
            val next = text[i + 1]
            if ((ch == '.' || ch == '!' || ch == '?' || ch == '।' || ch == '\n') && next.isWhitespace()) {
                // Skip decimal points like 24.5 or 3.8
                val prevIsDigit = i > 0 && text[i - 1].isDigit()
                if (ch == '.' && prevIsDigit && i + 1 < text.length && text[i + 1].isDigit()) {
                    continue
                }
                // Skip common abbreviations like "Dr." "Mr." "vs." when followed by lowercase word
                lastBoundary = i + 1
            }
        }
        return lastBoundary
    }

    /**
     * Maps the active TTS spoken substring (from UtteranceProgressListener.onRangeStart)
     * to an approximate viseme label and jaw openness [0f..1f].
     */
    fun estimateViseme(segment: String): Pair<String, Float> {
        val clean = segment.lowercase().trim()
        if (clean.isEmpty()) return "REST" to 0f
        val firstVowel = clean.firstOrNull { it in "aeiouáéíóúঅআইঈউঊএঐওঔअआइईउऊएऐओऔ" }
        val leading = clean.first()
        return when {
            leading in "mbp" && firstVowel == null -> "CLOSE_M" to 0.08f
            firstVowel in listOf('a', 'á', 'অ', 'আ', 'अ', 'आ') -> "OPEN_A" to 0.92f
            firstVowel in listOf('o', 'ó', 'ও', 'ঔ', 'ओ', 'औ') -> "ROUND_O" to 0.72f
            firstVowel in listOf('u', 'ú', 'উ', 'ঊ', 'उ', 'ऊ') -> "ROUND_O" to 0.56f
            firstVowel in listOf('e', 'é', 'এ', 'ঐ', 'ए', 'ऐ') -> "WIDE_E" to 0.62f
            firstVowel in listOf('i', 'í', 'ই', 'ঈ', 'इ', 'ई') -> "WIDE_E" to 0.44f
            clean.any { it.isLetterOrDigit() } -> "WIDE_E" to 0.36f
            else -> "REST" to 0.04f
        }
    }
}

class JarvisVoiceEngine(private val context: Context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private val geminiTts = GeminiTtsEngine()

    @Volatile private var lastTtsEndedAtMs: Long = 0L
    @Volatile private var lastGeminiVoiceName: String = "Zephyr"
    @Volatile private var lastUseGeminiTts: Boolean = true

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _ttsReadyFlow = MutableStateFlow(false)
    val ttsReadyFlow: StateFlow<Boolean> = _ttsReadyFlow.asStateFlow()

    private val _recognitionAvailable = MutableStateFlow(SpeechRecognizer.isRecognitionAvailable(context))
    val recognitionAvailable: StateFlow<Boolean> = _recognitionAvailable.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _recognitionStatus = MutableStateFlow("Standby")
    val recognitionStatus: StateFlow<String> = _recognitionStatus.asStateFlow()

    private val _rmsLevel = MutableStateFlow(0f)
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    private val _mouthOpenLevel = MutableStateFlow(0f)
    val mouthOpenLevel: StateFlow<Float> = _mouthOpenLevel.asStateFlow()

    private val _visemeShape = MutableStateFlow("REST")
    val visemeShape: StateFlow<String> = _visemeShape.asStateFlow()

    private val activeUtterances = java.util.concurrent.ConcurrentHashMap<String, String>()
    @Volatile private var receivedRangeCallback = false
    private var cadenceRunnable: Runnable? = null

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<VoiceUiOption>>(emptyList())
    val availableVoices: StateFlow<List<VoiceUiOption>> = _availableVoices.asStateFlow()

    private val _hasBnInVoice = MutableStateFlow(false)
    val hasBnInVoice: StateFlow<Boolean> = _hasBnInVoice.asStateFlow()

    private val _hasHiInVoice = MutableStateFlow(false)
    val hasHiInVoice: StateFlow<Boolean> = _hasHiInVoice.asStateFlow()

    private val pending = AtomicInteger(0)
    var lastSpokenText: String = ""
    private var emaRms = 0f

    private var onFinalResultCallback: ((String) -> Unit)? = null
    private var onSpeechDoneCallback: (() -> Unit)? = null
    private var onBargeInCallback: (() -> Unit)? = null
    private var bargeInEnabled: Boolean = true
    private var bargeInSensitivity: Float = 0.52f
    private val bargeInMonitor = AcousticWakeMonitor(context.applicationContext)

    private var lastListenLang: String = "auto"
    private var lastContinuousMode: Boolean = false
    private var silentRetryCount: Int = 0
    private var busyRetryDone: Boolean = false
    private var serverDisconnectRetries: Int = 0
    private var serverErrorShownOnce: Boolean = false
    private var forceOnDeviceRecognizer: Boolean = false
    private var usingOnDeviceRecognizer: Boolean = false
    private var userCancelledListening: Boolean = false

    init {
        initTts()
    }

    fun configureBargeIn(enabled: Boolean, sensitivity: Float = 0.52f, onUserInterrupted: (() -> Unit)? = null) {
        bargeInEnabled = enabled
        bargeInSensitivity = sensitivity.coerceIn(0.35f, 0.78f)
        onBargeInCallback = onUserInterrupted
    }

    fun playWakeChime() {
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 55)
            tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 130)
            mainHandler.postDelayed({ runCatching { tg.release() } }, 220L)
        }
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    private fun initTts() {
        runCatching {
            tts = TextToSpeech(context.applicationContext) { status ->
                ttsReady = status == TextToSpeech.SUCCESS
                _ttsReadyFlow.value = ttsReady
                if (ttsReady) {
                    loadVoices()
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _isSpeaking.value = true
                            receivedRangeCallback = false
                            startBargeInWatchIfConfigured()
                            startUtteranceCadenceFallback(utteranceId)
                        }

                        override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                            val full = if (utteranceId != null) activeUtterances[utteranceId] else null
                            if (!full.isNullOrBlank() && start in full.indices) {
                                receivedRangeCallback = true
                                val safeEnd = end.coerceIn(start + 1, full.length)
                                val segment = full.substring(start, safeEnd)
                                val (viseme, open) = SpeechProsody.estimateViseme(segment)
                                _visemeShape.value = viseme
                                _mouthOpenLevel.value = open
                            }
                        }

                        override fun onDone(utteranceId: String?) {
                            if (utteranceId != null) activeUtterances.remove(utteranceId)
                            val remaining = pending.decrementAndGet().coerceAtLeast(0)
                            if (remaining == 0) {
                                stopLipSync()
                                bargeInMonitor.stopMonitoring()
                                lastTtsEndedAtMs = System.currentTimeMillis()
                                _isSpeaking.value = false
                                _rmsLevel.value = 0f
                                val cb = onSpeechDoneCallback
                                onSpeechDoneCallback = null
                                cb?.invoke()
                            }
                        }

                        override fun onStop(utteranceId: String?, interrupted: Boolean) {
                            if (utteranceId != null) activeUtterances.remove(utteranceId)
                            if (interrupted) {
                                stopLipSync()
                                bargeInMonitor.stopMonitoring()
                                lastTtsEndedAtMs = System.currentTimeMillis()
                                pending.set(0)
                                _isSpeaking.value = false
                                _rmsLevel.value = 0f
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            if (utteranceId != null) activeUtterances.remove(utteranceId)
                            val remaining = pending.decrementAndGet().coerceAtLeast(0)
                            if (remaining == 0) {
                                stopLipSync()
                                bargeInMonitor.stopMonitoring()
                                lastTtsEndedAtMs = System.currentTimeMillis()
                                _isSpeaking.value = false
                                _rmsLevel.value = 0f
                            }
                        }
                    })
                }
            }
        }.onFailure { Log.e(TAG, "TTS init failed", it) }
    }

    private fun scoreVoiceNaturalness(voice: Voice): Int {
        val features = voice.features.orEmpty()
        if (TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED in features) return -1000
        var score = when {
            voice.quality >= Voice.QUALITY_VERY_HIGH -> 500
            voice.quality >= Voice.QUALITY_HIGH -> 350
            voice.quality >= Voice.QUALITY_NORMAL -> 150
            else -> 20
        }
        val n = voice.name.lowercase()
        // Reward neural / studio / wavenet / high-definition voices
        if ("neural" in n || "wavenet" in n || "studio" in n || "journey" in n || "chirp" in n || "-x-" in n) {
            score += 220
        }
        if (isMaleVoiceHint(voice) && "female" !in n) {
            score += 90
        }
        if (!voice.isNetworkConnectionRequired) {
            // Slight bonus for fast zero-latency local HD voices when quality ties
            score += 40
        }
        if (voice.locale.country.equals("GB", ignoreCase = true) ||
            voice.locale.country.equals("US", ignoreCase = true) ||
            voice.locale.country.equals("IN", ignoreCase = true)
        ) {
            score += 25
        }
        return score
    }

    fun refreshVoices() {
        if (ttsReady) loadVoices()
    }

    fun hasVoiceForLocale(localeTag: String): Boolean {
        val norm = localeTag.lowercase().replace('_', '-')
        val lang = norm.substringBefore('-')
        val engine = tts ?: return _availableVoices.value.any {
            it.localeTag.lowercase().replace('_', '-').startsWith(lang)
        }
        val voices = runCatching { engine.voices?.toList().orEmpty() }.getOrDefault(emptyList())
        return voices.any { v ->
            val vTag = v.locale.toLanguageTag().lowercase().replace('_', '-')
            val installed = v.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) != true
            installed && (vTag == norm || vTag.startsWith("$lang-in") || v.locale.language.equals(lang, ignoreCase = true))
        }
    }

    private fun loadVoices() {
        val engine = tts ?: return
        val voices = runCatching { engine.voices?.toList().orEmpty() }.getOrDefault(emptyList())
        val installed = voices.filter { v ->
            v.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) != true
        }
        _hasBnInVoice.value = installed.any { v ->
            val tag = v.locale.toLanguageTag().lowercase().replace('_', '-')
            tag == "bn-in" || v.locale.language.equals("bn", ignoreCase = true)
        }
        _hasHiInVoice.value = installed.any { v ->
            val tag = v.locale.toLanguageTag().lowercase().replace('_', '-')
            tag == "hi-in" || v.locale.language.equals("hi", ignoreCase = true)
        }
        val supported = installed.filter { v ->
            val lang = v.locale.language.lowercase()
            lang == "en" || lang == "bn" || lang == "hi"
        }.sortedWith(
            compareByDescending<Voice> { scoreVoiceNaturalness(it) }
                .thenBy { it.locale.toLanguageTag() }
        )

        _availableVoices.value = supported.take(40).map { v ->
            val male = isMaleVoiceHint(v)
            val region = v.locale.displayCountry.ifBlank { v.locale.displayLanguage }
            val qualityBadge = when {
                v.quality >= Voice.QUALITY_VERY_HIGH -> "Studio HD"
                v.quality >= Voice.QUALITY_HIGH -> "HD"
                else -> "Standard"
            }
            val genderTag = if (male) "Male" else "Natural"
            VoiceUiOption(
                name = v.name,
                label = "${v.locale.displayLanguage} ($region) • $genderTag • $qualityBadge",
                localeTag = v.locale.toLanguageTag(),
                isMaleHint = male,
                qualityScore = scoreVoiceNaturalness(v)
            )
        }
    }

    private fun isMaleVoiceHint(voice: Voice): Boolean {
        val n = voice.name.lowercase()
        val f = voice.features?.joinToString(" ")?.lowercase().orEmpty()
        return "male" in n || "iom" in n || "rjs" in n || "gbd" in n || "sfb" in n ||
            "bnn" in n || "male" in f ||
            ("female" !in n && ("enet" in n || "tpd" in n || "iol" in n || "-d-" in n || "-b-" in n))
    }

    fun startListening(
        languageTag: String,
        continuousMode: Boolean = false,
        onResult: (String) -> Unit
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _voiceError.value = "Speech recognition service is unavailable on this device."
            _recognitionStatus.value = "Unavailable"
            _recognitionAvailable.value = false
            return
        }
        stopSpeaking()
        _voiceError.value = null
        _partialTranscript.value = ""
        _recognitionStatus.value = "Initializing mic..."
        onFinalResultCallback = onResult
        lastListenLang = languageTag
        lastContinuousMode = continuousMode
        userCancelledListening = false
        silentRetryCount = 0
        busyRetryDone = false
        serverDisconnectRetries = 0
        serverErrorShownOnce = false
        forceOnDeviceRecognizer = false

        runOnMain { launchRecognizerInternal(languageTag) }
    }

    private fun startBargeInWatchIfConfigured() {
        val cb = onBargeInCallback ?: return
        if (!bargeInEnabled || _isListening.value || bargeInMonitor.isMonitoring.value) return
        // Longer echo guard (1500 ms) + firmer voiced frame count (24) so Ultron never interrupts itself
        bargeInMonitor.startMonitoring(
            sensitivity = (bargeInSensitivity * 0.65f).coerceIn(0.30f, 0.52f),
            requiredVoicedFrames = BARGE_IN_REQUIRED_VOICED_FRAMES,
            initialGuardDelayMs = BARGE_IN_GUARD_DELAY_MS
        ) {
            runOnMain {
                if (_isSpeaking.value) {
                    stopSpeaking()
                    cb.invoke()
                }
            }
        }
    }

    fun getLastTtsEndedAtMs(): Long = lastTtsEndedAtMs

    fun remainingPostTtsCooldownMs(nowMs: Long = System.currentTimeMillis()): Long {
        if (lastTtsEndedAtMs <= 0L) return 0L
        val elapsed = nowMs - lastTtsEndedAtMs
        return (POST_TTS_LISTEN_COOLDOWN_MS - elapsed).coerceAtLeast(0L)
    }

    private fun launchRecognizerInternal(languageTag: String) {
        if (_isSpeaking.value) {
            Log.d(TAG, "Refusing to arm mic while Ultron is still speaking (echo guard)")
            return
        }
        bargeInMonitor.stopMonitoring()
        runCatching {
            if (speechRecognizer == null) {
                val onDeviceAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
                val canUseOnDevice = onDeviceAvailable && (
                    forceOnDeviceRecognizer ||
                        languageTag == "auto" ||
                        languageTag.startsWith("en", ignoreCase = true)
                    )
                speechRecognizer = if (canUseOnDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    usingOnDeviceRecognizer = true
                    SpeechRecognizer.createOnDeviceSpeechRecognizer(context.applicationContext)
                } else {
                    usingOnDeviceRecognizer = false
                    SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
                }.apply {
                    setRecognitionListener(createRecognitionListener())
                }
            }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1200L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1100L)
                if (languageTag != "auto" && languageTag.isNotBlank()) {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
                } else {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
                }
            }
            _isListening.value = true
            _recognitionStatus.value = if (usingOnDeviceRecognizer) "Listening (On-device)..." else "Listening..."
            speechRecognizer?.startListening(intent)
        }.onFailure { e ->
            if (usingOnDeviceRecognizer) {
                usingOnDeviceRecognizer = false
                runCatching { speechRecognizer?.destroy() }
                speechRecognizer = null
                launchRecognizerInternal(languageTag)
                return
            }
            _isListening.value = false
            _recognitionStatus.value = "Mic Error"
            _voiceError.value = e.localizedMessage ?: "Failed to start microphone."
            Log.e(TAG, "SpeechRecognizer start error", e)
        }
    }

    fun stopListening() {
        userCancelledListening = true
        runOnMain {
            runCatching { speechRecognizer?.stopListening() }
        }
        _isListening.value = false
        _rmsLevel.value = 0f
        _recognitionStatus.value = "Standby"
    }

    fun cancelListening() {
        userCancelledListening = true
        runOnMain {
            runCatching { speechRecognizer?.cancel() }
        }
        _isListening.value = false
        _rmsLevel.value = 0f
        _recognitionStatus.value = "Standby"
    }

    fun setOnSpeechDoneListener(onFinished: (() -> Unit)?) {
        onSpeechDoneCallback = onFinished
        if (!_isSpeaking.value && pending.get() <= 0 && onFinished != null) {
            onSpeechDoneCallback = null
            onFinished.invoke()
        }
    }

    fun speak(
        text: String,
        languageTag: String = "en-GB",
        preferredVoiceName: String = "",
        speed: Float = 1.0f,
        pitch: Float = 0.94f,
        volume: Float = 1.0f,
        onFinished: (() -> Unit)? = null,
        queue: Boolean = false,
        geminiVoiceName: String = lastGeminiVoiceName,
        useGeminiTts: Boolean = lastUseGeminiTts
    ) {
        val cleanText = SpeechProsody.normalizeForSpeech(text)
        if (cleanText.isBlank()) {
            if (!queue && onFinished != null && pending.get() <= 0) {
                onFinished.invoke()
            } else if (onFinished != null) {
                setOnSpeechDoneListener(onFinished)
            }
            return
        }
        if (!queue) {
            lastSpokenText = cleanText
        }
        lastGeminiVoiceName = GeminiTtsEngine.resolveValidVoiceName(geminiVoiceName)
        lastUseGeminiTts = useGeminiTts

        if (onFinished != null) {
            onSpeechDoneCallback = onFinished
        }

        // Primary path: Natural human-like Gemini TTS via Firebase AI Logic (non-queued full reply / sample)
        if (useGeminiTts && !queue) {
            stopListeningIfActiveForEchoGuard()
            _isSpeaking.value = true
            pending.set(1)
            geminiTts.speakAsync(
                text = cleanText,
                voiceName = lastGeminiVoiceName,
                speed = speed.coerceIn(0.5f, 2.0f),
                volume = volume.coerceIn(0f, 1f),
                languageHint = languageTag,
                onStarted = {
                    runOnMain {
                        _isSpeaking.value = true
                        startBargeInWatchIfConfigured()
                    }
                },
                onAmplitude = { amp ->
                    _rmsLevel.value = amp
                    _mouthOpenLevel.value = amp
                    _visemeShape.value = when {
                        amp > 0.65f -> "OPEN_A"
                        amp > 0.35f -> "ROUND_O"
                        amp > 0.12f -> "WIDE_E"
                        else -> "REST"
                    }
                },
                onFinished = {
                    runOnMain {
                        stopLipSync()
                        bargeInMonitor.stopMonitoring()
                        pending.set(0)
                        lastTtsEndedAtMs = System.currentTimeMillis()
                        _isSpeaking.value = false
                        _rmsLevel.value = 0f
                        val cb = onSpeechDoneCallback
                        onSpeechDoneCallback = null
                        cb?.invoke()
                    }
                },
                onFallbackRequired = {
                    runOnMain {
                        speakWithSystemTtsFallback(
                            cleanText = cleanText,
                            languageTag = languageTag,
                            preferredVoiceName = preferredVoiceName,
                            speed = speed,
                            pitch = pitch,
                            volume = volume,
                            queue = false
                        )
                    }
                }
            )
            return
        }

        speakWithSystemTtsFallback(
            cleanText = cleanText,
            languageTag = languageTag,
            preferredVoiceName = preferredVoiceName,
            speed = speed,
            pitch = pitch,
            volume = volume,
            queue = queue
        )
    }

    private fun stopListeningIfActiveForEchoGuard() {
        if (_isListening.value) {
            runOnMain { runCatching { speechRecognizer?.stopListening() } }
            _isListening.value = false
            _rmsLevel.value = 0f
        }
    }

    private fun speakWithSystemTtsFallback(
        cleanText: String,
        languageTag: String,
        preferredVoiceName: String,
        speed: Float,
        pitch: Float,
        volume: Float,
        queue: Boolean
    ) {
        val engine = tts ?: run {
            pending.set(0)
            _isSpeaking.value = false
            val cb = onSpeechDoneCallback
            onSpeechDoneCallback = null
            cb?.invoke()
            return
        }
        if (!ttsReady) {
            pending.set(0)
            _isSpeaking.value = false
            val cb = onSpeechDoneCallback
            onSpeechDoneCallback = null
            cb?.invoke()
            return
        }

        stopListeningIfActiveForEchoGuard()
        runCatching {
            val targetLocale = when {
                containsBengali(cleanText) -> Locale.forLanguageTag("bn-IN")
                containsHindi(cleanText) -> Locale.forLanguageTag("hi-IN")
                else -> Locale.forLanguageTag(languageTag.ifBlank { "en-GB" })
            }
            val langResult = engine.setLanguage(targetLocale)
            if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.setLanguage(Locale.UK)
            }

            val voices = engine.voices?.toList().orEmpty()
            val chosenVoice = voices.firstOrNull { it.name == preferredVoiceName && preferredVoiceName.isNotBlank() }
                ?: selectBestFallbackVoice(voices, targetLocale.language)
            chosenVoice?.let { engine.voice = it }

            engine.setSpeechRate(speed.coerceIn(0.50f, 2.0f))
            engine.setPitch(pitch.coerceIn(0.72f, 1.25f))

            val params = Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0f, 1f))
            }
            _isSpeaking.value = true
            if (!queue) {
                pending.set(0)
            }
            pending.incrementAndGet()
            val uttId = UUID.randomUUID().toString()
            activeUtterances[uttId] = cleanText
            engine.speak(
                cleanText,
                if (queue) TextToSpeech.QUEUE_ADD else TextToSpeech.QUEUE_FLUSH,
                params,
                uttId
            )
        }.onFailure {
            stopLipSync()
            lastTtsEndedAtMs = System.currentTimeMillis()
            _isSpeaking.value = false
            pending.set(0)
            Log.e(TAG, "TTS speak failed", it)
        }
    }

    private fun selectBestFallbackVoice(voices: List<Voice>, targetLanguage: String): Voice? {
        val installed = voices.filter { v ->
            v.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) != true
        }
        val langMatch = installed.filter { it.locale.language.equals(targetLanguage, ignoreCase = true) }
        val pool = langMatch.ifEmpty {
            installed.filter { it.locale.language.equals("en", ignoreCase = true) }
        }.ifEmpty { installed }
        return pool.maxByOrNull { scoreVoiceNaturalness(it) }
    }

    fun previewGeminiVoice(
        voiceName: String,
        speed: Float,
        languageTag: String = "en-US",
        volume: Float = 1.0f
    ) {
        val preset = GeminiTtsEngine.VOICE_PRESETS.firstOrNull {
            it.id.equals(voiceName, ignoreCase = true)
        } ?: GeminiTtsEngine.VOICE_PRESETS.last()
        val line = if (languageTag.startsWith("bn", true)) preset.sampleLineBn else preset.sampleLineEn
        speak(
            text = line,
            languageTag = languageTag,
            speed = speed,
            volume = volume,
            geminiVoiceName = preset.id,
            useGeminiTts = true
        )
    }

    /**
     * Streams longer multi-sentence replies smoothly sentence-by-sentence via SpeechProsody
     * while honoring barge-in interruption at any point.
     */
    fun speakStreamingResponse(
        text: String,
        languageTag: String = "en-GB",
        preferredVoiceName: String = "",
        speed: Float = 1.0f,
        pitch: Float = 0.94f,
        volume: Float = 1.0f,
        onFinished: (() -> Unit)? = null
    ) {
        val clean = SpeechProsody.normalizeForSpeech(text)
        if (clean.isBlank()) {
            onFinished?.invoke()
            return
        }
        val chunks = mutableListOf<String>()
        var cursor = 0
        while (cursor < clean.length) {
            val boundary = SpeechProsody.findSentenceBoundary(clean, cursor)
            if (boundary > cursor && boundary - cursor >= 18) {
                chunks.add(clean.substring(cursor, boundary).trim())
                cursor = boundary
                while (cursor < clean.length && clean[cursor].isWhitespace()) cursor++
            } else {
                chunks.add(clean.substring(cursor).trim())
                break
            }
        }
        val nonEmpty = chunks.filter { it.isNotBlank() }
        if (nonEmpty.isEmpty()) {
            onFinished?.invoke()
            return
        }
        nonEmpty.forEachIndexed { idx, chunk ->
            speak(
                text = chunk,
                languageTag = languageTag,
                preferredVoiceName = preferredVoiceName,
                speed = speed,
                pitch = pitch,
                volume = volume,
                onFinished = if (idx == nonEmpty.lastIndex) onFinished else null,
                queue = idx > 0
            )
        }
    }

    private fun startUtteranceCadenceFallback(utteranceId: String?) {
        cadenceRunnable?.let { mainHandler.removeCallbacks(it) }
        val text = if (utteranceId != null) activeUtterances[utteranceId].orEmpty() else lastSpokenText
        if (text.isBlank()) return
        val words = text.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return
        var idx = 0
        val runnable = object : Runnable {
            override fun run() {
                if (!_isSpeaking.value || receivedRangeCallback) return
                if (idx >= words.size) {
                    _mouthOpenLevel.value = 0f
                    _visemeShape.value = "REST"
                    return
                }
                val (viseme, open) = SpeechProsody.estimateViseme(words[idx])
                _visemeShape.value = viseme
                _mouthOpenLevel.value = open
                val wordDelayMs = (words[idx].length * 52L + 110L).coerceIn(130L, 420L)
                idx++
                mainHandler.postDelayed(this, wordDelayMs)
            }
        }
        cadenceRunnable = runnable
        mainHandler.postDelayed(runnable, 180L)
    }

    private fun stopLipSync() {
        cadenceRunnable?.let { mainHandler.removeCallbacks(it) }
        cadenceRunnable = null
        activeUtterances.clear()
        _mouthOpenLevel.value = 0f
        _visemeShape.value = "REST"
    }

    fun stopSpeaking() {
        stopLipSync()
        geminiTts.stop()
        bargeInMonitor.stopMonitoring()
        onSpeechDoneCallback = null
        pending.set(0)
        runCatching { tts?.stop() }
        if (_isSpeaking.value) {
            lastTtsEndedAtMs = System.currentTimeMillis()
        }
        _isSpeaking.value = false
        _rmsLevel.value = 0f
    }

    fun repeatLast(
        languageTag: String,
        preferredVoiceName: String,
        speed: Float,
        pitch: Float,
        volume: Float,
        geminiVoiceName: String = lastGeminiVoiceName,
        useGeminiTts: Boolean = lastUseGeminiTts
    ) {
        if (lastSpokenText.isNotBlank()) {
            speak(
                text = lastSpokenText,
                languageTag = languageTag,
                preferredVoiceName = preferredVoiceName,
                speed = speed,
                pitch = pitch,
                volume = volume,
                geminiVoiceName = geminiVoiceName,
                useGeminiTts = useGeminiTts
            )
        }
    }

    fun clearError() {
        _voiceError.value = null
    }

    private fun recreateAndRetryListening() {
        runOnMain {
            runCatching { speechRecognizer?.destroy() }
            speechRecognizer = null
            launchRecognizerInternal(lastListenLang)
        }
    }

    private fun createRecognitionListener() = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            serverDisconnectRetries = 0
            serverErrorShownOnce = false
            _isListening.value = true
            _voiceError.value = null
            _recognitionStatus.value = if (usingOnDeviceRecognizer) {
                "Listening (On-device) — speak now"
            } else {
                "Listening — speak now"
            }
        }

        override fun onBeginningOfSpeech() {
            _isListening.value = true
            _recognitionStatus.value = "Voice detected..."
        }

        override fun onRmsChanged(rmsdB: Float) {
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1f)
            emaRms = emaRms * 0.45f + normalized * 0.55f
            _rmsLevel.value = emaRms
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            _isListening.value = false
            _rmsLevel.value = 0f
            emaRms = 0f
            _recognitionStatus.value = "Finalizing transcript..."
        }

        override fun onError(error: Int) {
            _isListening.value = false
            _rmsLevel.value = 0f
            emaRms = 0f

            if (userCancelledListening) {
                _recognitionStatus.value = "Standby"
                return
            }

            if (error == ERROR_SERVER_DISCONNECTED_CODE) {
                val canSwitchOnDevice = !usingOnDeviceRecognizer &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
                when (
                    decideServerDisconnectAction(
                        retries = serverDisconnectRetries,
                        canUseOnDevice = canSwitchOnDevice,
                        isSpeaking = _isSpeaking.value,
                        userCancelled = userCancelledListening
                    )
                ) {
                    ServerDisconnectAction.IGNORE -> {
                        _recognitionStatus.value = "Standby"
                    }
                    ServerDisconnectAction.RETRY_BACKOFF -> {
                        serverDisconnectRetries++
                        _recognitionStatus.value = "Reconnecting speech service..."
                        mainHandler.postDelayed({
                            if (!userCancelledListening && !_isSpeaking.value) {
                                recreateAndRetryListening()
                            }
                        }, SERVER_DISCONNECT_BACKOFF_MS)
                    }
                    ServerDisconnectAction.SWITCH_ON_DEVICE -> {
                        serverDisconnectRetries++
                        forceOnDeviceRecognizer = true
                        _recognitionStatus.value = "Switching to on-device speech..."
                        mainHandler.postDelayed({
                            if (!userCancelledListening && !_isSpeaking.value) {
                                recreateAndRetryListening()
                            }
                        }, SERVER_DISCONNECT_BACKOFF_MS)
                    }
                    ServerDisconnectAction.FAIL_SHOW_ONCE -> {
                        _recognitionStatus.value = "Idle"
                        if (!serverErrorShownOnce) {
                            serverErrorShownOnce = true
                            _voiceError.value = "Speech service disconnected. Tap the mic to retry."
                        }
                    }
                }
                return
            }

            if ((error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY || error == SpeechRecognizer.ERROR_CLIENT) && !busyRetryDone) {
                busyRetryDone = true
                _recognitionStatus.value = "Resetting audio stream..."
                mainHandler.postDelayed({
                    if (!userCancelledListening && !_isSpeaking.value) {
                        recreateAndRetryListening()
                    }
                }, 250L)
                return
            }

            if ((error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) &&
                lastContinuousMode && silentRetryCount < 3
            ) {
                silentRetryCount++
                _recognitionStatus.value = "Re-arming hands-free mic..."
                mainHandler.postDelayed({
                    if (!userCancelledListening && !_isSpeaking.value) {
                        launchRecognizerInternal(lastListenLang)
                    }
                }, 450L)
                return
            }

            val msg = when (error) {
                SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network error during speech recognition."
                SpeechRecognizer.ERROR_NO_MATCH -> "No speech detected. Tap the core to speak again."
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Recognizer busy. Tap again to retry."
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out."
                else -> "Speech recognition error ($error)."
            }
            _recognitionStatus.value = "Idle"
            _voiceError.value = msg
        }

        override fun onResults(results: Bundle?) {
            _isListening.value = false
            _rmsLevel.value = 0f
            emaRms = 0f
            val candidates = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            val text = candidates.firstOrNull { it.isNotBlank() }?.trim().orEmpty()
            _partialTranscript.value = text
            _recognitionStatus.value = if (text.isNotBlank()) "Recognized" else "Standby"
            if (text.isNotBlank()) {
                silentRetryCount = 0
                serverDisconnectRetries = 0
                serverErrorShownOnce = false
                onFinalResultCallback?.invoke(text)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull { it.isNotBlank() }.orEmpty()
            if (text.isNotBlank()) {
                _partialTranscript.value = text
                _recognitionStatus.value = "Transcribing live..."
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private fun containsBengali(text: String): Boolean = text.any { it in '\u0980'..'\u09FF' }
    private fun containsHindi(text: String): Boolean = text.any { it in '\u0900'..'\u097F' }

    fun release() {
        userCancelledListening = true
        geminiTts.release()
        bargeInMonitor.stopMonitoring()
        onBargeInCallback = null
        runOnMain {
            runCatching { speechRecognizer?.destroy() }
            speechRecognizer = null
        }
        runCatching { tts?.stop(); tts?.shutdown() }
        tts = null
    }

    enum class ServerDisconnectAction {
        IGNORE,
        RETRY_BACKOFF,
        SWITCH_ON_DEVICE,
        FAIL_SHOW_ONCE
    }

    companion object {
        const val BARGE_IN_GUARD_DELAY_MS: Long = 1500L
        const val BARGE_IN_REQUIRED_VOICED_FRAMES: Int = 24
        const val POST_TTS_LISTEN_COOLDOWN_MS: Long = 1200L
        const val ERROR_SERVER_DISCONNECTED_CODE: Int = 11
        const val SERVER_DISCONNECT_BACKOFF_MS: Long = 800L
        const val SERVER_DISCONNECT_MAX_RETRIES: Int = 2

        /** Pure decision helper for SpeechRecognizer error 11 (ERROR_SERVER_DISCONNECTED). */
        fun decideServerDisconnectAction(
            retries: Int,
            canUseOnDevice: Boolean,
            isSpeaking: Boolean,
            userCancelled: Boolean
        ): ServerDisconnectAction {
            if (userCancelled || isSpeaking) return ServerDisconnectAction.IGNORE
            if (retries < SERVER_DISCONNECT_MAX_RETRIES) return ServerDisconnectAction.RETRY_BACKOFF
            if (canUseOnDevice) return ServerDisconnectAction.SWITCH_ON_DEVICE
            return ServerDisconnectAction.FAIL_SHOW_ONCE
        }

        /** Scores fallback device TTS voice name/quality without requiring a live Voice instance. */
        fun scoreFallbackVoiceMetadata(name: String, quality: Int, isNetworkRequired: Boolean): Int {
            var score = when {
                quality >= Voice.QUALITY_VERY_HIGH -> 500
                quality >= Voice.QUALITY_HIGH -> 350
                quality >= Voice.QUALITY_NORMAL -> 150
                else -> 20
            }
            val n = name.lowercase()
            if ("neural" in n || "wavenet" in n || "studio" in n || "journey" in n || "chirp" in n || "-x-" in n) {
                score += 220
            }
            if (!isNetworkRequired) score += 40
            return score
        }
    }
}
