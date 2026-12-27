package com.example.engine

import android.content.Context
import android.content.Intent
import android.os.Bundle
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
    val isMaleHint: Boolean
)

class JarvisVoiceEngine(private val context: Context) {
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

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

    private val _rmsLevel = MutableStateFlow(0f)
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<VoiceUiOption>>(emptyList())
    val availableVoices: StateFlow<List<VoiceUiOption>> = _availableVoices.asStateFlow()

    private val pending = java.util.concurrent.atomic.AtomicInteger(0)
    var lastSpokenText: String = ""
    private var onFinalResultCallback: ((String) -> Unit)? = null
    private var onSpeechDoneCallback: (() -> Unit)? = null

    init {
        initTts()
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
                        }

                        override fun onDone(utteranceId: String?) {
                            if (pending.decrementAndGet() <= 0) {
                                _isSpeaking.value = false
                                _rmsLevel.value = 0f
                                onSpeechDoneCallback?.invoke()
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            pending.decrementAndGet()
                            _isSpeaking.value = false
                            _rmsLevel.value = 0f
                        }
                    })
                }
            }
        }.onFailure { Log.e(TAG, "TTS init failed", it) }
    }

    private fun loadVoices() {
        val engine = tts ?: return
        val voices = runCatching { engine.voices?.toList().orEmpty() }.getOrDefault(emptyList())
        val supported = voices.filter { v ->
            val lang = v.locale.language.lowercase()
            lang == "en" || lang == "bn" || lang == "hi"
        }.sortedWith(
            compareByDescending<Voice> { isMaleVoiceHint(it) }
                .thenBy { it.locale.toLanguageTag() }
                .thenBy { it.name }
        )

        _availableVoices.value = supported.take(40).map { v ->
            val male = isMaleVoiceHint(v)
            val region = v.locale.displayCountry.ifBlank { v.locale.displayLanguage }
            val tag = if (male) "Male • " else ""
            VoiceUiOption(
                name = v.name,
                label = "$tag${v.locale.displayLanguage} ($region) - ${v.name.substringAfterLast('-')}",
                localeTag = v.locale.toLanguageTag(),
                isMaleHint = male
            )
        }
    }

    private fun isMaleVoiceHint(voice: Voice): Boolean {
        val n = voice.name.lowercase()
        val f = voice.features?.joinToString(" ")?.lowercase().orEmpty()
        return "male" in n || "iom" in n || "rjs" in n || "gbd" in n || "sfb" in n || "male" in f ||
            ("female" !in n && ("enet" in n || "tpd" in n || "iol" in n))
    }

    fun startListening(
        languageTag: String,
        onResult: (String) -> Unit
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _voiceError.value = "Speech recognition service is unavailable on this device."
            _recognitionAvailable.value = false
            return
        }
        stopSpeaking()
        _voiceError.value = null
        _partialTranscript.value = ""
        onFinalResultCallback = onResult

        runCatching {
            if (speechRecognizer == null) {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                    setRecognitionListener(createRecognitionListener())
                }
            }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                if (languageTag != "auto" && languageTag.isNotBlank()) {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
                } else {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
                }
            }
            _isListening.value = true
            speechRecognizer?.startListening(intent)
        }.onFailure { e ->
            _isListening.value = false
            _voiceError.value = e.localizedMessage ?: "Failed to start microphone."
            Log.e(TAG, "SpeechRecognizer start error", e)
        }
    }

    fun stopListening() {
        runCatching { speechRecognizer?.stopListening() }
        _isListening.value = false
        _rmsLevel.value = 0f
    }

    fun cancelListening() {
        runCatching { speechRecognizer?.cancel() }
        _isListening.value = false
        _rmsLevel.value = 0f
    }

    fun speak(
        text: String,
        languageTag: String = "en-GB",
        preferredVoiceName: String = "",
        speed: Float = 0.98f,
        pitch: Float = 0.88f,
        volume: Float = 1.0f,
        onFinished: (() -> Unit)? = null,
        queue: Boolean = false
    ) {
        val cleanText = stripMarkupForSpeech(text)
        if (cleanText.isBlank()) return
        lastSpokenText = cleanText
        onSpeechDoneCallback = onFinished

        val engine = tts ?: return
        if (!ttsReady) return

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

            // Select preferred or best mature male voice for target locale
            val voices = engine.voices?.toList().orEmpty()
            val chosenVoice = voices.firstOrNull { it.name == preferredVoiceName && preferredVoiceName.isNotBlank() }
                ?: voices
                    .filter { it.locale.language == targetLocale.language && it.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) != true }
                    .maxWithOrNull(compareBy<Voice>({ it.quality }, { isMaleVoiceHint(it) && !it.name.contains("female", true) }, { it.isNetworkConnectionRequired }))
            chosenVoice?.let { engine.voice = it }

            engine.setSpeechRate(speed.coerceIn(0.6f, 1.8f))
            engine.setPitch(1.0f)

            val params = Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0f, 1f))
            }
            _isSpeaking.value = true
            if (!queue) pending.set(0)
            pending.incrementAndGet()
            engine.speak(cleanText, if (queue) TextToSpeech.QUEUE_ADD else TextToSpeech.QUEUE_FLUSH, params, UUID.randomUUID().toString())
        }.onFailure {
            _isSpeaking.value = false
            Log.e(TAG, "TTS speak failed", it)
        }
    }

    fun stopSpeaking() {
        runCatching { tts?.stop() }
        _isSpeaking.value = false
        _rmsLevel.value = 0f
    }

    fun repeatLast(
        languageTag: String,
        preferredVoiceName: String,
        speed: Float,
        pitch: Float,
        volume: Float
    ) {
        if (lastSpokenText.isNotBlank()) {
            speak(lastSpokenText, languageTag, preferredVoiceName, speed, pitch, volume)
        }
    }

    fun clearError() {
        _voiceError.value = null
    }

    private fun createRecognitionListener() = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            _isListening.value = true
            _voiceError.value = null
        }

        override fun onBeginningOfSpeech() {
            _isListening.value = true
        }

        override fun onRmsChanged(rmsdB: Float) {
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1f)
            _rmsLevel.value = normalized
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            _isListening.value = false
            _rmsLevel.value = 0f
        }

        override fun onError(error: Int) {
            _isListening.value = false
            _rmsLevel.value = 0f
            val msg = when (error) {
                SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network error during speech recognition."
                SpeechRecognizer.ERROR_NO_MATCH -> "No speech detected. Please speak again."
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Recognizer busy. Try again in a moment."
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out."
                else -> "Speech recognition error ($error)."
            }
            _voiceError.value = msg
        }

        override fun onResults(results: Bundle?) {
            _isListening.value = false
            _rmsLevel.value = 0f
            val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty().trim()
            _partialTranscript.value = text
            if (text.isNotBlank()) {
                onFinalResultCallback?.invoke(text)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            _partialTranscript.value = text
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private fun stripMarkupForSpeech(input: String): String {
        return input
            .replace(Regex("\\[\\[ACTION:[^]]+]]"), "")
            .replace(Regex("[*_`#]+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun containsBengali(text: String): Boolean = text.any { it in '\u0980'..'\u09FF' }
    private fun containsHindi(text: String): Boolean = text.any { it in '\u0900'..'\u097F' }

    fun release() {
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
        runCatching { tts?.stop(); tts?.shutdown() }
        tts = null
    }
}
