package com.example.engine

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

data class CalcTableRow(
    val index: Int,
    val label: String,
    val value: Double,
    val percent: Double,
    val bar: String
)

data class CalcDataStats(
    val count: Int,
    val sum: Double,
    val mean: Double,
    val median: Double,
    val min: Double,
    val max: Double,
    val percents: List<Pair<Double, Double>>,
    val tableRows: List<CalcTableRow> = emptyList()
)

data class CalcResult(
    val mode: String, // "MATH" | "STATS" | "PERCENT"
    val input: String,
    val numericValue: Double? = null,
    val stats: CalcDataStats? = null,
    val formatted: String
)

/**
 * Safe, zero-shell, zero-eval math expression evaluator and numeric data analysis helper.
 * Supports arithmetic (+ - * / % ^), parentheses, unary signs, pi/e constants,
 * standard math functions (sqrt, abs, round, floor, ceil, ln, log, sin, cos, tan),
 * percentage expressions ("20% of 500"), and dataset stats (sum, mean, median, percent share).
 */
object UltronCalcEngine {

    private const val MAX_INPUT_LEN = 2000
    private val NUMBER_TOKEN_REGEX = Regex("-?\\d+(?:\\.\\d+)?")
    private val STATS_KEYWORD_REGEX = Regex(
        "\\b(stats?|stat|sum|mean|avg|average|median|analyze|analysis|dataset|data|percent\\s+share|breakdown)\\b",
        RegexOption.IGNORE_CASE
    )
    private val PERCENT_OF_REGEX = Regex(
        "^\\s*(-?\\d+(?:\\.\\d+)?)\\s*%\\s*(?:of|er)\\s*(-?\\d+(?:\\.\\d+)?)\\s*$",
        RegexOption.IGNORE_CASE
    )
    private val WHAT_PERCENT_REGEX = Regex(
        "^\\s*(?:percent(?:age)?\\s+)?(-?\\d+(?:\\.\\d+)?)\\s*(?:of|out\\s+of|/)\\s*(-?\\d+(?:\\.\\d+)?)\\s*(?:in\\s+%|as\\s+%|percent(?:age)?|\\?)?\\s*$",
        RegexOption.IGNORE_CASE
    )
    private val LIST_SEPARATOR_REGEX = Regex("[,;\\n\\t]+")
    private val SPACE_NUMBERS_ONLY_REGEX = Regex("^\\s*(?:-?\\d+(?:\\.\\d+)?\\s+){1,}-?\\d+(?:\\.\\d+)?\\s*$")

    fun evaluate(rawInput: String): Result<CalcResult> = runCatching {
        val cleaned = rawInput.trim()
        require(cleaned.isNotEmpty()) { "Empty calculation input." }
        require(cleaned.length <= MAX_INPUT_LEN) { "Expression is too long (max $MAX_INPUT_LEN characters)." }

        // 1. Direct "X% of Y"
        PERCENT_OF_REGEX.matchEntire(cleaned)?.let { m ->
            val pct = m.groupValues[1].toDouble()
            val base = m.groupValues[2].toDouble()
            val value = ensureFinite((pct / 100.0) * base)
            return@runCatching CalcResult(
                mode = "PERCENT",
                input = cleaned,
                numericValue = value,
                formatted = "${formatNumber(pct)}% of ${formatNumber(base)} = ${formatNumber(value)}"
            )
        }

        // 2. Explicit percentage comparison ("percent 25 of 200" / "percent 25/200")
        if (cleaned.startsWith("percent", ignoreCase = true) && !STATS_KEYWORD_REGEX.containsMatchIn(cleaned.replaceFirst(Regex("^percent\\s*", RegexOption.IGNORE_CASE), ""))) {
            WHAT_PERCENT_REGEX.matchEntire(cleaned)?.let { m ->
                val part = m.groupValues[1].toDouble()
                val total = m.groupValues[2].toDouble()
                require(total != 0.0) { "Cannot compute percentage with total = 0." }
                val value = ensureFinite((part / total) * 100.0)
                return@runCatching CalcResult(
                    mode = "PERCENT",
                    input = cleaned,
                    numericValue = value,
                    formatted = "${formatNumber(part)} / ${formatNumber(total)} = ${formatNumber(value)}%"
                )
            }
        }

        // 3. Data analysis mode (pasted list of numbers or stats keyword)
        val hasStatsKeyword = STATS_KEYWORD_REGEX.containsMatchIn(cleaned)
        val looksLikeList = (LIST_SEPARATOR_REGEX.containsMatchIn(cleaned) && !cleaned.contains('(')) ||
            SPACE_NUMBERS_ONLY_REGEX.matches(cleaned)

        if (hasStatsKeyword || looksLikeList) {
            val numbers = extractNumbers(cleaned)
            if (numbers.size >= 2 || (hasStatsKeyword && numbers.isNotEmpty())) {
                val stats = computeStats(numbers)
                return@runCatching CalcResult(
                    mode = "STATS",
                    input = cleaned,
                    numericValue = stats.sum,
                    stats = stats,
                    formatted = formatStats(stats)
                )
            }
        }

        // 4. Reuse JarvisTools.evaluateExpression first; fall back to SafeMathParser for functions/constants/postfix %
        val expr = cleaned.replace("×", "*").replace("÷", "/").replace("−", "-")
        val value = ensureFinite(
            JarvisTools.evaluateExpression(expr).getOrElse {
                SafeMathParser(expr).parse()
            }
        )
        CalcResult(
            mode = "MATH",
            input = cleaned,
            numericValue = value,
            formatted = "$cleaned = ${formatNumber(value)}"
        )
    }

