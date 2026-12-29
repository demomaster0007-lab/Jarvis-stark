package com.example

import android.provider.Settings
import com.example.engine.AutonomousCommandParser
import com.example.engine.DiagnosticsEngine
import com.example.engine.FileManagerEngine
import com.example.engine.FileSortMode
import com.example.engine.JarvisAiEngine
import com.example.engine.JarvisTools
import com.example.engine.LocalNativeCommand
import com.example.engine.ManagedFileItem
import com.example.engine.MultiAgentOrchestrator
import com.example.engine.SpeechProsody
import com.example.engine.UltronAgentRole
import com.example.engine.VoiceActivityDetector
import com.example.engine.WakeWordMatcher
import com.google.firebase.ai.type.ThinkingLevel
import kotlin.math.PI
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UltronEngineUnitTest {

    @Test
    fun `multi agent classifies all 9 specialized domains`() {
        assertEquals(UltronAgentRole.CODING, MultiAgentOrchestrator.classifyAgentRole("Debug my Kotlin Gradle stacktrace"))
        assertEquals(UltronAgentRole.FILE, MultiAgentOrchestrator.classifyAgentRole("Find duplicate PDF documents in storage"))
        assertEquals(UltronAgentRole.SECURITY, MultiAgentOrchestrator.classifyAgentRole("Check this link for phishing or OTP scam"))
        assertEquals(UltronAgentRole.PRODUCTIVITY, MultiAgentOrchestrator.classifyAgentRole("Plan my day and set a meeting deadline"))
        assertEquals(UltronAgentRole.AUTOMATION, MultiAgentOrchestrator.classifyAgentRole("Turn on flashlight and open YouTube"))
        assertEquals(UltronAgentRole.VISION, MultiAgentOrchestrator.classifyAgentRole("Analyze this screenshot and run OCR"))
        assertEquals(UltronAgentRole.RESEARCH, MultiAgentOrchestrator.classifyAgentRole("Research and compare solid state batteries"))
        assertEquals(UltronAgentRole.VOICE, MultiAgentOrchestrator.classifyAgentRole("Tell me a quick joke", isVoiceMode = true))
        assertEquals(UltronAgentRole.MAIN, MultiAgentOrchestrator.classifyAgentRole("Good morning Ultron", isVoiceMode = false))
    }

    @Test
    fun `multi agent routes short automation to flash lite and preserves hydrogen for coding`() {
        val autoModel = MultiAgentOrchestrator.recommendModel(
            input = "turn on flashlight",
            userPreferredModel = JarvisAiEngine.MODEL_HYDROGEN,
            agent = UltronAgentRole.AUTOMATION
        )
        assertEquals(JarvisAiEngine.MODEL_FLASH_LITE, autoModel)

        val codingModel = MultiAgentOrchestrator.recommendModel(
            input = "fix kotlin bug",
            userPreferredModel = JarvisAiEngine.MODEL_HYDROGEN,
            agent = UltronAgentRole.CODING
        )
        assertEquals(JarvisAiEngine.MODEL_HYDROGEN, codingModel)
    }

    @Test
    fun `multi agent decomposes compound requests into ordered steps`() {
        val plan = MultiAgentOrchestrator.decomposeCompoundCommands(
            "Turn on flashlight then open YouTube; mute volume"
        )
        assertEquals(3, plan.size)
        assertEquals(1, plan[0].order)
        assertEquals("Turn on flashlight", plan[0].title)
        assertEquals(2, plan[1].order)
        assertEquals("open YouTube", plan[1].title)
        assertEquals(3, plan[2].order)
        assertEquals("mute volume", plan[2].title)

        val hindiPlan = MultiAgentOrchestrator.decomposeCompoundCommands(
            "Instagram kholo aur notifications check karo"
        )
        assertEquals(2, hindiPlan.size)
        assertEquals("Instagram kholo", hindiPlan[0].title)
        assertEquals("notifications check karo", hindiPlan[1].title)

        val banglaPlan = MultiAgentOrchestrator.decomposeCompoundCommands(
            "YouTube kholo ebong battery check karo"
        )
        assertEquals(2, banglaPlan.size)
        assertEquals("YouTube kholo", banglaPlan[0].title)
        assertEquals("battery check karo", banglaPlan[1].title)
    }

    @Test
    fun `ai engine thinking level and streaming tag sanitizer work safely`() {
        assertEquals(ThinkingLevel.LOW, JarvisAiEngine.thinkingLevelForModel(JarvisAiEngine.MODEL_HYDROGEN))
        assertEquals(ThinkingLevel.LOW, JarvisAiEngine.thinkingLevelForModel(JarvisAiEngine.MODEL_FLASH_38))
        assertEquals(ThinkingLevel.MINIMAL, JarvisAiEngine.thinkingLevelForModel(JarvisAiEngine.MODEL_FLASH_LITE))

        val partialChunk = "Turning on your torch now. [[ACTION:FLASH"
        assertEquals("Turning on your torch now.", JarvisAiEngine.stripStreamingActionTags(partialChunk))

        val completed = "Done. [[ACTION:FLASHLIGHT|ON]] [[ACTION:VOLUME|UP]]"
        val actions = JarvisAiEngine.extractActions(completed)
        assertEquals(2, actions.size)
        assertEquals("FLASHLIGHT", actions[0].type)
        assertEquals("ON", actions[0].payload)
        assertEquals("VOLUME", actions[1].type)
        assertEquals("Done.", JarvisAiEngine.stripActionTags(completed))
    }

    @Test
    fun `speech prosody normalizes markdown and skips decimal dots`() {
        val spoken = SpeechProsody.normalizeForSpeech("**Status**: Battery is 98% & temp is 36.5°C\n- See https://example.com")
        assertFalse(spoken.contains("**"))
        assertFalse(spoken.contains("https://"))
        assertTrue(spoken.contains("98 percent"))
        assertTrue(spoken.contains("36.5 degrees Celsius"))

        val text = "Temperature is 24.5 degrees. Opening weather now."
        val boundary = SpeechProsody.findSentenceBoundary(text, 0)
        // Must split only after "degrees." (index 29), never at "24.5"
        assertEquals("Temperature is 24.5 degrees.", text.substring(0, boundary))
    }

    @Test
    fun `autonomous command parser handles English and Banglish device commands`() {
        assertEquals(LocalNativeCommand.SetFlashlight(true), AutonomousCommandParser.parse("flashlight jwalo"))
        assertEquals(LocalNativeCommand.SetFlashlight(false), AutonomousCommandParser.parse("torch bondho"))
        assertEquals(LocalNativeCommand.AdjustVolume("UP"), AutonomousCommandParser.parse("volume up"))
        assertEquals(LocalNativeCommand.AdjustVolume("MUTE"), AutonomousCommandParser.parse("mute volume"))
        assertEquals(
            LocalNativeCommand.OpenSettingsPanel(Settings.ACTION_WIFI_SETTINGS, "Wi-Fi Settings"),
            AutonomousCommandParser.parse("open wifi")
        )
        assertEquals(LocalNativeCommand.SetTimer(300, "Coffee"), AutonomousCommandParser.parse("set a timer for 5 min for Coffee"))
        assertEquals(LocalNativeCommand.OpenApp("YouTube"), AutonomousCommandParser.parse("YouTube kholo"))
        assertEquals(LocalNativeCommand.OpenApp("Facebook"), AutonomousCommandParser.parse("Facebook kholo"))
        assertEquals(LocalNativeCommand.OpenApp("Instagram"), AutonomousCommandParser.parse("Instagram kholo"))
        assertEquals(LocalNativeCommand.SearchYouTube("lo-fi"), AutonomousCommandParser.parse("YouTube par lo-fi search karo"))
        assertEquals(LocalNativeCommand.ReadDeviceStatus, AutonomousCommandParser.parse("battery aur storage check karo"))
        assertEquals(LocalNativeCommand.FindDuplicates, AutonomousCommandParser.parse("Mere phone mein duplicate photos dhoondo"))
        assertEquals(LocalNativeCommand.AnalyzeScreen, AutonomousCommandParser.parse("Screen par kya likha hai"))
        assertEquals(LocalNativeCommand.CancelActiveTask, AutonomousCommandParser.parse("cancel task"))
        assertEquals(LocalNativeCommand.StopVoiceOutput, AutonomousCommandParser.parse("chup"))
    }

    @Test
    fun `tools calculate math, convert units, redact OTPs, and detect phishing`() {
        assertEquals(14.0, JarvisTools.evaluateExpression("2 + 3 * 4").getOrThrow(), 0.001)
        assertEquals(212.0, JarvisTools.convertUnit(100.0, "C", "F", "Temperature"), 0.01)

        val otpMsg = "Your verification code is 482910 for login."
        assertTrue(JarvisTools.containsSensitiveOtp(otpMsg))
        assertEquals("Your verification code is •••••• for login.", JarvisTools.redactSensitiveCodes(otpMsg))

        assertNotNull(JarvisTools.analyzeNotificationRisk("Bank Alert", "Urgent KYC update https://bit.ly/fake123"))
        assertNull(JarvisTools.analyzeNotificationRisk("Calendar", "Team sync in 15 minutes"))
    }

    @Test
    fun `file manager natural search and analytics sort correctly`() {
        val sample = listOf(
            ManagedFileItem("1", "report_q4.pdf", "application/pdf", 800_000L, 100L, "file:///a", true),
            ManagedFileItem("2", "diagram.png", "image/png", 120_000L, 300L, "file:///b", true),
            ManagedFileItem("3", "notes.txt", "text/plain", 4_096L, 200L, "file:///c", true)
        )

        val largePdfs = FileManagerEngine.sortAndFilterFiles(sample, "find large pdf files", FileSortMode.SIZE_DESC)
        assertEquals(1, largePdfs.size)
        assertEquals("report_q4.pdf", largePdfs.first().name)

        val byName = FileManagerEngine.sortAndFilterFiles(sample, "", FileSortMode.NAME_ASC)
        assertEquals(listOf("diagram.png", "notes.txt", "report_q4.pdf"), byName.map { it.name })

        val stats = FileManagerEngine.computeCategoryStats(sample)
        assertEquals("PDF", stats.first().category)
        assertEquals("1.0 KB", FileManagerEngine.formatBytes(1024L))
    }

    @Test
    fun `diagnostics classifies app check and quota errors`() {
        val appCheck = DiagnosticsEngine.classifyErrorRecovery("HTTP 403 App Check token rejected")
        assertTrue(appCheck.first.contains("App Check"))

        val quota = DiagnosticsEngine.classifyErrorRecovery("429 RESOURCE_EXHAUSTED quota exceeded")
        assertTrue(quota.first.contains("Quota"))
    }

    @Test
    fun `wake word matcher accepts multilingual aliases and rejects mid sentence TV mentions`() {
        val exact = WakeWordMatcher.match("Hey ULTRON")
        assertTrue(exact.matched)
        assertEquals("", exact.trailingCommand)

        assertTrue(WakeWordMatcher.match("Hello ULTRON").matched)
        assertTrue(WakeWordMatcher.match("ULTRON").matched)

        val inlineCmd = WakeWordMatcher.match("Hey altron, Facebook kholo")
        assertTrue(inlineCmd.matched)
        assertEquals("Facebook kholo", inlineCmd.trailingCommand)

        val hindi = WakeWordMatcher.match("हे अल्ट्रॉन यूट्यूब खोलो")
        assertTrue(hindi.matched)
        assertTrue(hindi.trailingCommand.isNotBlank())

        assertTrue(WakeWordMatcher.match("হেই আল্ট্রন").matched)

        // Casual mid-sentence TV dialog should not accidentally trigger
        assertFalse(WakeWordMatcher.match("I watched Avengers Age of Ultron yesterday").matched)
    }

    @Test
    fun `voice activity detector ignores silence and triggers on sustained voiced speech frames`() {
        val vad = VoiceActivityDetector(sensitivity = 0.7f, requiredVoicedFrames = 4, cooldownFrames = 10)
        val silence = ShortArray(320) { 0 }
        repeat(10) {
            assertFalse(vad.processFrame(silence))
        }

        // Generate 400 Hz speech-like tone at 16 kHz (~0.05 ZCR, amplitude 3200)
        val speechFrame = ShortArray(320) { idx ->
            (3200.0 * sin(2.0 * PI * 400.0 * idx / 16000.0)).toInt().toShort()
        }
        var triggered = false
        repeat(5) {
            if (vad.processFrame(speechFrame)) triggered = true
        }
        assertTrue(triggered)
    }
}
