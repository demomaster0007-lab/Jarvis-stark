package com.example.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.PlaybackParams
import android.os.Build
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

private const val GEMINI_TTS_TAG = "GeminiTtsEngine"
private const val GEMINI_TTS_SAMPLE_RATE = 24_000
private const val GEMINI_TTS_TIMEOUT_MS = 18_000L

data class GeminiVoicePreset(
    val id: String,
    val displayName: String,
    val styleHint: String,
    val sampleLineEn: String,
    val sampleLineBn: String
)

/**
 * Natural human-like speech synthesis powered by Firebase AI Logic Gemini TTS
 * (no API key required — routed through Firebase App Check).
 *
 * Plays 24 kHz 16-bit mono PCM audio through AudioTrack with real-time RMS
 * amplitude callbacks for the Live Voice arc reactor animation and lip-sync.
 */
class GeminiTtsEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeJob: Job? = null
    @Volatile private var activeTrack: AudioTrack? = null

    fun speakAsync(
        text: String,
        voiceName: String,
        speed: Float,
        volume: Float,
        languageHint: String,
        onStarted: () -> Unit,
        onAmplitude: (Float) -> Unit,
        onFinished: () -> Unit,
        onFallbackRequired: (Throwable?) -> Unit
    ) {
        stop()
        val cleanText = text.trim()
        if (cleanText.isBlank()) {
            onFinished()
            return
        }

        val resolvedVoice = resolveValidVoiceName(voiceName)
        val sentences = splitIntoSentences(cleanText)
        if (sentences.isEmpty()) {
            onFinished()
            return
        }

        val clampedSpeed = speed.coerceIn(0.5f, 2.0f)
        val clampedVolume = volume.coerceIn(0f, 1f)

        activeJob = scope.launch {
            var started = false
            var nextDeferred: Deferred<ByteArray?>? = async {
                withTimeout(GEMINI_TTS_TIMEOUT_MS) {
                    synthesizePcmWithFallbackModels(
                        buildStylePrompt(sentences[0], languageHint),
                        resolvedVoice
                    )
                }
            }
            try {
                for (i in sentences.indices) {
                    if (!isActive) return@launch
                    val currentDeferred = nextDeferred
                    nextDeferred = null

                    val pcmBytes = if (i == 0) {
                        currentDeferred?.await()
                    } else {
                        runCatching { currentDeferred?.await() }
                            .onFailure { t ->
                                if (t is CancellationException) throw t
                                Log.w(GEMINI_TTS_TAG, "Sentence ${i + 1} TTS failed, skipping: ${t.message}")
                            }
                            .getOrNull()
                    }

                    if (!isActive) return@launch

                    // Prefetch the next sentence in parallel while this sentence plays immediately
                    if (i + 1 < sentences.size && isActive) {
                        val nextSentence = sentences[i + 1]
                        nextDeferred = async {
                            runCatching {
                                withTimeout(GEMINI_TTS_TIMEOUT_MS) {
                                    synthesizePcmWithFallbackModels(
                                        buildStylePrompt(nextSentence, languageHint),
                                        resolvedVoice
                                    )
                                }
                            }.onFailure { t ->
                                if (t is CancellationException) throw t
                                Log.w(GEMINI_TTS_TAG, "Prefetch TTS sentence ${i + 2} failed: ${t.message}")
                            }.getOrNull()
                        }
                    }

                    if (pcmBytes == null || pcmBytes.isEmpty()) {
                        if (!started) {
                            nextDeferred?.cancel()
                            nextDeferred = null
                            onFallbackRequired(IllegalStateException("Empty Gemini TTS audio payload"))
                            return@launch
                        }
                        continue
                    }

                    if (!started) {
                        started = true
                        onStarted()
                    }

                    playPcm24kMono(
                        pcmBytes = pcmBytes,
                        speed = clampedSpeed,
                        volume = clampedVolume,
                        onAmplitude = onAmplitude
                    )
                }

                if (isActive) {
                    onAmplitude(0f)
                    onFinished()
                }
            } catch (ce: CancellationException) {
                nextDeferred?.cancel()
                onAmplitude(0f)
                throw ce
            } catch (t: Throwable) {
                nextDeferred?.cancel()
                Log.w(GEMINI_TTS_TAG, "Gemini TTS unavailable, falling back to best system TTS: ${t.message}")
                onAmplitude(0f)
                if (!started) {
                    onFallbackRequired(t)
                } else {
                    onFinished()
                }
            } finally {
                nextDeferred?.cancel()
            }
        }
    }

    @OptIn(PublicPreviewAPI::class)
    private suspend fun synthesizePcmWithFallbackModels(prompt: String, voiceName: String): ByteArray? {
        var lastError: Throwable? = null
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.AUDIO)
            speechConfig = SpeechConfig(voice = Voice(voiceName))
        }
        for (modelId in MODEL_FALLBACK_ORDER) {
            try {
                val model = Firebase.ai.generativeModel(
                    modelName = modelId,
                    generationConfig = config
                )
                val response = model.generateContent(prompt)
                val audio = extractAudioBytes(response.candidates.firstOrNull()?.content?.parts.orEmpty())
                if (audio != null && audio.isNotEmpty()) {
                    return audio
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                lastError = t
                Log.w(GEMINI_TTS_TAG, "TTS model $modelId failed: ${t.message}")
            }
        }
        if (lastError != null) throw lastError
        return null
    }

    private fun extractAudioBytes(parts: List<com.google.firebase.ai.type.Part>): ByteArray? {
        for (part in parts) {
            if (part is InlineDataPart) {
                val mime = part.mimeType.lowercase()
                if (mime.startsWith("audio/") || mime.contains("pcm") || mime.contains("wav")) {
                    val raw = part.inlineData
                    return stripWavHeaderIfPresent(raw)
                }
            }
        }
        return null
    }

    private suspend fun playPcm24kMono(
        pcmBytes: ByteArray,
        speed: Float,
        volume: Float,
        onAmplitude: (Float) -> Unit
    ) = withContext(Dispatchers.IO) {
        val minBuf = AudioTrack.getMinBufferSize(
            GEMINI_TTS_SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4800)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(GEMINI_TTS_SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        activeTrack = track
        try {
            track.setVolume(volume)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && kotlin.math.abs(speed - 1.0f) > 0.02f) {
                runCatching {
                    track.playbackParams = PlaybackParams().setSpeed(speed.coerceIn(0.5f, 2.0f))
                }
            }
            track.play()

            // Write in ~40ms chunks (1920 bytes = 960 16-bit samples at 24kHz) to publish live RMS amplitude
            val chunkSize = 1920
            var offset = 0
            while (offset < pcmBytes.size && isActive) {
                val len = minOf(chunkSize, pcmBytes.size - offset)
                val level = computePcmRmsLevel(pcmBytes, offset, len)
                onAmplitude(level)
                val written = track.write(pcmBytes, offset, len, AudioTrack.WRITE_BLOCKING)
                if (written <= 0) break
                offset += written
            }
            // Wait briefly for tail audio in hardware buffer to finish cleanly
            runCatching { track.stop() }
        } finally {
            runCatching { track.flush() }
            runCatching { track.release() }
            if (activeTrack === track) activeTrack = null
        }
    }

    fun stop() {
        activeJob?.cancel()
        activeJob = null
        activeTrack?.let { tr ->
            runCatching {
                if (tr.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    tr.pause()
                    tr.flush()
                }
                tr.stop()
            }
            runCatching { tr.release() }
        }
        activeTrack = null
    }

    fun release() {
        stop()
    }

    companion object {
        const val STYLE_PROMPT_PREFIX =
            "Say this in a calm, warm, professional human assistant voice, natural and clear, not robotic:"

        // Latest supported Gemini TTS model first (per Firebase AI Logic guidelines), with 2.5 preview fallback
        val MODEL_FALLBACK_ORDER = listOf(
            "gemini-3.1-flash-tts-preview",
            "gemini-2.5-flash-preview-tts"
        )

        val VOICE_PRESETS: List<GeminiVoicePreset> = listOf(
            GeminiVoicePreset("Flare", "Flare", "Warm & radiant", "Hey, I'm Flare. Ready whenever you are.", "হাই, আমি ফ্লেয়ার। বলুন, আজ কীভাবে সাহায্য করব?"),
            GeminiVoicePreset("Puck", "Puck", "Upbeat & friendly", "Hi there, I'm Puck. Let's get things done.", "হ্যালো, আমি পাক। চলুন আজকের কাজ শুরু করি।"),
            GeminiVoicePreset("Charon", "Charon", "Calm & grounded", "Hello, I'm Charon. Speak freely whenever you're ready.", "নমস্কার, আমি ক্যারন। শান্তভাবে বলুন, আমি শুনছি।"),
            GeminiVoicePreset("Kore", "Kore", "Clear & expressive", "Hi, I'm Kore. Ask me anything you'd like.", "হাই, আমি কোরে। আপনার যা প্রশ্ন আছে, বলুন।"),
            GeminiVoicePreset("Fenrir", "Fenrir", "Deep & steady", "Greetings, I'm Fenrir. Standing by for your command.", "হ্যালো, আমি ফেনরির। আপনার নির্দেশের জন্য প্রস্তুত।"),
            GeminiVoicePreset("Aoede", "Aoede", "Soft & lyrical", "Hey, I'm Aoede. I'm here to help you smoothly.", "হাই, আমি অয়েদি। আমি আপনার পাশে আছি।"),
            GeminiVoicePreset("Leda", "Leda", "Bright & crisp", "Hello, I'm Leda. What are we working on today?", "হ্যালো, আমি লেডা। আজ কী নিয়ে কাজ করব?"),
            GeminiVoicePreset("Orus", "Orus", "Focused & composed", "Hi, I'm Orus. Let's keep everything sharp and clear.", "নমস্কার, আমি ওরাস। বলুন, কী করতে হবে।"),
            GeminiVoicePreset("Zephyr", "Zephyr", "Airy & natural", "Hey, I'm Zephyr. Ready to talk hands-free.", "হাই, আমি জেফার। চলুন সহজে কথা বলি।")
        )

        val VOICE_NAMES: List<String> = VOICE_PRESETS.map { it.id }

        fun resolveValidVoiceName(requested: String): String {
            return VOICE_PRESETS.firstOrNull { it.id.equals(requested.trim(), ignoreCase = true) }?.id
                ?: "Zephyr"
        }

        fun splitIntoSentences(text: String): List<String> {
            val normalized = text.replace("\r\n", "\n").trim()
            if (normalized.isBlank()) return emptyList()

            val sentenceSplitRegex = Regex("(?<=[.!?।])\\s+(?=\\S)")
            val rawParts = mutableListOf<String>()
            for (line in normalized.split(Regex("\\n+"))) {
                val trimmed = line.trim()
                if (trimmed.isEmpty()) continue
                rawParts.addAll(
                    trimmed.split(sentenceSplitRegex)
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                )
            }
            if (rawParts.isEmpty()) return emptyList()

            val abbreviations = setOf("mr.", "mrs.", "ms.", "dr.", "prof.", "st.", "vs.", "e.g.", "i.e.", "etc.")
            val merged = mutableListOf<String>()
            for (part in rawParts) {
                val prev = merged.lastOrNull()
                val prevLastWord = prev?.substringAfterLast(' ')?.lowercase()
                if (prev != null && prevLastWord in abbreviations) {
                    merged[merged.lastIndex] = "$prev $part"
                } else {
                    merged.add(part)
                }
            }
            return merged
        }

        fun buildStylePrompt(text: String, languageHint: String = "auto"): String {
            val langNote = when {
                text.any { it in '\u0980'..'\u09FF' } || languageHint.startsWith("bn", true) -> " (Speak naturally in Bengali.)"
                text.any { it in '\u0900'..'\u097F' } || languageHint.startsWith("hi", true) -> " (Speak naturally in Hindi.)"
                else -> ""
            }
            return "$STYLE_PROMPT_PREFIX$langNote $text".trim()
        }

        fun formatSpeedLabel(speed: Float): String {
            val rounded = ((speed.coerceIn(0.5f, 2.0f) * 20f).toInt()) / 20f
            return when {
                kotlin.math.abs(rounded - rounded.toInt()) < 0.001f -> "${rounded.toInt()}x"
                kotlin.math.abs(rounded * 10f - (rounded * 10f).toInt()) < 0.001f -> "${"%.1f".format(rounded)}x"
                else -> "${"%.2f".format(rounded)}x"
            }
        }

        fun stripWavHeaderIfPresent(bytes: ByteArray): ByteArray {
            if (bytes.size > 44 &&
                bytes[0] == 'R'.code.toByte() &&
                bytes[1] == 'I'.code.toByte() &&
                bytes[2] == 'F'.code.toByte() &&
                bytes[3] == 'F'.code.toByte()
            ) {
                return bytes.copyOfRange(44, bytes.size)
            }
            return bytes
        }

        /** Computes normalized [0f..1f] amplitude level from 16-bit little-endian mono PCM. */
        fun computePcmRmsLevel(pcmBytes: ByteArray, offset: Int = 0, length: Int = pcmBytes.size - offset): Float {
            val safeLen = minOf(length, pcmBytes.size - offset)
            val sampleCount = safeLen / 2
            if (sampleCount <= 0) return 0f
            val buf = ByteBuffer.wrap(pcmBytes, offset, sampleCount * 2).order(ByteOrder.LITTLE_ENDIAN)
            var sumSq = 0.0
            for (i in 0 until sampleCount) {
                val sample = buf.short.toDouble()
                sumSq += sample * sample
            }
            val rms = sqrt(sumSq / sampleCount)
            return ((rms - 120.0) / 7200.0).toFloat().coerceIn(0f, 1f)
        }
    }
}
