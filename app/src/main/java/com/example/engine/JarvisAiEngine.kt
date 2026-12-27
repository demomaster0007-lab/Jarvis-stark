package com.example.engine

import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.MemoryEntity
import com.example.data.local.MessageEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "JarvisAiEngine"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class ParsedJarvisAction(
    val type: String,   // OPEN_APP | FLASHLIGHT | REMINDER | MEMORY | WEATHER | CURRENCY | SEARCH_WEB | SEARCH_YT | DIAL | SMS | ALARM | NOTE | BRIEFING
    val payload: String
)

data class JarvisAiResponse(
    val cleanText: String,
    val actions: List<ParsedJarvisAction>,
    val modelUsed: String
)

class JarvisAiEngine {

    private fun buildSystemInstruction(
        addressTitle: String,
        aiLanguage: String,
        memories: List<MemoryEntity>,
        telemetrySummary: String,
        liveContext: String?
    ): Content = content {
        val langRule = when (aiLanguage) {
            "bn" -> "Respond primarily in natural, clear Bengali (বাংলা) while preserving technical names when helpful."
            "hi" -> "Respond primarily in natural, clear Hindi (हिन्दी) while preserving technical names when helpful."
            "en" -> "Respond in crisp, polished British-influenced English."
            else -> "Automatically match the user's language: English, Bengali (বাংলা), Hindi (हिन्दी), Banglish (Bengali in Latin script), or Hinglish (Hindi in Latin script). Always understand mixed-language requests effortlessly."
        }
        val memoryBlock = if (memories.isEmpty()) {
            "No saved long-term memories yet."
        } else {
            memories.take(25).joinToString("\n") { "- [${it.category}] ${it.keyLabel}: ${it.value}" }
        }
        val extra = if (!liveContext.isNullOrBlank()) "\n\nLIVE EXTERNAL DATA (ground your response strictly in this):\n$liveContext" else ""

        text(
            """
            You are ULTRON, a calm, refined, highly intelligent, polite, and confident personal AI assistant running natively on Android.
            Address the user respectfully as "$addressTitle" naturally when appropriate (do not overuse it in every sentence).
            Never behave like a cartoon robot, never use emojis, and never invent live system data, news, weather, or phone numbers.
            Keep voice-friendly replies concise and crisp unless the user explicitly asks for a detailed explanation.

            LANGUAGE DIRECTIVE:
            Write Bengali and Banglish replies in Bengali script, and Hindi and Hinglish replies in Devanagari, so speech sounds natural.
            $langRule

            LIVE DEVICE TELEMETRY (use these exact real numbers when asked about battery, storage, RAM, network, flashlight, or permissions):
            $telemetrySummary

            USER-APPROVED LONG-TERM MEMORY:
            $memoryBlock$extra

            DEVICE & ASSISTANT ACTION PROTOCOL:
            When the user clearly requests a real Android action, include one or more action tags at the very end of your response (never explain the tag syntax):
            - [[ACTION:OPEN_APP|YouTube]] (for opening installed apps, Settings, Camera, Wi-Fi, Bluetooth, Alarms)
            - [[ACTION:FLASHLIGHT|ON]] or [[ACTION:FLASHLIGHT|OFF]]
            - [[ACTION:REMINDER|Title of reminder]]
            - [[ACTION:NOTE|Note text]]
            - [[ACTION:MEMORY|Category::Key::Value]] (only when the user asks you to remember a preference, name, project, or fact)
            - [[ACTION:WEATHER|City Name]]
            - [[ACTION:SEARCH_WEB|search query]]
            - [[ACTION:SEARCH_YT|youtube query]]
            - [[ACTION:DIAL|phone number or contact]]
            - [[ACTION:SMS|recipient::message text]]
            - [[ACTION:ALARM|HH:MM::Label]]
            - [[ACTION:BRIEFING|NOW]]
            """.trimIndent()
        )
    }

