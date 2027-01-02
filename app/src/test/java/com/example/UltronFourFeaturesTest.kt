package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.engine.JarvisAiEngine
import com.example.engine.OfflineLocalQuery
import com.example.engine.UltronAutoReplyEngine
import com.example.engine.UltronDocExportEngine
import com.example.engine.UltronDocSummaryEngine
import com.example.engine.UltronOfflineEngine
import com.example.engine.UltronRecurringReminderEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UltronFourFeaturesTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        UltronAutoReplyEngine.clearRepliedSenders(context)
        UltronOfflineEngine.clearCache(context)
    }

    @Test
    fun `recurring reminder parses frequencies computes weekday delay and formats list`() {
        val daily = UltronRecurringReminderEngine.parsePayload("Drink Water::08:30::DAILY").getOrThrow()
        assertEquals("Drink Water", daily.title)
        assertEquals(8, daily.hour)
        assertEquals(30, daily.minute)
        assertEquals("DAILY", daily.frequency)

        val weekdays = UltronRecurringReminderEngine.parsePayload("Standup::10:00::WEEKDAYS").getOrThrow()
        assertEquals("WEEKDAYS", weekdays.frequency)
        assertFalse(UltronRecurringReminderEngine.shouldFireOnDayOfWeek("WEEKDAYS", Calendar.SATURDAY))
        assertFalse(UltronRecurringReminderEngine.shouldFireOnDayOfWeek("WEEKDAYS", Calendar.SUNDAY))
        assertTrue(UltronRecurringReminderEngine.shouldFireOnDayOfWeek("WEEKDAYS", Calendar.MONDAY))

        // Saturday morning 08:00 -> next WEEKDAYS 10:00 should land on Monday (+2 days 2 hours)
        val satCal = Calendar.getInstance().apply {
            set(2027, Calendar.JANUARY, 2, 8, 0, 0) // Saturday
            set(Calendar.MILLISECOND, 0)
        }
        val delayMs = UltronRecurringReminderEngine.computeInitialDelayMillis(
            hour = 10,
            minute = 0,
            frequency = "WEEKDAYS",
            nowMillis = satCal.timeInMillis
        )
        val targetCal = Calendar.getInstance().apply { timeInMillis = satCal.timeInMillis + delayMs }
        assertEquals(Calendar.MONDAY, targetCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(10, targetCal.get(Calendar.HOUR_OF_DAY))

        assertTrue(UltronRecurringReminderEngine.parsePayload("Bad::25:99::DAILY").isFailure)
        assertTrue(UltronRecurringReminderEngine.parsePayload("Bad::09:00::HOURLY").isFailure)
        assertEquals("No active recurring reminders.", UltronRecurringReminderEngine.formatList(emptyList()))
    }

    @Test
    fun `auto reply allows WhatsApp and SMS once per sender and blocks OTP or spam`() {
        val cmdOn = UltronAutoReplyEngine.parsePayload("ON::In a meeting now").getOrThrow()
        assertTrue(cmdOn.enabled)
        assertEquals("In a meeting now", cmdOn.message)
        val cmdOff = UltronAutoReplyEngine.parsePayload("OFF").getOrThrow()
        assertFalse(cmdOff.enabled)

        // Normal WhatsApp message eligible once
        assertTrue(
            UltronAutoReplyEngine.isEligibleForAutoReply(
                busyModeEnabled = true,
                packageName = "com.whatsapp",
                sender = "Rahim",
                message = "Bhai kothay acho?",
                isSensitiveOtp = false,
                category = "MESSAGE",
                alreadyRepliedKeys = emptySet()
            )
        )
        // Same sender already replied -> blocked
        val repliedKey = UltronAutoReplyEngine.normalizeSenderKey("com.whatsapp", "Rahim")
        assertFalse(
            UltronAutoReplyEngine.isEligibleForAutoReply(
                busyModeEnabled = true,
                packageName = "com.whatsapp",
                sender = "Rahim",
                message = "Reply dao",
                isSensitiveOtp = false,
                category = "MESSAGE",
                alreadyRepliedKeys = setOf(repliedKey)
            )
        )
        // OTP / spam / promo -> blocked
        assertFalse(
            UltronAutoReplyEngine.isEligibleForAutoReply(
                busyModeEnabled = true,
                packageName = "com.google.android.apps.messaging",
                sender = "HDFC",
                message = "Your OTP is 482913 for transaction",
                isSensitiveOtp = true,
                category = "OTP_FINANCE",
                alreadyRepliedKeys = emptySet()
            )
        )
        assertFalse(
            UltronAutoReplyEngine.isEligibleForAutoReply(
                busyModeEnabled = true,
                packageName = "com.google.android.apps.messaging",
                sender = "Store",
                message = "Big sale 50% off promo offer unsubscribe",
                isSensitiveOtp = false,
                category = "PROMO_SPAM",
                alreadyRepliedKeys = emptySet()
            )
        )
        // Unrelated app -> blocked
        assertFalse(
            UltronAutoReplyEngine.isEligibleForAutoReply(
                busyModeEnabled = true,
                packageName = "com.instagram.android",
                sender = "User",
                message = "Liked your post",
                isSensitiveOtp = false,
                category = "GENERAL",
                alreadyRepliedKeys = emptySet()
            )
        )
    }

    @Test
    fun `offline engine routes local queries checks connectivity and caches last 10 replies`() {
        assertFalse(UltronOfflineEngine.hasUsableInternet(hasInternetCapability = true, hasTransport = false))
        assertFalse(UltronOfflineEngine.hasUsableInternet(hasInternetCapability = false, hasTransport = true))
        assertTrue(UltronOfflineEngine.hasUsableInternet(hasInternetCapability = true, hasTransport = true))

        assertEquals(OfflineLocalQuery.CurrentTime, UltronOfflineEngine.parseOfflineQuery("koyta baje"))
        assertEquals(OfflineLocalQuery.BatteryStatus, UltronOfflineEngine.parseOfflineQuery("battery koto"))
        assertEquals(
            OfflineLocalQuery.SaveNote("buy milk"),
            UltronOfflineEngine.parseOfflineQuery("note buy milk")
        )
        assertEquals(
            OfflineLocalQuery.SaveMemory("my desk is room 4"),
            UltronOfflineEngine.parseOfflineQuery("remember my desk is room 4")
        )
        assertEquals(null, UltronOfflineEngine.parseOfflineQuery("explain quantum entanglement"))
        assertEquals("offline, internet lagbe", UltronOfflineEngine.OFFLINE_REPLY_TEXT)

        for (i in 1..13) {
            UltronOfflineEngine.cacheReply(context, "Q$i", "Answer $i", timestampMillis = i.toLong())
        }
        val cached = UltronOfflineEngine.getCachedReplies(context)
        assertEquals(10, cached.size)
        assertEquals("Answer 4", cached.first().reply)
        assertEquals("Answer 13", cached.last().reply)
    }

    @Test
    fun `doc export builds valid DOCX and PDF bytes and sanitizes filenames`() {
        val wordSpec = UltronDocExportEngine.parsePayload("WORD::Sprint Report / Q1").getOrThrow()
        assertEquals("WORD", wordSpec.format)
        assertEquals("Sprint_Report___Q1.docx", UltronDocExportEngine.sanitizeFileName(wordSpec.title, wordSpec.format))

        val docxBytes = UltronDocExportEngine.buildDocxBytes(
            title = "Q1 Summary & Notes",
            bodyText = "Line 1: Revenue <up> 20%\nLine 2: Shipped Android build."
        )
        assertTrue(docxBytes.isNotEmpty())
        val extracted = UltronDocSummaryEngine.extractTextFromDocxBytes(docxBytes)
        assertTrue(extracted.contains("Q1 Summary & Notes"))
        assertTrue(extracted.contains("Revenue <up> 20%"))

        val pdfBytes = UltronDocExportEngine.buildPdfBytes(
            title = "ULTRON Chat Export",
            bodyText = "[YOU]\nHello Ultron\n\n[ULTRON]\nOnline and ready."
        )
        assertTrue(pdfBytes.size > 100)
        assertEquals("%PDF", String(pdfBytes.copyOfRange(0, 4)))
        val pdfExtracted = UltronDocSummaryEngine.extractTextFromPdfBytes(pdfBytes)
        assertTrue(pdfExtracted.contains("ULTRON Chat Export"))
        assertTrue(pdfExtracted.contains("Online and ready."))

        assertTrue(UltronDocExportEngine.parsePayload("TXT::Bad").isFailure)
    }

    @Test
    fun `action extractor recognizes all 4 new feature tags`() {
        val raw = """
            Done!
            [[ACTION:RECURRING_REMINDER|Medicine::09:00::DAILY]]
            [[ACTION:REMINDER_LIST|NOW]]
            [[ACTION:REMINDER_CANCEL|Medicine]]
            [[ACTION:AUTO_REPLY|ON::Busy right now]]
            [[ACTION:DOC_EXPORT|PDF::Session_Report]]
        """.trimIndent()
        val types = JarvisAiEngine.extractActions(raw).map { it.type }
        assertEquals(
            listOf(
                "RECURRING_REMINDER",
                "REMINDER_LIST",
                "REMINDER_CANCEL",
                "AUTO_REPLY",
                "DOC_EXPORT"
            ),
            types
        )
    }
}
