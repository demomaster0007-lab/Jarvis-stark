package com.example.engine

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.sqrt

private const val WAKE_TAG = "WakeWordEngine"

data class WakeMatchResult(
    val matched: Boolean,
    val matchedAlias: String = "",
    val trailingCommand: String = ""
)

/**
 * Multilingual, fuzzy-phonetic wake phrase matcher tuned to accept natural pronunciations
 * ("Hey ULTRON", "Hello ULTRON", "ULTRON", Hindi/Bengali transliterations) while rejecting
 * casual mid-sentence TV/conversation occurrences.
 */
object WakeWordMatcher {

    private val GREETING_PREFIXES = listOf(
        "hey", "hello", "hi", "ok", "okay", "yo", "ei", "oi",
        "हे", "हेलो", "हाय", "হেই", "হে", "হ্যালো"
    )

    private val ULTRON_ALIASES = listOf(
        "ultron", "altron", "oltron", "eltron", "ultran", "ultram",
        "electron", "ultra", "altorn",
        "अल्ट्रॉन", "अल्ट्रोन", "अल्ट्रा",
        "আল্ট্রন", "উল্ট্রন", "আল্ট্রা"
    )

    fun match(transcript: String, configuredPhrase: String = "Hey Ultron"): WakeMatchResult {
        val raw = transcript.trim()
        if (raw.isBlank()) return WakeMatchResult(matched = false)

        val cleanedNormalized = raw
            .replace(Regex("[,.:;!?।]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        val lower = cleanedNormalized.lowercase()
        val customLower = configuredPhrase.trim()
            .replace(Regex("[,.:;!?।]+"), " ")
            .replace(Regex("\\s+"), " ")
            .lowercase()

        // 1. Direct custom wake phrase at start (e.g., "Hey Ultron open YouTube")
        if (customLower.isNotBlank()) {
            if (lower == customLower) {
                return WakeMatchResult(matched = true, matchedAlias = configuredPhrase, trailingCommand = "")
            }
            if (lower.startsWith("$customLower ")) {
                val tail = extractTrailingCommand(raw, customLower)
                return WakeMatchResult(matched = true, matchedAlias = configuredPhrase, trailingCommand = tail)
            }
        }

        val words = lower.split(" ").filter { it.isNotBlank() }
        if (words.isEmpty()) return WakeMatchResult(matched = false)

        // 2. Greeting + Ultron alias at index 0..1 (e.g., "Hey altron ...", "Hello electron ...")
        if (words.size >= 2 && words[0] in GREETING_PREFIXES && isUltronToken(words[1])) {
            val matchedAlias = "${words[0]} ${words[1]}"
            val tail = dropLeadingWords(raw, 2)
            return WakeMatchResult(matched = true, matchedAlias = matchedAlias, trailingCommand = tail)
        }

        // 3. Direct "ULTRON ..." at index 0 (e.g., "Ultron Facebook kholo" or standalone "Ultron")
        if (isUltronToken(words[0])) {
            val tail = dropLeadingWords(raw, 1)
            return WakeMatchResult(matched = true, matchedAlias = words[0], trailingCommand = tail)
        }

        // 4. Short background greeting utterance like "computer hey ultron" (<= 4 words total)
        if (words.size <= 4) {
            for (i in 0 until words.size - 1) {
                if (words[i] in GREETING_PREFIXES && isUltronToken(words[i + 1])) {
                    val tail = dropLeadingWords(raw, i + 2)
                    return WakeMatchResult(
                        matched = true,
                        matchedAlias = "${words[i]} ${words[i + 1]}",
                        trailingCommand = tail
                    )
                }
            }
        }

        return WakeMatchResult(matched = false)
    }

    private fun isUltronToken(token: String): Boolean {
        val t = token.lowercase().trim(',', '.', '!', '?', '।')
        if (t in ULTRON_ALIASES) return true
        // Allow small edit distance (<=1) to "ultron" for accents & ASR variations, except short noise words
        if (t.length in 5..8 && levenshtein(t, "ultron") <= 2) return true
        return false
    }

    private fun extractTrailingCommand(originalRaw: String, lowerMatchedPhrase: String): String {
        val tokenCount = lowerMatchedPhrase.split(" ").count { it.isNotBlank() }
        return dropLeadingWords(originalRaw, tokenCount)
    }

    private fun dropLeadingWords(originalRaw: String, countToDrop: Int): String {
        val rawTokens = originalRaw.trim().split(Regex("\\s+"))
        if (rawTokens.size <= countToDrop) return ""
        return rawTokens.drop(countToDrop)
            .joinToString(" ")
            .trimStart(',', '.', ':', '-', ' ')
            .trim()
    }

    private fun levenshtein(a: String, b: String): Int {
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = i - 1
            dp[0] = i
            for (j in 1..b.length) {
                val cur = dp[j]
                dp[j] = if (a[i - 1] == b[j - 1]) {
                    prev
                } else {
                    1 + minOf(prev, dp[j], dp[j - 1])
                }
                prev = cur
            }
        }
        return dp[b.length]
    }
}

/**
 * Stateful, battery-light local Voice Activity Detector with adaptive ambient noise tracking
 * and Zero-Crossing-Rate filtering to ignore steady background noise or sharp knocks.
 */
class VoiceActivityDetector(
    private val sensitivity: Float = 0.7f,
    private val requiredVoicedFrames: Int = 6,
    private val cooldownFrames: Int = 18
) {
    private var noiseFloorRms = 140.0
    private var voicedStreak = 0
    private var cooldownRemaining = 0

    fun currentNoiseFloor(): Double = noiseFloorRms

    fun reset() {
        voicedStreak = 0
        cooldownRemaining = 0
    }

    /**
     * Evaluates one PCM 16-bit audio frame and returns true once sustained human voice onset is detected.
     */
    fun processFrame(samples: ShortArray, count: Int = samples.size): Boolean {
        if (count <= 1) return false

        var sumSq = 0.0
        var zeroCrossings = 0
        var prev = samples[0].toInt()
        for (i in 0 until count) {
            val s = samples[i].toInt()
            sumSq += s.toDouble() * s.toDouble()
            if (i > 0 && ((s >= 0 && prev < 0) || (s < 0 && prev >= 0))) {
                zeroCrossings++
            }
            prev = s
        }
        val rms = sqrt(sumSq / count)
        val zcr = zeroCrossings.toDouble() / count

        // Sensitivity 0.3 (strict/noisy env) .. 1.0 (sensitive)
        val clampedSens = sensitivity.coerceIn(0.3f, 1.0f)
        val snrMultiplier = 4.2 - (clampedSens * 2.1) // 3.57x down to 2.1x ambient noise
        val minAbsoluteRms = 420.0 - (clampedSens * 210.0) // 357 down to 210
        val triggerThreshold = maxOf(minAbsoluteRms, noiseFloorRms * snrMultiplier)
        val speechLikeZcr = zcr in 0.015..0.46

        if (cooldownRemaining > 0) {
            cooldownRemaining--
            noiseFloorRms = noiseFloorRms * 0.96 + rms * 0.04
            return false
        }

        if (rms >= triggerThreshold && speechLikeZcr) {
            voicedStreak++
            if (voicedStreak >= requiredVoicedFrames) {
                voicedStreak = 0
                cooldownRemaining = cooldownFrames
                return true
            }
        } else {
            voicedStreak = (voicedStreak - 1).coerceAtLeast(0)
            // Adapt noise floor smoothly upward on steady TV/fan noise, faster downward on quiet
            val alpha = if (rms < noiseFloorRms) 0.08 else 0.02
            noiseFloorRms = (noiseFloorRms * (1.0 - alpha) + rms * alpha).coerceIn(60.0, 2600.0)
        }
        return false
    }

    companion object {
        fun computeNormalizedLevel(samples: ShortArray, count: Int): Float {
            if (count <= 0) return 0f
            var sumSq = 0.0
            for (i in 0 until count) {
                val s = samples[i].toDouble()
                sumSq += s * s
            }
            val rms = sqrt(sumSq / count)
            return ((rms - 80.0) / 3600.0).toFloat().coerceIn(0f, 1f)
        }
    }
}

/**
 * Low-power local AudioRecord monitor used for Stage-1 wake-word voice onset detection
 * and optional user voice barge-in interruption while ULTRON is speaking.
 */
class AcousticWakeMonitor(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitorJob: Job? = null
    private var audioRecord: AudioRecord? = null

    private val _isMonitoring = MutableStateFlow(false)
    val isMonitoring: StateFlow<Boolean> = _isMonitoring.asStateFlow()

    private val _liveLevel = MutableStateFlow(0f)
    val liveLevel: StateFlow<Float> = _liveLevel.asStateFlow()

    private val _statusMessage = MutableStateFlow("Idle")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    @SuppressLint("MissingPermission")
    fun startMonitoring(
        sensitivity: Float = 0.7f,
        requiredVoicedFrames: Int = 6,
        initialGuardDelayMs: Long = 0L,
        onVoiceDetected: () -> Unit
    ) {
        if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            _statusMessage.value = "Mic permission required"
            _isMonitoring.value = false
            return
        }
        stopMonitoring()

        monitorJob = scope.launch {
            if (initialGuardDelayMs > 0L) {
                delay(initialGuardDelayMs)
            }
            if (!isActive) return@launch

            val sampleRate = 16000
            val frameSamples = 320 // 20 ms at 16kHz
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(frameSamples * 4)

            val recorder = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf
                )
            }.getOrNull()