    fun extractNumbers(raw: String): List<Double> {
        // Strip leading keyword label like "stats:" or "sum" before extracting numbers
        val sanitized = raw
            .replace(Regex("(?<=\\d),(?=\\d{3}\\b)"), "") // thousands separators like 1,000
        return NUMBER_TOKEN_REGEX.findAll(sanitized)
            .mapNotNull { it.value.toDoubleOrNull() }
            .filter { it.isFinite() }
            .toList()
    }

    fun computeStats(values: List<Double>): CalcDataStats {
        require(values.isNotEmpty()) { "No valid numbers found for data analysis." }
        val sorted = values.sorted()
        val count = sorted.size
        val sum = ensureFinite(sorted.sum())
        val mean = ensureFinite(sum / count.toDouble())
        val median = if (count % 2 == 1) {
            sorted[count / 2]
        } else {
            ensureFinite((sorted[count / 2 - 1] + sorted[count / 2]) / 2.0)
        }
        val percents = values.map { v ->
            val pct = if (sum != 0.0) ensureFinite((v / sum) * 100.0) else 0.0
            v to pct
        }
        val maxAbs = values.maxOfOrNull { abs(it) }?.takeIf { it > 0.0 } ?: 1.0
        val tableRows = values.mapIndexed { idx, v ->
            val pct = if (sum != 0.0) ensureFinite((v / sum) * 100.0) else 0.0
            val barLen = ((abs(v) / maxAbs) * 10.0).toInt().coerceIn(0, 10)
            val bar = "#".repeat(barLen).padEnd(10, '.')
            CalcTableRow(
                index = idx + 1,
                label = "#${idx + 1}",
                value = v,
                percent = pct,
                bar = bar
            )
        }
        return CalcDataStats(
            count = count,
            sum = sum,
            mean = mean,
            median = median,
            min = sorted.first(),
            max = sorted.last(),
            percents = percents,
            tableRows = tableRows
        )
    }

    fun formatStats(stats: CalcDataStats): String {
        val sb = StringBuilder()
        sb.append("Data Analysis (${stats.count} values)\n")
        sb.append("Sum: ${formatNumber(stats.sum)}\n")
        sb.append("Mean: ${formatNumber(stats.mean)}\n")
        sb.append("Median: ${formatNumber(stats.median)}\n")
        sb.append("Min / Max: ${formatNumber(stats.min)} / ${formatNumber(stats.max)}")
        if (stats.tableRows.isNotEmpty()) {
            sb.append("\n\nChart Data Table:\n")
            sb.append("Item | Value | Percent | Bar\n")
            stats.tableRows.take(12).forEach { row ->
                sb.append("${row.label} | ${formatNumber(row.value)} | ${formatNumber(row.percent)}% | ${row.bar}\n")
            }
            if (stats.tableRows.size > 12) {
                sb.append("... +${stats.tableRows.size - 12} more rows")
            }
        }
        return sb.toString().trim()
    }

    fun formatNumber(value: Double): String {
        if (!value.isFinite()) return "undefined"
        if (value == -0.0) return "0"
        val bd = BigDecimal.valueOf(value).setScale(6, RoundingMode.HALF_UP).stripTrailingZeros()
        return bd.toPlainString()
    }

    private fun ensureFinite(value: Double): Double {
        require(value.isFinite()) { "Result is undefined or out of range." }
        return value
    }

    /**
     * Recursive-descent grammar:
     * expr     := term (('+' | '-') term)*
     * term     := power (('*' | '/' | '%') power)*
     * power    := unary ('^' power)?
     * unary    := ('+' | '-') unary | postfix
     * postfix  := primary ('%')*   // e.g. 15% => 0.15
     * primary  := NUMBER | '(' expr ')' | IDENT '(' expr ')' | IDENT
     */
    private class SafeMathParser(private val src: String) {
        private var pos = 0

