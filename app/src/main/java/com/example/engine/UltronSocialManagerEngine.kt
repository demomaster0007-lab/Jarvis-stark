package com.example.engine

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.data.local.SocialPostEntity
import org.json.JSONArray
import org.json.JSONObject

enum class SocialPlatform(
    val displayName: String,
    val packageName: String,
    val webComposerUrl: String
) {
    FACEBOOK("Facebook", "com.facebook.katana", "https://www.facebook.com/"),
    INSTAGRAM("Instagram", "com.instagram.android", "https://www.instagram.com/"),
    YOUTUBE("YouTube", "com.google.android.youtube", "https://studio.youtube.com/"),
    X("X", "com.twitter.android", "https://x.com/compose/post");

    companion object {
        fun fromName(raw: String?): SocialPlatform = entries.firstOrNull {
            it.name.equals(raw?.trim(), ignoreCase = true) ||
                it.displayName.equals(raw?.trim(), ignoreCase = true)
        } ?: FACEBOOK
    }
}

enum class SocialSubAction {
    GENERATE_POST,
    STATS,
    IDEAS,
    REWRITE,
    HASHTAGS,
    BIO,
    BEST_TIME,
    MARK_POSTED
}

data class SocialProfile(
    val pageName: String = "",
    val pageLink: String = "",
    val niche: String = "",
    val audience: String = "",
    val tone: String = "informative",
    val language: String = "Banglish",
    val goal: String = "reach",
    val frequency: String = "3x/week",
    val skipped: Boolean = false
) {
    val isConfigured: Boolean
        get() = pageName.isNotBlank() || niche.isNotBlank() || skipped

    val chipLabel: String
        get() {
            val left = pageName.ifBlank { "My Page" }
            val right = niche.ifBlank { "General" }
            return "Profile: $left · $right"
        }

    fun toJson(): String = JSONObject()
        .put("pageName", pageName)
        .put("pageLink", pageLink)
        .put("niche", niche)
        .put("audience", audience)
        .put("tone", tone)
        .put("language", language)
        .put("goal", goal)
        .put("frequency", frequency)
        .put("skipped", skipped)
        .toString()

    companion object {
        fun fromJson(raw: String): SocialProfile {
            if (raw.isBlank()) return SocialProfile()
            return runCatching {
                val obj = JSONObject(raw)
                SocialProfile(
                    pageName = obj.optString("pageName", ""),
                    pageLink = obj.optString("pageLink", ""),
                    niche = obj.optString("niche", ""),
                    audience = obj.optString("audience", ""),
                    tone = obj.optString("tone", "informative"),
                    language = obj.optString("language", "Banglish"),
                    goal = obj.optString("goal", "reach"),
                    frequency = obj.optString("frequency", "3x/week"),
                    skipped = obj.optBoolean("skipped", false)
                )
            }.getOrDefault(SocialProfile())
        }
    }
}

data class SocialIntentMatch(
    val platform: SocialPlatform,
    val subAction: SocialSubAction,
    val goal: String,
    val topic: String,
    val language: String
)

data class SocialPostOption(
    val id: Int,
    val hook: String,
    val caption: String,
    val cta: String,
    val hashtags: List<String>,
    val imageIdea: String,
    val bestTime: String,
    val language: String,
    val viralScore: Int,
    val viralReason: String
) {
    val fullCaptionText: String
        get() = buildString {
            append(hook.trim())
            if (caption.isNotBlank()) {
                append("\n\n")
                append(caption.trim())
            }
            if (cta.isNotBlank()) {
                append("\n\n")
                append(cta.trim())
            }
            if (hashtags.isNotEmpty()) {
                append("\n\n")
                append(hashtags.joinToString(" ") { if (it.startsWith("#")) it else "#$it" })
            }
        }
}

data class SocialResearchSummary(
    val trendingBullet: String,
    val historyBullet: String,
    val avoidBullet: String,
    val isOffline: Boolean
)

data class SocialSessionState(
    val active: Boolean = false,
    val platform: SocialPlatform = SocialPlatform.FACEBOOK,
    val topic: String = "",
    val goal: String = "reach",
    val research: SocialResearchSummary? = null,
    val options: List<SocialPostOption> = emptyList(),
    val isLoading: Boolean = false,
    val awaitingProfile: Boolean = false,
    val pendingUserPrompt: String = ""
)

