package com.example.engine

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.example.BuildConfig
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID

enum class InputSource { VOICE, TEXT, SCREEN, SHORTCUT, AUTOMATION, NOTIFICATION }

enum class LanguageProfile(val code: String, val label: String) {
    ENGLISH("en", "English"),
    BENGALI("bn", "Bengali"),
    ROMAN_BENGALI("bn-Latn", "Roman Bengali"),
    HINDI("hi", "Hindi"),
    HINGLISH("hi-Latn", "Hinglish"),
    MIXED("mixed", "Mixed Multilingual")
}

data class BrainInput(
    val rawText: String,
    val normalizedText: String,
    val source: InputSource,
    val detectedLanguage: LanguageProfile,
    val timestampMs: Long = System.currentTimeMillis()
)

data class BrainContextSnapshot(
    val activeWindow: UltronFloatingWindowType? = null,
    val openWindowCount: Int = 0,
    val isAudioPlaying: Boolean = false,
    val currentTrackTitle: String = "",
    val isVideoPlaying: Boolean = false,
    val selectedFileName: String = "",
    val lastOpenedApp: String = "",
    val lastSearchQuery: String = "",
    val isOnline: Boolean = true,
    val language: LanguageProfile = LanguageProfile.ENGLISH
)

enum class BrainIntentKind {
    MEDIA_PLAY,
    MEDIA_STOP,
    VIDEO_PLAY,
    WINDOW_CONTROL,
    APP_LAUNCH,
    FILE_OPERATION,
    WEB_RESEARCH,
    DEVICE_SETTING,
    SCREEN_VISION,
    NOTIFICATION_QUERY,
    MEMORY_QUERY,
    AUTOMATION_RUN,
    CUSTOMIZATION,
    CONVERSATION
}

data class RecognizedIntent(
    val kind: BrainIntentKind,
    val confidence: Float,
    val target: String,
    val requiresNetwork: Boolean,
    val isSensitive: Boolean = false,
    val summary: String
)

enum class PlanStepStatus { PENDING, RUNNING, VERIFIED, FAILED, SKIPPED }

data class PlannedActionStep(
    val stepId: String = UUID.randomUUID().toString().take(8),
    val order: Int,
    val toolName: String,
    val description: String,
    val requiresNetwork: Boolean,
    val requiresVerification: Boolean = true,
    val status: PlanStepStatus = PlanStepStatus.PENDING,
    val verificationNote: String = ""
)

data class ExecutionPlan(
    val planId: String = UUID.randomUUID().toString().take(10),
    val goal: String,
    val intent: RecognizedIntent,
    val steps: List<PlannedActionStep>,
    val canRunOffline: Boolean,
    val fallbackSuggestion: String = ""
)

data class ActionVerificationResult(
    val actionName: String,
    val verified: Boolean,
    val evidence: String,
    val recoveryHint: String = ""
)

data class PluginDescriptor(
    val id: String,
    val name: String,
    val category: String,
    val description: String,
    val requiredPermission: String,
    val enabled: Boolean,
    val builtIn: Boolean = true
)

data class UpdateCompatibilityInfo(
    val versionName: String,
    val versionCode: Int,
    val roomSchemaVersion: Int,
    val minSdk: Int,
    val targetSdk: Int,
    val updatePolicyNote: String
)

/**
 * 1. Input Manager — normalizes input across voice/text/shortcut and detects
 * English, Bengali, Roman Bengali, Hindi, Hinglish, and mixed-language utterances.
 */
object UltronInputManager {
    private val romanBengaliMarkers = setOf(
        "ami", "tumi", "ekta", "koro", "kothay", "banao", "chalao", "bondho",
        "gaan", "amar", "tomar", "ki", "kemon", "kobe", "shono", "kholo", "dekhaw",
        "bangla", "eta", "hocche", "jeno", "hoy", "rokom", "chai", "bolo", "darun",
        "jalo", "jwalo", "korna", "bajabe", "tolo", "pathao", "muche"
    )
    private val hinglishMarkers = setOf(
        "mera", "meri", "tum", "kya", "kaise", "karo", "batao", "bajao", "chalo",
        "band", "kholo", "dikhao", "gaana", "nahi", "hain", "mein", "aur", "acha",
        "lagao", "barhao", "badhao", "raha", "hoon", "chala", "bhejo", "kar"
    )

