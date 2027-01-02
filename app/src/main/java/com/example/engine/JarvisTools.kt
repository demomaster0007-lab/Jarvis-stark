package com.example.engine

import kotlin.math.pow

object JarvisTools {

    fun evaluateExpression(raw: String): Result<Double> = runCatching {
        val tokens = tokenize(raw.replace("×", "*").replace("÷", "/").replace(" ", ""))
        var pos = 0

        fun peek(): String? = tokens.getOrNull(pos)
        fun consume(): String = tokens[pos++]

        lateinit var parseExpr: () -> Double
        lateinit var parseTerm: () -> Double
        lateinit var parsePower: () -> Double
        lateinit var parseFactor: () -> Double

        parseFactor = {
            val t = peek() ?: error("Incomplete expression")
            when {
                t == "+" -> {
                    consume(); parseFactor()
                }
                t == "-" -> {
                    consume(); -parseFactor()
                }
                t == "(" -> {
                    consume()
                    val v = parseExpr()
                    if (peek() != ")") error("Missing ')'")
                    consume()
                    v
                }
                else -> {
                    consume().toDoubleOrNull() ?: error("Invalid token: $t")
                }
            }
        }

        parsePower = {
            var base = parseFactor()
            while (peek() == "^") {
                consume()
                base = base.pow(parseFactor())
            }
            base
        }

        parseTerm = {
            var left = parsePower()
            while (peek() == "*" || peek() == "/" || peek() == "%") {
                val op = consume()
                val right = parsePower()
                left = when (op) {
                    "*" -> left * right
                    "/" -> if (right == 0.0) error("Cannot divide by zero") else left / right
                    else -> left % right
                }
            }
            left
        }

        parseExpr = {
            var left = parseTerm()
            while (peek() == "+" || peek() == "-") {
                val op = consume()
                val right = parseTerm()
                left = if (op == "+") left + right else left - right
            }
            left
        }

        val result = parseExpr()
        if (pos != tokens.size) error("Unexpected token: ${peek()}")
        result
    }

    private fun tokenize(expr: String): List<String> {
        val out = mutableListOf<String>()
        var i = 0
        while (i < expr.length) {
            val c = expr[i]
            when {
                c.isDigit() || c == '.' -> {
                    val start = i
                    while (i < expr.length && (expr[i].isDigit() || expr[i] == '.')) i++
                    out.add(expr.substring(start, i))
                }
                c in "+-*/%^()" -> {
                    out.add(c.toString())
                    i++
                }
                else -> error("Unsupported symbol: $c")
            }
        }
        return out
    }

    val unitCategories = mapOf(
        "Length" to listOf("m", "km", "cm", "mi", "ft", "in"),
        "Weight" to listOf("kg", "g", "lb", "oz"),
        "Temperature" to listOf("C", "F", "K"),
        "Speed" to listOf("km/h", "mph", "m/s"),
        "Data" to listOf("B", "KB", "MB", "GB", "TB")
    )

    fun convertUnit(value: Double, from: String, to: String, category: String): Double {
        if (from == to) return value
        return when (category) {
            "Length" -> {
                val meters = when (from) {
                    "km" -> value * 1000.0
                    "cm" -> value / 100.0
                    "mi" -> value * 1609.344
                    "ft" -> value * 0.3048
                    "in" -> value * 0.0254
                    else -> value
                }
                when (to) {
                    "km" -> meters / 1000.0
                    "cm" -> meters * 100.0
                    "mi" -> meters / 1609.344
                    "ft" -> meters / 0.3048
                    "in" -> meters / 0.0254
                    else -> meters
                }
            }
            "Weight" -> {
                val kg = when (from) {
                    "g" -> value / 1000.0
                    "lb" -> value * 0.45359237
                    "oz" -> value * 0.02834952
                    else -> value
                }
                when (to) {
                    "g" -> kg * 1000.0
                    "lb" -> kg / 0.45359237
                    "oz" -> kg / 0.02834952
                    else -> kg
                }
            }
            "Temperature" -> {
                val celsius = when (from) {
                    "F" -> (value - 32.0) * 5.0 / 9.0
                    "K" -> value - 273.15
                    else -> value
                }
                when (to) {
                    "F" -> celsius * 9.0 / 5.0 + 32.0
                    "K" -> celsius + 273.15
                    else -> celsius
                }
            }
            "Speed" -> {
                val ms = when (from) {
                    "km/h" -> value / 3.6
                    "mph" -> value * 0.44704
                    else -> value
                }
                when (to) {
                    "km/h" -> ms * 3.6
                    "mph" -> ms / 0.44704
                    else -> ms
                }
            }
            "Data" -> {
                val bytes = when (from) {
                    "KB" -> value * 1024.0
                    "MB" -> value * 1024.0.pow(2)
                    "GB" -> value * 1024.0.pow(3)
                    "TB" -> value * 1024.0.pow(4)
                    else -> value
                }
                when (to) {
                    "KB" -> bytes / 1024.0
                    "MB" -> bytes / 1024.0.pow(2)
                    "GB" -> bytes / 1024.0.pow(3)
                    "TB" -> bytes / 1024.0.pow(4)
                    else -> bytes
                }
            }
            else -> value
        }
    }

    private val otpRegex = Regex(
        pattern = "(otp|one[- ]?time|verification code|security code|passcode|pin code|cvv|2fa|password)",
        option = RegexOption.IGNORE_CASE
    )
    private val digitCodeRegex = Regex("\\b\\d{4,8}\\b")

