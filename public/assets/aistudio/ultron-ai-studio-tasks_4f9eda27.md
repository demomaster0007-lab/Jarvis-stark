# ULTRON — Google AI Studio te ja ja korte hobe (step by step)

Ei file-ta Google AI Studio-r Ultron project-e paste korun. Ek ek kore **PROMPT 1..5** pathaben,
protita prompt-er por build kore phone-e test korun. Code gulo ekhane ready ache — copy-paste korlei hobe.

---

## PROMPT 1 — Voice: robotic sound bondho, professional manush-er moto voice

Paste this into Google AI Studio:

> **TASK 1 — Replace the robotic system TextToSpeech voice with Gemini TTS (natural human voice).**
>
> Right now Ultron speaks with the Android system TextToSpeech default voice, which sounds robotic and cartoon-like.
> Change it so replies are spoken with **Gemini TTS**: model `gemini-2.5-flash-preview-tts`,
> prebuilt voices: Flare, Puck, Charon, Kore, Fenrir, Aoede, Leda, Orus, Zephyr.
> Request body: `generationConfig.responseModalities = ["AUDIO"]` and
> `generationConfig.speechConfig.voiceConfig.prebuiltVoiceConfig.voiceName = <voice>`.
> Prepend this style line to every request: `Say this in a calm, warm, professional human assistant voice, natural and clear, not robotic: <text>`.
> Response is base64 PCM 24 kHz 16-bit mono — decode and play it with `AudioTrack` (USAGE_MEDIA / CONTENT_TYPE_SPEECH),
> and set playback speed from the saved `speechSpeed` setting.
> Keep the existing lip-sync / `isSpeaking` state working: set `_isSpeaking = true` on start, `false` + call `onFinished` when done.
> If the API key is missing or the request fails, fall back to the best system TTS voice (never the default one).
> Add this file exactly as given:

```kotlin
package com.example.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Natural, human-sounding speech through Gemini TTS (gemini-2.5-flash-preview-tts).
 * Returns 24 kHz 16-bit mono PCM, played back with AudioTrack.
 * Used by JarvisVoiceEngine instead of the robotic system TextToSpeech voice.
 */
object UltronGeminiTts {
    const val MODEL = "gemini-2.5-flash-preview-tts"
    const val SAMPLE_RATE = 24000

    val VOICES = listOf("Flare", "Puck", "Charon", "Kore", "Fenrir", "Aoede", "Leda", "Orus", "Zephyr")

    @Volatile var apiKey: String = ""
    @Volatile var voiceName: String = "Charon"
    @Volatile var speed: Float = 1.0f

    private val executor = Executors.newSingleThreadExecutor()
    @Volatile private var track: AudioTrack? = null
    @Volatile private var cancelled: Boolean = false

    fun isAvailable(): Boolean = apiKey.isNotBlank()

    fun stop() {
        cancelled = true
        runCatching { track?.pause() }
        runCatching { track?.flush() }
        runCatching { track?.release() }
        track = null
    }

    /** Speaks [text] with the chosen Gemini voice. onStart/onDone are called on a worker thread. */
    fun speak(text: String, onStart: () -> Unit, onDone: () -> Unit) {
        val clean = text.trim()
        if (clean.isEmpty() || apiKey.isBlank()) {
            onDone()
            return
        }
        cancelled = false
        executor.execute {
            val pcm = try {
                synthesize(clean)
            } catch (e: Exception) {
                null
            }
            if (pcm == null || pcm.isEmpty() || cancelled) {
                onDone()
                return@execute
            }
            try {
                val audio = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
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
                track = audio
                audio.write(pcm, 0, pcm.size)
                runCatching { audio.playbackParams = audio.playbackParams.setSpeed(speed.coerceIn(0.6f, 2.0f)) }
                onStart()
                audio.play()
                val totalMs = (pcm.size.toLong() * 1000L / SAMPLE_RATE).coerceAtLeast(150L)
                Thread.sleep(totalMs)
                runCatching { audio.stop() }
                runCatching { audio.release() }
                track = null
            } catch (_: Exception) {
            }
            onDone()
        }
    }

    private fun synthesize(text: String): ShortArray? {
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent?key=$apiKey")
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.connectTimeout = 15000
        conn.readTimeout = 30000
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/json")

        val prompt = "Say this in a calm, warm, professional human assistant voice, natural and clear, not robotic: $text"
        val body = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", prompt))
                    )
                )
            )
            put(
                "generationConfig",
                JSONObject()
                    .put("responseModalities", JSONArray().put("AUDIO"))
                    .put(
                        "speechConfig",
                        JSONObject().put(
                            "voiceConfig",
                            JSONObject().put(
                                "prebuiltVoiceConfig",
                                JSONObject().put("voiceName", voiceName)
                            )
                        )
                    )
            )
        }

        OutputStreamWriter(conn.outputStream, "UTF-8").use { it.write(body.toString()) }

        if (conn.responseCode != 200) {
            conn.disconnect()
            return null
        }
        val resp = BufferedReader(InputStreamReader(conn.inputStream, "UTF-8")).use { it.readText() }
        conn.disconnect()

        val parts = JSONObject(resp)
            .getJSONArray("candidates")
            .getJSONObject(0)
            .getJSONObject("content")
            .getJSONArray("parts")

        for (idx in 0 until parts.length()) {
            val inline = parts.getJSONObject(idx).optJSONObject("inlineData") ?: continue
            val data = inline.optString("data")
            if (data.isNotEmpty()) {
                val bytes = Base64.decode(data, Base64.DEFAULT)
                val out = ShortArray(bytes.size / 2)
                var outIdx = 0
                var i = 0
                while (i + 1 < bytes.size) {
                    out[outIdx] = (((bytes[i + 1].toInt() shl 8) or (bytes[i].toInt() and 0xFF))).toShort()
                    outIdx++
                    i += 2
                }
                return out
            }
        }
        return null
    }
}

```