            if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                runCatching { recorder?.release() }
                _isMonitoring.value = false
                _statusMessage.value = "Audio input busy or unavailable"
                return@launch
            }

            audioRecord = recorder
            val vad = VoiceActivityDetector(
                sensitivity = sensitivity,
                requiredVoicedFrames = requiredVoicedFrames
            )
            val buffer = ShortArray(frameSamples)

            try {
                recorder.startRecording()
                if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                    _isMonitoring.value = false
                    _statusMessage.value = "Microphone busy on system"
                    return@launch
                }
                _isMonitoring.value = true
                _statusMessage.value = "Listening locally for wake phrase"

                while (isActive && recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    val read = recorder.read(buffer, 0, frameSamples)
                    if (read > 0) {
                        _liveLevel.value = VoiceActivityDetector.computeNormalizedLevel(buffer, read)
                        if (vad.processFrame(buffer, read)) {
                            _statusMessage.value = "Voice onset detected"
                            onVoiceDetected()
                            break
                        }
                    } else if (read < 0) {
                        _statusMessage.value = "Audio stream interrupted"
                        break
                    }
                }
            } catch (e: SecurityException) {
                Log.w(WAKE_TAG, "Mic permission revoked during monitor", e)
                _statusMessage.value = "Mic permission revoked"
            } catch (e: Exception) {
                Log.w(WAKE_TAG, "Acoustic monitor stopped: ${e.message}")
                _statusMessage.value = "Monitor paused"
            } finally {
                _isMonitoring.value = false
                _liveLevel.value = 0f
                runCatching {
                    if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                        recorder.stop()
                    }
                }
                runCatching { recorder.release() }
                if (audioRecord === recorder) audioRecord = null
            }
        }
    }

    fun stopMonitoring() {
        monitorJob?.cancel()
        monitorJob = null
        _isMonitoring.value = false
        _liveLevel.value = 0f
        audioRecord?.let { rec ->
            runCatching {
                if (rec.recordingState == AudioRecord.RECORDSTATE_RECORDING) rec.stop()
            }
            runCatching { rec.release() }
        }
        audioRecord = null
    }
}
