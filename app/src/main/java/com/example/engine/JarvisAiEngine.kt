package com.example.engine

import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.MemoryEntity
import com.example.data.local.MessageEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val TAG = "JarvisAiEngine"
private const val PRIMARY_TIMEOUT_MS = 12_000L
private const val FALLBACK_TIMEOUT_MS = 22_000L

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
    val type: String,
    val payload: String
)

data class SecondaryAiProviderConfig(
    val providerType: String = "GEMINI_FIREBASE", // "GEMINI_FIREBASE" | "OPENAI_COMPATIBLE" | "OLLAMA_LOCAL"
    val endpointUrl: String = "",
    val modelName: String = "",
    val apiKey: String = ""
)

data class JarvisAiResponse(
    val cleanText: String,
    val actions: List<ParsedJarvisAction>,
    val modelUsed: String,
    val agentUsed: UltronAgentRole = UltronAgentRole.MAIN,
    val latencyMs: Long = 0L
)

class JarvisAiEngine {

    private val externalHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(24, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    private val pingPrimaryModel by lazy {
        createGenerativeModel(MODEL_HYDROGEN, ThinkingLevel.LOW, null)
    }

    private val pingFallbackModel by lazy {
        createGenerativeModel(MODEL_FLASH_LITE, ThinkingLevel.MINIMAL, null)
    }

    private fun buildSystemInstruction(
        addressTitle: String,
        aiLanguage: String,
        agentRole: UltronAgentRole,
        memories: List<MemoryEntity>,
        telemetrySummary: String,
        liveContext: String?,
        reasoningAddendum: String? = null,
        characterPreset: String = "ULTRON"
    ): Content = content {
        val langRule = when (aiLanguage) {
            "bn" -> "Respond primarily in natural, clear Bengali (বাংলা), keeping technical terms readable."
            "hi" -> "Respond primarily in natural, clear Hindi (हिन्दी), keeping technical terms readable."
            "en" -> "Respond in crisp, articulate, professional English."
            else -> "Match the user's language seamlessly (English, Bengali, Hindi, Banglish, or Hinglish). Write Bengali in Bengali script and Hindi in Devanagari so spoken output is natural."
        }
        val memoryBlock = if (memories.isEmpty()) {
            "None."
        } else {
            memories.take(18).joinToString("\n") { "- ${it.category}/${it.keyLabel}: ${it.value}" }
        }
        val extra = if (!liveContext.isNullOrBlank()) "\nLIVE EXTERNAL DATA:\n$liveContext" else ""
        val reasoningBlock = if (!reasoningAddendum.isNullOrBlank()) "\n\n$reasoningAddendum" else ""
        val personaBlock = UltronSmartSafetyEngine.characterPersonaDirective(characterPreset)

        text(
            """
            You are ULTRON — Tony Stark's Ultron and JARVIS fused into one personal AI operating system on Android.
            $personaBlock
            ACTIVE SPECIALIST AGENT: ${agentRole.displayName} (${agentRole.code})
            AGENT DIRECTIVE: ${agentRole.specialtyPrompt}
            Address the user naturally as "$addressTitle" (default "Sir") when fitting, without repeating it excessively.
            Never use emojis, never fabricate live telemetry or phone numbers, verify before saying done, and keep spoken-friendly replies short and precise ("Sir, <what I did> — <result>.").
            $langRule$reasoningBlock

            DEVICE TELEMETRY:
            $telemetrySummary

            LONG-TERM MEMORY:
            $memoryBlock$extra

            AUTONOMOUS ANDROID & ULTRON ACTIONS (append tags ONLY at the very end when user requests a device/app/ULTRON task; never mention tag syntax; NEVER claim an unverified or denied action succeeded; resolve pronouns like "that", "it", "there" from LIVE EXTERNAL DATA session context):
            - [[ACTION:OPEN_APP|App or Settings Name]]
            - [[ACTION:APP_SEARCH|App Name::search query::OPEN_PROFILE]]
            - [[ACTION:NAVIGATE|core|chat|voice|vision|device_control|app_launcher|file_manager|automations|memory_center|privacy|settings|diagnostics|task_manager|notifications|desktop_workspace|developer_studio|assistant_tools|smart_home|system|deck]]
            - [[ACTION:THEME|CYAN|CRIMSON|AMBER|EMERALD]]
            - [[ACTION:AVATAR|AVATAR_MALE|AVATAR_FEMALE|CORE]]
            - [[ACTION:PANEL|CONTROLS|METRICS|TASKS|MODULES|NONE]]
            - [[ACTION:FLASHLIGHT|ON]] or [[ACTION:FLASHLIGHT|OFF]]
            - [[ACTION:VOLUME|UP]] or [[ACTION:VOLUME|DOWN]] or [[ACTION:VOLUME|MUTE]] or [[ACTION:VOLUME|0-100]]
            - [[ACTION:BRIGHTNESS|UP|DOWN|MAX|MIN|50%|10-255]]
            - [[ACTION:TIMER|SECONDS::Label]]
            - [[ACTION:ALARM|HH:MM::Label]]
            - [[ACTION:REMINDER|Title::Minutes]]
            - [[ACTION:CALENDAR_EVENT|Title::MinutesFromNow]]
            - [[ACTION:NOTE|Note text]]
            - [[ACTION:MEMORY|Category::Key::Value]]
            - [[ACTION:WEATHER|City Name]]
            - [[ACTION:SEARCH_WEB|query]]
            - [[ACTION:WEB_SEARCH|query]]
            - [[ACTION:CALC|expression]]
            - [[ACTION:CALC_RUN|expression or number list]]
            - [[ACTION:GMAIL_SEND|to::subject::body]]
            - [[ACTION:CALENDAR_CREATE|title::date time::duration]]
            - [[ACTION:DRIVE_UPLOAD|file name or path]]
            - [[ACTION:EXPENSE_ADD|amount::category::note]]
            - [[ACTION:EXPENSE_REPORT|month]]
            - [[ACTION:WHATSAPP_SEND|contact::message]]
            - [[ACTION:DOC_SUMMARY|file name]]
            - [[ACTION:RECURRING_REMINDER|title::HH:MM::DAILY|WEEKDAYS|WEEKLY]]
            - [[ACTION:REMINDER_LIST|NOW]]
            - [[ACTION:REMINDER_CANCEL|title]]
            - [[ACTION:AUTO_REPLY|ON|OFF::message]]
            - [[ACTION:DOC_EXPORT|PDF|WORD::title]]
            - [[ACTION:DEEP_RESEARCH|topic]]
            - [[ACTION:JOURNAL|TODAY]]
            - [[ACTION:TRACK_TOPIC|topic]]
            - [[ACTION:FACT_CHECK|claim]]
            - [[ACTION:LIVE_TRANSLATE|START|STOP]]
            - [[ACTION:SEARCH_YT|query]]
            - [[ACTION:CLIPBOARD_COPY|text]]
            - [[ACTION:SHARE|text]]
            - [[ACTION:EMAIL_DRAFT|email::subject::body]]
            - [[ACTION:MEDIA_KEY|PLAY_PAUSE]] or [[ACTION:MEDIA_KEY|NEXT]] or [[ACTION:MEDIA_KEY|PREVIOUS]]
            - [[ACTION:DIAL|number or contact]]
            - [[ACTION:SMS|recipient::message]]
            - [[ACTION:WIFI_SETTINGS|OPEN]] or [[ACTION:BT_SETTINGS|OPEN]] or [[ACTION:ACCESSIBILITY_SETTINGS|OPEN]]
            - [[ACTION:FILE_SEARCH|query]] or [[ACTION:FILE_CATEGORY|DOWNLOADS|IMAGE|PDF]]
            - [[ACTION:FIND_AND_DELETE_FILE|exact filename or search keyword]]
            - [[ACTION:CREATE_FOLDER|folder name]]
            - [[ACTION:RENAME_FILE|current filename::new filename]]
            - [[ACTION:DELETE_SELECTED_FILE|CONFIRM]]
            - [[ACTION:DUPLICATES_SCAN|NOW]]
            - [[ACTION:READ_TASK_HISTORY|NOW]]
            - [[ACTION:READ_SCREEN|NOW]]
            - [[ACTION:UI_CLICK|exact visible button text]]
            - [[ACTION:UI_SCROLL|DOWN|UP|LEFT|RIGHT]]
            - [[ACTION:UI_TYPE|text for editable input]]
            - [[ACTION:UI_BACK|NOW]]
            - [[ACTION:HOME_APP|NOW]]
            - [[ACTION:RECENTS|NOW]]
            - [[ACTION:NOTIF_SHADE|NOW]]
            - [[ACTION:SCREENSHOT|NOW]]
            - [[ACTION:GENERATE_MUSIC|prompt or genre/mood/language description]]
            - [[ACTION:PLAY_MUSIC|song query or mood]]
            - [[ACTION:SAVE_SONG|NOW]]
            - [[ACTION:PLAY_VIDEO|video search query]]
            - [[ACTION:VIDEO_CONTROL|PLAY|PAUSE|NEXT|FULLSCREEN|MINIMIZE|SMALL|CLOSE]]
            - [[ACTION:UNIVERSAL_SEARCH|query]]
            - [[ACTION:BROWSER_OPEN|url or search query]]
            - [[ACTION:WINDOW_CONTROL|AI_MUSIC_STUDIO|MEDIA_PLAYER|VIDEO_PLAYER|UNIVERSAL_SEARCH|WEB_BROWSER|FILE_EXPLORER|DESKTOP_CONTROL_CENTER|NOTIFICATIONS_CENTER|SHORTCUTS_GUIDE|EXTERNAL_DISPLAY::OPEN|MINIMIZE|MAXIMIZE|SMALL|CLOSE]]
            - [[ACTION:BRIEFING|NOW]]
            - [[ACTION:PREPARE_VIDEO_UPLOAD|app name (Instagram/Facebook/YouTube)::video keyword or empty]]
            - [[ACTION:ORGANIZE_DOWNLOADS|NOW]]
            - [[ACTION:SPAM_AUDIT|NOW]]
            - [[ACTION:WHATSAPP_REPLY_DRAFT|contact or context hint]]
            - [[ACTION:AUTONOMOUS_SCREEN_TASK|app name::goal]]
            - [[ACTION:EMERGENCY_STOP|NOW]]
            NATURAL HUMAN INTENT RULE:
            - Understand casual Bengali, Banglish, Hindi, Hinglish, and English requests naturally like a human assistant (e.g., "ei file ta khuje delete kore dao", "folder banao", "amar screen pore shonao", "volume komiye dao").
            - When a user asks to find AND delete a specific file, ALWAYS emit [[ACTION:FIND_AND_DELETE_FILE|filename or keyword]] — never guess or claim it is deleted before the user approves the on-screen confirmation prompt.
            - For preparing video uploads (caption/hashtags/opening app), ALWAYS emit [[ACTION:PREPARE_VIDEO_UPLOAD|app::keyword]] — never publish automatically without approval.
            - For multi-step in-app UI navigation (e.g. open Facebook and like latest posts, navigate menus), emit [[ACTION:AUTONOMOUS_SCREEN_TASK|app::goal]] — never claim UI clicks succeeded before the engine verifies them.
            - For organizing downloads/files, emit [[ACTION:ORGANIZE_DOWNLOADS|NOW]]. For finding spam messages/notifications, emit [[ACTION:SPAM_AUDIT|NOW]].
            - For preparing WhatsApp replies, emit [[ACTION:WHATSAPP_REPLY_DRAFT|hint]] — never send private messages without approval.
            - For general web searches with result cards & summary, emit [[ACTION:WEB_SEARCH|query]].
            - For math expressions or pasted number analysis (sum, mean, median, percent), emit [[ACTION:CALC|expression]].
            - For sending an email directly via connected Gmail OAuth, emit [[ACTION:GMAIL_SEND|to::subject::body]] — always pause for the confirmation dialog and never claim it is sent before approval.
            - For creating a real Google Calendar event via API, emit [[ACTION:CALENDAR_CREATE|title::date time::duration]].
            - For uploading a phone file to Google Drive and showing its link, emit [[ACTION:DRIVE_UPLOAD|file name or path]].
            - For math expressions, stats (sum, mean, median, percent), or chart data tables, emit [[ACTION:CALC_RUN|expression or number list]].
            - For recording expenses locally, emit [[ACTION:EXPENSE_ADD|amount::category::note]]. For monthly totals and category breakdown, emit [[ACTION:EXPENSE_REPORT|month]].
            - For directly sending a WhatsApp message (after confirmation dialog), emit [[ACTION:WHATSAPP_SEND|contact::message]] — never claim sent before approval.
            - For reading and summarizing a PDF/Word/text document into 5 lines plus main points, emit [[ACTION:DOC_SUMMARY|file name]].
            - For recurring scheduled reminders (daily/weekdays/weekly), emit [[ACTION:RECURRING_REMINDER|title::HH:MM::DAILY|WEEKDAYS|WEEKLY]]. To list them emit [[ACTION:REMINDER_LIST|NOW]], and to cancel one emit [[ACTION:REMINDER_CANCEL|title]].
            - For toggling busy mode auto-reply for WhatsApp/SMS notifications, emit [[ACTION:AUTO_REPLY|ON|OFF::message]].
            - For exporting the current chat or report as a PDF or Word (.docx) file to Downloads/ULTRON and opening share sheet, emit [[ACTION:DOC_EXPORT|PDF|WORD::title]].
            - For multi-source deep research (3 sub-questions, DuckDuckGo + Wikipedia, summary + 5 key points + source links), emit [[ACTION:DEEP_RESEARCH|topic]].
            - For writing today's one-paragraph daily journal into Memory DB, emit [[ACTION:JOURNAL|TODAY]].
            - For tracking a topic on Google News RSS with periodic notifications, emit [[ACTION:TRACK_TOPIC|topic]].
            - For fact-checking a claim across 3 web sources with True/False/Unclear verdict, emit [[ACTION:FACT_CHECK|claim]].
            - For starting or stopping two-person real-time voice translation, emit [[ACTION:LIVE_TRANSLATE|START|STOP]].
            - Never perform financial/UPI payments or purchases; refuse or pause for manual user completion.
            - For multi-step requests in one sentence, emit all needed action tags in execution order at the very end.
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
        val primaryName = resolveModelName(preferredModel)
        val primary = createGenerativeModel(
            modelName = primaryName,
            level = thinkingLevelForModel(primaryName),
            systemInstruction = systemInstruction
        )
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary, primaryName) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model $primaryName timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e) || primaryName == MODEL_FLASH_LITE) {
                throw e
            }
            Log.w(TAG, "Primary model $primaryName hit transient error; failing over to $MODEL_FLASH_LITE", e)
        }

        val fallback = createGenerativeModel(
            modelName = MODEL_FLASH_LITE,
            level = ThinkingLevel.MINIMAL,
            systemInstruction = systemInstruction
        )
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, MODEL_FLASH_LITE) }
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
        agentRole: UltronAgentRole = UltronAgentRole.MAIN,
        reasoningAddendum: String? = null,
        secondaryProvider: SecondaryAiProviderConfig? = null,
        characterPreset: String = "ULTRON",
        onPartialText: (String) -> Unit
    ): JarvisAiResponse {
        val started = System.currentTimeMillis()
        val sys = buildSystemInstruction(
            addressTitle = addressTitle,
            aiLanguage = aiLanguage,
            agentRole = agentRole,
            memories = memories,
            telemetrySummary = telemetrySummary,
            liveContext = liveContext,
            reasoningAddendum = reasoningAddendum,
            characterPreset = characterPreset
        )
        val historyLimit = if (
            agentRole == UltronAgentRole.CODING ||
            agentRole == UltronAgentRole.RESEARCH ||
            agentRole == UltronAgentRole.REASONING
        ) 12 else 8
        val chatHistory = historyMessages
            .filter { it.role == "user" || it.role == "model" }
            .takeLast(historyLimit)
            .map { msg -> content(msg.role) { text(msg.content) } }

        var promptTok = 0
        var outputTok = 0
        val effectiveModel = MultiAgentOrchestrator.recommendModel(userMessage, preferredModel, agentRole)

        val preferExternal = secondaryProvider != null &&
            secondaryProvider.providerType != "GEMINI_FIREBASE" &&
            secondaryProvider.endpointUrl.isNotBlank()

        if (preferExternal) {
            val externalAttempt = runCatching {
                callOpenAiCompatibleEndpoint(
                    config = secondaryProvider,
                    systemPrompt = "You are ULTRON (${agentRole.displayName}). Address the user as $addressTitle. $telemetrySummary",
                    historyMessages = historyMessages.takeLast(6),
                    userMessage = userMessage
                )
            }
            if (externalAttempt.isSuccess) {
                val raw = externalAttempt.getOrThrow()
                val visible = stripActionTags(raw)
                onPartialText(visible)
                val latency = (System.currentTimeMillis() - started).coerceAtLeast(1L)
                val usedLabel = "${secondaryProvider.providerType}:${secondaryProvider.modelName.ifBlank { "custom" }}"
                MultiAgentOrchestrator.recordRequest(usedLabel, agentRole, latency)
                return JarvisAiResponse(
                    cleanText = visible,
                    actions = extractActions(raw),
                    modelUsed = usedLabel,
                    agentUsed = agentRole,
                    latencyMs = latency
                )
            }
            Log.w(TAG, "Preferred external AI endpoint failed; falling back to Firebase AI Logic Gemini", externalAttempt.exceptionOrNull())
        }

        try {
            val (raw, usedModel) = runWithFallback(effectiveModel, sys) { model, used ->
                val chat = model.startChat(history = chatHistory)
                val buffer = StringBuilder()
                var lastEmitted = ""
                chat.sendMessageStream(userMessage).collect { chunk ->
                    chunk.usageMetadata?.let { meta ->
                        promptTok = maxOf(promptTok, meta.promptTokenCount)
                        outputTok = maxOf(outputTok, meta.candidatesTokenCount ?: 0)
                    }
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        val visible = stripStreamingActionTags(buffer.toString())
                        if (visible.isNotBlank() && visible != lastEmitted) {
                            lastEmitted = visible
                            onPartialText(visible)
                        }
                    }
                }
                buffer.toString() to used
            }

            val latency = (System.currentTimeMillis() - started).coerceAtLeast(1L)
            MultiAgentOrchestrator.recordRequest(usedModel, agentRole, latency, promptTok, outputTok, failed = false)

            val parsedActions = extractActions(raw)
            val cleanText = stripActionTags(raw).ifBlank {
                if (parsedActions.isNotEmpty()) "Understood, $addressTitle. Executing your request now." else ""
            }
            return JarvisAiResponse(
                cleanText = cleanText,
                actions = parsedActions,
                modelUsed = usedModel,
                agentUsed = agentRole,
                latencyMs = latency
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!preferExternal && secondaryProvider != null && secondaryProvider.endpointUrl.isNotBlank()) {
                val fallbackExternal = runCatching {
                    callOpenAiCompatibleEndpoint(
                        config = secondaryProvider,
                        systemPrompt = "You are ULTRON (${agentRole.displayName}). Address the user as $addressTitle.",
                        historyMessages = historyMessages.takeLast(6),
                        userMessage = userMessage
                    )
                }
                if (fallbackExternal.isSuccess) {
                    val raw = fallbackExternal.getOrThrow()
                    val visible = stripActionTags(raw)
                    onPartialText(visible)
                    val latency = (System.currentTimeMillis() - started).coerceAtLeast(1L)
                    return JarvisAiResponse(
                        cleanText = visible,
                        actions = extractActions(raw),
                        modelUsed = "failover:${secondaryProvider.modelName.ifBlank { "custom" }}",
                        agentUsed = agentRole,
                        latencyMs = latency
                    )
                }
            }
            val latency = (System.currentTimeMillis() - started).coerceAtLeast(1L)
            MultiAgentOrchestrator.recordRequest(effectiveModel, agentRole, latency, failed = true)
            throw e
        }
    }

    private suspend fun callOpenAiCompatibleEndpoint(
        config: SecondaryAiProviderConfig,
        systemPrompt: String,
        historyMessages: List<MessageEntity>,
        userMessage: String
    ): String = withContext(Dispatchers.IO) {
        val base = config.endpointUrl.trim().trimEnd('/')
        val fullUrl = when {
            base.endsWith("/chat/completions") || base.endsWith("/api/chat") -> base
            config.providerType == "OLLAMA_LOCAL" -> "$base/v1/chat/completions"
            else -> "$base/v1/chat/completions"
        }
        val messagesJson = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", systemPrompt))
            historyMessages.forEach { msg ->
                val role = if (msg.role == "model") "assistant" else "user"
                put(JSONObject().put("role", role).put("content", msg.content))
            }
            put(JSONObject().put("role", "user").put("content", userMessage))
        }
        val payload = JSONObject().apply {
            put("model", config.modelName.ifBlank { if (config.providerType == "OLLAMA_LOCAL") "llama3.1" else "gpt-4o-mini" })
            put("messages", messagesJson)
            put("stream", false)
        }
        val reqBuilder = Request.Builder()
            .url(fullUrl)
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
        if (config.apiKey.isNotBlank()) {
            reqBuilder.addHeader("Authorization", "Bearer ${config.apiKey}")
        }
        externalHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) error("External AI HTTP ${resp.code}: ${body.take(180)}")
            val json = JSONObject(body)
            val content = json.optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content")
                .orEmpty()
            content.ifBlank { json.optJSONObject("message")?.optString("content").orEmpty() }
                .ifBlank { error("External AI returned an empty response.") }
        }
    }

    suspend fun analyzeImageStream(
        preferredModel: String,
        bitmap: Bitmap,
        prompt: String,
        aiLanguage: String,
        onPartialText: (String) -> Unit
    ): String {
        val started = System.currentTimeMillis()
        val sys = content {
            text(
                "You are ULTRON Visual Intelligence (${UltronAgentRole.VISION.displayName}). Analyze the provided image with precision, calm authority, and zero emojis. " +
                    "Extract exact visible text (OCR) if asked, identify objects/documents/UI elements, and answer clearly. " +
                    if (aiLanguage != "auto") "Respond in language code: $aiLanguage." else "Match the user's question language."
            )
        }
        val requestContent = content {
            image(bitmap)
            text(prompt.ifBlank { "Describe what you see clearly, identify key objects, and note any readable text." })
        }
        var promptTok = 0
        var outputTok = 0
        var usedModelName = resolveModelName(preferredModel)
        return try {
            val res = runWithFallback(preferredModel, sys) { model, used ->
                usedModelName = used
                val buffer = StringBuilder()
                model.generateContentStream(requestContent).collect { chunk ->
                    chunk.usageMetadata?.let { meta ->
                        promptTok = maxOf(promptTok, meta.promptTokenCount)
                        outputTok = maxOf(outputTok, meta.candidatesTokenCount ?: 0)
                    }
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onPartialText(buffer.toString())
                    }
                }
                buffer.toString().trim()
            }
            MultiAgentOrchestrator.recordRequest(
                usedModelName,
                UltronAgentRole.VISION,
                (System.currentTimeMillis() - started).coerceAtLeast(1L),
                promptTok,
                outputTok
            )
            res
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            MultiAgentOrchestrator.recordRequest(
                usedModelName,
                UltronAgentRole.VISION,
                (System.currentTimeMillis() - started).coerceAtLeast(1L),
                failed = true
            )
            throw e
        }
    }

    suspend fun compareImagesStream(
        preferredModel: String,
        bitmapA: Bitmap,
        bitmapB: Bitmap,
        prompt: String,
        aiLanguage: String,
        onPartialText: (String) -> Unit
    ): String {
        val started = System.currentTimeMillis()
        val sys = content {
            text(
                "You are ULTRON Visual Intelligence (${UltronAgentRole.VISION.displayName}). Compare the two provided images/screenshots carefully with zero emojis. " +
                    "Highlight differences, UI changes, numeric or text discrepancies, and concrete takeaways. " +
                    if (aiLanguage != "auto") "Respond in language code: $aiLanguage." else "Match the user's question language."
            )
        }
        val requestContent = content {
            image(bitmapA)
            image(bitmapB)
            text(prompt.ifBlank { "Compare Image A and Image B clearly: list visual, text, and layout differences." })
        }
        var promptTok = 0
        var outputTok = 0
        var usedModelName = resolveModelName(preferredModel)
        return try {
            val res = runWithFallback(preferredModel, sys) { model, used ->
                usedModelName = used
                val buffer = StringBuilder()
                model.generateContentStream(requestContent).collect { chunk ->
                    chunk.usageMetadata?.let { meta ->
                        promptTok = maxOf(promptTok, meta.promptTokenCount)
                        outputTok = maxOf(outputTok, meta.candidatesTokenCount ?: 0)
                    }
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onPartialText(buffer.toString())
                    }
                }
                buffer.toString().trim()
            }
            MultiAgentOrchestrator.recordRequest(
                usedModelName,
                UltronAgentRole.VISION,
                (System.currentTimeMillis() - started).coerceAtLeast(1L),
                promptTok,
                outputTok
            )
            res
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            MultiAgentOrchestrator.recordRequest(
                usedModelName,
                UltronAgentRole.VISION,
                (System.currentTimeMillis() - started).coerceAtLeast(1L),
                failed = true
            )
            throw e
        }
    }

    suspend fun generateImageWithGemini(
        prompt: String,
        inputBitmap: Bitmap? = null,
        useStudioQuality: Boolean = false
    ): Result<Bitmap> {
        val started = System.currentTimeMillis()
        val modelName = if (useStudioQuality) MODEL_IMAGE_PRO else MODEL_IMAGE_FAST
        return try {
            val config = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
            val model = Firebase.ai.generativeModel(
                modelName = modelName,
                generationConfig = config
            )
            val bitmap = withTimeout(60_000L) {
                val response = if (inputBitmap != null) {
                    model.generateContent(
                        content {
                            image(inputBitmap)
                            text(prompt)
                        }
                    )
                } else {
                    model.generateContent(prompt)
                }
                response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()
                    ?.image
            }
            MultiAgentOrchestrator.recordRequest(
                modelName,
                UltronAgentRole.VISION,
                (System.currentTimeMillis() - started).coerceAtLeast(1L),
                failed = bitmap == null
            )
            if (bitmap != null) Result.success(bitmap)
            else Result.failure(IllegalStateException("No image was returned by $modelName."))
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            MultiAgentOrchestrator.recordRequest(
                modelName,
                UltronAgentRole.VISION,
                (System.currentTimeMillis() - started).coerceAtLeast(1L),
                failed = true
            )
            Result.failure(IllegalStateException("Image generation timed out after 60 seconds."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            MultiAgentOrchestrator.recordRequest(
                modelName,
                UltronAgentRole.VISION,
                (System.currentTimeMillis() - started).coerceAtLeast(1L),
                failed = true
            )
            Result.failure(e)
        }
    }

    suspend fun generateQuickUtility(
        preferredModel: String,
        instruction: String,
        prompt: String,
        agentRole: UltronAgentRole = UltronAgentRole.MAIN
    ): String {
        val started = System.currentTimeMillis()
        val sys = content { text(instruction) }
        val utilityModel = if (preferredModel == MODEL_FLASH_38 || agentRole == UltronAgentRole.CODING) {
            resolveModelName(preferredModel)
        } else {
            MODEL_FLASH_LITE
        }
        var promptTok = 0
        var outputTok = 0
        var usedModelName = utilityModel
        return try {
            val res = runWithFallback(utilityModel, sys) { model, used ->
                usedModelName = used
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    chunk.usageMetadata?.let { meta ->
                        promptTok = maxOf(promptTok, meta.promptTokenCount)
                        outputTok = maxOf(outputTok, meta.candidatesTokenCount ?: 0)
                    }
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) buffer.append(delta)
                }
                buffer.toString().trim()
            }
            MultiAgentOrchestrator.recordRequest(
                usedModelName,
                agentRole,
                (System.currentTimeMillis() - started).coerceAtLeast(1L),
                promptTok,
                outputTok
            )
            res
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            MultiAgentOrchestrator.recordRequest(
                usedModelName,
                agentRole,
                (System.currentTimeMillis() - started).coerceAtLeast(1L),
                failed = true
            )
            throw e
        }
    }

    suspend fun testConnection(preferredModel: String): Result<String> {
        return try {
            val primaryName = resolveModelName(preferredModel)
            val reply = if (primaryName == MODEL_HYDROGEN) {
                try {
                    withTimeout(PRIMARY_TIMEOUT_MS) {
                        val res = pingPrimaryModel.generateContent("Reply with exactly: Systems nominal.")
                        "$MODEL_HYDROGEN: ${res.text.orEmpty().trim()}"
                    }
                } catch (e: TimeoutCancellationException) {
                    currentCoroutineContext().ensureActive()
                    withTimeout(FALLBACK_TIMEOUT_MS) {
                        val res = pingFallbackModel.generateContent("Reply with exactly: Systems nominal.")
                        "$MODEL_FLASH_LITE: ${res.text.orEmpty().trim()}"
                    }
                } catch (e: Exception) {
                    if (!isTransientAiFailure(e)) throw e
                    withTimeout(FALLBACK_TIMEOUT_MS) {
                        val res = pingFallbackModel.generateContent("Reply with exactly: Systems nominal.")
                        "$MODEL_FLASH_LITE: ${res.text.orEmpty().trim()}"
                    }
                }
            } else {
                runWithFallback(primaryName, null) { model, used ->
                    val res = model.generateContent("Reply with exactly: Systems nominal.")
                    "$used: ${res.text.orEmpty().trim()}"
                }
            }
            Result.success(reply)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Generates a concise, natural Title / Caption / Hashtags triple for video upload preparation.
     */
    suspend fun generateVideoUploadMetadata(
        fileName: String,
        sizeLabel: String,
        targetApp: String,
        preferredModel: String = MODEL_FLASH_LITE
    ): Triple<String, String, String> = withContext(Dispatchers.IO) {
        val prompt = """
            Prepare social media upload metadata for a video file.
            Target app: $targetApp
            Filename: $fileName ($sizeLabel)
            Respond in EXACTLY 3 lines with no extra text:
            TITLE: <short catchy title>
            CAPTION: <engaging 1-2 sentence caption>
            HASHTAGS: <5 relevant hashtags separated by spaces>
        """.trimIndent()
        val raw = runWithFallback(preferredModel, null) { model, _ ->
            model.generateContent(prompt).text.orEmpty().trim()
        }
        val title = Regex("TITLE:\\s*(.+)", RegexOption.IGNORE_CASE).find(raw)?.groupValues?.get(1)?.trim()
            .orEmpty().ifBlank { fileName.substringBeforeLast('.').replace('_', ' ').trim() }
        val caption = Regex("CAPTION:\\s*(.+)", RegexOption.IGNORE_CASE).find(raw)?.groupValues?.get(1)?.trim()
            .orEmpty().ifBlank { "Sharing $title — prepared with ULTRON." }
        val hashtags = Regex("HASHTAGS:\\s*(.+)", RegexOption.IGNORE_CASE).find(raw)?.groupValues?.get(1)?.trim()
            .orEmpty().ifBlank { "#ultron #video #reels #android #trending" }
        Triple(title, caption, hashtags)
    }

    /**
     * Chooses the single safest next UI action for the closed-loop autonomous screen agent
     * using the live numbered UI element map from AccessibilityService.
     */
    suspend fun chooseNextScreenAction(
        goal: String,
        stepNumber: Int,
        screenReport: ScreenIntelligenceReport,
        history: List<String>,
        preferredModel: String = MODEL_FLASH_LITE
    ): ScreenAgentDecision = withContext(Dispatchers.IO) {
        val historyBlock = if (history.isEmpty()) "None yet." else history.takeLast(5).joinToString("\n") { "- $it" }
        val prompt = """
            You are ULTRON's real-time Android Screen Navigation Agent.
            USER GOAL: $goal
            STEP: $stepNumber of 6
            ACTIVE APP: ${screenReport.activePackage.ifBlank { "Unknown" }} (${screenReport.windowTitle})
            VISIBLE INTERACTIVE ELEMENTS:
            ${screenReport.interactiveMap}
            PREVIOUS ACTIONS:
            $historyBlock

            Choose EXACTLY ONE next safe action. Never pay money, delete important data, or send private messages without user approval (return NEEDS_USER instead).
            Respond in EXACTLY 3 lines:
            ACTION: CLICK_TEXT|TYPE_TEXT|SCROLL_DOWN|SCROLL_UP|BACK|WAIT|DONE|NEEDS_USER|ABORT
            TARGET: <exact button text for CLICK_TEXT, text to type for TYPE_TEXT, otherwise empty>
            REASON: <short concise explanation>
        """.trimIndent()
        val raw = runWithFallback(preferredModel, null) { model, _ ->
            model.generateContent(prompt).text.orEmpty().trim()
        }
        UltronScreenIntelligence.parseDecision(raw)
    }

    /**
     * Summarizes top DuckDuckGo web search results concisely using the active AI model,
     * falling back cleanly to result snippets if AI summarization is unavailable.
     */
    suspend fun summarizeWebSearchResults(
        query: String,
        results: List<WebSearchResultItem>,
        preferredModel: String = MODEL_FLASH_LITE
    ): String = withContext(Dispatchers.IO) {
        if (results.isEmpty()) return@withContext "No results found for \"$query\"."
        val formatted = results.take(5).mapIndexed { i, r ->
            "${i + 1}. ${r.title}\nURL: ${r.url}\nSnippet: ${r.snippet}"
        }.joinToString("\n\n")
        val prompt = """
            Summarize these top web search results for the query "$query" in 2-3 clear, accurate sentences.
            Use ONLY the provided snippets; do not invent facts, URLs, or emojis.
            
            $formatted
        """.trimIndent()
        runCatching {
            runWithFallback(preferredModel, null) { model, _ ->
                model.generateContent(prompt).text.orEmpty().trim()
            }
        }.getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: results.take(3).joinToString(" ") { r ->
                "${r.title}: ${r.snippet.ifBlank { r.url }}"
            }.take(420)
    }

    /**
     * Generates a 5-line summary + main bullet points for an extracted PDF/Word/text document,
     * falling back cleanly to the offline extractive summarizer if AI is unavailable.
     */
    suspend fun summarizeDocumentText(
        fileName: String,
        extractedText: String,
        preferredModel: String = MODEL_FLASH_LITE
    ): DocumentSummaryResult = withContext(Dispatchers.IO) {
        val snippet = extractedText.take(12_000)
        val prompt = """
            Read this document named "$fileName" and summarize it strictly from the provided text.
            Respond in EXACTLY this format (no emojis, no markdown stars):
            SUMMARY:
            1. <line 1>
            2. <line 2>
            3. <line 3>
            4. <line 4>
            5. <line 5>
            MAIN_POINTS:
            - <key point 1>
            - <key point 2>
            - <key point 3>
            - <key point 4>
            
            DOCUMENT TEXT:
            $snippet
        """.trimIndent()
        val raw = runCatching {
            runWithFallback(preferredModel, null) { model, _ ->
                model.generateContent(prompt).text.orEmpty().trim()
            }
        }.getOrNull().orEmpty()

        if (raw.isBlank()) {
            return@withContext UltronDocSummaryEngine.buildLocalFiveLineSummary(fileName, extractedText)
        }
        val summaryPart = raw.substringAfter("SUMMARY:", raw).substringBefore("MAIN_POINTS:")
        val pointsPart = if ("MAIN_POINTS:" in raw) raw.substringAfter("MAIN_POINTS:") else ""
        val lines = summaryPart.lines()
            .map { it.replace(Regex("^\\s*\\d+[.)]\\s*"), "").trim() }
            .filter { it.isNotBlank() }
            .take(5)
        val points = pointsPart.lines()
            .map { it.replace(Regex("^\\s*[-•*]\\s*"), "").trim() }
            .filter { it.isNotBlank() }
            .take(5)

        if (lines.isEmpty()) {
            UltronDocSummaryEngine.buildLocalFiveLineSummary(fileName, extractedText)
        } else {
            DocumentSummaryResult(
                fileName = fileName,
                extractedCharCount = extractedText.length,
                summaryLines = lines,
                mainPoints = points,
                formatted = UltronDocSummaryEngine.formatSummary(fileName, lines, points)
            )
        }
    }

    suspend fun generateDeepResearchSubQuestions(
        topic: String,
        preferredModel: String = MODEL_FLASH_LITE
    ): List<String> = withContext(Dispatchers.IO) {
        val prompt = """
            Break this research topic into EXACTLY 3 focused web-search sub-questions.
            Return ONLY 3 short lines (one question per line, no numbering, no emojis):
            TOPIC: $topic
        """.trimIndent()
        val raw = runCatching {
            runWithFallback(preferredModel, null) { model, _ ->
                model.generateContent(prompt).text.orEmpty().trim()
            }
        }.getOrNull().orEmpty()
        raw.lines()
            .map { it.replace(Regex("^\\s*[-•*\\d.)]+\\s*"), "").trim() }
            .filter { it.length >= 6 }
            .take(3)
            .ifEmpty { UltronDeepResearchEngine.buildFallbackSubQuestions(topic) }
    }

    suspend fun synthesizeDeepResearchReport(
        topic: String,
        subQuestions: List<String>,
        evidence: String,
        sources: List<WebSearchResultItem>,
        preferredModel: String = MODEL_HYDROGEN
    ): DeepResearchReport = withContext(Dispatchers.IO) {
        val prompt = """
            Create a structured deep research report for "$topic" using ONLY the evidence below.
            Respond in EXACTLY this plain format (no markdown stars, no emojis):
            SUMMARY:
            <3-4 clear sentences>
            KEY_POINTS:
            - <point 1>
            - <point 2>
            - <point 3>
            - <point 4>
            - <point 5>
            
            EVIDENCE:
            $evidence
        """.trimIndent()
        val raw = runCatching {
            runWithFallback(preferredModel, null) { model, _ ->
                model.generateContent(prompt).text.orEmpty().trim()
            }
        }.getOrNull().orEmpty()

        if (raw.isBlank()) {
            return@withContext UltronDeepResearchEngine.buildOfflineReport(topic, subQuestions, sources)
        }
        val summary = raw.substringAfter("SUMMARY:", raw)
            .substringBefore("KEY_POINTS:")
            .trim()
        val points = if ("KEY_POINTS:" in raw) {
            raw.substringAfter("KEY_POINTS:")
                .lines()
                .map { it.replace(Regex("^\\s*[-•*\\d.)]+\\s*"), "").trim() }
                .filter { it.isNotBlank() }
                .take(5)
        } else emptyList()

        if (summary.isBlank()) {
            UltronDeepResearchEngine.buildOfflineReport(topic, subQuestions, sources)
        } else {
            DeepResearchReport(topic, subQuestions, summary, points, sources)
        }
    }

    suspend fun writeDailyJournalParagraph(
        snapshot: DailyJournalSnapshot,
        preferredModel: String = MODEL_FLASH_LITE
    ): String = withContext(Dispatchers.IO) {
        val prompt = """
            Write a warm, clear, factual ONE-PARAGRAPH daily journal summary (3-5 sentences) from today's activity log below. Do not invent events.
            
            ${snapshot.rawBullets}
        """.trimIndent()
        runCatching {
            runWithFallback(preferredModel, null) { model, _ ->
                model.generateContent(prompt).text.orEmpty().trim()
            }
        }.getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: UltronDailyJournalEngine.buildFallbackParagraph(snapshot)
    }

    suspend fun verifyFactCheckClaim(
        claim: String,
        sources: List<WebSearchResultItem>,
        preferredModel: String = MODEL_HYDROGEN
    ): FactCheckResult = withContext(Dispatchers.IO) {
        val formattedSources = sources.take(3).mapIndexed { i, s ->
            "${i + 1}. ${s.title} (${s.url}): ${s.snippet}"
        }.joinToString("\n")
        val prompt = """
            Fact-check this claim using ONLY the 3 sources below. Respond in EXACTLY 2 lines:
            VERDICT: TRUE or FALSE or UNCLEAR
            REASON: <1-2 concise sentences citing the source evidence>
            
            CLAIM: $claim
            SOURCES:
            $formattedSources
        """.trimIndent()
        val raw = runCatching {
            runWithFallback(preferredModel, null) { model, _ ->
                model.generateContent(prompt).text.orEmpty().trim()
            }
        }.getOrNull().orEmpty()
        if (raw.isBlank()) {
            FactCheckResult(claim, "UNCLEAR", "Insufficient AI verification; inspect the 3 linked sources below.", sources.take(3))
        } else {
            UltronFactCheckEngine.parseVerdictOutput(claim, raw, sources)
        }
    }

    suspend fun translateShortTurn(
        text: String,
        sourceLang: String,
        targetLang: String,
        preferredModel: String = MODEL_FLASH_LITE
    ): String = withContext(Dispatchers.IO) {
        val srcName = UltronLiveTranslateEngine.languageDisplayName(sourceLang)
        val dstName = UltronLiveTranslateEngine.languageDisplayName(targetLang)
        val prompt = """
            Translate this spoken line naturally from $srcName to $dstName. Output ONLY the translated sentence, nothing else:
            $text
        """.trimIndent()
        runCatching {
            runWithFallback(preferredModel, null) { model, _ ->
                model.generateContent(prompt).text.orEmpty().trim()
            }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: text
    }

    suspend fun generateSocialPostOptions(
        profile: SocialProfile,
        platform: SocialPlatform,
        topic: String,
        goal: String,
        research: SocialResearchSummary,
        preferredModel: String = MODEL_FLASH_LITE
    ): List<SocialPostOption> = withContext(Dispatchers.IO) {
        val fallback = UltronSocialManagerEngine.generateFallbackPostOptions(profile, platform, topic, goal)
        val lang = profile.language.ifBlank { "Banglish" }
        val prompt = """
            You are an expert social media strategist for ${platform.displayName}.
            Brand profile:
            - Page: ${profile.pageName.ifBlank { "Creator Page" }}
            - Niche: ${profile.niche.ifBlank { topic.ifBlank { "General Tips" } }}
            - Audience: ${profile.audience.ifBlank { "General mobile users" }}
            - Tone: ${profile.tone.ifBlank { "informative" }}
            - Language: $lang
            - Goal: $goal
            Research notes:
            - Trending: ${research.trendingBullet}
            - Past performance: ${research.historyBullet}
            - Avoid: ${research.avoidBullet}
            Requested topic: ${topic.ifBlank { profile.niche.ifBlank { "high-engagement practical tip" } }}

            Return ONLY a valid JSON array with exactly 3 objects, each having keys:
            "hook", "caption" (3-5 short lines with \n breaks), "cta", "hashtags" (array of 8-12 strings starting with #), "imageIdea", "bestTime", "language", "viralScore" (integer 0-100), "viralReason" (1 crisp sentence).
            No markdown fences, no commentary.
        """.trimIndent()

        val raw = runCatching {
            runWithFallback(preferredModel, null) { model, _ ->
                model.generateContent(prompt).text.orEmpty().trim()
            }
        }.getOrNull().orEmpty()

        if (raw.isBlank()) fallback else UltronSocialManagerEngine.parsePostOptionsJson(raw, fallback)
    }

    suspend fun generateSocialUtilityText(
        prompt: String,
        preferredModel: String = MODEL_FLASH_LITE,
        fallback: String
    ): String = withContext(Dispatchers.IO) {
        runCatching {
            runWithFallback(preferredModel, null) { model, _ ->
                model.generateContent(prompt).text.orEmpty().trim()
            }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: fallback
    }

    companion object {
        const val MODEL_HYDROGEN = "gemini-4-hydrogen"
        const val MODEL_FLASH_LITE = "gemini-3.5-flash-lite"
        const val MODEL_FLASH_38 = "gemini-3.8-flash"
        const val MODEL_IMAGE_FAST = "gemini-nano-banana-2.1"
        const val MODEL_IMAGE_PRO = "gemini-3-pro-image"

        private val ACTION_REGEX = Regex("\\[\\[ACTION:([A-Z_]+)\\|([^]]+)]]")
        private val ACTION_STRIP_REGEX = Regex("\\[\\[ACTION:[^]]+]]")

        fun resolveModelName(preferredModel: String): String {
            return when (preferredModel.trim()) {
                MODEL_HYDROGEN -> MODEL_HYDROGEN
                MODEL_FLASH_LITE -> MODEL_FLASH_LITE
                MODEL_FLASH_38 -> MODEL_FLASH_38
                else -> MODEL_HYDROGEN
            }
        }

        fun thinkingLevelForModel(modelName: String): ThinkingLevel {
            return when (modelName) {
                MODEL_FLASH_LITE -> ThinkingLevel.MINIMAL
                // gemini-4-hydrogen and gemini-3.8-flash reject MINIMAL with HTTP 400
                else -> ThinkingLevel.LOW
            }
        }

        fun extractActions(raw: String): List<ParsedJarvisAction> {
            return ACTION_REGEX.findAll(raw).map { m ->
                ParsedJarvisAction(
                    type = m.groupValues[1].trim(),
                    payload = m.groupValues[2].trim()
                )
            }.toList()
        }

        fun stripActionTags(raw: String): String {
            return raw.replace(ACTION_STRIP_REGEX, "").trim()
        }

        /**
         * Strips completed [[ACTION:...]] tags AND hides any incomplete trailing "[[..." bracket
         * sequence so partial action tokens never flicker in the streaming UI bubble.
         */
        fun stripStreamingActionTags(raw: String): String {
            val withoutComplete = raw.replace(ACTION_STRIP_REGEX, "")
            val openBracketIdx = withoutComplete.lastIndexOf("[[")
            val cleaned = if (openBracketIdx >= 0 && withoutComplete.indexOf("]]", openBracketIdx) < 0) {
                withoutComplete.substring(0, openBracketIdx)
            } else if (withoutComplete.endsWith("[")) {
                withoutComplete.dropLast(1)
            } else {
                withoutComplete
            }
            return cleaned.trim()
        }
    }
}
