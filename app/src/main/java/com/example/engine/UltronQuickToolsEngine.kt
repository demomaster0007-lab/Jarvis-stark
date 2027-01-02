package com.example.engine

import java.security.SecureRandom

data class PromptTemplateItem(
    val id: Int,
    val title: String,
    val category: String,
    val prompt: String
)

object UltronQuickToolsEngine {

    private val secureRandom = SecureRandom()

    val PROMPT_LIBRARY: List<PromptTemplateItem> = listOf(
        PromptTemplateItem(1, "Viral FB Hook", "Social", "Write 5 scroll-stopping hooks in Banglish for a Facebook post about:"),
        PromptTemplateItem(2, "Instagram Reel Script", "Social", "Write a 30-second Instagram Reel script with hook, value, and CTA about:"),
        PromptTemplateItem(3, "YouTube Title Ideas", "Social", "Give 7 high-CTR YouTube titles and thumbnail text ideas for:"),
        PromptTemplateItem(4, "5-Bullet Summary", "Study", "Summarize the following text into exactly 5 clear bullet points:"),
        PromptTemplateItem(5, "Explain Like I'm 12", "Study", "Explain this topic in very simple words with one real-life example:"),
        PromptTemplateItem(6, "Exam Quiz Maker", "Study", "Create 5 multiple-choice questions with answers about:"),
        PromptTemplateItem(7, "Polite Email Reply", "Work", "Write a polite, concise professional email replying to:"),
        PromptTemplateItem(8, "Meeting Agenda", "Work", "Create a crisp 30-minute meeting agenda for:"),
        PromptTemplateItem(9, "Daily Action Plan", "Work", "Turn these tasks into a prioritized time-blocked plan for today:"),
        PromptTemplateItem(10, "Code Debugger", "Tech", "Find the bug and show the fixed code with a one-line explanation:"),
        PromptTemplateItem(11, "Commit Message", "Tech", "Write a crisp conventional commit message for these changes:"),
        PromptTemplateItem(12, "Resume Bullet Upgrade", "Career", "Rewrite this resume bullet to be impact-focused with metrics:"),
        PromptTemplateItem(13, "Interview Prep", "Career", "Ask me 5 interview questions with strong sample answers for:"),
        PromptTemplateItem(14, "Translate to Natural Bangla", "Language", "Translate this into natural conversational Bangla:"),
        PromptTemplateItem(15, "Translate to Crisp English", "Language", "Translate this into natural, clear English:"),
        PromptTemplateItem(16, "Quick Recipe Finder", "Life", "Give me an easy 20-minute recipe with ingredients and steps for:"),
        PromptTemplateItem(17, "Workout Split", "Health", "Build a simple 30-minute home workout plan focused on:"),
        PromptTemplateItem(18, "Budget Trim Ideas", "Finance", "Suggest 5 practical ways to cut monthly spending on:"),
        PromptTemplateItem(19, "Gift Ideas", "Life", "Suggest 5 thoughtful budget-friendly gift ideas for:"),
        PromptTemplateItem(20, "Pros & Cons Check", "Decision", "List the top 3 pros, 3 cons, and one smart recommendation for:")
    )

    fun generatePassword(
        length: Int = 16,
        includeUppercase: Boolean = true,
        includeDigits: Boolean = true,
        includeSymbols: Boolean = true
    ): String {
        val safeLen = length.coerceIn(6, 64)
        val lower = "abcdefghijklmnopqrstuvwxyz"
        val upper = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
        val digits = "0123456789"
        val symbols = "!@#\$%&*_-+=?"

        val pool = buildString {
            append(lower)
            if (includeUppercase) append(upper)
            if (includeDigits) append(digits)
            if (includeSymbols) append(symbols)
        }

        val chars = mutableListOf<Char>()
        chars.add(lower[secureRandom.nextInt(lower.length)])
        if (includeUppercase) chars.add(upper[secureRandom.nextInt(upper.length)])
        if (includeDigits) chars.add(digits[secureRandom.nextInt(digits.length)])
        if (includeSymbols) chars.add(symbols[secureRandom.nextInt(symbols.length)])

        while (chars.size < safeLen) {
            chars.add(pool[secureRandom.nextInt(pool.length)])
        }

        // Fisher-Yates shuffle using SecureRandom
        for (i in chars.lastIndex downTo 1) {
            val j = secureRandom.nextInt(i + 1)
            val tmp = chars[i]
            chars[i] = chars[j]
            chars[j] = tmp
        }
        return chars.joinToString("")
    }

    fun passwordStrengthLabel(password: String): String {
        var score = 0
        if (password.length >= 12) score++
        if (password.length >= 16) score++
        if (password.any { it.isUpperCase() } && password.any { it.isLowerCase() }) score++
        if (password.any { it.isDigit() }) score++
        if (password.any { !it.isLetterOrDigit() }) score++
        return when {
            score >= 5 -> "VERY STRONG"
            score >= 3 -> "STRONG"
            score >= 2 -> "MODERATE"
            else -> "WEAK"
        }
    }

    /** Formats mm:ss for Pomodoro / breathing timers. */
    fun formatTimerClock(remainingSeconds: Int): String {
        val safe = remainingSeconds.coerceAtLeast(0)
        val m = safe / 60
        val s = safe % 60
        return "%02d:%02d".format(m, s)
    }

    /** 4-4-4-4 box breathing phase label and countdown seconds inside current 16s cycle. */
    fun breathingPhaseForSecond(elapsedSeconds: Int): Pair<String, Int> {
        val cycleSec = elapsedSeconds.coerceAtLeast(0) % 16
        val remaining = 4 - (cycleSec % 4)
        val phase = when (cycleSec / 4) {
            0 -> "INHALE"
            1 -> "HOLD"
            2 -> "EXHALE"
            else -> "HOLD"
        }
        return phase to remaining
    }

    /** Resolves TTS pitch/volume preset values for HOME / OFFICE / NIGHT profiles. */
    fun voiceProfileDefaults(preset: String): Pair<Float, Float> = when (preset.uppercase()) {
        "OFFICE" -> 0.96f to 0.55f
        "NIGHT" -> 0.88f to 0.35f
        else -> 0.94f to 1.0f // HOME
    }
}
