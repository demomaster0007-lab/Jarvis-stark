package com.example.engine

import java.util.Locale

data class LiveTranslateTurn(
    val sourceLang: String,
    val targetLang: String,
    val originalText: String,
    val translatedText: String,
    val timestampMs: Long = System.currentTimeMillis()
)

data class LiveTranslateState(
    val isActive: Boolean = false,
    val langA: String = "bn", // Bangla
    val langB: String = "en", // English
    val nextSpeakerIsA: Boolean = true,
    val turns: List<LiveTranslateTurn> = emptyList()
)

object UltronLiveTranslateEngine {

    fun parseCommand(raw: String): Result<Boolean> = runCatching {
        when (raw.trim().uppercase(Locale.US)) {
            "START", "ON", "BEGIN", "ENABLE" -> true
            "STOP", "OFF", "END", "DISABLE" -> false
            else -> throw IllegalArgumentException("Expected START or STOP for LIVE_TRANSLATE (got '$raw')")
        }
    }

    fun languageDisplayName(code: String): String = when (code.lowercase(Locale.US)) {
        "bn" -> "Bangla"
        "hi" -> "Hindi"
        "en" -> "English"
        else -> code.uppercase(Locale.US)
    }

    fun ttsLocaleTag(code: String): String = when (code.lowercase(Locale.US)) {
        "bn" -> "bn-IN"
        "hi" -> "hi-IN"
        else -> "en-IN"
    }

    fun swapDirection(state: LiveTranslateState): LiveTranslateState {
        return state.copy(nextSpeakerIsA = !state.nextSpeakerIsA)
    }

    fun cycleLanguagePair(state: LiveTranslateState): LiveTranslateState {
        return when ("${state.langA}-${state.langB}") {
            "bn-en" -> state.copy(langA = "hi", langB = "en", nextSpeakerIsA = true)
            "hi-en" -> state.copy(langA = "bn", langB = "hi", nextSpeakerIsA = true)
            else -> state.copy(langA = "bn", langB = "en", nextSpeakerIsA = true)
        }
    }

    fun appendTurn(
        state: LiveTranslateState,
        originalText: String,
        translatedText: String
    ): LiveTranslateState {
        val src = if (state.nextSpeakerIsA) state.langA else state.langB
        val dst = if (state.nextSpeakerIsA) state.langB else state.langA
        val turn = LiveTranslateTurn(src, dst, originalText, translatedText)
        return state.copy(
            nextSpeakerIsA = !state.nextSpeakerIsA,
            turns = (state.turns + turn).takeLast(12)
        )
    }
}