data class SocialPostingFlowState(
    val active: Boolean = false,
    val platform: SocialPlatform = SocialPlatform.FACEBOOK,
    val postOption: SocialPostOption? = null,
    val savedPostId: Long? = null,
    val currentStepIndex: Int = 2, // 0=copied, 1=opened, 2=paste, 3=media, 4=tap Post
    val completedSteps: Set<Int> = setOf(0, 1),
    val awaitingPostLink: Boolean = false
)

data class SocialAnalyticsSummary(
    val totalPosts: Int,
    val totalReach: Int,
    val totalLikes: Int,
    val avgReach: Int,
    val bestHashtag: String,
    val bestPostingTime: String,
    val nextPostSuggestion: String
)

object UltronSocialManagerEngine {

    private val platformKeywords: List<Pair<SocialPlatform, List<String>>> = listOf(
        SocialPlatform.INSTAGRAM to listOf("instagram", "insta", "reel", "reels"),
        SocialPlatform.YOUTUBE to listOf("youtube", "yt", "shorts", "youtube title"),
        SocialPlatform.X to listOf("twitter", "x post", "tweet", "on x"),
        SocialPlatform.FACEBOOK to listOf("facebook", "fb", "meta page", "page")
    )

    private val generalSocialTriggers = listOf(
        "facebook post", "viral post", "post koro", "reach baro", "reach bare",
        "instagram e dao", "caption likho", "reel banao", "youtube title",
        "twitter/x post", "x post", "hashtag", "bio likho", "best time bolo",
        "best time to post", "next post er idea", "purono post abar",
        "page er stats", "post kore diyechi", "social post", "viral caption",
        "post korbo", "post ready", "post likho", "caption banao", "hashtag banao"
    )

    fun detectSocialIntent(rawInput: String): SocialIntentMatch? {
        val text = rawInput.trim()
        if (text.isBlank()) return null
        val lower = text.lowercase()

        // Mark-posted confirmation
        if ("post kore diyechi" in lower || "post done" in lower || "posted it" in lower || "ami post kore" in lower) {
            val platform = detectPlatform(lower)
            return SocialIntentMatch(
                platform = platform,
                subAction = SocialSubAction.MARK_POSTED,
                goal = "reach",
                topic = "",
                language = detectLanguageHint(text)
            )
        }

        val matchesGeneralTrigger = generalSocialTriggers.any { it in lower }
        val mentionsPlatformAndAction = platformKeywords.any { (_, kws) -> kws.any { it in lower } } &&
            listOf("post", "caption", "viral", "reach", "reel", "title", "hashtag", "bio", "stats", "idea", "likho", "banao").any { it in lower }

        if (!matchesGeneralTrigger && !mentionsPlatformAndAction) return null

        val platform = detectPlatform(lower)
        val subAction = when {
            "stats" in lower || "analytics" in lower || "performance" in lower -> SocialSubAction.STATS
            "next post" in lower || "idea dao" in lower || "post idea" in lower || "ideas" in lower -> SocialSubAction.IDEAS
            "purono post" in lower || "rewrite" in lower || "abar likho" in lower || "repost" in lower -> SocialSubAction.REWRITE
            "hashtag" in lower -> SocialSubAction.HASHTAGS
            "bio" in lower -> SocialSubAction.BIO
            "best time" in lower || "kokhon post" in lower -> SocialSubAction.BEST_TIME
            else -> SocialSubAction.GENERATE_POST
        }

        val goal = when {
            "sale" in lower || "sell" in lower || "bikri" in lower -> "sales"
            "follower" in lower || "subscribe" in lower -> "followers"
            "like" in lower -> "likes"
            "comment" in lower || "engagement" in lower -> "engagement"
            else -> "reach"
        }

        val topic = extractTopic(text, subAction)
        return SocialIntentMatch(
            platform = platform,
            subAction = subAction,
            goal = goal,
            topic = topic,
            language = detectLanguageHint(text)
        )
    }

