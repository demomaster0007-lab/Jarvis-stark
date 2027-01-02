package com.example

import com.example.data.local.SocialPostEntity
import com.example.engine.JarvisTools
import com.example.engine.SocialPlatform
import com.example.engine.SocialProfile
import com.example.engine.SocialSubAction
import com.example.engine.UltronQuickToolsEngine
import com.example.engine.UltronSocialManagerEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class UltronSocialAndQuickToolsTest {

    @Test
    fun `social intent detects banglish english and hindi commands accurately`() {
        val fb = UltronSocialManagerEngine.detectSocialIntent("Facebook-e giye ekta bhalo viral post koro jate amar reach bare")
        assertNotNull(fb)
        assertEquals(SocialPlatform.FACEBOOK, fb?.platform)
        assertEquals(SocialSubAction.GENERATE_POST, fb?.subAction)
        assertEquals("reach", fb?.goal)

        val ig = UltronSocialManagerEngine.detectSocialIntent("instagram e dao reel banao")
        assertEquals(SocialPlatform.INSTAGRAM, ig?.platform)

        val yt = UltronSocialManagerEngine.detectSocialIntent("youtube title ideas dao")
        assertEquals(SocialPlatform.YOUTUBE, yt?.platform)
        assertEquals(SocialSubAction.IDEAS, yt?.subAction)

        val x = UltronSocialManagerEngine.detectSocialIntent("twitter x post likho")
        assertEquals(SocialPlatform.X, x?.platform)

        val stats = UltronSocialManagerEngine.detectSocialIntent("amar page er stats bolo")
        assertEquals(SocialSubAction.STATS, stats?.subAction)

        val tags = UltronSocialManagerEngine.detectSocialIntent("hashtag banao android tips")
        assertEquals(SocialSubAction.HASHTAGS, tags?.subAction)

        val bio = UltronSocialManagerEngine.detectSocialIntent("bio likho instagram")
        assertEquals(SocialSubAction.BIO, bio?.subAction)

        val time = UltronSocialManagerEngine.detectSocialIntent("best time bolo")
        assertEquals(SocialSubAction.BEST_TIME, time?.subAction)

        val done = UltronSocialManagerEngine.detectSocialIntent("post kore diyechi")
        assertEquals(SocialSubAction.MARK_POSTED, done?.subAction)

        assertNull(UltronSocialManagerEngine.detectSocialIntent("set alarm for 7 am"))
    }

    @Test
    fun `brand profile parses numbered replies, supports skip, and round trips json`() {
        val reply = """
            1. TechWithRahul https://facebook.com/techwithrahul
            2. Android tips
            3. Bangla phone users
            4. informative Banglish
            5. reach daily
        """.trimIndent()
        val parsed = UltronSocialManagerEngine.parseSocialProfileReply(reply, SocialProfile())
        assertTrue(parsed.isConfigured)
        assertEquals("TechWithRahul", parsed.pageName)
        assertEquals("https://facebook.com/techwithrahul", parsed.pageLink)
        assertEquals("Android tips", parsed.niche)
        assertEquals("Banglish", parsed.language)
        assertEquals("reach", parsed.goal)

        val roundTrip = SocialProfile.fromJson(parsed.toJson())
        assertEquals(parsed, roundTrip)

        val skipped = UltronSocialManagerEngine.parseSocialProfileReply("skip", SocialProfile())
        assertTrue(skipped.skipped)
        assertTrue(skipped.isConfigured)
    }

    @Test
    fun `social post generation fallback and json parsing always yield 3 rich cards`() {
        val profile = SocialProfile(pageName = "UltronTips", niche = "Android", language = "Banglish", tone = "informative")
        val fallback = UltronSocialManagerEngine.generateFallbackPostOptions(profile, SocialPlatform.FACEBOOK, "battery life", "reach")
        assertEquals(3, fallback.size)
        fallback.forEach { opt ->
            assertTrue(opt.hook.isNotBlank())
            assertTrue(opt.caption.isNotBlank())
            assertTrue(opt.cta.isNotBlank())
            assertTrue("Expected >= 8 hashtags, got ${opt.hashtags.size}", opt.hashtags.size >= 8)
            assertTrue(opt.viralScore in 0..100)
        }

        val malformed = UltronSocialManagerEngine.parsePostOptionsJson("not json", fallback)
        assertEquals(3, malformed.size)

        val queries = UltronSocialManagerEngine.buildWebResearchQueries("Android", SocialPlatform.FACEBOOK)
        assertEquals(3, queries.size)
        assertTrue(queries[0].contains("2027"))
    }

    @Test
    fun `social analytics picks best hashtag, best time, and multilingual voice steps`() {
        val posts = listOf(
            SocialPostEntity(id = 1, platform = "FACEBOOK", hook = "Tip A", hashtags = "#Android #Reach", bestTime = "7:30 PM – 9:30 PM", reach = 1200, likes = 80, shares = 20),
            SocialPostEntity(id = 2, platform = "FACEBOOK", hook = "Tip B", hashtags = "#Tech #Tips", bestTime = "12:30 PM – 2:00 PM", reach = 300, likes = 15, shares = 2)
        )
        val analytics = UltronSocialManagerEngine.calculateAnalytics(posts)
        assertEquals(2, analytics.totalPosts)
        assertEquals(1500, analytics.totalReach)
        assertEquals(750, analytics.avgReach)
        assertEquals("#Android", analytics.bestHashtag)
        assertEquals("7:30 PM – 9:30 PM", analytics.bestPostingTime)

        val bnStep = UltronSocialManagerEngine.stepVoicePrompt(2, SocialPlatform.FACEBOOK, "Banglish")
        assertTrue(bnStep.contains("paste", ignoreCase = true))
        val hiStep = UltronSocialManagerEngine.stepVoicePrompt(3, SocialPlatform.INSTAGRAM, "Hindi")
        assertTrue(hiStep.contains("image", ignoreCase = true))
        val enStep = UltronSocialManagerEngine.stepVoicePrompt(4, SocialPlatform.YOUTUBE, "English")
        assertTrue(enStep.contains("Post", ignoreCase = true))
    }

    @Test
    fun `interrupt words and quick tools engine helpers behave correctly`() {
        assertTrue(JarvisTools.isInterruptWord("stop", "stop,chup,bas"))
        assertTrue(JarvisTools.isInterruptWord("chup", "stop,chup,bas"))
        assertTrue(JarvisTools.isInterruptWord("bas karo", "stop,chup,bas"))
        assertFalse(JarvisTools.isInterruptWord("please tell me how to stop procrastinating today", "stop,chup,bas"))

        assertEquals(20, UltronQuickToolsEngine.PROMPT_LIBRARY.size)

        val pw = UltronQuickToolsEngine.generatePassword(length = 20, includeUppercase = true, includeDigits = true, includeSymbols = true)
        assertEquals(20, pw.length)
        assertEquals("VERY STRONG", UltronQuickToolsEngine.passwordStrengthLabel(pw))

        assertEquals("25:00", UltronQuickToolsEngine.formatTimerClock(1500))
        assertEquals("00:09", UltronQuickToolsEngine.formatTimerClock(9))

        assertEquals("INHALE" to 4, UltronQuickToolsEngine.breathingPhaseForSecond(0))
        assertEquals("HOLD" to 4, UltronQuickToolsEngine.breathingPhaseForSecond(4))
        assertEquals("EXHALE" to 4, UltronQuickToolsEngine.breathingPhaseForSecond(8))
        assertEquals("HOLD" to 4, UltronQuickToolsEngine.breathingPhaseForSecond(12))

        val (nightPitch, nightVol) = UltronQuickToolsEngine.voiceProfileDefaults("NIGHT")
        assertTrue(nightVol < 0.5f && nightPitch < 0.94f)
    }
}