> Then in `JarvisVoiceEngine.speak(...)`, right after `lastSpokenText = cleanText` / `onSpeechDoneCallback = onFinished`, add:

```kotlin
        // Natural human voice through Gemini TTS (falls back to system TTS if unavailable)
        if (UltronGeminiTts.isAvailable() && !queue) {
            _isSpeaking.value = true
            _rmsLevel.value = 0.35f
            UltronGeminiTts.speak(
                text = cleanText,
                onStart = { _isSpeaking.value = true },
                onDone = {
                    mainHandler.post {
                        _isSpeaking.value = false
                        _rmsLevel.value = 0f
                        val cb = onSpeechDoneCallback
                        onSpeechDoneCallback = null
                        cb?.invoke()
                    }
                }
            )
            return
        }
```

> and in `JarvisVoiceEngine.init { }` add:

```kotlin
        runCatching {
            UltronGeminiTts.apiKey = UltronSecureVault(context.applicationContext)
                .getSecret(UltronSecureVault.KEY_EXTERNAL_AI_API_KEY)
                .orEmpty()
        }
```

> The Gemini API key must be in the secure vault under `KEY_EXTERNAL_AI_API_KEY` (Settings → API keys).
> Also apply the saved voice name and speed: `UltronGeminiTts.voiceName = settings.selectedVoiceName` (fallback "Charon") and `UltronGeminiTts.speed = settings.speechSpeed`.

---

## PROMPT 2 — Animation: Search Live-er moto glowing blob + glowing arc reactor

Paste this into Google AI Studio:

> **TASK 2 — Add the Search-Live style live voice animation with glowing arc reactors.**
>
> On the voice screen (VoiceInteractionScreen → VoiceOrbStage) show a row of 5 soft glowing blue/violet blobs
> (Search Live style) in the middle of the screen; inside every blob a glowing arc reactor (bright core,
> concentric rings, 8 rotating energy spokes) must be clearly visible and its glow must pulse with the
> microphone / speech audio level. Idle = slow breathing, listening/speaking = bigger and brighter.
> Use the file below and call it from `VoiceOrbStage` in the `else` branch:

```kotlin
package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/**
 * Search-Live style live voice animation: a row of soft glowing blobs with a
 * glowing arc reactor inside each one. Blob size and reactor glow follow the
 * microphone / speech audio level.
 */
@Composable
fun LiveVoiceBlobs(
    audioLevel: Float,
    active: Boolean,
    modifier: Modifier = Modifier,
    blobSize: Dp = 300.dp,
    accent: Color = Color(0xFF6C8CFF)
) {
    val transition = rememberInfiniteTransition(label = "live_voice_blobs")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "blob_phase"
    )

    val level = audioLevel.coerceIn(0f, 1f)

    Canvas(modifier = modifier.size(blobSize)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val unit = size.minDimension / 300f
        val count = 5
        val gap = 62f * unit

        // Soft violet/blue bottom glow like the Search Live screen
        drawCircle(
            brush = Brush.radialGradient(
                listOf(accent.copy(alpha = 0.22f + 0.18f * level), Color.Transparent),
                center = Offset(cx, cy + 60f * unit),
                radius = size.minDimension * 0.62f
            ),
            radius = size.minDimension * 0.62f,
            center = Offset(cx, cy + 60f * unit)
        )

        for (i in 0 until count) {
            val index = i - (count - 1) / 2f
            val wobble = sin((phase * 2f * Math.PI + i * 1.3).toFloat())
            val breathe = 1f + 0.08f * wobble
            val grow = 1f + 0.55f * level * (0.6f + 0.4f * cos((phase * 2f * Math.PI + i).toFloat()))
            val w = (34f * unit) * breathe * grow
            val h = (54f * unit) * breathe * grow
            val x = cx + index * gap
            val y = cy + wobble * 6f * unit

            // Blob body
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0xFF7FA8FF), Color(0xFF5B7BFF), Color(0xFF8A7BFF)),
                    startY = y - h,
                    endY = y + h
                ),
                topLeft = Offset(x - w, y - h),
                size = androidx.compose.ui.geometry.Size(w * 2f, h * 2f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(w, w),
                alpha = 0.92f
            )

            // Glowing arc reactor inside the blob
            drawArcReactor(
                center = Offset(x, y),
                radius = w * 0.62f,
                glow = (0.35f + 0.65f * level).coerceIn(0.2f, 1f),
                spin = phase * 360f + i * 40f
            )
        }
    }
}

private fun DrawScope.drawArcReactor(center: Offset, radius: Float, glow: Float, spin: Float) {
    // outer glow
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFF9FF3FF).copy(alpha = 0.55f * glow), Color.Transparent),
            center = center,
            radius = radius * 2.6f
        ),
        radius = radius * 2.6f,
        center = center
    )
    // bright core
    drawCircle(
        color = Color(0xFFE8FBFF).copy(alpha = 0.85f + 0.15f * glow),
        radius = radius * 0.34f,
        center = center
    )
    // concentric rings
    drawCircle(
        color = Color(0xFF8FE9FF).copy(alpha = 0.9f * glow),
        radius = radius * 0.75f,
        center = center,
        style = Stroke(width = radius * 0.14f)
    )
    drawCircle(
        color = Color(0xFFFFFFFF).copy(alpha = 0.75f * glow),
        radius = radius,
        center = center,
        style = Stroke(width = radius * 0.07f)
    )
    // rotating energy spokes
    val spokes = 8
    for (s in 0 until spokes) {
        val angle = Math.toRadians((spin + s * 360f / spokes).toDouble())
        val r1 = radius * 0.82f
        val r2 = radius * 1.25f
        drawLine(
            color = Color(0xFFBFF6FF).copy(alpha = 0.7f * glow),
            start = Offset(center.x + cos(angle).toFloat() * r1, center.y + sin(angle).toFloat() * r1),
            end = Offset(center.x + cos(angle).toFloat() * r2, center.y + sin(angle).toFloat() * r2),
            strokeWidth = radius * 0.07f
        )
    }
}

```