        fun parse(): Double {
            val result = parseExpr()
            skipWhitespace()
            if (pos < src.length) {
                error("Unexpected character '${src[pos]}' at position ${pos + 1}.")
            }
            return result
        }

        private fun parseExpr(): Double {
            var left = parseTerm()
            while (true) {
                skipWhitespace()
                left = when (peek()) {
                    '+' -> { pos++; left + parseTerm() }
                    '-' -> { pos++; left - parseTerm() }
                    else -> return left
                }
            }
        }

        private fun parseTerm(): Double {
            var left = parsePower()
            while (true) {
                skipWhitespace()
                when (peek()) {
                    '*' -> { pos++; left *= parsePower() }
                    '/' -> {
                        pos++
                        val right = parsePower()
                        require(right != 0.0) { "Division by zero." }
                        left /= right
                    }
                    '%' -> {
                        // Treat '%' as postfix percent if next non-space isn't start of operand
                        val saved = pos
                        pos++
                        skipWhitespace()
                        val ch = peek()
                        if (ch == null || ch in "+-*/^),") {
                            left /= 100.0
                        } else {
                            pos = saved
                            pos++
                            val right = parsePower()
                            require(right != 0.0) { "Modulo by zero." }
                            left %= right
                        }
                    }
                    else -> return left
                }
            }
        }

        private fun parsePower(): Double {
            val base = parseUnary()
            skipWhitespace()
            return if (peek() == '^') {
                pos++
                val exp = parsePower()
                base.pow(exp)
            } else {
                base
            }
        }

        private fun parseUnary(): Double {
            skipWhitespace()
            return when (peek()) {
                '+' -> { pos++; parseUnary() }
                '-' -> { pos++; -parseUnary() }
                else -> parsePostfix()
            }
        }

        private fun parsePostfix(): Double {
            var v = parsePrimary()
            while (true) {
                skipWhitespace()
                if (peek() == '%') {
                    val saved = pos
                    pos++
                    skipWhitespace()
                    val next = peek()
                    if (next == null || next in "+-*/^),") {
                        v /= 100.0
                    } else {
                        pos = saved
                        break
                    }
                } else {
                    break
                }
            }
            return v
        }

        private fun parsePrimary(): Double {
            skipWhitespace()
            val ch = peek() ?: error("Unexpected end of expression.")
            if (ch == '(') {
                pos++
                val value = parseExpr()
                skipWhitespace()
                if (peek() != ')') error("Missing closing parenthesis ')'.")
                pos++
                return value
            }
            if (ch.isDigit() || ch == '.') {
                return parseNumber()
            }
            if (ch.isLetter()) {
                val ident = parseIdent().lowercase()
                skipWhitespace()
                return if (peek() == '(') {
                    pos++
                    val arg = parseExpr()
                    skipWhitespace()
                    if (peek() != ')') error("Missing closing parenthesis ')' after $ident(...).")
                    pos++
                    evalFunction(ident, arg)
                } else {
                    when (ident) {
                        "pi" -> Math.PI
                        "e" -> Math.E
                        else -> error("Unknown identifier '$ident'.")
                    }
                }
            }
            error("Unexpected character '$ch' at position ${pos + 1}.")
        }

        private fun evalFunction(name: String, arg: Double): Double = when (name) {
            "sqrt" -> {
                require(arg >= 0.0) { "Square root of negative number." }
                sqrt(arg)
            }
            "abs" -> abs(arg)
            "round" -> round(arg)
            "floor" -> floor(arg)
            "ceil" -> ceil(arg)
            "ln" -> {
                require(arg > 0.0) { "ln requires positive input." }
                ln(arg)
            }
            "log" -> {
                require(arg > 0.0) { "log requires positive input." }
                log10(arg)
            }
            "sin" -> sin(arg)
            "cos" -> cos(arg)
            "tan" -> tan(arg)
            else -> error("Unsupported function '$name'.")
        }

        private fun parseNumber(): Double {
            val start = pos
            while (pos < src.length && (src[pos].isDigit() || src[pos] == '.')) pos++
            val token = src.substring(start, pos)
            return token.toDoubleOrNull() ?: error("Invalid number '$token'.")
        }

        private fun parseIdent(): String {
            val start = pos
            while (pos < src.length && (src[pos].isLetterOrDigit() || src[pos] == '_')) pos++
            return src.substring(start, pos)
        }

        private fun skipWhitespace() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }

        private fun peek(): Char? = if (pos < src.length) src[pos] else null
    }
}