    fun process(raw: String, source: InputSource): BrainInput {
        val normalized = raw.trim().replace(Regex("\\s+"), " ")
        val lang = detectLanguage(normalized)
        return BrainInput(
            rawText = raw,
            normalizedText = normalized,
            source = source,
            detectedLanguage = lang
        )
    }

    fun detectLanguage(text: String): LanguageProfile {
        if (text.isBlank()) return LanguageProfile.ENGLISH
        val hasBengaliScript = text.any { it in '\u0980'..'\u09FF' }
        val hasDevanagari = text.any { it in '\u0900'..'\u097F' }
        val hasLatin = text.any { it in 'a'..'z' || it in 'A'..'Z' }
        if ((hasBengaliScript || hasDevanagari) && hasLatin) return LanguageProfile.MIXED
        if (hasBengaliScript) return LanguageProfile.BENGALI
        if (hasDevanagari) return LanguageProfile.HINDI

        val tokens = text.lowercase().split(Regex("[^a-z]+")).filter { it.isNotBlank() }.toSet()
        val bnHits = tokens.count { it in romanBengaliMarkers }
        val hiHits = tokens.count { it in hinglishMarkers }
        return when {
            bnHits > 0 && hiHits > 0 -> LanguageProfile.MIXED
            bnHits > 0 -> LanguageProfile.ROMAN_BENGALI
            hiHits > 0 -> LanguageProfile.HINGLISH
            else -> LanguageProfile.ENGLISH
        }
    }
}

/**
 * 2. Intent Recognition Engine — fast deterministic classification paired with
 * BrainContextSnapshot for follow-up disambiguation.
 */
object UltronIntentRecognitionEngine {
    fun recognize(input: BrainInput, context: BrainContextSnapshot): RecognizedIntent {
        val q = input.normalizedText.lowercase()
        return when {
            q in setOf("stop music", "stop the music", "stop audio", "pause music") ||
                Regex("\\b(stop|kill|bondho)\\s+(the\\s+)?(music|song|audio|track|gaan)\\b").containsMatchIn(q) ->
                RecognizedIntent(BrainIntentKind.MEDIA_STOP, 0.96f, "MEDIA_PLAYER", false, summary = "Stop audio playback")

            Regex("\\b(youtube|video|trailer|watch)\\b").containsMatchIn(q) ||
                (q in setOf("fullscreen", "full screen", "make it full screen") && context.isVideoPlaying) ->
                RecognizedIntent(BrainIntentKind.VIDEO_PLAY, 0.9f, context.currentTrackTitle.ifBlank { q }, true, summary = "Play or control video")

            Regex("\\b(play|chalao|bajao)\\s+.*(song|music|gaan|track|playlist)\\b").containsMatchIn(q) ||
                (q in setOf("next", "previous", "skip") && context.isAudioPlaying) ->
                RecognizedIntent(BrainIntentKind.MEDIA_PLAY, 0.92f, q, false, summary = "Play or control music")

            Regex("\\b(close|minimize|maximize|move|snap|resize|center)\\b.*(window|panel|browser|player|editor|calculator|search)").containsMatchIn(q) ||
                q in setOf("close this window", "close all windows", "open search") ->
                RecognizedIntent(BrainIntentKind.WINDOW_CONTROL, 0.95f, context.activeWindow?.name ?: "ACTIVE", false, summary = "Manage floating window")

            Regex("\\b(what is on my screen|read this page|explain this error|click the|find the button|scan screen|screenshot)\\b").containsMatchIn(q) ->
                RecognizedIntent(BrainIntentKind.SCREEN_VISION, 0.91f, "SCREEN", true, summary = "Analyze visible screen")

            Regex("\\b(notification|messages did i receive|whatsapp notification|unread)\\b").containsMatchIn(q) ->
                RecognizedIntent(BrainIntentKind.NOTIFICATION_QUERY, 0.9f, "NOTIFICATIONS", false, summary = "Read or summarize notifications")

            Regex("\\b(delete|remove|erase|format)\\b.*(file|folder|document|photo|video|backup)").containsMatchIn(q) ->
                RecognizedIntent(BrainIntentKind.FILE_OPERATION, 0.92f, q, false, isSensitive = true, summary = "Sensitive file deletion")

            Regex("\\b(find|search|rename|move|create folder|organize|duplicate|mp3|pdf|xlsx|docx)\\b").containsMatchIn(q) ||
                (q.contains("rename it") && context.selectedFileName.isNotBlank()) ->
                RecognizedIntent(BrainIntentKind.FILE_OPERATION, 0.86f, context.selectedFileName.ifBlank { q }, false, summary = "Local file operation")

            Regex("\\b(wifi|wi-fi|bluetooth|brightness|volume|flashlight|torch|battery|rotation|timeout|display)\\b").containsMatchIn(q) ->
                RecognizedIntent(BrainIntentKind.DEVICE_SETTING, 0.9f, q, false, summary = "Device setting control")

            Regex("\\b(open|launch|switch to)\\s+[a-z0-9]").containsMatchIn(q) ->
                RecognizedIntent(BrainIntentKind.APP_LAUNCH, 0.84f, q, false, summary = "Launch installed application")

            Regex("\\b(remember|memory|what did i ask|history|forget)\\b").containsMatchIn(q) ->
                RecognizedIntent(BrainIntentKind.MEMORY_QUERY, 0.85f, q, false, summary = "Query or update memory")

            Regex("\\b(automation|routine|schedule|every day|remind me)\\b").containsMatchIn(q) ->
                RecognizedIntent(BrainIntentKind.AUTOMATION_RUN, 0.84f, q, false, summary = "Create or run automation")

            Regex("\\b(change avatar|switch avatar|eyes?\\s+(blue|red|green|gold|white|cyan|purple)|theme)\\b").containsMatchIn(q) ->
                RecognizedIntent(BrainIntentKind.CUSTOMIZATION, 0.92f, q, false, summary = "Customize avatar or HUD theme")

            Regex("\\b(search|research|latest news|wikipedia|compare|fact check|who is|what is)\\b").containsMatchIn(q) ->
                RecognizedIntent(BrainIntentKind.WEB_RESEARCH, 0.82f, q, true, summary = "Web research and citation")

            else ->
                RecognizedIntent(BrainIntentKind.CONVERSATION, 0.7f, q, true, summary = "Natural conversation")
        }
    }
}