    fun containsSensitiveOtp(text: String): Boolean {
        return otpRegex.containsMatchIn(text) && digitCodeRegex.containsMatchIn(text)
    }

    fun redactSensitiveCodes(text: String): String {
        return if (containsSensitiveOtp(text)) {
            digitCodeRegex.replace(text, "••••••")
        } else {
            text
        }
    }

    private val scamUrlRegex = Regex("https?://\\S+|bit\\.ly/\\S+|tinyurl\\.com/\\S+", RegexOption.IGNORE_CASE)
    private val scamKeywordRegex = Regex(
        "(kyc\\s*(?:update|expired|suspended)|account\\s*(?:blocked|suspended)|claim\\s*(?:prize|reward|lottery)|urgent\\s*action\\s*required|verify\\s*bank|win\\s*cash)",
        RegexOption.IGNORE_CASE
    )

    /**
     * Returns null if safe/normal, or a concise warning string if suspicious phishing/scam patterns match.
     */
    fun analyzeNotificationRisk(title: String, message: String): String? {
        val combined = "$title $message"
        val hasUrl = scamUrlRegex.containsMatchIn(combined)
        val hasScamPhrase = scamKeywordRegex.containsMatchIn(combined)
        return when {
            hasUrl && hasScamPhrase -> "HIGH RISK: Suspicious link with urgent account/prize language."
            hasScamPhrase -> "CAUTION: Urgent financial or KYC keyword detected."
            else -> null
        }
    }

    fun classifyNotification(
        packageName: String,
        title: String,
        message: String,
        priorityKeywordsCsv: String = "urgent,otp,delivery,meeting,call"
    ): Pair<String, Int> {
        val combined = "$title $message".lowercase()
        val pkgLower = packageName.lowercase()
        val customPriority = priorityKeywordsCsv.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        val category = when {
            containsSensitiveOtp(combined) || "bank" in combined || "upi" in combined || "debited" in combined || "credited" in combined -> "OTP_FINANCE"
            "call" in pkgLower || "dialer" in pkgLower || "missed call" in combined || "incoming call" in combined -> "CALL_ALERT"
            "sale" in combined || "discount" in combined || "offer" in combined || "promo" in combined || "% off" in combined || "cashback" in combined -> "PROMO_SPAM"
            "whatsapp" in pkgLower || "telegram" in pkgLower || "messaging" in pkgLower || "sms" in pkgLower || "gmail" in pkgLower || "slack" in pkgLower -> "MESSAGE"
            else -> "GENERAL"
        }
        var score = when (category) {
            "OTP_FINANCE", "CALL_ALERT" -> 3
            "MESSAGE" -> 2
            "PROMO_SPAM" -> 1
            else -> 1
        }
        if (customPriority.any { it in combined }) {
            score = maxOf(score, 3)
        }
        return category to score
    }

    fun matchesBlockedKeywords(text: String, blockedKeywordsCsv: String): Boolean {
        val lower = text.lowercase()
        return blockedKeywordsCsv.split(",")
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .any { it in lower }
    }

    fun isWithinQuietHours(
        enabled: Boolean,
        startHHmm: String,
        endHHmm: String,
        nowMinutesOfDay: Int
    ): Boolean {
        if (!enabled) return false
        val start = parseHHmmToMinutes(startHHmm) ?: return false
        val end = parseHHmmToMinutes(endHHmm) ?: return false
        return if (start <= end) {
            nowMinutesOfDay in start until end
        } else {
            nowMinutesOfDay >= start || nowMinutesOfDay < end
        }
    }

    private fun parseHHmmToMinutes(hhmm: String): Int? {
        val parts = hhmm.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull()?.takeIf { it in 0..23 } ?: return null
        val m = parts[1].toIntOrNull()?.takeIf { it in 0..59 } ?: return null
        return h * 60 + m
    }

    fun extractFirstUrl(text: String): String? {
        return Regex("https?://[^\\s\"'<>]+", RegexOption.IGNORE_CASE).find(text)?.value
    }

    fun analyzeMessageRisk(text: String): String {
        val risk = analyzeNotificationRisk("", text)
        val hasShortUrl = Regex("(bit\\.ly|tinyurl\\.com|t\\.co|rb\\.gy)/", RegexOption.IGNORE_CASE).containsMatchIn(text)
        return when {
            risk != null -> risk
            hasShortUrl -> "CAUTION: Shortened link detected — verify destination domain before opening."
            scamUrlRegex.containsMatchIn(text) -> "LINK PRESENT: Inspect domain spelling carefully before signing in."
            else -> "NO OBVIOUS SCAM INDICATORS: Standard text patterns observed."
        }
    }

    /** Detects Social Media Manager commands in Bangla / Hindi / English. */
    fun parseSocialManagerIntent(rawInput: String): SocialIntentMatch? {
        return UltronSocialManagerEngine.detectSocialIntent(rawInput)
    }

    /** Returns true if spoken input matches any user-configured interrupt phrase ('stop', 'chup', 'bas'). */
    fun isInterruptWord(rawInput: String, interruptWordsCsv: String): Boolean {
        val cleaned = rawInput.trim().lowercase().replace(Regex("[^a-z\\s\u0980-\u09FF\u0900-\u097F]"), "").trim()
        if (cleaned.isBlank()) return false
        val words = interruptWordsCsv.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        return words.any { cleaned == it || cleaned.split(Regex("\\s+")).size <= 2 && cleaned.contains(it) }
    }
}
