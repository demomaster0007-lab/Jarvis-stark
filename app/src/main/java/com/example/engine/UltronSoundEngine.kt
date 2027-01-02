package com.example.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class UltronUiSound {
    TAP,
    CONFIRM,
    WAKE,
    MODE_SWITCH,
    ERROR,
    STARTUP,
    SHUTDOWN
}

/**
 * Lightweight pure-Kotlin synthesized UI cue engine using AudioTrack (zero external assets/libraries).
 * Respects enabled toggle, mute switch, master volume, sound profile (CALM / TACTICAL),
 * and strictly skips playback whenever the assistant is currently speaking.
 */
object UltronSoundEngine {
    private const val SAMPLE_RATE = 22_050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun play(
        cue: UltronUiSound,
        enabled: Boolean,
        muted: Boolean,
        volume: Float,
        profile: String = "CALM",
        isSpeaking: Boolean = false
    ) {
        if (!enabled || muted || isSpeaking || volume <= 0.01f) return
        val safeVol = volume.coerceIn(0f, 1f)
        val tactical = profile.equals("TACTICAL", ignoreCase = true)

        scope.launch {
            runCatching {
                val pcm = synthesizeCue(cue, safeVol, tactical)
                if (pcm.isEmpty()) return@runCatching
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.play()
                val waitMs = (pcm.size * 1000L) / SAMPLE_RATE + 40L
                Thread.sleep(waitMs)
                track.stop()
                track.release()
            }
        }
    }

    internal fun synthesizeCue(cue: UltronUiSound, volume: Float, tactical: Boolean): ShortArray {
        val baseShift = if (tactical) 0.84 else 1.0
        val segments: List<Triple<Double, Double, Int>> = when (cue) {
            UltronUiSound.TAP -> listOf(Triple(880.0 * baseShift, 620.0 * baseShift, 42))
            UltronUiSound.CONFIRM -> listOf(
                Triple(660.0 * baseShift, 660.0 * baseShift, 55),
                Triple(990.0 * baseShift, 990.0 * baseShift, 85)
            )
            UltronUiSound.WAKE -> listOf(
                Triple(520.0 * baseShift, 780.0 * baseShift, 110),
                Triple(780.0 * baseShift, 1040.0 * baseShift, 95)
            )
            UltronUiSound.MODE_SWITCH -> listOf(
                Triple(440.0 * baseShift, 587.0 * baseShift, 90),
                Triple(587.0 * baseShift, 880.0 * baseShift, 120)
            )
            UltronUiSound.ERROR -> listOf(
                Triple(320.0 * baseShift, 220.0 * baseShift, 140)
            )
            UltronUiSound.STARTUP -> listOf(
                Triple(260.0 * baseShift, 520.0 * baseShift, 180),
                Triple(520.0 * baseShift, 780.0 * baseShift, 220)
            )
            UltronUiSound.SHUTDOWN -> listOf(
                Triple(660.0 * baseShift, 320.0 * baseShift, 200),
                Triple(320.0 * baseShift, 180.0 * baseShift, 180)
            )
        }
        val totalSamples = segments.sumOf { (it.third * SAMPLE_RATE) / 1000 }
        val out = ShortArray(totalSamples)
        var cursor = 0
        for ((fStart, fEnd, durMs) in segments) {
            val count = (durMs * SAMPLE_RATE) / 1000
            var phase = 0.0
            for (i in 0 until count) {
                val t = i.toDouble() / count.coerceAtLeast(1)
                val freq = fStart + (fEnd - fStart) * t
                phase += (2.0 * PI * freq) / SAMPLE_RATE
                val attack = (i.toDouble() / (SAMPLE_RATE * 0.008)).coerceAtMost(1.0)
                val decay = exp(-t * 3.8)
                val sample = sin(phase) * attack * decay * 0.35 * volume
                out[cursor++] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }
        return out
    }
}