/**
 * 3. Task Planner — produces verifiable multi-step plans with offline awareness.
 */
object UltronTaskPlanner {
    fun buildPlan(input: BrainInput, intent: RecognizedIntent, context: BrainContextSnapshot): ExecutionPlan {
        val steps = when (intent.kind) {
            BrainIntentKind.VIDEO_PLAY -> listOf(
                PlannedActionStep(order = 1, toolName = "WindowManager", description = "Open Video Theater window", requiresNetwork = false),
                PlannedActionStep(order = 2, toolName = "UniversalSearch", description = "Search requested video online", requiresNetwork = true),
                PlannedActionStep(order = 3, toolName = "MediaEngine", description = "Load embed or native player", requiresNetwork = true),
                PlannedActionStep(order = 4, toolName = "ActionVerifier", description = "Verify video state active", requiresNetwork = false)
            )
            BrainIntentKind.MEDIA_STOP -> listOf(
                PlannedActionStep(order = 1, toolName = "MediaEngine", description = "Stop MediaController and fallback ExoPlayer", requiresNetwork = false),
                PlannedActionStep(order = 2, toolName = "ActionVerifier", description = "Verify isPlaying == false & track cleared", requiresNetwork = false)
            )
            BrainIntentKind.WINDOW_CONTROL -> listOf(
                PlannedActionStep(order = 1, toolName = "WindowManager", description = "Apply window lifecycle or bounds update", requiresNetwork = false),
                PlannedActionStep(order = 2, toolName = "ActionVerifier", description = "Verify registry state matches target", requiresNetwork = false)
            )
            BrainIntentKind.FILE_OPERATION -> listOf(
                PlannedActionStep(order = 1, toolName = "SecurityManager", description = if (intent.isSensitive) "Require explicit user confirmation" else "Validate scoped SAF/Vault path", requiresNetwork = false),
                PlannedActionStep(order = 2, toolName = "FileManager", description = "Execute local file operation", requiresNetwork = false),
                PlannedActionStep(order = 3, toolName = "ActionVerifier", description = "Verify target file exists or moved", requiresNetwork = false)
            )
            BrainIntentKind.WEB_RESEARCH -> listOf(
                PlannedActionStep(order = 1, toolName = "LiveWebIntel", description = "Query web & Wikipedia sources", requiresNetwork = true),
                PlannedActionStep(order = 2, toolName = "AiEngine", description = "Synthesize cited summary", requiresNetwork = true)
            )
            BrainIntentKind.SCREEN_VISION -> listOf(
                PlannedActionStep(order = 1, toolName = "AccessibilityVision", description = "Inspect user-authorized screen tree or capture", requiresNetwork = false),
                PlannedActionStep(order = 2, toolName = "AiEngine", description = "Interpret visible UI and answer", requiresNetwork = true)
            )
            else -> listOf(
                PlannedActionStep(order = 1, toolName = "AiOrchestrator", description = "Route request to specialist agent", requiresNetwork = intent.requiresNetwork)
            )
        }
        val canRunOffline = steps.none { it.requiresNetwork }
        val fallback = if (!context.isOnline && !canRunOffline) {
            "Offline mode active: local apps, files, media, and desktop windows remain available while online AI/search waits for connectivity."
        } else ""
        return ExecutionPlan(
            goal = input.normalizedText,
            intent = intent,
            steps = steps,
            canRunOffline = canRunOffline,
            fallbackSuggestion = fallback
        )
    }
}

