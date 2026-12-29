package com.example.engine

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class UltronAgentRole(
    val displayName: String,
    val code: String,
    val specialtyPrompt: String
) {
    MAIN(
        displayName = "Main ULTRON Core",
        code = "MAIN",
        specialtyPrompt = "Coordinate multi-domain user requests, synthesize specialist reasoning, and keep executive tone."
    ),
    RESEARCH(
        displayName = "Research Agent",
        code = "RESEARCH",
        specialtyPrompt = "Prioritize factual verification, structured comparisons, concise citations, and clear analytical breakdowns."
    ),
    CODING(
        displayName = "Coding & Architect Agent",
        code = "CODING",
        specialtyPrompt = "Provide production-grade Kotlin, Python, JS, or Gradle solutions, root-cause stacktrace debugging, and clean diffs."
    ),
    FILE(
        displayName = "File Intelligence Agent",
        code = "FILE",
        specialtyPrompt = "Assist with natural-language file discovery, duplicate cleanup, document organization, and PDF/text summarization."
    ),
    AUTOMATION(
        displayName = "Android Automation Agent",
        code = "AUTOMATION",
        specialtyPrompt = "Break device tasks into safe ordered Android actions (apps, settings, timers, alarms, media keys, clipboard) and emit action tags."
    ),
    VOICE(
        displayName = "Voice Conversational Agent",
        code = "VOICE",
        specialtyPrompt = "Optimize responses for crisp spoken clarity without markdown symbols or code blocks unless asked."
    ),
    VISION(
        displayName = "Vision & OCR Agent",
        code = "VISION",
        specialtyPrompt = "Analyze visual scenes, screenshots, UI hierarchies, and OCR text with spatial accuracy."
    ),
    SECURITY(
        displayName = "Security & Shield Agent",
        code = "SECURITY",
        specialtyPrompt = "Audit permissions, detect phishing/scam links, protect OTPs, and enforce confirmation before sensitive actions."
    ),
    PRODUCTIVITY(
        displayName = "Productivity & Planner Agent",
        code = "PRODUCTIVITY",
        specialtyPrompt = "Organize tasks by priority, deadlines, reminders, calendar events, and daily focus briefings."
    )
}

data class AiUsageMetrics(
    val totalRequests: Int = 0,
    val failedRequests: Int = 0,
    val promptTokens: Long = 0L,
    val outputTokens: Long = 0L,
    val lastLatencyMs: Long = 0L,
    val totalLatencyMs: Long = 0L,
    val lastModelUsed: String = JarvisAiEngine.MODEL_HYDROGEN,
    val lastAgentUsed: UltronAgentRole = UltronAgentRole.MAIN
) {
    val avgLatencyMs: Long
        get() = if (totalRequests > 0) totalLatencyMs / totalRequests else 0L
}

data class AutonomousPlanStep(
    val order: Int,
    val agent: UltronAgentRole,
    val title: String,
    val actionType: String,
    val payload: String
)

object MultiAgentOrchestrator {

    private val _usageMetrics = MutableStateFlow(AiUsageMetrics())
    val usageMetrics: StateFlow<AiUsageMetrics> = _usageMetrics.asStateFlow()

    fun recordRequest(
        modelUsed: String,
        agent: UltronAgentRole,
        latencyMs: Long,
        promptTok: Int = 0,
        outputTok: Int = 0,
        failed: Boolean = false
    ) {
        _usageMetrics.update { cur ->
            cur.copy(
                totalRequests = cur.totalRequests + 1,
                failedRequests = cur.failedRequests + if (failed) 1 else 0,
                promptTokens = cur.promptTokens + promptTok.coerceAtLeast(0),
                outputTokens = cur.outputTokens + outputTok.coerceAtLeast(0),
                lastLatencyMs = latencyMs,
                totalLatencyMs = cur.totalLatencyMs + latencyMs,
                lastModelUsed = modelUsed,
                lastAgentUsed = agent
            )
        }
    }

    fun resetMetrics() {
        _usageMetrics.value = AiUsageMetrics()
    }

    fun classifyAgentRole(input: String, isVoiceMode: Boolean = false): UltronAgentRole {
        val lower = input.lowercase()
        return when {
            listOf("code", "kotlin", "bug", "error", "stacktrace", "gradle", "debug", "compile", "function", "script", "refactor", "git")
                .any { it in lower } -> UltronAgentRole.CODING
            listOf("file", "pdf", "duplicate", "folder", "document", "storage", "rename file", "find file")
                .any { it in lower } -> UltronAgentRole.FILE
            listOf("otp", "scam", "phishing", "permission", "privacy", "security", "password", "virus", "hack")
                .any { it in lower } -> UltronAgentRole.SECURITY
            listOf("todo", "to-do", "remind", "schedule", "calendar", "deadline", "plan my day", "focus", "priority", "meeting")
                .any { it in lower } -> UltronAgentRole.PRODUCTIVITY
            listOf("open ", "launch ", "torch", "flashlight", "volume", "brightness", "wifi", "wi-fi", "bluetooth", "timer", "alarm", "call ", "sms ", "play ", "pause", "next track", "accessibility", "scroll", "tap ")
                .any { it in lower } -> UltronAgentRole.AUTOMATION
            listOf("screen", "ocr", "camera", "image", "photo", "screenshot", "look at")
                .any { it in lower } -> UltronAgentRole.VISION
            listOf("research", "explain", "compare", "who is", "what is", "history of", "news", "weather", "wikipedia", "summary of")
                .any { it in lower } -> UltronAgentRole.RESEARCH
            isVoiceMode -> UltronAgentRole.VOICE
            else -> UltronAgentRole.MAIN
        }
    }

    /**
     * Routes ultra-short conversational / quick commands to flash-lite for snappy latency when desired,
     * while preserving Hydrogen / 3.8-flash for coding, research, and complex reasoning.
     */
    fun recommendModel(input: String, userPreferredModel: String, agent: UltronAgentRole): String {
        val wordCount = input.trim().split(Regex("\\s+")).size
        if (agent == UltronAgentRole.CODING || agent == UltronAgentRole.RESEARCH) {
            return JarvisAiEngine.resolveModelName(userPreferredModel)
        }
        if (wordCount <= 5 && agent == UltronAgentRole.AUTOMATION) {
            return JarvisAiEngine.MODEL_FLASH_LITE
        }
        return JarvisAiEngine.resolveModelName(userPreferredModel)
    }

    /**
     * Splits compound user requests joined by "and then", "then", or ";" into deterministic ordered sub-steps
     * when native commands are detected.
     */
    fun decomposeCompoundCommands(input: String): List<AutonomousPlanStep> {
        val segments = input.split(
            Regex("\\s+(?:and\\s+then|then|aur|ebong|ar)\\s+|\\s*;\\s*", RegexOption.IGNORE_CASE)
        )
            .map { it.trim() }
            .filter { it.isNotBlank() }

        if (segments.size <= 1) return emptyList()

        return segments.mapIndexed { idx, seg ->
            val role = classifyAgentRole(seg)
            AutonomousPlanStep(
                order = idx + 1,
                agent = role,
                title = seg,
                actionType = "SUB_COMMAND",
                payload = seg
            )
        }
    }
}
