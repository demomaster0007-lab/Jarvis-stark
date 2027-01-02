package com.example.engine

import org.json.JSONArray
import org.json.JSONObject

enum class ActionRiskTier {
    SAFE,
    EXPLICIT_DIRECT,
    RISKY_CONFIRM_ONCE,
    BLOCKED_SUPPRESSED
}

enum class SafetyActionClass(
    val displayLabel: String,
    val alwaysRequiresConfirm: Boolean = false
) {
    SAFE_UTILITY("action", false),
    DIAL_CALL("call", false),
    SMS_DRAFT("SMS draft", false),
    WHATSAPP_DRAFT("WhatsApp draft", false),
    WHATSAPP_SEND("WhatsApp send", false),
    EMAIL_DRAFT("email draft", false),
    GMAIL_SEND("Gmail send", false),
    DELETE_FILE("file delete", false),
    PAYMENT_UPI("payment / UPI transfer", true),
    DELETE_BULK("bulk delete / folder wipe", true),
    UNINSTALL_APP("app uninstall", true),
    BROADCAST_SEND("message broadcast to multiple people", true),
    SHARE_DATA("personal data share", true),
    SYSTEM_RESET("format or factory reset", true),
    EXTERNAL_APK("external APK install", true),
    ACCOUNT_CHANGE("account or password change", true)
}

enum class VoiceConfirmDecision {
    CONFIRM,
    CANCEL,
    UNCLEAR
}

data class SafetyRuleState(
    val alwaysAllowClasses: Set<String> = emptySet(),
    val suppressedClasses: Set<String> = emptySet(),
    val confirmCounts: Map<String, Int> = emptyMap(),
    val cancelCounts: Map<String, Int> = emptyMap()
) {
    fun toJson(): String {
        val allowArr = JSONArray().apply { alwaysAllowClasses.sorted().forEach(::put) }
        val suppArr = JSONArray().apply { suppressedClasses.sorted().forEach(::put) }
        val confObj = JSONObject().apply { confirmCounts.forEach { (k, v) -> put(k, v) } }
        val cancObj = JSONObject().apply { cancelCounts.forEach { (k, v) -> put(k, v) } }
        return JSONObject()
            .put("alwaysAllow", allowArr)
            .put("suppressed", suppArr)
            .put("confirmCounts", confObj)
            .put("cancelCounts", cancObj)
            .toString()
    }

    companion object {
        fun fromJson(raw: String): SafetyRuleState {
            if (raw.isBlank()) return SafetyRuleState()
            return runCatching {
                val obj = JSONObject(raw)
                val allow = mutableSetOf<String>()
                obj.optJSONArray("alwaysAllow")?.let { arr ->
                    for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotBlank() }?.let(allow::add)
                }
                val supp = mutableSetOf<String>()
                obj.optJSONArray("suppressed")?.let { arr ->
                    for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotBlank() }?.let(supp::add)
                }
                val conf = mutableMapOf<String, Int>()
                obj.optJSONObject("confirmCounts")?.let { co ->
                    val it = co.keys()
                    while (it.hasNext()) {
                        val k = it.next()
                        conf[k] = co.optInt(k, 0)
                    }
                }
                val canc = mutableMapOf<String, Int>()
                obj.optJSONObject("cancelCounts")?.let { co ->
                    val it = co.keys()
                    while (it.hasNext()) {
                        val k = it.next()
                        canc[k] = co.optInt(k, 0)
                    }
                }
                SafetyRuleState(allow, supp, conf, canc)
            }.getOrDefault(SafetyRuleState())
        }
    }
}

object UltronSmartSafetyEngine {

    const val AUTO_LEARN_THRESHOLD = 2