    private fun detectPlatform(lower: String): SocialPlatform {
        for ((platform, words) in platformKeywords) {
            if (words.any { it in lower }) return platform
        }
        return SocialPlatform.FACEBOOK
    }

    private fun detectLanguageHint(text: String): String = when {
        text.any { it in '\u0980'..'\u09FF' } -> "Bangla"
        text.any { it in '\u0900'..'\u097F' } -> "Hindi"
        listOf("koro", "dao", "amar", "likho", "banao", "bare", "baro", "diyechi", "ekta", "bhalo").any {
            it in text.lowercase()
        } -> "Banglish"
        else -> "English"
    }

    private fun extractTopic(raw: String, subAction: SocialSubAction): String {
        val cleaned = raw
            .replace(Regex("(?i)(hashtag\\s+banao|hashtag\\s+for|bio\\s+likho|facebook-?e\\s+giye|instagram-?e\\s+dao|post\\s+koro|caption\\s+likho)"), "")
            .replace(Regex("(?i)(ekta|bhalo|viral|post|caption|jate|amar|reach|bare|baro|for|about|on)"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return if (cleaned.length >= 3 && subAction in setOf(SocialSubAction.HASHTAGS, SocialSubAction.GENERATE_POST)) {
            cleaned.take(60)
        } else {
            ""
        }
    }

    fun buildBrandProfilePromptQuestions(): String = buildString {
        appendLine("Prothome tomar Brand Profile set kori (skip korte chaile 'skip' likho):")
        appendLine("1. Page / Account name ar link (FB/IG/YT/X)?")
        appendLine("2. Niche / topic (page ta ki niye)?")
        appendLine("3. Target audience (kader kache pouchate chao)?")
        appendLine("4. Tone (funny / serious / motivational / informative) ar language (Bangla / Banglish / English / Hindi)?")
        append("5. Posting goal (reach / sales / followers) ar frequency (daily / 3x week)?")
    }

    fun parseSocialProfileReply(reply: String, existing: SocialProfile): SocialProfile {
        val trimmed = reply.trim()
        if (trimmed.equals("skip", ignoreCase = true) || trimmed.equals("pore", ignoreCase = true)) {
            return existing.copy(skipped = true)
        }
        val lines = trimmed.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
        val numbered = mutableMapOf<Int, String>()
        for (line in lines) {
            val match = Regex("^([1-5])[).:\\-\\s]+(.+)$").find(line)
            if (match != null) {
                numbered[match.groupValues[1].toInt()] = match.groupValues[2].trim()
            }
        }
        val p1 = numbered[1] ?: lines.getOrNull(0).orEmpty()
        val p2 = numbered[2] ?: lines.getOrNull(1).orEmpty()
        val p3 = numbered[3] ?: lines.getOrNull(2).orEmpty()
        val p4 = numbered[4] ?: lines.getOrNull(3).orEmpty()
        val p5 = numbered[5] ?: lines.getOrNull(4).orEmpty()

        val extractedLink = Regex("https?://\\S+").find(p1)?.value.orEmpty()
        val cleanedName = p1.replace(extractedLink, "").trim().trim(',', '-', '·')

        val lower4 = p4.lowercase()
        val detectedTone = listOf("funny", "serious", "motivational", "informative")
            .firstOrNull { it in lower4 } ?: existing.tone
        val detectedLang = listOf("banglish", "bangla", "hindi", "english")
            .firstOrNull { it in lower4 }?.replaceFirstChar { it.uppercase() } ?: existing.language

        val lower5 = p5.lowercase()
        val detectedGoal = listOf("sales", "followers", "likes", "engagement", "reach")
            .firstOrNull { it in lower5 } ?: existing.goal

        return SocialProfile(
            pageName = cleanedName.ifBlank { existing.pageName },
            pageLink = extractedLink.ifBlank { existing.pageLink },
            niche = p2.ifBlank { if (lines.size == 1) trimmed.take(40) else existing.niche },
            audience = p3.ifBlank { existing.audience },
            tone = detectedTone,
            language = detectedLang,
            goal = detectedGoal,
            frequency = p5.ifBlank { existing.frequency },
            skipped = false
        )
    }

    fun buildWebResearchQueries(niche: String, platform: SocialPlatform): List<String> {
        val cleanNiche = niche.ifBlank { "tech tips" }
        return listOf(
            "$cleanNiche viral ${platform.displayName.lowercase()} post 2027",
            "$cleanNiche trending hashtags ${platform.displayName.lowercase()}",
            "$cleanNiche best time to post ${platform.displayName.lowercase()}"
        )
    }

    fun summarizeResearch(
        webSnippets: List<String>,
        pastPosts: List<SocialPostEntity>,
        platform: SocialPlatform,
        isOffline: Boolean
    ): SocialResearchSummary {
        val topPast = pastPosts.maxByOrNull { it.reach + it.likes * 3 + it.shares * 5 }
        val historyLine = if (topPast != null && (topPast.reach > 0 || topPast.likes > 0)) {
            "Past best (${topPast.platform}): \"${topPast.hook.take(48)}\" — ${topPast.reach} reach, ${topPast.likes} likes."
        } else {
            "No engagement history saved yet — log stats after posting to train Ultron."
        }

        val trendingLine = if (isOffline || webSnippets.isEmpty()) {
            "Offline/limited web — using profile & proven short-hook ${platform.displayName} formulas."
        } else {
            "Trending now: ${webSnippets.first().take(120)}"
        }

        val avoidLine = "Avoid wall-of-text intros, clickbait with no payoff, and more than 12 generic hashtags."
        return SocialResearchSummary(
            trendingBullet = trendingLine,
            historyBullet = historyLine,
            avoidBullet = avoidLine,
            isOffline = isOffline
        )
    }

    fun parsePostOptionsJson(
        rawText: String,
        fallbackOptions: List<SocialPostOption>
    ): List<SocialPostOption> {
        val jsonStart = rawText.indexOf('[')
        val jsonEnd = rawText.lastIndexOf(']')
        if (jsonStart < 0 || jsonEnd <= jsonStart) return fallbackOptions
        return runCatching {
            val arr = JSONArray(rawText.substring(jsonStart, jsonEnd + 1))
            val parsed = mutableListOf<SocialPostOption>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val tags = mutableListOf<String>()
                val tagsArr = obj.optJSONArray("hashtags")
                if (tagsArr != null) {
                    for (j in 0 until tagsArr.length()) {
                        val t = tagsArr.optString(j).trim()
                        if (t.isNotEmpty()) tags.add(if (t.startsWith("#")) t else "#$t")
                    }
                } else {
                    obj.optString("hashtags", "")
                        .split(Regex("[\\s,]+"))
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .forEach { tags.add(if (it.startsWith("#")) it else "#$it") }
                }
                val hook = obj.optString("hook", "").trim()
                val caption = obj.optString("caption", "").trim()
                if (hook.isNotBlank() && caption.isNotBlank()) {
                    parsed.add(
                        SocialPostOption(
                            id = i + 1,
                            hook = hook,
                            caption = caption,
                            cta = obj.optString("cta", "Comment koro ar share koro!").trim(),
                            hashtags = tags.take(12),
                            imageIdea = obj.optString("imageIdea", "Clean high-contrast vertical visual matching the hook").trim(),
                            bestTime = obj.optString("bestTime", "7:30 PM – 9:30 PM").trim(),
                            language = obj.optString("language", "Banglish").trim(),
                            viralScore = obj.optInt("viralScore", 78).coerceIn(0, 100),
                            viralReason = obj.optString("viralReason", "Strong scroll-stopping hook and clear CTA.").trim()
                        )
                    )
                }
            }
            if (parsed.size >= 3) parsed.take(3) else (parsed + fallbackOptions).take(3)
        }.getOrDefault(fallbackOptions)
    }

    fun generateFallbackPostOptions(
        profile: SocialProfile,
        platform: SocialPlatform,
        topic: String,
        goal: String
    ): List<SocialPostOption> {
        val niche = topic.ifBlank { profile.niche.ifBlank { "useful tips" } }
        val lang = profile.language.ifBlank { "Banglish" }
        val baseTags = listOf(
            "#${niche.replace(Regex("[^a-zA-Z0-9]"), "").ifBlank { "Tips" }}",
            "#${platform.displayName}Growth",
            "#ViralPost",
            "#TrendingNow",
            "#ContentCreator",
            "#DailyTips",
            "#MustWatch",
            "#ExploreMore",
            "#ShareThis"
        )
        return listOf(
            SocialPostOption(
                id = 1,
                hook = if (lang.equals("English", true)) "Most people get $niche completely wrong — here's the quick fix." else "90% manush $niche e ei ekta bhul kore — aj thik kore nin!",
                caption = if (lang.equals("English", true)) {
                    "Keep it simple and repeatable.\nPick one habit today and test it for 7 days.\nThe difference in $goal shows up faster than you think.\nSave this so you don't forget tomorrow."
                } else {
                    "Boro kichu korar dorkar nei, ekta chhoto step-e change ashe.\nAj theke shudhu 1 ta rule follow korun.\n7 diner moddhei $goal ar result nijei dekhte paben.\nPost ta save kore rakhun pore kaje lagbe."
                },
                cta = if (lang.equals("English", true)) "Comment 'YES' if you want part 2 & share with a friend!" else "Part 2 chaile comment-e 'YES' likhun ar share korun!",
                hashtags = baseTags,
                imageIdea = "Split comparison graphic: 'Common Mistake' vs 'Smart Way' with bold headline",
                bestTime = "7:30 PM – 9:30 PM",
                language = lang,
                viralScore = 88,
                viralReason = "Curiosity gap + relatable mistake hook drives high saves and comments."
            ),
            SocialPostOption(
                id = 2,
                hook = if (lang.equals("English", true)) "3 honest truths about $niche nobody tells beginners:" else "$niche niye 3 ta sotti kotha ja keu age bole na:",
                caption = if (lang.equals("English", true)) {
                    "1. Consistency beats perfection every week.\n2. Simple value gets shared more than fancy edits.\n3. Talking directly to your audience builds instant trust.\nStart small today."
                } else {
                    "1. Perfect hote hobe na, regular thaka beshi important.\n2. Heavy edit er cheye real value beshi share hoy.\n3. Sothik audience er kotha bollei trust toiri hoy.\nAjkei shuru korun!"
                },
                cta = if (lang.equals("English", true)) "Which point hit hardest? Drop 1, 2, or 3 below!" else "Konta sobcheye bhalo laglo? Comment-e 1, 2, ba 3 likhun!",
                hashtags = baseTags + "#HonestTips",
                imageIdea = "Clean 3-point carousel card or bold portrait caption photo",
                bestTime = "12:30 PM – 2:00 PM",
                language = lang,
                viralScore = 84,
                viralReason = "Numbered list triggers easy comments (1/2/3), boosting algorithmic reach."
            ),
            SocialPostOption(
                id = 3,
                hook = if (lang.equals("English", true)) "Stop scrolling for 10 seconds — this $niche tip saved hours." else "10 second thamun — $niche er ei shortcut ta shomoy bachabe!",
                caption = if (lang.equals("English", true)) {
                    "Instead of guessing every day, keep a simple repeatable checklist.\nYour energy goes to creating better work instead of starting from zero.\nTag someone who needs this today."
                } else {
                    "Protidin notun kore bhabar cheye ekta ready checklist rakhun.\nShomoy o bachbe, quality o double hobe.\nJader eta kaje lagbe tader tag kore din!"
                },
                cta = if (lang.equals("English", true)) "Follow for daily practical tips & share this post!" else "Daily useful tips pete follow korun ar post ta share korun!",
                hashtags = baseTags + "#SmartHabits",
                imageIdea = "Short 15s vertical video/reel showing the tip step by step",
                bestTime = "8:00 PM – 10:00 PM",
                language = lang,
                viralScore = 81,
                viralReason = "Direct pattern-interrupt hook encourages tags and shares."
            )
        )
    }

    fun calculateAnalytics(posts: List<SocialPostEntity>): SocialAnalyticsSummary {
        if (posts.isEmpty()) {
            return SocialAnalyticsSummary(
                totalPosts = 0,
                totalReach = 0,
                totalLikes = 0,
                avgReach = 0,
                bestHashtag = "No data yet",
                bestPostingTime = "7:30 PM – 9:30 PM",
                nextPostSuggestion = "Create your first viral post with a curiosity hook!"
            )
        }
        val totalReach = posts.sumOf { it.reach }
        val totalLikes = posts.sumOf { it.likes }
        val avgReach = totalReach / posts.size.coerceAtLeast(1)

        val tagScores = mutableMapOf<String, MutableList<Int>>()
        val timeScores = mutableMapOf<String, MutableList<Int>>()
        for (post in posts) {
            val score = post.reach + post.likes * 3 + post.shares * 5
            post.hashtags.split(Regex("[\\s,]+"))
                .map { it.trim() }
                .filter { it.startsWith("#") && it.length > 2 }
                .forEach { tag -> tagScores.getOrPut(tag) { mutableListOf() }.add(score) }
            if (post.bestTime.isNotBlank()) {
                timeScores.getOrPut(post.bestTime) { mutableListOf() }.add(score)
            }
        }
        val bestTag = tagScores.maxByOrNull { (_, vals) -> vals.average() }?.key ?: "#ViralPost"
        val bestTime = timeScores.maxByOrNull { (_, vals) -> vals.average() }?.key ?: "7:30 PM – 9:30 PM"
        val topTopic = posts.maxByOrNull { it.reach + it.likes * 3 }?.topic?.ifBlank { posts.first().hook.take(36) }
            ?: "trending tips"
        val suggestion = "Double down on \"$topTopic\" with a 3-point carousel or short Reel around $bestTime using $bestTag."
        return SocialAnalyticsSummary(
            totalPosts = posts.size,
            totalReach = totalReach,
            totalLikes = totalLikes,
            avgReach = avgReach,
            bestHashtag = bestTag,
            bestPostingTime = bestTime,
            nextPostSuggestion = suggestion
        )
    }

    fun stepVoicePrompt(stepIndex: Int, platform: SocialPlatform, language: String): String {
        val isBangla = language.contains("bangla", true) || language.contains("banglish", true)
        val isHindi = language.contains("hindi", true)
        return when (stepIndex.coerceIn(0, 4)) {
            0 -> when {
                isBangla -> "Caption clipboard-e copy hoye geche."
                isHindi -> "Caption clipboard mein copy ho gaya hai."
                else -> "Caption has been copied to your clipboard."
            }
            1 -> when {
                isBangla -> "${platform.displayName} khule dewa hoyeche."
                isHindi -> "${platform.displayName} khol diya gaya hai."
                else -> "${platform.displayName} is now open."
            }
            2 -> when {
                isBangla -> "Ekhon ${platform.displayName} composer-e caption ta paste korun."
                isHindi -> "Ab ${platform.displayName} composer mein caption paste kijiye."
                else -> "Now paste the copied caption into the ${platform.displayName} composer."
            }
            3 -> when {
                isBangla -> "Ekhon post er jonno bhalo ekta image ba video select korun."
                isHindi -> "Ab post ke liye acchi image ya video chuniye."
                else -> "Now choose an eye-catching image or video for this post."
            }
            else -> when {
                isBangla -> "Sob ready hole nijei Post button tap korun. Post hole bolben 'post kore diyechi'."
                isHindi -> "Sab ready ho to khud Post button dabaiye. Ho jaye to batayein."
                else -> "When ready, tap Post yourself. Say 'post kore diyechi' once it is published."
            }
        }
    }

    /** Play-policy & Meta-compliant share / web composer launcher. Never auto-taps or auto-posts. */
    fun launchPlatformShare(context: Context, platform: SocialPlatform, captionText: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, captionText)
            setPackage(platform.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launchedApp = runCatching {
            context.startActivity(sendIntent)
            true
        }.getOrDefault(false)

        if (!launchedApp) {
            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(platform.webComposerUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(webIntent) }
                .onFailure {
                    Toast.makeText(context, "${platform.displayName} app/browser unavailable", Toast.LENGTH_SHORT).show()
                }
        }
    }

    val CHECKLIST_STEPS = listOf(
        "Caption copied",
        "Platform opened",
        "Paste the caption",
        "Pick the image / video",
        "Tap Post yourself"
    )
}
