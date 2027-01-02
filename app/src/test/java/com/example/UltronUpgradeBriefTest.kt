package com.example

import android.content.ComponentName
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.pm.ServiceInfo
import android.speech.tts.Voice
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.JarvisSettings
import com.example.engine.GeminiTtsEngine
import com.example.engine.JarvisVoiceEngine
import com.example.engine.UltronFloatingWindowType
import com.example.service.UltronQuickTileService
import com.example.service.UltronScreenRecordService
import com.example.ui.components.formatLiveVoiceGreeting
import com.example.widget.UltronHomeWidgetProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.nio.ByteBuffer
import java.nio.ByteOrder

@RunWith(RobolectricTestRunner::class)
class UltronUpgradeBriefTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun `gemini tts exposes exact 9 voices and resolves fallback cleanly`() {
        val expected = listOf("Flare", "Puck", "Charon", "Kore", "Fenrir", "Aoede", "Leda", "Orus", "Zephyr")
        assertEquals(expected, GeminiTtsEngine.VOICE_NAMES)
        assertEquals("Flare", GeminiTtsEngine.resolveValidVoiceName("flare"))
        assertEquals("Zephyr", GeminiTtsEngine.resolveValidVoiceName("UnknownVoice"))
    }

    @Test
    fun `gemini tts style prompt matches language and formats speed labels`() {
        val en = GeminiTtsEngine.buildStylePrompt("Hello there", "en-US")
        assertTrue(en.startsWith(GeminiTtsEngine.STYLE_PROMPT_PREFIX))
        val bn = GeminiTtsEngine.buildStylePrompt("আপনি কেমন আছেন?", "auto")
        assertTrue(bn.contains("Bengali", ignoreCase = true))
        val hi = GeminiTtsEngine.buildStylePrompt("नमस्ते", "auto")
        assertTrue(hi.contains("Hindi", ignoreCase = true))

        assertEquals("0.5x", GeminiTtsEngine.formatSpeedLabel(0.5f))
        assertEquals("1x", GeminiTtsEngine.formatSpeedLabel(1.0f))
        assertEquals("1.25x", GeminiTtsEngine.formatSpeedLabel(1.25f))
        assertEquals("2x", GeminiTtsEngine.formatSpeedLabel(2.0f))
    }

    @Test
    fun `gemini tts strips wav header and computes non-zero pcm rms`() {
        val pcm = ByteArray(160)
        val buf = ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until 80) {
            buf.putShort(if (i % 2 == 0) 8000 else -8000)
        }
        val rms = GeminiTtsEngine.computePcmRmsLevel(pcm)
        assertTrue("Expected audible RMS level > 0.5, got $rms", rms > 0.5f)
        assertEquals(0f, GeminiTtsEngine.computePcmRmsLevel(ByteArray(160)), 0.001f)

        val wav = ByteArray(44 + pcm.size)
        wav[0] = 'R'.code.toByte()
        wav[1] = 'I'.code.toByte()
        wav[2] = 'F'.code.toByte()
        wav[3] = 'F'.code.toByte()
        System.arraycopy(pcm, 0, wav, 44, pcm.size)
        val stripped = GeminiTtsEngine.stripWavHeaderIfPresent(wav)
        assertEquals(pcm.size, stripped.size)
    }

    @Test
    fun `gemini tts splits sentences cleanly without breaking decimals or bengali`() {
        val en = GeminiTtsEngine.splitIntoSentences("Hello! I am at 24.5 km. Ready for Dr. Smith's call?")
        assertEquals(
            listOf("Hello!", "I am at 24.5 km.", "Ready for Dr. Smith's call?"),
            en
        )

        val bn = GeminiTtsEngine.splitIntoSentences("হাই, আমি আল্ট্রন। আজ কী সাহায্য করব? বলুন!")
        assertEquals(
            listOf("হাই, আমি আল্ট্রন।", "আজ কী সাহায্য করব?", "বলুন!"),
            bn
        )

        val multiLine = GeminiTtsEngine.splitIntoSentences("Line one.\n\nLine two.")
        assertEquals(listOf("Line one.", "Line two."), multiLine)

        assertEquals(emptyList<String>(), GeminiTtsEngine.splitIntoSentences("   \n  "))
    }

    @Test
    fun `voice echo guard timings and fallback voice scoring prevent self-hearing`() {
        assertEquals(1500L, JarvisVoiceEngine.BARGE_IN_GUARD_DELAY_MS)
        assertEquals(24, JarvisVoiceEngine.BARGE_IN_REQUIRED_VOICED_FRAMES)
        assertEquals(1200L, JarvisVoiceEngine.POST_TTS_LISTEN_COOLDOWN_MS)
        assertEquals(11, JarvisVoiceEngine.ERROR_SERVER_DISCONNECTED_CODE)
        assertEquals(800L, JarvisVoiceEngine.SERVER_DISCONNECT_BACKOFF_MS)
        assertEquals(2, JarvisVoiceEngine.SERVER_DISCONNECT_MAX_RETRIES)

        val neuralScore = JarvisVoiceEngine.scoreFallbackVoiceMetadata(
            name = "en-us-x-sfg-neural",
            quality = Voice.QUALITY_VERY_HIGH,
            isNetworkRequired = false
        )
        val roboticScore = JarvisVoiceEngine.scoreFallbackVoiceMetadata(
            name = "en-us-default",
            quality = Voice.QUALITY_LOW,
            isNetworkRequired = true
        )
        assertTrue("Neural/studio voice must outrank low quality default", neuralScore > roboticScore + 400)
    }

    @Test
    fun `speech error 11 retries with backoff then falls back on-device without looping`() {
        assertEquals(
            JarvisVoiceEngine.ServerDisconnectAction.IGNORE,
            JarvisVoiceEngine.decideServerDisconnectAction(retries = 0, canUseOnDevice = true, isSpeaking = true, userCancelled = false)
        )
        assertEquals(
            JarvisVoiceEngine.ServerDisconnectAction.IGNORE,
            JarvisVoiceEngine.decideServerDisconnectAction(retries = 0, canUseOnDevice = true, isSpeaking = false, userCancelled = true)
        )
        assertEquals(
            JarvisVoiceEngine.ServerDisconnectAction.RETRY_BACKOFF,
            JarvisVoiceEngine.decideServerDisconnectAction(retries = 0, canUseOnDevice = true, isSpeaking = false, userCancelled = false)
        )
        assertEquals(
            JarvisVoiceEngine.ServerDisconnectAction.RETRY_BACKOFF,
            JarvisVoiceEngine.decideServerDisconnectAction(retries = 1, canUseOnDevice = true, isSpeaking = false, userCancelled = false)
        )
        assertEquals(
            JarvisVoiceEngine.ServerDisconnectAction.SWITCH_ON_DEVICE,
            JarvisVoiceEngine.decideServerDisconnectAction(retries = 2, canUseOnDevice = true, isSpeaking = false, userCancelled = false)
        )
        assertEquals(
            JarvisVoiceEngine.ServerDisconnectAction.FAIL_SHOW_ONCE,
            JarvisVoiceEngine.decideServerDisconnectAction(retries = 2, canUseOnDevice = false, isSpeaking = false, userCancelled = false)
        )
        assertEquals(
            JarvisVoiceEngine.ServerDisconnectAction.FAIL_SHOW_ONCE,
            JarvisVoiceEngine.decideServerDisconnectAction(retries = 3, canUseOnDevice = false, isSpeaking = false, userCancelled = false)
        )
    }

    @Test
    fun `live voice greeting formats user preferred name with Ji`() {
        assertEquals("Hi Rahul Ji, let's talk", formatLiveVoiceGreeting("rahul"))
        assertEquals("Hi Sir Ji, let's talk", formatLiveVoiceGreeting("sir"))
        assertEquals("Hi Amina Ji, let's talk", formatLiveVoiceGreeting("Amina Ji"))
        assertEquals("Hi there, let's talk", formatLiveVoiceGreeting("   "))
    }

    @Test
    fun `defaults use portrait mode, gemini tts, and larger usable browser window`() {
        val settings = JarvisSettings()
        assertEquals("PORTRAIT", settings.orientationMode)
        assertTrue(settings.useGeminiTts)
        assertTrue(settings.geminiVoiceName in GeminiTtsEngine.VOICE_NAMES)

        val browser = UltronFloatingWindowType.WEB_BROWSER
        assertEquals(640, browser.defaultWidthDp)
        assertEquals(430, browser.defaultHeightDp)
        assertEquals(320, browser.minWidthDp)
        assertEquals(260, browser.minHeightDp)
    }

    @Test
    fun `manifest registers widget, quick tile, screen record service, and portrait default`() {
        val pm = context.packageManager

        val mainInfo = pm.getActivityInfo(ComponentName(context, MainActivity::class.java), 0)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, mainInfo.screenOrientation)

        val widgetInfo = pm.getReceiverInfo(ComponentName(context, UltronHomeWidgetProvider::class.java), 0)
        assertTrue(widgetInfo.exported)

        val tileInfo = pm.getServiceInfo(ComponentName(context, UltronQuickTileService::class.java), 0)
        assertEquals("android.permission.BIND_QUICK_SETTINGS_TILE", tileInfo.permission)

        val recInfo = pm.getServiceInfo(ComponentName(context, UltronScreenRecordService::class.java), 0)
        assertEquals(
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION,
            recInfo.foregroundServiceType and ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        )
    }
}
