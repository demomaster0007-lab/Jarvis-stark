package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.UsageEventEntity
import com.example.engine.DeepResearchCardCodec
import com.example.engine.DeepResearchReport
import com.example.engine.FactCheckCardCodec
import com.example.engine.FactCheckResult
import com.example.engine.JarvisAiEngine
import com.example.engine.LiveTranslateState
import com.example.engine.UltronDailyJournalEngine
import com.example.engine.UltronDeepResearchEngine
import com.example.engine.UltronFactCheckEngine
import com.example.engine.UltronLiveTranslateEngine
import com.example.engine.UltronProactiveBriefEngine
import com.example.engine.UltronRoutineLearnEngine
import com.example.engine.UltronSmartReplyEngine
import com.example.engine.UltronTopicTrackerEngine
import com.example.engine.WeatherReport
import com.example.engine.WebSearchResultItem
import com.example.engine.CalendarBriefEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UltronBatch1FeaturesTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(UltronProactiveBriefEngine.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(UltronRoutineLearnEngine.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(UltronTopicTrackerEngine.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun `deep research builds fallback subquestions encodes card and exports plain text`() {
        val qs = UltronDeepResearchEngine.buildFallbackSubQuestions("Solid State Batteries")
        assertEquals(3, qs.size)
        assertTrue(qs.all { it.contains("Solid State Batteries") })

        val report = DeepResearchReport(
            topic = "Solid State Batteries",
            subQuestions = qs,
            summary = "Solid state electrolytes increase safety and energy density.",
            keyPoints = listOf("Higher energy density", "Lower fire risk", "Faster charging", "Cost challenges", "2027 pilot lines"),
            sources = listOf(
                WebSearchResultItem("Battery Review", "https://example.com/battery", "Overview snippet"),
                WebSearchResultItem("Wikipedia: Solid-state battery", "https://en.wikipedia.org/wiki/Solid-state_battery", "Encyclopedia entry")
            )
        )
        val encoded = DeepResearchCardCodec.encode(report)
        assertTrue(DeepResearchCardCodec.isEncoded(encoded))
        val decoded = DeepResearchCardCodec.decode(encoded)
        assertNotNull(decoded)
        assertEquals("Solid State Batteries", decoded?.topic)
        assertEquals(5, decoded?.keyPoints?.size)
        assertEquals(2, decoded?.sources?.size)

        val plain = report.toPlainText()
        assertTrue(plain.contains("DEEP RESEARCH: Solid State Batteries"))
        assertTrue(plain.contains("https://example.com/battery"))

        val offline = UltronDeepResearchEngine.buildOfflineReport("AI Agents", qs, report.sources)
        assertEquals("AI Agents", offline.topic)
        assertTrue(offline.keyPoints.isNotEmpty())
    }

    @Test
    fun `proactive brief enforces max 3 daily cap and composes calendar weather and notif hints`() {
        assertTrue(UltronProactiveBriefEngine.canSendToday("2027-01-02", "2027-01-01", 3))
        assertTrue(UltronProactiveBriefEngine.canSendToday("2027-01-02", "2027-01-02", 0))
        assertTrue(UltronProactiveBriefEngine.canSendToday("2027-01-02", "2027-01-02", 2))
        assertFalse(UltronProactiveBriefEngine.canSendToday("2027-01-02", "2027-01-02", 3))

        val now = 1_798_800_000_000L
        assertEquals(0, UltronProactiveBriefEngine.getSentCountToday(context, now))
        repeat(3) { UltronProactiveBriefEngine.recordSentToday(context, now) }
        assertEquals(3, UltronProactiveBriefEngine.getSentCountToday(context, now))
        assertFalse(
            UltronProactiveBriefEngine.canSendToday(
                UltronProactiveBriefEngine.todayKey(now),
                UltronProactiveBriefEngine.todayKey(now),
                UltronProactiveBriefEngine.getSentCountToday(context, now)
            )
        )

        val weather = WeatherReport(
            locationName = "Kolkata",
            temperatureC = 27.0,
            feelsLikeC = 30.0,
            humidityPercent = 82,
            windKph = 12.0,
            condition = "Heavy Rain"
        )
        val msg = UltronProactiveBriefEngine.buildSuggestionMessage(
            upcomingEvent = CalendarBriefEvent("Client Meeting", now + 60 * 60_000L),
            urgentNotificationCount = 2,
            weather = weather,
            nowMillis = now
        )
        assertNotNull(msg)
        assertTrue(msg!!.contains("Client Meeting"))
        assertTrue(msg.contains("chata niye ber hon"))
        assertTrue(msg.contains("2 ta urgent notification"))

        assertNull(UltronProactiveBriefEngine.buildSuggestionMessage(null, 0, null, now))
    }

    @Test
    fun `routine learn detects repeated hourly app opens and builds automation rule`() {
        val now = System.currentTimeMillis()
        val events = listOf(
            UsageEventEntity(kind = "APP_OPEN", packageName = "com.whatsapp", appLabel = "WhatsApp", hourOfDay = 9, timestamp = now - 3600_000L),
            UsageEventEntity(kind = "APP_OPEN", packageName = "com.whatsapp", appLabel = "WhatsApp", hourOfDay = 9, timestamp = now - 26 * 3600_000L),
            UsageEventEntity(kind = "APP_OPEN", packageName = "com.google.android.youtube", appLabel = "YouTube", hourOfDay = 9, timestamp = now - 2 * 3600_000L),
            UsageEventEntity(kind = "APP_OPEN", packageName = "com.google.android.youtube", appLabel = "YouTube", hourOfDay = 9, timestamp = now - 27 * 3600_000L)
        )
        val suggestion = UltronRoutineLearnEngine.analyzeWeeklyPatterns(events, now)
        assertNotNull(suggestion)
        assertEquals(9, suggestion?.hourOfDay)
        assertTrue(suggestion!!.message.contains("09:00"))
        assertTrue(suggestion.appLabels.contains("WhatsApp"))

        val rule = UltronRoutineLearnEngine.toAutomationRule(suggestion)
        assertEquals("OPEN_APP", rule.actionType)
        assertEquals("09:00", rule.scheduledTime)
        assertTrue(rule.parameter.contains("com.whatsapp"))

        UltronRoutineLearnEngine.savePendingSuggestion(context, suggestion)
        val loaded = UltronRoutineLearnEngine.loadPendingSuggestion(context)
        assertEquals(suggestion.id, loaded?.id)
    }

    @Test
    fun `daily journal builds snapshot and fallback paragraph`() {
        val snapshot = UltronDailyJournalEngine.buildSnapshot(
            commandsToday = listOf("torch on", "weather kolkata"),
            notesToday = listOf("Finish batch 1"),
            remindersToday = listOf("Call Mom"),
            calendarSummary = "5:00 Standup"
        )
        assertEquals(2, snapshot.commandsCount)
        assertEquals(1, snapshot.notesCount)
        assertEquals(1, snapshot.remindersCount)
        assertTrue(snapshot.rawBullets.contains("torch on"))
        assertTrue(snapshot.rawBullets.contains("5:00 Standup"))

        val paragraph = UltronDailyJournalEngine.buildFallbackParagraph(snapshot)
        assertTrue(paragraph.contains("2 command(s)"))
        assertTrue(paragraph.contains("1 note(s)"))
        assertTrue(paragraph.contains("5:00 Standup"))
    }

    @Test
    fun `smart reply suggests 3 banglish or english drafts and skips otp or spam`() {
        val banglish = UltronSmartReplyEngine.suggestReplies("Rahim", "Bhai kothay acho?")
        assertEquals(3, banglish.size)
        assertTrue(banglish.any { it.contains("rastay", ignoreCase = true) || it.contains("Basay", ignoreCase = true) })

        val english = UltronSmartReplyEngine.suggestReplies("Alex", "Are you free for a quick call?")
        assertEquals(3, english.size)
        assertTrue(english.any { it.contains("call", ignoreCase = true) || it.contains("10 minutes", ignoreCase = true) })

        assertTrue(UltronSmartReplyEngine.suggestReplies("Bank", "OTP 442211", isSensitiveOtp = true, category = "OTP_FINANCE").isEmpty())
        assertTrue(UltronSmartReplyEngine.suggestReplies("Shop", "Huge sale!", isSensitiveOtp = false, category = "PROMO_SPAM").isEmpty())
    }

    @Test
    fun `topic tracker parses Google News RSS and persists tracked topics`() {
        val xml = """
            <rss><channel>
              <item>
                <title><![CDATA[Android 17 Preview Released &amp; Tested]]></title>
                <link>https://news.google.com/articles/abc1</link>
                <pubDate>Fri, 01 Jan 2027 10:00:00 GMT</pubDate>
              </item>
              <item>
                <title>Gemini Update Rolls Out</title>
                <link>https://news.google.com/articles/abc2</link>
                <pubDate>Fri, 01 Jan 2027 11:00:00 GMT</pubDate>
              </item>
            </channel></rss>
        """.trimIndent()
        val parsed = UltronTopicTrackerEngine.parseGoogleNewsRss(xml, maxItems = 5)
        assertEquals(2, parsed.size)
        assertEquals("Android 17 Preview Released & Tested", parsed[0].title)
        assertEquals("https://news.google.com/articles/abc2", parsed[1].link)

        UltronTopicTrackerEngine.upsertTopic(context, "Android", "https://news.google.com/articles/abc1")
        val list = UltronTopicTrackerEngine.listTrackedTopics(context)
        assertEquals(1, list.size)
        assertEquals("Android", list[0].topic)

        assertTrue(UltronTopicTrackerEngine.removeTopic(context, "android"))
        assertTrue(UltronTopicTrackerEngine.listTrackedTopics(context).isEmpty())
    }

    @Test
    fun `fact check parses verdicts and round-trips encoded card`() {
        val sources = listOf(
            WebSearchResultItem("NASA Earth", "https://nasa.gov/earth", "Earth orbits the Sun."),
            WebSearchResultItem("Wikipedia", "https://en.wikipedia.org/wiki/Earth", "Third planet.")
        )
        val parsedTrue = UltronFactCheckEngine.parseVerdictOutput(
            claim = "Earth orbits the Sun",
            rawAi = "VERDICT: TRUE\nREASON: Confirmed by NASA astronomy data.",
            sources = sources
        )
        assertEquals("TRUE", parsedTrue.verdict)
        assertTrue(parsedTrue.reason.contains("NASA"))

        val parsedFalse = UltronFactCheckEngine.parseVerdictOutput(
            claim = "Moon is made of cheese",
            rawAi = "VERDICT: FALSE\nREASON: It is composed of rock and dust.",
            sources = sources
        )
        assertEquals("FALSE", parsedFalse.verdict)

        val encoded = FactCheckCardCodec.encode(parsedFalse)
        val decoded = FactCheckCardCodec.decode(encoded)
        assertEquals(FactCheckResult("Moon is made of cheese", "FALSE", "It is composed of rock and dust.", sources), decoded)
    }

    @Test
    fun `live translate parses command swaps direction cycles pairs and appends turns`() {
        assertTrue(UltronLiveTranslateEngine.parseCommand("START").getOrThrow())
        assertFalse(UltronLiveTranslateEngine.parseCommand("stop").getOrThrow())
        assertTrue(UltronLiveTranslateEngine.parseCommand("MAYBE").isFailure)

        assertEquals("bn-IN", UltronLiveTranslateEngine.ttsLocaleTag("bn"))
        assertEquals("hi-IN", UltronLiveTranslateEngine.ttsLocaleTag("hi"))
        assertEquals("en-IN", UltronLiveTranslateEngine.ttsLocaleTag("en"))

        var state = LiveTranslateState(isActive = true, langA = "bn", langB = "en", nextSpeakerIsA = true)
        state = UltronLiveTranslateEngine.appendTurn(state, "Kemon acho?", "How are you?")
        assertEquals(1, state.turns.size)
        assertEquals("bn", state.turns.first().sourceLang)
        assertEquals("en", state.turns.first().targetLang)
        assertFalse(state.nextSpeakerIsA)

        state = UltronLiveTranslateEngine.swapDirection(state)
        assertTrue(state.nextSpeakerIsA)

        state = UltronLiveTranslateEngine.cycleLanguagePair(state)
        assertEquals("hi", state.langA)
        assertEquals("en", state.langB)
    }

    @Test
    fun `action extractor recognizes all batch 1 tags`() {
        val raw = """
            Running tools.
            [[ACTION:DEEP_RESEARCH|Quantum Computing]]
            [[ACTION:JOURNAL|TODAY]]
            [[ACTION:TRACK_TOPIC|ISRO]]
            [[ACTION:FACT_CHECK|Water boils at 100C]]
            [[ACTION:LIVE_TRANSLATE|START]]
        """.trimIndent()
        val types = JarvisAiEngine.extractActions(raw).map { it.type }
        assertEquals(
            listOf("DEEP_RESEARCH", "JOURNAL", "TRACK_TOPIC", "FACT_CHECK", "LIVE_TRANSLATE"),
            types
        )
    }
}
