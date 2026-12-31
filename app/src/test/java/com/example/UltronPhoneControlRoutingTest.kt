package com.example

import android.provider.Settings
import com.example.engine.AutonomousCommandParser
import com.example.engine.LocalNativeCommand
import com.example.engine.UltronPhoneControlEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UltronPhoneControlRoutingTest {

    @Test
    fun `banglish torch jalo routes to flashlight on`() {
        assertEquals(
            LocalNativeCommand.SetFlashlight(true),
            AutonomousCommandParser.parse("torch jalo")
        )
    }

    @Test
    fun `banglish call kar raha hoon routes to call intent with approval gate`() {
        val parsed = AutonomousCommandParser.parse("call kar raha hoon")
        assertTrue("Expected PlaceCall but got $parsed", parsed is LocalNativeCommand.PlaceCall)
        assertTrue(UltronPhoneControlEngine.requiresApprovalGate("call kar raha hoon"))
    }

    @Test
    fun `banglish alarm lagao 6_30 routes to alarm intent`() {
        assertEquals(
            LocalNativeCommand.SetAlarm(6, 30, "Ultron Alarm"),
            AutonomousCommandParser.parse("alarm lagao 6:30")
        )
    }

    @Test
    fun `banglish play korna and all generic play words route to MEDIA_PLAY_PAUSE`() {
        val playPhrases = listOf("play", "chalao", "chala", "bajao", "bajabe", "play koro", "play korna")
        for (phrase in playPhrases) {
            assertEquals(
                "Phrase '$phrase' must route to MEDIA_PLAY_PAUSE",
                LocalNativeCommand.MediaControl("PLAY_PAUSE"),
                AutonomousCommandParser.parse(phrase)
            )
            assertFalse(
                "Phrase '$phrase' must never trigger upload/share approval gate",
                UltronPhoneControlEngine.requiresApprovalGate(phrase)
            )
        }
    }

    @Test
    fun `banglish volume barhao routes to volume up`() {
        assertEquals(
            LocalNativeCommand.AdjustVolume("UP"),
            AutonomousCommandParser.parse("volume barhao")
        )
    }

    @Test
    fun `banglish wifi kholo and all settings pages route correctly`() {
        assertEquals(
            LocalNativeCommand.OpenSettingsPanel(Settings.ACTION_WIFI_SETTINGS, "Wi-Fi Settings"),
            AutonomousCommandParser.parse("wifi kholo")
        )
        assertEquals(
            LocalNativeCommand.OpenSettingsPanel(Settings.ACTION_BLUETOOTH_SETTINGS, "Bluetooth Settings"),
            AutonomousCommandParser.parse("bluetooth kholo")
        )
        assertEquals(
            LocalNativeCommand.OpenSettingsPanel(Settings.ACTION_LOCATION_SOURCE_SETTINGS, "Location Settings"),
            AutonomousCommandParser.parse("location kholo")
        )
        assertEquals(
            LocalNativeCommand.OpenSettingsPanel(Settings.ACTION_DATA_ROAMING_SETTINGS, "Data Roaming Settings"),
            AutonomousCommandParser.parse("data roaming kholo")
        )
    }

    @Test
    fun `play movie name routes to local media playback and never upload or share`() {
        assertEquals(
            LocalNativeCommand.PlayLocalMedia("inception"),
            AutonomousCommandParser.parse("play inception")
        )
        assertEquals(
            LocalNativeCommand.PlayLocalMedia("kgf"),
            AutonomousCommandParser.parse("play movie kgf")
        )
    }

    @Test
    fun `sms whatsapp email and camera intents route cleanly`() {
        assertEquals(
            LocalNativeCommand.SendSmsDraft("9876543210", "hello"),
            AutonomousCommandParser.parse("sms 9876543210 hello")
        )
        assertEquals(
            LocalNativeCommand.OpenWhatsAppDraft("mom", "reached home"),
            AutonomousCommandParser.parse("whatsapp mom: reached home")
        )
        assertEquals(
            LocalNativeCommand.DraftEmail("a@b.com", "hi", "test"),
            AutonomousCommandParser.parse("email a@b.com subject hi body test")
        )
        assertEquals(
            LocalNativeCommand.OpenCamera(capturePhoto = true),
            AutonomousCommandParser.parse("photo tolo")
        )
    }

    @Test
    fun `banglish screenshot lo routes to TakeScreenshot`() {
        assertEquals(
            LocalNativeCommand.TakeScreenshot,
            AutonomousCommandParser.parse("screenshot lo")
        )
    }

    @Test
    fun `banglish app package aliases cover all required apps`() {
        assertEquals("jarvis", UltronPhoneControlEngine.resolveBanglishPackageAlias("jarvis"))
        assertEquals("youtube", UltronPhoneControlEngine.resolveBanglishPackageAlias("YouTube"))
        assertEquals("chrome", UltronPhoneControlEngine.resolveBanglishPackageAlias("chrome"))
        assertEquals("camera", UltronPhoneControlEngine.resolveBanglishPackageAlias("camera"))
        assertEquals("settings", UltronPhoneControlEngine.resolveBanglishPackageAlias("settings"))
        assertEquals("whatsapp", UltronPhoneControlEngine.resolveBanglishPackageAlias("WhatsApp"))
        assertEquals("file manager", UltronPhoneControlEngine.resolveBanglishPackageAlias("file manager"))
    }

    @Test
    fun `approval gate triggers for send post upload delete pay call and sms`() {
        listOf(
            "send message to mom",
            "post this photo",
            "upload video",
            "delete report.pdf",
            "pay 500",
            "call dad",
            "sms 9876543210 hi"
        ).forEach { cmd ->
            assertTrue("Expected approval gate for '$cmd'", UltronPhoneControlEngine.requiresApprovalGate(cmd))
        }
    }

    @Test
    fun `tts locale detection matches bn-IN hi-IN and en-IN and fallback options return four items`() {
        assertEquals("bn-IN", UltronPhoneControlEngine.detectTtsLocaleTag("টর্চ জ্বালাও"))
        assertEquals("bn-IN", UltronPhoneControlEngine.detectTtsLocaleTag("torch jalo"))
        assertEquals("hi-IN", UltronPhoneControlEngine.detectTtsLocaleTag("टॉर्च जलाओ"))
        assertEquals("hi-IN", UltronPhoneControlEngine.detectTtsLocaleTag("alarm lagao 6:30"))
        assertEquals("en-IN", UltronPhoneControlEngine.detectTtsLocaleTag("turn on wifi"))

        assertEquals("Torch on", UltronPhoneControlEngine.formatSuccess("TORCH_ON", "torch jalo"))
        assertEquals("Alarm 6:30 set", UltronPhoneControlEngine.formatSuccess("ALARM_SET", "alarm lagao 6:30", "6:30"))
        assertEquals("Playing demo.mkv in VLC", UltronPhoneControlEngine.formatSuccess("PLAYING_FILE", "play demo", "demo.mkv", "VLC"))
        assertEquals("fail: no permission", UltronPhoneControlEngine.formatFailure("no permission"))

        val options = UltronPhoneControlEngine.buildNearestMatchOptions("blabla xyz")
        assertEquals(4, options.size)
    }

    @Test
    fun `calendar reminder maps translate web search and delete file route correctly`() {
        assertEquals(
            LocalNativeCommand.AddCalendarEvent("Team Sync", 30L),
            AutonomousCommandParser.parse("add calendar event Team Sync in 30 min")
        )
        assertEquals(
            LocalNativeCommand.SetReminder("drink water", 15L),
            AutonomousCommandParser.parse("remind me to drink water in 15 min")
        )
        assertEquals(
            LocalNativeCommand.OpenNavigationDirections("Howrah Station"),
            AutonomousCommandParser.parse("navigate to Howrah Station")
        )
        assertEquals(
            LocalNativeCommand.TranslateText("good morning", "bn"),
            AutonomousCommandParser.parse("translate good morning to bangla")
        )
        assertEquals(
            LocalNativeCommand.TranslateText("hello world", "hi"),
            AutonomousCommandParser.parse("translate hello world to hindi")
        )
        assertTrue(
            AutonomousCommandParser.parse("search latest android news") is LocalNativeCommand.UniversalSearchCommand
        )
        assertEquals(
            LocalNativeCommand.DeleteFileByName("report.pdf"),
            AutonomousCommandParser.parse("delete file report.pdf")
        )
        assertEquals(
            LocalNativeCommand.DeleteFileByName("old_video.mp4"),
            AutonomousCommandParser.parse("old_video.mp4 delete koro")
        )
    }

    @Test
    fun `readiness snapshot tracks all 13 permissions and special accesses`() {
        val snap = com.example.engine.AssistantReadinessSnapshot()
        assertEquals(13, snap.fullTotalCount)
        assertEquals(0, snap.fullReadyCount)
        assertEquals(13, snap.missingLabels.size)
    }
}