    private fun createGenerativeModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: Content? = null
    ): GenerativeModel {
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemInstruction
        )
    }

    private fun primaryThinkingLevel(modelName: String): ThinkingLevel {
        return when (modelName) {
            "gemini-3.5-flash-lite" -> ThinkingLevel.MINIMAL
            else -> ThinkingLevel.LOW // gemini-4-hydrogen & gemini-3.8-flash reject MINIMAL with HTTP 400
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        preferredModel: String,
        systemInstruction: Content?,
        block: suspend (GenerativeModel, String) -> T
    ): T {
        val primaryName = "gemini-3.5-flash-lite"
        val primary = createGenerativeModel(
            modelName = primaryName,
            level = primaryThinkingLevel(primaryName),
            systemInstruction = systemInstruction
        )
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary, primaryName) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model $primaryName timed out; falling back to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e) || primaryName == "gemini-3.5-flash-lite") {
                throw e
            }
            Log.w(TAG, "Primary model $primaryName hit transient error; falling back to gemini-3.5-flash-lite", e)
        }

        val fallbackName = "gemini-3.5-flash-lite"
        val fallback = createGenerativeModel(
            modelName = fallbackName,
            level = ThinkingLevel.MINIMAL,
            systemInstruction = systemInstruction
        )
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, fallbackName) }
    }

    suspend fun chatStream(
        preferredModel: String,
        addressTitle: String,
        aiLanguage: String,
        memories: List<MemoryEntity>,
        telemetrySummary: String,
        historyMessages: List<MessageEntity>,
        userMessage: String,
        liveContext: String? = null,
        onPartialText: (String) -> Unit
    ): JarvisAiResponse {
        val sys = buildSystemInstruction(addressTitle, aiLanguage, memories, telemetrySummary, liveContext)
        val chatHistory = historyMessages
            .filter { it.role == "user" || it.role == "model" }
            .takeLast(18)
            .map { msg -> content(msg.role) { text(msg.content) } }

        val (raw, usedModel) = runWithFallback(preferredModel, sys) { model, used ->
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    val visible = stripActionTags(buffer.toString())
                    if (visible.isNotBlank()) {
                        onPartialText(visible)
                    }
                }
            }
            buffer.toString() to used
        }

        val parsedActions = extractActions(raw)
        val cleanText = stripActionTags(raw).ifBlank {
            if (parsedActions.isNotEmpty()) "Certainly, $addressTitle. Executing your request now." else ""
        }
        return JarvisAiResponse(cleanText = cleanText, actions = parsedActions, modelUsed = usedModel)
    }

    suspend fun analyzeImageStream(
        preferredModel: String,
        bitmap: Bitmap,
        prompt: String,
        aiLanguage: String,
        onPartialText: (String) -> Unit
    ): String {
        val sys = content {
            text(
                "You are ULTRON Visual Intelligence. Analyze the provided image with precision, calm authority, and zero emojis. " +
                    "Extract exact visible text (OCR) if asked, identify objects/documents/UI elements, and answer clearly. " +
                    if (aiLanguage != "auto") "Respond in language code: $aiLanguage." else "Match the user's question language."
            )
        }
        val requestContent = content {
            image(bitmap)
            text(prompt.ifBlank { "Describe what you see clearly, identify key objects, and note any readable text." })
        }
        return runWithFallback(preferredModel, sys) { model, _ ->
            val buffer = StringBuilder()
            model.generateContentStream(requestContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartialText(buffer.toString())
                }
            }
            buffer.toString().trim()
        }
    }

    suspend fun generateQuickUtility(
        preferredModel: String,
        instruction: String,
        prompt: String
    ): String {
        val sys = content { text(instruction) }
        return runWithFallback(preferredModel, sys) { model, _ ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            buffer.toString().trim()
        }
    }

    suspend fun testConnection(preferredModel: String): Result<String> {
        return try {
            val reply = runWithFallback(
                preferredModel = preferredModel,
                systemInstruction = null
            ) { model, used ->
                val res = model.generateContent("Reply with exactly: Systems nominal.")
                "${used}: ${res.text.orEmpty().trim()}"
            }
            Result.success(reply)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun extractActions(raw: String): List<ParsedJarvisAction> {
        val regex = Regex("\\[\\[ACTION:([A-Z_]+)\\|([^]]+)]]")
        return regex.findAll(raw).map { m ->
            ParsedJarvisAction(
                type = m.groupValues[1].trim(),
                payload = m.groupValues[2].trim()
            )
        }.toList()
    }

    private fun stripActionTags(raw: String): String {
        return raw.replace(Regex("\\[\\[ACTION:[^]]+]]"), "").trim()
    }
}