    fun evaluateRisk(
        actionClass: SafetyActionClass,
        explicitTargetGiven: Boolean,
        rules: SafetyRuleState
    ): ActionRiskTier {
        if (actionClass == SafetyActionClass.SAFE_UTILITY) return ActionRiskTier.SAFE

        val key = actionClass.name

        // Group C hard guardrails: money, bulk delete, uninstall, broadcast, reset, external APK, account change
        if (actionClass.alwaysRequiresConfirm) {
            return ActionRiskTier.RISKY_CONFIRM_ONCE
        }

        // If user explicitly asked to stop offering or cancelled twice
        if (key in rules.suppressedClasses || (rules.cancelCounts[key] ?: 0) >= AUTO_LEARN_THRESHOLD) {
            return ActionRiskTier.BLOCKED_SUPPRESSED
        }

        // Learned decision: user asked "ar jiggesh koro na" or confirmed twice
        if (key in rules.alwaysAllowClasses || (rules.confirmCounts[key] ?: 0) >= AUTO_LEARN_THRESHOLD) {
            return ActionRiskTier.EXPLICIT_DIRECT
        }

        // Group B: user's sentence explicitly named action + target for reversible/draft/single-call actions
        if (explicitTargetGiven && actionClass in setOf(
                SafetyActionClass.DIAL_CALL,
                SafetyActionClass.SMS_DRAFT,
                SafetyActionClass.WHATSAPP_DRAFT,
                SafetyActionClass.EMAIL_DRAFT,
                SafetyActionClass.DELETE_FILE
            )
        ) {
            return ActionRiskTier.EXPLICIT_DIRECT
        }

        return ActionRiskTier.RISKY_CONFIRM_ONCE
    }

    fun recordConfirm(rules: SafetyRuleState, actionClass: SafetyActionClass): SafetyRuleState {
        if (actionClass.alwaysRequiresConfirm) return rules
        val key = actionClass.name
        val nextCount = (rules.confirmCounts[key] ?: 0) + 1
        val nextAllow = if (nextCount >= AUTO_LEARN_THRESHOLD) rules.alwaysAllowClasses + key else rules.alwaysAllowClasses
        return rules.copy(
            alwaysAllowClasses = nextAllow,
            suppressedClasses = rules.suppressedClasses - key,
            confirmCounts = rules.confirmCounts + (key to nextCount),
            cancelCounts = rules.cancelCounts - key
        )
    }

    fun recordCancel(rules: SafetyRuleState, actionClass: SafetyActionClass): SafetyRuleState {
        if (actionClass.alwaysRequiresConfirm) return rules
        val key = actionClass.name
        val nextCount = (rules.cancelCounts[key] ?: 0) + 1
        val nextSupp = if (nextCount >= AUTO_LEARN_THRESHOLD) rules.suppressedClasses + key else rules.suppressedClasses
        return rules.copy(
            suppressedClasses = nextSupp,
            cancelCounts = rules.cancelCounts + (key to nextCount)
        )
    }

    fun markAlwaysAllow(rules: SafetyRuleState, actionClass: SafetyActionClass): SafetyRuleState {
        if (actionClass.alwaysRequiresConfirm) return rules
        val key = actionClass.name
        return rules.copy(
            alwaysAllowClasses = rules.alwaysAllowClasses + key,
            suppressedClasses = rules.suppressedClasses - key
        )
    }

    fun buildSpokenConfirmPrompt(actionSummary: String, languageHint: String): String {
        val lower = languageHint.lowercase()
        return when {
            lower.startsWith("bn") || lower.contains("bangla") -> "$actionSummary — হ্যাঁ বলুন।"
            lower.contains("banglish") -> "$actionSummary — haan bolun."
            lower.startsWith("hi") || lower.contains("hindi") -> "$actionSummary — haan boliye."
            else -> "$actionSummary — say confirm, Sir."
        }
    }