/**
 * 4. Action Verifier — provides real evidence before reporting any critical action succeeded.
 */
object UltronActionVerifier {
    fun verifyFileExists(file: File): ActionVerificationResult {
        val ok = file.exists() && file.canRead()
        return ActionVerificationResult(
            actionName = "FILE_VERIFY",
            verified = ok,
            evidence = if (ok) "Verified ${file.name} (${file.length()} bytes) at ${file.absolutePath}" else "Missing or unreadable: ${file.absolutePath}",
            recoveryHint = if (ok) "" else "Check SAF folder grant or available storage."
        )
    }

    fun verifyWindowClosed(
        type: UltronFloatingWindowType,
        activeRegistry: Map<UltronFloatingWindowType, UltronFloatingWindowState>
    ): ActionVerificationResult {
        val removed = !activeRegistry.containsKey(type)
        return ActionVerificationResult(
            actionName = "WINDOW_CLOSE_VERIFY",
            verified = removed,
            evidence = if (removed) "${type.title} removed from active window registry." else "${type.title} is still present in registry.",
            recoveryHint = if (removed) "" else "Retry closing from Window Switcher."
        )
    }

    fun verifyAudioStopped(isPlaying: Boolean, hasActiveTrack: Boolean): ActionVerificationResult {
        val ok = !isPlaying && !hasActiveTrack
        return ActionVerificationResult(
            actionName = "AUDIO_STOP_VERIFY",
            verified = ok,
            evidence = if (ok) "Audio playback stopped and active track cleared." else "Playback still active (isPlaying=$isPlaying, hasTrack=$hasActiveTrack).",
            recoveryHint = if (ok) "" else "Tap Stop on the persistent mini-player to release audio."
        )
    }

    fun verifyPackageLaunchable(context: Context, packageName: String): ActionVerificationResult {
        val intent = runCatching { context.packageManager.getLaunchIntentForPackage(packageName) }.getOrNull()
        val ok = intent != null && intent.resolveActivity(context.packageManager) != null
        return ActionVerificationResult(
            actionName = "APP_LAUNCH_VERIFY",
            verified = ok,
            evidence = if (ok) "Launch intent verified for $packageName." else "No launcher activity found for $packageName.",
            recoveryHint = if (ok) "" else "Verify the app is installed and enabled."
        )
    }
}

/**
 * 5. Security Manager — sanitizes logs/backups so secrets/OTPs/API keys never leak,
 * and handles salted SHA-256 PIN verification locally.
 */
object UltronSecurityManager {
    private val secretPatterns = listOf(
        Regex("AIza[0-9A-Za-z\\-_]{20,}"),
        Regex("(?i)(api[_-]?key|token|password|secret|bearer)\\s*[:=]\\s*[\"']?[0-9A-Za-z\\-_.]{8,}[\"']?")
    )