> In `VoiceOrbStage(...)`, the `else` branch becomes:

```kotlin
    } else {
        // Search-Live style glowing blobs with glowing arc reactors (default on the voice screen)
        LiveVoiceBlobs(
            audioLevel = audioLevel,
            active = coreState != VoiceCoreState.IDLE,
            modifier = voiceOrbMod,
            blobSize = orbSize
        )
    }
```

> Keep the `avatarStyle == "CORE"` branch as it is. Add the import
> `import com.example.ui.components.LiveVoiceBlobs`.
> Also put a small version of `LiveVoiceBlobs` behind the greeting text `Hi <name> Ji, let's talk` on the voice screen,
> and add the bottom row: camera-off toggle, microphone button, white X close button.

---

## PROMPT 3 — "Choose a voice" page (Gemini style)

Paste this into Google AI Studio:

> **TASK 3 — Add a full-screen "Choose a voice" page.**
>
> - Title top-left: `Choose a voice`, round close icon top-right.
> - Horizontal carousel of voice names in large thin white text, one centred and the neighbours half visible + blurred at the edges:
>   Flare, Puck, Charon, Kore, Fenrir, Aoede, Leda, Orus, Zephyr. Swipe to change; a row of dots under it shows the position.
> - `Speed` label + slider under the carousel, value shown in a pill on the right (e.g. `1x`), range 0.5x–2.0x.
> - Bottom: `Cancel` (text) and `Confirm` (filled blue pill).
> - Confirm saves `selectedVoiceName` + `speechSpeed` to settings and speaks a short sample line with the new voice;
>   Cancel restores the old choice. Tapping a voice in the carousel plays a preview immediately.
> - Open this page from Voice settings and from the voice screen.

---

## PROMPT 4 — Lag / hang ar speech error 11

Paste this into Google AI Studio:

> **TASK 4 — Fix lag/hang and speech recognition error 11.**
>
> - Reply speech must start fast: split the reply into sentences and speak them one after another
>   (sentence 1 plays while sentence 2 is still being synthesised). Do not wait for the whole reply.
> - Keep the UI smooth: do the TTS network call off the main thread; do not block the Compose frame.
> - `SpeechRecognizer` error 11 (SERVER_DISCONNECTED): add a retry with 800 ms backoff, and if it fails twice,
>   switch to the on-device recognizer (`SpeechRecognizer.createOnDeviceSpeechRecognizer`) for that session.
>   Show the error text only once, not in a loop, and never restart the recognizer while Ultron is speaking.
> - Do not re-arm the mic for 1.2 s after TTS ends, and keep the barge-in echo guard at 1500 ms.

---

## PROMPT 5 — Aage-r fix gulo (window, browser, mic, portrait)

Paste this into Google AI Studio:

> **TASK 5 — Keep these fixes:**
> 1. Floating window drag bounds must use the full screen size (so it can be dragged to the right edge).
> 2. Resize: bigger hit zones (20 dp edges/corners), handles outside the content so the WebView cannot eat the touch.
> 3. Browser window: default 640×430 dp (min 320×260), compact tab strip (34 dp) and address bar (46 dp), page fills the rest.
> 4. Mic must not start by itself while Ultron is speaking (echo guard 1500 ms + 24 voiced frames).
> 5. Portrait by default + setting: Portrait / Auto-rotate / Landscape (remove the hard-coded landscape lock).
> 6. Keep every existing feature.

---

## Apnar kaj (AI Studio-te)

1. Google AI Studio → Ultron project → chat khulun.
2. **PROMPT 1** paste → build/test: Ultron-er kotha ekhon manush-er moto shunacche kina.
3. **PROMPT 2** paste → voice screen-e blob + arc reactor animation.
4. **PROMPT 3** paste → "Choose a voice" page.
5. **PROMPT 4** paste → lag/error thik.
6. **PROMPT 5** paste → baki fix gulo.
7. Protibar: **Gemini API key** Settings → API keys-e diye rakho, na hole voice purono system TTS-e fall back korbe.