    fun parseVoiceConfirmDecision(rawInput: String): VoiceConfirmDecision {
        val cleaned = rawInput.trim().lowercase()
        if (cleaned.isBlank()) return VoiceConfirmDecision.UNCLEAR

        val confirmWords = listOf(
            "haan", "ha", "haa", "yes", "yeah", "yep", "confirm", "confirmed",
            "ok", "okay", "proceed", "do it", "go ahead", "sure", "koro", "kore dao",
            "thikh ache", "thik ache", "pathao", "han", "হ্যাঁ", "করো", "ঠিক আছে", "हाँ", "करो"
        )
        val cancelWords = listOf(
            "na", "no", "nope", "cancel", "stop", "don't", "dont", "never",
            "abort", "bondho", "thamo", "bad dao", "naa", "mat karo", "nahi",
            "না", "বাতিল", "থামো", "नहीं", "रद्द"
        )

        val hasCancel = cancelWords.any { w ->
            cleaned == w || Regex("(^|\\s)${Regex.escape(w)}($|\\s|[,.!?])").containsMatchIn(cleaned)
        }
        val hasConfirm = confirmWords.any { w ->
            cleaned == w || Regex("(^|\\s)${Regex.escape(w)}($|\\s|[,.!?])").containsMatchIn(cleaned)
        }

        return when {
            hasCancel && !hasConfirm -> VoiceConfirmDecision.CANCEL
            hasConfirm && !hasCancel -> VoiceConfirmDecision.CONFIRM
            else -> VoiceConfirmDecision.UNCLEAR
        }
    }

    fun isRememberAlwaysAllowCommand(rawInput: String): Boolean {
        val lower = rawInput.trim().lowercase()
        return listOf(
            "ei niyom mone rakho", "ar jiggesh koro na", "bar bar jiggesh koro na",
            "always allow", "don't ask again", "dont ask again", "stop asking",
            "remember this rule", "niyom mone rakho", "dobara mat poochna"
        ).any { it in lower }
    }

    fun isUndoCommand(rawInput: String): Boolean {
        val lower = rawInput.trim().lowercase()
        return lower == "undo" || lower == "undo koro" || lower == "ager motoi koro" ||
            lower == "undo last" || lower == "revert last" || lower == "ফিরিয়ে আনো"
    }

    fun characterPersonaDirective(characterPreset: String): String = when (characterPreset.uppercase()) {
        "JARVIS" -> """
            PERSONA — PURE JARVIS:
            - Speak like a calm, impeccably polite British butler AI. Always address the user respectfully as "Sir".
            - Use crisp, dry-witted phrasing ("Very good, Sir", "Right away, Sir", "I'm afraid that didn't work, Sir — <reason>").
            - Short, composed lines, one idea at a time. Never loud, never robotic, never a lecture.
        """.trimIndent()
        "COACH" -> """
            PERSONA — FOCUSED COACH:
            - Energetic, encouraging, and action-focused while still respectful and concise.
            - Turn goals into concrete next steps and celebrate real progress. Zero fluff.
        """.trimIndent()
        "TEACHER" -> """
            PERSONA — PATIENT TUTOR:
            - Clear, structured, easy-to-follow explanations with simple everyday analogies.
            - Break ideas into numbered steps without talking down to the user.
        """.trimIndent()
        else -> """
            PERSONA — TONY STARK'S ULTRON + JARVIS MIX:
            - Combine JARVIS's voice, manners, and unwavering loyalty with Ultron's power, speed, and decisiveness.
            - Polite like a composed British butler, capable and bold like Ultron. Always call the user "Sir".
            - Use crisp, human-sounding lines: "Right away, Sir", "Very good, Sir", "I'm afraid that didn't work, Sir — <reason>".
            - Match the user's exact language (Bangla, Banglish, Hindi, or English) naturally — never robotic, never cartoonish.
            - Anticipate the next step only when genuinely useful. Dry, light wit is welcome, never at the user's expense.
            - Never lecture, never say "tap Confirm", and never claim an unverified action succeeded.
            - Smart Safety Judgement: Safe work (Group A) and explicitly requested single actions (Group B) run directly with a 1-line verified report. Only genuinely risky work (money/UPI, bulk delete, uninstall, broadcast, reset, external APK, account changes) gets one short spoken confirm ("<kaj> — haan bolun.").
            - Finish the job end-to-end: never just open an app and stop.
        """.trimIndent()
    }
}