    fun sanitizeForLogOrBackup(text: String): String {
        var cleaned = JarvisTools.redactSensitiveCodes(text)
        secretPatterns.forEach { rx ->
            cleaned = cleaned.replace(rx, "[REDACTED_SECRET]")
        }
        return cleaned
    }

    fun hashPinWithSalt(pin: String, saltHex: String = generateSaltHex()): String {
        val md = MessageDigest.getInstance("SHA-256")
        val digest = md.digest("$saltHex:$pin".toByteArray(Charsets.UTF_8))
        return "$saltHex:${digest.joinToString("") { "%02x".format(it) }}"
    }

    fun verifyPin(pin: String, storedSaltAndHash: String): Boolean {
        val parts = storedSaltAndHash.split(":", limit = 2)
        if (parts.size != 2 || parts[0].isBlank()) return false
        return MessageDigest.isEqual(
            hashPinWithSalt(pin, parts[0]).toByteArray(Charsets.UTF_8),
            storedSaltAndHash.toByteArray(Charsets.UTF_8)
        )
    }

    private fun generateSaltHex(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }
}

/**
 * 6. Modular Plugin & Tool Registry — allows toggling built-in ULTRON capability modules
 * with zero dynamic code loading (Google Play compliant).
 */
class UltronPluginRegistry(context: Context) {
    private val prefs = context.getSharedPreferences("ultron_plugins", Context.MODE_PRIVATE)

    private val defaultPlugins = listOf(
        PluginDescriptor("voice_core", "Multilingual Voice Engine", "Voice", "Speech recognition, TTS, barge-in, wake-word standby", "RECORD_AUDIO", true),
        PluginDescriptor("screen_vision", "Screen & Accessibility Vision", "Vision", "UI tree reading, element detection, CameraX vision", "Accessibility / CAMERA", true),
        PluginDescriptor("media_studio", "Media & AI Music Studio", "Media", "ExoPlayer Media3, WAV synth, Video Theater", "FOREGROUND_SERVICE_MEDIA_PLAYBACK", true),
        PluginDescriptor("web_intel", "Internet Research Engine", "Research", "Web search, Wikipedia summaries, source citations", "INTERNET", true),
        PluginDescriptor("file_intel", "Document & File Intelligence", "Files", "SAF vault, duplicate scan, AI file summary", "SAF Picker (Zero broad storage)", true),
        PluginDescriptor("notif_intel", "Notification Intelligence", "Alerts", "Risk scoring, summarization, quiet hours", "Notification Listener", true),
        PluginDescriptor("automation_wm", "Workflow Automation Engine", "Automation", "WorkManager scheduled routines & history", "POST_NOTIFICATIONS", true),
        PluginDescriptor("freeform_win", "Android Freeform Launcher", "Desktop", "Launches compatible Android apps in freeform bounds", "OS Freeform / Developer Options", true)
    )

    fun listPlugins(): List<PluginDescriptor> = defaultPlugins.map { plugin ->
        plugin.copy(enabled = prefs.getBoolean("plugin_${plugin.id}", plugin.enabled))
    }

    fun setPluginEnabled(pluginId: String, enabled: Boolean) {
        prefs.edit().putBoolean("plugin_$pluginId", enabled).apply()
    }

    fun isPluginEnabled(pluginId: String): Boolean =
        prefs.getBoolean("plugin_$pluginId", true)
}

/**
 * 7. Update & Compatibility Checker — honest version metadata without claiming silent APK installs.
 */
object UltronUpdateInspector {
    fun getInfo(context: Context, roomSchemaVersion: Int = 6): UpdateCompatibilityInfo {
        val pkgInfo = runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }.getOrNull()
        val versionName = pkgInfo?.versionName ?: BuildConfig.VERSION_NAME
        val versionCode = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            pkgInfo?.longVersionCode?.toInt() ?: BuildConfig.VERSION_CODE
        } else {
            @Suppress("DEPRECATION")
            pkgInfo?.versionCode ?: BuildConfig.VERSION_CODE
        }
        return UpdateCompatibilityInfo(
            versionName = versionName,
            versionCode = versionCode,
            roomSchemaVersion = roomSchemaVersion,
            minSdk = 24,
            targetSdk = 37,
            updatePolicyNote = "Android prohibits silent background APK self-installation. Updates use the standard system installer while preserving Room v$roomSchemaVersion data and DataStore preferences."
        )
    }
}
